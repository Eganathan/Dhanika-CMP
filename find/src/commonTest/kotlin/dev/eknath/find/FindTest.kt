package dev.eknath.find

import kotlin.test.Test
import kotlin.test.assertEquals

class FindTest {
    private val all = listOf(
        Destination("data", "Backup and import", listOf("export", "restore")),
        Destination("tags", "Tags", listOf("labels")),
        Destination("add", "Add transaction", choices = listOf(Choice("Income", "income"))),
    )

    private fun found(query: String) = search(query, all).map { it.to }

    @Test
    fun findsByTitleKeywordAndChoice() {
        assertEquals(listOf("data"), found("export"))
        assertEquals(listOf("data"), found("Back"))
        assertEquals(listOf("add"), found("income"))
    }

    @Test
    fun forgivesOneLetter() = assertEquals(listOf("data"), found("bakup"))

    @Test
    fun everyWordHasToMatch() = assertEquals(emptyList(), found("export labels"))

    @Test
    fun nothingTypedGivesEverything() = assertEquals(3, found("  ").size)

    @Test
    fun wordsOfOtherScriptsStayWhole() = assertEquals(listOf("x"), search("காப்பு", listOf(Destination("x", "காப்புப் பிரதி"))).map { it.to })
}
