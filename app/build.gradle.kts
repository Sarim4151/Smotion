plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.sarim.smotion"
    compileSdk = 35
    System.getenv("SMOTION_NDK_VERSION")?.takeIf { it.isNotBlank() }?.let {
        ndkVersion = it
    }

    defaultConfig {
        applicationId = "com.sarim.smotion"
        minSdk = 26
        targetSdk = 35
        versionCode = 227
        versionName = "16.1.3"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        create("smotionPersistent") {
            storeFile = file("signing/smotion-update.keystore")
            storePassword = System.getenv("SMOTION_STORE_PASSWORD") ?: "smotion-update-key-2026"
            keyAlias = System.getenv("SMOTION_KEY_ALIAS") ?: "smotion"
            keyPassword = System.getenv("SMOTION_KEY_PASSWORD") ?: "smotion-update-key-2026"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("smotionPersistent")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("smotionPersistent")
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

    buildFeatures {
        compose = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.11.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // v11.2 Jetpack Media3 Hardware-Accelerated GPU Transformer Export Pipeline
    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    implementation("androidx.media3:media3-common:1.5.1")

    // On-device LiteRT-LM for free local .litertlm script understanding
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.19.1")

    // On-device AI Subject Segmentation for clean Auto-PNG cutouts
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")

    // Built-in 100% Offline Human AI Voice Generator (Sherpa-ONNX: Kokoro-82M & Piper VITS + Gradium Phonon TTS via JNA)
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar", "*.jar"))))
    implementation("org.apache.commons:commons-compress:1.26.2")
    implementation("net.java.dev.jna:jna:5.17.0@aar")
}
