import buildLogic.base.junitPlatformJdkVersion
import buildLogic.base.versionFromCatalog
import buildLogic.kotlin.allTargets
import buildLogic.kotlin.enableAbiValidation

plugins {
    id("buildLogic.base.dokka")
    id("buildLogic.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("de.infix.testBalloon")
    id("buildLogic.base.publishing") // order-dependent, must be applied after Kotlin plugins
}

description = "Library supporting blocking code detection with the TestBalloon framework"

tapmoc {
    java(junitPlatformJdkVersion())
}

kotlin {
    enableAbiValidation()

    allTargets()

    android {
        namespace = "$group.integration.blockingDetection"
        compileSdk = versionFromCatalog("android-compileSdk").toInt()
    }

    sourceSets {
        commonMain {
            dependencies {
                api(projects.testBalloonFrameworkCore)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.org.jetbrains.kotlin.test) // for assertions only
            }
        }

        jvmMain {
            dependencies {
                implementation(libs.io.projectreactor.tools.blockhound)
                implementation(libs.org.jetbrains.kotlinx.coroutines.debug)
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            val javaLauncher = javaLauncher.orNull
            buildList {
                if (javaLauncher != null && javaLauncher.metadata.languageVersion >= JavaLanguageVersion.of(16)) {
                    // https://github.com/reactor/BlockHound/issues/33
                    add("-XX:+AllowRedefinitionToAddDeleteMethods")
                }
            }
        }
    )
}
