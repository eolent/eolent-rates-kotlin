package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.kernel.jobs.CalendarRegistration
import com.eolentislabs.eolent.kernel.jobs.HolidayOverrides
import com.eolentislabs.eolent.kernel.jobs.JobRegistration
import com.eolentislabs.eolent.kernel.manifest.ManifestJob
import com.eolentislabs.eolent.kernel.modules.ModuleSet
import com.eolentislabs.eolent.rates.domain.TargetDays
import com.eolentislabs.eolent.scheduler.InMemoryJobRunStore
import com.eolentislabs.eolent.scheduler.JobRunStatus
import com.eolentislabs.eolent.scheduler.JobScheduler
import com.eolentislabs.eolent.scheduler.JobTargets
import com.eolentislabs.eolent.scheduler.WorkingDayCalendars
import com.eolentislabs.eolent.web.platform.OwnTokenIssuer
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.client.RestTestClient
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The two load jobs: their declaration, their calendars, the retry of a late list and a start by hand. */
class JobsTest
    @Autowired
    constructor(
        private val modules: ModuleSet,
        private val registrations: List<JobRegistration>,
        private val calendars: List<CalendarRegistration>,
        private val client: RestTestClient,
        private val tokens: OwnTokenIssuer,
    ) : RatesTestBase() {
        private class TestClock(
            @Volatile var now: Instant,
        ) : Clock() {
            override fun instant(): Instant = now

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = this
        }

        private val manifest get() = modules.manifests.single { it.name == "rates" }

        @Test
        @Trait("requirement", "L1")
        @Trait("requirement", "L2")
        fun `the manifest declares both jobs per tenant, on their calendars, after the publication`() {
            val jobs = manifest.jobs.associateBy { it.name }
            assertEquals(setOf("Rates.Cnb.Load", "Rates.Ecb.Load"), jobs.keys)
            jobs.values.forEach {
                assertEquals(ManifestJob.Tenancy.PER_TENANT, it.tenancy)
                assertEquals("Rates.Jobs.Run", it.runPermission)
            }
            val cnb = jobs.getValue("Rates.Cnb.Load").schedule!!
            assertEquals(listOf("0 15 * * 1-5", "Europe/Prague", "workingDays:CZ"), listOf(cnb.cron, cnb.timeZone, cnb.calendar))
            val ecb = jobs.getValue("Rates.Ecb.Load").schedule!!
            assertEquals(listOf("30 16 * * 1-5", "Europe/Berlin", "targetDays"), listOf(ecb.cron, ecb.timeZone, ecb.calendar))
        }

        @Test
        @Trait("requirement", "L2")
        fun `targetDays are the weekdays but the TARGET closing days`() {
            val closed =
                listOf("2027-01-01", "2027-03-26", "2027-03-29", "2026-05-01", "2026-12-25", "2028-12-26", "2026-12-05", "2026-12-06")
            closed.forEach { assertEquals(false, TargetDays.isOpen(LocalDate.parse(it)), it) }
            listOf("2026-12-24", "2026-11-17", "2027-03-25", "2027-03-30").forEach {
                assertEquals(true, TargetDays.isOpen(LocalDate.parse(it)), it)
            }
        }

        @Test
        @Trait("requirement", "L5")
        fun `eight attempts with the doubling wait cover more than two hours`() {
            manifest.jobs.forEach { job ->
                assertEquals(8, job.retry.maxAttempts)
                assertEquals(Duration.ofMinutes(15), job.retry.backoff)
                val waited = (2..job.retry.maxAttempts).sumOf { JobScheduler.backoff(job.retry.backoff, it).toMinutes() }
                assertEquals(345L, waited)
            }
        }

        @Test
        @Trait("requirement", "L2")
        @Trait("requirement", "L5")
        fun `the scheduler skips the days a source does not publish and retries a late list the same day`() {
            val runs = InMemoryJobRunStore()
            val clock = TestClock(Instant.parse("2026-11-16T20:00:00Z"))
            val scheduler =
                JobScheduler(
                    listOf(manifest),
                    registrations.filter { it.name.startsWith("Rates.") },
                    runs,
                    WorkingDayCalendars(calendars, HolidayOverrides.NONE),
                    JobTargets(builtInTenantId = Principals.TENANT_A),
                    clock,
                    executor = Executor { it.run() },
                )

            fun round(at: String) {
                clock.now = Instant.parse(at)
                scheduler.round()
            }

            fun cnbRuns() = runs.all.filter { it.job == "Rates.Cnb.Load" }
            val list = { day: LocalDate -> recorded("cnb/2026-12-04.txt").replace("04 Dec 2026", cnbDate(day)) }
            // Until the late list below, every list is published on its day.
            FakeSources.cnb = { Reply(list(it)) }
            FakeSources.ecb = {
                val day = LocalDate.ofInstant(clock.now, ZoneId.of("Europe/Berlin")).toString()
                Reply(recorded("ecb/2026-12-09.xml").replace("2026-12-09", day))
            }
            round("2026-11-16T20:00:00Z")
            // 17 November is a Czech holiday: no CNB run. It is a TARGET day.
            round("2026-11-17T16:00:00Z")
            assertEquals(emptyList(), cnbRuns())
            // 25 December: neither source publishes. (The round on the eve catches up the days missed since.)
            round("2026-12-24T23:00:00Z")
            val onTheEve = runs.all.size
            round("2026-12-25T18:00:00Z")
            assertEquals(onTheEve, runs.all.size)

            // 4 January 2027 is a working day of both; the CNB still shows an older list at 15:00 Prague.
            round("2027-01-01T23:00:00Z")
            FakeSources.cnb = { Reply(list(it.minusDays(1))) }
            round("2027-01-04T14:01:00Z")
            val late = cnbRuns().last()
            assertEquals(JobRunStatus.RETRY_WAITING, late.status)
            assertEquals(Instant.parse("2027-01-04T14:16:00Z"), late.nextAttemptAt)
            FakeSources.cnb = { Reply(list(it)) }
            round("2027-01-04T14:16:00Z")
            val done = cnbRuns().last()
            assertEquals(late.id, done.id)
            assertEquals(JobRunStatus.SUCCEEDED, done.status)
            assertEquals(2, done.attempt)
        }

        @Test
        @Trait("requirement", "L4")
        fun `a run started by hand through the jobs operations loads for the caller's tenant`() {
            val today = LocalDate.now(ZoneId.of("Europe/Prague"))
            FakeSources.cnb = { Reply(recorded("cnb/2026-12-04.txt").replace("04 Dec 2026", cnbDate(it))) }
            val started =
                client
                    .post()
                    .uri("/api/v1/jobs/Rates.Cnb.Load/actions/run")
                    .headers {
                        it.setBearerAuth(tokens.issue(Principals.ADMIN))
                        it.set("Idempotency-Key", UUID.randomUUID().toString())
                    }.exchange()
                    .returnResult(Map::class.java)
            assertEquals(202, started.status.value(), started.responseBody.toString())
            val id = assertNotNull(started.responseBody)["id"] as String
            var status: Any? = null
            val until = System.nanoTime() + Duration.ofSeconds(20).toNanos()
            while (status !in listOf("succeeded", "failed") && System.nanoTime() < until) {
                Thread.sleep(50)
                status =
                    client
                        .get()
                        .uri("/api/v1/job-runs/$id")
                        .headers { it.setBearerAuth(tokens.issue(Principals.ADMIN)) }
                        .exchange()
                        .returnResult(Map::class.java)
                        .responseBody
                        ?.get("status")
            }
            assertEquals("succeeded", status)
            assertEquals(30, rows())
            assertEquals(30, audited() - AUDITED_BY_THE_START)
            assertEquals(today, jdbc.queryForObject("select min(date) from rates_exchange_rate", java.sql.Date::class.java)!!.toLocalDate())
        }

        private fun cnbDate(day: LocalDate) = DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.US).format(day)

        private companion object {
            const val AUDITED_BY_THE_START = 1
        }
    }
