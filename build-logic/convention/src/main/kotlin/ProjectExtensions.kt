import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String =
    findVersion(alias).orElseThrow { IllegalStateException("Falta la versión '$alias' en libs.versions.toml") }.requiredVersion

internal fun VersionCatalog.lib(alias: String) =
    findLibrary(alias).orElseThrow { IllegalStateException("Falta la librería '$alias' en libs.versions.toml") }

/**
 * Paquete base de la app. Decisión D13.
 * Se define en gradle.properties (inventario.basePackage).
 */
internal val Project.basePackage: String
    get() = providers.gradleProperty("inventario.basePackage").get()

/** Namespace derivado de la ruta del módulo: ":core:database" -> "<base>.core.database". */
internal val Project.moduleNamespace: String
    get() = basePackage + path.replace(':', '.').replace('-', '_')

internal fun Project.configureKotlinJvmTarget() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(false)
        }
    }
}
