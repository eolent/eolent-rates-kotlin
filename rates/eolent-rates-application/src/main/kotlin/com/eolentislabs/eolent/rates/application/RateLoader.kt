package com.eolentislabs.eolent.rates.application

import com.eolentislabs.eolent.kernel.audit.AuditChanges
import com.eolentislabs.eolent.kernel.audit.AuditKind
import com.eolentislabs.eolent.kernel.audit.AuditTrail
import com.eolentislabs.eolent.kernel.ids.IdGenerator
import com.eolentislabs.eolent.kernel.outbox.Outbox
import com.eolentislabs.eolent.kernel.persistence.UnitOfWork
import com.eolentislabs.eolent.rates.domain.ExchangeRate
import com.eolentislabs.eolent.rates.domain.PublishedList
import com.eolentislabs.eolent.rates.domain.Source
import tools.jackson.databind.node.JsonNodeFactory
import tools.jackson.databind.node.ObjectNode
import java.time.Clock
import java.time.LocalDate
import java.util.Objects
import java.util.concurrent.locks.ReentrantLock

/** On a day its source publishes, the list of that day is not out yet (L5): the attempt fails and is repeated. */
public class RatesNotPublishedException(
    message: String,
) : RuntimeException(message)

/**
 * Loads the list a source published for a day into the current tenant (hub docs/prd/rates.md, L1 to L8). It upserts by
 * (date, source, currency), so it can be run again at any time.
 */
public class RateLoader(
    sources: List<RateSource>,
    private val files: FetchedFiles,
    private val store: ExchangeRateStore,
    private val unit: UnitOfWork,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val audit: AuditTrail?,
    /** The tenant's `Rates.Sources`, as stored. */
    private val selected: () -> String,
    /** Whether the source publishes on a day, whatever a tenant's holiday overrides say. */
    private val publishesOn: (Source, LocalDate) -> Boolean,
) {
    private val sources = sources.associateBy { it.source }

    // One call at a time per day and source in this instance, so tenants that run together make one call (L7).
    private val locks = Array(LOCKS) { ReentrantLock() }

    /** Loads the list of [date]; answers the number of rates added or changed. */
    public fun load(
        source: Source,
        date: LocalDate,
    ): Int {
        if (source !in selectedSources()) return 0
        val provider = checkNotNull(sources[source]) { "No client for the source ${source.id}." }
        val list = provider.parse(body(provider, date))
        if (list.date != date) {
            // The previous list is the answer for a day the source does not publish on (L4).
            if (!publishesOn(source, date)) return 0
            throw RatesNotPublishedException("The ${source.id} list of $date is not published yet; the source answers ${list.date}.")
        }
        return unit.run { outbox -> upsert(outbox, source, list) }
    }

    private fun selectedSources(): Set<Source> =
        selected()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { id ->
                checkNotNull(Source.fromId(id)) {
                    "$SOURCES_SETTING names an unknown source \"$id\"; the sources are ${Source.entries.joinToString { it.id }}."
                }
            }.toSet()

    private fun body(
        provider: RateSource,
        date: LocalDate,
    ): String {
        val source = provider.source
        files.find(source, date)?.let { return it }
        val lock = locks[Math.floorMod(Objects.hash(source, date), LOCKS)]
        lock.lockInterruptibly()
        try {
            files.find(source, date)?.let { return it }
            val body = provider.fetch(date)
            // Parsed before it is kept: a malformed answer is never the file of a day (L8).
            val published = provider.parse(body).date
            // On a publication day another day's list is not kept, so the next attempt sees a late publication.
            return if (published == date || !publishesOn(source, date)) files.keep(source, date, body, clock.instant()) else body
        } finally {
            lock.unlock()
        }
    }

    private fun upsert(
        outbox: Outbox,
        source: Source,
        list: PublishedList,
    ): Int {
        val stored = store.forDay(source, list.date).associateBy { it.currency }
        val now = clock.instant()
        var changed = 0
        for (published in list.rates) {
            val before = stored[published.currency]
            if (before == null) {
                val rate =
                    ExchangeRate(ids.next(), list.date, source, published.currency, published.amount, published.rate, now, now)
                store.add(rate)
                record(outbox, AuditKind.CREATE, rate, null)
            } else if (before.amount != published.amount || before.rate.compareTo(published.rate) != 0) {
                val rate = before.copy(amount = published.amount, rate = published.rate, updatedAt = now)
                store.update(rate)
                record(outbox, AuditKind.UPDATE, rate, before)
            } else {
                continue
            }
            changed++
        }
        return changed
    }

    private fun record(
        outbox: Outbox,
        kind: AuditKind,
        after: ExchangeRate,
        before: ExchangeRate?,
    ) {
        audit?.recordChange(
            outbox,
            MODULE,
            ENTITY,
            kind,
            after.id.toString(),
            AuditChanges.between(before?.let(::snapshot), snapshot(after)),
        )
    }

    private fun snapshot(rate: ExchangeRate): ObjectNode =
        JsonNodeFactory.instance
            .objectNode()
            .put("id", rate.id.toString())
            .put("date", rate.date.toString())
            .put("source", rate.source.id)
            .put("currency", rate.currency)
            .put("amount", rate.amount)
            // Without trailing zeros, so a rate read back with the column's scale is the same value.
            .put("rate", rate.rate.stripTrailingZeros())
            .put("createdAt", rate.createdAt.toString())

    public companion object {
        /** The setting that says which sources a tenant uses (S1). */
        public const val SOURCES_SETTING: String = "Rates.Sources"
        private const val MODULE = "rates"
        private const val ENTITY = "ExchangeRate"
        private const val LOCKS = 16
    }
}
