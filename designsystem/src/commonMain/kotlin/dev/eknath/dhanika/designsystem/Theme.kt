package dev.eknath.dhanika.designsystem

import dev.eknath.components.KitTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dhanika.designsystem.generated.resources.Res
import dhanika.designsystem.generated.resources.manrope
import org.jetbrains.compose.resources.Font

object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 40.dp
}

@Composable
fun DhanikaTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) Palette.Dark else Palette.Light
    val type = typography()
    MaterialTheme(
        colorScheme = palette.toScheme(dark),
        typography = type,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = { KitTheme(palette.toKit(type.labelLarge, type.bodyLarge, type.titleMedium, type.bodyMedium, type.labelSmall, type.titleLarge), content) },
    )
}

/** Digits of equal width, so amounts line up in a column. */
fun TextStyle.forMoney(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
private fun typography(): Typography {
    val manrope = FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map {
            Font(Res.font.manrope, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
        }
    )
    fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) =
        TextStyle(fontFamily = manrope, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp)
    return Typography(
        displayLarge = style(56, 60, FontWeight.ExtraBold, -1.5),
        displayMedium = style(44, 50, FontWeight.ExtraBold, -1.0),
        displaySmall = style(34, 40, FontWeight.Bold, -0.5),
        headlineLarge = style(30, 36, FontWeight.Bold, -0.4),
        headlineMedium = style(26, 32, FontWeight.Bold, -0.3),
        headlineSmall = style(22, 28, FontWeight.Bold, -0.2),
        titleLarge = style(20, 26, FontWeight.Bold),
        titleMedium = style(16, 22, FontWeight.SemiBold),
        titleSmall = style(14, 20, FontWeight.SemiBold),
        bodyLarge = style(16, 24, FontWeight.Medium),
        bodyMedium = style(14, 20, FontWeight.Medium),
        bodySmall = style(13, 18, FontWeight.Medium),
        labelLarge = style(14, 20, FontWeight.SemiBold),
        labelMedium = style(13, 18, FontWeight.SemiBold),
        labelSmall = style(12, 16, FontWeight.SemiBold),
    )
}
