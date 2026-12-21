plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
}

group = "com.github.dougray"
version = providers.gradleProperty("KIT_VERSION").orNull ?: System.getenv("KIT_VERSION") ?: "0.1.0-SNAPSHOT"

android {
    namespace = "com.dugcanlift.liftocr"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    // PhotoPreparation and PhotoRecipeText. compileOnly, as :liftmap does, so the
    // published POM names no liftcore artifact: every app that links liftocr
    // already depends on liftcore by its own JitPack module coordinate, and that
    // copy is the one loaded at run time.
    compileOnly(project(":liftcore"))
    testImplementation(project(":liftcore"))
    androidTestImplementation(project(":liftcore"))
    implementation(libs.tesseract4android)
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}

// SharedOcrFilesTest and NoNetworkTest read the assets and sources off disk.
tasks.withType<Test>().configureEach {
    inputs.files(fileTree("src/main/assets"), fileTree("src/main/kotlin"), fileTree("src/androidTest/assets"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

publishing {
    publications {
        create<MavenPublication>("release") {
            artifactId = "liftocr"
            afterEvaluate { from(components["release"]) }
        }
    }
}
