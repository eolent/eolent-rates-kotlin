package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.http.EolentHttpClients
import com.eolentislabs.eolent.kernel.ids.IdGenerator
import com.eolentislabs.eolent.kernel.persistence.UniqueViolationException
import com.eolentislabs.eolent.kernel.persistence.UnitOfWork
import com.eolentislabs.eolent.kernel.tenancy.TenantContext
import com.eolentislabs.eolent.rates.application.ExchangeRateStore
import com.eolentislabs.eolent.rates.application.FetchedFiles
import com.eolentislabs.eolent.rates.application.RateLoader
import com.eolentislabs.eolent.rates.application.RatesNotPublishedException
import com.eolentislabs.eolent.rates.domain.ExchangeRate
import com.eolentislabs.eolent.rates.domain.Source
import com.eolentislabs.eolent.rates.infrastructure.CnbRateSource
import org.springframework.beans.factory.annotation.Autowired
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

private val WEEK = listOf("2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04")
private const val CNB_CURRENCIES = 30
private const val ECB_CURRENCIES = 29

/** Loading (hub docs/prd/rates.md, L1 to L8, S1, S2) on a real database, with recorded files. */
class LoadingTest
    @Autowired
    constructor(
        private val store: ExchangeRateStore,
        private val files: FetchedFiles,
        private val unit: UnitOfWork,
        private val ids: IdGenerator,
    ) : RatesTestBase() {
        @Test
        @Trait("requirement", "L1")
        fun `a load writes the rates of the current tenant only`() {
            cnb("2026-12-04")
            val perTenant = "select count(*) from rates_exchange_rate where date = ?"
            assertEquals(CNB_CURRENCIES, jdbc.queryForObject(perTenant, Int::class.java, java.sql.Date.valueOf("2026-12-04")))
            TenantContext.inTenant(Principals.TENANT_B) {
                assertTrue(store.forDay(Source.CNB, LocalDate.parse("2026-12-04")).isEmpty())
            }
        }

        @Test
        @Trait("requirement", "L3")
        fun `a week loads five lists, and a rerun changes no row and audits nothing`() {
            WEEK.forEach { cnb(it) }
            assertEquals(WEEK.size * CNB_CURRENCIES, rows())
            assertEquals(WEEK.size * CNB_CURRENCIES, audited())
            // Without the ids' bytes (MySQL), which print by identity: the time a row last changed shows any rewrite.
            val stored = "select date, currency, amount, rate, created_at, updated_at from rates_exchange_rate order by date, currency"
            val before = jdbc.queryForList(stored).toString()
            val calls = FakeSources.calls.size
            WEEK.forEach { cnb(it) }
            assertEquals(before, jdbc.queryForList(stored).toString())
            assertEquals(WEEK.size * CNB_CURRENCIES, audited())
            // The published files are read from the cache.
            assertEquals(calls, FakeSources.calls.size)
        }

        @Test
        @Trait("requirement", "L3")
        fun `the database refuses a second rate of a day, source and currency`() {
            val now = Instant.parse("2026-12-04T14:00:00Z")

            fun rate() = ExchangeRate(ids.next(), LocalDate.parse("2026-12-04"), Source.CNB, "EUR", 1, BigDecimal.TEN, now, now)
            TenantContext.inTenant(Principals.TENANT_A) {
                unit.run { store.add(rate()) }
                assertFailsWith<UniqueViolationException> { unit.run { store.add(rate()) } }
            }
        }

        @Test
        @Trait("requirement", "L3")
        @Trait("requirement", "L7")
        fun `a correction of a list that was already published is not picked up`() {
            cnb("2026-12-04")
            val changes = audited()
            FakeSources.cnb = { Reply(recorded("cnb/2026-12-04.txt").replace("|EUR|24.400", "|EUR|99.999")) }
            cnb("2026-12-04")
            cnb("2026-12-04", Principals.TENANT_B)
            // The kept file answers every later run, in every tenant (hub docs/prd/rates.md section 8).
            assertEquals(1, FakeSources.calls.size)
            val euro = "select count(*) from rates_exchange_rate where currency = 'EUR' and rate = 24.4"
            assertEquals(2, jdbc.queryForObject(euro, Int::class.java))
            assertEquals(changes + CNB_CURRENCIES, audited())
        }

        @Test
        @Trait("requirement", "L4")
        fun `a holiday answers the previous list, loads nothing and succeeds`() {
            FakeSources.cnb = { Reply(recorded("cnb/2026-11-16.txt")) }
            cnb("2026-11-17")
            assertEquals(0, rows())
            FakeSources.cnb = { Reply(recorded("cnb/2026-12-23-constructed.txt")) }
            cnb("2026-12-24")
            assertEquals(0, rows())
            // 25 December is no TARGET day.
            FakeSources.ecb = { Reply(recorded("ecb/2026-12-09.xml").replace("2026-12-09", "2026-12-24")) }
            sources(Principals.TENANT_A, "ecb")
            ecb("2026-12-25")
            assertEquals(0, rows())
        }

        @Test
        @Trait("requirement", "L5")
        fun `an earlier list on a working day fails the attempt, and a later publication loads`() {
            FakeSources.cnb = { Reply(recorded("cnb/2026-12-03.txt")) }
            assertFailsWith<RatesNotPublishedException> { cnb("2026-12-04") }
            assertEquals(0, rows())
            assertEquals(0, cached())
            FakeSources.cnb = { Reply(recorded("cnb/2026-12-04.txt")) }
            cnb("2026-12-04")
            assertEquals(CNB_CURRENCIES, rows())
        }

        @Test
        @Trait("requirement", "L6")
        fun `an amount of 100 or 1000 is kept as published`() {
            cnb("2026-12-04")
            TenantContext.inTenant(Principals.TENANT_A) {
                val rates = store.forDay(Source.CNB, LocalDate.parse("2026-12-04")).associateBy { it.currency }
                assertEquals(100, rates.getValue("HUF").amount)
                assertEquals(0, BigDecimal("6.600").compareTo(rates.getValue("HUF").rate))
                assertEquals(1000, rates.getValue("IDR").amount)
                assertEquals(1, rates.getValue("EUR").amount)
            }
        }

        @Test
        @Trait("requirement", "L7")
        fun `two tenants' runs of a published day cause one call`() {
            cnb("2026-12-04", Principals.TENANT_A)
            cnb("2026-12-04", Principals.TENANT_B)
            assertEquals(listOf("/cnb${FakeSources.CNB_PATH}?date=04.12.2026"), FakeSources.calls.toList())
            assertEquals(2 * CNB_CURRENCIES, rows())
        }

        @Test
        @Trait("requirement", "L7")
        fun `two instances that fetch at the same moment both insert the file, and neither fails`() {
            // Two loaders stand for two instances: the lock of a loader holds within one instance only, so across instances
            // the table's primary key decides. Both are held in the source until the other is there too, so both insert.
            val both = CyclicBarrier(2)
            FakeSources.cnb = {
                both.await(1, TimeUnit.SECONDS)
                Reply(recorded("cnb/$it.txt"))
            }
            val runs =
                listOf(Principals.TENANT_A, Principals.TENANT_B).map { tenant ->
                    val loader = loader()
                    CompletableFuture.supplyAsync {
                        TenantContext.inTenant(tenant) { loader.load(Source.CNB, LocalDate.parse("2026-12-04")) }
                    }
                }
            assertEquals(listOf(CNB_CURRENCIES, CNB_CURRENCIES), runs.map { it.get(WAIT_SECONDS, TimeUnit.SECONDS) })
            assertEquals(1, cached())
        }

        @Test
        @Trait("requirement", "L8")
        fun `a malformed answer, a server error or a timeout fails the attempt and changes nothing`() {
            val good = recorded("cnb/2026-12-04.txt")
            val bad =
                listOf(
                    Reply("<html>Maintenance</html>"),
                    Reply(""),
                    Reply(good.replace("|EUR|24.400", "|EUR|n/a")),
                    Reply(good.replace("|EUR|24.400", "|EUR|-1")),
                    Reply(good.replace("|EUR|24.400", "|EUR")),
                    Reply(good, status = 302),
                    Reply(good, status = 404),
                    Reply("", status = 503),
                    Reply(good, delayMillis = SLOW_MILLIS),
                )
            for (reply in bad) {
                FakeSources.cnb = { reply }
                val loader = loader(Duration.ofMillis(TIMEOUT_MILLIS))
                TenantContext.inTenant(Principals.TENANT_A) {
                    assertFailsWith<Exception>("status ${reply.status}: ${reply.body.take(80)}") {
                        loader.load(Source.CNB, LocalDate.parse("2026-12-04"))
                    }
                }
                assertEquals(0, rows())
                assertEquals(0, cached())
            }
            // The outage is over: the next attempt loads.
            FakeSources.cnb = { Reply(good) }
            cnb("2026-12-04")
            assertEquals(CNB_CURRENCIES, rows())
        }

        @Test
        @Trait("requirement", "S1")
        fun `a tenant loads the sources it lists, cnb by default, and an unknown id is refused`() {
            ecb("2026-12-09")
            assertEquals(0, rows())
            assertTrue(FakeSources.calls.isEmpty())
            sources(Principals.TENANT_A, " cnb, ecb ")
            ecb("2026-12-09")
            assertEquals(ECB_CURRENCIES, rows())
            sources(Principals.TENANT_A, "")
            cnb("2026-12-04")
            assertEquals(ECB_CURRENCIES, rows())
            sources(Principals.TENANT_A, "cnb,boe")
            val refused = assertFailsWith<IllegalStateException> { cnb("2026-12-04") }
            assertTrue("\"boe\"" in refused.message!!)
            assertEquals(ECB_CURRENCIES, rows())
        }

        @Test
        @Trait("requirement", "S2")
        fun `each source is called at the base address of its setting`() {
            sources(Principals.TENANT_A, "cnb,ecb")
            cnb("2026-12-04")
            ecb("2026-12-09")
            assertEquals(listOf("/cnb${FakeSources.CNB_PATH}?date=04.12.2026", "/ecb${FakeSources.ECB_PATH}"), FakeSources.calls.toList())
        }

        // A loader with a client of its own, so failures here never open the circuit of the application's client.
        private fun loader(timeout: Duration = Duration.ofSeconds(WAIT_SECONDS)): RateLoader {
            val client =
                EolentHttpClients().client("test-${UUID.randomUUID()}") {
                    baseUrl = FakeSources.url("cnb")
                    attemptTimeout = timeout
                    maxAttempts = 1
                }
            return RateLoader(
                listOf(CnbRateSource(client)),
                files,
                store,
                unit,
                ids,
                Clock.systemUTC(),
                null,
                { "cnb" },
                { _, _ -> true },
            )
        }

        private companion object {
            const val WAIT_SECONDS = 20L
            const val TIMEOUT_MILLIS = 300L
            const val SLOW_MILLIS = 1500L
        }
    }
