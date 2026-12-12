package com.devuloopers.knet.products.desktop.di

import com.devuloopers.knet.products.desktop.di.apistudio.apiStudioBindings
import com.devuloopers.knet.products.desktop.di.breakpoint.breakpointBindings
import com.devuloopers.knet.products.desktop.di.certificate.certificateBindings
import com.devuloopers.knet.products.desktop.di.connectivity.connectivityBindings
import com.devuloopers.knet.products.desktop.di.inspection.inspectionBindings
import com.devuloopers.knet.products.desktop.di.networkconditions.networkConditionsBindings
import com.devuloopers.knet.products.desktop.di.platform.desktopPlatformBindings
import com.devuloopers.knet.products.desktop.di.protectedtraffic.protectedTrafficBindings
import com.devuloopers.knet.products.desktop.di.proxy.proxyBindings
import com.devuloopers.knet.products.desktop.di.request.requestDescriptorBindings
import com.devuloopers.knet.products.desktop.di.settings.settingsBindings
import com.devuloopers.knet.products.desktop.di.traffic.trafficBindings
import com.devuloopers.knet.products.desktop.di.workspace.workspaceBindings
import org.koin.core.module.Module

/** Composition shared by standalone and headless KNet hosts. */
object DesktopRuntimeModules {
    /** Runtime services and application operations that are available without a window. */
    val modules: List<Module> = listOf(
        desktopPlatformBindings,
        apiStudioBindings,
        breakpointBindings,
        certificateBindings,
        connectivityBindings,
        inspectionBindings,
        networkConditionsBindings,
        protectedTrafficBindings,
        proxyBindings,
        requestDescriptorBindings,
        settingsBindings,
        trafficBindings,
        workspaceBindings,
    )
}
