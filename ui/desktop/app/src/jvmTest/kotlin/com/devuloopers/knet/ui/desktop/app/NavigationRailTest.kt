package com.devuloopers.knet.ui.desktop.app

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import com.devuloopers.knet.ui.desktop.app.navigation.DesktopDestination
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationController
import com.devuloopers.knet.ui.desktop.app.navigation.NavigationState
import com.devuloopers.knet.ui.desktop.app.navigation.primaryNavigationItems
import com.devuloopers.knet.ui.desktop.app.navigation.setupNavigationItems
import com.devuloopers.knet.ui.desktop.app.navigation.trafficControlNavigationItems
import com.devuloopers.knet.ui.desktop.app.navigation.utilityNavigationItems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Unit tests verifying NavigationRail destination configuration and state rules.
 */
class NavigationRailTest {

    @Test
    fun `verify destination list contains expected desktop destinations`() {
        val primaryDestinations = primaryNavigationItems.map { it.destination }
        val trafficControlDestinations = trafficControlNavigationItems.map { it.destination }
        val setupDestinations = setupNavigationItems.map { it.destination }
        val utilityDestinations = utilityNavigationItems.map { it.destination }
        val destinations = primaryDestinations + trafficControlDestinations + setupDestinations + utilityDestinations

        assertEquals(9, destinations.size)
        assertEquals(listOf(DesktopDestination.Settings), utilityDestinations)
        assertTrue(destinations.contains(DesktopDestination.Traffic))
        assertTrue(destinations.contains(DesktopDestination.ConnectDevice))
        assertTrue(destinations.contains(DesktopDestination.ApiStudio))
        assertTrue(destinations.contains(DesktopDestination.NetworkConditions))
        assertTrue(destinations.contains(DesktopDestination.ProtectedTraffic))
        assertTrue(destinations.contains(DesktopDestination.Breakpoints))
        assertTrue(destinations.contains(DesktopDestination.Certificate))
        assertTrue(destinations.contains(DesktopDestination.Settings))
        assertEquals(
            listOf(
                DesktopDestination.Traffic,
                DesktopDestination.ApiStudio,
            ),
            primaryDestinations,
        )
        assertEquals(
            listOf(
                DesktopDestination.Breakpoints,
                DesktopDestination.NetworkConditions,
                DesktopDestination.ProtectedTraffic,
            ),
            trafficControlDestinations,
        )
        assertEquals(
            listOf(DesktopDestination.ConnectDevice, DesktopDestination.Certificate, DesktopDestination.Tools),
            setupDestinations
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
