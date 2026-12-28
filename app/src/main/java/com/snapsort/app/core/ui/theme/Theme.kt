package com.snapsort.app.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.snapsort.app.domain.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = SnapSortPrimaryLight,
    onPrimary = SnapSortOnPrimaryLight
)

private val DarkColorScheme = darkColorScheme(
    primary = SnapSortPrimaryDark,
    onPrimary = SnapSortOnPrimaryDark
)

/**
 * App theme. Dynamic color is used on Android 12+; the static
 * fallback palette keeps older devices consistent.
 */
@Composable
fun SnapSortTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme ->
            dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !darkTheme ->
            dynamicLightColorScheme(context)
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SnapSortTypography,
        content = content
    )
}
