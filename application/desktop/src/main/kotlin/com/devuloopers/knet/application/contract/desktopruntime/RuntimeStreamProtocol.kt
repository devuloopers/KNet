package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.traffic.ProtocolMessagePage
import com.devuloopers.knet.application.contract.traffic.ProtocolMessagePageQuery
import com.devuloopers.knet.application.contract.traffic.ProtocolMessagePresentation
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.id.ProtocolMessageId
import kotlinx.serialization.Serializable

/** Reads framed stream metadata and previews from the selected traffic source. */
@Serializable
public sealed interface RuntimeStreamCommand {
    /** Reads the current invalidation revision without loading messages. */
    @Serializable public data class Revision(public val exchange: ExchangeId) : RuntimeStreamCommand
    /** Reads one bounded page for an exchange. */
    @Serializable public data class Page(public val query: ProtocolMessagePageQuery) : RuntimeStreamCommand
    /** Reads and decodes a selected message from its canonical body reference. */
    @Serializable public data class Body(public val exchange: ExchangeId, public val message: ProtocolMessageId) : RuntimeStreamCommand
}

/** Bounded replies produced by the shared stream inspection workflows. */
@Serializable
public sealed interface RuntimeStreamResult {
    /** Latest message change signal. */
    @Serializable public data class Revision(public val value: Long) : RuntimeStreamResult
    /** One page of metadata without payloads. */
    @Serializable public data class Page(public val value: ProtocolMessagePage) : RuntimeStreamResult
    /** A raw preview and any protocol-specific decode. A null preview represents an empty body. */
    @Serializable public data class Body(
        public val preview: RuntimeBodyPreview?,
        public val presentation: ProtocolMessagePresentation? = null,
    ) : RuntimeStreamResult
    /** The exchange or the selected payload is unavailable. */
    @Serializable public data object Unavailable : RuntimeStreamResult
}
