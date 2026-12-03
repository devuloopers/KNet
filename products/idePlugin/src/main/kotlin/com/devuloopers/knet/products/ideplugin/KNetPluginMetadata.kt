package com.devuloopers.knet.products.ideplugin

import com.intellij.ide.plugins.IdeaPluginDescriptor
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.openapi.extensions.PluginId

/** Looks up the installed KNet descriptor that supplies the version and bundled runtime path. */
internal fun knetPluginDescriptor(): IdeaPluginDescriptor? =
    PluginManagerCore.getPlugin(PluginId.getId("com.devuloopers.knet.androidstudio"))
