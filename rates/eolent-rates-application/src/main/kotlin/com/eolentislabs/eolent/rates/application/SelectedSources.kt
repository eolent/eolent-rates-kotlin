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

/** The first source a comma-separated list names, or null when it names none. */
public fun defaultSource(value: String): Source? = ids(value).firstNotNullOfOrNull(Source::fromId)
