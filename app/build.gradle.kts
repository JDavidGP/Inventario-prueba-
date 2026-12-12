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
    implementation(project(":feature:setup"))
    implementation(project(":feature:catalog"))
    implementation(project(":feature:movements"))
    implementation(project(":feature:quickadd"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.compose.material.icons.core)
}
