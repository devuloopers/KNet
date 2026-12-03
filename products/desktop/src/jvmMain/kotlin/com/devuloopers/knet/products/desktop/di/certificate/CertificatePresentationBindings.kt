package com.devuloopers.knet.products.desktop.di.certificate

import com.devuloopers.knet.application.contract.certificate.CertificateManagement
import com.devuloopers.knet.ui.desktop.certificate.viewmodel.CertificateViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** View models and host adapters used by the Desktop workspace. */
internal val certificatePresentationBindings: Module = module {
    viewModel { CertificateViewModel(get<CertificateManagement>()) }
}
