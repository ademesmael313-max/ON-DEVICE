package com.snapsort.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.navigation.SnapSortNavHost
import com.snapsort.app.navigation.HomeDestination
import com.snapsort.app.navigation.OnboardingDestination
import com.snapsort.app.core.ui.theme.ProvideReducedMotion
import com.snapsort.app.core.ui.theme.SnapSortTheme
import com.snapsort.app.core.ui.theme.rememberEffectiveReducedMotion
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single-activity host. Theme and reduced-motion preferences are
 * collected here so the whole tree re-themes without recreating
 * the activity.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by userPreferencesRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = com.snapsort.app.domain.model.ThemeMode.SYSTEM)
            val reducedMotionMode by userPreferencesRepository.reducedMotionMode
                .collectAsStateWithLifecycle(initialValue = com.snapsort.app.domain.model.ReducedMotionMode.SYSTEM)
            val onboardingCompleted by userPreferencesRepository.onboardingCompleted
                .collectAsStateWithLifecycle(initialValue = false)
            val effectiveReducedMotion = rememberEffectiveReducedMotion(reducedMotionMode)

            SnapSortTheme(themeMode = themeMode) {
                ProvideReducedMotion(effectiveReducedMotion = effectiveReducedMotion) {
                    val startDestination: Any = if (onboardingCompleted) {
                        HomeDestination
                    } else {
                        OnboardingDestination
                    }
                    SnapSortNavHost(startDestination = startDestination)
                }
            }
        }
    }
}
