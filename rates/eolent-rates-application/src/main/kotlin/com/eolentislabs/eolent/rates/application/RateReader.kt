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
) : ExchangeRates {
    public fun list(
        filter: RateFilter,
        ascending: Boolean,
        after: RatePosition?,
        limit: Int,
    ): List<ExchangeRate> = store.list(filter, ascending, after, limit)

    public fun count(filter: RateFilter): Long = store.count(filter)

    /** The last rate published on or before [date], never a guess. */
    public fun last(
        source: Source,
        currency: String,
        date: LocalDate,
    ): ExchangeRate? = store.lastOnOrBefore(source, currency, date)

    override fun onDate(
        source: String,
        currency: String,
        date: LocalDate,
    ): ExchangeRateOnDate? {
        val rate = Source.fromId(source)?.let { last(it, currency.uppercase(Locale.ROOT), date) } ?: return null
        return ExchangeRateOnDate(rate.date, rate.source.id, rate.currency, rate.amount, rate.rate)
    }
}
