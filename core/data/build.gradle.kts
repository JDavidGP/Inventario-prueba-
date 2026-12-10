plugins {
    alias(libs.plugins.inventario.android.library)
    alias(libs.plugins.inventario.hilt)
}

dependencies {
    api(project(":core:domain"))
    implementation(project(":core:model"))
    implementation(project(":core:engine"))
    implementation(project(":core:validation"))
    implementation(project(":core:database"))
}

dependencies {
    testImplementation(libs.junit4)
}
