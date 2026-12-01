plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val trackingUrl = providers.environmentVariable("WHEELSEYE_TRACKING_URL").orElse("").get()
val escapedTrackingUrl = trackingUrl.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.nitin.wheelseyetracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nitin.wheelseyetracker"
        minSdk = 23
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
    }

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        buildConfigField("String", "DEFAULT_TRACKING_URL", "\"$escapedTrackingUrl\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// Rebuild with refreshed WheelsEye artwork and WebView tracking updates.
