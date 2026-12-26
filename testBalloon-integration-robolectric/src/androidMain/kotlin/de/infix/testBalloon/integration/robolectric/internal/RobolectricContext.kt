package de.infix.testBalloon.integration.robolectric.internal

import de.infix.testBalloon.framework.core.TestElement
import de.infix.testBalloon.framework.core.internal.logDebug
import de.infix.testBalloon.framework.core.testPlatform
import de.infix.testBalloon.framework.shared.internal.Constants
import de.infix.testBalloon.framework.shared.internal.TestBalloonInternalApi
import de.infix.testBalloon.integration.robolectric.RobolectricSettings
import de.infix.testBalloon.integration.robolectric.RobolectricTestSuiteContent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestDispatcher
import local.org.robolectric.runner.common.ExperimentalRunnerApi
import local.org.robolectric.runner.common.ManifestResolver
import local.org.robolectric.runner.common.RobolectricDependencies
import local.org.robolectric.runner.common.SandboxConfigurator
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.interceptors.AndroidInterceptors
import org.robolectric.internal.AndroidSandbox
import org.robolectric.internal.SandboxManager
import org.robolectric.internal.bytecode.InstrumentationConfiguration
import org.robolectric.internal.bytecode.Interceptors
import org.robolectric.pluginapi.Sdk
import org.robolectric.pluginapi.config.ConfigurationStrategy
import org.robolectric.plugins.SdkCollection
import java.lang.reflect.InvocationTargetException
import kotlin.collections.set
import kotlin.coroutines.CoroutineContext
import kotlin.reflect.KClass
import kotlin.reflect.jvm.javaMethod

internal val TestElement.robolectricContext
    get() = testElementParameter(RobolectricContext.Key) ?: RobolectricContext.defaultContext

/**
 * A Robolectric context as a test element parameter.
 */
@OptIn(ExperimentalRunnerApi::class)
internal class RobolectricContext(
    val testElement: TestElement?,
    val config: Config,
    val settings: RobolectricSettings?
) : TestElement.KeyedParameter(Key) {
    companion object {
        val Key = object : Key<RobolectricContext> {}

        private val dependencies = RobolectricDependencies.create()

        private val defaultConfiguration: ConfigurationStrategy.Configuration =
            dependencies.configurationStrategy.getConfig(
                RobolectricTestSuiteContent::class.java,
                RobolectricTestSuiteContent::register.javaMethod
            )

        val defaultConfig: Config = defaultConfiguration.get(Config::class.java)

        val sdkCollection: SdkCollection = dependencies.injector.getInstance(SdkCollection::class.java)

        val defaultContext by lazy { RobolectricContext(testElement = null, config = defaultConfig, settings = null) }
    }

    private val manifest = ManifestResolver.resolveManifest(config) // uses: config.manifest

    private val configuration: ConfigurationStrategy.Configuration =
        dependencies.configurationStrategy.getConfig(
            RobolectricTestSuiteContent::class.java,
            RobolectricTestSuiteContent::register.javaMethod
        ).apply {
            map()[Config::class.java] = config
            settings?.conscryptMode?.let { map()[ConscryptMode.Mode::class.java] = it }
            settings?.graphicsMode?.let { map()[GraphicsMode.Mode::class.java] = it }
        }

    private val sandbox: AndroidSandbox by lazy {
        val defaultSdk: Sdk by lazy { dependencies.sdkPicker.selectSdks(configuration, manifest).first() }

        val sdk = (config.sdk.firstOrNull()?.let { sdkCollection.getSdk(it) } ?: defaultSdk).also {
            @OptIn(TestBalloonInternalApi::class)
            logDebug { "${testPlatform.displayName}: Using Robolectric configured for $it" }
        }

        val instrumentationConfiguration = run {
            val builder = InstrumentationConfiguration.newBuilder()
            val interceptors = Interceptors(AndroidInterceptors.all())
            dependencies.androidConfigurer.configure(builder, interceptors)
            dependencies.androidConfigurer.withConfig(builder, config) // uses: config.{shadows,instrumentedPackages}
            settings?.portableClasses?.forEach {
                builder.doNotAcquireClass(it.java)
            }
            settings?.portablePackages?.forEach {
                // Always make a notation a full package name, even if it does not end with '.'.
                builder.doNotAcquirePackage(if (it.endsWith('.')) it else "$it.")
            }
            @OptIn(TestBalloonInternalApi::class)
            builder
                .doNotAcquirePackage("${Constants.PACKAGE_BASE_NAME}.")
                .build()
        }

        dependencies.sandboxManager.androidSandbox(instrumentationConfiguration, sdk, configuration).also {
            configureSandbox(it)
        }
    }

    private fun configureSandbox(sandbox: AndroidSandbox) {
        SandboxConfigurator(
            dependencies.androidConfigurer,
            dependencies.shadowProviders,
            dependencies.classHandlerBuilder
        ).configureSandbox(sandbox, config, sandbox.sdk) // uses: config.shadows
    }

    /**
     * Returns a Robolectric sandbox-instrumented Java class for [suiteClass].
     */
    @Suppress("UNCHECKED_CAST")
    fun instrumentedClass(suiteClass: KClass<out RobolectricTestSuiteContent>): Class<RobolectricTestSuiteContent> =
        sandbox.robolectricClassLoader.loadClass(suiteClass.qualifiedName) as Class<RobolectricTestSuiteContent>

    private var applicationLifecycleTestElement: TestElement? = null
    val applicationLifecycleStarted get() = applicationLifecycleTestElement != null

    /**
     * Executes [action] in a Robolectric sandbox test environment with a fresh application setup.
     */
    suspend fun withApplicationLifecycle(testElement: TestElement, action: suspend () -> Unit) {
        require(!applicationLifecycleStarted) {
            "Cannot start an application lifecycle in $testElement." +
                " A lifecycle has already been started by $applicationLifecycleTestElement."
        }
        applicationLifecycleTestElement = testElement

        try {
            val testEnvironment = sandbox.testEnvironment

            val inheritableContext = inheritableContext()

            // Robolectric reuses a sandbox across suites whose configurations differ in shadows only.
            configureSandbox(sandbox)

            onSandboxMainThread {
                testEnvironment.setUpApplicationState("${testElement.testElementPath}", configuration, manifest)

                try {
                    // Ui tests using Compose test rules must run on the Robolectric sandbox main thread. Otherwise,
                    // the following exception will be thrown (see issue #82):
                    //     "UnsupportedOperationException: main looper can only be controlled from main thread."
                    runBlocking(inheritableContext) {
                        action()
                    }
                } finally {
                    testEnvironment.tearDownApplication()
                    testEnvironment.resetState()
                }
            }
        } finally {
            applicationLifecycleTestElement = null
        }
    }

    private suspend fun inheritableContext(): CoroutineContext = currentCoroutineContext().minusKey(Job).let {
        @OptIn(ExperimentalStdlibApi::class)
        if (it[CoroutineDispatcher] is TestDispatcher) {
            it
        } else {
            it.minusKey(CoroutineDispatcher)
        }
    }

    fun onSandboxMainThread(action: () -> Unit) {
        sandbox.runOnMainThread {
            withSandboxContextClassLoader {
                action()
            }
        }
    }

    /**
     * Executes [action] with a Thread-local sandbox class loader in effect.
     */
    private fun <Result> withSandboxContextClassLoader(action: () -> Result): Result {
        val originalContextClassLoader = Thread.currentThread().contextClassLoader
        Thread.currentThread().contextClassLoader = sandbox.robolectricClassLoader
        try {
            return action()
        } finally {
            Thread.currentThread().contextClassLoader = originalContextClassLoader
        }
    }
}

/**
 * Returns the sandbox for [instrumentationConfiguration], [sdk], and the modes set in [configuration].
 *
 * `SandboxManager.getAndroidSandbox` is internal to Robolectric, and its parameters differ between versions:
 * Robolectric 4.19 dropped `SQLiteMode.Mode`. Looking up each argument by its parameter type supports both variants.
 */
private fun SandboxManager.androidSandbox(
    instrumentationConfiguration: InstrumentationConfiguration,
    sdk: Sdk,
    configuration: ConfigurationStrategy.Configuration
): AndroidSandbox {
    val method = SandboxManager::class.java.methods.single { it.name == "getAndroidSandbox" }
    val arguments = method.parameterTypes.map { type ->
        when (type) {
            InstrumentationConfiguration::class.java -> instrumentationConfiguration
            Sdk::class.java -> sdk
            else -> configuration.get(type)
        }
    }
    return try {
        method.invoke(this, *arguments.toTypedArray()) as AndroidSandbox
    } catch (exception: InvocationTargetException) {
        throw exception.targetException
    }
}
