package com.snapsort.app.domain.model

/**
 * Reduced-motion preference. SYSTEM follows the device animator
 * scale; ON/OFF override it explicitly.
 */
enum class ReducedMotionMode {
    SYSTEM,
    ON,
    OFF;

    companion object {
        fun fromStored(value: String?): ReducedMotionMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
