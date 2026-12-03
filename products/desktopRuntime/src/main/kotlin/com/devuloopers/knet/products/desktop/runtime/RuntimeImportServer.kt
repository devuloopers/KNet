package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.desktopruntime.RuntimeImportCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeImportResult
import com.devuloopers.knet.application.contract.importcapture.CaptureImportProgress
import com.devuloopers.knet.application.contract.importcapture.CaptureImportRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.core.Koin

/** Hands file parsing to background tasks so an import cannot stall capture commands. */
internal class RuntimeImportServer(private val koin: Koin, private val scope: CoroutineScope) {
    private val tasks = mutableMapOf<String, ImportTask>()
    private val repository: CaptureImportRepository get() = koin.get()

    /** Owns validation tasks until the request client claims or cancels them. */
    suspend fun execute(command: RuntimeImportCommand): RuntimeImportResult = when (command) {
        is RuntimeImportCommand.Open -> {
            require(command.taskId !in tasks && tasks.size < 4) { "Too many active imports." }
            val progress = MutableStateFlow<CaptureImportProgress?>(null)
            val result = CompletableDeferred<RuntimeImportResult>()
            val job = scope.launch(Dispatchers.IO) {
                try {
                    result.complete(RuntimeImportResult.Opened(repository.open(command.path) { progress.value = it }))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: IllegalArgumentException) {
                    result.complete(RuntimeImportResult.Failed(failure.message ?: "The capture format is invalid."))
                } catch (_: Exception) {
                    result.complete(RuntimeImportResult.Failed("KNet could not open this capture file."))
                }
            }
            tasks[command.taskId] = ImportTask(job, progress, result)
            RuntimeImportResult.Accepted
        }
        is RuntimeImportCommand.Poll -> {
            val task = tasks[command.taskId]
            when {
                task == null -> RuntimeImportResult.Failed("The import is no longer available.")
                !task.result.isCompleted -> RuntimeImportResult.Pending(task.progress.value)
                else -> tasks.remove(command.taskId)!!.result.await()
            }
        }
        is RuntimeImportCommand.Cancel -> {
            tasks.remove(command.taskId)?.let { task ->
                task.job.cancelAndJoin()
                if (task.result.isCompleted) {
                    (task.result.await() as? RuntimeImportResult.Opened)?.let { repository.close(it.capture.id) }
                }
            }
            RuntimeImportResult.Accepted
        }
        is RuntimeImportCommand.Page -> RuntimeImportResult.Rows(repository.page(command.captureId, command.offset, command.limit))
        is RuntimeImportCommand.Record -> RuntimeImportResult.Record(repository.record(command.captureId, command.index))
        is RuntimeImportCommand.Body -> RuntimeImportResult.Body(repository.body(command.captureId, command.body, command.limit))
        is RuntimeImportCommand.Close -> {
            repository.close(command.captureId)
            RuntimeImportResult.Accepted
        }
    }

    private data class ImportTask(val job: Job, val progress: MutableStateFlow<CaptureImportProgress?>,
        val result: CompletableDeferred<RuntimeImportResult>)
}
