plugins {
    kotlin("jvm") version "2.0.21"
    application
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

sourceSets {
    main {
        kotlin.srcDirs(
            "src/main/kotlin",
            // v1.3(WallpaperService) 시절 엔진 — WFF 에서는 쓰지 않지만 동작 기준을
            // 비교·검수할 수 있게 legacy/ 에 그대로 두고 미리보기에서만 컴파일한다.
            "../legacy/v1-engine/com/kkabi/pokewatchface/core",
        )
    }
}

application {
    mainClass.set("com.kkabi.pokewatchface.preview.MainKt")
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    useJUnit()
}
