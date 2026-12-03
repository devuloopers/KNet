package com.devuloopers.knet.ui.core.components.popup

import androidx.compose.ui.window.PopupProperties

/** Uses the explicit constructor available in both Desktop and Android Studio's Compose libraries. */
actual fun knetPopupProperties(
    focusable: Boolean,
    dismissOnBackPress: Boolean,
    dismissOnClickOutside: Boolean,
): PopupProperties = PopupProperties(
    focusable = focusable,
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    clippingEnabled = true,
    usePlatformDefaultWidth = false,
    usePlatformInsets = true,
)
