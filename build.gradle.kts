import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = "elpollo"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

dependencies {
    intellijPlatform {
        local(providers.gradleProperty("studioPath"))
        bundledPlugins("org.jetbrains.android", "Git4Idea", "intellij.testRunner.plugin")
        pluginVerifier()
    }
    testImplementation(kotlin("stdlib"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.13.4")
}

java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }
kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_25 } }

intellijPlatform {
    buildSearchableOptions = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "262"
            untilBuild = provider { null }
        }
    }
    pluginVerification { ides { local(providers.gradleProperty("studioPath")) } }
}

tasks.runIde {
    // Sandbox: bez čarobnjaka i pitanja pri prvom pokretanju.
    jvmArgs("-Ddisable.android.first.run=true", "-Didea.trust.all.projects=true", "-Didea.initially.ask.config=never")
    jvmArgs("-Djb.consents.confirmation.enabled=false", "-Dide.show.tips.on.startup.default.value=false")
    // ./gradlew runIde -Pproject=/put/do/projekta -Pidle=20 -PlongBuild=15
    providers.gradleProperty("project").orNull?.let { args(it) }
    providers.gradleProperty("idle").orNull?.let { systemProperty("irina.hani.idle.seconds", it) }
    providers.gradleProperty("longBuild").orNull?.let { systemProperty("irina.hani.long.build.seconds", it) }
}

// Painteri ne zavise od IDE-a, pa testovi rade samo sa JDK-om i pišu PNG-ove u build/renders.
tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
    systemProperty("renders", layout.buildDirectory.dir("renders").get().asFile.path)
}
