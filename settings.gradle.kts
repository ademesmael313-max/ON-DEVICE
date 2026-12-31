pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
// Auto-provisions the JDK 17 toolchain pinned in
// gradle/daemon-jvm.properties when no local JDK 17 is found
// (e.g. the machine default / Android Studio Gradle JVM is newer
// than the wrapper Gradle supports). Downloaded once into the Gradle
// user home; no-op when a suitable JDK already exists.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Phase 5 spike only: Tesseract4Android (androidTest benchmark).
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "SnapSort"
include(":app")
include(":benchmark")
