import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

/** Hilt (D10) con KSP. Solo para módulos Android. */
class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("com.google.dagger.hilt.android")

        dependencies {
            add("implementation", libs.lib("hilt-android"))
            add("ksp", libs.lib("hilt-compiler"))
        }

        // Hilt genera fuentes de prueba aunque el módulo todavía no tenga pruebas propias.
        tasks.withType<Test>().configureEach {
            failOnNoDiscoveredTests.set(false)
        }
    }
}
