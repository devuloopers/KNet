package com.devuloopers.knet.products.desktop.di

import com.devuloopers.knet.products.desktoppresentation.apiStudioPresentationBindings
import com.devuloopers.knet.products.desktop.di.breakpoint.breakpointPresentationBindings
import com.devuloopers.knet.products.desktop.di.certificate.certificatePresentationBindings
import com.devuloopers.knet.products.desktop.di.connectivity.connectivityPresentationBindings
import com.devuloopers.knet.products.desktop.di.httppanel.httpPanelBindings
import com.devuloopers.knet.products.desktop.di.networkconditions.networkConditionsPresentationBindings
import com.devuloopers.knet.products.desktop.di.protectedtraffic.protectedTrafficPresentationBindings
import com.devuloopers.knet.products.desktop.di.settings.settingsPresentationBindings
import com.devuloopers.knet.products.desktop.di.traffic.trafficPresentationBindings
import com.devuloopers.knet.products.desktop.di.workspace.workspacePresentationBindings
import org.koin.core.module.Module

/**
 * The desktop product's composition root.
 *
 * Every binding is grouped by its owning feature. Infrastructure, data, application, and UI
 * modules expose types and contracts but do not define product assembly.
 */
object DesktopModules {

    /** Runtime services shared with the headless process. */
    val runtime: List<Module> get() = DesktopRuntimeModules.modules

    /** Lazily assembled view models, UI utilities, and standalone host adapters. */
    val presentation: List<Module> by lazy {
        listOf(
            apiStudioPresentationBindings,
            breakpointPresentationBindings,
            certificatePresentationBindings,
            connectivityPresentationBindings,
            httpPanelBindings,
            networkConditionsPresentationBindings,
            protectedTrafficPresentationBindings,
            settingsPresentationBindings,
            trafficPresentationBindings,
            workspacePresentationBindings,
        )
    }

    /** Complete standalone composition for integration tests. */
    val all: List<Module> get() = runtime + presentation
}
