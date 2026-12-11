plugins {
    alias(libs.plugins.inventario.android.feature)
}

dependencies {
    // Permiso de cámara desde Compose.
    implementation(libs.androidx.activity.compose)
    // Escaneo con cámara, sin internet (modelo de ML Kit incluido en el APK).
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.camerax.mlkit.vision)
    implementation(libs.mlkit.barcode.scanning)
}
