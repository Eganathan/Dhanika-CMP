package dev.eknath.dhanika.data

import kotlinx.datetime.LocalTime
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseMoney
import kotlinx.datetime.LocalDate

// Transactions as a CSV table, for a spreadsheet. The first line names the columns, days are written like 2026-12-31, and times like 13:30.

private enum class Column(val title: String) { Day("Date"), Time("Time"), Kind("Type"), Amount("Amount"), Category("Category"), Account("Account"), To("To account"), Note("Note"), Tags("Tags") }

fun Backup.toTable(): String {
    val categoryNames = categories.associate { it.id to it.name }
    val accountNames = accounts.associate { it.id to it.name }
    val lines = entries.map {
        listOf(it.day.toString(), it.time?.toString(), it.kind.name, editableMoney(it.amountMinor), categoryNames[it.categoryId], accountNames[it.accountId], accountNames[it.toAccountId], it.note, it.tags.joinToString("; "))
    }
    return (listOf(Column.entries.map { it.title }) + lines).joinToString("\r\n", postfix = "\r\n") { line -> line.joinToString(",") { cell(it.orEmpty()) } }
}

private fun cell(text: String) = if (text.any { it in ",\"\r\n" }) "\"${text.replace("\"", "\"\"")}\"" else text

/** A line of the table before its names have ids. */
internal data class Line(val day: LocalDate, val kind: EntryKind, val amountMinor: Long, val category: String, val account: String, val to: String, val note: String, val time: LocalTime? = null, val tags: List<String> = emptyList())

/** What a table would add. [known] lines are here already, and [unread] holds the numbers of the lines that make no sense. */
class Import internal constructor(
    internal val lines: List<Line>, val newCategories: List<Category>, val newAccounts: List<Account>, val known: Int, val unread: List<Int>, val hasColumns: Boolean,
) {
    val count: Int get() = lines.size

    internal fun entries(categories: List<Category>, accounts: List<Account>): List<Entry> {
        val categoryIds = categories.associate { (it.kind to it.name.key()) to it.id }
        val accountIds = accounts.associate { it.name.key() to it.id }
        return lines.map {
            val transfer = it.kind == EntryKind.Transfer
            Entry(
                kind = it.kind, amountMinor = it.amountMinor, categoryId = if (transfer) null else categoryIds.getValue(it.kind to it.category.key()),
                accountId = accountIds.getValue(it.account.key()), toAccountId = if (transfer) accountIds.getValue(it.to.key()) else null, day = it.day, note = it.note, time = it.time, tags = it.tags,
            )
        }
    }
}

private fun String.key() = trim().lowercase()
private const val OTHER_COLOR = 0xFF8C8577

internal fun readTable(text: String, now: Backup): Import {
    val rows = rowsOf(text.removePrefix("﻿"))
    val titles = rows.firstOrNull()?.second.orEmpty().map { it.key() }
    val places = Column.entries.associateWith { titles.indexOf(it.title.key()) }
    if (listOf(Column.Day, Column.Amount).any { places.getValue(it) < 0 }) return Import(emptyList(), emptyList(), emptyList(), 0, emptyList(), hasColumns = false)

    val unread = mutableListOf<Int>()
    val read = rows.drop(1).mapNotNull { (number, cells) -> lineOf(number, cells, places, now).also { if (it == null) unread += number } }

    // A line that is already here is left out, as often as it is here: two equal coffees on one day stay two.
    val here = now.toLines().groupingBy { it.same() }.eachCount().toMutableMap()
    val fresh = read.filter { line ->
        val left = here[line.same()] ?: 0
        if (left > 0) here[line.same()] = left - 1
        left == 0
    }
    val categories = now.categories.map { it.kind to it.name.key() }.toSet()
    val accounts = now.accounts.map { it.name.key() }.toSet()
    return Import(
        fresh,
        fresh.filter { it.kind != EntryKind.Transfer && (it.kind to it.category.key()) !in categories }.distinctBy { it.kind to it.category.key() }.map { Category(name = it.category, kind = it.kind, color = OTHER_COLOR) },
        fresh.flatMap { listOf(it.account, it.to) }.filter { it.isNotEmpty() && it.key() !in accounts }.distinctBy { it.key() }.map { Account(name = it) },
        read.size - fresh.size, unread, hasColumns = true,
    )
}

private fun Line.same() = copy(category = category.key(), account = account.key(), to = to.key(), time = null, tags = emptyList()) // a table from elsewhere may not have these two

private fun Backup.toLines(): List<Line> {
    val categoryNames = categories.associate { it.id to it.name }
    val accountNames = accounts.associate { it.id to it.name }
    return entries.map { Line(it.day, it.kind, it.amountMinor, categoryNames[it.categoryId].orEmpty(), accountNames[it.accountId].orEmpty(), accountNames[it.toAccountId].orEmpty(), it.note) }
}

/** Without a type a line is an expense, and a missing category or account becomes the first of its kind. Null when the line can't be used. */
private fun lineOf(number: Int, cells: List<String>, places: Map<Column, Int>, now: Backup): Line? {
    fun at(column: Column) = cells.getOrNull(places.getValue(column))?.trim().orEmpty()
    val day = LocalDate.Formats.ISO.parseOrNull(at(Column.Day)) ?: return null
    val written = at(Column.Kind)
    val kind = if (written.isEmpty()) EntryKind.Expense else EntryKind.entries.find { it.name.equals(written, ignoreCase = true) } ?: return null
    val amount = parseMoney(at(Column.Amount))?.takeIf { it > 0 } ?: return null
    val account = at(Column.Account).ifEmpty { now.accounts.first { !it.archived || now.accounts.all(Account::archived) }.name }
    val to = if (kind == EntryKind.Transfer) at(Column.To) else ""
    if (kind == EntryKind.Transfer && (to.isEmpty() || to.key() == account.key())) return null
    val category = if (kind == EntryKind.Transfer) "" else at(Column.Category).ifEmpty { if (kind == EntryKind.Income) "Other income" else "Other" }
    val time = LocalTime.Formats.ISO.parseOrNull(at(Column.Time))?.let { LocalTime(it.hour, it.minute) } // without one, the line is still good
    return Line(day, kind, amount, category, account, to, at(Column.Note).take(120), time, at(Column.Tags).split(';').map { it.trim() }.filter { it.isNotEmpty() }.distinct())
}

/** The cells of each line that isn't empty, with its number in the file. A quoted cell can hold commas, quotes and line breaks. */
private fun rowsOf(text: String): List<Pair<Int, List<String>>> {
    val rows = mutableListOf<Pair<Int, List<String>>>()
    var cells = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var line = 1
    var start = 1
    fun endRow() {
        cells += cell.toString(); cell.clear()
        if (cells.any { it.isNotBlank() }) rows += start to cells
        cells = mutableListOf()
    }
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
            c == '"' && (quoted || cell.isEmpty()) -> quoted = !quoted
            !quoted && c == ',' -> { cells += cell.toString(); cell.clear() }
            !quoted && c == '\n' -> { endRow(); start = line + 1 }
            c == '\r' && !quoted -> Unit
            else -> cell.append(c)
        }
        if (c == '\n') line++
        i++
    }
    endRow()
    return rows
}
