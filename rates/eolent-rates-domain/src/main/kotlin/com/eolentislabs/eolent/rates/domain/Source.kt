package com.eolentislabs.eolent.rates.domain

import java.time.ZoneId

/** A publisher of reference rates (hub docs/prd/rates.md section 3). */
public enum class Source(
    /** The id the settings, the API and the tables use. */
    public val id: String,
    /** The time zone the source's dates and job are in. */
    public val zone: ZoneId,
    /** The calendar of the days the source publishes on. */
    public val calendar: String,
) {
    /** The Czech National Bank: CZK per `amount` units of a currency. */
    CNB("cnb", ZoneId.of("Europe/Prague"), "workingDays:CZ"),

    /** The European Central Bank: units of a currency per 1 EUR. */
    ECB("ecb", ZoneId.of("Europe/Berlin"), TargetDays.CALENDAR),
    ;

    public companion object {
        public fun fromId(id: String): Source? = entries.firstOrNull { it.id == id }
    }
}
