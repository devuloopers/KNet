import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask
import org.jetbrains.intellij.platform.gradle.tasks.BuildPluginTask
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeCompiler)
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

version = providers.gradleProperty("knet.desktop.version").get()

repositories {
    mavenCentral()
    google()
    maven("https://packages.jetbrains.team/maven/p/cmp/dev") {
        content {
            includeGroupByRegex("org\\.jetbrains\\.compose(?:\\..+)?")
            includeGroup("org.jetbrains.skiko")
        }
    }
    intellijPlatform { defaultRepositories() }
}

kotlin { jvmToolchain(21) }

val androidStudioPath = providers.gradleProperty("knet.androidStudioPath")
val intellijIdeaPath = providers.gradleProperty("knet.intellijIdeaPath")

val knetRuntimeDistribution by configurations.creating {
    isCanBeConsumed = false
}

dependencies {
    intellijPlatform {
        local(androidStudioPath.orElse(intellijIdeaPath))
        composeUI()
    }
    implementation(project(":application:desktop"))
    implementation(project(":data:tools"))
    implementation(project(":core:traffic"))
    implementation(project(":ui:core"))
    implementation(project(":ui:desktop:httpPanel"))
    implementation(project(":ui:desktop:codeEditor"))
    implementation(project(":ui:desktop:traffic"))
    implementation(project(":ui:desktop:workspace"))
    implementation(project(":ui:desktop:tools"))
    implementation(project(":ui:desktop:connectivity"))
    implementation(project(":ui:desktop:apiStudio"))
    implementation(project(":ui:desktop:certificate"))
    implementation(project(":ui:desktop:settings"))
    implementation(project(":ui:desktop:protectedTraffic"))
    implementation(project(":ui:desktop:networkConditions"))
    implementation(project(":ui:desktop:breakpointManager"))
    implementation(project(":ui:desktop:apiStudio:bindings"))
    implementation(project(":engine:formatter"))
    implementation(project(":engine:sse"))
    implementation(project(":engine:protocol")) { isTransitive = false }
    implementation(project(":engine:grpc")) { isTransitive = false }
    implementation(project(":engine:websocket")) { isTransitive = false }
    implementation(project(":engine:graphqlWebSocket")) { isTransitive = false }
    implementation(libs.graphql.java)
    implementation(libs.koin.core)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    knetRuntimeDistribution(project(path = ":runtime:desktop", configuration = "desktopRuntimeDistribution"))
    // Compile the shared UI against the same Compose API as Desktop.
    compileOnly(libs.compose.ui)
    compileOnly(libs.compose.foundation)
    compileOnly(libs.compose.runtime)
    implementation(libs.compose.material3)
    testImplementation(kotlin("test-junit"))
}

val runtimeArchive = knetRuntimeDistribution.elements.map { archives -> archives.single().asFile }
val archiveOperations = objects.newInstance<KNetRuntimeArchives>().archives

tasks.named<PrepareSandboxTask>("prepareSandbox") {
    dependsOn(knetRuntimeDistribution)
    from(runtimeArchive.map(archiveOperations::zipTree)) {
        into("idePlugin/runtime")
    }
}

abstract class KNetRuntimeArchives {
    @get:javax.inject.Inject
    abstract val archives: org.gradle.api.file.ArchiveOperations
}

configurations.configureEach {
    // Studio 261 supplies Compose. Lifecycle 2.11's Compose owner requires a newer HostDefaultKey API.
    resolutionStrategy.force(
        "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0",
        "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose-desktop:2.10.0",
    )
}

configurations.named("intellijPlatformSandboxRuntimeClasspath") {
    // Studio supplies the renderer and its matching native libraries.
    exclude(group = "org.jetbrains.skiko")
    exclude(group = "org.jetbrains.compose.animation")
    exclude(group = "org.jetbrains.compose.ui")
    exclude(group = "org.jetbrains.compose.foundation")
    exclude(group = "org.jetbrains.compose.runtime")
    exclude(group = "androidx.compose.runtime")
    exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core")
    exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core-jvm")
    exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-swing")
    // Host 261 bundles JNA on the platform classpath. Later builds expose it through a bundled module.
    exclude(group = "net.java.dev.jna")
}

intellijPlatform {
    sandboxContainer.set(layout.buildDirectory.dir("ide-sandbox"))
    buildSearchableOptions = false
    instrumentCode = false
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "261"
            untilBuild = "263.*"
        }
    }
    pluginVerification {
        ides {
            androidStudioPath.orNull?.let { local(it) }
            intellijIdeaPath.orNull?.let { local(it) }
        }
    }
}

/** Verifies that the installable archive keeps proxy transport on the child classpath. */
abstract class VerifyKNetRuntimeIsolation : DefaultTask() {
    /** Android Studio installation archive built by the IntelliJ Platform Gradle plugin. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val pluginArchive: RegularFileProperty

    /** Checks the IDE and child classpaths in the same ZIP users install. */
    @TaskAction
    fun verify() {
        ZipFile(pluginArchive.get().asFile).use { zip ->
            val entries = zip.entries().asSequence().map { it.name }.toList()
            val misplaced = entries.filter { path ->
                path.startsWith("idePlugin/lib/") && path.substringAfterLast('/').let { file ->
                    file == "proxy.jar" || file.endsWith("-proxy.jar") || file.startsWith("netty-")
                }
            }
            check(misplaced.isEmpty()) { "Proxy transport is on the IDE classpath: ${misplaced.joinToString()}" }
            check("idePlugin/runtime/lib/desktopRuntime.jar" in entries) {
                "The child runtime archive is missing its entry point jar."
            }
            check(entries.any { it == "idePlugin/runtime/lib/engine-proxy-proxy.jar" }) {
                "The child runtime archive is missing the proxy engine."
            }
        }
    }
}

val verifyKNetRuntimeIsolation by tasks.registering(VerifyKNetRuntimeIsolation::class) {
    group = "verification"
    pluginArchive.set(tasks.named<BuildPluginTask>("buildPlugin").flatMap { it.archiveFile })
}

tasks.named("check") { dependsOn(verifyKNetRuntimeIsolation) }

tasks.named<JavaExec>("runIde") {
    systemProperty("disable.android.first.run", true)
    systemProperty("knet.ide.fixture", providers.gradleProperty("knet.ide.fixture").orElse("false").get())
    providers.gradleProperty("knet.ide.project").orNull?.let { args(it) }
}
