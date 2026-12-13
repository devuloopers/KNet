package com.devuloopers.knet.products.desktop.window

import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.devuloopers.knet.ui.core.foundation.responsive.initialWindowBounds
import com.devuloopers.knet.ui.core.foundation.responsive.minimumFloatingWindowWidth
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.Window
import java.beans.PropertyChangeListener
import kotlin.math.ceil

/** Centers the initial window within the default display's usable logical coordinates. */
internal fun initialDesktopWindowBounds(): DpRect = initialWindowBounds(
    GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.usableArea(),
)

/**
 * Applies the shared width floor to the native window on its current monitor.
 * The returned registration removes the monitor-change listener when the window is disposed.
 */
internal fun Window.installDesktopMinimumWidth(): AutoCloseable {
    fun updateMinimumWidth() {
        val configuration = graphicsConfiguration ?: return
        val width = ceil(minimumFloatingWindowWidth(configuration.usableArea().width).value).toInt()
        val minimum = minimumSize
        if (minimum.width != width) minimumSize = Dimension(width, minimum.height)
    }

    var closed = false
    val listener = PropertyChangeListener {
        // Apply after AWT has finished switching the window peer to the destination display.
        EventQueue.invokeLater { if (!closed) updateMinimumWidth() }
    }
    addPropertyChangeListener("graphicsConfiguration", listener)
    updateMinimumWidth()
    return AutoCloseable {
        closed = true
        removePropertyChangeListener("graphicsConfiguration", listener)
    }
}

private fun GraphicsConfiguration.usableArea(): DpRect {
    val screen = bounds
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(this)
    return DpRect(
        (screen.x + insets.left).dp,
        (screen.y + insets.top).dp,
        (screen.x + screen.width - insets.right).dp,
        (screen.y + screen.height - insets.bottom).dp,
    )
}
