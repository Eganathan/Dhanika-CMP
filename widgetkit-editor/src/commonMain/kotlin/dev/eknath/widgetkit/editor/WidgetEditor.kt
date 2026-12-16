package dev.eknath.widgetkit.editor

import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.animation.animateBounds
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.eknath.widgetkit.AddCheck
import dev.eknath.widgetkit.ComponentInfo
import dev.eknath.widgetkit.Variant
import dev.eknath.widgetkit.WidgetKit
import dev.eknath.widgetkit.WidgetLayout
import dev.eknath.widgetkit.WidgetLayout.Placed
import kotlinx.coroutines.flow.flowOf
import kotlin.math.roundToInt

/** Every word in the editor, so the app can use its own language and voice. */
public class WidgetEditorTexts(
    /** The name of a component, for one without variants. */
    public val component: (name: String) -> String,
    public val group: (name: String) -> String,
    /** Shown on an empty widget. */
    public val empty: String,
    public val dragHint: String,
    public val tapHint: String,
    public val noRoom: String,
    public val moveUp: String,
    public val moveDown: String,
    public val remove: String,
)

/**
 * Builds a layout by dragging components into a live widget. Everything also works by tapping:
 * a tap on a component adds it, and a tap on a placed one offers to move or remove it.
 *
 * With [calm] nothing glides. [layout] belongs to the caller. [onChange] is called with a layout that follows the kit's rules.
 */
@Composable
public fun WidgetEditor(kit: WidgetKit, layout: WidgetLayout, onChange: (WidgetLayout) -> Unit, texts: WidgetEditorTexts, dark: Boolean, modifier: Modifier = Modifier, calm: Boolean = false) {
    val editor = remember(kit) { EditorState(kit) }
    editor.layout = layout
    editor.onChange = onChange
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { editor.root = it }) {
        if (maxWidth >= 700.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Canvas(editor, texts, dark, calm, Modifier.weight(1f))
                Shelf(editor, texts, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Canvas(editor, texts, dark, calm, Modifier)
                Shelf(editor, texts, Modifier.weight(1f))
            }
        }
        editor.drag?.let { drag ->
            Surface(
                Modifier.offset { IntOffset((drag.at.x - 48.dp.toPx()).roundToInt(), (drag.at.y - 28.dp.toPx()).roundToInt()) },
                shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primary, shadowElevation = 8.dp,
            ) { Text(drag.label, Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        }
    }
}

internal data class Drag(val placed: Placed, val label: String, val at: Offset)

internal class EditorState(val kit: WidgetKit) {
    var layout by mutableStateOf(WidgetLayout(emptyList()))
    var onChange: (WidgetLayout) -> Unit = {}
    var root: LayoutCoordinates? = null
    var canvas: Rect = Rect.Zero
    val places = mutableStateMapOf<Placed, Rect>()
    var drag by mutableStateOf<Drag?>(null)
        private set
    var selected by mutableStateOf<Placed?>(null)

    /** What to draw: while something is dragged over the widget, it already sits where it would land. */
    val shown: List<Placed>
        get() {
            val current = drag ?: return layout.components
            if (!canvas.contains(current.at)) return layout.components
            val others = layout.components - current.placed
            // Its own place is left out, so the others don't jump back and forth around it.
            val index = others.count { (places[it]?.center?.y ?: Float.MAX_VALUE) < current.at.y }
            return others.take(index) + current.placed + others.drop(index)
        }

    fun start(placed: Placed, label: String, at: Offset) {
        selected = null
        drag = Drag(placed, label, at)
    }

    fun moveBy(amount: Offset) { drag = drag?.let { it.copy(at = it.at + amount) } }

    fun drop() {
        val result = shown
        drag = null
        if (result != layout.components) onChange(layout.copy(components = result))
    }

    fun cancel() { drag = null }

    fun add(placed: Placed) {
        if (kit.check(layout, placed) == AddCheck.Fits) onChange(layout.copy(components = layout.components + placed))
    }

    fun remove(placed: Placed) {
        selected = null
        onChange(layout.copy(components = layout.components - placed))
    }

    fun shift(placed: Placed, by: Int) {
        val from = layout.components.indexOf(placed)
        if (from < 0 || from + by !in layout.components.indices) return
        onChange(layout.copy(components = layout.components.toMutableList().apply { add(from + by, removeAt(from)) }))
    }
}

/** Starts after a long press, so a short swipe still scrolls. */
@Composable
private fun Modifier.draggable(editor: EditorState, placed: Placed, label: String): Modifier {
    val haptics = LocalHapticFeedback.current
    val name by rememberUpdatedState(label)
    val where = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { where[0] = it }.pointerInput(editor, placed) {
        detectDragGesturesAfterLongPress(
            onDragStart = { touch ->
                val own = where[0]?.positionInRoot() ?: Offset.Zero
                val root = editor.root?.positionInRoot() ?: Offset.Zero
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                editor.start(placed, name, own - root + touch)
            },
            onDrag = { change, amount -> change.consume(); editor.moveBy(amount) },
            onDragEnd = editor::drop,
            onDragCancel = editor::cancel,
        )
    }
}

private fun LayoutCoordinates.boundsIn(root: LayoutCoordinates?): Rect = boundsInRoot().translate(-(root?.positionInRoot() ?: Offset.Zero))

/** The widget being built. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Canvas(editor: EditorState, texts: WidgetEditorTexts, dark: Boolean, calm: Boolean, modifier: Modifier) {
    val kit = editor.kit
    val shown = editor.shown
    val line = MaterialTheme.colorScheme.outline
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WidgetFrame(
            kit.tokens, dark,
            Modifier.widthIn(max = 380.dp).fillMaxWidth()
                .border(1.dp, line.copy(alpha = if (editor.drag != null) 1f else 0.4f), RoundedCornerShape(kit.tokens.cornerRadius.dp))
                .onGloballyPositioned { editor.canvas = it.boundsIn(editor.root) },
        ) {
            LookaheadScope { Column(Modifier.fillMaxWidth().heightIn(min = 120.dp)) {
                if (shown.isEmpty()) Text(texts.empty, Modifier.padding(vertical = 40.dp).fillMaxWidth(), color = kit.tokens.mutedText.pick(dark), textAlign = TextAlign.Center)
                shown.forEach { placed ->
                    key(placed) {
                        val label = labelOf(editor, placed, texts)
                        val selected = editor.selected == placed
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            Modifier.fillMaxWidth().onGloballyPositioned { editor.places[placed] = it.boundsIn(editor.root) }
                                .then(if (calm) Modifier else Modifier.animateBounds(this@LookaheadScope)) // glides to its place. Its real place is measured outside of this
                                .alpha(if (editor.drag?.placed == placed) 0.4f else 1f).clip(shape)
                                .then(if (selected) Modifier.border(2.dp, kit.tokens.accent.pick(dark), shape) else Modifier)
                                .clickable(onClickLabel = label, role = Role.Button) { editor.selected = if (selected) null else placed }
                                .draggable(editor, placed, label)
                                .padding(vertical = (kit.tokens.spacing / 2).dp, horizontal = 4.dp),
                        ) { Placed(kit, placed, dark) }
                    }
                }
            } }
        }
        val selected = editor.selected?.takeIf { it in editor.layout.components }
        if (selected == null) {
            Text(if (editor.layout.components.isEmpty()) texts.tapHint else texts.dragHint, Modifier.heightIn(min = 48.dp).padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        } else {
            val index = editor.layout.components.indexOf(selected)
            Row(Modifier.heightIn(min = 48.dp)) {
                TextButton({ editor.shift(selected, -1) }, enabled = index > 0) { Text(texts.moveUp) }
                TextButton({ editor.shift(selected, 1) }, enabled = index < editor.layout.components.lastIndex) { Text(texts.moveDown) }
                TextButton({ editor.remove(selected) }) { Text(texts.remove, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun variantsOf(info: ComponentInfo): List<Variant> {
    val variants by remember(info) { info.variants ?: flowOf(emptyList()) }.collectAsState(emptyList())
    return variants
}

@Composable
private fun labelOf(editor: EditorState, placed: Placed, texts: WidgetEditorTexts): String {
    val info = editor.kit.components.find { it.name == placed.name } ?: return placed.name
    return variantsOf(info).find { it.settings == placed.settings }?.label ?: texts.component(placed.name)
}

/** Everything that can still be added, by group. */
@Composable
private fun Shelf(editor: EditorState, texts: WidgetEditorTexts, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        editor.kit.components.groupBy { it.group }.forEach { (group, components) ->
            Text(texts.group(group), Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            components.forEach { info ->
                if (info.variants == null) ShelfItem(editor, Placed(info.name), texts.component(info.name), texts)
                else variantsOf(info).forEach { ShelfItem(editor, Placed(info.name, it.settings), it.label, texts) }
            }
        }
    }
}

@Composable
private fun ShelfItem(editor: EditorState, placed: Placed, label: String, texts: WidgetEditorTexts) {
    val check = editor.kit.check(editor.layout, placed)
    if (check == AddCheck.AlreadyThere || check == AddCheck.Unknown) return
    val fits = check == AddCheck.Fits
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = fits, role = Role.Button) { editor.add(placed) }
            .then(if (fits) Modifier.draggable(editor, placed, label) else Modifier)
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).alpha(if (fits) 1f else 0.6f), style = MaterialTheme.typography.bodyLarge)
        Text(if (fits) "+" else texts.noRoom, style = if (fits) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodySmall, color = if (fits) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
