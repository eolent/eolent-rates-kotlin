package com.eolentislabs.eolent.rates.contracts

import java.math.BigDecimal
import java.time.LocalDate

/** The rate that applies on a day: the last one published on or before it, with the day it was published. */
public data class ExchangeRateOnDate(
    val date: LocalDate,
    /** `cnb` or `ecb`. */
    val source: String,
    val currency: String,
    /** The number of units of [currency] (`cnb`) the rate is for; 1 for `ecb`. */
    val amount: Int,
    /** `cnb`: CZK per [amount] units of [currency]. `ecb`: units of [currency] per 1 EUR. */
    val rate: BigDecimal,
)

/** What other modules may ask the Rates module (hub docs/prd/rates.md, Q3). They never read its tables. */
public interface ExchangeRates {
    /**
     * The last rate of [currency] published on or before [date] in the current tenant, or null. Without a [source]
     * (`cnb` or `ecb`) the first source of the tenant's `Rates.Sources` answers; null when that setting lists no source or
     * holds an unknown id.
     */
    public fun onDate(
        date: LocalDate,
        currency: String,
        source: String? = null,
    ): ExchangeRateOnDate?
}
