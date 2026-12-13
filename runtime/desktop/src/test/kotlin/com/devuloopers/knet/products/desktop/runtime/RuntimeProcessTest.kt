package com.devuloopers.knet.products.desktop.runtime

import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChange
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChangeResult
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.application.contract.desktopruntime.*
import com.devuloopers.knet.application.contract.apistudio.ApiStudioProtocolMessageDirection
import com.devuloopers.knet.application.contract.breakpoint.BreakpointDecision
import com.devuloopers.knet.application.contract.proxy.ProxyRuntimeState
import com.devuloopers.knet.application.contract.export.CaptureExportFormat
import com.devuloopers.knet.application.contract.export.CaptureExportOptions
import com.devuloopers.knet.application.contract.export.CaptureExportSource
import com.devuloopers.knet.application.contract.traffic.ProtocolMessagePageQuery
import com.devuloopers.knet.application.contract.traffic.TrafficPageQuery
import com.devuloopers.knet.application.contract.traffic.TrafficCopyPreset
import com.devuloopers.knet.domain.collection.model.ApiCollection
import com.devuloopers.knet.domain.collection.model.CollectionFolder
import com.devuloopers.knet.domain.collection.model.SavedApiRequest
import com.devuloopers.knet.domain.clientNetwork.executor.HttpExecutionBytes
import com.devuloopers.knet.domain.request.descriptor.RequestKindId
import com.devuloopers.knet.domain.policy.PolicyWorkspace
import com.devuloopers.knet.domain.policy.RuleEditContext
import com.devuloopers.knet.identity.RegisteredDeviceId
import com.devuloopers.knet.domain.rules.model.BreakpointPhase
import com.devuloopers.knet.domain.rules.model.BreakpointRule
import com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollMode
import com.devuloopers.knet.domain.workspace.model.TrafficAutoScrollSettings
import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.model.http.HttpMethod
import com.devuloopers.knet.connectivity.model.*
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

class RuntimeProcessTest {
    @OptIn(ExperimentalPathApi::class)
    @Test
    fun savedTrafficPresetsSurviveClearAndRestartAcrossThePrivatePipe() {
        val profile = Files.createTempDirectory("knet-runtime-saved-filters")
        val port = java.net.ServerSocket(0).use { it.localPort }
        val criteria = TrafficFilterCriteria(
            "/checkout", TrafficTypeFilter.DECRYPTED, SchemeFilter.HTTPS,
            HttpVersionFilter.HTTP_2, MethodFilter.POST, StatusFilter.STATUS_5XX,
        )
        fun ChildRuntime.setup(command: RuntimeSetupCommand): RuntimeSetupResult =
            assertIs<RuntimeReply.Setup>(request(RuntimeRequest.Setup(command))).value

        try {
            val saved = ChildRuntime(profile, port).use { child ->
                val result = child.setup(RuntimeSetupCommand.ChangeSavedTrafficFilters(
                    SavedTrafficFilterChange.Create("Checkout errors", criteria),
                ))
                val changed = assertIs<RuntimeSetupResult.SavedTrafficFiltersChanged>(result)
                val preset = assertIs<SavedTrafficFilterChangeResult.Saved>(changed.result).presets.single()
                assertEquals(criteria, preset.criteria)
                assertIs<RuntimeReply.State>(child.request(RuntimeRequest.Capture(RuntimeTrafficSource(), RuntimeCaptureAction.CLEAR)))
                assertEquals(listOf(preset), assertIs<RuntimeSetupResult.SavedTrafficFilters>(
                    child.setup(RuntimeSetupCommand.ReadSavedTrafficFilters),
                ).values)
                assertEquals(0, child.shutdown())
                preset
            }
            ChildRuntime(profile, port, "test-runtime-restarted.log").use { restarted ->
                assertEquals(listOf(saved), assertIs<RuntimeSetupResult.SavedTrafficFilters>(
                    restarted.setup(RuntimeSetupCommand.ReadSavedTrafficFilters),
                ).values)
                assertEquals(0, restarted.shutdown())
            }
        } finally {
            awaitCondition { runCatching { profile.deleteRecursively() }.isSuccess }
        }
    }

    @Test
    fun studioMessageKeepsItsMediaTypeAndBytesOverThePipe() {
        val message = RuntimeStudioProtocolEvent.Message(
            1, ApiStudioProtocolMessageDirection.INBOUND, "text/plain", "local reply",
            HttpExecutionBytes("local reply".encodeToByteArray()),
        )
        val reply = RuntimeReply.Studio(RuntimeStudioResult.Protocol(message, finished = false))
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { RuntimeFrames.writeReply(it, reply) }
        val roundTrip = DataInputStream(ByteArrayInputStream(bytes.toByteArray())).use(RuntimeFrames::readReply)
        assertEquals(reply, roundTrip)
    }

    @Test
    fun setupSnapshotRetainsTheActualLanEndpointAndSetupUrl() {
        val endpoint = ProxyEndpoint("192.0.2.10", 8_280, ProxyEndpointScope.LAN, ProxyAccessRequirement.OPEN_LAN_CLIENT)
        val session = WifiSharingSession(
            WifiSharingSessionId("setup-test"),
            NetworkAddress("test-interface", endpoint.host, NetworkAddressFamily.IPV4, loopback = false),
            endpoint,
            "http://192.0.2.10:8281",
            "0".repeat(64),
            networkVersion = 2,
            startedAtEpochMillis = 1,
        )
        val setup = RuntimeReply.DeviceSetup(
            ProxyRuntimeState.Starting, WifiSharingState.Active(session, WifiSharingMetrics()), 8_280,
            companionReady = false,
        )
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { RuntimeFrames.writeReply(it, setup) }
        val reply = DataInputStream(ByteArrayInputStream(bytes.toByteArray())).use(RuntimeFrames::readReply)
        assertEquals(setup, reply)
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun packagedRuntimeCapturesPausesForwardsCopiesAndClears() {
        val profile = createTempDirectory("knet-runtime-test-")
        val proxyPort = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val origin = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        origin.createContext("/") { exchange ->
            exchange.use {
                val body = """{"captured":true}""".encodeToByteArray()
                it.responseHeaders.add("Content-Type", "application/json")
                it.responseHeaders.add("X-Runtime-Process-Test", "origin")
                it.sendResponseHeaders(200, body.size.toLong())
                it.responseBody.write(body)
            }
        }
        origin.start()
        val client = HttpClient.newBuilder()
            .proxy(ProxySelector.of(InetSocketAddress("127.0.0.1", proxyPort)))
            .connectTimeout(5.seconds.toJavaDuration())
            .build()
        val source = RuntimeTrafficSource()

        fun pathUrl(path: String) = "http://127.0.0.1:${origin.address.port}/$path"
        fun send(path: String) {
            val response = client.send(
                HttpRequest.newBuilder(URI.create(pathUrl(path))).timeout(5.seconds.toJavaDuration()).build(),
                HttpResponse.BodyHandlers.ofString(),
            )
            assertEquals(200, response.statusCode())
            assertContains(response.body(), "captured")
        }
        try {
            ChildRuntime(profile, proxyPort).use { child ->
                fun status() = assertIs<RuntimeReply.State>(child.request(RuntimeRequest.Status(source))).value
                fun capture(action: RuntimeCaptureAction) =
                    assertIs<RuntimeReply.State>(child.request(RuntimeRequest.Capture(source, action))).value
                fun page() = assertIs<RuntimeReply.Traffic>(child.request(RuntimeRequest.Page(source)))

                assertEquals(RuntimeCaptureState.STOPPED, status().capture)
                ChildRuntime(profile, proxyPort, "second-runtime.log").use { competing ->
                    assertTrue(competing.awaitExit() != 0, "A second child must fail before opening the profile")
                }
                val stoppedSetup = assertIs<RuntimeReply.DeviceSetup>(child.request(RuntimeRequest.DeviceSetup))
                assertEquals(ProxyRuntimeState.Stopped, stoppedSetup.proxy)
                assertEquals(proxyPort, stoppedSetup.preferredPort)
                assertIs<WifiSharingState.Disabled>(stoppedSetup.wifi)
                val syncedSetup = assertIs<RuntimeReply.DeviceSetup>(child.request(RuntimeRequest.StartDeviceProxy))
                assertIs<ProxyRuntimeState.Running>(syncedSetup.proxy)
                awaitCondition { status().capture == RuntimeCaptureState.CAPTURING }
                assertEquals(proxyPort, status().localProxyPort)
                send("retained")
                awaitCondition { page().rows.singleOrNull() is RuntimeTrafficRecord.Http }
                val key = page().rows.single().key
                var detail: RuntimeReply.Detail? = null
                awaitCondition {
                    detail = assertIs(child.request(RuntimeRequest.Inspect(source, key)))
                    detail?.responseBody != null
                }
                val http = assertIs<RuntimeTrafficRecord.Http>(detail?.record)
                assertEquals(200, http.responseStatus)
                assertTrue(http.response?.headers.orEmpty().any { it.name.equals("X-Runtime-Process-Test", true) })
                assertEquals("""{"captured":true}""", detail?.responseBody?.bytes?.decodeToString())
                val copied = assertIs<RuntimeReply.Text>(child.request(RuntimeRequest.Copy(source, listOf(key), TrafficCopyPreset.URL)))
                assertContains(copied.value, pathUrl("retained"))
                val requestFilter = RuntimeTrafficFilters(search = "retained", method = "GET", statuses = setOf(200), scheme = "http")
                val matches = assertIs<RuntimeReply.Traffic>(child.request(RuntimeRequest.Page(source, filters = requestFilter)))
                assertEquals(key, matches.rows.single().key)
                assertEquals(RuntimeTrafficFacets(total = 1, http = 1), matches.facets)
                val omitted = assertIs<RuntimeReply.Traffic>(child.request(
                    RuntimeRequest.Page(source, filters = requestFilter.copy(scheme = "https")),
                ))
                assertEquals(0L, omitted.count)
                assertEquals(matches.facets, omitted.facets)
                val hidden = RuntimeRequest.Page(source, filters = requestFilter.copy(search = "unmatched"))
                assertEquals(
                    RuntimeTrafficFacets(hasSourceTraffic = true),
                    assertIs<RuntimeReply.Traffic>(child.request(hidden)).facets,
                )
                val otherSource = RuntimeTrafficSource("different-device")
                assertEquals(
                    RuntimeTrafficFacets(),
                    assertIs<RuntimeReply.Traffic>(child.request(hidden.copy(source = otherSource))).facets,
                )
                assertEquals(null, assertIs<RuntimeReply.Detail>(child.request(RuntimeRequest.Inspect(otherSource, key))).record)
                assertIs<RuntimeReply.State>(child.request(RuntimeRequest.Capture(otherSource, RuntimeCaptureAction.CLEAR)))
                assertEquals(1L, page().count)

                assertEquals(RuntimeCaptureState.PAUSED, capture(RuntimeCaptureAction.PAUSE).capture)
                assertIs<RuntimeReply.DeviceSetup>(child.request(RuntimeRequest.StartDeviceProxy))
                assertEquals(RuntimeCaptureState.PAUSED, status().capture)
                send("forwarded-while-paused")
                assertEquals(1L, page().count)
                assertEquals(RuntimeCaptureState.PAUSED, capture(RuntimeCaptureAction.CLEAR).capture)
                assertEquals(0L, page().count)

                capture(RuntimeCaptureAction.START)
                awaitCondition { status().capture == RuntimeCaptureState.CAPTURING }
                send("after-resume")
                awaitCondition { page().count == 1L }
                fun networkSample(workspace: PolicyWorkspace) = assertIs<RuntimePolicyResult.Telemetry>(
                    assertIs<RuntimeReply.Policy>(child.request(RuntimeRequest.Policy(
                        RuntimePolicyCommand.WorkspaceNetworkTelemetry(workspace),
                    ))).value,
                ).value
                awaitCondition { networkSample(PolicyWorkspace.Other).downloadedBytes > 0 }
                val deviceSample = networkSample(PolicyWorkspace.Device(RegisteredDeviceId("different-device")))
                assertTrue(deviceSample.sampledAtNanos != 0L)
                assertEquals(0L, deviceSample.downloadedBytes)
                assertEquals(0L, deviceSample.uploadedBytes)
                assertEquals(0, child.shutdown())
            }
            ChildRuntime(profile, proxyPort).use { restarted ->
                val persisted = assertIs<RuntimeReply.Traffic>(restarted.request(RuntimeRequest.Page(source)))
                assertEquals(1L, persisted.count)
                assertEquals(0, restarted.shutdown())
            }
        } finally {
            client.close()
            origin.stop(0)
            profile.deleteRecursively()
        }
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun packagedRuntimeSharesInterceptsStreamsAndHistoricalCaptureFiles() {
        val profile = createTempDirectory("knet-runtime-workflows-")
        val address = java.net.InetAddress.getByName("127.0.0.1")
        val proxyPort = ServerSocket(0, 1, address).use { it.localPort }
        val origin = HttpServer.create(InetSocketAddress(address, 0), 0)
        origin.createContext("/events") { exchange ->
            exchange.use {
                val body = "id: 1\nevent: local\ndata: fixture\n\n".encodeToByteArray()
                it.responseHeaders.set("Content-Type", "text/event-stream")
                it.sendResponseHeaders(200, body.size.toLong())
                it.responseBody.write(body)
            }
        }
        origin.start()
        val client = HttpClient.newBuilder().proxy(ProxySelector.of(InetSocketAddress(address, proxyPort))).build()
        val source = RuntimeTrafficSource()
        val url = "http://127.0.0.1:${origin.address.port}/events"
        try {
            ChildRuntime(profile, proxyPort).use { child ->
                fun intercept(command: RuntimeInterceptCommand): RuntimeInterceptResult {
                    val reply = child.request(RuntimeRequest.Intercept(command))
                    return assertIs<RuntimeReply.Intercept>(reply, if (reply is RuntimeReply.Error) "${reply.code}\n${child.diagnostics()}" else null).value
                }
                fun stream(command: RuntimeStreamCommand) =
                    assertIs<RuntimeReply.Stream>(child.request(RuntimeRequest.Stream(source, command))).value
                fun studio(command: RuntimeStudioCommand) =
                    assertIs<RuntimeReply.Studio>(child.request(RuntimeRequest.Studio(command))).value
                fun importFile(command: RuntimeImportCommand) =
                    assertIs<RuntimeReply.Import>(child.request(RuntimeRequest.Import(command))).value
                fun setup(command: RuntimeSetupCommand) =
                    assertIs<RuntimeReply.Setup>(child.request(RuntimeRequest.Setup(command))).value
                fun page() = assertIs<RuntimeReply.Traffic>(child.request(RuntimeRequest.Page(source)))
                fun finishTask(id: String): RuntimeStudioResult {
                    var result: RuntimeStudioResult? = null
                    awaitCondition {
                        result = assertIs<RuntimeStudioResult.Task>(studio(RuntimeStudioCommand.NextTask(id))).result
                        result != null
                    }
                    return checkNotNull(result)
                }

                val scroll = TrafficAutoScrollSettings(mode = TrafficAutoScrollMode.MANUAL, manualEnabled = false)
                assertEquals(RuntimeSetupResult.Accepted, setup(RuntimeSetupCommand.UpdateTrafficLayout(scroll = scroll)))
                assertEquals(scroll, assertIs<RuntimeSetupResult.TrafficLayout>(setup(RuntimeSetupCommand.ReadTrafficLayout)).value.trafficAutoScroll)
                assertIs<RuntimeReply.DeviceSetup>(child.request(RuntimeRequest.StartDeviceProxy))
                val rule = BreakpointRule(id = "loopback-fixture", name = "Fixture", urlPattern = url, method = HttpMethod.GET,
                    phase = BreakpointPhase.REQUEST)
                var policy = assertIs<RuntimeReply.Policy>(child.request(RuntimeRequest.Policy(RuntimePolicyCommand.Snapshot())))
                awaitCondition {
                    policy = assertIs(child.request(RuntimeRequest.Policy(RuntimePolicyCommand.Snapshot())))
                    (policy.value as? RuntimePolicyResult.Snapshot)?.value?.ready == true
                }
                val context = RuleEditContext(PolicyWorkspace.Other, activateAfterSave = true)
                val saved = child.request(RuntimeRequest.Policy(RuntimePolicyCommand.SaveBreakpoint(rule, context, replaceEquivalent = false)))
                assertIs<RuntimePolicyResult.Saved>(assertIs<RuntimeReply.Policy>(saved, "$saved\n${child.diagnostics()}").value)
                val settings = assertIs<RuntimePolicyResult.Snapshot>(policy.value).value.settingsFor(PolicyWorkspace.Other)
                assertFalse(settings.interceptionEnabled)
                val enabled = settings.copy(interceptionEnabled = true)
                val updated = child.request(RuntimeRequest.Policy(RuntimePolicyCommand.WriteSettings(PolicyWorkspace.Other, settings, enabled)))
                assertEquals(RuntimePolicyResult.Settings(enabled), assertIs<RuntimeReply.Policy>(updated).value)
                val response = client.sendAsync(HttpRequest.newBuilder(URI.create(url)).timeout(12.seconds.toJavaDuration()).build(),
                    HttpResponse.BodyHandlers.ofString())
                var pendingId: String? = null
                awaitCondition {
                    val pending = assertIs<RuntimeInterceptResult.Pending>(intercept(RuntimeInterceptCommand.Pending(emptySet(), emptySet())))
                    pendingId = pending.newExchanges.singleOrNull()?.id
                    pendingId != null
                }
                assertEquals(RuntimeInterceptResult.Resolved(true), intercept(RuntimeInterceptCommand.Resolve(
                    checkNotNull(pendingId), BreakpointDecision.ContinueUnchanged,
                )))
                assertContains(response.get(8, TimeUnit.SECONDS).body(), "event: local")
                awaitCondition { page().count == 1L }
                val exchange = ExchangeId(page().rows.single().key.value)
                var messagePage: RuntimeStreamResult.Page? = null
                awaitCondition {
                    messagePage = stream(RuntimeStreamCommand.Page(ProtocolMessagePageQuery(exchange))) as? RuntimeStreamResult.Page
                    messagePage?.value?.totalCount == 1L
                }
                val message = checkNotNull(messagePage).value.items.single()
                val body = assertIs<RuntimeStreamResult.Body>(stream(RuntimeStreamCommand.Body(exchange, message.id)))
                assertContains(checkNotNull(body.preview).bytes.decodeToString(), "data: fixture")

                val export = profile.resolve("fixture.har")
                assertEquals(RuntimeStudioResult.Accepted, studio(RuntimeStudioCommand.PrepareTrafficExport(
                    "prepare", CaptureExportSource.Traffic(TrafficPageQuery(limit = 100, source = source.toSource())),
                )))
                val prepared = assertIs<RuntimeStudioResult.Export>(finishTask("prepare")).prepared
                assertEquals(RuntimeStudioResult.Accepted, studio(RuntimeStudioCommand.WriteExport(
                    "write", prepared, CaptureExportOptions(format = CaptureExportFormat.HAR), export.toString(),
                )))
                assertEquals(RuntimeStudioResult.Accepted, finishTask("write"))
                assertEquals(RuntimeStudioResult.Accepted, studio(RuntimeStudioCommand.ReleaseExport(prepared)))
                assertEquals(RuntimeImportResult.Accepted, importFile(RuntimeImportCommand.Open("open", export.toString())))
                var imported: RuntimeImportResult.Opened? = null
                awaitCondition {
                    when (val reply = importFile(RuntimeImportCommand.Poll("open"))) {
                        is RuntimeImportResult.Opened -> { imported = reply; true }
                        is RuntimeImportResult.Pending -> false
                        else -> error("Unexpected import result ${reply::class.simpleName}")
                    }
                }
                val id = checkNotNull(imported).capture.id
                assertEquals(1, assertIs<RuntimeImportResult.Rows>(importFile(RuntimeImportCommand.Page(id, 0, 128))).rows.size)
                assertEquals(RuntimeImportResult.Accepted, importFile(RuntimeImportCommand.Close(id)))
                assertEquals(1L, page().count)
            }
        } finally {
            client.close()
            origin.stop(0)
            profile.deleteRecursively()
        }
    }

    private fun awaitCondition(predicate: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8)
        while (!predicate()) {
            assertTrue(System.nanoTime() < deadline, "Timed out waiting for capture")
            Thread.sleep(40)
        }
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun packagedStudioExecutesCopiesExportsAndRestoresDocuments() {
        val profile = createTempDirectory("knet-runtime-studio-")
        val proxyPort = ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress()).use { it.localPort }
        val origin = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        origin.createContext("/studio") { exchange -> exchange.use {
            val body = """{"studio":true}""".encodeToByteArray()
            it.responseHeaders.add("Content-Type", "application/json")
            it.sendResponseHeaders(200, body.size.toLong())
            it.responseBody.write(body)
        } }
        origin.start()
        val request = SavedApiRequest(
            id = "studio-draft", name = "Local Studio test", method = HttpMethod.GET,
            url = "http://127.0.0.1:${origin.address.port}/studio", headers = emptyList(),
        )
        val savedRequest = request.copy(id = "studio-saved")
        val newerDraft = request.copy(id = "newer-draft", name = "Second Studio draft")
        val newerSaved = newerDraft.copy(id = "newer-saved")
        var testFailure: Throwable? = null
        try {
            ChildRuntime(profile, proxyPort).use { child ->
                fun studio(command: RuntimeStudioCommand) =
                    assertIs<RuntimeReply.Studio>(child.request(RuntimeRequest.Studio(command))).value
                fun snapshot() = assertIs<RuntimeStudioResult.Snapshot>(studio(RuntimeStudioCommand.Snapshot))
                assertEquals(emptyList(), snapshot().drafts)
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.SaveUnsaved(request)))
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.SaveUnsaved(newerDraft)))
                val editedDraft = request.copy(name = "Edited first draft")
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.SaveUnsaved(editedDraft)))
                assertEquals(listOf(newerDraft.copy(addedOrder = 2), editedDraft.copy(addedOrder = 1)), snapshot().drafts)
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.PromoteToNew(
                    ApiCollection("test-collection", "Local tests"),
                    CollectionFolder("test-folder", "Requests"),
                    savedRequest, request.id,
                )))
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.PromoteToExisting(
                    "test-collection", "test-folder", newerSaved, newerDraft.id,
                )))
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.SaveRequest(
                    "test-collection", "test-folder", savedRequest,
                )))

                val events = mutableListOf<RuntimeStudioHttpEvent>()
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.StartHttp("direct", request)))
                awaitCondition {
                    val reply = assertIs<RuntimeStudioResult.Http>(studio(RuntimeStudioCommand.NextHttp("direct")))
                    reply.event?.let(events::add)
                    reply.finished
                }
                assertIs<RuntimeStudioHttpEvent.Head>(events.first())
                assertTrue(events.any { it is RuntimeStudioHttpEvent.Chunk })
                val completed = assertIs<RuntimeStudioHttpEvent.Complete>(events.last())
                assertEquals(200, completed.result.statusCode)
                assertContains(completed.formattedBody, "studio")
                assertEquals(0L, assertIs<RuntimeReply.Traffic>(child.request(RuntimeRequest.Page(RuntimeTrafficSource()))).count)

                val archive = requireNotNull(completed.archive)
                assertTrue(archive.eligible)
                val copied = assertIs<RuntimeStudioResult.Text>(studio(RuntimeStudioCommand.Copy(archive.id, TrafficCopyPreset.URL)))
                assertEquals(request.url, copied.value.trim())
                val prepared = assertIs<RuntimeStudioResult.Export>(studio(RuntimeStudioCommand.PrepareExport(archive.id))).prepared
                val export = profile.resolve("studio.har")
                assertIs<RuntimeStudioResult.Accepted>(studio(RuntimeStudioCommand.WriteExport(
                    "export", prepared, CaptureExportOptions(format = CaptureExportFormat.HAR), export.toString(),
                )))
                awaitCondition {
                    val result = assertIs<RuntimeStudioResult.Task>(studio(RuntimeStudioCommand.NextTask("export"))).result
                    if (result != null) assertIs<RuntimeStudioResult.Accepted>(result)
                    result != null
                }
                assertContains(Files.readString(export), request.url)
                studio(RuntimeStudioCommand.ReleaseExport(prepared))
                studio(RuntimeStudioCommand.ReleaseArchive(archive.id))

                assertIs<RuntimeReply.State>(child.request(RuntimeRequest.Capture(RuntimeTrafficSource(), RuntimeCaptureAction.START)))
                awaitCondition { assertIs<RuntimeStudioResult.Snapshot>(studio(RuntimeStudioCommand.Snapshot)).captureActive }
                studio(RuntimeStudioCommand.StartHttp("proxied", request))
                awaitCondition { assertIs<RuntimeStudioResult.Http>(studio(RuntimeStudioCommand.NextHttp("proxied"))).finished }
                var captured: RuntimeTrafficRecord? = null
                awaitCondition {
                    val page = assertIs<RuntimeReply.Traffic>(child.request(RuntimeRequest.Page(RuntimeTrafficSource())))
                    captured = page.rows.singleOrNull()
                    captured != null
                }
                val imported = assertIs<RuntimeStudioResult.Captured>(studio(
                    RuntimeStudioCommand.ImportTraffic(RuntimeTrafficSource(), requireNotNull(captured).key.value),
                )).toRequest()
                assertEquals(request.url, imported.spec.url)
                assertEquals(RequestKindId.HTTP, imported.kind)
                assertEquals(0, child.shutdown())
            }
            ChildRuntime(profile, proxyPort).use { restarted ->
                val reply = assertIs<RuntimeReply.Studio>(restarted.request(RuntimeRequest.Studio(RuntimeStudioCommand.Snapshot)))
                val snapshot = assertIs<RuntimeStudioResult.Snapshot>(reply.value)
                assertEquals(emptyList(), snapshot.drafts)
                assertEquals(
                    listOf(newerSaved.copy(addedOrder = 4), savedRequest.copy(addedOrder = 3)),
                    snapshot.collections.single().folders.single().requests,
                )
                assertEquals(0, restarted.shutdown())
            }
        } catch (failure: Throwable) {
            testFailure = failure
            throw failure
        } finally {
            origin.stop(0)
            try {
                awaitCondition { runCatching { profile.deleteRecursively() }.isSuccess }
            } catch (cleanup: Throwable) {
                testFailure?.addSuppressed(cleanup) ?: throw cleanup
            }
        }
    }

    private class ChildRuntime(profile: Path, port: Int, logName: String = "test-runtime.log") : AutoCloseable {
        private val executor = Executors.newSingleThreadExecutor()
        private val process = ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", if (File.separatorChar == '\\') "java.exe" else "java").toString(),
            "-Djava.awt.headless=true", "-cp", System.getProperty("knet.test.runtime.lib") + File.separator + "*",
            "com.devuloopers.knet.products.desktop.runtime.DesktopRuntimeMainKt", profile.toString(), port.toString(),
            "--local-only",
        ).redirectError(profile.resolve(logName).toFile()).start()
        private val input = DataInputStream(process.inputStream.buffered())
        private val output = DataOutputStream(process.outputStream.buffered())
        private val log = profile.resolve(logName)

        fun diagnostics(): String = log.toFile().readText().takeLast(6_000)

        fun request(request: RuntimeRequest): RuntimeReply {
            return try {
                executor.submit<RuntimeReply> {
                    RuntimeFrames.writeRequest(output, request)
                    RuntimeFrames.readReply(input)
                }.get(20, TimeUnit.SECONDS)
            } catch (failure: Exception) {
                throw AssertionError("Packaged runtime did not reply.\n${log.toFile().readText().takeLast(6_000)}", failure)
            }
        }

        fun awaitExit(): Int {
            assertTrue(process.waitFor(15, TimeUnit.SECONDS), "Runtime did not exit after its control pipe closed")
            return process.exitValue()
        }

        fun shutdown(): Int {
            output.close()
            return awaitExit()
        }

        override fun close() {
            runCatching { output.close() }
            if (process.isAlive && !process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                check(process.waitFor(10, TimeUnit.SECONDS)) { "Child runtime still holds its test profile open." }
            }
            executor.shutdownNow()
            input.close()
        }
    }
}
