package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.data.EolentUnitOfWorkAutoConfiguration
import com.eolentislabs.eolent.data.ModuleSchema
import com.eolentislabs.eolent.http.EolentHttpAutoConfiguration
import com.eolentislabs.eolent.http.EolentHttpClients
import com.eolentislabs.eolent.kernel.audit.AuditTrail
import com.eolentislabs.eolent.kernel.ids.IdGenerator
import com.eolentislabs.eolent.kernel.jobs.CalendarRegistration
import com.eolentislabs.eolent.kernel.jobs.EolentJob
import com.eolentislabs.eolent.kernel.jobs.HolidayOverrides
import com.eolentislabs.eolent.kernel.jobs.JobRegistration
import com.eolentislabs.eolent.kernel.persistence.UnitOfWork
import com.eolentislabs.eolent.kernel.settings.Settings
import com.eolentislabs.eolent.rates.application.ExchangeRateStore
import com.eolentislabs.eolent.rates.application.FetchedFiles
import com.eolentislabs.eolent.rates.application.RateLoader
import com.eolentislabs.eolent.rates.application.RateReader
import com.eolentislabs.eolent.rates.application.RateSource
import com.eolentislabs.eolent.rates.application.SOURCES_SETTING
import com.eolentislabs.eolent.rates.domain.Source
import com.eolentislabs.eolent.rates.domain.TargetDays
import com.eolentislabs.eolent.rates.infrastructure.CnbRateSource
import com.eolentislabs.eolent.rates.infrastructure.EcbRateSource
import com.eolentislabs.eolent.rates.infrastructure.JdbcFetchedFiles
import com.eolentislabs.eolent.rates.infrastructure.JpaExchangeRateStore
import com.eolentislabs.eolent.scheduler.WorkingDayCalendars
import jakarta.persistence.EntityManager
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.support.BeanDefinitionRegistry
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfigurationPackages
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar
import org.springframework.core.type.AnnotationMetadata
import org.springframework.jdbc.core.simple.JdbcClient
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.sql.DataSource

/** `eolent.rates.*`: how the module calls the sources. */
@ConfigurationProperties("eolent.rates")
public data class RatesProperties(
    /** The longest wait for a source within one attempt of a call. */
    val attemptTimeout: Duration = Duration.ofSeconds(DEFAULT_ATTEMPT_SECONDS),
) {
    private companion object {
        const val DEFAULT_ATTEMPT_SECONDS = 10L
    }
}

/** Lets Hibernate find the module's rows next to the application's own entities. */
internal class RatesEntityPackages : ImportBeanDefinitionRegistrar {
    override fun registerBeanDefinitions(
        importingClassMetadata: AnnotationMetadata,
        registry: BeanDefinitionRegistry,
    ) {
        AutoConfigurationPackages.register(registry, "com.eolentislabs.eolent.rates.infrastructure")
    }
}

/**
 * The Rates module: its tables (`db/eolent-modules/rates`), the clients of the sources, the two load jobs with the
 * `targetDays` calendar, the lookup other modules use (`ExchangeRates`) and the operations. The jobs run where the jobs
 * module is installed.
 */
@AutoConfiguration(after = [EolentUnitOfWorkAutoConfiguration::class, EolentHttpAutoConfiguration::class])
@EnableConfigurationProperties(RatesProperties::class)
@Import(RatesEntityPackages::class, ExchangeRatesController::class)
public class RatesAutoConfiguration {
    @Bean
    public fun eolentRatesSchema(): ModuleSchema = ModuleSchema("rates")

    @Bean
    @ConditionalOnMissingBean(ExchangeRateStore::class)
    public fun eolentExchangeRateStore(em: EntityManager): ExchangeRateStore = JpaExchangeRateStore(em)

    @Bean
    @ConditionalOnMissingBean(FetchedFiles::class)
    public fun eolentRatesFetchedFiles(dataSource: DataSource): FetchedFiles = JdbcFetchedFiles(JdbcClient.create(dataSource))

    @Bean
    @ConditionalOnMissingBean
    public fun eolentCnbRateSource(
        clients: EolentHttpClients,
        properties: RatesProperties,
    ): CnbRateSource = CnbRateSource(client(clients, "rates-cnb", "Rates.Cnb.BaseAddress", properties))

    @Bean
    @ConditionalOnMissingBean
    public fun eolentEcbRateSource(
        clients: EolentHttpClients,
        properties: RatesProperties,
    ): EcbRateSource = EcbRateSource(client(clients, "rates-ecb", "Rates.Ecb.BaseAddress", properties))

    @Bean
    @ConditionalOnMissingBean
    @Suppress("LongParameterList") // What a load needs: the sources, the stores and the platform's services.
    public fun eolentRateLoader(
        sources: List<RateSource>,
        files: FetchedFiles,
        store: ExchangeRateStore,
        unit: UnitOfWork,
        ids: IdGenerator,
        settings: Settings,
        clock: ObjectProvider<Clock>,
        audit: ObjectProvider<AuditTrail>,
    ): RateLoader {
        // The source's own days: no tenant's holiday override changes when a list is published.
        val calendars = WorkingDayCalendars(listOf(targetDays()), HolidayOverrides.NONE)
        return RateLoader(
            sources,
            files,
            store,
            unit,
            ids,
            clock.getIfAvailable { Clock.systemUTC() },
            audit.ifAvailable,
            { settings.string(SOURCES_SETTING) },
            { source, date -> calendars.isWorkingDay(source.calendar, date) },
        )
    }

    @Bean
    @ConditionalOnMissingBean
    public fun eolentRateReader(
        store: ExchangeRateStore,
        settings: Settings,
    ): RateReader = RateReader(store) { settings.string(SOURCES_SETTING) }

    @Bean
    public fun eolentRatesCnbLoad(loader: RateLoader): JobRegistration = load("Rates.Cnb.Load", Source.CNB, loader)

    @Bean
    public fun eolentRatesEcbLoad(loader: RateLoader): JobRegistration = load("Rates.Ecb.Load", Source.ECB, loader)

    @Bean
    public fun eolentRatesTargetDays(): CalendarRegistration = targetDays()

    private fun targetDays() = CalendarRegistration(TargetDays.CALENDAR, TargetDays::isOpen)

    // The day asked for is the day of the run's occurrence (or of the manual start) where the source is.
    private fun load(
        job: String,
        source: Source,
        loader: RateLoader,
    ) = JobRegistration(job, EolentJob { context -> loader.load(source, LocalDate.ofInstant(context.scheduledAt, source.zone)) })

    private fun client(
        clients: EolentHttpClients,
        name: String,
        setting: String,
        properties: RatesProperties,
    ) = clients.client(name) {
        baseAddressSetting = setting
        checkAddresses = true
        attemptTimeout = properties.attemptTimeout
    }
}
