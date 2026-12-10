plugins {
    alias(libs.plugins.kotlinJvm)
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":application:desktop"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.jnaPlatform)
    testImplementation(kotlin("test"))
}
