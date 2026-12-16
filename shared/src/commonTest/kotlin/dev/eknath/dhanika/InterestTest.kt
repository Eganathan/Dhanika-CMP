package dev.eknath.dhanika

import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountBalance
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.LoanPlan
import dev.eknath.dhanika.data.Payout
import dev.eknath.dhanika.data.depositPlan
import dev.eknath.dhanika.data.loanPlan
import dev.eknath.dhanika.data.worth
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class InterestTest {
    private val start = LocalDate(2026, 1, 1)
    private val today = LocalDate(2026, 3, 15)

    private fun deposit(payout: Payout) = AccountBalance(
        Account(name = "FD", type = AccountType.FixedDeposit, rateBasis = 800, payout = payout, startDay = start, endDay = LocalDate(2027, 1, 1)),
        100_000_00,
    )

    @Test fun interestKeptToTheEndIsCompounded() =
        assertEquals(8243_22, depositPlan(deposit(Payout.AtEnd), today)?.interestMinor) // 1.02^4

    @Test fun interestPaidAlongTheWay() {
        val twoMonths = depositPlan(deposit(Payout.EveryTwoMonths), today)!!
        assertEquals(8000_00, twoMonths.interestMinor)
        assertEquals(1333_33, twoMonths.eachPayoutMinor)
        assertEquals(LocalDate(2026, 5, 1), twoMonths.nextPayout)
        assertEquals(21_92, depositPlan(deposit(Payout.Daily), today)?.eachPayoutMinor)
    }

    @Test fun aRecurringDepositCountsEachPayment() {
        val account = deposit(Payout.AtEnd).account.copy(type = AccountType.RecurringDeposit, monthlyMinor = 1000_00)
        val plan = depositPlan(AccountBalance(account, 0), today)!!
        assertEquals(12000_00, plan.paidInMinor)
        assertEquals(true, plan.interestMinor in 520_00..535_00)
    }

    @Test fun aLoanEndsOrSaysItDoesNot() {
        fun loan(monthly: Long, rate: Int) =
            loanPlan(AccountBalance(Account(name = "Loan", type = AccountType.Loan, rateBasis = rate, monthlyMinor = monthly), -100_000_00))
        assertEquals(LoanPlan(10, 0), loan(10_000_00, 0))
        assertEquals(12, loan(8884_88, 1200)?.payments)
        assertEquals(null, loan(900_00, 1200)?.payments)
    }

    @Test fun worthSplitsOwnedAndOwed() {
        val all = listOf(
            AccountBalance(Account(name = "Bank", type = AccountType.Bank, inSafetyNet = true), 90_000_00),
            AccountBalance(Account(name = "Fund", type = AccountType.Investment, adjustMinor = 5_000_00), 20_000_00),
            AccountBalance(Account(name = "Card", type = AccountType.Card), -15_000_00),
        )
        val worth = worth(all, usualMonthMinor = 30_000_00)
        assertEquals(100_000_00, worth.netMinor)
        assertEquals(15_000_00, worth.owedMinor)
        assertEquals(3.0, worth.safetyMonths)
    }
}
