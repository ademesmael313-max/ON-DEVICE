package com.snapsort.app.core.data.local.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.snapsort.app.core.data.local.entity.ScreenshotEntity
import com.snapsort.app.core.data.local.entity.ScreenshotFts

/**
 * Full-text search over [ScreenshotFts]. User input is sanitized by
 * [buildFtsQuery] before it reaches MATCH, so FTS syntax characters
 * in the query can never break the query or leak into SQL.
 */
@Dao
interface ScreenshotFtsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: ScreenshotFts)

    @Query("DELETE FROM screenshots_fts WHERE rowid = :screenshotId")
    suspend fun deleteByScreenshotId(screenshotId: Long)

    @Query(
        "SELECT s.* FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE f MATCH :ftsQuery ORDER BY s.dateTakenMillis DESC"
    )
    fun search(ftsQuery: String): Flow<List<ScreenshotEntity>>

    @Query(
        "SELECT s.* FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE f MATCH :ftsQuery ORDER BY s.dateTakenMillis DESC"
    )
    suspend fun searchOnce(ftsQuery: String): List<ScreenshotEntity>

    @Query(
        "SELECT s.* FROM screenshots s " +
            "INNER JOIN screenshots_fts f ON f.rowid = s.id " +
            "WHERE f MATCH :ftsQuery ORDER BY s.dateTakenMillis DESC"
    )
    fun pagingSearch(ftsQuery: String): PagingSource<Int, ScreenshotEntity>
}

/**
 * Builds a safe FTS4 MATCH expression from raw user input.
 * Keeps letters, digits, and spaces; drops FTS operators
 * (" * : ^ etc.); wraps each token as a prefix query.
 * Returns null when there is nothing searchable.
 */
fun buildFtsQuery(raw: String): String? {
    val tokens = raw
        .replace(Regex("[\"*:^()\\-\\+@]"), " ")
        .split(Regex("\\s+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { token ->
            // Quote the token so it is treated as a literal phrase fragment.
            "\"" + token.replace("\"", "") + "\"*"
        }
    if (tokens.isEmpty()) return null
    return tokens.joinToString(separator = " ")
}
