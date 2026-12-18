package dev.eknath.dhanika.data

import dev.eknath.dhanika.util.Period
import dev.eknath.widgetkit.WidgetLayout
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val APP = "dhanika"
private const val FORMAT = 1 // goes up when an older app would read a file wrongly. A new field with a default doesn't need that.

/** Everything someone put into Dhanika, as one readable file. Where widgets are placed belongs to the device and stays out. */
@Serializable
data class Backup(
    val categories: List<Category>,
    val accounts: List<Account>,
    val entries: List<Entry>,
    val repeats: List<Repeat> = emptyList(),
    val preferences: Preferences = Preferences(),
    val designs: List<SavedDesign> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    /** The names of the rows on every device. Without them a restored phone would look like a new one, and send everything a second time. */
    val names: List<RowName> = emptyList(),
    val app: String = APP,
    val format: Int = FORMAT,
) {
    fun toJson(): String = json.encodeToString(this)

    /** The database would refuse a wrong reference too, but only after the question to replace everything. */
    private fun isWhole(): Boolean {
        val categoryIds = categories.map { it.id }.toSet()
        val accountIds = accounts.map { it.id }.toSet()
        fun fits(kind: EntryKind, amount: Long, category: Long?, account: Long, to: Long?) = amount >= 0 && account in accountIds &&
            if (kind == EntryKind.Transfer) to in accountIds && to != account && category == null else category in categoryIds && to == null
        return accounts.isNotEmpty() && preferences.monthStart in Period.Starts && categories.isNotEmpty() &&
            listOf(categories.map { it.id }, accounts.map { it.id }, entries.map { it.id }, repeats.map { it.id }, budgets.map { it.id }).all { ids -> ids.all { it > 0 } && ids.toSet().size == ids.size } &&
            entries.all { fits(it.kind, it.amountMinor, it.categoryId, it.accountId, it.toAccountId) } &&
            repeats.all { it.monthDay in 1..31 && fits(it.kind, it.amountMinor, it.categoryId, it.accountId, it.toAccountId) } &&
            (budgets.isEmpty() || budgets.count { it.inUse } == 1) &&
            names.map { it.uid }.toSet().size == names.size && names.map { it.tab to it.row }.toSet().size == names.size && names.all { it.uid.isNotBlank() && it.tab in markedTables } &&
            designs.all { runCatching { WidgetLayout.fromJson(it.layout) }.isSuccess }
    }

    sealed interface Reading {
        data class Good(val backup: Backup) : Reading
        data object NotABackup : Reading
        /** Made by a later version of the app. */
        data object TooNew : Reading
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

        @Serializable private data class Head(val app: String = "", val format: Int = 0)

        fun read(text: String): Reading = try {
            val head = json.decodeFromString<Head>(text)
            if (head.app != APP) Reading.NotABackup
            else if (head.format > FORMAT) Reading.TooNew
            else json.decodeFromString<Backup>(text).let { if (it.isWhole()) Reading.Good(it.copy(preferences = it.preferences.copy(id = 1, welcomed = true))) else Reading.NotABackup }
        } catch (e: SerializationException) {
            Reading.NotABackup
        } catch (e: IllegalArgumentException) { // a day or a number that can't be
            Reading.NotABackup
        }
    }
}
