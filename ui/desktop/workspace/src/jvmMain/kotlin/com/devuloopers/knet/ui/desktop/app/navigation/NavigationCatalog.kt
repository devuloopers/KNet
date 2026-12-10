package com.devuloopers.knet.ui.desktop.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector
import com.devuloopers.knet.ui.core.foundation.icons.KNetIcons

/**
 * Metadata for a destination in a KNet navigation rail.
 *
 * @property destination Destination identified by the host.
 * @property label Visible and accessible name.
 * @property icon Vector shown when the rail is collapsed or expanded.
 * @property shortcut Optional keyboard shortcut hint.
 */
data class NavigationDestinationInfo(
    val destination: DesktopDestination,
    val label: String,
    val icon: ImageVector,
    val shortcut: String? = null,
)

/** Traffic inspection and API authoring destinations. */
val primaryNavigationItems = listOf(
    NavigationDestinationInfo(DesktopDestination.Traffic, "Traffic", Icons.Default.WifiTethering),
    NavigationDestinationInfo(DesktopDestination.ApiStudio, "API Studio", KNetIcons.Navigation),
)

/** Destinations for interception, network simulation, and traffic handling. */
val trafficControlNavigationItems = listOf(
    NavigationDestinationInfo(DesktopDestination.Breakpoints, "Intercepts", KNetIcons.PauseCircle),
    NavigationDestinationInfo(DesktopDestination.NetworkConditions, "Network Conditions", KNetIcons.Speed),
    NavigationDestinationInfo(DesktopDestination.ProtectedTraffic, "Protected Traffic", KNetIcons.Security),
)

/** Ordered groups shown at the top of the Desktop and IDE navigation rails. */
val workspaceNavigationGroups = listOf(
    primaryNavigationItems,
    trafficControlNavigationItems,
    listOf(NavigationDestinationInfo(DesktopDestination.Tools, "Tools", KNetIcons.Tools)),
)

/** Certificate setup and device onboarding shortcuts shown above Settings. */
val setupNavigationItems = listOf(
    NavigationDestinationInfo(DesktopDestination.Certificate, "Certificates", Icons.Default.Lock),
    NavigationDestinationInfo(DesktopDestination.ConnectDevice, "Connect Device", Icons.Default.Devices),
)

/** The Settings destination shown directly above the branding footer. */
val settingsNavigationItem = NavigationDestinationInfo(DesktopDestination.Settings, "Settings", Icons.Default.Settings)
