plugins {
    alias(libs.plugins.inventario.jvm.library)
}

dependencies {
    api(project(":core:model"))
    api(project(":core:engine"))
    api(project(":core:validation"))
    api(libs.kotlinx.coroutines.core)
    implementation(libs.javax.inject)

    testImplementation(libs.kotlinx.coroutines.test)
}
