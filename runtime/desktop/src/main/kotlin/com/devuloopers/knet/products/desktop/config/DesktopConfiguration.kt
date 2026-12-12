package com.devuloopers.knet.products.desktop.config

import com.devuloopers.knet.domain.settings.model.ProxyPort
import java.nio.file.Path

/**
 * Centralized Desktop Application Configuration.
 *
 * Holds system paths, environment definitions, and feature toggles.
 * Constructed via [DesktopConfiguration.load].
 */
data class DesktopConfiguration(
    val environment: Environment = Environment.DEVELOPMENT,
    val appDirectory: Path = Path.of(System.getProperty("user.home"), ".knet"),
    val databaseDirectory: Path = appDirectory.resolve("database"),
    val logDirectory: Path = appDirectory.resolve("logs"),
    val companionPorts: DesktopCompanionPorts = DesktopCompanionPorts(),
    val companionDisplayName: String = "KNet Desktop",
    /** Listener used when this profile has no saved port preference. */
    val defaultProxyPort: ProxyPort = ProxyPort.Default,
) {
    companion object {
        /**
         * Loads and constructs the global [DesktopConfiguration] instance.
         */
        fun load(): DesktopConfiguration = DesktopConfiguration()
    }
}

/**
 * Listener ports published together in the Companion setup and discovery descriptors.
 *
 * @property setup Loopback certificate and setup portal.
 * @property proxy Authenticated Companion forwarding listener.
 * @property control Companion pairing and connection state listener.
 * @property wifiSetupFallback Secondary port tried on the LAN address for the setup page.
 */
data class DesktopCompanionPorts(
    val setup: Int = 8181,
    val proxy: Int = 8182,
    val control: Int = 8183,
    val wifiSetupFallback: Int = control,
) {
    init {
        require(listOf(setup, proxy, control, wifiSetupFallback).all { it in 1..65535 }) { "Invalid Companion listener port." }
        require(setOf(setup, proxy, control).size == 3) { "Companion listener ports must be distinct." }
        require(wifiSetupFallback != setup && wifiSetupFallback != proxy) { "Invalid Wi-Fi setup fallback port." }
    }
}
