import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 모든 빌드가 같은 키로 서명되게 함 (덮어 설치 시 데이터 유지)
val sharedKeyText = file("debug.keystore.b64")
val sharedKeyFile = layout.buildDirectory.file("shared-debug.keystore").get().asFile
if (sharedKeyText.exists()) {
    sharedKeyFile.parentFile.mkdirs()
    sharedKeyFile.writeBytes(
        Base64.getMimeDecoder().decode(sharedKeyText.readText().trim())
    )
}

android {
    namespace = "com.ss2ux.audioconverter"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.ss2ux.audioconverter"
        minSdk = 29
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"

        // FFmpegKit AAR이 제공하는 ABI만 사용
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        getByName("debug") {
            if (sharedKeyText.exists()) {
                storeFile = sharedKeyFile
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        // 네이티브 라이브러리 로딩 실패 방지
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.documentfile:documentfile:1.0.1")

    // FFmpegKit maintained (audio = libmp3lame 포함)
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.9")
}
