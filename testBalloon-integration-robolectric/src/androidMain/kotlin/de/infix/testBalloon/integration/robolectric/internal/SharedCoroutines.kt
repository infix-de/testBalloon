package de.infix.testBalloon.integration.robolectric.internal

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.internal.MainDispatcherFactory
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.robolectric.internal.bytecode.InstrumentationConfiguration
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Excludes `kotlinx-coroutines-core` and `kotlinx-coroutines-test` from being re-loaded by the sandbox.
 *
 * TestBalloon runs tests, including those inside a sandbox, with coroutines from the outside JVM. If a sandbox had its
 * own incarnation of the coroutines library, the test's code could not access a `TestScope` created by TestBalloon,
 * and would not recognize the dispatcher and job in its coroutine context.
 *
 * Integrations like `kotlinx-coroutines-android` depend on classes which only exist inside the sandbox. These must still
 * be loaded there. As they share the `kotlinx.coroutines` package prefix, the shared packages are listed one by one.
 */
internal fun InstrumentationConfiguration.Builder.doNotAcquireCoroutines() = apply {
    // Classes residing directly in `kotlinx.coroutines`: These start with an uppercase letter, unlike subpackages.
    for (initial in 'A'..'Z') doNotAcquirePackage("$COROUTINES_PACKAGE.$initial")

    for (subpackage in sharedSubpackages) doNotAcquirePackage("$COROUTINES_PACKAGE.$subpackage.")
}

/**
 * Executes [action] with [Dispatchers.Main] dispatching to the main thread of the sandbox owning [sandboxClassLoader].
 *
 * The coroutines library outside the sandbox cannot access the sandbox's main looper by itself.
 *
 * A main dispatcher which has already been set, for example via `TestConfig.mainDispatcher`, stays in effect. Nothing
 * changes if `kotlinx-coroutines-android` is not present.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal inline fun <Result> withSandboxMainDispatcher(sandboxClassLoader: ClassLoader, action: () -> Result): Result {
    val dispatcher = (if (mainDispatcherIsMissing()) sandboxMainDispatcher(sandboxClassLoader) else null)
        ?: return action()

    Dispatchers.setMain(dispatcher)
    try {
        return action()
    } finally {
        Dispatchers.resetMain()
    }
}

private fun mainDispatcherIsMissing(): Boolean = try {
    Dispatchers.Main.isDispatchNeeded(EmptyCoroutineContext)
    false
} catch (_: IllegalStateException) {
    true
}

@OptIn(InternalCoroutinesApi::class)
private fun sandboxMainDispatcher(sandboxClassLoader: ClassLoader): CoroutineDispatcher? {
    val factoryClass = try {
        sandboxClassLoader.loadClass("$COROUTINES_PACKAGE.android.AndroidDispatcherFactory")
    } catch (_: ClassNotFoundException) {
        return null
    }
    val factory = factoryClass.getConstructor().newInstance() as MainDispatcherFactory
    return factory.createDispatcher(emptyList())
}

private const val COROUTINES_PACKAGE = "kotlinx.coroutines"

private val sharedSubpackages = listOf(
    "channels",
    "debug",
    "flow",
    "future",
    "internal",
    "intrinsics",
    "scheduling",
    "selects",
    "stream",
    "sync",
    "test",
    "time"
)
