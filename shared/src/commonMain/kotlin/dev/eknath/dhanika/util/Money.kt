package dev.eknath.dhanika.util

import dev.eknath.components.NumberMarks
import dev.eknath.components.groupNumber
import dev.eknath.components.readNumber
import kotlin.math.abs

/** [decimals] is how many places an amount in this currency can be typed with. What is stored is always in hundredths. */
enum class Currency(val symbol: String, internal val indianGroups: Boolean = false, val decimals: Int = 2) {
    INR("₹", indianGroups = true),
    USD("$"),
    EUR("€"),
    GBP("£"),
    AED("د.إ"),
    SGD("S$"),
    JPY("¥", decimals = 0),
    CAD("CA$"),
    AUD("A$"),
    CHF("CHF "),
    CNY("¥"),
}

/**
 * Money is kept as whole minor units such as paise (Long), so sums are always exact.
 * Only these functions turn it into text and back.
 */
fun formatMoney(minor: Long, currency: Currency, marks: NumberMarks = regionMarks()): String {
    val sign = if (minor < 0) "-" else ""
    val whole = (abs(minor) / 100).toString()
    val cents = abs(minor) % 100
    val fraction = if (cents == 0L) "" else marks.decimal + cents.toString().padStart(2, '0')
    return sign + currency.symbol + groupNumber(whole, marks, currency.indianGroups).text + fraction
}

/** The plain form, for the number pad and for files: "1250.50", the same in every region. */
fun editableMoney(minor: Long): String {
    val cents = abs(minor) % 100
    val sign = if (minor < 0) "-" else ""
    return sign + (abs(minor) / 100) + if (cents == 0L) "" else "." + cents.toString().padStart(2, '0')
}

/**
 * Like [editableMoney], with the region's decimal mark: "7,50" where it is a comma. For what a person reads, and what fills a text field:
 * a "." there would group where the region writes a comma, and one more digit would make the amount 1000 times as big.
 */
fun shownNumber(hundredths: Long, marks: NumberMarks = regionMarks()): String = editableMoney(hundredths).replace('.', marks.decimal)

/** 65 tenths as "6.5", and 100 tenths as "10". */
fun shownTenths(tenths: Int, marks: NumberMarks = regionMarks()): String = "${tenths / 10}" + if (tenths % 10 == 0) "" else "${marks.decimal}${tenths % 10}"

/** An amount while it is being typed, from its plain form: "1250." as "1,250.". */
fun typedMoney(text: String, currency: Currency, marks: NumberMarks = regionMarks()): String {
    val plain = if (text.isEmpty() || text.startsWith('.')) "0$text" else text
    return currency.symbol + groupNumber(plain, marks, currency.indianGroups).text
}

/** Like [parseMoney], and reads a leading minus: an account can start below zero. */
fun parseBalance(text: String, marks: NumberMarks = regionMarks()): Long? =
    if (text.trim().startsWith("-")) parseMoney(text.trim().drop(1), marks)?.let { -it } else parseMoney(text, marks)

/**
 * Reads "1,250.5" as 125050, and "1.250,50" and "12,50" too. Where the text could mean two things, as "1,250" could, [marks] decide.
 * Null when the text is not a plain amount with at most two decimals.
 */
fun parseMoney(text: String, marks: NumberMarks = regionMarks()): Long? {
    val plain = readNumber(text, marks)?.takeUnless { it.startsWith('-') } ?: return null
    val whole = plain.substringBefore('.').takeIf { it.length <= 12 } ?: return null
    return whole.toLong() * 100 + plain.substringAfter('.', "").padEnd(2, '0').toLong()
}
