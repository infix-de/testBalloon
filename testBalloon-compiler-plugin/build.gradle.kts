@file:Suppress("UnstableApiUsage")

import buildLogic.base.compilerPluginId
import buildLogic.base.frameworkCoreArtifactId
import buildLogic.base.kotlinCompilerPluginMinimumVersion
import buildLogic.base.rootGroup
import org.jetbrains.kotlin.compiler.plugin.devkit.BetaAndRc
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

plugins {
    alias(libs.plugins.org.jetbrains.kotlin.multiplatform.latest.release)
    alias(libs.plugins.org.jetbrains.kotlin.compiler.plugin.devkit.functional.test.publishing)
    alias(libs.plugins.org.jetbrains.kotlin.compiler.plugin.devkit.compiler.plugin)
    id("buildLogic.base.publishing") // order-dependent, must be applied after Kotlin plugins
}

group = rootGroup

description = "TestBalloon compiler plugin"

tapmoc {
    kotlin(kotlinCompilerPluginMinimumVersion())
}

pluginDevKit {
    componentRegistrar = "de.infix.testBalloon.compilerPlugin.TestBalloonComponentRegistrar"
    commandLineProcessor = "de.infix.testBalloon.compilerPlugin.TestBalloonCommandLineProcessor"

    cliVersions(min = kotlinCompilerPluginMinimumVersion(), betaAndRc = BetaAndRc.LATEST)
    useLatestBootstrap()
    testAgainst("2.5.20-Beta1") // Really means "include this version"

    versionHierarchy {
        split("2.3.0")
        split("2.3.20")
        split("2.4.0")
        split("2.4.20")
        split("2.5.20-dev-6363")
    }

    companionLibrary("$rootGroup:testBalloon-framework-shared:$version")

    generateTestsEnabled = false
}

buildConfig {
    buildConfigField("String", "PROJECT_VERSION", "\"$version\"")
    buildConfigField("String", "PROJECT_ROOT_GROUP", "\"$rootGroup\"")
    buildConfigField("String", "PROJECT_FRAMEWORK_CORE_ARTIFACT_ID", "\"$frameworkCoreArtifactId\"")
    buildConfigField("String", "PROJECT_COMPILER_PLUGIN_ID", "\"$compilerPluginId\"")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xcontext-parameters")
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation("$rootGroup:testBalloon-framework-shared:$version")
            }
        }
    }
}

configureDiagnosticsTask()

@Suppress("NewApi")
private fun Project.configureDiagnosticsTask() {
    val taskName = "sourceSetDiagnostics"

    tasks.register(taskName) {
        group = "help"
        description = "Shows diagnostics for the source set topology"

        val testSourceSetsDiagram = provider {
            project.extensions.findByType(KotlinProjectExtension::class.java)?.let { kotlin ->
                val sourceSets = kotlin.sourceSets.filter { "Main" in it.name }

                buildString {
                    appendLine()
                    appendLine("Diagram for display on https://mermaid.live/")
                    appendLine()
                    appendLine("classDiagram")
                    for (sourceSet in sourceSets) {
                        appendLine("    class ${sourceSet.name}")
                    }
                    for (sourceSet in sourceSets) {
                        for (dependsOnSourceSet in sourceSet.dependsOn.map { it.name }) {
                            appendLine("    $dependsOnSourceSet <|-- ${sourceSet.name}")
                        }
                    }
                }
            }
        }

        doLast {
            testSourceSetsDiagram.orNull?.let { print(it) }
        }
    }
}
