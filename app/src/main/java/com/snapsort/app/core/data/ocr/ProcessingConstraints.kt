package com.snapsort.app.core.data.ocr

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Why the OCR backlog is paused, if it is. */
enum class PauseReason {
    LOW_BATTERY,
    LOW_STORAGE
}

/**
 * Device-state gate for OCR work: the backlog pauses (without
 * failing) when the battery is nearly empty and not charging, or
 * when free storage drops below a safety floor — OCR results and
 * Room writes must never be what fills the last megabytes.
 * Threshold evaluation is pure and unit-tested.
 */
class ProcessingConstraints @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /** Current pause reason, or null when processing may proceed. */
    fun currentPauseReason(): PauseReason? {
        val batteryPercent = readBatteryPercent()
        val charging = readIsCharging()
        val freeBytes = readFreeStorageBytes()
        return evaluatePauseReason(
            batteryPercent = batteryPercent,
            isCharging = charging,
            availableBytes = freeBytes
        )
    }

    private fun readBatteryPercent(): Int {
        val sticky = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level < 0 || scale <= 0) return 100 // unknown: don't pause
        return level * 100 / scale
    }

    private fun readIsCharging(): Boolean {
        val sticky = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ) ?: return false
        val status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun readFreeStorageBytes(): Long = try {
        StatFs(Environment.getDataDirectory().path).availableBytes
    } catch (_: Exception) {
        Long.MAX_VALUE // unknown: don't pause
    }

    companion object {
        const val LOW_BATTERY_PERCENT = 15
        const val MIN_FREE_STORAGE_BYTES = 200L * 1024 * 1024 // 200 MB

        /** Pure threshold logic, shared by the gate and its tests. */
        fun evaluatePauseReason(
            batteryPercent: Int,
            isCharging: Boolean,
            availableBytes: Long
        ): PauseReason? = when {
            availableBytes < MIN_FREE_STORAGE_BYTES -> PauseReason.LOW_STORAGE
            batteryPercent < LOW_BATTERY_PERCENT && !isCharging ->
                PauseReason.LOW_BATTERY
            else -> null
        }
    }
}
