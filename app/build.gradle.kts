plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.jadwalsekolah"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.jadwalsekolah"
        minSdk = 29
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    // Kunci tanda tangan tetap, supaya APK versi baru bisa menimpa versi lama tanpa uninstall.
    signingConfigs {
        create("shared") {
            storeFile = file("jadwal.keystore")
            storePassword = "android"
            keyAlias = "jadwal"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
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
