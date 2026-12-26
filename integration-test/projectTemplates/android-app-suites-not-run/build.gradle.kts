plugins {
    id("com.android.application") version "{{version:android.gradle.plugin}}"
    id("com.gradleup.tapmoc") version "{{version:com.gradleup.tapmoc}}"
    id("de.infix.testBalloon") version "{{version:de.infix.testBalloon}}"
}

tapmoc {
    java("{{version:org.junit.jupiter.jdk}}".toInt())
    kotlin("{{version:org.jetbrains.kotlin}}")
}

android {
    namespace = "org.example.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "org.example.android"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    testImplementation("de.infix.testBalloon:testBalloon-framework-core:{{version:de.infix.testBalloon}}")
    testImplementation("junit:junit:{{version:junit.junit4}}")
    testImplementation("org.junit.jupiter:junit-jupiter-api:{{version:org.junit.jupiter}}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:{{version:org.junit.jupiter}}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:{{version:org.junit.jupiter}}")
    if (providers.gradleProperty("vintageEngine").orNull == "true") {
        testRuntimeOnly("org.junit.vintage:junit-vintage-engine:{{version:org.junit.jupiter}}")
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging { showStandardStreams = true }
}
