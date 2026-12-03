package com.devuloopers.knet.ui.desktop.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.ui.graphics.vector.ImageVector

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
    NavigationDestinationInfo(DesktopDestination.ApiStudio, "API Studio", Icons.Default.Navigation),
)

/** Destinations for interception, network simulation, and traffic handling. */
val trafficControlNavigationItems = listOf(
    NavigationDestinationInfo(DesktopDestination.Breakpoints, "Intercepts", Icons.Default.PauseCircle),
    NavigationDestinationInfo(DesktopDestination.NetworkConditions, "Network Conditions", Icons.Default.Speed),
    NavigationDestinationInfo(DesktopDestination.ProtectedTraffic, "Protected Traffic", Icons.Default.Security),
)

/** Device onboarding and certificate setup destinations. */
val setupNavigationItems = listOf(
    NavigationDestinationInfo(DesktopDestination.ConnectDevice, "Connect Device", Icons.Default.Devices),
    NavigationDestinationInfo(DesktopDestination.Certificate, "Certificates", Icons.Default.Lock),
)

/** Local tools and settings. */
val utilityNavigationItems = listOf(
    NavigationDestinationInfo(DesktopDestination.JwtDecoder, "JWT decoder", Icons.Default.DataObject),
    NavigationDestinationInfo(DesktopDestination.Settings, "Settings", Icons.Default.Settings),
)
