package com.devuloopers.knet.ui.core.components.popup

import androidx.compose.ui.window.PopupProperties

/** Applies the shared popup options to Android's window implementation. */
actual fun knetPopupProperties(
    focusable: Boolean,
    dismissOnBackPress: Boolean,
    dismissOnClickOutside: Boolean,
): PopupProperties = PopupProperties(
    focusable = focusable,
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
)
