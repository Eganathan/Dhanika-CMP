package dev.eknath.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** One answer to a search, with other ways in as [choices], shown as chips under it. */
public class SearchHit<T>(
    public val title: String,
    public val to: T,
    public val subtitle: String? = null,
    public val icon: ImageVector? = null,
    public val choices: List<Pair<String, T>> = emptyList(),
)

/** A field and the places it leads to. It does no matching of its own: give it the [hits] for [query]. */
@Composable
public fun <T> SearchPanel(query: String, onQuery: (String) -> Unit, label: String, hits: List<SearchHit<T>>, empty: String, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    val kit = LocalKit.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InkField(label, query, onQuery)
        if (hits.isEmpty()) BasicText(empty, Modifier.padding(8.dp), kit.body.copy(color = kit.quietInk))
        hits.forEach { hit ->
            Column {
                ListRow(
                    hit.title, subtitle = hit.subtitle, onClick = { onPick(hit.to) },
                    leading = hit.icon?.let { icon -> @Composable { Image(icon, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(kit.accent)) } },
                )
                if (hit.choices.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        hit.choices.forEach { (name, to) -> InkChip(false, name, { onPick(to) }, role = Role.Button) }
                    }
                }
            }
        }
    }
}
