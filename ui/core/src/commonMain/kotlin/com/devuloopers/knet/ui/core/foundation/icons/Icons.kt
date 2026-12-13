package com.devuloopers.knet.ui.core.foundation.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Single entry point for core vector iconography across KNet Design System.
 */
@Immutable
object KNetIcons {
    val Search: ImageVector = Icons.Default.Search
    val Clear: ImageVector = Icons.Default.Clear
    val Close: ImageVector = Icons.Default.Close
    val Add: ImageVector = Icons.Default.Add
    val Delete: ImageVector = Icons.Default.Delete
    val Edit: ImageVector = Icons.Default.Edit
    val Check: ImageVector = Icons.Default.Check
    val Refresh: ImageVector = Icons.Default.Refresh
    val Play: ImageVector = Icons.Default.PlayArrow
    val Settings: ImageVector = Icons.Default.Settings
    /** Wrench used for the Tools catalog in the workspace sidebar. */
    val Tools: ImageVector = Icons.Default.Build
    val ChevronDown: ImageVector = Icons.Default.KeyboardArrowDown
    /** Points to the previous result in a vertical list. */
    val ChevronUp: ImageVector = Icons.Default.KeyboardArrowUp
    val ChevronRight: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
    val Info: ImageVector = Icons.Default.Info
    /** Question-mark outline for contextual help and hover explanations. */
    val Help: ImageVector = Icons.AutoMirrored.Filled.HelpOutline
    /** Compact overflow trigger for secondary actions. */
    val More: ImageVector = Icons.Default.MoreHoriz
    val Warning: ImageVector = Icons.Default.Warning
    val Back: ImageVector = Icons.AutoMirrored.Filled.ArrowBack
    val List: ImageVector = Icons.AutoMirrored.Filled.List
    val Folder: ImageVector = Icons.Default.Folder
    val FolderOpen: ImageVector = Icons.Default.FolderOpen
    val Download: ImageVector = Icons.Default.FileDownload
    /** Upstream/upload direction, paired with the existing download icon. */
    val Upload: ImageVector = Icons.Default.FileUpload
    val History: ImageVector = Icons.Default.History
    val Save: ImageVector = Icons.Default.Save
    val Code: ImageVector = Icons.Default.Code
    val Send: ImageVector = Icons.AutoMirrored.Filled.Send
    /** Pointer used for API Studio navigation and request handoff. */
    val Navigation: ImageVector = Icons.Default.Navigation
    val Pause: ImageVector = Icons.Default.Pause
    /** Circled pause used for Intercepts navigation and rule actions. */
    val PauseCircle: ImageVector = Icons.Default.PauseCircle
    val Visibility: ImageVector = Icons.Default.Visibility
    val VisibilityOff: ImageVector = Icons.Default.VisibilityOff
    val Hub: ImageVector = Icons.Default.Hub
    /** Native camera permission and scan-entry affordance. */
    val Camera: ImageVector = Icons.Default.PhotoCamera
    val QrCodeScanner: ImageVector = Icons.Default.QrCodeScanner
    val Shield: ImageVector = Icons.Default.Shield
    /** Segmented shield used for Protected Traffic navigation and handling actions. */
    val Security: ImageVector = Icons.Default.Security
    val Lock: ImageVector = Icons.Default.Lock
    val Schedule: ImageVector = Icons.Default.Schedule
    val Wifi: ImageVector = Icons.Default.Wifi
    val Speed: ImageVector = Icons.Default.Speed
    val Desktop: ImageVector = Icons.Default.DesktopWindows
    val Phone: ImageVector = Icons.Default.PhoneAndroid
    val Image: ImageVector = Icons.Default.Image
}
