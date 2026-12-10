rootProject.name = "KNet"

pluginManagement {
    repositories {
        maven("https://packages.jetbrains.team/maven/p/cmp/dev") {
            content {
                includeGroupByRegex("org\\.jetbrains\\.compose(?:\\..+)?")
                includeGroup("org.jetbrains.skiko")
            }
        }
        google {
            mavenContent {
                includeGroupByRegex("androidx(?:\\..+)?")
                includeGroupByRegex("com\\.android(?:\\..+)?")
                includeGroupByRegex("com\\.google(?:\\..+)?")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

// Gradle recommends centralized repositories even though this DSL remains incubating.
@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositories {
        maven("https://packages.jetbrains.team/maven/p/cmp/dev") {
            content {
                includeGroupByRegex("org\\.jetbrains\\.compose(?:\\..+)?")
                includeGroup("org.jetbrains.skiko")
            }
        }
        google {
            mavenContent {
                includeGroupByRegex("androidx(?:\\..+)?")
                includeGroupByRegex("com\\.android(?:\\..+)?")
                includeGroupByRegex("com\\.google(?:\\..+)?")
            }
        }
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

include(":products:desktop")
project(":products:desktop").projectDir = file("products/desktop")
include(":products:desktopRuntime")
include(":products:desktopPresentation")
// Plugin builds use a local IntelliJ Platform SDK.
if (providers.gradleProperty("knet.androidStudioPath").orElse(providers.gradleProperty("knet.intellijIdeaPath")).isPresent) {
    include(":products:idePlugin")
}
include(":products:companion:di")
project(":products:companion:di").projectDir = file("products/companion/di")
include(":products:companion:androidApp")
project(":products:companion:androidApp").projectDir = file("products/companion/androidApp")
include(":products:companion:iosApp")
project(":products:companion:iosApp").projectDir = file("products/companion/iosApp")
include(":products:companion:iosPacketTunnel")
project(":products:companion:iosPacketTunnel").projectDir = file("products/companion/iosPacketTunnel")
include(":ui:desktop:codeEditor")
project(":ui:desktop:codeEditor").projectDir = file("ui/desktop/codeEditor")
include(":engine:certificate")
project(":engine:certificate").projectDir = file("engine/certificate")
include(":core:http")
project(":core:http").projectDir = file("core/http")
include(":engine:proxy")
project(":engine:proxy").projectDir = file("engine/proxy")
include(":core:logger")
project(":core:logger").projectDir = file("core/logger")
include(":engine:interceptor")
project(":engine:interceptor").projectDir = file("engine/interceptor")
include(":storage")
include(":engine:session")
project(":engine:session").projectDir = file("engine/session")
include(":engine:simulator")
project(":engine:simulator").projectDir = file("engine/simulator")
include(":engine:protocol")
project(":engine:protocol").projectDir = file("engine/protocol")
include(":engine:formatter")
project(":engine:formatter").projectDir = file("engine/formatter")
include(":engine:grpc")
project(":engine:grpc").projectDir = file("engine/grpc")
include(":engine:websocket")
project(":engine:websocket").projectDir = file("engine/websocket")
include(":engine:graphqlWebSocket")
project(":engine:graphqlWebSocket").projectDir = file("engine/graphqlWebSocket")
include(":engine:sse")
project(":engine:sse").projectDir = file("engine/sse")
include(":engine:sse:transport")
include(":core:domain")
project(":core:domain").projectDir = file("core/domain")
include(":core:pairing")
project(":core:pairing").projectDir = file("core/pairing")
include(":core:identity")
project(":core:identity").projectDir = file("core/identity")
include(":core:serialization")
project(":core:serialization").projectDir = file("core/serialization")
include(":ui:core")
project(":ui:core").projectDir = file("ui/core")
include(":ui:desktop:app")
project(":ui:desktop:app").projectDir = file("ui/desktop/app")
include(":ui:desktop:workspace")
project(":ui:desktop:workspace").projectDir = file("ui/desktop/workspace")
include(":ui:desktop:tools")
project(":ui:desktop:tools").projectDir = file("ui/desktop/tools")
include(":ui:desktop:apiStudio")
project(":ui:desktop:apiStudio").projectDir = file("ui/desktop/apiStudio")
include(":ui:desktop:apiStudio:grpc")
project(":ui:desktop:apiStudio:grpc").projectDir = file("ui/desktop/apiStudio/grpc")
include(":ui:desktop:apiStudio:websocket")
project(":ui:desktop:apiStudio:websocket").projectDir = file("ui/desktop/apiStudio/websocket")
include(":ui:desktop:apiStudio:graphqlWebSocket")
project(":ui:desktop:apiStudio:graphqlWebSocket").projectDir = file("ui/desktop/apiStudio/graphqlWebSocket")
include(":ui:desktop:traffic")
project(":ui:desktop:traffic").projectDir = file("ui/desktop/traffic")
include(":ui:desktop:connectivity")
project(":ui:desktop:connectivity").projectDir = file("ui/desktop/connectivity")
include(":ui:desktop:httpPanel")
project(":ui:desktop:httpPanel").projectDir = file("ui/desktop/httpPanel")
include(":ui:desktop:scripting")
project(":ui:desktop:scripting").projectDir = file("ui/desktop/scripting")
include(":ui:desktop:certificate")
project(":ui:desktop:certificate").projectDir = file("ui/desktop/certificate")
include(":ui:desktop:settings")
project(":ui:desktop:settings").projectDir = file("ui/desktop/settings")
include(":ui:desktop:breakpointManager")
project(":ui:desktop:breakpointManager").projectDir = file("ui/desktop/breakpointManager")
include(":ui:desktop:networkConditions")
project(":ui:desktop:networkConditions").projectDir = file("ui/desktop/networkConditions")
include(":ui:desktop:protectedTraffic")
project(":ui:desktop:protectedTraffic").projectDir = file("ui/desktop/protectedTraffic")
include(":data:desktop")
include(":data:tools")
project(":data:desktop").projectDir = file("data/desktop")
include(":engine:script")
project(":engine:script").projectDir = file("engine/script")
include(":testingServer")

include(":application:desktop")
project(":application:desktop").projectDir = file("application/desktop")
include(":core:traffic")
project(":core:traffic").projectDir = file("core/traffic")
include(":core:scripting")
project(":core:scripting").projectDir = file("core/scripting")
include(":core:connectivity")
project(":core:connectivity").projectDir = file("core/connectivity")
include(":core:companion")
project(":core:companion").projectDir = file("core/companion")
include(":application:companion")
project(":application:companion").projectDir = file("application/companion")
include(":data:companion")
project(":data:companion").projectDir = file("data/companion")
include(":ui:companion:presentation")
project(":ui:companion:presentation").projectDir = file("ui/companion/presentation")
include(":ui:companion:sharedUi")
project(":ui:companion:sharedUi").projectDir = file("ui/companion/sharedUi")
include(":connectivity:desktop")
project(":connectivity:desktop").projectDir = file("connectivity/desktop")
include(":connectivity:companion")
project(":connectivity:companion").projectDir = file("connectivity/companion")
