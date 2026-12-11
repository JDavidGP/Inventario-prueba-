plugins {
    alias(libs.plugins.inventario.android.library)
    alias(libs.plugins.inventario.android.compose)
}

dependencies {
    api(project(":core:domain"))
}
