plugins {
    id("com.android.test") version "9.5.3"
    // Align AGP’s built-in Kotlin with the app’s Compose compiler.
    id("org.jetbrains.kotlin.android") apply false
}

android {
    namespace = "io.github.vimlinuz.benchmark"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    targetProjectPath = ":app"
    defaultConfig {
        minSdk = 29
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        create("benchmark") {
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}

dependencies {
    implementation("androidx.benchmark:benchmark-macro-junit4:1.5.0")
    implementation("androidx.test.uiautomator:uiautomator:2.3.0")
    implementation("androidx.test:runner:1.7.0")
}
