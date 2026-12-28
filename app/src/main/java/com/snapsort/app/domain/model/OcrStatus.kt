package com.snapsort.app.domain.model

/**
 * OCR pipeline state for a screenshot row. Persisted in Room as the
 * enum [name]; unknown stored values fall back to [PENDING] so an
 * older/newer app version can never crash the mapper.
 */
enum class OcrStatus {
    /** Discovered, OCR not run yet. */
    PENDING,

    /** OCR currently running (transient; reset on process death). */
    PROCESSING,

    /** OCR finished; [Screenshot.ocrText] is populated. */
    DONE,

    /** OCR attempted and failed; retry is allowed. */
    FAILED;

    companion object {
        fun fromStored(value: String?): OcrStatus =
            entries.firstOrNull { it.name == value } ?: PENDING
    }
}
