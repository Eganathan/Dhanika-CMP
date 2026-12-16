package dev.eknath.dhanika.data

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

// Estimates to plan with. A bank rounds and counts days its own way, so its numbers differ a little.

/** What a deposit brings until it ends. [eachPayoutMinor] and [nextPayout] are for interest paid along the way. */
data class DepositPlan(val paidInMinor: Long, val interestMinor: Long, val eachPayoutMinor: Long? = null, val nextPayout: LocalDate? = null)

/** Null until the rate and both days are known. Interest kept to the end is compounded every quarter, as banks in India do. */
fun depositPlan(balance: AccountBalance, today: LocalDate): DepositPlan? {
    val account = balance.account
    val start = account.startDay ?: return null
    val end = account.endDay?.takeIf { it > start } ?: return null
    val rate = (account.rateBasis ?: return null) / 10_000.0
    fun growth(years: Double) = (1 + rate / 4).pow(4 * years)

    if (account.type == AccountType.RecurringDeposit) {
        val monthly = account.monthlyMinor ?: return null
        val months = start.monthsUntil(end)
        val paid = monthly * months
        return DepositPlan(paid, (1..months).sumOf { monthly * growth(it / 12.0) }.roundToLong() - paid)
    }
    val amount = balance.paidInMinor
    val years = start.daysUntil(end) / 365.0
    val payout = account.payout ?: Payout.AtEnd
    if (payout == Payout.AtEnd) return DepositPlan(amount, (amount * growth(years)).roundToLong() - amount)
    val each = if (payout == Payout.Daily) amount * rate / 365 else amount * rate * payout.months / 12
    return DepositPlan(amount, (amount * rate * years).roundToLong(), each.roundToLong(), nextPayout(start, end, payout, today))
}

private fun nextPayout(start: LocalDate, end: LocalDate, payout: Payout, today: LocalDate): LocalDate? {
    if (today >= end) return null
    if (payout == Payout.Daily) return maxOf(today, start).plus(1, DateTimeUnit.DAY)
    val passed = if (today < start) 0 else start.monthsUntil(today) / payout.months
    return minOf(end, start.plus((passed + 1) * payout.months, DateTimeUnit.MONTH))
}

/** [payments] is null when the monthly payment doesn't even cover the interest. */
data class LoanPlan(val payments: Int?, val interestMinor: Long)

fun loanPlan(balance: AccountBalance): LoanPlan? {
    val owed = -balance.balanceMinor
    val monthly = balance.account.monthlyMinor?.takeIf { it > 0 } ?: return null
    if (owed <= 0) return null
    val rate = (balance.account.rateBasis ?: 0) / 10_000.0 / 12
    if (rate == 0.0) return LoanPlan(ceil(owed.toDouble() / monthly).toInt(), 0)
    if (monthly <= owed * rate) return LoanPlan(null, 0)
    val payments = -ln(1 - owed * rate / monthly) / ln(1 + rate)
    return LoanPlan(ceil(payments).toInt(), (payments * monthly).roundToLong() - owed)
}

/** Everything owned and owed. [safetyMonths] is how long the safety net lasts, null before a usual month is known. */
data class Worth(val ownedMinor: Long, val owedMinor: Long, val safetyMinor: Long, val usualMonthMinor: Long?) {
    val netMinor: Long get() = ownedMinor - owedMinor
    val safetyMonths: Double? get() = usualMonthMinor?.takeIf { it > 0 }?.let { safetyMinor.coerceAtLeast(0).toDouble() / it }
}

fun worth(accounts: List<AccountBalance>, usualMonthMinor: Long?) = Worth(
    ownedMinor = accounts.filter { it.account.inNetWorth }.sumOf { it.balanceMinor.coerceAtLeast(0) },
    owedMinor = accounts.filter { it.account.inNetWorth }.sumOf { (-it.balanceMinor).coerceAtLeast(0) },
    safetyMinor = accounts.filter { it.account.inSafetyNet }.sumOf { it.balanceMinor },
    usualMonthMinor = usualMonthMinor,
)
