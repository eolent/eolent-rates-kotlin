package com.eolentislabs.eolent.rates.application

import com.eolentislabs.eolent.rates.domain.Source

/** The setting that says which sources a tenant uses (S1). */
public const val SOURCES_SETTING: String = "Rates.Sources"

/** The sources of a comma-separated list, in the order written; an id that is none of them is refused. */
public fun selectedSources(value: String): List<Source> =
    value
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .map { id ->
            checkNotNull(Source.fromId(id)) {
                "$SOURCES_SETTING names an unknown source \"$id\"; the sources are ${Source.entries.joinToString { it.id }}."
            }
        }
