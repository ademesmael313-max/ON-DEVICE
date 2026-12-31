import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Macrobenchmark + Baseline Profile generation for SnapSort.
// This is a com.android.test module targeting :app; the
// androidx.baselineprofile plugin creates matching benchmark and
// nonMinified variants in both modules (profileable, R8 off for
// generation, debug-signed). Test sources live in src/main (a
// com.android.test module's tests ARE its main sources) and use
// implementation dependencies. Run benchmarks on a real device:
//
//   ./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest
//   ./gradlew :app:generateBaselineProfile   (device required)
//
// Scroll benchmarks assume onboarding is complete and screenshots
// are indexed; see docs at scripts/generate_screenshots.py to seed
// 5,000 screenshots into DCIM/Screenshots first.
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
    // Note: the androidx.benchmark Gradle plugin is for microbenchmark
    // library modules only — macrobenchmarks in a com.android.test
    // module do not need it; the baselineprofile plugin above creates
    // the matching benchmark/nonMinified variants.
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.snapsort.benchmark"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 28
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // com.android.test modules attach to the app under test.
    targetProjectPath = ":app"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.benchmark.junit4)
    implementation(libs.junit)
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
}
