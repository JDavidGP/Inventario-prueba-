plugins {
    alias(libs.plugins.inventario.jvm.library)
}

dependencies {
    api(project(":core:model"))
}
