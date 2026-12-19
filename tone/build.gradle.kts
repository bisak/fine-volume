plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.bisak.finevolume.tone"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.bisak.finevolume.tone"
        minSdk = 31
        targetSdk = 34
        versionCode = 1
        versionName = "1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}
