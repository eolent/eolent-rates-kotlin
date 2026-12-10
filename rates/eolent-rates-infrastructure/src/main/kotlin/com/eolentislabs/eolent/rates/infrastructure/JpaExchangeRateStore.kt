package com.eolentislabs.eolent.rates.infrastructure

import com.eolentislabs.eolent.rates.application.ExchangeRateStore
import com.eolentislabs.eolent.rates.application.RateFilter
import com.eolentislabs.eolent.rates.application.RatePosition
import com.eolentislabs.eolent.rates.domain.ExchangeRate
import com.eolentislabs.eolent.rates.domain.Source
import jakarta.persistence.EntityManager
import java.time.LocalDate

/** The rates on JPA, over the application's [EntityManager]. Every statement is confined to the current tenant. */
public class JpaExchangeRateStore(
    private val em: EntityManager,
) : ExchangeRateStore {
    override fun forDay(
        source: Source,
        date: LocalDate,
    ): List<ExchangeRate> =
        em
            .createQuery("select r from ExchangeRateRow r where r.date = :date and r.source = :source", ExchangeRateRow::class.java)
            .setParameter("date", date)
            .setParameter("source", source.id)
            .resultList
            .map(::toRate)

    override fun add(rate: ExchangeRate) {
        em.persist(
            ExchangeRateRow(
                rate.id,
                rate.date,
                rate.source.id,
                rate.currency,
                rate.amount,
                rate.rate,
                rate.createdAt,
                rate.updatedAt,
            ),
        )
    }

    override fun update(rate: ExchangeRate) {
        val row = checkNotNull(em.find(ExchangeRateRow::class.java, rate.id)) { "No exchange rate ${rate.id}." }
        row.amount = rate.amount
        row.rate = rate.rate
        row.updatedAt = rate.updatedAt
    }

    override fun list(
        filter: RateFilter,
        ascending: Boolean,
        after: RatePosition?,
        limit: Int,
    ): List<ExchangeRate> {
        val conditions = conditions(filter).toMutableMap()
        if (after != null) {
            val beyond = if (ascending) ">" else "<"
            conditions[
                "(r.date $beyond :afterDate or (r.date = :afterDate and " +
                    "(r.source > :afterSource or (r.source = :afterSource and r.currency > :afterCurrency))))",
            ] = listOf("afterDate" to after.date, "afterSource" to after.source, "afterCurrency" to after.currency)
        }
        val order = " order by r.date ${if (ascending) "asc" else "desc"}, r.source asc, r.currency asc"
        val query = em.createQuery("select r from ExchangeRateRow r${where(conditions.keys)}$order", ExchangeRateRow::class.java)
        conditions.values.flatten().forEach { (name, value) -> query.setParameter(name, value) }
        return query.setMaxResults(limit).resultList.map(::toRate)
    }

    override fun count(filter: RateFilter): Long {
        val conditions = conditions(filter)
        val query = em.createQuery("select count(r) from ExchangeRateRow r${where(conditions.keys)}", Long::class.javaObjectType)
        conditions.values.flatten().forEach { (name, value) -> query.setParameter(name, value) }
        return query.singleResult
    }

    override fun lastOnOrBefore(
        source: Source,
        currency: String,
        date: LocalDate,
    ): ExchangeRate? =
        em
            .createQuery(
                "select r from ExchangeRateRow r where r.source = :source and r.currency = :currency and r.date <= :date " +
                    "order by r.date desc",
                ExchangeRateRow::class.java,
            ).setParameter("source", source.id)
            .setParameter("currency", currency)
            .setParameter("date", date)
            .setMaxResults(1)
            .resultList
            .firstOrNull()
            ?.let(::toRate)

    // Each condition with the parameters it names.
    private fun conditions(filter: RateFilter): Map<String, List<Pair<String, Any>>> =
        buildMap {
            if (filter.dates.isNotEmpty()) put("r.date in :dates", listOf("dates" to filter.dates))
            if (filter.sources.isNotEmpty()) put("r.source in :sources", listOf("sources" to filter.sources))
            if (filter.currencies.isNotEmpty()) put("r.currency in :currencies", listOf("currencies" to filter.currencies))
        }

    private fun where(conditions: Collection<String>): String =
        if (conditions.isEmpty()) "" else " where " + conditions.joinToString(" and ")

    private fun toRate(row: ExchangeRateRow): ExchangeRate =
        ExchangeRate(
            row.id,
            row.date,
            checkNotNull(Source.fromId(row.source)),
            row.currency,
            row.amount,
            row.rate,
            row.createdAt,
            row.updatedAt,
        )
}
