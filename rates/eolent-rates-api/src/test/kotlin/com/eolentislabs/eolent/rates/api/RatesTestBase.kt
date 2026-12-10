package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.kernel.events.SystemComponent
import com.eolentislabs.eolent.kernel.jobs.JobContext
import com.eolentislabs.eolent.kernel.jobs.JobRegistration
import com.eolentislabs.eolent.kernel.jobs.JobTrigger
import com.eolentislabs.eolent.kernel.manifest.ManifestValue
import com.eolentislabs.eolent.kernel.settings.SettingContext
import com.eolentislabs.eolent.kernel.settings.SettingLevel
import com.eolentislabs.eolent.kernel.settings.Settings
import com.eolentislabs.eolent.kernel.tenancy.TenantContext
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** One application, one database and one fake source for every test class that needs them. */
@SpringBootTest(classes = [RatesHost::class], webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
abstract class RatesTestBase {
    @Autowired protected lateinit var jdbc: JdbcTemplate

    @Autowired protected lateinit var settings: Settings

    @Autowired private lateinit var jobs: List<JobRegistration>

    @BeforeEach
    fun reset() {
        jdbc.update("delete from rates_exchange_rate")
        jdbc.update("delete from rates_fetched_files")
        jdbc.update("delete from eolent_outbox")
        settings.set("Rates.Cnb.BaseAddress", SettingLevel.GLOBAL, ManifestValue.Text(FakeSources.url("cnb")))
        settings.set("Rates.Ecb.BaseAddress", SettingLevel.GLOBAL, ManifestValue.Text(FakeSources.url("ecb")))
        listOf(Principals.TENANT_A, Principals.TENANT_B).forEach {
            settings.remove("Rates.Sources", SettingLevel.TENANT, SettingContext(it))
        }
        FakeSources.calls.clear()
        FakeSources.cnb = { Reply(recorded("cnb/$it.txt")) }
        FakeSources.ecb = { Reply(recorded("ecb/2026-12-09.xml")) }
    }

    protected fun sources(
        tenant: UUID,
        value: String,
    ) = settings.set("Rates.Sources", SettingLevel.TENANT, ManifestValue.Text(value), SettingContext(tenant))

    /** One attempt of the job [name] for the occurrence of [day] at noon UTC, as the scheduler runs it. */
    protected fun load(
        name: String,
        day: String,
        tenant: UUID = Principals.TENANT_A,
    ) {
        val at: Instant = Instant.parse("${LocalDate.parse(day)}T12:00:00Z")
        val context =
            JobContext(name, UUID.randomUUID(), tenant, at, JobTrigger.SCHEDULE, 1, at.plusSeconds(ATTEMPT_SECONDS)) { false }
        TenantContext.inTenant(tenant) {
            SystemComponent.run(SystemComponent(name, mapOf("x-jobRun" to context.runId.toString()))) {
                jobs.single { it.name == name }.job.run(context)
            }
        }
    }

    protected fun cnb(
        day: String,
        tenant: UUID = Principals.TENANT_A,
    ) = load("Rates.Cnb.Load", day, tenant)

    protected fun ecb(
        day: String,
        tenant: UUID = Principals.TENANT_A,
    ) = load("Rates.Ecb.Load", day, tenant)

    protected fun rows(): Int = jdbc.queryForObject("select count(*) from rates_exchange_rate", Int::class.java)!!

    protected fun cached(): Int = jdbc.queryForObject("select count(*) from rates_fetched_files", Int::class.java)!!

    protected fun audited(): Int =
        jdbc.queryForObject("select count(*) from eolent_outbox where type = 'audit.entry.recorded'", Int::class.java)!!

    companion object {
        private const val ATTEMPT_SECONDS = 600L

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            RatesDatabase.register(registry)
            registry.add("eolent.outgoing-addresses.require-https") { "false" }
            registry.add("eolent.outgoing-addresses.exempt[0]") { "127.0.0.1:${FakeSources.port}" }
        }
    }
}
