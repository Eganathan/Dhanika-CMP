package dev.eknath.dhanika.util

import dev.eknath.components.NumberMarks

/** The marks the device's region writes numbers with. A plain function and not a composable, because widgets write money too. */
expect fun regionMarks(): NumberMarks
