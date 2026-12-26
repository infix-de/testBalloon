// NOTE: This package name intentionally deviates from the usual scheme, as packages starting with
// "de.infix.testBalloon" would be excluded from Robolectric instrumentation.
package testing.integration.robolectric

import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.testSuite
import de.infix.testBalloon.integration.robolectric.RobolectricTestSuiteContent
import de.infix.testBalloon.integration.robolectric.robolectric
import de.infix.testBalloon.integration.robolectric.robolectricTestSuite
import org.robolectric.annotation.ConscryptMode
import java.security.Security
import kotlin.test.assertEquals

val ConscryptModeTests by testSuite(testConfig = TestConfig.robolectric { sdk = 34 }) {
    for (mode in listOf(ConscryptMode.Mode.ON, ConscryptMode.Mode.OFF)) {
        robolectricTestSuite<ConscryptModeTestsContent>(
            "$mode",
            arguments = arrayOf(mode == ConscryptMode.Mode.ON),
            testConfig = TestConfig.robolectric { conscryptMode = mode }
        )
    }
}

internal class ConscryptModeTestsContent(val usesConscrypt: Boolean) :
    RobolectricTestSuiteContent({
        test("Conscrypt security provider") {
            assertEquals(usesConscrypt, Security.getProvider("Conscrypt") != null)
        }
    })
