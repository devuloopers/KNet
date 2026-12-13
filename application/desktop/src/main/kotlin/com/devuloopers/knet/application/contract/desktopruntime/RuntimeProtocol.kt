package com.devuloopers.knet.application.contract.desktopruntime

import com.devuloopers.knet.application.contract.connectivity.DeviceLanFirewallStatus
import com.devuloopers.knet.application.contract.connectivity.DeviceLanMethod
import com.devuloopers.knet.application.contract.device.DevicePresenceStatus
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.application.contract.device.SourceTrafficSnapshot
import com.devuloopers.knet.domain.graphql.GraphQLHttpDocument
import com.devuloopers.knet.traffic.inspection.InspectionAnnotation
import com.devuloopers.knet.application.contract.traffic.TrafficCopyPreset
import com.devuloopers.knet.application.contract.traffic.TrafficRecordFilter
import com.devuloopers.knet.application.contract.traffic.TrafficSource
import com.devuloopers.knet.application.contract.traffic.TrafficArrivals
import com.devuloopers.knet.application.contract.traffic.TrafficArrivalCheckpoint
import com.devuloopers.knet.application.contract.traffic.TrafficReadPoint
import com.devuloopers.knet.application.contract.traffic.TrafficSeenCheckpoint
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.connectivity.model.WifiSharingState
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Operations allowed over the private IDE parent/child connection. */
@Serializable
public sealed interface RuntimeRequest {
    /** Checks the protocol and reads the source-specific capture and listener state. */
    @Serializable public data class Status(public val source: RuntimeTrafficSource) : RuntimeRequest

    /** Reads cumulative socket byte counts for the selected source. */
    @Serializable public data class Throughput(public val source: RuntimeTrafficSource) : RuntimeRequest

    /** Loads a bounded live page from the selected source, optionally after a returned cursor. */
    @Serializable public data class Page(
        public val source: RuntimeTrafficSource,
        public val cursor: String? = null,
        public val filters: RuntimeTrafficFilters = RuntimeTrafficFilters(),
        public val window: RuntimeTrafficWindow = RuntimeTrafficWindow(),
    ) : RuntimeRequest

    /** Loads details for a row in the same source that produced it. */
    @Serializable public data class Inspect(public val source: RuntimeTrafficSource, public val key: RuntimeTrafficKey) : RuntimeRequest

    /** Executes a Desktop capture control in the selected source. */
    @Serializable public data class Capture(public val source: RuntimeTrafficSource, public val action: RuntimeCaptureAction) : RuntimeRequest

    /** Clears an offline device's traffic and closes its tab if it remains offline. */
    @Serializable public data class CloseDevice(public val deviceId: String) : RuntimeRequest

    /** Prepares the Desktop clipboard preset from a frozen row selection. */
    @Serializable public data class Copy(
        public val source: RuntimeTrafficSource,
        public val keys: List<RuntimeTrafficKey>,
        public val preset: TrafficCopyPreset,
    ) : RuntimeRequest

    /** Creates a short-lived Companion invitation for display in the owning tool window. */
    @Serializable public data object PairCompanion : RuntimeRequest

    /** Reads the current proxy and Wi-Fi setup for the Connect Device screen. */
    @Serializable public data object DeviceSetup : RuntimeRequest

    /** Starts the local proxy for device setup when it is stopped. */
    @Serializable public data object StartDeviceProxy : RuntimeRequest

    /** Reads live LAN policy or starts or polls a user-initiated repair in the listener process. */
    @Serializable public data class DeviceFirewall(
        public val method: DeviceLanMethod,
        public val action: RuntimeDeviceFirewallAction,
    ) : RuntimeRequest

    /** Checks whether one exact invitation is still eligible for redemption. */
    @Serializable public data class InvitationStatus(public val bootstrapId: String) : RuntimeRequest

    /** Executes a typed API Studio operation in the child process. */
    @Serializable public data class Studio(public val command: RuntimeStudioCommand) : RuntimeRequest

    /** Executes a settings or certificate operation in the owning runtime. */
    @Serializable public data class Setup(public val command: RuntimeSetupCommand) : RuntimeRequest

    /** Executes a policy library action in the owning runtime. */
    @Serializable public data class Policy(public val command: RuntimePolicyCommand) : RuntimeRequest

    /** Reads or resolves pending traffic interceptions. */
    @Serializable public data class Intercept(public val command: RuntimeInterceptCommand) : RuntimeRequest

    /** Parses and inspects a capture in a file-local workspace. */
    @Serializable public data class Import(public val command: RuntimeImportCommand) : RuntimeRequest

    /** Reads framed messages under one source's retained exchange. */
    @Serializable public data class Stream(public val source: RuntimeTrafficSource, public val command: RuntimeStreamCommand) : RuntimeRequest
}

/** Replies to one local runtime operation. Error messages contain safe codes only. */
@Serializable
public sealed interface RuntimeReply {
    /** Source-specific capture state, listener and paired workspace list. */
    @Serializable public data class State(public val value: RuntimeState) : RuntimeReply

    /** The instantaneous cumulative source counter sample. */
    @Serializable public data class Throughput(public val value: SourceTrafficSnapshot) : RuntimeReply

    /** Bounded metadata page with an opaque next cursor. */
    @Serializable public data class Traffic(
        public val rows: List<RuntimeTrafficRecord>,
        public val count: Long,
        public val nextCursor: String? = null,
        public val facets: RuntimeTrafficFacets? = null,
        public val positions: List<TrafficReadPoint> = emptyList(),
        public val arrivals: TrafficArrivals? = null,
        public val latest: TrafficReadPoint? = null,
    ) : RuntimeReply

    /** Full metadata and optional bounded body previews for one retained row. */
    @Serializable public data class Detail(
        public val record: RuntimeTrafficRecord?,
        public val requestBody: RuntimeBodyPreview? = null,
        public val responseBody: RuntimeBodyPreview? = null,
        public val graphQl: GraphQLHttpDocument? = null,
        public val annotations: List<InspectionAnnotation> = emptyList(),
    ) : RuntimeReply

    /** Clipboard output prepared by the existing Desktop copy use case. */
    @Serializable public data class Text(public val value: String) : RuntimeReply {
        override fun toString(): String = "Text(length=${value.length})"
    }

    /** One ephemeral pairing invitation; the QR payload must never be logged or saved. */
    @Serializable public data class Invitation(
        public val qrPayload: String,
        public val expiresAt: Long,
        public val bootstrapId: String,
        public val desktopDisplayName: String,
        public val host: String,
        public val controlPort: Int,
    ) : RuntimeReply {
        override fun toString(): String = "Invitation(expiresAt=$expiresAt)"
    }

    /** Renderable connect-device state from the runtime's authoritative setup services. */
    @Serializable public data class DeviceSetup(
        public val proxy: ProxyRuntimeState,
        public val wifi: WifiSharingState,
        public val preferredPort: Int,
        public val companionReady: Boolean,
    ) : RuntimeReply

    /** Reports effective firewall policy or an outstanding administrator prompt. */
    @Serializable public data class DeviceFirewall(public val value: DeviceLanFirewallStatus) : RuntimeReply

    /** Whether the requested invitation remains available, without returning its secret again. */
    @Serializable public data class InvitationStatus(public val available: Boolean) : RuntimeReply

    /** Returns the result of one API Studio operation over the inherited pipe. */
    @Serializable public data class Studio(public val value: RuntimeStudioResult) : RuntimeReply

    /** Returns the result of a settings or certificate operation. */
    @Serializable public data class Setup(public val value: RuntimeSetupResult) : RuntimeReply

    /** Returns the committed outcome of a policy library action. */
    @Serializable public data class Policy(public val value: RuntimePolicyResult) : RuntimeReply

    /** Snapshot or terminal result of an interception command. */
    @Serializable public data class Intercept(public val value: RuntimeInterceptResult) : RuntimeReply

    /** Import progress or historical data. */
    @Serializable public data class Import(public val value: RuntimeImportResult) : RuntimeReply

    /** A framed stream metadata or payload result. */
    @Serializable public data class Stream(public val value: RuntimeStreamResult) : RuntimeReply

    /** A stable runtime failure code that can be mapped to a host-facing message. */
    @Serializable public data class Error(public val code: String) : RuntimeReply
}

/** Explicit device setup operations permitted over the private runtime pipe. */
@Serializable
public enum class RuntimeDeviceFirewallAction { INSPECT, REPAIR, REPAIR_STATUS }

/** Other traffic when [deviceId] is null; otherwise one authenticated device workspace. */
@Serializable
public data class RuntimeTrafficSource(public val deviceId: String? = null) {
    /** Restores the typed source for storage and capture policies; no global clear scope is exposed. */
    public fun toSource(): TrafficSource =
        deviceId?.let { TrafficSource.Device(RegisteredDeviceId(it)) } ?: TrafficSource.Other
}

/** Canonical search criteria applied before the runtime pages retained history. */
@Serializable
public data class RuntimeTrafficFilters(
    public val search: String? = null,
    public val method: String? = null,
    public val statuses: Set<Int> = emptySet(),
    public val scheme: String? = null,
    public val protocol: String? = null,
    public val record: TrafficRecordFilter = TrafficRecordFilter.ALL,
)

/** Exact HTTP and HTTPS counts independent of the request-scheme selection. */
@Serializable
public data class RuntimeTrafficFacets(
    public val total: Long = 0,
    public val http: Long = 0,
    public val https: Long = 0,
    /** Whether the requested workspace has retained traffic before filtering. */
    public val hasSourceTraffic: Boolean = total > 0L,
)

/** Keyset anchors and insertion checkpoints for the bounded Traffic table. */
@Serializable
public data class RuntimeTrafficWindow(
    /** Exclusive boundary before requesting older adjacent rows. */
    public val olderThan: TrafficReadPoint? = null,
    /** Exclusive boundary before requesting newer adjacent rows. */
    public val newerThan: TrafficReadPoint? = null,
    /** Most recent insertion boundary the user has acknowledged. */
    public val arrivalsAfter: TrafficArrivalCheckpoint? = null,
    /** Optional upper insertion boundary while the user reads history. */
    public val through: TrafficArrivalCheckpoint? = null,
    /** Progressive acknowledgement of fully visible rows. */
    public val seenThrough: TrafficSeenCheckpoint? = null,
)

/** Canonical capture operations made available to the IDE. */
public enum class RuntimeCaptureAction { START, PAUSE, CLEAR }

/** Source-specific toolbar states from the shared runtime. */
public enum class RuntimeCaptureState { STOPPED, STARTING, CAPTURING, PAUSED, FAILED }

/** The current state of one source and the independently owned proxy listener. */
@Serializable
public data class RuntimeState(
    public val capture: RuntimeCaptureState,
    public val localProxyPort: Int? = null,
    public val companionReady: Boolean = false,
    public val devices: List<RuntimeDevice> = emptyList(),
    public val failureCode: String? = null,
    public val proxy: ProxyRuntimeState = ProxyRuntimeState.Stopped,
)

/** Non-secret device identity and status required to render one workspace tab. */
@Serializable
public data class RuntimeDevice(
    public val id: String,
    public val displayName: String,
    public val status: DevicePresenceStatus,
)

/**
 * Length-bounded versioned JSON framing for inherited process pipes.
 *
 * No server socket, environment credential, or on-disk discovery endpoint is needed: requests
 * arrive through the child process's standard input and replies through its standard output.
 */
public object RuntimeFrames {
    private const val VERSION: Int = 1
    private const val MAX_FRAME_BYTES: Int = 64 * 1024 * 1024
    private val json: Json = Json

    /** Writes and flushes one request. Its payload must never be logged. */
    public fun writeRequest(output: DataOutputStream, request: RuntimeRequest): Unit =
        write(output, json.encodeToString(RuntimeRequest.serializer(), request))

    /** Reads the next request; null means the owning parent closed its pipe. */
    public fun readRequest(input: DataInputStream): RuntimeRequest? =
        read(input)?.let { json.decodeFromString(RuntimeRequest.serializer(), it) }

    /** Writes and flushes one reply, including any bounded preview payload. */
    public fun writeReply(output: DataOutputStream, reply: RuntimeReply): Unit =
        write(output, json.encodeToString(RuntimeReply.serializer(), reply))

    /** Reads the reply or raises EOF if the child exited before replying. */
    public fun readReply(input: DataInputStream): RuntimeReply =
        read(input)?.let { json.decodeFromString(RuntimeReply.serializer(), it) }
            ?: throw EOFException("KNet runtime closed its response pipe.")

    private fun write(output: DataOutputStream, payload: String) {
        val bytes = payload.encodeToByteArray()
        if (bytes.size !in 1..MAX_FRAME_BYTES) throw RuntimeFrameTooLargeException()
        output.writeByte(VERSION)
        output.writeInt(bytes.size)
        output.write(bytes)
        output.flush()
    }

    private fun read(input: DataInputStream): String? {
        val version = input.read()
        if (version == -1) return null
        require(version == VERSION) { "KNet runtime protocol version is unsupported." }
        val length = input.readInt()
        require(length in 1..MAX_FRAME_BYTES) { "Invalid KNet runtime frame length." }
        val bytes = ByteArray(length)
        input.readFully(bytes)
        return bytes.decodeToString()
    }
}

/** Rejects a local oversize message before any bytes reach the shared pipe. */
public class RuntimeFrameTooLargeException : IllegalArgumentException("KNet runtime frame exceeds its limit.")
