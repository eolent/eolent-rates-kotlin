package com.eolentislabs.eolent.rates.infrastructure

import com.eolentislabs.eolent.rates.application.FetchedFiles
import com.eolentislabs.eolent.rates.domain.Source
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.simple.JdbcClient
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate

/**
 * The table `rates_fetched_files`: an infrastructure table like the outbox, with no tenant (hub docs/erd/rates.md).
 * Called outside a unit of work, so the insert that loses a race ends in its own statement and the winner is read.
 */
public class JdbcFetchedFiles(
    private val jdbc: JdbcClient,
) : FetchedFiles {
    override fun find(
        source: Source,
        requestedDate: LocalDate,
    ): String? =
        jdbc
            .sql("select body from rates_fetched_files where source = :source and requested_date = :date")
            .param("source", source.id)
            .param("date", java.sql.Date.valueOf(requestedDate))
            .query(String::class.java)
            .optional()
            .orElse(null)

    override fun keep(
        source: Source,
        requestedDate: LocalDate,
        body: String,
        fetchedAt: Instant,
    ): String =
        try {
            jdbc
                .sql("insert into rates_fetched_files (source, requested_date, body, fetched_at) values (:source, :date, :body, :at)")
                .param("source", source.id)
                .param("date", java.sql.Date.valueOf(requestedDate))
                .param("body", body)
                .param("at", Timestamp.from(fetchedAt))
                .update()
            body
        } catch (exception: DuplicateKeyException) {
            find(source, requestedDate) ?: throw exception
        }
}
