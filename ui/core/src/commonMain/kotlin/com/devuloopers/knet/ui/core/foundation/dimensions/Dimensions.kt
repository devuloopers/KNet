package com.devuloopers.knet.ui.core.foundation.dimensions

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Immutable dimension tokens defining explicit heights, widths, icon sizes, and responsive layout minimums.
 */
@Immutable
data class Dimensions(
    /** Desktop device workspace strip uses one shared height and one-line width budget. */
    val workspaceTabHeight: Dp = 40.dp,
    val workspaceTabMinWidth: Dp = 140.dp,
    val workspaceTabMaxWidth: Dp = 360.dp,
    /** Compact tab controls are vertically centered within the existing workspace strip. */
    val workspaceTabControlHeight: Dp = 32.dp,
    val workspaceTabCornerRadius: Dp = 8.dp,
    val workspaceTabGap: Dp = 6.dp,
    /** Space reserved for native macOS traffic lights when drawing into full-window content. */
    val nativeWindowControlsInset: Dp = 84.dp,
    /** Windows caption-button reservation until the native peer reports its measured width. */
    val windowsWindowControlsInset: Dp = 138.dp,
    val toolbarHeight: Dp = 32.dp,
    /** Bounds optional operational status text so scrollable toolbars retain practical travel distance. */
    val toolbarStatusMaxWidth: Dp = 240.dp,
    /** Shared manager headers reserve consistent title/subtitle height before feature content begins. */
    val screenHeaderMinHeight: Dp = 48.dp,
    val statusBarHeight: Dp = 24.dp,
    /** Shared height aligns the Traffic statistics footer with the navigation footer. */
    val statisticsBarHeight: Dp = 48.dp,
    val navigationWidth: Dp = 48.dp,
    /** Width of a docked navigation rail when destination labels are visible. */
    val expandedNavigationWidth: Dp = 180.dp,
    val sidebarWidth: Dp = 240.dp,
    val tableRowHeight: Dp = 26.dp,
    /** Keeps the Traffic column header and inspector tabs level across the split pane. */
    val trafficHeaderHeight: Dp = 34.dp,
    /** Readable saved-rule tables retain their columns and use shared horizontal overflow below this width. */
    val managerTableMinWidth: Dp = 1080.dp,
    /** Rows with inline switches and edit/delete controls. */
    val managerTableRowHeight: Dp = 42.dp,
    val buttonHeightCompact: Dp = 24.dp,
    val buttonHeightStandard: Dp = 28.dp,
    val buttonHeightLarge: Dp = 34.dp,
    val buttonHeightTouch: Dp = 48.dp,
    val inputHeightCompact: Dp = 26.dp,
    val inputHeightStandard: Dp = 30.dp,
    val iconSizeSmall: Dp = 14.dp,
    val iconSizeMedium: Dp = 16.dp,
    val iconSizeLarge: Dp = 20.dp,
    val splitterSize: Dp = 4.dp,
    /** Invisible splitter interaction width, independent of the painted divider thickness. */
    val splitterHitTargetSize: Dp = 8.dp,
    val scrollbarWidth: Dp = 8.dp,
    val borderWidth: Dp = 1.dp,
    val dividerThickness: Dp = 1.dp,
    // Responsive Layout & Window Sizing Tokens
    /** Shared context menus keep one-line action labels and expose adjacent child panels. */
    val contextMenuMinWidth: Dp = 200.dp,
    val contextMenuMaxWidth: Dp = 320.dp,
    /** Makes room for about six two-line entries in a scrollable action dropdown. */
    val actionDropdownListMaxHeight: Dp = 288.dp,
    /** Preserves room for pinned controls when a window is too short to place the menu beside the anchor. */
    val actionDropdownMinimumHeight: Dp = 112.dp,
    val toolbarButtonMinWidth: Dp = 32.dp,
    val searchFieldMinWidth: Dp = 160.dp,
    /** Space needed for a readable find field, match count and inline search options. */
    val editorSearchToolbarExpandedMinWidth: Dp = 400.dp,
    val inspectorMinWidth: Dp = 320.dp,
    val inspectorMaxWidth: Dp = 500.dp,
    /** Message navigation and payload retain readable independent panes under shared horizontal overflow. */
    val inspectorMessageListWidth: Dp = 210.dp,
    val inspectorMessageDetailMinWidth: Dp = 300.dp,
    /** Preferred input-editor height in the comparison workspace. */
    val comparisonInputHeight: Dp = 128.dp,
    /** Keeps comparison inputs from taking over a short docked tool window. */
    val comparisonInputHeightFraction: Float = 0.25f,
    /** Reserved gutter for a document line number and a change symbol. */
    val comparisonLineGutterWidth: Dp = 64.dp,
    /** Square workspace entry used by setup and utility catalogs. */
    val workspaceEntryCardSize: Dp = 300.dp,
    /** Size of the icon background on a workspace entry. */
    val workspaceEntryIconTileSize: Dp = 72.dp,
    /** Size of the glyph centered in a workspace entry icon tile. */
    val workspaceEntryIconSize: Dp = 36.dp,
    /** Space before the status and action rows on a workspace entry. */
    val workspaceEntryActionGap: Dp = 18.dp,
    /** Maximum share of the owning window's content height used by an inspection card. */
    val inspectionPreviewHeightFraction: Float = 0.70f,
    /** Width cap for a compact dialog with a single field and a short preview. */
    val dialogWidthCompact: Dp = 440.dp,
    val dialogWidthMedium: Dp = 520.dp,
    /** Shared capture/file action surfaces use one bounded, scrollable desktop layout. */
    val dialogWidthLarge: Dp = 680.dp,
    /** Width of the selection pane in a manager dialog. */
    val managerDialogListWidth: Dp = 208.dp,
    /** Minimum width for an adjacent manager detail pane before switching to a selector. */
    val managerDialogDetailMinWidth: Dp = 380.dp,
    /** Preferred height of the independently scrollable manager panes. */
    val managerDialogBodyHeight: Dp = 288.dp,
    val dialogContentMaxHeight: Dp = 700.dp,
    val fileDropTargetHeight: Dp = 120.dp,
    val sideDrawerWidth: Dp = 720.dp,
    val expandedSideDrawerWidth: Dp = 880.dp,
    /** Initial floating desktop window occupies this fraction of each usable screen dimension. */
    val initialWindowScreenFraction: Float = 0.8f,
    val minimumWindowWidth: Dp = 1024.dp,
    val minimumWindowHeight: Dp = 600.dp,
    /** Narrowest native standalone window as a fraction of its monitor's usable width. */
    val minimumFloatingWindowWidthFraction: Float = 0.9f,
)

/**
 * Default Dimensions instance.
 */
val KNetDimensions: Dimensions = Dimensions()
