plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.hilt) apply false
}

// ---------------------------------------------------------------------------
// Reglas de dependencia entre módulos (docs/ARQUITECTURA.md, sección 3).
// `./gradlew checkModuleGraph` falla si un módulo depende de algo no permitido
// o si un módulo Kotlin puro aplica el plugin de Android. CI lo ejecuta en cada PR.
// ---------------------------------------------------------------------------

/** Módulos que deben seguir siendo Kotlin puro (sin Android). */
val pureKotlinModules = setOf(":core:model", ":core:validation", ":core:engine", ":core:domain")

/** Dependencias de proyecto permitidas para cada módulo. */
val allowedDependencies: Map<String, Set<String>> = mapOf(
    ":core:model" to emptySet(),
    ":core:validation" to setOf(":core:model"),
    ":core:engine" to setOf(":core:model"),
    ":core:domain" to setOf(":core:model", ":core:validation", ":core:engine"),
    ":core:database" to setOf(":core:model"),
    ":core:data" to setOf(":core:model", ":core:validation", ":core:engine", ":core:domain", ":core:database"),
    ":core:ui" to setOf(":core:domain"),
    ":core:scanner" to emptySet(),
    ":feature:setup" to setOf(":core:ui", ":core:domain"),
    ":feature:catalog" to setOf(":core:ui", ":core:domain"),
    ":feature:movements" to setOf(":core:ui", ":core:domain"),
    ":feature:quickadd" to setOf(":core:ui", ":core:domain", ":core:scanner"),
    ":app" to setOf(
        ":core:model", ":core:domain", ":core:data", ":core:ui",
        ":feature:setup", ":feature:catalog", ":feature:movements", ":feature:quickadd",
    ),
)

val checkedConfigurations = setOf("api", "implementation", "compileOnly", "runtimeOnly")

evaluationDependsOnChildren()

tasks.register("checkModuleGraph") {
    group = "verification"
    description = "Verifica las reglas de dependencia entre módulos."

    val violations = mutableListOf<String>()
    subprojects.filter { it.buildFile.exists() }.forEach { module ->
        val path = module.path
        val allowed = allowedDependencies[path]
        if (allowed == null) {
            violations += "$path no está registrado en allowedDependencies (build.gradle.kts raíz)."
            return@forEach
        }
        val isAndroid = module.plugins.hasPlugin("com.android.library") ||
            module.plugins.hasPlugin("com.android.application")
        if (path in pureKotlinModules && isAndroid) {
            violations += "$path debe ser Kotlin puro, pero aplica el plugin de Android."
        }
        module.configurations
            .filter { it.name in checkedConfigurations }
            .flatMap { it.dependencies.withType(ProjectDependency::class.java) }
            .map { it.path }
            .distinct()
            .forEach { dep ->
                if (dep !in allowed) violations += "$path no puede depender de $dep."
                if (path.startsWith(":feature:") && dep.startsWith(":feature:")) {
                    violations += "$path: un feature no puede depender de otro feature ($dep)."
                }
            }
    }

    doLast {
        if (violations.isNotEmpty()) {
            throw GradleException("Reglas de dependencia rotas:\n - " + violations.joinToString("\n - "))
        }
        logger.lifecycle("Grafo de módulos OK.")
    }
}
