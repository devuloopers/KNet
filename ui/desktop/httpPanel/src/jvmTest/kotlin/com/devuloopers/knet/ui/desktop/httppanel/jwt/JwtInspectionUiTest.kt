package com.devuloopers.knet.ui.desktop.httppanel.jwt

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.devuloopers.knet.domain.network.model.NetworkRequestSpec
import com.devuloopers.knet.engine.formatter.jwt.JwtDateClaim
import com.devuloopers.knet.ui.core.components.input.InputFieldConfig
import com.devuloopers.knet.ui.core.components.input.KNetTextField
import com.devuloopers.knet.ui.core.components.inspection.InspectionWindowKeys
import com.devuloopers.knet.ui.core.components.inspection.LocalInspectionWindowKeys
import com.devuloopers.knet.ui.core.foundation.clipboard.readPlainText
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.core.foundation.time.KNetDateTime
import com.devuloopers.knet.ui.desktop.httppanel.components.SmartBodyViewer
import com.devuloopers.knet.ui.desktop.httppanel.editor.AuthEditor
import com.devuloopers.knet.ui.desktop.httppanel.model.*
import com.devuloopers.knet.ui.desktop.httppanel.viewpanels.RequestViewPanel
import java.awt.EventQueue
import java.io.File
import kotlin.io.encoding.Base64
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class JwtInspectionUiTest {
    private val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    private val expiry = Clock.System.now().epochSeconds + 725
    private val token = listOf("""{"alg":"HS256","typ":"JWT"}""", """{"sub":"local-example","exp":$expiry}""", "fixture")
        .joinToString(".") { encoder.encode(it.toByteArray()) }
    private val longToken = listOf("""{"alg":"HS256"}""",
        (1..220).joinToString(",", "{\"exp\":$expiry,", "}") { "\"claim$it\":$it" }, "fixture")
        .joinToString(".") { encoder.encode(it.toByteArray()) }

    @Test fun `headers and login JSON expose the same selectable hover card`() {
        val body = mutableStateOf(false)
        scene(650, 470, content = {
            if (body.value) SmartBodyViewer(PayloadInspectionSpec(headers = listOf("Content-Type" to "application/json"),
                rawBody = """{"ordinary":"abc.def.ghi","access_token":"$token"}"""))
            else RequestViewPanel(NetworkRequestSpec(headers = listOf("Authorization" to "Bearer $token")),
                activeSubTab = InspectorSubTab.HEADERS, showSummaryHeader = false)
        }) {
            for (json in listOf(false, true)) {
                body.value = json
                frame()
                val node = nodes().first { it.text().contains(token) }
                val layouts = mutableListOf<TextLayoutResult>()
                assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts))
                val layout = layouts.single()
                val glyph = layout.getBoundingBox(layout.layoutInput.text.text.indexOf(token) + 3)
                move(node.boundsInWindow.topLeft + Offset(glyph.left + 0.5f, glyph.center.y))
                advance(299)
                assertFalse(hasPreview())
                advance(2)
                assertTrue(hasPreview(), "Token should be recognized in " + if (json) "JSON" else "Authorization")
                assertTrue(nodes().any { it.text().contains("local-example") && it.text().contains("sub") })
                assertTrue(nodes().any { it.text().contains("\"alg\"") })
                if (!json) {
                    save("authorization-hover")
                    click(label("Header").boundsInWindow.center)
                    assertFalse(nodes().any { it.text().contains("\"alg\"") })
                    escape()
                    frame()
                    assertFalse(hasPreview(), "Escape must also work over a read-only header")
                    move(Offset(1f, 465f))
                    move(node.boundsInWindow.topLeft + glyph.center)
                    advance(350)
                    assertTrue(nodes().any { it.text().contains("\"alg\"") }, "Reopening a preview expands the header")
                }
                val title = nodes().first { it.text() == "JWT preview" }
                move(title.boundsInWindow.center)
                advance(600)
                assertTrue(hasPreview(), "Pointer inside the popup must keep it open")
                val copy = nodes().first { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().contains("Copy JWT payload") }
                click(copy.boundsInWindow.center)
                assertContains(runBlocking { clipboard.readPlainText() }.orEmpty(), "local-example",
                    message = "Copy at ${copy.boundsInWindow}, title at ${title.boundsInWindow}, " +
                        "preview=${hasPreview()}, copied=${nodes().any { "Copied" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }}")
                assertTrue(hasPreview())
                move(Offset(1f, 465f))
                advance(210)
                assertFalse(hasPreview())
            }
        }
    }

    @Test fun `the selection menu copies only the selected claim text and keeps the hover preview open`() {
        val prefix = "a".repeat(40)
        val selected = "selection"
        val claimValue = prefix + selected
        val value = encoder.encode("""{"alg":"HS256","kid":"$claimValue"}""".encodeToByteArray()) +
            "." + token.substringAfter('.')
        scene(1000, 620, content = {
            AuthEditor(AuthState(authType = AuthType.BEARER_TOKEN, bearerToken = value), {})
        }) {
            val input = nodes().first { it.config.getOrNull(SemanticsProperties.EditableText)?.text == value }
            move(input.boundsInWindow.center)
            advance(350)
            val claim = nodes().first { it.text().contains(claimValue) }
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(claim.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts))
            val layout = layouts.single()
            val start = layout.layoutInput.text.text.indexOf(selected)
            val from = layout.getBoundingBox(start)
            val to = layout.getBoundingBox(start + selected.lastIndex)
            val startPoint = claim.boundsInWindow.topLeft + Offset(from.left + 0.5f, from.center.y)
            val endPoint = claim.boundsInWindow.topLeft + Offset(to.right - 0.5f, to.center.y)
            drag(startPoint, endPoint)
            val clickPoint = (startPoint + endPoint) / 2f
            click(clickPoint, PointerButton.Secondary)
            val pointOutsidePreview = label("Ctrl/Cmd+C").boundsInWindow.center
            val previewRight = nodes().first { it.config.contains(SemanticsActions.ScrollToIndex) }.boundsInWindow.right
            assertTrue(pointOutsidePreview.x > previewRight,
                "Copy menu at $pointOutsidePreview should extend past preview right $previewRight, claim at ${claim.boundsInWindow}")
            move(pointOutsidePreview)
            advance(600)
            assertTrue(hasPreview(), "Moving into the Copy menu must keep the preview open")
            val pointInsidePreview = Offset(clickPoint.x + 20f, pointOutsidePreview.y)
            click(pointInsidePreview)
            assertEquals(selected, runBlocking { clipboard.readPlainText() })
            assertFalse(nodes().any { it.text() == "Ctrl/Cmd+C" })
            advance(250)
            assertTrue(hasPreview(), "Copy should keep the card open while the pointer is over it")
            click(clickPoint, PointerButton.Secondary)
            label("Ctrl/Cmd+C")
            escape()
            frame()
            assertFalse(nodes().any { it.text() == "Ctrl/Cmd+C" })
            assertTrue(hasPreview(), "Escape should dismiss the menu first")
            move(Offset(2f, 618f))
            advance(250)
            assertFalse(hasPreview())
        }
    }

    @Test fun `new tokens start with all header fields and payload expanded independently`() {
        val header = """{"alg":"HS256","typ":"JWT","kid":"key-one"}"""
        val value = encoder.encode(header.encodeToByteArray()) + "." + token.substringAfter('.')
        scene(650, 600, content = { JwtDecoderDialog(onDismissRequest = {}) }) {
            fun paste(value: String) {
                val field = nodes().first { it.config.contains(SemanticsActions.SetText) }
                field.config[SemanticsActions.SetText].action!!.invoke(androidx.compose.ui.text.AnnotatedString(value))
                frame()
            }
            fun hasField(name: String) = nodes().any { it.text().contains("\"$name\"") && !it.config.contains(SemanticsProperties.EditableText) }
            paste(value)
            assertTrue(listOf("sub", "alg", "typ", "kid").all(::hasField))
            assertTrue(label("Payload").boundsInWindow.top < label("Header").boundsInWindow.top)
            click(label("Payload").boundsInWindow.center)
            assertFalse(hasField("sub"))
            assertTrue(hasField("kid"))
            click(label("Header").boundsInWindow.center)
            assertFalse(hasField("kid"))
            val copy = nodes().first { "Copy JWT header" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            click(copy.boundsInWindow.center)
            assertContains(runBlocking { clipboard.readPlainText() }.orEmpty(), "key-one")
            assertFalse(hasField("alg"))
            click(label("Payload").boundsInWindow.center)
            assertTrue(hasField("sub"))
            assertFalse(hasField("kid"))
            click(label("Payload").boundsInWindow.center)
            paste(token)
            assertTrue(hasField("alg") && hasField("sub"))
            assertFalse(hasField("kid"))
        }
    }

    @Test fun `opening over the Bearer editor preserves keyboard focus and Escape closes`() {
        scene(770, 530, content = {
            var state by remember { mutableStateOf(AuthState(authType = AuthType.BEARER_TOKEN, bearerToken = token)) }
            AuthEditor(state, { state = it })
        }) {
            val input = nodes().first { it.config.getOrNull(SemanticsProperties.EditableText)?.text == token }
            input.config[SemanticsActions.RequestFocus].action!!.invoke()
            frame()
            move(input.boundsInWindow.center)
            advance(350)
            assertTrue(hasPreview())
            assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.Focused) == true &&
                it.config.getOrNull(SemanticsProperties.EditableText)?.text == token })
            escape()
            frame()
            assertFalse(hasPreview())
            move(input.boundsInWindow.center + Offset(2f, 0f))
            advance(350)
            assertFalse(hasPreview(), "Moving within a dismissed token should not reopen it")
        }
    }

    @Test fun `plain text selection opens the local decoder from the editor context menu`() {
        scene(900, 600, content = {
            SmartBodyViewer(PayloadInspectionSpec(headers = listOf("Content-Type" to "text/plain"), rawBody = token))
        }) {
            val line = label(token)
            val point = line.boundsInWindow.topLeft + Offset(10f, 5f)
            click(point, PointerButton.Secondary)
            click(label("Select All").boundsInWindow.center)
            click(point, PointerButton.Secondary)
            click(label("Decode selected text as JWT").boundsInWindow.center)
            assertTrue(nodes().any { it.text() == "JWT decoder" })
            assertTrue(hasPreview())
        }
    }

    @Test fun `paste and clear release the current preview and explain encrypted input`() {
        scene(420, 460, content = { JwtDecoderDialog(onDismissRequest = {}) }) {
            fun input() = nodes().first { it.config.contains(SemanticsActions.SetText) }
            fun paste(value: String) {
                input().config[SemanticsActions.SetText].action!!.invoke(androidx.compose.ui.text.AnnotatedString(value))
                frame()
            }
            paste("x".repeat(70_000))
            assertTrue(nodes().any { it.text().contains("64 KiB token preview limit") })
            paste(encoder.encode("""{"alg":"dir","enc":"A256GCM"}""".toByteArray()) + "..AQ.AQ.AQ")
            assertTrue(nodes().any { it.text().contains("decryption key") })
            paste(token)
            assertTrue(hasPreview())
            nodes().first { it.text() == "Clear" && it.config.contains(SemanticsActions.OnClick) }
                .config[SemanticsActions.OnClick].action!!.invoke()
            frame()
            assertFalse(hasPreview())
            assertEquals("", input().config[SemanticsProperties.EditableText].text)
        }
    }

    @Test fun `long claim previews scroll inside a narrow window and leaving still closes`() {
        scene(375, 450, content = {
            AuthEditor(AuthState(authType = AuthType.BEARER_TOKEN, bearerToken = longToken), {})
        }) {
            val input = nodes().first { it.config.contains(SemanticsProperties.EditableText) }
            move(input.boundsInWindow.center)
            advance(350)
            assertTrue(hasPreview())
            val scroll = nodes().first { it.config.contains(SemanticsActions.ScrollToIndex) }
            assertTrue(scroll.boundsInWindow.left >= 0 && scroll.boundsInWindow.right <= 375)
            assertTrue(scroll.boundsInWindow.bottom <= 450)
            assertTrue(scroll.boundsInWindow.bottom - label("JWT preview").boundsInWindow.top in 295f..315f)
            move(nodes().first { it.text() == "JWT preview" }.boundsInWindow.center)
            scroll.config[SemanticsActions.ScrollToIndex].action!!.invoke(218)
            frame()
            assertTrue(nodes().any { it.text().contains("claim220") })
            move(Offset(2f, 449f))
            advance(250)
            assertFalse(hasPreview())
        }
    }

    @Test fun `tall preview grows beyond 400 and a right scrollbar can be dragged or removed by collapsing`() {
        scene(800, 900, content = { AuthEditor(AuthState(authType = AuthType.BEARER_TOKEN, bearerToken = longToken), {}) }) {
            val input = nodes().first { it.config.contains(SemanticsProperties.EditableText) }
            move(input.boundsInWindow.center)
            advance(350)
            val thumb = assertNotNull(scrollbar()).boundsInWindow
            val title = label("JWT preview").boundsInWindow
            val list = nodes().first { it.config.contains(SemanticsActions.ScrollToIndex) }
            assertTrue(thumb.bottom - title.top in 610f..630f)
            assertEquals(list.boundsInWindow.right, thumb.right)
            save("scrollable-hover")
            val start = Offset(thumb.center.x, thumb.top + 6)
            move(start)
            advance(350)
            assertTrue(hasPreview())
            val down = PointerButtons(isPrimaryPressed = true)
            scene.sendPointerEvent(PointerEventType.Press, start, buttons = down, button = PointerButton.Primary)
            scene.sendPointerEvent(PointerEventType.Move, thumb.center, buttons = down)
            scene.sendPointerEvent(PointerEventType.Release, thumb.center, button = PointerButton.Primary)
            frame()
            assertTrue(hasPreview())
            assertFalse(nodes().any { it.text().contains("\"claim1\"") })
            assertEquals(title, label("JWT preview").boundsInWindow)
            list.config[SemanticsActions.ScrollToIndex].action!!.invoke(0)
            frame()
            click(label("Payload").boundsInWindow.center)
            assertNull(scrollbar())
            assertTrue(label("Header").boundsInWindow.bottom < thumb.center.y)
        }
    }

    @Test fun `long hover uses available space above a token near the middle of the window`() {
        scene(800, 900, workspacePadding = PaddingValues(start = 40.dp, top = 64.dp), content = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                KNetTextField(longToken, {}, Modifier.width(360.dp).offset(y = 60.dp),
                    config = InputFieldConfig(inspectValue = true))
            }
        }) {
            val field = nodes().first { it.config.contains(SemanticsProperties.EditableText) }
            move(field.boundsInWindow.center)
            advance(350)
            val bar = assertNotNull(scrollbar()).boundsInWindow
            assertTrue(bar.bottom <= field.boundsInWindow.center.y, "Popup body $bar should end above the hovered text in ${field.boundsInWindow}")
            assertTrue(label("JWT preview").boundsInWindow.top in 72f..94f, "Title bounds: ${label("JWT preview").boundsInWindow}")
        }
    }

    @Test fun `wrapped JSON in the right inspector opens beside the hovered line and clears the title bar`() {
        val payload = (1..24).joinToString(",", "{\"sub\":\"local-example\",\"exp\":$expiry,", "}") { "\"field$it\":$it" }
        val wrappedToken = listOf("""{"alg":"HS256"}""", payload, "fixture").joinToString(".") { encoder.encode(it.encodeToByteArray()) }
        scene(1600, 1062, workspacePadding = PaddingValues(start = 48.dp, top = 64.dp), density = Density(1.25f), content = {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                Box(Modifier.width(405.dp).height(520.dp)) {
                    SmartBodyViewer(PayloadInspectionSpec(headers = listOf("Content-Type" to "application/json"),
                        rawBody = """{"access_token":"$wrappedToken"}"""))
                }
            }
        }) {
            val source = nodes().first { it.text().contains(wrappedToken) }
            val layouts = mutableListOf<TextLayoutResult>()
            source.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            val layout = layouts.single()
            val start = layout.layoutInput.text.text.indexOf(wrappedToken)
            assertTrue(layout.lineCount > 7)
            val first = source.boundsInWindow.topLeft + layout.getBoundingBox(start + 3).center
            val hovered = source.boundsInWindow.topLeft + layout.getBoundingBox(layout.getLineStart(7) + 4).center
            move(first)
            advance(200)
            move(hovered)
            advance(110)
            val body = assertNotNull(scrollbar()).boundsInWindow
            val title = label("JWT preview").boundsInWindow
            assertTrue(body.right <= source.boundsInWindow.left - 3f, "Preview body $body, text ${source.boundsInWindow}")
            assertTrue(title.top >= 90f && body.bottom <= 1052f)
            assertEquals(hovered.y, (title.top + body.bottom) / 2f, 17f)
            save("wrapped-token-placement")
            move(first)
            assertEquals(title, label("JWT preview").boundsInWindow)
            move(Offset(body.center.x, hovered.y))
            advance(300)
            assertTrue(hasPreview())
            move(Offset(10f, 10f))
            advance(210)
            assertFalse(hasPreview())
        }
    }

    @Test fun `all three date claims show the desktop and UTC readings in the paste decoder`() {
        val times = listOf(1546387200L, 1546397200L, 1546407200L)
        val claims = """{"exp":${times[0]},"iat":${times[1]},"nbf":${times[2]}}"""
        val value = token.substringBefore('.') + "." + encoder.encode(claims.encodeToByteArray()) + "." + token.substringAfterLast('.')
        scene(740, 900, content = { JwtDecoderDialog(onDismissRequest = {}) }) {
            nodes().first { it.config.contains(SemanticsActions.SetText) }.config[SemanticsActions.SetText].action!!
                .invoke(androidx.compose.ui.text.AnnotatedString(value))
            frame()
            label("Issued at")
            label("Not before")
            for (epoch in times) {
                val stamps = KNetDateTime.displayTimestamps(Instant.fromEpochSeconds(epoch))
                label(stamps.utc)
                val local = stamps.local
                if (local == null) label("Local / UTC") else {
                    label("Local")
                    label(local)
                }
            }
            assertNull(scrollbar())
        }
    }

    @Test fun `multiple cookie values have independent source ranges and opaque values stay quiet`() {
        val inspector = JwtTextInspector {}
        val raw = "a=$token; b=opaque; c=\"$token\""
        val ranges = inspector.previews(raw, "Cookie").map { it.range }
        assertEquals(listOf(raw.indexOf(token), raw.lastIndexOf(token)), ranges.map { it.first })
        assertTrue(ranges.all { raw.substring(it) == token })
        assertEquals(1, inspector.previews(raw, "Set-Cookie").size)
        assertTrue(inspector.previews("abc.def.ghi", "X-Session").isEmpty())
        assertEquals("No expiry claim", expiryLabel(emptyMap(), Instant.fromEpochSeconds(0)))
        assertEquals("Invalid expiry claim", expiryLabel(mapOf(JwtDateClaim.Expiration to null), Instant.fromEpochSeconds(0)))
        assertEquals("Expired just now", expiryLabel(mapOf(JwtDateClaim.Expiration to Instant.fromEpochSeconds(0)), Instant.fromEpochSeconds(0)))
        assertEquals("Expires in 12 minutes", expiryLabel(mapOf(JwtDateClaim.Expiration to Instant.fromEpochSeconds(720)), Instant.fromEpochSeconds(0)))
    }

    private fun scene(width: Int, height: Int, workspacePadding: PaddingValues = PaddingValues(0.dp), density: Density = Density(1f),
        content: @Composable () -> Unit, check: Driver.() -> Unit) =
        EventQueue.invokeAndWait {
            val clock = TestCoroutineScheduler()
            val keys = InspectionWindowKeys()
            val clipboard = object : Clipboard {
                var entry: ClipEntry? = null
                override suspend fun getClipEntry() = entry
                override suspend fun setClipEntry(clipEntry: ClipEntry?) { entry = clipEntry }
            }
            ImageComposeScene(width, height, density, coroutineContext = UnconfinedTestDispatcher(clock),
                content = { KNetTheme { CompositionLocalProvider(LocalInspectionWindowKeys provides keys, LocalClipboard provides clipboard) {
                    Box(Modifier.fillMaxSize().padding(workspacePadding)) { JwtInspectionHost(Modifier.fillMaxSize(), content) }
                } } }).use {
                Driver(it, clock, keys, clipboard).apply { frame(); check() }
            }
        }

    private class Driver(val scene: ImageComposeScene, val clock: TestCoroutineScheduler, val keys: InspectionWindowKeys, val clipboard: Clipboard) {
        private var time = 0L
        fun frame() { repeat(4) { scene.render(++time * 50_000_000L).close(); clock.runCurrent() } }
        fun advance(ms: Long) { clock.advanceTimeBy(ms); clock.runCurrent(); frame() }
        fun escape() {
            val event = KeyEvent(Key.Escape, KeyEventType.KeyDown)
            if (!keys.handle(event)) scene.sendKeyEvent(event)
        }
        fun label(label: String) = assertNotNull(nodes().firstOrNull { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.equals(label, true) } },
            "Missing $label among ${nodes().map { it.text().take(40) }.filter(String::isNotEmpty)}")
        fun click(point: Offset, button: PointerButton = PointerButton.Primary) {
            val buttons = PointerButtons(isPrimaryPressed = button == PointerButton.Primary,
                isSecondaryPressed = button == PointerButton.Secondary)
            scene.sendPointerEvent(PointerEventType.Move, point)
            scene.sendPointerEvent(PointerEventType.Press, point, buttons = buttons, button = button)
            scene.sendPointerEvent(PointerEventType.Release, point, button = button)
            frame()
        }
        fun move(point: Offset) { scene.sendPointerEvent(PointerEventType.Move, point); frame() }
        fun drag(from: Offset, to: Offset) {
            move(from)
            val buttons = PointerButtons(isPrimaryPressed = true)
            scene.sendPointerEvent(PointerEventType.Press, from, buttons = buttons, button = PointerButton.Primary)
            scene.sendPointerEvent(PointerEventType.Move, to, buttons = buttons)
            scene.sendPointerEvent(PointerEventType.Release, to, button = PointerButton.Primary)
            frame()
        }
        fun nodes(): List<SemanticsNode> {
            fun descend(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::descend)
            return scene.semanticsOwners.flatMap { descend(it.rootSemanticsNode) }
        }
        fun save(name: String) {
            val directory = File("build/reports/jwt-inspection").apply { mkdirs() }
            scene.render(++time * 50_000_000L).use { image ->
                image.encodeToData()?.use { File(directory, "$name.png").writeBytes(it.bytes) }
            }
        }
        fun hasPreview() = nodes().any { it.text() == "Signature not verified" }
        fun scrollbar() = nodes().firstOrNull { "Scroll JWT preview" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
    }
}

private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
