package dev.eknath.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A quiet area that groups related things. Components on it are drawn so that they stay visible. */
@Composable
public fun Card(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(LocalKit.current.corner), content: @Composable ColumnScope.() -> Unit) {
    val kit = LocalKit.current
    CompositionLocalProvider(LocalKit provides remember(kit) { kit.onSurface() }) {
        Column(
            modifier.fillMaxWidth().clip(shape).background(kit.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** The name of a part of a screen, with something [trailing] on the same line. */
@Composable
public fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val kit = LocalKit.current
    Row(modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(text, Modifier.weight(1f).semantics { heading() }, kit.title.copy(color = kit.ink))
        trailing()
    }
}

/** One line of a list: something [leading], two lines of text and something [trailing]. */
@Composable
public fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(LocalKit.current.corner),
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val kit = LocalKit.current
    Row(
        modifier.fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.background(kit.soft) else Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = if (subtitle.isNullOrEmpty()) 56.dp else 72.dp)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leading != null) Box { leading() }
        Column(Modifier.weight(1f)) {
            BasicText(title, style = kit.body.copy(color = kit.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                BasicText(subtitle, style = kit.note.copy(color = if (selected) kit.onSoft else kit.quietInk), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}
