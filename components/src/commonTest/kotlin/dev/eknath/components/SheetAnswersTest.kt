package dev.eknath.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a system's sheet is told, and when its caller hears of a close. */
class SheetAnswersTest {
    private var open = true
    private var allows = true
    private var asked = 0
    private var closed = 0
    private val answers = SheetAnswers({ open }, { asked++; allows }, { closed++ })

    @Test fun thePersonTakingItAwayIsAskedAboutAndHeard() {
        assertTrue(answers.mayGo())
        answers.gone()
        assertEquals(1 to 1, asked to closed)
    }

    @Test fun aSheetThatSaysNoStays() {
        allows = false
        assertFalse(answers.mayGo())
        assertEquals(1 to 0, asked to closed)
    }

    @Test fun whatTheCallerClosesIsNeitherAskedAboutNorHeardAgain() {
        open = false
        allows = false
        assertTrue(answers.mayGo())
        answers.gone()
        assertEquals(0 to 0, asked to closed)
    }

    @Test fun aSheetThatGoesWithItsScreenClosesNothing() {
        allows = false
        answers.leaving = true
        assertTrue(answers.mayGo())
        answers.gone()
        assertEquals(0 to 0, asked to closed)
    }
}
