package com.devuloopers.knet.ui.core.components.popup

import androidx.compose.ui.window.PopupProperties

/**
 * Creates popup options for the current host while preserving KNet's default clipping and sizing.
 *
 * @param focusable Whether the popup receives keyboard focus.
 * @param dismissOnBackPress Whether pressing Back or Escape requests dismissal.
 * @param dismissOnClickOutside Whether a pointer click outside requests dismissal.
 */
expect fun knetPopupProperties(
    focusable: Boolean,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
): PopupProperties
