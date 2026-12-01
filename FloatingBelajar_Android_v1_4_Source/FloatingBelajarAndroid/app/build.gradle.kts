plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.ruangbelajar.floating"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.ruangbelajar.floating"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.4"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
