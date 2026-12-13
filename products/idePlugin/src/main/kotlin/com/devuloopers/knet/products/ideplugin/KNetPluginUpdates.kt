package com.devuloopers.knet.products.ideplugin

import com.intellij.ide.plugins.PluginUpdateStatus
import com.intellij.ide.plugins.StandalonePluginUpdateChecker
import com.intellij.notification.NotificationGroupManager
import com.intellij.openapi.Disposable
import com.intellij.openapi.components.Service
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.updateSettings.impl.UpdateSettings
import com.intellij.openapi.util.Disposer
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Shares the host's KNet update result across all KNet tool windows in one IDE process. */
@Service(Service.Level.APP)
internal class KNetPluginUpdates(scope: CoroutineScope) : Disposable {
    private val checker by lazy {
        knetPluginDescriptor()?.let { descriptor ->
            IdePluginUpdateChecker(descriptor.pluginId).also { Disposer.register(this, it) }
        }
    }

    /** A version confirmed by the IDE, or null until a compatible update is available. */
    val availableVersion = flow {
        val hostChecker = checker ?: return@flow
        while (true) {
            emit(hostChecker.confirmedVersion())
            delay(1.hours)
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

    override fun dispose() = Unit
}

private class IdePluginUpdateChecker(pluginId: PluginId) : StandalonePluginUpdateChecker(
    pluginId,
    "com.devuloopers.knet.androidstudio.lastUpdateCheck",
    NotificationGroupManager.getInstance().getNotificationGroup("KNet Plugin Updates"),
    null,
) {
    override fun skipUpdateCheck(): Boolean = !UpdateSettings.getInstance().isPluginsCheckNeeded

    suspend fun confirmedVersion(): String? = withContext(Dispatchers.IO) {
        if (skipUpdateCheck()) return@withContext null
        suspendCancellableCoroutine { continuation ->
            try {
                // The public checker delegates to the IDE's plugin update service and delivers the result on the EDT.
                updateCheck { status ->
                    continuation.resume(compatibleUpdateVersion(pluginId, status))
                    true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                continuation.resume(null)
            }
        }
    }
}

/** Accepts only the host's positive update result for the installed plugin ID. */
internal fun compatibleUpdateVersion(pluginId: PluginId, status: PluginUpdateStatus): String? =
    (status as? PluginUpdateStatus.Update)?.pluginDescriptor
        ?.takeIf { it.pluginId == pluginId }?.version?.takeIf(String::isNotBlank)
