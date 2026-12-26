package de.infix.testBalloon.framework.core.internal.integration

import de.infix.testBalloon.framework.core.TestElement
import de.infix.testBalloon.framework.core.TestSession
import de.infix.testBalloon.framework.core.internal.FrameworkTestUtilities
import de.infix.testBalloon.framework.core.testSuite
import org.junit.Assume.assumeTrue
import org.junit.runner.Description
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener
import org.junit.runner.notification.RunNotifier
import kotlin.test.Test
import kotlin.test.assertEquals

class JUnit4AssumptionTests {
    @Test
    fun failedAssumptionIsNotAFailure() = try {
        FrameworkTestUtilities.runTestWithTestFramework {
            val suite by testSuite(qualifiedPropertyName = "suite") {
                test("passing") {}

                test("assuming") {
                    assumeTrue("not supported here", false)
                }

                test("failing") {
                    throw AssertionError("broken")
                }
            }

            listOf(suite) // Make the suite register with the TestSession.

            // The runner sets up the TestSession only when asked for its description, and then relies on the
            // compiler plugin's generated entry point, which is not available here.
            TestSession.global.setUp(TestElement.AllInSelection, ThrowingTestSetupReport())
            TestSession.global.newPlatformDescription()

            val events = FrameworkTestUtilities.ConcurrentList<String>()
            val notifier = RunNotifier().apply {
                addListener(
                    object : RunListener() {
                        override fun testAssumptionFailure(failure: Failure) {
                            events.add("${failure.description.methodName}: assumption failed, ${failure.message}")
                        }

                        override fun testFailure(failure: Failure) {
                            events.add("${failure.description.methodName}: failed, ${failure.message}")
                        }

                        override fun testFinished(description: Description) {
                            events.add("${description.methodName}: finished")
                        }
                    }
                )
            }

            TestBalloonJUnit4Runner(Nothing::class.java).run(notifier)

            assertEquals(
                listOf(
                    "passing: finished",
                    "assuming: assumption failed, not supported here",
                    "assuming: finished",
                    "failing: failed, broken",
                    "failing: finished"
                ),
                events.elements()
            )
        }
    } finally {
        TestBalloonJUnit4Runner.reset()
    }
}
