package dev.eknath.dhanika.data

import kotlinx.datetime.LocalTime
import dev.eknath.components.NumberMarks
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.parseMoney
import kotlinx.datetime.LocalDate

// Transactions as a CSV table, for a spreadsheet. The first line names the columns, days are written like 2026-12-31, and times like 13:30.
// A file from elsewhere can have ";" between the columns, and a decimal comma.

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

/**
 * What a table would add. [known] lines are here already, and [unread] holds the numbers of the lines that make no sense.
 * Where the amounts could be read two ways, it adds nothing itself: a person picks one of [ways].
 */
class Import internal constructor(
    internal val lines: List<Line>, val newCategories: List<Category>, val newAccounts: List<Account>, val known: Int, val unread: List<Int>, val hasColumns: Boolean,
    val ways: List<Way> = emptyList(),
) {
    /** One way to read the file: an amount as it is [written] there, what it is this way, and what would be added. */
    class Way internal constructor(val written: String, val amountMinor: Long, val import: Import)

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
    val table = text.removePrefix("\uFEFF")
    // The header line says what is between the columns: it is the one that gives a Date and an Amount.
    // So the app's own export, with commas, keeps the ";" between its tags.
    val (rows, places) = sequenceOf(',', ';').firstNotNullOfOrNull { between ->
        val all = rowsOf(table, between)
        val titles = all.firstOrNull()?.second.orEmpty().map { it.key() }
        val places = Column.entries.associateWith { titles.indexOf(it.title.key()) }
        (all.drop(1) to places).takeIf { listOf(Column.Day, Column.Amount).all { places.getValue(it) >= 0 } }
    } ?: return Import(emptyList(), emptyList(), emptyList(), 0, emptyList(), hasColumns = false)

    // One decimal mark for the whole file: the one that more of its amounts clearly use.
    fun written(cells: List<String>) = cells.getOrNull(places.getValue(Column.Amount))?.trim().orEmpty()
    val shown = rows.mapNotNull { shownMark(written(it.second)) }
    val points = shown.count { it == '.' }
    // "1,250" may be 1.25 only where nothing shows a mark, and never in a currency without cents, such as yen.
    val orZero = shown.isEmpty() && now.preferences.currency.decimals > 0
    fun read(mark: Char) = rows.map { lineOf(it.second, places, now, mark, orZero) }
    if (points * 2 != shown.size) return importOf(rows, read(if (points * 2 > shown.size) '.' else ','), now)

    // Neither has more. A mark is a way to read the file when it reads some line that the other reads differently, or not at all.
    val point = read('.')
    val comma = read(',')
    fun way(lines: List<Line?>, others: List<Line?>): Import.Way? {
        val at = lines.indices.firstOrNull { lines[it] != null && lines[it]?.amountMinor != others[it]?.amountMinor } ?: return null
        return Import.Way(written(rows[at].second), lines[at]!!.amountMinor, importOf(rows, lines, now))
    }
    val ways = listOfNotNull(way(point, comma), way(comma, point))
    return when (ways.size) {
        2 -> Import(emptyList(), emptyList(), emptyList(), 0, emptyList(), hasColumns = true, ways)
        1 -> ways.single().import
        else -> importOf(rows, point, now)
    }
}

/** What would be added to what is here [now], from the lines as [read], one for each of the [rows] and null where it couldn't be. */
private fun importOf(rows: List<Pair<Int, List<String>>>, read: List<Line?>, now: Backup): Import {
    val good = read.filterNotNull()
    // A line that is already here is left out, as often as it is here: two equal coffees on one day stay two.
    val here = now.toLines().groupingBy { it.same() }.eachCount().toMutableMap()
    val fresh = good.filter { line ->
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
        good.size - fresh.size, rows.indices.filter { read[it] == null }.map { rows[it].first }, hasColumns = true,
    )
}

// One mark and three digits that end in 0, as "1,250": one thousand two hundred and fifty, or 1.25.
private val Doubtful = Regex("""[1-9]\d{0,2}[.,]\d{2}0""")

/** The decimal mark an amount clearly uses, as "12,50" and "1.250" use a comma. Null when it uses none, or could use either. */
private fun shownMark(text: String): Char? {
    val plain = text.removePrefix("-").trim()
    return if (Doubtful.matches(plain)) null else listOf('.', ',').singleOrNull { amountIn(plain, it) != null }
}

/**
 * The amount when [mark] is the file's decimal mark. Null when the text doesn't fit that, as "12,50" doesn't where the mark is ".".
 * "1,250" has three decimals where "," is the mark, so it is no amount, unless [orZero]: then a person is asked, and may mean 1.25.
 */
private fun amountIn(text: String, mark: Char, orZero: Boolean = false): Long? {
    val other = if (mark == '.') ',' else '.'
    val marks = NumberMarks(mark, other)
    if (orZero && mark in text && Doubtful.matches(text)) return parseMoney(text.dropLast(1), marks)
    val point = text.indexOf(mark)
    val fits = if (point >= 0) point == text.lastIndexOf(mark) && text.lastIndexOf(other) < point
    else other !in text || text.substringAfterLast(other).length == 3 // without a decimal mark, the other one only groups
    return if (fits) parseMoney(text, marks) else null
}

private fun Line.same() = copy(category = category.key(), account = account.key(), to = to.key(), time = null, tags = emptyList()) // a table from elsewhere may not have these two

private fun Backup.toLines(): List<Line> {
    val categoryNames = categories.associate { it.id to it.name }
    val accountNames = accounts.associate { it.id to it.name }
    return entries.map { Line(it.day, it.kind, it.amountMinor, categoryNames[it.categoryId].orEmpty(), accountNames[it.accountId].orEmpty(), accountNames[it.toAccountId].orEmpty(), it.note) }
}

/** Without a type a line is an expense, and a missing category or account becomes the first of its kind. Null when the line can't be used. */
private fun lineOf(cells: List<String>, places: Map<Column, Int>, now: Backup, mark: Char, orZero: Boolean): Line? {
    fun at(column: Column) = cells.getOrNull(places.getValue(column))?.trim().orEmpty()
    val day = LocalDate.Formats.ISO.parseOrNull(at(Column.Day)) ?: return null
    val written = at(Column.Kind)
    val kind = if (written.isEmpty()) EntryKind.Expense else EntryKind.entries.find { it.name.equals(written, ignoreCase = true) } ?: return null
    val amount = amountIn(at(Column.Amount), mark, orZero)?.takeIf { it > 0 } ?: return null
    val account = at(Column.Account).ifEmpty { now.accounts.first { !it.archived || now.accounts.all(Account::archived) }.name }
    val to = if (kind == EntryKind.Transfer) at(Column.To) else ""
    if (kind == EntryKind.Transfer && (to.isEmpty() || to.key() == account.key())) return null
    val category = if (kind == EntryKind.Transfer) "" else at(Column.Category).ifEmpty { if (kind == EntryKind.Income) "Other income" else "Other" }
    val time = LocalTime.Formats.ISO.parseOrNull(at(Column.Time))?.let { LocalTime(it.hour, it.minute) } // without one, the line is still good
    return Line(day, kind, amount, category, account, to, at(Column.Note).take(120), time, at(Column.Tags).split(';').map { it.trim() }.filter { it.isNotEmpty() }.distinct())
}

/** The cells of each line that isn't empty, with its number in the file. A quoted cell can hold [between], quotes and line breaks. */
private fun rowsOf(text: String, between: Char): List<Pair<Int, List<String>>> {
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
            !quoted && c == between -> { cells += cell.toString(); cell.clear() }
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
