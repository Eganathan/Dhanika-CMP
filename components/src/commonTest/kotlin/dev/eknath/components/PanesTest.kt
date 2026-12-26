package dev.eknath.components

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class PanesTest {
    @Test
    fun navigationLeavesOnlyWhenThatMakesRoomForThreePanes() {
        assertEquals(false, navigationFits(1080.dp, 232.dp, deep = true)) // a tri-fold
        assertEquals(true, navigationFits(1080.dp, 232.dp, deep = false))
        assertEquals(true, navigationFits(1280.dp, 232.dp, deep = true)) // room for both
        assertEquals(true, navigationFits(800.dp, 104.dp, deep = true)) // no room for three either way
    }

    @Test
    fun roomDecidesHowManyPanes() {
        assertEquals(listOf(1, 2, 2, 3), listOf(599, 600, 899, 900).map { panesFor(it.dp) })
    }

    @Test
    fun whatIsShownFillsTheWidthWithoutGapsOrOverlap() {
        for (fits in 1..3) for (open in 0..2) {
            val shown = placePanes(fits, open).filter { it.shown }.sortedBy { it.start }
            var edge = 0f
            shown.forEach { assertEquals(edge, it.start, 0.001f, "fits=$fits open=$open"); edge += it.part }
            assertEquals(1f, edge, 0.001f, "fits=$fits open=$open")
        }
    }

    @Test
    fun theDeepestPaneInUseIsAlwaysShown() {
        for (fits in 1..3) for (open in 0..2) assertEquals(true, placePanes(fits, open)[open].shown, "fits=$fits open=$open")
    }
}
