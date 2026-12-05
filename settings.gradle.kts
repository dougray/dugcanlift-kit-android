pluginManagement { repositories { gradlePluginPortal(); mavenCentral(); google() } }
plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        google()
        // Tesseract4Android publishes only through JitPack (not Maven Central), and only its
        // group is read from there: nothing else can resolve through this repository.
        maven("https://jitpack.io") { content { includeGroup("cz.adaptech.tesseract4android") } }
    }
}
rootProject.name = "dugcanlift-kit-android"
include(":liftcore")
// The street map (MapLibre): an Android library, so building it needs the Android SDK.
include(":liftmap")
// Tesseract on the device (Tesseract4Android, eng fast data): an Android library, apps only.
include(":liftocr")
