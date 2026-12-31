package com.snapsort.app.core.common

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Scan-progress notification permission (API 33+ runtime
 * permission). Below API 33 notifications need no runtime grant.
 * SnapSort asks once, when the first scan starts (onboarding
 * first-scan step, or Home when media access is granted
 * mid-session); declining never blocks scanning — progress just
 * stays in-app.
 */
object NotificationPermission {

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    /** True on API 33+ when the permission still needs asking for. */
    fun shouldRequest(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission(context)
}
