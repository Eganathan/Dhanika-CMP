package dev.eknath.shortcuts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ShortcutsTest {
    private fun shortcut(id: String, label: String = id) = Shortcut(id, label, icon = "add")

    @Test fun keepsTheOrderAndTheFirstFour() =
        assertEquals(listOf("a", "b", "c", "d"), checked(listOf("a", "b", "c", "d", "e").map { shortcut(it) }).map { it.id })

    @Test fun refusesMistakes() {
        assertFailsWith<IllegalArgumentException> { checked(listOf(shortcut("a"), shortcut("a"))) }
        assertFailsWith<IllegalArgumentException> { checked(listOf(shortcut("a", label = " "))) }
    }
}
