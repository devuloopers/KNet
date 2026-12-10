package com.devuloopers.knet.ui.desktop.traffic.filter

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.devuloopers.knet.application.contract.traffic.HttpVersionFilter
import com.devuloopers.knet.application.contract.traffic.MethodFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilter
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChange
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterChangeResult
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterId
import com.devuloopers.knet.application.contract.traffic.SavedTrafficFilterProblem
import com.devuloopers.knet.application.contract.traffic.SchemeFilter
import com.devuloopers.knet.application.contract.traffic.StatusFilter
import com.devuloopers.knet.application.contract.traffic.TrafficFilterCriteria
import com.devuloopers.knet.application.contract.traffic.TrafficTypeFilter
import com.devuloopers.knet.ui.core.components.dropdown.KNetDropdownDefaults
import com.devuloopers.knet.ui.core.components.input.InputFieldConfig
import com.devuloopers.knet.ui.core.foundation.motion.Motion
import com.devuloopers.knet.ui.core.foundation.theme.KNetTheme
import com.devuloopers.knet.ui.core.components.tooltip.KNetTooltipDefaults
import com.devuloopers.knet.ui.desktop.traffic.model.TrafficTabFilters
import java.awt.EventQueue
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Verifies the shared Desktop and IDE control with rendered menus and real widget events. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class)
class SavedTrafficFiltersRenderTest {
    private var frameNanos = 0L
    private val checkout = SavedTrafficFilter(SavedTrafficFilterId("checkout"), "Checkout errors",
        TrafficFilterCriteria(search = "/checkout", method = MethodFilter.POST))
    private val auth = SavedTrafficFilter(SavedTrafficFilterId("auth"), "Auth failures",
        TrafficFilterCriteria(search = "/auth"))
    private val manyPresets = listOf(checkout, auth) + (3..18).map { number ->
        SavedTrafficFilter(SavedTrafficFilterId("preset-$number"), "Preset $number",
            TrafficFilterCriteria(search = "/api/$number"))
    }

    @Test
    fun `saved filter picker applies and resets a complete preset at regular and compact widths`() = EventQueue.invokeAndWait {
        for ((width, fontScale) in listOf(1280 to 1f, 630 to 1.2f)) {
            val filters = mutableStateOf(TrafficTabFilters())
            val actions = SavedTrafficFilterActions(load = { listOf(checkout) },
                change = { error("Unexpected catalog change") }, apply = { filters.value = it })
            scene(width, fontScale, filters, actions).use { scene ->
                scene.frames()
                if (width < 1000) {
                    val scroll = scene.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
                    assertTrue(scroll(1000f, 0f))
                    scene.frames()
                }
                val label = scene.byText("Saved filters")
                assertTrue(label.boundsInWindow.width > 0 && label.boundsInWindow.right <= width)
                val defaultWidth = scene.tag("Saved filters dropdown").boundsInWindow.width
                scene.openSavedFilters()
                scene.byText("/checkout · POST")
                assertFalse(scene.nodes().any { "Scroll menu items" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() })
                scene.click("Checkout errors")
                assertEquals(TrafficTabFilters(checkout.criteria, checkout.id), filters.value)
                scene.assertPresetLabel("Checkout errors")
                val appliedWidth = scene.tag("Saved filters dropdown").boundsInWindow.width
                assertTrue(appliedWidth > defaultWidth, "At width $width, expected the anchor to grow from $defaultWidth to $appliedWidth")
                if (width >= 1000) scene.savePreview("saved-filter-applied")
                scene.openSavedFilters()
                assertTrue(scene.nodes().any { it.config.getOrNull(SemanticsProperties.Selected) == true &&
                    descendants(it).any { child -> "/checkout · POST" in child.texts() } })
                if (width >= 1000) {
                    val directory = File("build/reports/traffic-filter-ui").apply { mkdirs() }
                    scene.render(++frameNanos).use { picture ->
                        picture.encodeToData()?.use { File(directory, "saved-filters.png").writeBytes(it.bytes) }
                    }
                }
                scene.click("Reset filters")
                assertEquals(TrafficTabFilters(), filters.value)
                scene.assertPresetLabel("Saved filters", applied = false)
            }
        }
    }

    @Test
    fun `preset label follows the current tab edits and catalog renames`() = EventQueue.invokeAndWait {
        val tab = mutableStateOf("phone")
        val phoneFilters = TrafficTabFilters(checkout.criteria, checkout.id)
        val filters = mutableStateOf(phoneFilters)
        var catalog = listOf(checkout, auth)
        var loads = 0
        val actions = SavedTrafficFilterActions(
            load = { loads++; catalog },
            change = { change ->
                val rename = assertIs<SavedTrafficFilterChange.Rename>(change)
                catalog = catalog.map { preset -> if (preset.id == rename.id) preset.copy(name = rename.name) else preset }
                SavedTrafficFilterChangeResult.Saved(catalog)
            },
            apply = { filters.value = it },
        )
        scene(1280, 1f, filters, actions, height = 540, tabKey = { tab.value }).use { scene ->
            scene.frames()
            scene.assertPresetLabel("Checkout errors")
            assertEquals(1, loads, "An applied preset should resolve before opening the menu")

            scene.openManager()
            scene.click("Rename")
            scene.setRenameText("Checkout failures")
            scene.press(Key.Enter)
            scene.click("Done")
            scene.assertPresetLabel("Checkout failures")
            assertEquals(phoneFilters, filters.value)

            tab.value = "tablet"
            filters.value = TrafficTabFilters(auth.criteria, auth.id)
            scene.frames()
            scene.assertPresetLabel("Auth failures")
            assertEquals(2, loads, "Switching tabs should reuse the refreshed catalog")

            filters.value = filters.value.copy(criteria = auth.criteria.copy(search = "/updated"))
            scene.frames()
            scene.assertPresetLabel("Saved filters", applied = false)

            tab.value = "phone"
            filters.value = phoneFilters
            scene.frames()
            scene.assertPresetLabel("Checkout failures")
            assertEquals(2, loads)
        }
    }

    @Test
    fun `long applied names use the anchor width cap and show the full name on hover`() = EventQueue.invokeAndWait {
        val preset = checkout.copy(name = "Checkout requests with extended signing and payment diagnostics")
        val filters = mutableStateOf(TrafficTabFilters(preset.criteria, preset.id))
        val clock = TestCoroutineScheduler()
        val actions = SavedTrafficFilterActions(
            load = { listOf(preset) },
            change = { error("Unexpected catalog change") },
            apply = { error("Unexpected preset selection") },
        )
        scene(1280, 1f, filters, actions, clock = clock).use { scene ->
            scene.frames()
            scene.assertPresetLabel(preset.name)
            assertEquals(KNetDropdownDefaults.MaximumWidth.value, scene.tag("Saved filters dropdown").boundsInWindow.width)
            val label = scene.byText(preset.name)
            val textLayouts = mutableListOf<TextLayoutResult>()
            val getLayout = label.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
            assertTrue(getLayout?.invoke(textLayouts) == true)
            val layout = textLayouts.single()
            assertTrue(layout.isLineEllipsized(0) || layout.multiParagraph.maxIntrinsicWidth > layout.size.width,
                "Expected truncation for a name with intrinsic width ${layout.multiParagraph.maxIntrinsicWidth} in ${layout.size.width}px")

            scene.sendPointerEvent(PointerEventType.Move, label.boundsInWindow.center)
            clock.advanceTimeBy(InputFieldConfig.Default.hoverDebounceMs + 1)
            scene.frames()
            assertTrue(scene.nodes().count { preset.name in it.texts() } >= 2, "The hover popup should show the entire name")
        }
    }

    @Test
    fun `preset list scrolls with its own pill while all pinned actions stay reachable`() = EventQueue.invokeAndWait {
        for ((width, height) in listOf(1280 to 540, 630 to 220)) {
            val filters = mutableStateOf(TrafficTabFilters(checkout.criteria, checkout.id))
            val actions = SavedTrafficFilterActions(load = { manyPresets },
                change = { error("Unexpected catalog change") }, apply = { filters.value = it })
            scene(width, if (width < 1000) 1.2f else 1f, filters, actions, height).use { scene ->
                scene.frames()
                if (width < 1000) {
                    val scroll = scene.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
                    assertTrue(scroll(1000f, 0f))
                    scene.frames()
                }
                scene.openSavedFilters()
                val fixedRows = listOf("Save current filters…", "Manage saved filters…", "Reset filters")
                val before = fixedRows.map { scene.byText(it).boundsInWindow }
                val viewport = scene.presetViewport()
                val range = viewport.config[SemanticsProperties.VerticalScrollAxisRange]
                val bar = scene.nodes().first { "Scroll menu items" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
                    .boundsInWindow
                assertTrue(bar.height > 0 && bar.top > before.first().bottom && bar.bottom < before[1].top)
                assertTrue(before.last().bottom <= height, "Reset must fit within the host viewport")
                if (width >= 1000) {
                    assertTrue(viewport.boundsInWindow.height > 248, "The list alone should be taller than the old menu")
                    scene.savePreview("saved-filters-overflow")
                }

                val thumb = Offset(bar.center.x, bar.top + 12f)
                scene.sendPointerEvent(PointerEventType.Move, thumb)
                scene.sendPointerEvent(PointerEventType.Press, thumb, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
                val dragged = thumb.copy(y = thumb.y + bar.height / 3)
                scene.sendPointerEvent(PointerEventType.Move, dragged, buttons = PointerButtons(isPrimaryPressed = true))
                scene.sendPointerEvent(PointerEventType.Release, dragged, buttons = PointerButtons(), button = PointerButton.Primary)
                scene.frames()
                val afterDrag = range.value()
                assertTrue(afterDrag > 0, "Dragging the scrollbar pill must move the preset list")
                scene.sendPointerEvent(PointerEventType.Scroll, viewport.boundsInWindow.center, scrollDelta = Offset(0f, 4f))
                scene.frames()
                assertTrue(range.value() > afterDrag)
                assertEquals(before, fixedRows.map { scene.byText(it).boundsInWindow })

                scene.click("Reset filters")
                assertEquals(TrafficTabFilters(), filters.value)
                scene.openManager()
                scene.byText("Done")
            }
        }
    }

    @Test
    fun `keyboard moves between the fixed footer and an offscreen preset`() = EventQueue.invokeAndWait {
        val filters = mutableStateOf(TrafficTabFilters(checkout.criteria, checkout.id))
        val actions = SavedTrafficFilterActions(load = { manyPresets },
            change = { error("Unexpected catalog change") }, apply = { filters.value = it })
        scene(1280, 1f, filters, actions).use { scene ->
            scene.frames()
            scene.openSavedFilters()
            val range = scene.presetViewport().config[SemanticsProperties.VerticalScrollAxisRange]
            repeat(3) { scene.press(Key.DirectionUp) }
            assertTrue(range.value() > 0, "Keyboard navigation should reveal the last preset")
            scene.press(Key.Enter)
            val last = manyPresets.last()
            assertEquals(TrafficTabFilters(last.criteria, last.id), filters.value)
        }
    }

    @Test
    fun `save current filters requires a search or nondefault filter and explains the default state`() = EventQueue.invokeAndWait {
        val filters = mutableStateOf(TrafficTabFilters())
        val actions = SavedTrafficFilterActions(
            load = { listOf(checkout) },
            change = { error("These checks should not save a preset") },
            apply = { error("These checks should not apply a preset") },
        )
        val clock = TestCoroutineScheduler()
        val saveLabel = "Save current filters…"
        val hint = "Enter a search or choose a filter to save a preset"
        scene(1280, 1f, filters, actions, clock = clock).use { scene ->
            scene.frames()
            for (search in listOf("", "  \t ")) {
                filters.value = TrafficTabFilters(TrafficFilterCriteria(search = search))
                scene.frames()
                scene.openSavedFilters()
                assertTrue(scene.nodes().any { node -> node.config.getOrNull(SemanticsProperties.Disabled) == Unit &&
                    node.config.getOrNull(SemanticsProperties.StateDescription) == hint &&
                    descendants(node).any { saveLabel in it.texts() } })
                scene.click(saveLabel)
                assertFalse(scene.nodes().any { it.config.getOrNull(SemanticsProperties.TestTag) == "Save filter dialog" })
                clock.advanceTimeBy(KNetTooltipDefaults.ShowDelayMillis + 1)
                scene.frames()
                scene.byText(hint)
                scene.press(Key.Escape)
            }

            val singleFilters = listOf(
                TrafficFilterCriteria(search = " /checkout "),
                TrafficFilterCriteria(type = TrafficTypeFilter.DECRYPTED),
                TrafficFilterCriteria(scheme = SchemeFilter.HTTPS),
                TrafficFilterCriteria(version = HttpVersionFilter.HTTP_2),
                TrafficFilterCriteria(method = MethodFilter.POST),
                TrafficFilterCriteria(status = StatusFilter.STATUS_5XX),
            )
            for (criteria in singleFilters) {
                filters.value = TrafficTabFilters(criteria)
                scene.frames()
                scene.openSavedFilters()
                scene.click(saveLabel)
                scene.tag("Save filter dialog")
                scene.press(Key.Escape)
            }
        }
    }

    @Test
    fun `compact save dialog autofocuses the name previews active criteria and saves on Enter`() = EventQueue.invokeAndWait {
        val criteria = checkout.criteria.copy(scheme = SchemeFilter.HTTPS, status = StatusFilter.STATUS_5XX)
        val filters = mutableStateOf(TrafficTabFilters(criteria))
        var changes = emptyList<SavedTrafficFilterChange>()
        val actions = SavedTrafficFilterActions(
            load = { emptyList() },
            change = { changes += it; SavedTrafficFilterChangeResult.Saved(listOf(checkout)) },
            apply = { error("Saving should not apply a new query") },
        )
        scene(1280, 1f, filters, actions).use { scene ->
            scene.frames()
            scene.openSavedFilters()
            scene.click("Save current filters…")
            val dialog = scene.tag("Save filter dialog")
            assertTrue(dialog.boundsInWindow.width < 520f)
            val previewText = descendants(dialog).flatMap { it.texts() }
            assertTrue(previewText.containsAll(listOf("Filter name", "Filter criteria", "Search", "/checkout",
                "Scheme", "HTTPS", "Method", "POST", "Status", "5xx")))
            assertFalse(previewText.any { it in listOf("Type", "Version", "Any", "All traffic") })
            assertTrue(descendants(scene.tag("Saved filter name")).any {
                it.config.getOrNull(SemanticsProperties.Focused) == true
            })
            assertTrue(scene.nodes().any { node -> node.config.getOrNull(SemanticsProperties.Disabled) == Unit &&
                descendants(node).any { "Save preset" in it.texts() } })
            scene.press(Key.Enter)
            assertTrue(changes.isEmpty())
            scene.setFieldText("Saved filter name", "Checkout errors")
            scene.savePreview("save-current-filters")
            scene.press(Key.Enter)
            val change = assertIs<SavedTrafficFilterChange.Create>(changes.single())
            assertEquals(checkout.name, change.name)
            assertEquals(criteria, change.criteria)
            assertFalse(scene.nodes().any { it.config.getOrNull(SemanticsProperties.TestTag) == "Save filter dialog" })
        }
    }

    @Test
    fun `short save dialog keeps its footer visible and allows fixing or cancelling a rejected name`() = EventQueue.invokeAndWait {
        val filters = mutableStateOf(TrafficTabFilters(TrafficFilterCriteria(method = MethodFilter.POST)))
        val changes = mutableListOf<SavedTrafficFilterChange.Create>()
        val actions = SavedTrafficFilterActions(
            load = { listOf(checkout) },
            change = { change ->
                val creation = assertIs<SavedTrafficFilterChange.Create>(change)
                changes += creation
                if (creation.name == checkout.name) SavedTrafficFilterChangeResult.Rejected(SavedTrafficFilterProblem.DUPLICATE_NAME)
                else SavedTrafficFilterChangeResult.Saved(listOf(checkout))
            },
            apply = { error("Saving should not apply filters") },
        )
        scene(630, 1.2f, filters, actions, height = 220).use { scene ->
            scene.frames()
            val scroll = scene.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
            assertTrue(scroll(1000f, 0f))
            scene.frames()
            scene.openSavedFilters()
            scene.click("Save current filters…")
            val dialog = scene.tag("Save filter dialog")
            assertTrue(descendants(dialog).any { "POST" in it.texts() })
            assertTrue(scene.byText("Save preset").boundsInWindow.bottom <= 220f)
            scene.setFieldText("Saved filter name", "   ")
            scene.press(Key.Enter)
            assertTrue(changes.isEmpty())

            scene.setFieldText("Saved filter name", checkout.name)
            scene.click("Save preset")
            scene.byText("A saved filter already uses that name.")
            assertEquals(1, changes.size)
            assertTrue(descendants(scene.tag("Saved filter name")).any {
                it.config.getOrNull(SemanticsProperties.Focused) == true
            })
            scene.setFieldText("Saved filter name", "All requests")
            assertFalse(scene.nodes().any { "A saved filter already uses that name." in it.texts() })
            scene.press(Key.Escape)
            assertEquals(1, changes.size)
            assertFalse(scene.nodes().any { it.config.getOrNull(SemanticsProperties.TestTag) == "Save filter dialog" })
        }
    }

    @Test
    fun `manager shows one preset at a time and targets update and delete to that selection`() = EventQueue.invokeAndWait {
        val current = TrafficFilterCriteria(search = "/current")
        val filters = mutableStateOf(TrafficTabFilters(current))
        var presets = listOf(checkout, auth)
        val changes = mutableListOf<SavedTrafficFilterChange>()
        val actions = SavedTrafficFilterActions(load = { presets }, change = { change ->
            changes += change
            presets = when (change) {
                is SavedTrafficFilterChange.Update -> presets.map { if (it.id == change.id) it.copy(criteria = change.criteria) else it }
                is SavedTrafficFilterChange.Delete -> presets.filterNot { it.id == change.id }
                else -> error("Unexpected catalog change")
            }
            SavedTrafficFilterChangeResult.Saved(presets)
        }, apply = { error("The manager does not apply filters") })

        scene(1280, 1f, filters, actions, height = 540).use { scene ->
            scene.frames()
            scene.openManager()
            scene.tag("Saved filter list")
            assertEquals(1, scene.nodes().count { "Rename" in it.texts() })
            scene.byText("/checkout")
            scene.savePreview("saved-filter-manager")

            scene.click("Auth failures")
            scene.byText("/auth")
            scene.click("Update from current tab")
            assertEquals(SavedTrafficFilterChange.Update(auth.id, current), changes.single())
            scene.byText("/current")

            scene.click("Delete preset")
            scene.byText("Delete saved filter?")
            scene.click("Cancel")
            scene.byText("/current")
            scene.click("Delete preset")
            scene.click("Delete")
            assertEquals(SavedTrafficFilterChange.Delete(auth.id), changes.last())
            scene.byText("/checkout")
            assertFalse(scene.nodes().any { "Auth failures" in it.texts() })
            assertEquals(TrafficTabFilters(current), filters.value)
        }
    }

    @Test
    fun `inline rename preserves selection and handles validation Escape and Enter at both widths`() = EventQueue.invokeAndWait {
        for ((width, fontScale) in listOf(1280 to 1f, 630 to 1.2f)) {
            val filters = mutableStateOf(TrafficTabFilters())
            var presets = listOf(checkout, auth)
            val changes = mutableListOf<SavedTrafficFilterChange.Rename>()
            val actions = SavedTrafficFilterActions(load = { presets }, change = {
                val change = assertIs<SavedTrafficFilterChange.Rename>(it)
                changes += change
                if (presets.any { preset -> preset.id != change.id && preset.name == change.name }) {
                    SavedTrafficFilterChangeResult.Rejected(SavedTrafficFilterProblem.DUPLICATE_NAME)
                } else {
                    presets = presets.map { preset -> if (preset.id == change.id) preset.copy(name = change.name) else preset }
                    SavedTrafficFilterChangeResult.Saved(presets)
                }
            }, apply = { error("Renaming does not apply filters") })
            scene(width, fontScale, filters, actions, height = 540).use { scene ->
                scene.frames()
                if (width < 1000) {
                    val scroll = scene.nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
                    assertTrue(scroll(1000f, 0f))
                    scene.frames()
                }
                scene.openManager()
                if (width < 1000) {
                    scene.click(scene.tag("Saved filter selector"))
                    scene.click("Auth failures")
                } else {
                    scene.click("Auth failures")
                }
                scene.byText("/auth")
                scene.click("Rename")
                assertTrue(descendants(scene.tag("Rename filter name")).any {
                    it.config.getOrNull(SemanticsProperties.Focused) == true
                })
                scene.byText("/auth")
                scene.setRenameText("Checkout errors")
                scene.press(Key.Enter)
                scene.byText("A saved filter already uses that name.")
                assertEquals(SavedTrafficFilterChange.Rename(auth.id, "Checkout errors"), changes.single())
                scene.press(Key.Escape)
                scene.byText("Manage saved filters")
                scene.byText("Rename")
                assertFalse(scene.nodes().any { it.config.getOrNull(SemanticsProperties.TestTag) == "Rename filter name" })
                scene.byText("Auth failures")

                scene.click("Rename")
                scene.setRenameText("Login errors")
                scene.savePreview(if (width < 1000) "saved-filter-rename-compact" else "saved-filter-rename")
                if (width < 1000) scene.click("Save") else scene.press(Key.Enter)
                assertEquals(SavedTrafficFilterChange.Rename(auth.id, "Login errors"), changes.last())
                assertEquals(2, changes.size)
                scene.byText("Login errors")
                scene.byText("/auth")
                assertFalse(scene.nodes().any { it.config.getOrNull(SemanticsProperties.TestTag) == "Rename filter name" })
                scene.click("Done")
                assertFalse(scene.nodes().any { "Manage saved filters" in it.texts() })
            }
        }
    }

    private fun scene(width: Int, fontScale: Float, filters: androidx.compose.runtime.State<TrafficTabFilters>,
        actions: SavedTrafficFilterActions, height: Int = 400, clock: TestCoroutineScheduler = TestCoroutineScheduler(),
        tabKey: () -> Any? = { null },
    ) = ImageComposeScene(
        width, height, Density(1f, fontScale), coroutineContext = UnconfinedTestDispatcher(clock),
    ) {
        KNetTheme(motion = Motion(animationsEnabled = false)) {
            Box(Modifier.fillMaxSize()) {
                TrafficFilterBar(TrafficFilterBarState(criteria = filters.value.criteria), TrafficFilterBarActions(),
                    savedFilters = { SavedTrafficFiltersMenu(filters.value, actions, tabKey = tabKey()) })
            }
        }
    }

    private fun ImageComposeScene.frames() {
        repeat(6) { frameNanos += 100_000_000L; render(frameNanos).close() }
    }

    private fun ImageComposeScene.openManager() {
        openSavedFilters()
        click("Manage saved filters…")
        byText("Manage saved filters")
    }

    private fun ImageComposeScene.openSavedFilters() = click(tag("Saved filters dropdown"))

    private fun ImageComposeScene.assertPresetLabel(label: String, applied: Boolean = true) {
        val anchor = descendants(tag("Saved filters dropdown"))
        assertTrue(anchor.any { label in it.texts() }, "Expected dropdown label: $label")
        assertEquals(applied, anchor.any { it.config.getOrNull(SemanticsProperties.Selected) == true })
    }

    private fun ImageComposeScene.setRenameText(text: String) = setFieldText("Rename filter name", text)

    private fun ImageComposeScene.setFieldText(field: String, text: String) {
        val setText = descendants(tag(field)).firstNotNullOf { it.config.getOrNull(SemanticsActions.SetText)?.action }
        assertTrue(setText(AnnotatedString(text)))
        frames()
    }

    @OptIn(InternalComposeUiApi::class)
    private fun ImageComposeScene.press(key: Key) {
        sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown))
        sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp))
        frames()
    }

    private fun ImageComposeScene.savePreview(name: String) {
        val directory = File("build/reports/traffic-filter-ui").apply { mkdirs() }
        render(++frameNanos).use { image ->
            image.encodeToData()?.use { File(directory, "$name.png").writeBytes(it.bytes) }
        }
    }

    private fun ImageComposeScene.click(label: String) = click(byText(label))

    private fun ImageComposeScene.click(node: SemanticsNode) {
        val position = node.boundsInWindow.center
        sendPointerEvent(PointerEventType.Move, position)
        sendPointerEvent(PointerEventType.Press, position, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        sendPointerEvent(PointerEventType.Release, position, buttons = PointerButtons(), button = PointerButton.Primary)
        frames()
    }

    private fun ImageComposeScene.tag(tag: String): SemanticsNode =
        nodes().first { it.config.getOrNull(SemanticsProperties.TestTag) == tag }

    private fun ImageComposeScene.presetViewport(): SemanticsNode =
        nodes().first { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke()?.let { maximum -> maximum > 0 } == true }

    private fun ImageComposeScene.byText(label: String): SemanticsNode {
        val nodes = nodes()
        return nodes.firstOrNull { label in it.texts() }
            ?: error("Expected \"$label\" in ${nodes.flatMap { it.texts() }}")
    }
    private fun ImageComposeScene.nodes(): List<SemanticsNode> = semanticsOwners.flatMap { descendants(it.rootSemanticsNode) }
    private fun descendants(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::descendants)
    private fun SemanticsNode.texts(): List<String> = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
}
