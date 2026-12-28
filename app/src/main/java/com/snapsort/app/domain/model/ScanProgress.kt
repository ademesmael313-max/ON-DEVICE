package com.snapsort.app.domain.model

/** Lifecycle of a library scan (persisted in DataStore). */
enum class ScanState {
    IDLE,
    SCANNING,
    PROCESSING,
    COMPLETED,
    FAILED;

    companion object {
        fun fromStored(value: String?): ScanState =
            entries.firstOrNull { it.name == value } ?: IDLE
    }
}

/**
 * Latest scan progress snapshot, persisted so the UI can show
 * "scanned 1,240 of 3,000" across process death. Counts only —
 * never any recognized text.
 */
data class ScanProgress(
    val state: ScanState = ScanState.IDLE,
    val scannedCount: Int = 0,
    val totalCount: Int = 0,
    val updatedAtMillis: Long = 0L
) {
    val fraction: Float
        get() = if (totalCount <= 0) {
            if (state == ScanState.COMPLETED) 1f else 0f
        } else {
            (scannedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        }

    companion object {
        val Idle = ScanProgress()
    }
}
