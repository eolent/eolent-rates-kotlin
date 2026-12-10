package com.eolentislabs.eolent.rates.api

import com.eolentislabs.eolent.http.EolentHttpClients
import com.eolentislabs.eolent.rates.infrastructure.CnbRateSource
import com.eolentislabs.eolent.rates.infrastructure.EcbRateSource
import org.junit.jupiter.api.condition.EnabledIfSystemProperty
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertTrue

/** For a maintainer: the real sources still answer files the module reads. `-Peolent.live=true`; never in CI. */
@EnabledIfSystemProperty(named = "eolent.live", matches = "true")
class LiveSourcesTest {
    private val clients = EolentHttpClients()

    @Test
    fun `the CNB's list is read`() {
        val source =
            CnbRateSource(
                clients.client("cnb-live") {
                    baseUrl =
                        "https://www.cnb.cz/en/financial-markets/foreign-exchange-market/" +
                        "central-bank-exchange-rate-fixing/central-bank-exchange-rate-fixing"
                },
            )
        assertTrue(source.parse(source.fetch(LocalDate.now(source.source.zone))).rates.any { it.currency == "EUR" })
    }

    @Test
    fun `the ECB's list is read`() {
        val source = EcbRateSource(clients.client("ecb-live") { baseUrl = "https://www.ecb.europa.eu/stats/eurofxref" })
        assertTrue(source.parse(source.fetch(LocalDate.now(source.source.zone))).rates.any { it.currency == "USD" })
    }
}
