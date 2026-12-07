package buildLogic.base

import com.gradleup.tapmoc.Severity
import com.gradleup.tapmoc.TapmocExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.jmailen.gradle.kotlinter.KotlinterExtension
import org.jmailen.gradle.kotlinter.tasks.ConfigurableKtLintTask
import kotlin.jvm.java

@Suppress("unused")
class BuildLogicCommonPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        with(pluginManager) {
            apply("com.gradleup.tapmoc")
            apply("org.jmailen.kotlinter")
        }

        group = rootGroup

        val extension = BuildLogicCommonExtension(target)
        extensions.add("buildLogicCommon", extension)

        extensions.configure<TapmocExtension>("tapmoc") {
            java(baseJdkVersion())
            kotlin(kotlinBaseVersion())
            checkKotlinStdlibs(extension.kotlinStdlibSeverity.orElse(Severity.ERROR))
            checkJavaClassFiles(extension.javaClassFilesSeverity.orElse(Severity.ERROR))
            checkKotlinMetadata(extension.kotlinMetadataSeverity.orElse(Severity.ERROR))
        }

        extensions.configure<KotlinterExtension>("kotlinter") {
            ignoreLintFailures = false
            reporters = arrayOf("checkstyle", "plain")
        }

        tasks.withType(ConfigurableKtLintTask::class.java).configureEach {
            val buildDirectory = this.project.layout.buildDirectory
            exclude { element ->
                element.file.startsWith(buildDirectory.get().asFile)
            }
        }
    }
}

class BuildLogicCommonExtension(project: Project) {
    val javaClassFilesSeverity: Property<Severity> = project.objects.property(Severity::class.java)
    val kotlinMetadataSeverity: Property<Severity> = project.objects.property(Severity::class.java)
    val kotlinStdlibSeverity: Property<Severity> = project.objects.property(Severity::class.java)
}
