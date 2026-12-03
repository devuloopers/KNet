package com.devuloopers.knet.ui.desktop.app.navigation

/**
 * Navigation destinations shared by the standalone Desktop and IDE workspaces.
 */
sealed interface DesktopDestination {

    /**
     * Live Traffic Explorer screen hosting real-time transaction tables and filters.
     */
    data object Traffic : DesktopDestination

    /**
     * Stock-phone onboarding, approval, and active Wi-Fi access management.
     */
    data object ConnectDevice : DesktopDestination

    /**
     * HTTP Transaction Inspector panel for header and payload details.
     */
    data object Inspector : DesktopDestination

    /**
     * API request authoring studio client.
     */
    data object ApiStudio : DesktopDestination

    /** Global and destination-specific bandwidth, latency, and failure simulation. */
    data object NetworkConditions : DesktopDestination

    /** Rules for preserving, blocking, or explicitly inspecting protected transport flows. */
    data object ProtectedTraffic : DesktopDestination

    /**
     * PKI root certificates and CA trust manager dashboard.
     */
    data object Certificate : DesktopDestination

    /**
     * Breakpoint interception rules and in-flight traffic manager.
     */
    data object Breakpoints : DesktopDestination

    /**
     * General application proxy defaults configuration screen.
     */
    data object Settings : DesktopDestination

    /** Local, transient JWT decoding for pasted credentials. */
    data object JwtDecoder : DesktopDestination
}
