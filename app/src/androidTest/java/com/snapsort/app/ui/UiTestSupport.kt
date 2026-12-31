package com.snapsort.app.ui

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.snapsort.app.MainActivity
import com.snapsort.app.R
import com.snapsort.app.core.data.local.SnapSortDatabase
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Shared helpers for Compose flow tests.
 *
 * App state is reset by force-stopping the target process and
 * deleting its index/DataStore files before relaunch (the test
 * process is a different package, so it survives). Permissions
 * are driven through the shell (`pm grant/revoke`), and seeded
 * screenshots are real MediaStore images so the genuine scan →
 * OCR → classify pipeline produces the data under test.
 */
object UiTestSupport {

    val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    val targetContext: Context get() = instrumentation.targetContext

    val device: UiDevice get() = UiDevice.getInstance(instrumentation)

    val packageName: String get() = targetContext.packageName

    fun stringRes(id: Int): String = targetContext.getString(id)

    private fun shell(command: String) {
        device.executeShellCommand(command)
    }

    /**
     * Fresh-install state: app stopped, index + preferences wiped,
     * media permissions revoked (flags cleared so dialogs show).
     *
     * @param mediaPermission full-access permission to grant
     *   (from MediaPermission.requiredPermission()), or null.
     * @param partialAccess grant "selected photos" only (API 34+).
     * @param notificationsGranted pre-grant POST_NOTIFICATIONS.
     */
    fun resetAppState(
        mediaPermission: String? = null,
        partialAccess: Boolean = false,
        notificationsGranted: Boolean = true
    ) {
        shell("am force-stop $packageName")
        Thread.sleep(300)

        val context = targetContext
        runCatching { context.deleteDatabase(SnapSortDatabase.DATABASE_NAME) }
        runCatching { File(context.filesDir, "datastore").deleteRecursively() }
        runCatching { File(context.filesDir, "no_backup").deleteRecursively() }

        fun setPermission(permission: String, granted: Boolean) {
            runCatching { shell("pm clear-permission-flags $permission $packageName") }
            shell("pm ${if (granted) "grant" else "revoke"} $packageName $permission")
        }

        setPermission(Manifest.permission.READ_MEDIA_IMAGES, false)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            setPermission(Manifest.permission.READ_EXTERNAL_STORAGE, false)
            setPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, false)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            setPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED, false)
        }
        setPermission(Manifest.permission.POST_NOTIFICATIONS, notificationsGranted)

        if (mediaPermission != null) {
            setPermission(mediaPermission, true)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                setPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE, true)
            }
        }
        if (partialAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            setPermission(
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                true
            )
        }
    }

    /** Removes screenshots seeded by earlier tests from MediaStore. */
    fun deleteSeededScreenshots() {
        val resolver = targetContext.contentResolver
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val selection = "${MediaStore.Images.Media.DISPLAY_NAME} LIKE 'Screenshot_seed_%'"
        resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    cursor.getLong(idColumn)
                )
                runCatching { resolver.delete(uri, null, null) }
            }
        }
    }

    /**
     * Inserts a synthetic screenshot (bold black text on white)
     * into DCIM/Screenshots. The app's own scanner/OCR pipeline
     * picks it up exactly like a real screenshot.
     */
    fun seedScreenshot(name: String, lines: List<String>) {
        val context = targetContext
        val resolver = context.contentResolver
        val bitmap = renderTextBitmap(lines)
        try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(
                    MediaStore.Images.Media.DATE_ADDED,
                    System.currentTimeMillis() / 1000
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DCIM}/Screenshots"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                } else {
                    @Suppress("DEPRECATION")
                    put(MediaStore.Images.Media.DATA, screenshotFile(name).absolutePath)
                }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                screenshotFile(name).outputStream().use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore insert failed for $name")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.openOutputStream(uri)?.use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                }
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun screenshotFile(name: String): File {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
            "Screenshots"
        )
        dir.mkdirs()
        return File(dir, name)
    }

    private fun renderTextBitmap(lines: List<String>): Bitmap {
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(Color.WHITE) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 76f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var y = 240f
        lines.forEach { line ->
            canvas.drawText(line, 70f, y, paint)
            y += 140f
        }
        return bitmap
    }

    /**
     * Clicks a button in a *system* permission dialog (different
     * process, so UiAutomator). Returns false when no dialog with
     * any label appears within the timeout.
     */
    fun clickSystemDialogButton(vararg labels: String, timeoutMs: Long = 8_000): Boolean {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadline) {
            for (label in labels) {
                val byText = device.findObject(By.text(label))
                if (byText != null) {
                    byText.click()
                    return true
                }
                val byDesc = device.findObject(By.desc(label))
                if (byDesc != null) {
                    byDesc.click()
                    return true
                }
            }
            Thread.sleep(200)
        }
        return false
    }
}

/** Waits until a node containing [text] exists (substring match). */
fun ComposeContentTestRule.waitUntilTextExists(text: String, timeoutMs: Long = 20_000) {
    waitUntil(timeoutMillis = timeoutMs) {
        onAllNodesWithText(text, substring = true)
            .fetchSemanticsNodes()
            .isNotEmpty()
    }
}

fun ComposeContentTestRule.waitUntilTextExists(resId: Int, timeoutMs: Long = 20_000) {
    waitUntilTextExists(UiTestSupport.stringRes(resId), timeoutMs)
}

/** Waits until a node with the given content description exists. */
fun ComposeContentTestRule.waitUntilDescExists(resId: Int, timeoutMs: Long = 20_000) {
    val description = UiTestSupport.stringRes(resId)
    waitUntil(timeoutMillis = timeoutMs) {
        onAllNodesWithContentDescription(description)
            .fetchSemanticsNodes()
            .isNotEmpty()
    }
}

/** Waits until a node with this exact content description exists. */
fun ComposeContentTestRule.waitUntilDescEquals(description: String, timeoutMs: Long = 30_000) {
    waitUntil(timeoutMillis = timeoutMs) {
        onAllNodesWithContentDescription(description)
            .fetchSemanticsNodes()
            .isNotEmpty()
    }
}

/**
 * Launches MainActivity manually so tests can reset state and seed
 * data before the first frame (createAndroidComposeRule launches
 * too early for that). Close the returned scenario in @After.
 */
fun launchMainActivity(): ActivityScenario<MainActivity> =
    ActivityScenario.launch(MainActivity::class.java)

/**
 * Drives onboarding to Home assuming media access is already
 * granted (shell) and notifications are pre-granted: Skip → Allow
 * (answered immediately) → wait for the first scan to finish →
 * Browse. The scan wait is generous because OCR runs for real.
 */
fun ComposeContentTestRule.driveOnboardingToHomeAfterScan(scanTimeoutMs: Long = 180_000) {
    onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_skip)).performClick()
    waitUntilTextExists(R.string.onboarding_privacy_title)
    onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_privacy_continue))
        .performClick()
    waitUntilTextExists(R.string.onboarding_scan_done, timeoutMs = scanTimeoutMs)
    onNodeWithText(UiTestSupport.stringRes(R.string.onboarding_browse)).performClick()
    waitUntilDescExists(R.string.nav_home_content_description)
}
