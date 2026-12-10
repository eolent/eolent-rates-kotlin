package com.eolentislabs.eolent.rates.application

import com.eolentislabs.eolent.rates.domain.Source

/** The setting that says which sources a tenant uses (S1). */
public const val SOURCES_SETTING: String = "Rates.Sources"

private fun ids(value: String): List<String> = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }

/** The sources of a comma-separated list, in the order written; an id that is none of them is refused. */
public fun selectedSources(value: String): List<Source> =
    ids(value).distinct().map { id ->
        checkNotNull(Source.fromId(id)) {
            "$SOURCES_SETTING names an unknown source \"$id\"; the sources are ${Source.entries.joinToString { it.id }}."
        }
    }

/**
 * The source that answers when a reader names none: the first of the list. Null when the list names none or holds an
 * unknown id: a read answers "no rate" then, never a guess and never a server error.
 */
public fun defaultSource(value: String): Source? {
    val sources = ids(value).map(Source::fromId)
    return if (sources.any { it == null }) null else sources.firstOrNull()
}
