package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.application.contract.tools.ToolsWorkspaceStore
import com.devuloopers.knet.application.usecase.tools.LoadToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.SaveToolsWorkspaceUseCase
import com.devuloopers.knet.application.usecase.tools.ToolsWorkspaceSession
import com.devuloopers.knet.data.tools.FileToolsWorkspaceStore
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.PathManager
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.time.Duration.Companion.seconds

/** Project-scoped owner of the Tools workspace, independent of the tool window's Swing lifetime. */
@Service(Service.Level.PROJECT)
internal class KNetToolsService(project: Project) : Disposable {
    private val bindings = koinApplication {
        modules(module {
            single<ToolsWorkspaceStore> {
                FileToolsWorkspaceStore(PathManager.getConfigDir().resolve("knet-tools").resolve(project.locationHash))
            }
            factory { LoadToolsWorkspaceUseCase(get()) }
            factory { SaveToolsWorkspaceUseCase(get()) }
            single { ToolsWorkspaceSession(get(), get(), Dispatchers.IO) }
        })
    }
    val session: ToolsWorkspaceSession = bindings.koin.get()
    private val shutdown = Thread({ session.drainOnShutdown(4.seconds) }, "knet-tools-shutdown")

    init { Runtime.getRuntime().addShutdownHook(shutdown) }

    override fun dispose() {
        session.close()
        // Tool-window disposal stays responsive. Keep the JVM shutdown hook until the writer has drained.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                session.closeAndJoin()
            } finally {
                runCatching { Runtime.getRuntime().removeShutdownHook(shutdown) }
                bindings.close()
            }
        }
    }
}
