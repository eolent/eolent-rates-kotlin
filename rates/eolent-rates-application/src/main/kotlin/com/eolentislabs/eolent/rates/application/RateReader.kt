package com.eolentislabs.eolent.rates.application

import com.eolentislabs.eolent.rates.contracts.ExchangeRateOnDate
import com.eolentislabs.eolent.rates.contracts.ExchangeRates
import com.eolentislabs.eolent.rates.domain.ExchangeRate
import com.eolentislabs.eolent.rates.domain.Source
import java.time.LocalDate
import java.util.Locale

/** Reading the rates of the current tenant (Q1 to Q3). */
public class RateReader(
    private val store: ExchangeRateStore,
    /** The tenant's `Rates.Sources`, as stored. */
    private val selected: () -> String,
) : ExchangeRates {
    public fun list(
        filter: RateFilter,
        ascending: Boolean,
        after: RatePosition?,
        limit: Int,
    ): List<ExchangeRate> = store.list(filter, ascending, after, limit)

    public fun count(filter: RateFilter): Long = store.count(filter)

    /**
     * The last rate published on or before [date], never a guess. Without a [source] the first source of the tenant
     * answers; a tenant that uses none has no answer. An id that is no source is passed over here: the load refuses it
     * (S1), and a mistake in a setting is no reason for a read to fail.
     */
    public fun last(
        currency: String,
        date: LocalDate,
        source: Source?,
    ): ExchangeRate? {
        val from = source ?: defaultSource(selected()) ?: return null
        return store.lastOnOrBefore(from, currency.uppercase(Locale.ROOT), date)
    }

    override fun onDate(
        date: LocalDate,
        currency: String,
        source: String?,
    ): ExchangeRateOnDate? {
        val asked = source?.let { Source.fromId(it) ?: return null }
        val rate = last(currency, date, asked) ?: return null
        return ExchangeRateOnDate(rate.date, rate.source.id, rate.currency, rate.amount, rate.rate)
    }
}
