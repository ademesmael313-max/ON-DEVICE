package com.snapsort.app.core.common

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Photo-access state, per Android version:
 *
 * - [FULL]: all photos readable — `READ_EXTERNAL_STORAGE` (≤ API 32)
 *   or `READ_MEDIA_IMAGES` (API 33+).
 * - [PARTIAL]: API 34+ "selected photos" access via
 *   `READ_MEDIA_VISUAL_USER_SELECTED`. The app stays useful: scans
 *   index only the selected screenshots and never deletes index
 *   entries for photos it simply cannot see.
 * - [DENIED]: no access, but the user can still be asked (never
 *   asked yet, or the system rationale applies).
 * - [PERMANENTLY_DENIED]: no access and the system will no longer
 *   show the dialog ("don't ask again"); only Settings can help.
 */
enum class MediaAccessState {
    FULL,
    PARTIAL,
    DENIED,
    PERMANENTLY_DENIED
}

/**
 * Single source of truth for MediaStore photo permissions.
 * Manifest declares `READ_MEDIA_IMAGES` plus
 * `READ_EXTERNAL_STORAGE` (maxSdk 32) plus
 * `READ_MEDIA_VISUAL_USER_SELECTED` (no-op pre-34).
 */
object MediaPermission {

    /** Primary permission for this API level. */
    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    /** Partial-access permission, API 34+ only; null below that. */
    fun partialAccessPermission(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        } else {
            null
        }

    /**
     * Permissions to hand to the system picker/rationale dialog.
     * On API 34+ requesting both lets the user choose full access
     * or selected photos in one dialog.
     */
    fun permissionsToRequest(): Array<String> {
        val partial = partialAccessPermission()
        return if (partial != null) {
            arrayOf(requiredPermission(), partial)
        } else {
            arrayOf(requiredPermission())
        }
    }

    fun isFullAccessGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            requiredPermission()
        ) == PackageManager.PERMISSION_GRANTED

    fun isPartialAccessGranted(context: Context): Boolean {
        val partial = partialAccessPermission() ?: return false
        return ContextCompat.checkSelfPermission(
            context,
            partial
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasAnyAccess(context: Context): Boolean =
        isFullAccessGranted(context) || isPartialAccessGranted(context)

    /** Backwards-compatible alias: any usable access. */
    fun isGranted(context: Context): Boolean = hasAnyAccess(context)

    /**
     * Resolves the full state. [shouldShowRationale] comes from
     * `ActivityCompat.shouldShowRequestPermissionRationale`;
     * [hasRequestedBefore] is persisted by the caller (DataStore)
     * so "never asked" is not mistaken for "permanently denied".
     */
    fun accessState(
        context: Context,
        shouldShowRationale: Boolean,
        hasRequestedBefore: Boolean
    ): MediaAccessState = when {
        isFullAccessGranted(context) -> MediaAccessState.FULL
        isPartialAccessGranted(context) -> MediaAccessState.PARTIAL
        !hasRequestedBefore -> MediaAccessState.DENIED
        shouldShowRationale -> MediaAccessState.DENIED
        else -> MediaAccessState.PERMANENTLY_DENIED
    }

    /** Unwraps a Compose/context chain to the hosting Activity. */
    fun findActivity(context: Context?): Activity? {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return current as? Activity
    }
}
