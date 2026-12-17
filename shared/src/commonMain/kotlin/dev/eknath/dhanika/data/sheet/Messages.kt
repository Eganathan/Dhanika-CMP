package dev.eknath.dhanika.data.sheet

import dev.eknath.dhanika.data.Account
import dev.eknath.dhanika.data.AccountType
import dev.eknath.dhanika.data.Category
import dev.eknath.dhanika.data.CategoryIcon
import dev.eknath.dhanika.data.Entry
import dev.eknath.dhanika.data.EntryKind
import dev.eknath.dhanika.data.Payout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

// What the app and the sheet's script say to each other, see sheet/DESIGN.md. The names are those in DhanikaSheetTabs.gs.

internal const val CATEGORY = "category"
internal const val ACCOUNT = "account"
internal const val ENTRY = "entry"
internal val ORDER = listOf(CATEGORY, ACCOUNT, ENTRY) // a transaction names the other two
internal const val PROTOCOL = 1

internal val sheetJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = true; coerceInputValues = true }

@Serializable
data class SheetChange(val tab: String, val id: String, val changed: Long, val deleted: Boolean = false, val data: JsonObject? = null)

@Serializable
data class SheetQuestion(val key: String, val device: String, val since: Long, val epoch: String?, val changes: List<SheetChange> = emptyList(), val v: Int = PROTOCOL)

/** "Is it still like this?" */
@Serializable
data class SheetLook(val key: String, val stamp: String, val look: Boolean = true, val v: Int = PROTOCOL)

@Serializable
data class SheetRecord(val tab: String, val id: String, val changed: Long, val deleted: Boolean = false, val into: String? = null, val data: JsonObject? = null)

@Serializable
data class SheetRefusal(val id: String, val why: String)

@Serializable
data class SheetMissing(val tab: String, val id: String)

@Serializable
data class SheetTotals(val categories: Int = 0, val accounts: Int = 0, val entries: Int = 0, val expense: Long = 0, val income: Long = 0, val transfer: Long = 0)

@Serializable
data class SheetAnswer(
    val ok: Boolean,
    val error: String? = null,
    val detail: String? = null,
    val same: Boolean = false,
    val epoch: String? = null,
    val again: Boolean = false,
    val rev: Long = 0,
    val more: Boolean = false,
    val records: List<SheetRecord> = emptyList(),
    val refused: List<SheetRefusal> = emptyList(),
    val missing: List<SheetMissing> = emptyList(),
    /** Rows that somebody has to look at in the sheet. */
    val checks: Int = 0,
    val totals: SheetTotals = SheetTotals(),
    val stamp: String? = null,
)

@Serializable
private data class SheetCategory(val name: String, val kind: EntryKind, val color: Long, val limitMinor: Long?, val icon: String?, val place: Int, val archived: Boolean)

@Serializable
private data class SheetAccount(
    val name: String, val type: AccountType, val purpose: String, val openingMinor: Long, val adjustMinor: Long, val inSafetyNet: Boolean, val inNetWorth: Boolean,
    val rateBasis: Int?, val payout: Payout?, val startDay: LocalDate?, val endDay: LocalDate?, val monthlyMinor: Long?, val archived: Boolean,
)

@Serializable
private data class SheetEntry(
    val day: LocalDate, val time: String?, val kind: EntryKind, val amountMinor: Long, val category: String?, val account: String, val to: String?, val note: String, val tags: List<String>,
)

internal fun Category.toSheet() = sheetJson.encodeToJsonElement(SheetCategory(name, kind, color, limitMinor, icon?.name, place, archived)).jsonObject
internal fun Account.toSheet() = sheetJson.encodeToJsonElement(
    SheetAccount(name, type, purpose, openingMinor, adjustMinor, inSafetyNet, inNetWorth, rateBasis, payout, startDay, endDay, monthlyMinor, archived),
).jsonObject
internal suspend fun Entry.toSheet(uid: suspend (String, Long) -> String) = sheetJson.encodeToJsonElement(
    SheetEntry(day, time?.let { "${"${it.hour}".padStart(2, '0')}:${"${it.minute}".padStart(2, '0')}" }, kind, amountMinor, categoryId?.let { uid(CATEGORY, it) }, uid(ACCOUNT, accountId), toAccountId?.let { uid(ACCOUNT, it) }, note, tags),
).jsonObject

internal fun JsonObject.toCategory(row: Long) = sheetJson.decodeFromJsonElement<SheetCategory>(this).run {
    Category(row, name, kind, color, limitMinor, archived, CategoryIcon.entries.find { it.name.equals(icon, ignoreCase = true) }, place) // somebody can type any icon
}
internal fun JsonObject.toAccount(row: Long) = sheetJson.decodeFromJsonElement<SheetAccount>(this).run {
    Account(row, name, type, purpose, openingMinor, adjustMinor, inSafetyNet, rateBasis, payout, startDay, endDay, monthlyMinor, archived, inNetWorth)
}
internal fun JsonObject.toEntry(row: Long, find: (String) -> Long) = sheetJson.decodeFromJsonElement<SheetEntry>(this).run {
    Entry(row, kind, amountMinor, category?.let(find), find(account), to?.let(find), day, note, time?.let(LocalTime::parse), tags)
}

/** The code that "Connect a device" shows in the sheet: where the script is, and the key to it. */
data class SheetCode(val address: String, val key: String) {
    companion object {
        private val shape = Regex("""dhanika:((?:a/)?macros/(?:[A-Za-z0-9.-]+/)?s/[A-Za-z0-9_-]+):([A-Za-z0-9_-]{16,})""")
        /** Null when it isn't one. Only ever an address at Google. */
        fun read(text: String): SheetCode? = shape.matchEntire(text.filterNot { it.isWhitespace() })?.destructured?.let { (path, key) -> SheetCode("https://script.google.com/$path/exec", key) }
    }
}
