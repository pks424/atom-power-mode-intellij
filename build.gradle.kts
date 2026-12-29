plugins {
    java
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "com.pks424"
version = "0.4.0"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    intellijPlatform {
        local(providers.gradleProperty("ideaPath"))
        bundledPlugin("org.jetbrains.plugins.terminal")
        bundledModule("intellij.terminal.frontend")
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release = 25   // IntelliJ 2026.3 클래스가 Java 25 로 되어 있다
}

intellijPlatform {
    buildSearchableOptions = false
    instrumentCode = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "263"          // 시험해 본 버전(2026.3)부터
            untilBuild = provider { null }
        }
    }
}
