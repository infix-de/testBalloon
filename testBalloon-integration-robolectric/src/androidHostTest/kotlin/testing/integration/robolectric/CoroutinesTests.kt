// NOTE: This package name intentionally deviates from the usual scheme, as packages starting with
// "de.infix.testBalloon" would be excluded from Robolectric instrumentation.
package testing.integration.robolectric

import android.os.Looper
import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.testScope
import de.infix.testBalloon.framework.core.testSuite
import de.infix.testBalloon.integration.robolectric.ApplicationLifetime
import de.infix.testBalloon.integration.robolectric.RobolectricTestSuiteContent
import de.infix.testBalloon.integration.robolectric.robolectric
import de.infix.testBalloon.integration.robolectric.robolectricTestSuite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.hours

val CoroutinesTests by testSuite {
    for (apiLevel in listOf(34, 28)) {
        for (lifetime in ApplicationLifetime.entries) {
            robolectricTestSuite<CoroutinesTestsContent>(
                "API level $apiLevel, lifetime $lifetime",
                testConfig = TestConfig.robolectric {
                    sdk = apiLevel
                    applicationLifetime = lifetime
                }
            )
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
internal class CoroutinesTestsContent :
    RobolectricTestSuiteContent({
        test("delays use the test scope's virtual time") {
            launch { delay(2.hours) }.join()

            assertEquals(2.hours.inWholeMilliseconds, testScope.currentTime)
        }

        test("runTest inside a test without a test scope", testConfig = TestConfig.testScope(isEnabled = false)) {
            runTest {
                delay(1.hours)
                assertEquals(1.hours.inWholeMilliseconds, currentTime)
            }
        }

        test("Dispatchers.Main can be replaced") {
            Dispatchers.setMain(StandardTestDispatcher(testScope.testScheduler))
            try {
                withContext(Dispatchers.Main) { delay(1.hours) }
                assertEquals(1.hours.inWholeMilliseconds, testScope.currentTime)
            } finally {
                Dispatchers.resetMain()
            }
        }

        test("Dispatchers.Main is the sandbox's main thread", testConfig = TestConfig.testScope(isEnabled = false)) {
            withContext(Dispatchers.Main.immediate) {
                assertSame(Looper.getMainLooper(), Looper.myLooper())
            }
        }
    })
