package com.snapsort.app.domain.model

/**
 * Built-in screenshot categories. The [name] is what gets stored
 * in `screenshots.category`; unknown stored values fall back to
 * null (unclassified) rather than crashing.
 *
 * Low-confidence results never land in a wrong category: the
 * classifier returns a null category and the screenshot is filed
 * in the virtual "Needs review" folder instead (see
 * `BuiltInFolders`). [OTHER] is a real, confident verdict ("none
 * of the specific categories fit").
 */
enum class ScreenshotCategory {
    RECEIPT,
    MONEY_TRANSFER,
    ADDRESS,
    NOTE,
    CHAT,
    CODE_TICKET,
    OTHER;

    companion object {
        fun fromStored(value: String?): ScreenshotCategory? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}
