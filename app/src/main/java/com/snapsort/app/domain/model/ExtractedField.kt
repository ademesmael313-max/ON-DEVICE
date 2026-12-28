package com.snapsort.app.domain.model

/** Kinds of structured values extracted from recognized text. */
enum class ExtractedFieldType {
    ADDRESS,
    AMOUNT,
    DATE,
    PHONE_NUMBER,
    TRANSACTION_ID,
    EMAIL,
    URL,
    OTHER;

    companion object {
        fun fromStored(value: String?): ExtractedFieldType =
            entries.firstOrNull { it.name == value } ?: OTHER
    }
}

/**
 * One structured value pulled out of a screenshot's OCR text
 * (an address, an amount, a date...). Stored as [type] name +
 * raw [value]; recognized content never leaves the device.
 */
data class ExtractedField(
    val id: Long,
    val screenshotId: Long,
    val type: ExtractedFieldType,
    val value: String
)
