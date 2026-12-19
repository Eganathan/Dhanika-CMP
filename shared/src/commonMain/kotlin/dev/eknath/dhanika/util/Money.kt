package dev.eknath.dhanika.util

import kotlin.math.abs

enum class Currency(val symbol: String, internal val indianGroups: Boolean = false) {
    INR("₹", indianGroups = true),
    USD("$"),
    EUR("€"),
    GBP("£"),
    AED("د.إ"),
    SGD("S$"),
    JPY("¥"),
    CAD("CA$"),
    AUD("A$"),
    CHF("CHF "),
    CNY("¥"),
}

/**
 * Money is kept as whole minor units such as paise (Long), so sums are always exact.
 * Only these functions turn it into text and back.
 */
fun formatMoney(minor: Long, currency: Currency): String {
    val sign = if (minor < 0) "-" else ""
    val whole = (abs(minor) / 100).toString()
    val cents = abs(minor) % 100
    val fraction = if (cents == 0L) "" else "." + cents.toString().padStart(2, '0')
    return sign + currency.symbol + grouped(whole, if (currency.indianGroups) 2 else 3) + fraction
}

/** The plain form for an input field: "1250.50". */
fun editableMoney(minor: Long): String {
    val cents = abs(minor) % 100
    val sign = if (minor < 0) "-" else ""
    return sign + (abs(minor) / 100) + if (cents == 0L) "" else "." + cents.toString().padStart(2, '0')
}

/** An amount while it is being typed, "1250." as "1,250.". */
fun typedMoney(text: String, currency: Currency): String {
    val plain = text.replace(",", "")
    val whole = plain.substringBefore('.').ifEmpty { "0" }
    return currency.symbol + grouped(whole, if (currency.indianGroups) 2 else 3) + plain.drop(plain.substringBefore('.').length)
}

/** Like [parseMoney], and reads a leading minus: an account can start below zero. */
fun parseBalance(text: String): Long? =
    if (text.trim().startsWith("-")) parseMoney(text.trim().drop(1))?.let { -it } else parseMoney(text)

/** Reads "1,250.5" as 125050. Null when the text is not a plain amount with at most two decimals. */
fun parseMoney(text: String): Long? {
    val match = Regex("""(\d{1,12})(?:\.(\d{0,2}))?""").matchEntire(text.trim().replace(",", "")) ?: return null
    val [whole, cents] = match.destructured
    return whole.toLong() * 100 + (cents.padEnd(2, '0').toLongOrNull() ?: 0)
}

/** 1234567 becomes 12,34,567 with groups of two, or 1,234,567 with groups of three. */
private fun grouped(digits: String, size: Int): String {
    if (digits.length <= 3) return digits
    val head = digits.dropLast(3).reversed().chunked(size).joinToString(",").reversed()
    return "$head,${digits.takeLast(3)}"
}
