package testing.integration.robolectric

import android.text.format.DateUtils
import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.testSuite
import de.infix.testBalloon.integration.robolectric.RobolectricTestSuiteContent
import de.infix.testBalloon.integration.robolectric.robolectric
import de.infix.testBalloon.integration.robolectric.robolectricTestSuite
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import kotlin.test.assertEquals

/**
 * Robolectric test suites on the same SDK share a sandbox. Each one must still see its own shadows.
 */
val ShadowTests by testSuite {
    robolectricTestSuite<ShadowTestsContent>(
        "first shadow",
        arguments = arrayOf("first"),
        testConfig = TestConfig.robolectric { shadows += FirstShadowDateUtils::class }
    )
    robolectricTestSuite<ShadowTestsContent>(
        "second shadow",
        arguments = arrayOf("second"),
        testConfig = TestConfig.robolectric { shadows += SecondShadowDateUtils::class }
    )
    robolectricTestSuite<ShadowTestsContent>("no shadow", arguments = arrayOf("00:01"))
}

internal class ShadowTestsContent(expectedElapsedTime: String) :
    RobolectricTestSuiteContent({
        test("is the suite's own") {
            assertEquals(expectedElapsedTime, DateUtils.formatElapsedTime(1))
        }
    })

@Implements(DateUtils::class)
internal class FirstShadowDateUtils {
    companion object {
        @JvmStatic
        @Implementation
        fun formatElapsedTime(elapsedSeconds: Long): String = "first"
    }
}

@Implements(DateUtils::class)
internal class SecondShadowDateUtils {
    companion object {
        @JvmStatic
        @Implementation
        fun formatElapsedTime(elapsedSeconds: Long): String = "second"
    }
}
