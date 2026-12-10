plugins {
    // WFF 워치페이스는 리소스 전용 APK 다 — Kotlin/Java 플러그인을 쓰지 않는다.
    id("com.android.application")
}

android {
    namespace = "com.kkabi.pokewatchface"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kkabi.pokewatchface"
        // WFF v2 의 최소 사양은 Wear OS 4(API 33). 갤럭시 워치5(Wear OS 5)는 그 위에서 돈다.
        minSdk = 33
        targetSdk = 34
        versionCode = 5
        versionName = "2.0-wff-base"
    }

    buildTypes {
        debug {
            // WFF 번들은 코드가 없어야 한다. R8(축소)을 켜면 남는 클래스(R)가 지워져
            // classes.dex 자체가 만들어지지 않는다 — WFF 샘플들도 같은 이유로 켜 둔다.
            isMinifyEnabled = true
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    // WFF 번들에는 어떤 코드도 들어가면 안 된다 — BuildConfig 클래스도 만들지 않는다
    // (이 옵션을 켜 두면 classes.dex 가 생겨 WFF 검증에서 걸린다).
    buildFeatures {
        buildConfig = false
    }

    // 도트 스프라이트·글리프 PNG 는 이미 압축돼 있어 다시 압축하지 않는다.
    androidResources {
        noCompress += listOf("png")
    }
}

dependencies {
    // 앱 코드는 없고, WFF 패키지 검사(res/raw/watchface.xml ↔ drawable-nodpi)만 단위 테스트로 돈다.
    testImplementation("junit:junit:4.13.2")
}
