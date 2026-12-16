package dev.eknath.dhanika.util

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import dhanika.composeapp.generated.resources.Res
import dhanika.composeapp.generated.resources.ubuntu_sans_Italic
import dhanika.composeapp.generated.resources.ubuntu_sans__regular
import dhanika.composeapp.generated.resources.ubuntu_sans_bold
import dhanika.composeapp.generated.resources.ubuntu_sans_light
import dhanika.composeapp.generated.resources.ubuntu_sans_medium
import dhanika.composeapp.generated.resources.ubuntu_sans_semi_bold
import org.jetbrains.compose.resources.Font

@Composable
internal fun dhanikaCustomTypography(): Typography {

    val ubuntuFonts = FontFamily(
        Font(Res.font.ubuntu_sans_light, FontWeight.Light, style = FontStyle.Normal),
        Font(Res.font.ubuntu_sans_medium, FontWeight.Medium, style = FontStyle.Normal),
        Font(Res.font.ubuntu_sans__regular, FontWeight.Normal, style = FontStyle.Normal),
        Font(Res.font.ubuntu_sans_semi_bold, FontWeight.SemiBold, style = FontStyle.Normal),
        Font(Res.font.ubuntu_sans_bold, FontWeight.Bold, style = FontStyle.Normal),
        Font(Res.font.ubuntu_sans_Italic, FontWeight.Normal, style = FontStyle.Italic)
    )
    return with(MaterialTheme.typography) {
        copy(
            displayLarge = displayLarge.copy(fontFamily = ubuntuFonts),
            displayMedium = displayMedium.copy(fontFamily = ubuntuFonts),
            displaySmall = displaySmall.copy(fontFamily = ubuntuFonts),

            headlineLarge = headlineLarge.copy(fontFamily = ubuntuFonts),
            headlineMedium = headlineMedium.copy(fontFamily = ubuntuFonts),
            headlineSmall = headlineSmall.copy(fontFamily = ubuntuFonts),

            titleLarge = titleLarge.copy(fontFamily = ubuntuFonts),
            titleMedium = titleMedium.copy(fontFamily = ubuntuFonts),
            titleSmall = titleSmall.copy(fontFamily = ubuntuFonts),

            bodyLarge = bodyLarge.copy(fontFamily = ubuntuFonts),
            bodyMedium = bodyMedium.copy(fontFamily = ubuntuFonts),
            bodySmall = bodySmall.copy(fontFamily = ubuntuFonts),

            labelLarge = labelLarge.copy(fontFamily = ubuntuFonts),
            labelMedium = labelMedium.copy(fontFamily = ubuntuFonts),
            labelSmall = labelSmall.copy(fontFamily = ubuntuFonts),
        )
    }
}
