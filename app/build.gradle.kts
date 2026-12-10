plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.kkabi.pokewatchface"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kkabi.pokewatchface"
        minSdk = 30
        // 갤럭시 워치5(웨어OS 3.5~5) 사이드로딩 호환을 위해 targetSdk는 33으로 둔다.
        targetSdk = 33
        versionCode = 2
        versionName = "1.1"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    // 미리보기/아이콘 PNG는 이미 압축돼 있어 다시 압축하지 않는다.
    androidResources {
        noCompress += listOf("png")
    }
}

dependencies {
    implementation("androidx.wear.watchface:watchface:1.2.1")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    testImplementation("junit:junit:4.13.2")
}
