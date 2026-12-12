plugins {
    alias(libs.plugins.kotlinJvm)
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":application:desktop"))
    implementation(project(":ui:desktop:apiStudio"))
    implementation(project(":ui:desktop:apiStudio:grpc"))
    implementation(project(":ui:desktop:apiStudio:websocket"))
    implementation(project(":ui:desktop:apiStudio:graphqlWebSocket"))
    implementation(project(":ui:desktop:httpPanel"))
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.koin.compose.viewmodel)
    api(libs.koin.core)
}
