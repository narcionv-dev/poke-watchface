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
            // 앱과 똑같은 엔진(순수 코틀린)을 그대로 컴파일해 미리보기에 쓴다
            "../app/src/main/java/com/kkabi/pokewatchface/core",
        )
    }
}

application {
    mainClass.set("com.kkabi.pokewatchface.preview.MainKt")
}
