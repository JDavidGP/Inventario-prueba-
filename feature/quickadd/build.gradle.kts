plugins {
    alias(libs.plugins.inventario.android.feature)
}

dependencies {
    implementation(project(":core:scanner"))
}
