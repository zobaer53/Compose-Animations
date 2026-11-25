plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.zobaer53.composeanimations"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.zobaer53.composeanimations"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // One line per demo; also add it to Demos.kt.
    implementation(project(":demos:forgetpassword"))
    implementation(project(":demos:dailycheckin"))
    implementation(project(":demos:lookback"))

    implementation(libs.androidx.activity.compose)

    // The README cover (src/debug) draws the characters directly.
    debugImplementation(project(":characters:dog"))
    debugImplementation(project(":characters:sprout"))
    debugImplementation(project(":characters:stormcloud"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
