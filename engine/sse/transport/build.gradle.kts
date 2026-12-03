plugins {
    alias(libs.plugins.kotlinJvm)
}

dependencies {
    api(project(":engine:sse"))
    api(project(":engine:proxy"))
    implementation(project(":application:desktop"))
    implementation(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(kotlin("test-junit"))
}
