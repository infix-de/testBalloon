// NOTE: This package name intentionally deviates from the usual scheme, as packages starting with
// "de.infix.testBalloon" would be excluded from Robolectric instrumentation.
package testing.integration.robolectric

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import de.infix.testBalloon.framework.core.TestConfig
import de.infix.testBalloon.framework.core.testSuite
import de.infix.testBalloon.integration.robolectric.RobolectricTestSuiteContent
import de.infix.testBalloon.integration.robolectric.robolectric
import de.infix.testBalloon.integration.robolectric.robolectricTestSuite
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

val GraphicsModeTests by testSuite(testConfig = TestConfig.robolectric { sdk = 34 }) {
    for (mode in listOf(GraphicsMode.Mode.LEGACY, GraphicsMode.Mode.NATIVE)) {
        testSuite("$mode", testConfig = TestConfig.robolectric { graphicsMode = mode }) {
            robolectricTestSuite<GraphicsModeTestsContent>(
                "inherited",
                arguments = arrayOf(mode == GraphicsMode.Mode.NATIVE)
            )
        }
    }
}

internal class GraphicsModeTestsContent(val drawsPixels: Boolean) :
    RobolectricTestSuiteContent({
        test("drawing a circle") {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawCircle(5f, 5f, 4f, Paint().apply { color = Color.RED })

            assertEquals(if (drawsPixels) Color.RED else Color.TRANSPARENT, bitmap.getPixel(5, 5))
        }
    })
