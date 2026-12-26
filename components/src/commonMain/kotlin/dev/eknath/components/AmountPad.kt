package dev.eknath.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

public const val DELETE_KEY: Char = '<'

/** What [value] becomes after [key]: a digit, '.' or [DELETE_KEY]. A key that would make a wrong amount changes nothing. */
public fun typeAmount(value: String, key: Char, decimals: Int = 2, maxDigits: Int = 9): String {
    val fraction = value.substringAfter('.', "")
    return when {
        key == DELETE_KEY -> value.dropLast(1)
        key == '.' -> if ('.' in value || decimals == 0) value else value.ifEmpty { "0" } + "."
        key !in '0'..'9' -> value
        '.' in value -> if (fraction.length < decimals) value + key else value
        value == "0" -> key.toString()
        value.length < maxDigits -> value + key
        else -> value
    }
}

/**
 * Number keys for an amount, always in the same place and bigger than the system keyboard's.
 * The mark key shows [decimalMark], and with no [decimals] its place stays empty. [value] is always in the plain form, with ".".
 * The keys run 1 2 3 from the left in every language, as on a phone.
 */
@Composable
public fun AmountPad(
    value: String, onChange: (String) -> Unit, deleteIcon: ImageVector, deleteLabel: String, modifier: Modifier = Modifier,
    decimals: Int = 2, decimalMark: Char = '.',
) {
    val kit = LocalKit.current
    val number = kit.label.merge(TextStyle(fontSize = 22.sp, lineHeight = 28.sp, color = kit.ink))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            listOf("123", "456", "789", ".0$DELETE_KEY").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { key ->
                        if (key == '.' && decimals == 0) Spacer(Modifier.weight(1f))
                        else PressButton(
                            { onChange(typeAmount(value, key, decimals)) },
                            Modifier.weight(1f).then(if (key == DELETE_KEY) Modifier.semantics { contentDescription = deleteLabel } else Modifier),
                            look = PressLook.Plain, haptic = HapticFeedbackType.KeyboardTap, padding = PaddingValues(4.dp),
                        ) { color ->
                            if (key == DELETE_KEY) Image(deleteIcon, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(color))
                            else BasicText((if (key == '.') decimalMark else key).toString(), style = number)
                        }
                    }
                }
            }
        }
    }
}
