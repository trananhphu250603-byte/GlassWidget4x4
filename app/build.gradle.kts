plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.glasswidget.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.glasswidget.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 10
        versionName = "10.0"
    }

    signingConfigs {
        create("fixedKey") {
            storeFile = file("widgetpro-release.jks")
            storePassword = "widgetpro2026"
            keyAlias = "widgetpro"
            keyPassword = "widgetpro2026"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("fixedKey")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixedKey")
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

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
