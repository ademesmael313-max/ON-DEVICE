plugins {
    alias(libs.plugins.android.application)
    // Classic KGP application: AGP 9 built-in Kotlin triggers a KSP
    // type-resolution bug (MissingType on Room entities) — see
    // android.builtInKotlin=false in gradle.properties.
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.baselineprofile)
}

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Release signing keys live in keystore.properties (gitignored, local
// only). Without it, release builds stay unsigned (CI, local checks).
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.snapsort.app"
    // API 37.1: current AndroidX libraries (Compose 1.13.1) require
    // compileSdk 37.1+. targetSdk stays 36, Play's minimum for updates.
    // Old-DSL minor form (android.newDsl=false, see gradle.properties).
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.snapsort.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Debuggable, unobfuscated, no shrink: fastest iteration.
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            applicationIdSuffix = ".debug"
        }
        release {
            // R8 is the minifier behind isMinifyEnabled in AGP 8.x.
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        // Exported Room schemas live in app/schemas/ and are served
        // as androidTest assets for MigrationTestHelper.
        getByName("androidTest") {
            assets.srcDirs("$projectDir/schemas")
        }
    }

    buildFeatures {
        compose = true
        // Generates BuildConfig (incl. DEBUG) used to gate the
        // debug-only component gallery.
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Baseline Profiles: one merged profile for all variants, generated
// on demand with :app:generateBaselineProfile (needs a device) and
// committed under src/main/generated/baselineProfiles.
baselineProfile {
    mergeIntoMain = true
    saveInSrc = true
}

// Room schema export: generated JSON schemas land in app/schemas/
// (checked into git) and drive the migration tests.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // AndroidX core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.splashscreen)

    // Lifecycle + Navigation
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    // Compose (BOM-managed)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    // DI
    implementation(libs.hilt.android)
    implementation(libs.androidx.workmanager)
    implementation(libs.androidx.hilt.work)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.hilt.compiler)

    // Data: Room + DataStore + Coroutines
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    // Images
    implementation(libs.coil.compose)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.billing)
    // Installs the generated Baseline Profile on first launch.
    implementation(libs.androidx.profileinstaller)

    // Tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
    // Phase 5 spike only (benchmark harness; not in the app APK).
    androidTestImplementation(libs.tesseract4android)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    // Compose UI tests (onboarding / search / folders flows).
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.uiautomator)
    debugImplementation(libs.compose.ui.test.manifest)
}
