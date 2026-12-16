package dev.eknath.dhanika.util

import kotlin.math.abs

/**
 * Money is kept as whole paise (Long), so sums are always exact.
 * Only these two functions turn it into text and back.
 */
fun formatMoney(minor: Long): String {
    val sign = if (minor < 0) "-" else ""
    val rupees = groupIndian((abs(minor) / 100).toString())
    val paise = abs(minor) % 100
    val fraction = if (paise == 0L) "" else "." + paise.toString().padStart(2, '0')
    return "$sign₹$rupees$fraction"
}

/** Reads "1,250.5" as 125050. Null when the text is not a plain amount with at most two decimals. */
fun parseMoney(text: String): Long? {
    val match = Regex("""(\d{1,12})(?:\.(\d{1,2}))?""").matchEntire(text.trim().replace(",", "")) ?: return null
    val (rupees, paise) = match.destructured
    return rupees.toLong() * 100 + (paise.padEnd(2, '0').toLongOrNull() ?: 0)
}

/** 1234567 becomes 12,34,567. */
private fun groupIndian(digits: String): String {
    if (digits.length <= 3) return digits
    val head = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "$head,${digits.takeLast(3)}"
}
