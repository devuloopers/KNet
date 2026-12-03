package com.devuloopers.knet.application.contract.breakpoint

import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.io.encoding.Base64

import com.devuloopers.knet.domain.rules.model.BreakpointPhase
import com.devuloopers.knet.domain.rules.model.BreakpointRule
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.model.HttpRequestSnapshot
import com.devuloopers.knet.traffic.model.HttpResponseSnapshot
import com.devuloopers.knet.traffic.model.TrafficOrigin
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import kotlinx.coroutines.flow.StateFlow

/** Bounded immutable body value exposed to an authorized breakpoint editor. */
@Serializable(with = BreakpointBodySerializer::class)
public class BreakpointBody(bytes: ByteArray) {
    private val content: ByteArray = bytes.copyOf()

    init {
        require(content.size <= 64 * 1024 * 1024) { "Breakpoint body exceeds the application hard limit." }
    }

    /** Number of editable bytes. */
    public val size: Int
        get() = content.size

    /** Returns a defensive copy owned by the caller. */
    public fun copyBytes(): ByteArray = content.copyOf()

    /**
     * Returns a defensive prefix whose size does not exceed [maximumBytes].
     *
     * @param maximumBytes Positive upper bound for the returned copy.
     * @return Independent byte array containing at most the requested prefix.
     * @throws IllegalArgumentException when [maximumBytes] is not positive.
     */
    public fun copyBytes(maximumBytes: Int): ByteArray {
        require(maximumBytes > 0) { "Maximum breakpoint body copy size must be positive." }
        return content.copyOf(minOf(content.size, maximumBytes))
    }

    public override fun equals(other: Any?): Boolean =
        other is BreakpointBody && content.contentEquals(other.content)

    public override fun hashCode(): Int = content.contentHashCode()

    public override fun toString(): String = "BreakpointBody(size=$size)"
}

/** Compact wire encoding for an editable interception body. */
public object BreakpointBodySerializer : KSerializer<BreakpointBody> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("KNetBreakpointBody", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: BreakpointBody) {
        encoder.encodeString(Base64.encode(value.copyBytes()))
    }
    override fun deserialize(decoder: Decoder): BreakpointBody =
        BreakpointBody(Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(decoder.decodeString()))
}

/** One engine-owned candidate presented to the application breakpoint coordinator. */
@Serializable
public data class BreakpointCandidate(
    public val exchangeId: ExchangeId,
    public val phase: BreakpointPhase,
    public val request: HttpRequestSnapshot,
    public val requestBody: BreakpointBody? = null,
    public val requestObservedBodyBytes: Long = requestBody?.size?.toLong() ?: 0L,
    public val response: HttpResponseSnapshot? = null,
    public val responseBody: BreakpointBody? = null,
    public val responseObservedBodyBytes: Long = responseBody?.size?.toLong() ?: 0L,
    public val retainedTransportBytes: Long = 0L,
    public val origin: TrafficOrigin = TrafficOrigin.ProxyClient,
    public val startedAtEpochMillis: Long,
    /** Verified execution workspace captured before parsing or UI selection. */
    public val workspace: PolicyWorkspace = PolicyWorkspace.Other,
) {
    init {
        require(requestObservedBodyBytes >= 0L) { "Observed request body bytes must not be negative." }
        require(responseObservedBodyBytes >= 0L) { "Observed response body bytes must not be negative." }
        require(retainedTransportBytes >= 0L) { "Retained transport bytes must not be negative." }
        require(phase != BreakpointPhase.BOTH) { "A breakpoint candidate must have one concrete phase." }
        require(phase != BreakpointPhase.RESPONSE || response != null) {
            "A response breakpoint candidate requires response metadata."
        }
    }

    /** Total bytes retained while this candidate is pending. */
    public val retainedBytes: Long
        get() = (requestBody?.size ?: 0).toLong() +
            (responseBody?.size ?: 0).toLong() +
            retainedTransportBytes
}

/** Explicit ownership intent for an intercepted message body. */
@Serializable
public sealed interface BreakpointBodyEdit {
    /** Preserve the original transport bytes without decoding or copying them into an edit. */
    @Serializable
    public data object Unchanged : BreakpointBodyEdit

    /** Replace the original body, including with an intentionally empty body. */
    @Serializable
    public data class Replace(
        public val body: BreakpointBody,
    ) : BreakpointBodyEdit
}

/** Validated request replacement returned to the transport. */
@Serializable
public data class BreakpointRequestEdit(
    public val request: HttpRequestSnapshot,
    public val body: BreakpointBodyEdit = BreakpointBodyEdit.Unchanged,
)

/** Validated response replacement returned to the transport. */
@Serializable
public data class BreakpointResponseEdit(
    public val response: HttpResponseSnapshot,
    public val body: BreakpointBodyEdit = BreakpointBodyEdit.Unchanged,
)

/** Terminal decision for one matched breakpoint candidate. */
@Serializable
public sealed interface BreakpointDecision {
    /** Resume with the original message. */
    @Serializable
    public data object ContinueUnchanged : BreakpointDecision

    /** Resume a request-phase interception with a validated request edit. */
    @Serializable
    public data class ResumeRequest(
        public val edit: BreakpointRequestEdit,
    ) : BreakpointDecision

    /** Resume a response-phase interception with a validated response edit. */
    @Serializable
    public data class ResumeResponse(
        public val edit: BreakpointResponseEdit,
    ) : BreakpointDecision

    /** Drop the exchange and close its transport. */
    @Serializable
    public data object Drop : BreakpointDecision
}

/** Immutable pending record safe to expose to an authorized presentation. */
@Serializable
public data class PendingBreakpoint(
    public val id: String,
    public val ruleId: String,
    public val candidate: BreakpointCandidate,
)

/** Aggregate requirements read synchronously by the proxy pipeline at connection setup. */
public data class BreakpointRequirements(
    public val hasRequestRules: Boolean,
    public val hasResponseRules: Boolean,
    public val maxEditableBodyBytes: Int,
)

/** Independently configurable limits for the intentional breakpoint pause path. */
public data class BreakpointLimits(
    public val maxPendingConnections: Int = 32,
    public val maxPendingBytes: Long = 32L * 1024L * 1024L,
    public val maxEditableBodyBytes: Int = 10 * 1024 * 1024,
    public val maxEditedHeaderCount: Int = 512,
    public val maxEditedHeaderBytes: Int = 1024 * 1024,
    public val maxTrackedProtocolExchanges: Int = 1_024,
    public val decisionTimeoutMillis: Long = 120_000L,
) {
    init {
        require(maxPendingConnections in 1..10_000) { "Pending breakpoint limit is invalid." }
        require(maxPendingBytes in 1L..(1024L * 1024L * 1024L)) { "Pending byte limit is invalid." }
        require(maxEditableBodyBytes in 1..(64 * 1024 * 1024)) { "Editable body limit is invalid." }
        require(maxEditedHeaderCount in 1..10_000) { "Edited header count limit is invalid." }
        require(maxEditedHeaderBytes in 1..(16 * 1024 * 1024)) { "Edited header byte limit is invalid." }
        require(maxTrackedProtocolExchanges in 1..100_000) {
            "Tracked protocol exchange limit is invalid."
        }
        require(decisionTimeoutMillis in 100L..3_600_000L) { "Breakpoint timeout is invalid." }
    }
}

/** Engine-facing application contract containing no Netty, persistence, or UI types. */
public interface BreakpointGate {
    /** Scoped cheap prefilter, using admitted identity instead of desktop selection. */
    public fun mayInterceptFor(workspace: PolicyWorkspace, request: HttpRequestSnapshot, phase: BreakpointPhase): Boolean = mayIntercept(request, phase)

    /** Current immutable aggregation/body requirements. */
    public val requirements: StateFlow<BreakpointRequirements>

    /** Returns whether any enabled rule can match this request at [phase] before body inspection. */
    public fun mayIntercept(request: HttpRequestSnapshot, phase: BreakpointPhase): Boolean

    /** Matches, admits, publishes, awaits, and terminally removes one candidate. */
    public suspend fun intercept(candidate: BreakpointCandidate): BreakpointDecision

    /** Cancels pending decisions and releases protocol observations for a disconnected exchange. */
    public fun cancelExchange(exchangeId: ExchangeId)

    /** Releases protocol observations after an exchange completes without a full response candidate. */
    public fun releaseExchange(exchangeId: ExchangeId)
}

/** Pending decisions and snapshots available to the Desktop and IDE presentations. */
public interface BreakpointInteraction {
    /** Pending HTTP requests and responses in capture order. */
    public val pendingBreakpoints: StateFlow<List<PendingBreakpoint>>
    /** Applies one decision when that candidate is still suspended. */
    public suspend fun resolve(pendingId: String, decision: BreakpointDecision): Boolean
    /** Drops pending exchanges matching one logical request. */
    public suspend fun dropMatching(url: String, method: String): Int
    /** Drops all pending HTTP exchanges. */
    public suspend fun clear(): Int
}

/** Process-owned rule, timeout and pending-interception controls. */
public interface BreakpointControl : BreakpointInteraction {
    public val isEnabled: StateFlow<Boolean>

    public fun replaceRules(rules: List<BreakpointRule>)
    public suspend fun setEnabled(enabled: Boolean)
    public fun setDecisionTimeoutMillis(timeoutMillis: Long)
}

/** Runtime-facing contract that prevents breakpoint suspension while capture is detached. */
public interface BreakpointCaptureAvailability {
    /**
     * Updates whether captured exchanges may enter breakpoint suspension.
     *
     * Disabling availability continues every pending decision unchanged. It deliberately does not
     * alter [BreakpointGate.requirements], so transport pipelines and client connections stay stable.
     */
    public suspend fun setCaptureAvailable(available: Boolean)

    /** Changes new-pause admission per source while preserving every already pending decision. */
    public suspend fun setCaptureAdmission(policy: com.devuloopers.knet.application.contract.traffic.CaptureAdmissionPolicy): Unit = Unit
}
