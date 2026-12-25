package dev.eknath.dhanika.util

import dev.eknath.components.NumberMarks
import java.text.DecimalFormatSymbols

actual fun regionMarks(): NumberMarks = DecimalFormatSymbols.getInstance().let { NumberMarks.of(it.decimalSeparator, it.groupingSeparator) }
