import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Módulo de funcionalidad (:feature:*): librería Android con Compose, Hilt y ViewModel.
 * Solo depende de :core:ui y :core:domain; nunca de otro :feature (lo verifica checkModuleGraph).
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("inventario.android.library")
        pluginManager.apply("inventario.android.compose")
        pluginManager.apply("inventario.hilt")

        dependencies {
            add("implementation", project(":core:ui"))
            add("implementation", project(":core:domain"))
            add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
            add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
            add("implementation", libs.lib("androidx-hilt-lifecycle-viewmodel-compose"))
            add("implementation", libs.lib("compose-material-icons-core"))
        }
    }
}
