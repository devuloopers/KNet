plugins {
    alias(libs.plugins.kotlinJvm)
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":application:desktop"))
    implementation(project(":core:domain"))
    implementation(project(":core:http"))
    implementation(project(":core:logger"))
    implementation(project(":core:serialization"))
    implementation(project(":core:traffic"))
    implementation(project(":data:desktop"))
    implementation(project(":connectivity:desktop"))
    implementation(project(":engine:certificate"))
    implementation(project(":engine:formatter"))
    implementation(project(":engine:grpc"))
    implementation(project(":engine:graphqlWebSocket"))
    implementation(project(":engine:websocket"))
    implementation(project(":engine:protocol"))
    implementation(project(":engine:proxy"))
    implementation(project(":engine:session"))
    implementation(project(":engine:simulator"))
    implementation(project(":engine:sse"))
    implementation(project(":engine:sse:transport"))
    implementation(project(":storage"))
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.koin.core)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Several project dependencies otherwise share the same desktop-jvm.jar filename.
val runtimeDependencies = configurations.runtimeClasspath.get().incoming.artifacts.resolvedArtifacts
val runtimeJar = tasks.named<Jar>("jar") {
    // The IDE launcher expects this filename inside the runtime distribution.
    archiveBaseName.set("desktopRuntime")
}
val runtimeDistribution = tasks.register<Zip>("runtimeDistribution") {
    archiveFileName.set("knet-runtime.zip")
    into("lib") {
        from(runtimeJar)
        from(configurations.runtimeClasspath) {
            val names = runtimeDependencies.map { artifacts ->
                artifacts.associate { artifact ->
                    val project = artifact.id.componentIdentifier as? ProjectComponentIdentifier
                    val prefix = project?.projectPath?.trimStart(':')?.replace(':', '-')
                    artifact.file to if (prefix == null) artifact.file.name else "$prefix-${artifact.file.name}"
                }
            }
            eachFile { name = names.get().getValue(file) }
        }
    }
}

val archiveOperations = objects.newInstance<KNetRuntimeArchives>().archives
val unpackRuntimeTest = tasks.register<Sync>("unpackRuntimeTest") {
    from(runtimeDistribution.flatMap { it.archiveFile }.map(archiveOperations::zipTree))
    into(layout.buildDirectory.dir("runtime-test"))
}

tasks.test {
    dependsOn(unpackRuntimeTest)
    systemProperty("knet.test.runtime.lib", layout.buildDirectory.dir("runtime-test/lib").get().asFile.absolutePath)
}

// The IDE plugin places the engine on the child process's classpath.
configurations.consumable("desktopRuntimeDistribution") {
    outgoing.artifact(runtimeDistribution)
}

abstract class KNetRuntimeArchives {
    @get:javax.inject.Inject
    abstract val archives: org.gradle.api.file.ArchiveOperations
}
