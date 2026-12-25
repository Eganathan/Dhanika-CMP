package dev.eknath.dhanika.util

import dev.eknath.components.NumberMarks
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.decimalSeparator
import platform.Foundation.groupingSeparator

actual fun regionMarks(): NumberMarks = NSLocale.currentLocale.let { NumberMarks.of(it.decimalSeparator.firstOrNull(), it.groupingSeparator.firstOrNull()) }
