package dev.eknath.dhanika

import dev.eknath.components.NumberMarks
import dev.eknath.components.typeAmount
import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.ui.accounts.AccountField
import dev.eknath.dhanika.ui.accounts.AccountForm
import dev.eknath.dhanika.ui.accounts.checkAccount
import dev.eknath.dhanika.ui.accounts.hasMonthly
import dev.eknath.dhanika.ui.accounts.hasRate
import dev.eknath.dhanika.ui.accounts.toAccount
import dev.eknath.dhanika.util.Currency
import dev.eknath.dhanika.util.editableMoney
import dev.eknath.dhanika.util.formatMoney
import dev.eknath.dhanika.util.parseBalance
import dev.eknath.dhanika.util.parseMoney
import dev.eknath.dhanika.util.shownNumber
import dev.eknath.dhanika.util.shownTenths
import dev.eknath.dhanika.util.typedMoney
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Dot = NumberMarks('.', ',')
private val Comma = NumberMarks(',', '.')
private val Spaced = NumberMarks(',', '\u00A0')
private val Swiss = NumberMarks('.', '’')
private val All = listOf(Dot, Comma, Spaced, Swiss)

/** Every amount here is a whole number of hundredths, whatever the currency and the region. */
private val Amounts = listOf(0L, 1, 5, 50, 100, 1_250, 99_999, 1_000_00, 1_250_50, 125_000_00, 1_234_567_05, 999_999_999_999_99)

class AmountMarksTest {
    @Test fun showsEachCurrencyWithTheRegionsMarks() {
        val minor = 1_234_567_05L
        fun shown(marks: NumberMarks) = Currency.entries.map { formatMoney(minor, it, marks) }
        assertEquals(
            listOf("₹12,34,567.05", "$1,234,567.05", "€1,234,567.05", "£1,234,567.05", "د.إ1,234,567.05", "S$1,234,567.05", "¥1,234,567.05", "CA$1,234,567.05", "A$1,234,567.05", "CHF 1,234,567.05", "¥1,234,567.05"),
            shown(Dot),
        )
        assertEquals("₹12.34.567,05", formatMoney(minor, Currency.INR, Comma))
        assertEquals("€1.234.567,05", formatMoney(minor, Currency.EUR, Comma))
        assertEquals("€1\u00A0234\u00A0567,05", formatMoney(minor, Currency.EUR, Spaced))
        assertEquals("CHF 1’234’567.05", formatMoney(minor, Currency.CHF, Swiss))
        assertEquals("-₹1,25,000", formatMoney(-125_000_00, Currency.INR, Dot))
        assertEquals("€0", formatMoney(0, Currency.EUR, Comma))
        assertEquals("€0,05", formatMoney(5, Currency.EUR, Comma))
        assertEquals("$999,999,999,999.99", formatMoney(999_999_999_999_99, Currency.USD, Dot))
        assertEquals("¥1,250", formatMoney(1_250_00, Currency.JPY, Dot))
        assertEquals("¥12,50", formatMoney(12_50, Currency.JPY, Comma)) // cents from before still show
    }

    @Test fun onlyTheYenTakesNoDecimals() = assertEquals(listOf(Currency.JPY), Currency.entries.filter { it.decimals != 2 }.also { assertEquals(0, Currency.JPY.decimals) })

    @Test fun showsAnAmountWhileItIsTypedOnThePad() {
        fun typed(keys: String, currency: Currency, marks: NumberMarks) =
            typedMoney(keys.fold("") { value, key -> typeAmount(value, key, currency.decimals) }, currency, marks)
        assertEquals("₹1,25,000", typed("125000", Currency.INR, Dot))
        assertEquals("€125.000,5", typed("125000.5", Currency.EUR, Comma))
        assertEquals("€1\u00A0250,", typed("1250.", Currency.EUR, Spaced))
        assertEquals("€0", typed("", Currency.EUR, Comma))
        assertEquals("€0,05", typed("0.05", Currency.EUR, Comma))
        assertEquals("¥125", typed("12.5", Currency.JPY, Dot))
    }

    @Test fun whatThePadMakesIsSavedAsTyped() {
        for (marks in All) listOf("1250.50" to 1_250_50L, "0.05" to 5L, "1250." to 1_250_00L, "999999999" to 999_999_999_00L, "0" to 0L)
            .forEach { (keys, minor) -> assertEquals(minor, parseMoney(keys.fold("") { value, key -> typeAmount(value, key) }, marks), keys) }
    }

    @Test fun savingThenOpeningAgainGivesTheSameAmount() {
        for (marks in All) for (minor in Amounts) {
            assertEquals(minor, parseMoney(editableMoney(minor), marks), "$minor $marks") // what a form is filled with
            for (currency in Currency.entries) { // and what is shown, copied back in
                val shown = formatMoney(minor, currency, marks).removePrefix(currency.symbol)
                assertEquals(minor, parseMoney(shown, marks), "$shown $currency $marks")
            }
            assertEquals(-minor, parseBalance(editableMoney(-minor), marks))
        }
    }

    @Test fun anAccountOpenedAndSavedAgainKeepsItsAmounts() {
        for (minor in Amounts) for (type in listOf(AccountType.Bank, AccountType.Loan, AccountType.RecurringDeposit)) {
            val owed = type == AccountType.Loan
            val before = Account(
                name = "A", type = type, openingMinor = if (owed) -minor else minor, rateBasis = 750.takeIf { type.hasRate },
                monthlyMinor = minor.takeIf { type.hasMonthly && it > 0 },
            )
            val form = AccountForm(before).state.value
            val after = AccountField.entries.associateWith { form[it] }.toAccount(before)
            assertEquals(listOf(before.openingMinor, before.rateBasis, before.monthlyMinor), listOf(after.openingMinor, after.rateBasis, after.monthlyMinor), "$minor $type")
        }
    }

    @Test fun aNewAccountStartsEmptyAndSavesZero() {
        val form = AccountForm().state.value
        val values = AccountField.entries.associateWith { form[it] } + (AccountField.Name to "New")
        assertEquals("", values[AccountField.Amount]) // no "0" to delete first
        assertEquals("", AccountForm(Account(name = "Cash")).state.value[AccountField.Amount])
        assertTrue(checkAccount(values).isEmpty())
        assertEquals(0, values.toAccount(null).openingMinor)
        assertEquals(setOf(AccountField.Amount), checkAccount(values + (AccountField.Amount to "-")).keys)
    }

    @Test fun readsWhatAPersonOfAnyRegionWrites() {
        for (marks in All) {
            assertEquals(12_50, parseMoney("12,50", marks))
            assertEquals(12_50, parseMoney("12.50", marks))
            assertEquals(7_50, parseMoney("7,5", marks))
            assertEquals(1_250_50, parseMoney("1,250.50", marks))
            assertEquals(1_250_50, parseMoney("1.250,50", marks))
            assertEquals(1_250_50, parseMoney("1 250,50", marks))
            assertEquals(1_25_000_00, parseMoney("1,25,000", marks))
            assertEquals(-1_250_50, parseBalance("-1.250,50", marks))
            listOf("", "-5", "1.2345", "12 50", "1,2,3", "999999999999999").forEach { assertNull(parseMoney(it, marks), "$it $marks") }
        }
    }

    @Test fun theRegionDecidesWhatCouldMeanTwoThings() {
        assertEquals(1_250_00, parseMoney("1,250", Dot))
        assertEquals(1_250_50, parseMoney("1,250.5", Dot))
        assertNull(parseMoney("1.250", Dot))
        assertEquals(1_250_00, parseMoney("1.250", Comma))
        assertNull(parseMoney("1,250", Comma))
    }

    @Test fun anInterestRateKeepsItsDecimals() {
        val loan = AccountField.entries.associateWith { "" } + (AccountField.Type to "Loan") + (AccountField.Name to "Home") +
            (AccountField.Amount to "1250") + (AccountField.Payout to "AtEnd") + (AccountField.Start to "2026-01-01") + (AccountField.Rate to "7,5")
        assertTrue(checkAccount(loan).isEmpty()) // "7,5" was once read as 75
        assertEquals(750, loan.toAccount(null).rateBasis)
    }

    @Test fun otherNumbersUseTheDecimalMarkToo() {
        assertEquals("7,50", shownNumber(750, Comma))
        assertEquals("7.50", shownNumber(750, Dot))
        assertEquals("12", shownNumber(1200, Comma))
        assertEquals(listOf("0", "6,5", "10", "100"), listOf(0, 65, 100, 1000).map { shownTenths(it, Comma) })
    }
}
