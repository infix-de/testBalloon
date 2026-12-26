package de.infix.testBalloon.framework.core.internal.integration

import de.infix.testBalloon.framework.core.Test
import de.infix.testBalloon.framework.core.TestCompartment
import de.infix.testBalloon.framework.core.TestElement
import de.infix.testBalloon.framework.core.TestExecutionReport
import de.infix.testBalloon.framework.core.TestSession
import de.infix.testBalloon.framework.core.TestSuite
import de.infix.testBalloon.framework.core.internal.EnvironmentBasedElementSelection
import de.infix.testBalloon.framework.core.internal.TestSetupReport
import de.infix.testBalloon.framework.core.internal.logDebug
import de.infix.testBalloon.framework.core.internal.testInfrastructureIsAndroidDevice
import de.infix.testBalloon.framework.core.withSingleThreadedDispatcher
import de.infix.testBalloon.framework.shared.internal.Constants
import de.infix.testBalloon.framework.shared.internal.InvokedByGeneratedCode
import de.infix.testBalloon.framework.shared.internal.ReportingMode
import de.infix.testBalloon.framework.shared.internal.TestBalloonInternalApi
import de.infix.testBalloon.framework.shared.internal.TestFrameworkDiscoveryResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import org.junit.experimental.categories.Category
import org.junit.internal.AssumptionViolatedException
import org.junit.runner.Description
import org.junit.runner.Runner
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunNotifier
import java.util.concurrent.ConcurrentHashMap

/**
 * The [Runner] interfacing with JUnit 4 (Android only).
 *
 * This class is registered via a `@RunWith`-annotated class by compiler-plugin-generated entry point code.
 * JUnit 4 will instantiate this class and invoke its methods.
 */
@TestBalloonInternalApi
@InvokedByGeneratedCode
public class TestBalloonJUnit4Runner(@Suppress("unused") testClass: Class<*>) : Runner() {
    internal val sessionDescription by lazy {
        // Trigger the framework's initialization by invoking the `testFrameworkDiscoveryResult` function
        // in the generated `JvmEntryPoint` class.
        // We don't need the actual result here.
        try {
            Class
                .forName(Constants.JVM_ENTRY_POINT_CLASS_NAME)
                .getMethod(Constants.JVM_DISCOVERY_RESULT_METHOD_NAME).invoke(null)
                as TestFrameworkDiscoveryResult
        } catch (throwable: Throwable) {
            throw TestBalloonInitializationError(
                "Could not access the test discovery result.\n" +
                    "\tPlease ensure that the correct version of the framework's compiler plugin was applied.",
                throwable
            )
        }

        TestSession.global.setUp(
            EnvironmentBasedElementSelection(),
            report = object : TestSetupReport() {
                override fun add(event: TestElement.Event) {
                    if (event is TestElement.Event.Finished && event.throwable != null) {
                        throw TestBalloonInitializationError(
                            "Could not configure ${event.element.testElementPath}",
                            event.throwable
                        )
                    }
                }
            }
        )

        TestSession.global.newPlatformDescription()
    }

    override fun getDescription(): Description = sessionDescription

    override fun run(notifier: RunNotifier): Unit = runBlocking {
        // Why are we running on Dispatchers.Default? Because otherwise, a nested runBlocking could hang the entire
        // system due to thread starvation. See https://github.com/Kotlin/kotlinx.coroutines/issues/3983

        @OptIn(ExperimentalCoroutinesApi::class)
        withSingleThreadedDispatcher {
            // Android's `TraceRunListener`, which is invoked by `RunNotifier`, requires each event's start and
            // finish notifications to be reported on the same thread.
            // Also, the Android test infrastructure uses `RunListener`s to finish activities. This should occur in
            // order, so we cannot not use any concurrency or delayed reporting here (like using
            // `SequencingExecutionReport`).

            TestSession.global.execute(
                report = object : TestExecutionReport() {
                    // An execution relaying each TestElement.Event to the JUnit 4 run notifier.

                    override suspend fun add(event: TestElement.Event) {
                        val element = event.element

                        // Let top-level suites appear directly under the session, skipping the compartment layer.
                        if (element is TestCompartment) return

                        val description = element.platformDescription

                        when (event) {
                            is TestElement.Event.Starting -> {
                                if (element.testElementIsEnabled) {
                                    log { "$description: $element starting" }
                                    when (element) {
                                        is TestSuite -> notifier.fireTestSuiteStarted(description)
                                        is Test -> notifier.fireTestStarted(description)
                                    }
                                } else {
                                    if (element is Test) {
                                        log { "$description: $element ignored" }
                                        notifier.fireTestIgnored(description)
                                    }
                                }
                            }

                            is TestElement.Event.Finished -> {
                                if (element.testElementIsEnabled) {
                                    val throwable = event.throwable
                                    log { "$description: $element finished, result=$throwable)" }
                                    when (throwable) {
                                        null -> {}

                                        // JUnit 4's own `ParentRunner` checks for this superclass, too.
                                        is AssumptionViolatedException ->
                                            notifier.fireTestAssumptionFailed(Failure(description, throwable))

                                        else -> notifier.fireTestFailure(Failure(description, throwable))
                                    }
                                    when (element) {
                                        is TestSuite -> notifier.fireTestSuiteFinished(description)
                                        is Test -> notifier.fireTestFinished(description)
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }
    }

    internal companion object {
        internal val testElementDescriptions = ConcurrentHashMap<TestElement, Description>()

        internal fun reset() {
            testElementDescriptions.clear()
        }
    }
}

/**
 * Returns a JUnit 4 [Description] for the test element, creating all descriptions for the hierarchy below.
 *
 * This function is internal for testing. Tests must call [TestBalloonJUnit4Runner.reset] in a `finally` block
 * after use.
 */
internal fun TestElement.newPlatformDescription(): Description = when (this) {
    is TestSuite -> {
        val displayName =
            when (TestSession.global.reportingMode) {
                ReportingMode.GradleIntellijIdeaWithoutNesting -> {
                    reportingCoordinates(mode = TestElement.DisplayNameMode.PathFullyQualified)
                }

                ReportingMode.GradleIntellijIdeaWithNesting -> {
                    reportingCoordinates(mode = TestElement.DisplayNameMode.ElementOnly)
                }

                ReportingMode.GradleFilesWithNesting,
                ReportingMode.Amper ->
                    testElementPath.elementReportingName

                ReportingMode.GradleIntellijIdeaLegacy,
                ReportingMode.GradleFilesWithoutNesting,
                ReportingMode.AndroidDevice ->
                    testElementPath.reportingNameFullyQualified
            }

        Description.createSuiteDescription(
            displayName.safeForDeviceSideTests(),
            testElementPath.internalId
        ).apply {
            val children = if (this@newPlatformDescription is TestSession) {
                // Let top-level suites appear directly under the session, skipping the compartment layer.
                testElementChildren.flatMap {
                    (it as TestCompartment).testElementChildren
                }
            } else {
                testElementChildren
            }
            children.forEach {
                if (it.isIncluded) {
                    // Create descriptions only for included elements: These will be used to count the
                    // total number of tests. If the number of executed tests is less than the number of
                    // descriptions created for tests, a test run failure will be reported.
                    addChild(it.newPlatformDescription())
                }
            }
        }
    }

    is Test -> {
        Description.createTestDescription(
            topLevelSuiteReportingName,
            when (TestSession.global.reportingMode) {
                ReportingMode.GradleIntellijIdeaWithoutNesting -> {
                    reportingCoordinates(mode = TestElement.DisplayNameMode.PathWithoutTopLevelPackage)
                }

                ReportingMode.GradleIntellijIdeaWithNesting -> {
                    reportingCoordinates(mode = TestElement.DisplayNameMode.ElementOnly)
                }

                ReportingMode.GradleFilesWithNesting,
                ReportingMode.Amper ->
                    testElementPath.elementReportingName

                ReportingMode.GradleIntellijIdeaLegacy,
                ReportingMode.GradleFilesWithoutNesting,
                ReportingMode.AndroidDevice ->
                    testElementPath.reportingNameBelowTopLevel
            }.safeForDeviceSideTests(),
            Category(TestBalloonJUnit4Runner::class) // Support JUnit 4 runner selection via 'includeCategories'.
        )
    }
}.also {
    TestBalloonJUnit4Runner.testElementDescriptions[this] = it
}

// Returns a suite or test name guarded against slashes, which are suspected to crash Android device-side tests.
private fun String.safeForDeviceSideTests() = if (testInfrastructureIsAndroidDevice) replace('/', '⧸') else this

internal val TestElement.platformDescription: Description
    get() = checkNotNull(TestBalloonJUnit4Runner.testElementDescriptions[this]) {
        "$this is missing its test description"
    }

private class TestBalloonInitializationError(message: String, cause: Throwable) : Error(message, cause)

private fun log(message: () -> String) {
    logDebug(message)
}
