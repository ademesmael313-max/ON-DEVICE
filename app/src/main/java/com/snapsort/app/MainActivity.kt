package com.snapsort.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * Single-activity host. Theme and reduced-motion preferences are
 * collected here so the whole tree re-themes without recreating
 * the activity. The splash screen is held until the onboarding
 * preference's first DataStore emission, so returning users never
 * see a flash of the onboarding start destination.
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
        // Keep the splash screen up until the onboarding preference
        // has answered once. Without this, returning users briefly
        // see the onboarding start destination (initial `false`)
        // before DataStore emits the real value.
        val onboardingResolved = AtomicBoolean(false)
        installSplashScreen().setKeepOnScreenCondition { !onboardingResolved.get() }
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            try {
                userPreferencesRepository.onboardingCompleted.first()
            } catch (_: Exception) {
                // Never trap the user on the splash screen.
            } finally {
                onboardingResolved.set(true)
            }
        }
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
            // Null until DataStore's first emission: render a
            // neutral placeholder under the (still visible) splash
            // instead of guessing a start destination.
            val onboardingCompleted by userPreferencesRepository.onboardingCompleted
                .collectAsStateWithLifecycle(initialValue = null)
            val effectiveReducedMotion = rememberEffectiveReducedMotion(reducedMotionMode)

            SnapSortTheme(themeMode = themeMode) {
                ProvideReducedMotion(effectiveReducedMotion = effectiveReducedMotion) {
                    when (val completed = onboardingCompleted) {
                        null -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                        else -> {
                            val startDestination: Any = if (completed) {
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
    }
}
