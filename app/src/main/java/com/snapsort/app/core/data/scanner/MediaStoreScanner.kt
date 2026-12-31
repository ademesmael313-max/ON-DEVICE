package com.snapsort.app.core.data.scanner

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.snapsort.app.core.common.IoDispatcher
import com.snapsort.app.core.data.preferences.normalizeScreenshotFolder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

/** One MediaStore image row, mapped for indexing (originals untouched). */
data class DiscoveredImage(
    val mediaStoreId: Long,
    val contentUri: String,
    val displayName: String,
    val dateTakenMillis: Long,
    val dateAddedMillis: Long,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val relativePath: String
)

/**
 * Read-only MediaStore access for gallery scanning.
 *
 * Screenshot detection is folder-based, which is how every OEM
 * lays them out: `DCIM/Screenshots` (stock Android, Samsung,
 * Xiaomi...), `Pictures/Screenshots` (Pixel, Huawei...), plus any
 * folder the user adds. [discoverScreenshotFolders] finds folders
 * whose path contains "Screenshot" (case-insensitive LIKE), and
 * [queryImagesInFolders] streams image rows from the union of
 * detected and user folders in batches via a callback, so a
 * 5,000-image library never materializes as one giant list and a
 * killed scan loses at most the in-flight batch.
 *
 * API < 29 has no `RELATIVE_PATH`; there we fall back to `DATA`
 * absolute paths and normalize the internal-storage prefix away.
 * Nothing here ever writes to MediaStore (no deletes/moves).
 */
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    /**
     * Distinct folders (normalized relative paths) that look like
     * screenshot folders. Empty when none are found.
     *
     * Throws [IOException] when the MediaStore query itself fails
     * (null cursor / provider error): callers must abort rather
     * than treat a failed query as "no screenshots exist" — during
     * a scan that misreading would prune the whole index.
     */
    suspend fun discoverScreenshotFolders(): List<String> =
        withContext(ioDispatcher) {
            val projection = arrayOf(folderColumn())
            val selection = "${folderColumn()} LIKE ?"
            val selectionArgs = arrayOf("%Screenshot%")
            val folders = linkedSetOf<String>()
            val cursor = context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${folderColumn()} ASC"
            ) ?: throw IOException("MediaStore folder query returned no cursor")
            cursor.use {
                val index = cursor.getColumnIndex(folderColumn())
                if (index >= 0) {
                    while (cursor.moveToNext()) {
                        val raw = cursor.getString(index) ?: continue
                        normalizeScreenshotFolder(raw)?.let { folders.add(it) }
                    }
                }
            }
            folders.toList()
        }

    /**
     * Streams every image in [folders] (normalized relative paths)
     * in batches: [onBatch] is invoked on the IO dispatcher with at
     * most [batchSize] rows. Returns the total row count and the set
     * of media ids seen, which callers use for progress and for
     * deleted-file cleanup. Stops early if [onBatch] returns false.
     *
     * Throws [IOException] if the query fails (null cursor): the
     * caller must abort the whole scan — an empty seen-set from a
     * failed query would otherwise look like "every file deleted"
     * and prune the entire index.
     */
    suspend fun scanImagesInFolders(
        folders: Set<String>,
        batchSize: Int = DEFAULT_BATCH_SIZE,
        onBatch: suspend (List<DiscoveredImage>) -> Boolean
    ): ScanOutcome = withContext(ioDispatcher) {
        val normalized = folders.mapNotNull { normalizeScreenshotFolder(it) }.toSet()
        val (selection, args) = buildSelection(normalized)
        var total = 0
        val seenIds = mutableSetOf<Long>()
        var keepGoing = true

        val cursor = context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            PROJECTION + folderColumn(),
            selection,
            args,
            "${MediaStore.Images.Media.DATE_ADDED} ASC, ${MediaStore.Images.Media._ID} ASC"
        ) ?: throw IOException("MediaStore image query returned no cursor")
        cursor.use {
            total = cursor.count
            val batch = ArrayList<DiscoveredImage>(batchSize)
            while (keepGoing && cursor.moveToNext()) {
                mapRow(cursor)?.let { image ->
                    seenIds.add(image.mediaStoreId)
                    batch.add(image)
                    if (batch.size >= batchSize) {
                        keepGoing = onBatch(batch.toList())
                        batch.clear()
                    }
                }
            }
            if (keepGoing && batch.isNotEmpty()) {
                onBatch(batch.toList())
            }
        }
        ScanOutcome(totalCount = total, seenMediaStoreIds = seenIds)
    }

    /** Result of a streaming scan pass. */
    data class ScanOutcome(
        val totalCount: Int,
        val seenMediaStoreIds: Set<Long>
    )

    private fun folderColumn(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.RELATIVE_PATH
        } else {
            MediaStore.Images.Media.DATA
        }

    /**
     * Builds the folder-union selection. On API 29+ matches
     * `RELATIVE_PATH` prefixes; below, `DATA` absolute prefixes
     * under the internal storage root. With no folders configured
     * it falls back to the generic screenshot-path match.
     */
    private fun buildSelection(folders: Set<String>): Pair<String, Array<String>> {
        val column = folderColumn()
        val useData = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        val name = "image/%"
        if (folders.isEmpty()) {
            return "$column LIKE ? AND ${MediaStore.Images.Media.MIME_TYPE} LIKE ?" to
                arrayOf("%Screenshot%", name)
        }
        val conditions = folders.map { folder ->
            val prefix = if (useData) "/storage/emulated/0/$folder" else folder
            "$column LIKE ?"
        }
        val where = conditions.joinToString(separator = " OR ")
        val args = folders.map { folder ->
            val prefix = if (useData) "/storage/emulated/0/$folder" else folder
            "$prefix%"
        } + name
        return "($where) AND ${MediaStore.Images.Media.MIME_TYPE} LIKE ?" to args.toTypedArray()
    }

    private fun mapRow(cursor: android.database.Cursor): DiscoveredImage? {
        val idIndex = cursor.getColumnIndex(MediaStore.Images.Media._ID)
        if (idIndex < 0) return null
        val mediaStoreId = cursor.getLong(idIndex)
        if (mediaStoreId <= 0L) return null

        fun stringColumn(name: String): String =
            cursor.getColumnIndex(name).takeIf { it >= 0 }
                ?.let { cursor.getString(it) } ?: ""

        fun longColumn(name: String): Long =
            cursor.getColumnIndex(name).takeIf { it >= 0 }
                ?.let { cursor.getLong(it) } ?: 0L

        fun intColumn(name: String): Int =
            cursor.getColumnIndex(name).takeIf { it >= 0 }
                ?.let { cursor.getInt(it) } ?: 0

        val dateAddedSeconds = longColumn(MediaStore.Images.Media.DATE_ADDED)
        val dateTaken = longColumn(MediaStore.Images.Media.DATE_TAKEN)
        val uri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            mediaStoreId
        )
        return DiscoveredImage(
            mediaStoreId = mediaStoreId,
            contentUri = uri.toString(),
            displayName = stringColumn(MediaStore.Images.Media.DISPLAY_NAME),
            dateTakenMillis = if (dateTaken > 0) dateTaken else dateAddedSeconds * 1000L,
            dateAddedMillis = dateAddedSeconds * 1000L,
            width = intColumn(MediaStore.Images.Media.WIDTH),
            height = intColumn(MediaStore.Images.Media.HEIGHT),
            fileSizeBytes = longColumn(MediaStore.Images.Media.SIZE),
            relativePath = stringColumn(folderColumn())
        )
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 200
    }

    private val PROJECTION: Array<String> = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_ADDED,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
        MediaStore.Images.Media.SIZE
    )
}
