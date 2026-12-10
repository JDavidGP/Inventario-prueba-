plugins {
    alias(libs.plugins.inventario.android.library)
    alias(libs.plugins.inventario.android.room)
}

dependencies {
    implementation(project(":core:model"))

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
