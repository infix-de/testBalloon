import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.TestSuite
import de.infix.testBalloon.framework.core.disable
import de.infix.testBalloon.framework.core.invocation
import de.infix.testBalloon.framework.core.testPlatform
import de.infix.testBalloon.framework.core.testScope
import de.infix.testBalloon.framework.core.testSuite
import kotlin.time.Duration.Companion.minutes

private val latestAgpVersion = projectCatalogVersion("android.gradle.plugin.latest")
private val earliestAgpVersion = projectCatalogVersion("android.gradle.plugin.earliest")

private val latestAgpKotlinVersion = projectCatalogVersion("android.gradle.plugin.latest.kotlin")

private val latestKotlinVersion = projectCatalogVersion("org.jetbrains.kotlin.latest.release")
private val earliestKotlinVersion = projectCatalogVersion("org.jetbrains.kotlin.base")

val AndroidTests by testSuite(
    testConfig = TestConfig
        .disableIfAndroidSdkIsUnavailable()
        .disableIfPackageLockFilesUpdateRequested()
        .invocation(TestConfig.Invocation.Sequential)
        .testScope(isEnabled = true, timeout = 24.minutes)
) {
    class Configuration(val agpVersion: String, val appKotlinVersions: List<String?>, val gradleVersion: String?) {
        val gradleVersionName = "Gradle ${gradleVersion ?: "default"}"
        val gradleBaseTemplate = listOfNotNull(gradleVersion?.let { "base-gradle-$it" })
    }

    val configurations = listOf<Configuration>(
        Configuration(
            agpVersion = latestAgpVersion,
            // AGP 9 cannot handle Kotlin versions above its default version.
            appKotlinVersions = listOf(latestAgpKotlinVersion),
            gradleVersion = null
        ),
        Configuration(
            agpVersion = earliestAgpVersion,
            appKotlinVersions = listOf(latestKotlinVersion, earliestKotlinVersion),
            gradleVersion = "9.5.1"
        )
    )

    for (configuration in configurations) {
        with(configuration) {
            testSuite("With $gradleVersionName") {
                testSuite("Android App") {
                    for (kotlinVersion in appKotlinVersions) {
                        test(
                            projectBaseName = "android-app",
                            kotlinVersion = kotlinVersion,
                            agpVersion = agpVersion,
                            baseTemplates = gradleBaseTemplate
                        )
                    }
                }

                testSuite("KMP with Android Library") {
                    for (kotlinVersion in listOf(latestKotlinVersion, earliestKotlinVersion)) {
                        test(
                            projectBaseName = "android-kmp-library",
                            kotlinVersion = kotlinVersion,
                            agpVersion = agpVersion,
                            baseTemplates = gradleBaseTemplate
                        )
                    }
                }
            }
        }
    }

    testSuite("Host-side suites not run") {
        val project = TestProject(
            projectTestSuite = this,
            projectBaseName = "android-app-suites-not-run",
            baseTemplates = listOf("base-google", "android-app"),
            versions = mapOf(
                "org.jetbrains.kotlin" to latestAgpKotlinVersion,
                "android.gradle.plugin" to latestAgpVersion
            )
        )
        val taskPath = ":testDebugUnitTest"
        val failureMessage = "$taskPath did not run this module's TestBalloon test suites."

        fun TestProject.Execution.check(expectSuccess: Boolean, expectedResults: Set<String>) {
            // The tests report before the task fails, so results are present in either case.
            val actualResults = Regex("""##LOG\((\w+) – """).findAll(stdout).map { it.groupValues[1] }.toSet()

            check((exitCode == 0) == expectSuccess) { "Unexpected exit code $exitCode\n" + stdoutStderr() }
            check(failureMessage in stderr != expectSuccess) { "Unexpected failure message state\n" + stdoutStderr() }
            check(actualResults == expectedResults) {
                "Expected results $expectedResults, actual results $actualResults\n" + stdoutStderr()
            }
        }

        val jupiterResult = "Jupiter"
        val testBalloonResult = "Android" // the platform name reported by 'SimpleSuite'

        test("fails without the vintage engine") {
            project.gradleExecution(taskPath)
                .check(expectSuccess = false, expectedResults = setOf(jupiterResult))
        }

        test("succeeds with the vintage engine") {
            project.gradleExecution(taskPath, "-PvintageEngine=true")
                .check(expectSuccess = true, expectedResults = setOf(jupiterResult, testBalloonResult))
        }

        test("succeeds if a filter is present") {
            project.gradleExecution(taskPath, "--tests", "com.example.JupiterTests")
                .check(expectSuccess = true, expectedResults = setOf(jupiterResult))
        }

        test("succeeds if the check is disabled") {
            project.gradleExecution(taskPath, "-PtestBalloon.failOnSuitesNotRun=false")
                .check(expectSuccess = true, expectedResults = setOf(jupiterResult))
        }
    }
}

private fun TestSuite.test(
    projectBaseName: String,
    kotlinVersion: String?,
    agpVersion: String,
    baseTemplates: List<String> = emptyList()
) {
    val project =
        TestProject(
            projectTestSuite = this,
            projectBaseName = projectBaseName,
            projectVariantName = if (kotlinVersion == null) "-A$agpVersion" else "-A$agpVersion-K$kotlinVersion",
            baseTemplates = listOf("base-google") + baseTemplates,
            versions = mapOf("org.jetbrains.kotlin" to (kotlinVersion ?: ""), "android.gradle.plugin" to agpVersion)
        )

    test("AGP $agpVersion, Kotlin ${kotlinVersion ?: "default"}") {
        for (taskName in project.testTaskNames()) {
            val taskExecution = project.gradleExecution(":$taskName")

            if (taskExecution.nativeTaskHasFailedExpectedly(taskName)) {
                println("$testElementPath: $taskName – SKIPPED")
                continue
            }

            if (taskName.startsWith("pixel2")) {
                check(taskExecution.checkedStdout().contains("Finished 1 tests on pixel2")) {
                    "$taskName did not produce 'Finished 1 tests on pixel2':\n" +
                        taskExecution.stdoutStderr()
                }
            } else {
                val taskResults = taskExecution.logMessages()
                check(taskResults.size == 1) {
                    "$taskName was expected to produce 1 result, but produced ${taskResults.size}:\n" +
                        "\tactual results:\n${taskResults.asIndentedText(indent = "\t\t")}\n" +
                        taskExecution.stdoutStderr()
                }
            }
            println("$testElementPath: $taskName – OK")
        }
    }
}

private fun TestConfig.disableIfAndroidSdkIsUnavailable() =
    if (testPlatform.environment("ANDROID_HOME") == null) disable() else this
