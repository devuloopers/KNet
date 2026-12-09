package com.devuloopers.knet.products.ideplugin

import com.intellij.ide.plugins.cl.PluginAwareClassLoader
import com.intellij.openapi.extensions.PluginDescriptor

/** Looks up the installed KNet descriptor that supplies the version and bundled runtime path. */
internal fun knetPluginDescriptor(): PluginDescriptor? =
    (KNetRuntimeService::class.java.classLoader as? PluginAwareClassLoader)?.pluginDescriptor
