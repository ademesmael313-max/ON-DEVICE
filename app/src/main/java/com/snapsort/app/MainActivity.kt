package com.snapsort.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapsort.app.core.data.preferences.UserPreferencesRepository
import com.snapsort.app.core.data.work.ClassificationScheduler
import com.snapsort.app.core.data.work.OcrScheduler
import com.snapsort.app.core.data.work.ScanScheduler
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

    @Inject
    lateinit var scanScheduler: ScanScheduler

    @Inject
    lateinit var ocrScheduler: OcrScheduler

    @Inject
    lateinit var classificationScheduler: ClassificationScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // App-open catch-up check: coalesced with any pending scan,
        // and resumable — already-indexed media ids are skipped.
        if (com.snapsort.app.core.common.MediaPermission.hasAnyAccess(this)) {
            scanScheduler.enqueueScan()
            ocrScheduler.enqueueOcr()
            classificationScheduler.enqueueClassification()
        }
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
