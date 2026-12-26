package dev.eknath.components

// Numbers as people write them. A value is kept in its plain form: digits, "." before a fraction, and maybe a leading "-".

/** The marks a region writes numbers with: [decimal] before a fraction, [group] between groups of digits. */
public data class NumberMarks(val decimal: Char = '.', val group: Char = ',') {
    public companion object {
        /** Makes what a platform says safe to use: the decimal mark is "." or ",", and the grouping mark is never the same one. */
        public fun of(decimal: Char?, group: Char?): NumberMarks {
            val point = if (decimal == ',') ',' else '.'
            val apart = when (group) {
                ' ', '\u00A0', '\u2009', '\u202F' -> '\u00A0' // every font has this one, and a line never breaks at it
                '\'', '’' -> group
                else -> null
            }
            return NumberMarks(point, apart ?: if (point == '.') ',' else '.')
        }
    }
}

/** A plain number written with its marks, and where the cursor goes between the two. */
public class GroupedNumber internal constructor(public val text: String, private val places: IntArray) {
    /** Where the cursor is in [text], when it is after [plain] characters of the plain form. */
    public fun toGrouped(plain: Int): Int = places[plain.coerceIn(0, places.lastIndex)]

    /** The other way round. A cursor just after a grouping mark is after the digit before the mark. */
    public fun toPlain(grouped: Int): Int = places.indexOfLast { it <= grouped }.coerceAtLeast(0)
}

/** "-1234567.5" as "-1,234,567.5", or as "-12,34,567.5" with [lakhs]: the last three digits, then threes or twos. */
public fun groupNumber(plain: String, marks: NumberMarks, lakhs: Boolean = false): GroupedNumber {
    val first = if (plain.startsWith('-')) 1 else 0
    val point = plain.indexOf('.').let { if (it < 0) plain.length else it }
    val size = if (lakhs) 2 else 3
    val text = StringBuilder()
    val places = IntArray(plain.length + 1)
    plain.forEachIndexed { i, c ->
        val left = point - i // digits of the whole part from here on
        if (i > first && left >= 3 && (left - 3) % size == 0) text.append(marks.group)
        text.append(if (c == '.') marks.decimal else c)
        places[i + 1] = text.length
    }
    return GroupedNumber(text.toString(), places)
}

/**
 * The plain form of a number somebody else wrote, as in a paste or a file: "1,250.50", "1.250,50", "1 250,5" and "12,50" are all read.
 * Where the text could mean two things, as "1,250" could, [marks] decide. With no [decimals] it can only mean one.
 * Null when it isn't one number, or has something other than zeros beyond [decimals].
 */
public fun readNumber(text: String, marks: NumberMarks, decimals: Int = 2): String? {
    val trimmed = text.trim()
    val below = trimmed.startsWith('-') || trimmed.startsWith('−')
    val number = (if (below) trimmed.drop(1).trim() else trimmed)
        .map { if (it.isWhitespace() || it == '\u00A0' || it == '\u202F') ' ' else if (it == '’') '\'' else it }.joinToString("")
    if (number.none { it.isAsciiDigit() }) return null

    val last = number.indexOfLast { it.isMark() }
    val point = when {
        last < 0 -> -1
        number.count { it == number[last] } > 1 -> -1 // it groups, as in "1.250.000"
        number.any { it != number[last] && !it.isAsciiDigit() } -> last // something else groups, so this one can't
        (number[last] != marks.decimal || decimals == 0) && digitsOfGroups(number) != null -> -1 // "1,250" where "." is the decimal mark
        else -> last
    }
    val before = if (point < 0) number else number.take(point).ifEmpty { "0" }
    val whole = (digitsOfGroups(before) ?: return null).trimStart('0').ifEmpty { "0" }
    val after = if (point < 0) "" else number.drop(point + 1)
    // More than two places is never an amount, even all zeros: "1,000" must not quietly become 1.
    if (!after.all { it.isAsciiDigit() } || after.length > maxOf(decimals, 2) || after.drop(decimals).any { it != '0' }) return null
    val fraction = after.take(decimals)
    return (if (below) "-" else "") + whole + if (fraction.isEmpty()) "" else ".$fraction"
}

private fun digitsOfGroups(text: String): String? = when {
    text.isNotEmpty() && text.all { it.isAsciiDigit() } -> text
    isGrouped(text) -> text.filter { it.isAsciiDigit() }
    else -> null
}

/**
 * Threes, as in "1,250,000", or lakhs, as in "12,50,000". One kind of mark all the way through.
 * Not a regular expression: on iOS that one runs out of stack on a very long paste, and the app stops.
 */
private fun isGrouped(text: String): Boolean {
    val mark = text.firstOrNull { !it.isAsciiDigit() }?.takeIf { it in "., '" } ?: return false
    val parts = text.split(mark)
    val first = parts.first()
    val rest = parts.drop(1)
    if (first.firstOrNull() !in '1'..'9' || rest.any { part -> !part.all { it.isAsciiDigit() } }) return false
    return first.length <= 3 && rest.all { it.length == 3 } ||
        first.length <= 2 && rest.last().length == 3 && rest.dropLast(1).all { it.length == 2 }
}

private fun Char.isAsciiDigit() = this in '0'..'9'
private fun Char.isMark() = this == '.' || this == ','

/** A plain number after an edit, and where the cursor is in it. */
public data class NumberEdit(val text: String, val cursor: Int)

/**
 * Cleans one edit of a field that holds a plain number. [before] is what it held, and [from] where the cursor or the selection began then.
 * [after] is what it holds now, with the cursor at [cursor].
 *
 * A typed "." or "," is the decimal mark, whichever the region uses. Pasted text is read like [readNumber] does.
 * An edit that wouldn't leave a number changes nothing, and deleting always works.
 * With [minus], a typed "-" puts the number below zero, or takes it back.
 * A number that already has more digits or decimals than are allowed can still be edited, but gets no more of them.
 * Digits and marks of other scripts, as an Arabic or Hindi keyboard types them, are read as the plain ones.
 */
public fun editNumber(
    before: String, after: String, cursor: Int, marks: NumberMarks, from: Int = before.length,
    decimals: Int = 2, maxDigits: Int = 12, minus: Boolean = false,
): NumberEdit {
    @Suppress("NAME_SHADOWING") val after = after.map { it.plain() }.joinToString("") // one for one, so the cursor stays put
    // What was typed or pasted ends at the cursor, and what follows it was there before.
    val rest = after.substring(cursor.coerceIn(0, after.length))
    val tail = if (before.endsWith(rest)) rest else rest.commonSuffixWith(before)
    val head = after.dropLast(tail.length).commonPrefixWith(before.take(minOf(from, before.length - tail.length).coerceAtLeast(0)))
    val typed = after.substring(head.length, after.length - tail.length)
    if (typed.isEmpty()) return NumberEdit(head + tail, head.length)

    val unchanged = NumberEdit(before, before.length - tail.length)
    if (typed == "-" || typed == "−") {
        if (!minus) return unchanged
        val kept = head + tail
        return if (kept.startsWith('-')) NumberEdit(kept.drop(1), (head.length - 1).coerceAtLeast(0)) else NumberEdit("-$kept", head.length + 1)
    }
    val added = when {
        typed.all { it.isAsciiDigit() } -> typed
        typed.length == 1 -> if (typed[0].isMark()) "." else return unchanged
        else -> pasted(typed, marks, decimals) ?: return unchanged
    }
    if (added.startsWith('-') && (!minus || head.isNotEmpty())) return unchanged

    var text = head + added + tail
    var place = head.length + added.length
    val first = if (text.startsWith('-')) 1 else 0
    if (text.getOrNull(first) == '.') {
        text = text.take(first) + "0" + text.drop(first)
        if (place > first) place++
    }
    if (text.lastIndexOf('-') > 0 || text.count { it == '.' } > 1) return unchanged
    if ('.' in text && '.' !in before && decimals == 0) return unchanged
    if (text.fraction().length > maxOf(decimals, before.fraction().length)) return unchanged
    if (text.whole().length > maxOf(maxDigits, before.whole().length)) return unchanged

    // No zeros in front: "0" and then "5" is "5".
    val whole = text.whole()
    val zeros = minOf(whole.takeWhile { it == '0' }.length, whole.length - 1).coerceAtLeast(0)
    val start = if (text.startsWith('-')) 1 else 0
    return NumberEdit(text.removeRange(start, start + zeros), place - (place - start).coerceIn(0, zeros))
}

/** "٥", "५" and "５" are "5". The Arabic decimal and thousands marks are "." and ",". */
private fun Char.plain(): Char = when (this) {
    '\u066B' -> '.'
    '\u066C' -> ','
    else -> digitToIntOrNull()?.let { '0' + it } ?: this
}

private fun String.whole() = removePrefix("-").substringBefore('.')
private fun String.fraction() = substringAfter('.', "")

/** A pasted amount often comes with its currency around it, as "₹ 1,250.50" or "500 USD". */
private fun pasted(text: String, marks: NumberMarks, decimals: Int): String? {
    var start = text.indexOfFirst { it.isAsciiDigit() }
    if (start < 0) return null
    val below = text.take(start).any { it == '-' || it == '−' }
    val end = text.indexOfLast { it.isAsciiDigit() } + 1
    if (start > 0 && text[start - 1].isMark() && text.getOrNull(start - 2)?.isLetter() != true) start-- // ",50", but not "Rs.50"
    val number = text.substring(start, end)
    val read = if (number[0].isMark()) {
        val digits = number.drop(1)
        if (digits.all { it.isAsciiDigit() }) ".$digits" else return null
    } else if (number.all { it.isAsciiDigit() }) number else readNumber(number, marks, decimals) ?: return null
    return if (below) "-$read" else read
}
