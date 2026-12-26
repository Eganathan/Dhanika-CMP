package dev.eknath.dhanika.designsystem

import dev.eknath.components.Meter
import dev.eknath.components.SectionTitle
import dev.eknath.components.SplitBar
import dev.eknath.components.Bar
import dev.eknath.components.Bars
import dev.eknath.components.Slice
import dev.eknath.components.Ring
import dev.eknath.components.Scene
import androidx.compose.foundation.layout.fillMaxWidth
import kotlinx.datetime.LocalDate
import androidx.compose.runtime.key
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import dev.eknath.components.PickField
import dev.eknath.components.CalendarWords
import dev.eknath.components.Calendar
import dev.eknath.components.InkSwitch
import dev.eknath.components.SwitchRow
import dev.eknath.components.ConfirmAlert
import androidx.compose.foundation.layout.safeDrawingPadding
import dev.eknath.components.SwipeAway
import dev.eknath.components.StackCard
import dev.eknath.components.CardStack
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.eknath.components.AmountField
import dev.eknath.components.AmountPad
import dev.eknath.components.Dock
import dev.eknath.components.DockItem
import dev.eknath.components.InkChip
import dev.eknath.components.ChoiceMenu
import dev.eknath.components.PressButton
import dev.eknath.components.PressLook
import dev.eknath.components.RollingNumber
import dev.eknath.components.Sheet
import dev.eknath.components.SheetWhile
import dev.eknath.components.SlidePicker

/** Every part the app is made of, to look at and to try, in light and dark. For people who build with it, so its words aren't translated. */
@Composable
fun Gallery() {
    var dark by remember { mutableStateOf(false) }
    DhanikaTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Space.l),horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(Space.l)) {
                    ScreenTitle("Components")
                    SlidePicker(listOf(false to "Light", true to "Dark"), dark, { dark = it })
                    Buttons()
                    Asking()
                    Choosing()
                    Menus()
                    Days()
                    Amounts()
                    Charts()
                    Lists()
                    Cards()
                    Fields()
                    Tokens(if (dark) Palette.Dark else Palette.Light)
                }
            }
        }
    }
}

@Composable
private fun Part(name: String, content: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    SectionTitle(name)
    content()
}

@Composable
private fun Buttons() = Part("PressButton and Sheet") {
    var open by remember { mutableStateOf(false) }
    var on by remember { mutableStateOf(true) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        PressButton("Open a sheet", { open = true }, icon = AppIcons.Add)
        PressButton("Soft", {}, look = PressLook.Soft)
        PressButton("Plain", {}, look = PressLook.Plain)
        PressButton("Off", {}, enabled = false)
    }
    SheetWhile(open) {
        Sheet({ open = false }, actions = { PressButton("Close", { open = false }, Modifier.weight(1f)) }) {
            Text("A sheet", style = MaterialTheme.typography.titleLarge)
            Text("Drag it down, press outside, or press Back.", style = MaterialTheme.typography.bodyLarge)
            SwitchRow("A switch in a sheet", on, { on = it })
        }
    }
    LongSheet()
    GuardedSheet()
}

/** Scrolls, takes typing, keeps its actions in view and asks above itself. */
@Composable
private fun LongSheet() {
    var open by remember { mutableStateOf(false) }
    var asks by remember { mutableStateOf(false) }
    var deleted by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    PressButton("Open a long sheet", { open = true }, look = PressLook.Soft)
    SheetWhile(open) {
        Sheet({ open = false }, actions = { PressButton("Done", { open = false }, Modifier.weight(1f)) }) {
            Text("A long sheet", style = MaterialTheme.typography.titleLarge)
            FormField("Something to type", name, null, { name = it }, {})
            PressButton("Ask above the sheet", { asks = true }, look = PressLook.Soft)
            Text("Deleted $deleted from the sheet", style = MaterialTheme.typography.bodyMedium)
            repeat(20) { Text("Line ${it + 1} of 20, to scroll past", style = MaterialTheme.typography.bodyLarge) }
        }
    }
    ConfirmAlert(asks, "Delete from the sheet?", "The sheet stays.", "Delete", "Keep", onConfirm = { asks = false; deleted++ }, onClose = { asks = false })
}

/** Stays until the question, a second sheet above it, is answered. */
@Composable
private fun GuardedSheet() {
    var open by remember { mutableStateOf(false) }
    var asks by remember { mutableStateOf(false) }
    PressButton("Open a sheet that asks first", { open = true }, look = PressLook.Soft)
    SheetWhile(open) {
        Sheet({ open = false }, mayClose = { asks = true; false }, actions = { PressButton("Close without asking", { open = false }, Modifier.weight(1f)) }) {
            Text("It asks first", style = MaterialTheme.typography.titleLarge)
            Text("Try to drag it away, press outside, or press Back.", style = MaterialTheme.typography.bodyLarge)
        }
    }
    SheetWhile(asks) {
        Sheet({ asks = false }, actions = {
            PressButton("Leave", { asks = false; open = false }, Modifier.weight(1f), look = PressLook.Soft)
            PressButton("Stay", { asks = false }, Modifier.weight(1f))
        }) { Text("Leave this sheet?", style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable
private fun Menus() = Part("ChoiceMenu") {
    val accounts = listOf(1 to "Cash", 2 to "Bank", 3 to "Deposit")
    var account by remember { mutableStateOf<Int?>(1) }
    var none by remember { mutableStateOf<Int?>(null) }
    var many by remember { mutableStateOf<Int?>(1) }
    ChoiceMenu(accounts, account, { account = it }, "Account")
    Text("Nothing chosen yet:", style = MaterialTheme.typography.bodyMedium)
    ChoiceMenu(accounts, none, { none = it }, "Account to pay from")
    Text("Many, with long names:", style = MaterialTheme.typography.bodyMedium)
    ChoiceMenu((1..8).map { it to "Account number $it with a rather long name" }, many, { many = it }, "Long account")
}

@Composable
private fun Days() = Part("Calendar") {
    val today = remember { LocalDate(2026, 12, 16) }
    var day by remember { mutableStateOf<LocalDate?>(null) }
    var picks by remember { mutableStateOf(false) }
    PressButton("Pick a day in a sheet", { picks = true }, icon = AppIcons.Date, look = PressLook.Soft)
    Text("Chosen: ${day ?: "no day"}", style = MaterialTheme.typography.bodyMedium)
    Calendar(day, today, calendarWords(), { day = it })
    SheetWhile(picks) {
        Sheet({ picks = false }) { Calendar(day, today, calendarWords(), { day = it; picks = false }) }
    }
}

private fun calendarWords() = CalendarWords(
    listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"),
    listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"), { "$it" }, "Earlier", "Later", "Pick a month", AppIcons.Previous, AppIcons.Next,
)

@Composable
private fun Asking() = Part("SwitchRow and ConfirmAlert") {
    var on by remember { mutableStateOf(true) }
    var off by remember { mutableStateOf(false) }
    var asks by remember { mutableStateOf(false) }
    var deleted by remember { mutableIntStateOf(0) }
    var kept by remember { mutableIntStateOf(0) }
    SwitchRow("On", on, { on = it })
    SwitchRow("Off", off, { off = it })
    SwitchRow("With a note, the same as the first", on, { on = it }, note = "A second line, which wraps when the text is large or the window is narrow.")
    PressButton("Ask before deleting", { asks = true }, look = PressLook.Soft)
    Text("Deleted $deleted, kept $kept", style = MaterialTheme.typography.bodyMedium) // one answer counts once
    ConfirmAlert(
        asks, "Delete this?", "It cannot be brought back.", "Delete", "Keep",
        onConfirm = { asks = false; deleted++ }, onClose = { asks = false; kept++ },
    )
}

@Composable
private fun Choosing() = Part("InkChip and Dock") {
    var chip by remember { mutableIntStateOf(0) }
    var place by remember { mutableIntStateOf(0) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        listOf("Food" to Color(0xFFD9772B), "Travel" to Color(0xFF3C7EBB), "No colour" to null).forEachIndexed { index, (name, color) -> InkChip(chip == index, name, { chip = index }, color = color) }
    }
    Dock(listOf("Home" to AppIcons.Home, "List" to AppIcons.List, "Budget" to AppIcons.Budget).mapIndexed { index, (name, icon) -> DockItem(name, icon, place == index) { place = index } })
}

@Composable
private fun Amounts() = Part("RollingNumber, AmountPad and AmountField") {
    var amount by remember { mutableStateOf("250") }
    RollingNumber(amount.ifEmpty { "0" }, MaterialTheme.typography.displayLarge.forMoney().copy(color = MaterialTheme.colorScheme.onBackground))
    AmountPad(amount, { amount = it }, AppIcons.Backspace, "Delete", Modifier.widthIn(max = 400.dp))
    var limit by remember { mutableStateOf("") }
    AmountField("Amount", limit, { limit = it }, "Done", prefix = "₹", lakhs = true)
    var balance by remember { mutableStateOf("-1250.50") }
    AmountField("Balance, can be below zero", balance, { balance = it }, "Done", prefix = "$", minusLabel = "Below zero")
}

@Composable
private fun Charts() = Part("Ring, Meter, Bars and SplitBar") {
    var more by remember { mutableStateOf(false) }
    val colors = listOf(Color(0xFFD9772B), Color(0xFF3C7EBB), Color(0xFF3B8A55))
    val parts = (if (more) listOf(0.2f, 0.45f, 0.25f) else listOf(0.35f, 0.15f, 0.1f)).mapIndexed { index, part -> Slice(part, colors[index]) }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.xl), verticalAlignment = Alignment.CenterVertically) {
        Ring(parts, Modifier.size(140.dp)) { Text(if (more) "90%" else "60%", style = MaterialTheme.typography.titleLarge) }
        PressButton("Change the numbers", { more = !more }, look = PressLook.Soft)
    }
    Meter(if (more) 0.9f else 0.6f)
    Meter(1.2f)
    Bars((if (more) listOf(6f, 3f, 8f, 5f) else listOf(3f, 7f, 4f, 2f)).mapIndexed { index, value -> Bar(value, "W${index + 1}", "Week ${index + 1}: $value") {} })
    SplitBar(parts)
}

@Composable
private fun Lists() = Part("ListRow, Panel, EmptyMessage and InkScene") {
    ListRow("Lunch", "Food, Cash", dot = Color(0xFFD9772B), icon = CategoryIcons.Food, onClick = {}) { MoneyText("₹250") }
    ListRow("The chosen one", "Salary, Bank", dot = Color(0xFF3B8A55), icon = CategoryIcons.Pay, selected = true, onClick = {}) { MoneyText("+₹50,000", color = MaterialTheme.colorScheme.tertiary) }
    Panel { SectionTitle("A panel"); Text("It groups things that belong together.", style = MaterialTheme.typography.bodyMedium) }
    var scene by remember { mutableStateOf(Scene.Receipt) }
    key(scene) { EmptyMessage("Nothing here yet", "Says what to do about it.", scene = scene, action = "Add the first one") }
    SlidePicker(Scene.entries.map { it to it.name }, scene, { scene = it })
}

@Composable
private fun Fields() = Part("InkField, PickField, InkSwitch and Calendar") {
    var name by remember { mutableStateOf("") }
    var left by remember { mutableStateOf(false) }
    var on by remember { mutableStateOf(true) }
    var opens by remember { mutableStateOf(false) }
    val today = remember { LocalDate(2026, 12, 16) }
    var day by remember { mutableStateOf(today) }
    FormField("Name", name, if (left && name.isBlank()) "Enter a name" else null, { name = it }, { left = true })
    PickField("Date", "$day", AppIcons.Date, "Pick a day", { opens = !opens })
    if (opens) Calendar(day, today, calendarWords(), { day = it })
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { on = it }, Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("A switch", style = MaterialTheme.typography.bodyLarge)
        InkSwitch(on)
    }
}

@Composable
private fun Cards() = Part("CardStack and SwipeAway") {
    var open by remember { mutableStateOf<Any?>(null) }
    var rows by remember { mutableStateOf(listOf("Push me to the left", "Or me")) }
    CardStack(listOf("Cash", "Bank", "Deposit").mapIndexed { index, name ->
        StackCard(index, Palette.Inks[index], { open = if (open == index) null else index }) { ink -> Text(name, style = MaterialTheme.typography.titleMedium, color = ink) }
    }, open = open)
    rows.forEach { row -> key(row) { SwipeAway({ rows = rows - row }, "Delete", AppIcons.Delete) { ListRow(row, null, onClick = {}) } } }
    if (rows.size < 2) PressButton("Bring them back", { rows = listOf("Push me to the left", "Or me") }, look = PressLook.Soft)
}

@Composable
private fun Tokens(palette: Palette) = Part("Colour, type and space") {
    val colors = with(palette) { listOf("paper" to paper, "panel" to panel, "raised" to raised, "ink" to ink, "quietInk" to quietInk, "line" to line, "accent" to accent, "accentSoft" to accentSoft, "good" to good, "bad" to bad) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        colors.forEach { (name, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(palette.line).padding(1.dp).clip(CircleShape).background(color))
                Text(name, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    with(MaterialTheme.typography) { listOf("displaySmall" to displaySmall, "headlineSmall" to headlineSmall, "titleMedium" to titleMedium, "bodyLarge" to bodyLarge, "bodySmall" to bodySmall, "labelLarge" to labelLarge) }
        .forEach { (name, style) -> Text(name, style = style) }
    listOf("xs" to Space.xs, "s" to Space.s, "m" to Space.m, "l" to Space.l, "xl" to Space.xl, "xxl" to Space.xxl).forEach { (name, size) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Box(Modifier.size(size).background(palette.accent))
            Text("$name, ${size.value.toInt()} dp", style = MaterialTheme.typography.bodySmall)
        }
    }
}
