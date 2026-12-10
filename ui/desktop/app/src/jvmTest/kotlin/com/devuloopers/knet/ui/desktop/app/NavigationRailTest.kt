package com.devuloopers.knet.ui.desktop.app

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationController
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationState
import com.devuloopers.knet.ui.desktop.app.navigation.settingsNavigationItem
import com.devuloopers.knet.ui.desktop.app.navigation.setupNavigationItems
import com.devuloopers.knet.ui.desktop.app.navigation.workspaceNavigationGroups
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Unit tests verifying NavigationRail destination configuration and state rules.
 */
class NavigationRailTest {

    @Test
    fun `shared rail keeps setup shortcuts directly above Settings`() {
        assertEquals(
            listOf(
                listOf(DesktopDestination.Traffic, DesktopDestination.ApiStudio),
                listOf(
                    DesktopDestination.Breakpoints,
                    DesktopDestination.NetworkConditions,
                    DesktopDestination.ProtectedTraffic,
                ),
                listOf(DesktopDestination.Tools),
            ),
            workspaceNavigationGroups.map { group -> group.map { it.destination } },
        )
        assertEquals(
            listOf(
                DesktopDestination.Certificate,
                DesktopDestination.ConnectDevice,
                DesktopDestination.Settings,
            ),
            (setupNavigationItems + settingsNavigationItem).map { it.destination },
        )
    }

    @Test
    fun `verify traffic is default startup destination`() {
        val controller = NavigationController()
        assertEquals(DesktopDestination.Traffic, controller.currentDestination.value)
    }

    @Test
    fun `verify navigation state expansion transitions`() {
        val state = NavigationState()
        assertFalse(state.isExpanded)

        state.onPointerEnter()
        assertTrue(state.isExpanded)

        state.onPointerExit()
        assertFalse(state.isExpanded)
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun `a destination click and Escape keep the rail collapsed until pointer exit`() {
        val state = NavigationState()
        val escape = KeyEvent(Key.Escape, KeyEventType.KeyDown)

        state.onPointerEnter()
        state.onItemClick()
        state.onPointerEnter()
        assertFalse(state.isExpanded)
        assertFalse(state.handleKeyEvent(escape))

        state.onPointerExit()
        state.onPointerEnter()
        assertTrue(state.isExpanded)
        assertTrue(state.handleKeyEvent(escape))
        state.onPointerEnter()
        assertFalse(state.isExpanded)

        state.onPointerExit()
        state.onPointerEnter()
        assertTrue(state.isExpanded)
    }
}
