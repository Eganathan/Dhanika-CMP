package dev.eknath.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** One answer to a search, with other ways in as [choices], shown as chips under it. */
public class SearchHit<T>(
    public val title: String,
    public val to: T,
    public val subtitle: String? = null,
    public val icon: ImageVector? = null,
    public val choices: List<Pair<String, T>> = emptyList(),
)

/** The pictures the bar needs. The components bring none of their own. */
public class SearchIcons(public val search: ImageVector, public val clear: ImageVector, public val back: ImageVector)

private val StartWidth = 232.dp
private val EndWidth = 72.dp

/**
 * The top of an app: something at the [start], such as a menu button, and a search field that is always there.
 * In a wide window the answers drop down from the field, over [content]. In a [narrow] one the bar is pressed and
 * search takes the whole screen. It does no matching of its own: give it the [hits] for [query].
 */
@Composable
public fun <T> SearchFrame(
    query: String,
    onQuery: (String) -> Unit,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    label: String,
    hits: List<SearchHit<T>>,
    empty: String,
    onPick: (T) -> Unit,
    icons: SearchIcons,
    narrow: Boolean,
    modifier: Modifier = Modifier,
    showBar: Boolean = true,
    start: @Composable () -> Unit = {},
    end: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val kit = LocalKit.current
    val focus = LocalFocusManager.current
    var marked by remember(query) { mutableIntStateOf(0) }
    fun close() {
        focus.clearFocus()
        onOpen(false)
        onQuery("")
    }
    fun pick(to: T) {
        close()
        onPick(to)
    }
    val keys = Modifier.onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Escape -> close()
            Key.DirectionDown -> marked = (marked + 1).coerceAtMost((hits.size - 1).coerceAtLeast(0))
            Key.DirectionUp -> marked = (marked - 1).coerceAtLeast(0)
            Key.Enter -> hits.getOrNull(marked)?.let { pick(it.to) }
            else -> return@onPreviewKeyEvent false
        }
        true
    }
    val enter = { hits.getOrNull(marked)?.let { pick(it.to) }; Unit }

    Column(modifier.fillMaxSize()) {
        if (showBar) {
            Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (narrow) {
                    Pill(Modifier.weight(1f).clickable(role = Role.Button) { onOpen(true) }) {
                        start()
                        BasicText(label, Modifier.padding(start = 8.dp).weight(1f), kit.body.copy(color = kit.quietInk), maxLines = 1)
                        Picture(icons.search, null)
                    }
                    if (end != null) Box(Modifier.padding(start = 8.dp)) { end() }
                } else {
                    Box(Modifier.width(StartWidth)) { start() }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Pill(Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                            Picture(icons.search, null)
                            Field(query, { onQuery(it); onOpen(true) }, label, enter, keys.weight(1f).onFocusChanged { if (it.isFocused) onOpen(true) })
                            if (open) Picture(icons.clear, label) { close() }
                        }
                    }
                    Box(Modifier.width(EndWidth), contentAlignment = Alignment.CenterEnd) { end?.invoke() }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            content()
            if (open && !narrow && showBar) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } })
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Box(Modifier.width(StartWidth))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        val shape = RoundedCornerShape(kit.corner)
                        Column(
                            Modifier.widthIn(max = 720.dp).fillMaxWidth().heightIn(max = 480.dp).clip(shape).background(kit.raised).border(1.dp, kit.line, shape)
                                .pointerInput(Unit) { detectTapGestures { } }
                                .verticalScroll(rememberScrollState()).padding(8.dp),
                        ) { Results(hits, empty, marked, ::pick) }
                    }
                    Box(Modifier.width(EndWidth))
                }
            }
        }
    }

    if (open && narrow) {
        Dialog({ close() }, DialogProperties(usePlatformDefaultWidth = false)) {
            val first = remember { FocusRequester() }
            LaunchedEffect(Unit) { first.requestFocus() }
            Column(Modifier.fillMaxSize().background(kit.page).safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Picture(icons.back, null) { close() }
                    Field(query, onQuery, label, enter, keys.weight(1f).focusRequester(first))
                    if (query.isNotEmpty()) Picture(icons.clear, null) { onQuery("") }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(kit.line))
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(8.dp)) { Results(hits, empty, -1, ::pick) }
            }
        }
    }
}

@Composable
private fun Pill(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(
    modifier.height(52.dp).clip(CircleShape).background(LocalKit.current.surface).padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

@Composable
private fun Picture(icon: ImageVector, label: String?, onClick: (() -> Unit)? = null) = Box(
    Modifier.size(44.dp).clip(CircleShape).then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center,
) { Image(icon, label, Modifier.size(24.dp), colorFilter = ColorFilter.tint(LocalKit.current.quietInk)) }

@Composable
private fun Field(query: String, onQuery: (String) -> Unit, label: String, onEnter: () -> Unit, modifier: Modifier) {
    val kit = LocalKit.current
    BasicTextField(
        query, onQuery, modifier.padding(horizontal = 8.dp),
        singleLine = true,
        textStyle = kit.body.copy(color = kit.ink),
        cursorBrush = SolidColor(kit.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onEnter() }),
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) BasicText(label, style = kit.body.copy(color = kit.quietInk), maxLines = 1)
                field()
            }
        },
    )
}

@Composable
private fun <T> Results(hits: List<SearchHit<T>>, empty: String, marked: Int, onPick: (T) -> Unit) {
    val kit = LocalKit.current
    if (hits.isEmpty()) BasicText(empty, Modifier.padding(12.dp), kit.body.copy(color = kit.quietInk))
    hits.forEachIndexed { index, hit ->
        ListRow(
            hit.title, subtitle = hit.subtitle, selected = index == marked, onClick = { onPick(hit.to) },
            leading = hit.icon?.let { icon -> @Composable { Image(icon, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(kit.accent)) } },
        )
        if (hit.choices.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 44.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                hit.choices.forEach { (name, to) -> InkChip(false, name, { onPick(to) }, role = Role.Button) }
            }
        }
    }
}
