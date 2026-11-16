import buildLogic.base.robolectricJdkVersion

plugins {
    id("buildLogic.kotlin.android-application")
    id("de.infix.testBalloon")
    id("org.jetbrains.kotlin.plugin.compose")
}

tapmoc {
    java(robolectricJdkVersion())
}

android {
    namespace = "org.example.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    buildFeatures {
        compose = true
    }

    defaultConfig {
        applicationId = "org.example.android"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        @Suppress("UnstableApiUsage")
        testOptions {
            animationsDisabled = true

            unitTests.isIncludeAndroidResources = true

            // Required for Robolectric with JDK >= 17
            // https://robolectric.org/getting-started/#running-with-java-17-and-higher
            unitTests.all {
                it.jvmArgs(
                    "--add-opens=java.base/java.lang=ALL-UNNAMED",
                    "--add-opens=java.base/java.util=ALL-UNNAMED",
                    "--add-opens=java.base/java.io=ALL-UNNAMED",
                    "--add-opens=java.base/java.net=ALL-UNNAMED",
                    "--add-opens=java.base/java.security=ALL-UNNAMED",
                    "--add-opens=java.base/java.text=ALL-UNNAMED",
                    "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
                    "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
                    "--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED"
                )
            }

            managedDevices {
                localDevices {
                    create("pixel2api30") {
                        // Use device profiles you typically see in Android Studio.
                        device = "Pixel 2"
                        // Use only API levels 27 and higher.
                        apiLevel = 30
                        // To include Google services, use "google".
                        systemImageSource = "aosp"
                    }
                }
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1,LICENSE*.md}"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
        }
    }
}

dependencies {
    // Specify the Compose BOM with a version definition
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    testImplementation(composeBom)
    androidTestImplementation(composeBom)

    // Material Design 3
    implementation("androidx.compose.material3:material3")

    // required for host-side tests with TestBalloon outside this project:
    //     testImplementation("de.infix.testBalloon:testBalloon-framework-core:${testBalloonVersion}")
    // instead of this project-internal dependency:
    testImplementation(projects.testBalloonFrameworkCore)
    testImplementation(libs.junit.junit4)
    testImplementation("androidx.compose.ui:ui-test-junit4:1.10.0")
    // required for host-side tests with TestBalloon outside this project:
    //     testImplementation("de.infix.testBalloon:testBalloon-integration-robolectric:${testBalloonVersion}")
    // instead of this project-internal dependency:
    testImplementation(projects.testBalloonIntegrationRobolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.org.jetbrains.kotlin.test) // for assertions only

    // required for device-side tests with TestBalloon outside this project:
    //     implementation("de.infix.testBalloon:testBalloon-framework-core:${testBalloonVersion}")
    // instead of this project-internal dependency:
    androidTestImplementation(projects.testBalloonFrameworkCore)
    androidTestImplementation(libs.androidx.test.runner)

    // Test rules and transitive dependencies:
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // Needed for createComposeRule(), but not for createAndroidComposeRule<YourActivity>():
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
