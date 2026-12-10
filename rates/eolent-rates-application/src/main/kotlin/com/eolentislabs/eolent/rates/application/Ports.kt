package com.eolentislabs.eolent.rates.application

import com.eolentislabs.eolent.rates.domain.ExchangeRate
import com.eolentislabs.eolent.rates.domain.PublishedList
import com.eolentislabs.eolent.rates.domain.Source
import java.time.Instant
import java.time.LocalDate

/** A source's outside service: the published file as it answers. */
public interface RateSource {
    public val source: Source

    /** The file for [date]; a source without a file per day answers its latest one. */
    public fun fetch(date: LocalDate): String

    /** The list in [body]; a [com.eolentislabs.eolent.rates.domain.MalformedListException] when it is none. */
    public fun parse(body: String): PublishedList
}

/**
 * The published files, shared by every tenant (L7): no tenant data. A file is kept under the day it was asked for.
 */
public interface FetchedFiles {
    public fun find(
        source: Source,
        requestedDate: LocalDate,
    ): String?

    /** Keeps [body] unless another run kept one first; answers what is kept. */
    public fun keep(
        source: Source,
        requestedDate: LocalDate,
        body: String,
        fetchedAt: Instant,
    ): String
}

/** The position of a rate in a list ordered by date, then source and currency. */
public data class RatePosition(
    val date: LocalDate,
    val source: String,
    val currency: String,
)

/** What a list keeps; an empty set keeps everything. */
public data class RateFilter(
    val dates: Set<LocalDate> = emptySet(),
    val sources: Set<String> = emptySet(),
    val currencies: Set<String> = emptySet(),
)

/** The rates of the current tenant. */
public interface ExchangeRateStore {
    public fun forDay(
        source: Source,
        date: LocalDate,
    ): List<ExchangeRate>

    public fun add(rate: ExchangeRate)

    public fun update(rate: ExchangeRate)

    /** Up to [limit] rates after [after], by date (newest first unless [ascending]), then source and currency. */
    public fun list(
        filter: RateFilter,
        ascending: Boolean,
        after: RatePosition?,
        limit: Int,
    ): List<ExchangeRate>

    public fun count(filter: RateFilter): Long

    /** The rate with the greatest date not after [date]. */
    public fun lastOnOrBefore(
        source: Source,
        currency: String,
        date: LocalDate,
    ): ExchangeRate?
}
