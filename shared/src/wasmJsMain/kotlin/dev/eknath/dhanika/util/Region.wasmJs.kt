package dev.eknath.dhanika.util

import dev.eknath.components.NumberMarks

// Asked once: a browser reloads the page when its language changes.
private val marks: NumberMarks by lazy { browserMarks().let { NumberMarks.of(it.getOrNull(0), it.getOrNull(1)) } }

actual fun regionMarks(): NumberMarks = marks

/** The decimal mark and then the grouping mark, with "?" for one the browser doesn't name. */
private fun browserMarks(): String = js("""(() => {
    const parts = new Intl.NumberFormat().formatToParts(1234567.5);
    const mark = type => { const part = parts.find(p => p.type === type); return part ? part.value.charAt(0) : "?"; };
    return mark("decimal") + mark("group");
})()""")
