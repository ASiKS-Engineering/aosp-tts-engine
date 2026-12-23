plugins {
    id("com.android.application")
}

android {
    namespace = "com.asiks.tts"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.asiks.tts"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        ndk {
            // The head unit is a Raspberry Pi 5.
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources {
        // The models are read straight from the APK.
        noCompress += "onnx"
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
}
