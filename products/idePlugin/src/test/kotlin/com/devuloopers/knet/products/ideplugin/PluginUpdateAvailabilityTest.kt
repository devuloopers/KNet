package com.devuloopers.knet.products.ideplugin

import com.intellij.ide.plugins.PluginNode
import com.intellij.ide.plugins.PluginUpdateStatus
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.updateSettings.impl.PluginDownloader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Covers which IDE update results can turn on the KNet badge. */
class PluginUpdateAvailabilityTest {
    private val knet = PluginId.getId("com.devuloopers.knet.androidstudio")

    @Test
    fun `only the confirmed KNet result exposes a badge version`() {
        assertEquals("0.2.6", compatibleUpdateVersion(knet, updateFor(knet, "0.2.6")))
        assertNull(compatibleUpdateVersion(knet, updateFor(PluginId.getId("example.other"), "0.2.6")))
    }

    @Test
    fun `current and failed checks leave the badge hidden`() {
        assertNull(compatibleUpdateVersion(knet, PluginUpdateStatus.LatestVersionInstalled))
        assertNull(compatibleUpdateVersion(knet, PluginUpdateStatus.CheckFailed("Offline")))
    }

    private fun updateFor(id: PluginId, version: String): PluginUpdateStatus.Update {
        val descriptor = PluginNode(id).apply {
            name = id.idString
            this.version = version
            downloadUrl = "https://example.invalid/plugin.zip"
        }
        return PluginUpdateStatus.Update(descriptor, PluginDownloader.createDownloader(descriptor))
    }
}
