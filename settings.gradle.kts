pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "inventario"

include(":app")
include(":core:model")
include(":core:validation")
include(":core:engine")
include(":core:domain")
include(":core:database")
include(":core:data")
include(":core:ui")
include(":core:scanner")
include(":feature:setup")
include(":feature:catalog")
include(":feature:movements")
include(":feature:quickadd")
