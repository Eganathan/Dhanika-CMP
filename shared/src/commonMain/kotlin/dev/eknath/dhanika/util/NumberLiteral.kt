package dev.eknath.dhanika.util

import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import dhanika.shared.generated.resources.Res
import dhanika.shared.generated.resources.*
import androidx.compose.runtime.Composable

enum class NumberSystem {
    INDIAN,
    INTERNATIONAL
}

data class NumberLocale(
    val code: String,
    val thousand: StringResource = Res.string.num_thousand,
    val lakh: StringResource = Res.string.num_lakh,
    val lakhs: StringResource = Res.string.num_lakhs,
    val crore: StringResource = Res.string.num_crore,
    val crores: StringResource = Res.string.num_crores,
    val million: StringResource = Res.string.num_million,
    val millions: StringResource = Res.string.num_millions,
    val billion: StringResource = Res.string.num_billion,
    val billions: StringResource = Res.string.num_billions,
    val trillion: StringResource = Res.string.num_trillion,
    val trillions: StringResource = Res.string.num_trillions
) {
    companion object {
        val Default = NumberLocale("en")
    }
}

/**
 * Composable function to format a number into localized readable literals (e.g. 150000 -> "1.5 Lakhs")
 * using Compose Multiplatform string resources (`Res.string`), ensuring full multi-language localization.
 */
@Composable
fun formatNumberLiteral(
    number: Long,
    system: NumberSystem = NumberSystem.INDIAN,
    locale: NumberLocale = NumberLocale.Default
): String {
    val absN = kotlin.math.abs(number)
    val sign = if (number < 0) "-" else ""

    val unitRes = when (system) {
        NumberSystem.INDIAN -> when {
            absN >= 10_000_000L -> if (absN >= 20_000_000L) locale.crores else locale.crore
            absN >= 100_000L -> if (absN >= 200_000L) locale.lakhs else locale.lakh
            absN >= 1_000L -> locale.thousand
            else -> null
        }
        NumberSystem.INTERNATIONAL -> when {
            absN >= 1_000_000_000_000L -> if (absN >= 2_000_000_000_000L) locale.trillions else locale.trillion
            absN >= 1_000_000_000L -> if (absN >= 2_000_000_000L) locale.billions else locale.billion
            absN >= 1_000_000L -> if (absN >= 2_000_000L) locale.millions else locale.million
            absN >= 1_000L -> locale.thousand
            else -> null
        }
    }

    val divisor = when (system) {
        NumberSystem.INDIAN -> when {
            absN >= 10_000_000L -> 10_000_000.0
            absN >= 100_000L -> 100_000.0
            absN >= 1_000L -> 1_000.0
            else -> 1.0
        }
        NumberSystem.INTERNATIONAL -> when {
            absN >= 1_000_000_000_000L -> 1_000_000_000_000.0
            absN >= 1_000_000_000L -> 1_000_000_000.0
            absN >= 1_000_000L -> 1_000_000.0
            absN >= 1_000L -> 1_000.0
            else -> 1.0
        }
    }

    if (unitRes == null) return number.toString()

    val formattedNum = formatDecimal(absN / divisor)
    val unitText = stringResource(unitRes)
    return "$sign$formattedNum $unitText"
}

private fun formatDecimal(value: Double): String {
    val scaled = (value * 100).toLong()
    val whole = scaled / 100
    val frac = kotlin.math.abs(scaled % 100)
    return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0').take(2)}"
}
