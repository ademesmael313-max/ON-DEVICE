package com.snapsort.app.domain.model

/**
 * One search result: the [screenshot] plus its FTS [snippet]
 * (recognized-text excerpt with `[`/`]` markers around matches,
 * empty for filtered browsing without a text query).
 */
data class SearchHit(
    val screenshot: Screenshot,
    val snippet: String
)
