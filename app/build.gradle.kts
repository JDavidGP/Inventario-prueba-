plugins {
    alias(libs.plugins.inventario.android.application)
    alias(libs.plugins.inventario.android.compose)
    alias(libs.plugins.inventario.hilt)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
