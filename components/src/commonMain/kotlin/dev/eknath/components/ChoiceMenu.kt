package dev.eknath.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * One choice out of a few. On iPhone and iPad a button with the chosen name, which opens the system's menu; elsewhere
 * an [InkChip] for each. [options] are values with their names, and [chosen] is null while there is no choice.
 * [title] says what is chosen: a screen reader says it, and the button shows it while there is no choice.
 *
 *     ChoiceMenu(listOf(1 to "Cash", 2 to "Bank"), account, { account = it }, title = "Account")
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun <T> ChoiceMenu(options: List<Pair<T, String>>, chosen: T?, onChoose: (T) -> Unit, title: String, modifier: Modifier = Modifier) {
    val system = LocalNative.current
    if (system != null) {
        system.Menu(title, options.map { it.second }, options.indexOfFirst { it.first == chosen }, { onChoose(options[it].first) }, modifier)
        return
    }
    FlowRow(
        modifier.selectableGroup().semantics { contentDescription = title },
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, name) -> InkChip(value == chosen, name, { onChoose(value) }) }
    }
}
