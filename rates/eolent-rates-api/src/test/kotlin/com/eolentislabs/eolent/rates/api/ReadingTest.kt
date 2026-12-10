package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.kernel.security.Caller
import com.eolentislabs.eolent.kernel.tenancy.TenantContext
import com.eolentislabs.eolent.rates.contracts.ExchangeRates
import com.eolentislabs.eolent.web.platform.OwnTokenIssuer
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.client.RestTestClient
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Reading (hub docs/prd/rates.md, Q1 to Q3) through the HTTP operations and the Contracts. */
class ReadingTest
    @Autowired
    constructor(
        private val client: RestTestClient,
        private val tokens: OwnTokenIssuer,
        private val rates: ExchangeRates,
    ) : RatesTestBase() {
        private class Answer(
            val status: Int,
            val body: Map<*, *>,
        ) {
            val items: List<Map<*, *>> get() = (body["items"] as List<*>).map { it as Map<*, *> }
            val parameters: List<Any?> get() = (body["errors"] as List<*>).map { (it as Map<*, *>)["parameter"] }
        }

        private fun get(
            uri: String,
            caller: Caller = Principals.ADMIN,
        ): Answer {
            val result =
                client
                    .get()
                    .uri(uri)
                    .headers { it.setBearerAuth(tokens.issue(caller)) }
                    .exchange()
                    .returnResult(Map::class.java)
            return Answer(result.status.value(), result.responseBody ?: emptyMap<Any, Any>())
        }

        @Test
        @Trait("requirement", "Q1")
        fun `the list filters by date, source and currency, newest first, in pages`() {
            sources(Principals.TENANT_A, "cnb,ecb")
            cnb("2026-12-03")
            cnb("2026-12-04")
            ecb("2026-12-09")
            val euro = get("/api/v1/exchange-rates?filter[currency]=eur&includeTotal=true")
            assertEquals(200, euro.status, euro.body.toString())
            assertEquals(listOf("2026-12-04", "2026-12-03"), euro.items.map { it["date"] })
            assertEquals(2, euro.body["totalCount"])
            val oldest = get("/api/v1/exchange-rates?filter[currency]=EUR&sort=date")
            assertEquals(listOf("2026-12-03", "2026-12-04"), oldest.items.map { it["date"] })
            val one = get("/api/v1/exchange-rates?filter[date]=2026-12-09&filter[source]=ecb&filter[currency]=CZK")
            assertEquals("ecb", one.items.single()["source"])
            assertEquals(1, one.items.single()["amount"])
            assertEquals(24.453, one.items.single()["rate"])

            // Every rate once, over pages that cut through a day.
            val seen = mutableListOf<String>()
            var cursor: Any? = null
            do {
                val page = get("/api/v1/exchange-rates?limit=7" + (cursor?.let { "&cursor=$it" } ?: ""))
                assertEquals(200, page.status, page.body.toString())
                seen += page.items.map { "${it["date"]} ${it["source"]} ${it["currency"]}" }
                cursor = page.body["nextCursor"]
            } while (cursor != null)
            assertEquals(rows(), seen.size)
            assertEquals(seen.size, seen.toSet().size)
            assertEquals(seen.map { it.take(10) }.sortedDescending(), seen.map { it.take(10) })
        }

        @Test
        @Trait("requirement", "Q1")
        fun `a bad filter is refused, a caller without the permission too, and another tenant sees nothing`() {
            cnb("2026-12-04")
            for (query in listOf("filter[date]=yesterday", "filter[source]=boe", "filter[currency]=EURO", "sort=rate", "q=x")) {
                assertEquals(400, get("/api/v1/exchange-rates?$query").status, query)
            }
            assertEquals(403, get("/api/v1/exchange-rates", Principals.NOBODY).status)
            assertEquals(403, get("/api/v1/exchange-rates/on/2026-12-04?currency=EUR&source=cnb", Principals.NOBODY).status)
            assertEquals(emptyList(), get("/api/v1/exchange-rates", Principals.ADMIN_B).items)
            assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-04?currency=EUR&source=cnb", Principals.ADMIN_B).status)
        }

        @Test
        @Trait("requirement", "Q2")
        fun `the rate on a date is the last published on or before it, or not found`() {
            cnb("2026-12-03")
            cnb("2026-12-04")
            // A Sunday answers Friday's list, with its publication date.
            val sunday = get("/api/v1/exchange-rates/on/2026-12-06?currency=huf&source=cnb")
            assertEquals(200, sunday.status, sunday.body.toString())
            assertEquals("2026-12-04", sunday.body["date"])
            assertEquals(100, sunday.body["amount"])
            assertEquals(6.6, sunday.body["rate"])
            assertEquals("2026-12-03", get("/api/v1/exchange-rates/on/2026-12-03?currency=EUR&source=cnb").body["date"])
            assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-02?currency=EUR&source=cnb").status)
            assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR&source=ecb").status)
            assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-06?currency=XXX&source=cnb").status)
            val missing = get("/api/v1/exchange-rates/on/tomorrow")
            assertEquals(400, missing.status)
            assertEquals(listOf("date", "currency"), missing.parameters)
            assertEquals(400, get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR&source=boe").status)
            // Without a source the first source of the tenant answers; a tenant that uses none has no answer.
            assertEquals("cnb", get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR").body["source"])
            sources(Principals.TENANT_A, "ecb,cnb")
            assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR").status)
            // A setting with an unknown id gives no default source: not found, not a server error. Naming one still works.
            for (value in listOf("boe,cnb", "cnb,boe", "boe")) {
                sources(Principals.TENANT_A, value)
                assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR").status, value)
                assertEquals(200, get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR&source=cnb").status, value)
                TenantContext.inTenant(Principals.TENANT_A) { assertNull(rates.onDate(LocalDate.parse("2026-12-06"), "EUR")) }
            }
            sources(Principals.TENANT_A, "")
            assertEquals(404, get("/api/v1/exchange-rates/on/2026-12-06?currency=EUR").status)
        }

        @Test
        @Trait("requirement", "Q3")
        fun `another module asks the same question through the contracts`() {
            cnb("2026-12-04")
            TenantContext.inTenant(Principals.TENANT_A) {
                val rate = rates.onDate(LocalDate.parse("2026-12-07"), "eur", "cnb")!!
                assertEquals(LocalDate.parse("2026-12-04"), rate.date)
                assertEquals(0, BigDecimal("24.400").compareTo(rate.rate))
                assertNull(rates.onDate(LocalDate.parse("2026-12-01"), "EUR", "cnb"))
                assertNull(rates.onDate(LocalDate.parse("2026-12-07"), "EUR", "boe"))
                // Without a source the first of the tenant's answers: cnb by default.
                assertEquals("cnb", rates.onDate(LocalDate.parse("2026-12-07"), "EUR")!!.source)
            }
        }
    }
