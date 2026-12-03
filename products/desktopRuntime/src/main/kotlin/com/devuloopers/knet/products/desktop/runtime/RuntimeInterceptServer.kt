package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.breakpoint.BreakpointInteraction
import com.devuloopers.knet.application.contract.breakpoint.ProtocolMessageBreakpointControl
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeInterceptCommand
import com.devuloopers.knet.application.contract.desktopruntime.RuntimeInterceptResult
import com.devuloopers.knet.application.usecase.breakpoint.PrepareBreakpointRuleDraftUseCase
import com.devuloopers.knet.application.usecase.graphql.ObserveGraphQLPersistedQueriesUseCase
import org.koin.core.Koin

/** Applies decisions to the same suspended exchanges that Desktop's editor sees. */
internal class RuntimeInterceptServer(private val koin: Koin) {
    /** Returns one current snapshot or commits one decision against the owning gate. */
    suspend fun execute(command: RuntimeInterceptCommand): RuntimeInterceptResult {
        val http = koin.get<BreakpointInteraction>()
        val messages = koin.get<ProtocolMessageBreakpointControl>()
        return when (command) {
            is RuntimeInterceptCommand.Pending -> {
                val exchanges = http.pendingBreakpoints.value
                val pendingMessages = messages.pendingProtocolMessages.value
                RuntimeInterceptResult.Pending(
                    exchanges.map { it.id }, pendingMessages.map { it.id },
                    exchanges.filterNot { it.id in command.knownExchanges },
                    pendingMessages.filterNot { it.id in command.knownMessages },
                    koin.get<ObserveGraphQLPersistedQueriesUseCase>().execute().value,
                )
            }
            is RuntimeInterceptCommand.Resolve -> RuntimeInterceptResult.Resolved(http.resolve(command.id, command.decision))
            is RuntimeInterceptCommand.ResolveMessage -> RuntimeInterceptResult.Resolved(messages.resolveProtocolMessage(command.id, command.decision))
            is RuntimeInterceptCommand.DropMatching -> RuntimeInterceptResult.Dropped(http.dropMatching(command.url, command.method))
            RuntimeInterceptCommand.Clear -> RuntimeInterceptResult.Dropped(http.clear())
            is RuntimeInterceptCommand.PrepareRule -> RuntimeInterceptResult.Draft(koin.get<PrepareBreakpointRuleDraftUseCase>().execute(
                command.exchangeId,
                http.pendingBreakpoints.value.firstOrNull { it.candidate.exchangeId == command.exchangeId }?.candidate,
            ))
        }
    }
}
