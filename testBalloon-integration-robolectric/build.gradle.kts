import buildLogic.base.robolectricJdkVersion
import buildLogic.kotlin.enableAbiValidation

plugins {
    id("buildLogic.base.dokka")
    id("buildLogic.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("de.infix.testBalloon")
    id("buildLogic.base.publishing") // order-dependent, must be applied after Kotlin plugins
}

description = "Library supporting Robolectric with the TestBalloon framework"

tapmoc {
    java(robolectricJdkVersion())
}

kotlin {
    enableAbiValidation()

    android {
        namespace = "$group.integration.robolectric"
        //noinspection GradleDependency
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        withHostTestBuilder {} // Suppresses the warning "Unused Kotlin Source Sets"
    }

    sourceSets {
        androidMain {
            dependencies {
                api(projects.testBalloonFrameworkCore)
                api(libs.org.robolectric)
                implementation(libs.org.jetbrains.kotlin.reflect)
            }
        }

        named("androidHostTest") {
            dependencies {
                implementation(libs.org.jetbrains.kotlin.test) // for assertions and specific JUnit 4 tests
                implementation(libs.junit.junit4)
                implementation(libs.androidx.test.core)
                implementation(libs.org.jetbrains.kotlinx.coroutines.android)
            }
        }
    }
}
