package com.eolentislabs.eolent.rates.domain

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** The rate of [amount] units of [currency] as [source] published it on [date] (hub docs/erd/rates.md). */
public data class ExchangeRate(
    val id: UUID,
    val date: LocalDate,
    val source: Source,
    val currency: String,
    val amount: Int,
    val rate: BigDecimal,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/** One row of a published list. The amount is kept as published, never divided away (L6). */
public data class PublishedRate(
    val currency: String,
    val amount: Int,
    val rate: BigDecimal,
)

/** A published list with the publication date it carries itself. */
public data class PublishedList(
    val date: LocalDate,
    val rates: List<PublishedRate>,
)

/** A file that is not the source's list (L8). */
public class MalformedListException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

private val CURRENCY = Regex("[A-Z]{3}")
private const val MAX_SCALE = 6
private const val MAX_INTEGER_DIGITS = 12

internal fun malformed(
    message: String,
    cause: Throwable? = null,
): Nothing = throw MalformedListException(message, cause)

/** A row checked against what the table holds: nothing is rounded or cut on the way in. */
internal fun publishedRate(
    currency: String,
    amount: String,
    rate: String,
): PublishedRate {
    if (!CURRENCY.matches(currency)) malformed("Not a currency code: \"$currency\".")
    val units = amount.toIntOrNull()?.takeIf { it > 0 } ?: malformed("Not an amount: \"$amount\".")
    val value =
        rate.toBigDecimalOrNull()?.takeIf {
            it.signum() > 0 && it.scale() <= MAX_SCALE && it.precision() - it.scale() <= MAX_INTEGER_DIGITS
        } ?: malformed("Not a rate: \"$rate\".")
    return PublishedRate(currency, units, value)
}

internal fun publishedList(
    date: LocalDate,
    rates: List<PublishedRate>,
): PublishedList {
    if (rates.isEmpty()) malformed("The list of $date has no rate.")
    if (rates.map { it.currency }.toSet().size != rates.size) {
        malformed("The list of $date names a currency twice.")
    }
    return PublishedList(date, rates)
}
