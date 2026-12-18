package dev.eknath.dhanika.data.sheet

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

enum class SheetProblem { Offline, WrongKey, NotOpen, NotSetUp, OldScript, OldApp, Busy, Failed }

class SheetException(val problem: SheetProblem, message: String? = null) : Exception(message ?: problem.name)

data class SheetStatus(
    val link: SheetLink? = null,
    val waiting: Int = 0,
    val running: Boolean = false,
    val problem: SheetProblem? = null,
    /** Changes the sheet can't take. They stay here. */
    val refused: Int = 0,
    /** Rows with something wrong in the sheet's "Check" column. */
    val checks: Int = 0,
    /** Rows that disappeared from the sheet. Somebody has to say whether they go here too. */
    val missing: List<String> = emptyList(),
) {
    val inStep: Boolean get() = link?.stamp != null && waiting == 0
}

/**
 * The only one that talks to the sheet. Screens read and save through [dev.eknath.dhanika.data.Ledger] and never wait for this:
 * the database marks what changed, and this sends it. What fails stays marked and goes out next time.
 * [post] sends a text to an address and gives the answer, or throws when there is no connection.
 */
class SheetSync(
    private val dao: SyncDao,
    private val scope: CoroutineScope,
    private val device: String,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val post: suspend (address: String, body: String) -> String,
) {
    private val found = MutableStateFlow(SheetStatus())
    val status: Flow<SheetStatus> = combine(dao.linkFlow(), dao.waitingFlow(), found) { link, waiting, found -> found.copy(link = link, waiting = waiting.count) }.distinctUntilChanged()

    private val one = Mutex()
    private var started = 0

    /** Sends what changed once nobody changed anything for a few seconds, so ten quick transactions are one sync. */
    @OptIn(FlowPreview::class)
    fun follow() = scope.launch {
        dao.waitingFlow().distinctUntilChanged().debounce(5.seconds).collect { if (it.count > 0 && dao.link()?.auto == true) sync() }
    }

    /** For when the app opens or comes back. */
    fun comeBack() { scope.launch { if (dao.link()?.auto == true) look() } }

    fun leave() { scope.launch { if (dao.link()?.auto == true && dao.waiting().isNotEmpty()) sync() } }

    /** How many transactions are in the sheet of [code]. Changes nothing here. */
    suspend fun peek(code: SheetCode): Int = ask(code.address, sheetJson.encodeToString(SheetQuestion(code.key, device, 0, null))).totals.entries
    suspend fun entriesHere(): Int = dao.entryCount()

    suspend fun connect(code: SheetCode) {
        one.withLock { dao.connect(SheetLink(code.address, code.key, device)); found.value = SheetStatus() }
        scope.launch { sync() }
    }
    suspend fun disconnect() = one.withLock { dao.disconnect(); found.value = SheetStatus() }
    suspend fun setAuto(on: Boolean) = dao.setAuto(on)

    suspend fun settleMissing(deletes: Boolean) {
        dao.settle(found.value.missing, deletes, now())
        found.update { it.copy(missing = emptyList()) }
        sync()
    }

    /** Only asks whether the sheet is still the same, if it was and nothing changed here. Once a day it looks at everything anyway. */
    suspend fun look() {
        val link = dao.link() ?: return
        val stamp = link.stamp
        if (stamp == null || dao.waiting().isNotEmpty() || now() - link.syncedAt !in 0..1.days.inWholeMilliseconds) return sync()
        // Nothing waits here, and the sheet was asked a moment ago: don't ask again. Sync now always asks.
        if (now() - maxOf(link.syncedAt, lookedAt) in 0 until FRESH.inWholeMilliseconds) return
        val same = one.withLock { running { ask(link.address, sheetJson.encodeToString(SheetLook(link.key, stamp))).same } }
        if (same != null) lookedAt = now()
        if (same == false) sync()
    }

    /** When the sheet last said that nothing changed there, in this run of the app. */
    private var lookedAt = 0L

    /** One at a time. Who asks while one runs gets the next one, together with everybody else who waits. */
    suspend fun sync() {
        val before = started
        one.withLock {
            if (started > before + 1) return
            started++
            running { exchange() }
        }
    }

    /** Null when it didn't work. [found] says why. */
    private suspend fun <T> running(block: suspend () -> T): T? {
        found.update { it.copy(running = true) }
        return try {
            block().also { found.update { it.copy(problem = null) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            found.update { it.copy(problem = (e as? SheetException)?.problem ?: SheetProblem.Failed) }
            null
        } finally {
            found.update { it.copy(running = false) }
        }
    }

    private suspend fun exchange() {
        val refused = mutableSetOf<String>()
        var compared = false
        repeat(1000) {
            val link = dao.link() ?: return
            val sent = dao.changes(refused, MOST)
            val answer = whole(link, sent)
            dao.take(answer, sent, now())
            refused += answer.refused.map { it.id }
            val (left, totals) = dao.state(refused)
            if (left > 0) return@repeat
            val same = totals == answer.totals
            if (!same && refused.isEmpty() && !compared) { // nothing is on its way and the numbers differ: something was missed
                compared = true
                dao.link()?.let { dao.save(it.copy(since = 0)) }
                return@repeat
            }
            val inStep = same && refused.isEmpty() && answer.missing.isEmpty()
            dao.link()?.let { dao.save(it.copy(stamp = answer.stamp.takeIf { inStep }, syncedAt = now())) }
            found.update { it.copy(refused = refused.size, checks = answer.checks, missing = answer.missing.map { row -> row.id }) }
            if (!same && refused.isEmpty() && answer.missing.isEmpty()) throw SheetException(SheetProblem.Failed, "The totals differ")
            return
        }
        throw SheetException(SheetProblem.Busy)
    }

    /** A long answer comes in parts. They are put together first, as a transaction can come before the category it names. */
    private suspend fun whole(link: SheetLink, sent: List<SheetChange>): SheetAnswer {
        val first = question(link, sent)
        val records = first.records.associateByTo(LinkedHashMap()) { it.id }
        var last = first
        while (last.more) {
            last = question(link.copy(since = last.rev, epoch = last.epoch), emptyList())
            if (last.again) throw SheetException(SheetProblem.Busy) // it went back to an older version just now
            last.records.forEach { records[it.id] = it }
        }
        return last.copy(records = records.values.toList(), refused = first.refused, again = first.again)
    }

    private suspend fun question(link: SheetLink, changes: List<SheetChange>) = ask(link.address, sheetJson.encodeToString(SheetQuestion(link.key, link.device, link.since, link.epoch, changes)))

    private suspend fun ask(address: String, body: String): SheetAnswer {
        val text = try { post(address, body) } catch (e: CancellationException) { throw e } catch (e: SheetException) { throw e } catch (e: Exception) { throw SheetException(SheetProblem.Offline, e.message) }
        val answer = try { sheetJson.decodeFromString<SheetAnswer>(text) } catch (_: IllegalArgumentException) { throw SheetException(SheetProblem.NotOpen) } // a page of Google's, such as one to sign in
        if (answer.ok) return answer
        throw SheetException(
            when (answer.error) {
                "wrong-key" -> SheetProblem.WrongKey
                "old-script" -> SheetProblem.OldScript
                "old-app" -> SheetProblem.OldApp
                "busy" -> SheetProblem.Busy
                "not-set-up", "no-tab", "no-column" -> SheetProblem.NotSetUp
                else -> SheetProblem.Failed
            },
            answer.detail,
        )
    }

    private companion object { const val MOST = 500 }
}

/** How long a look at the sheet counts as fresh, when nothing waits here to be sent. */
internal val FRESH = 15.minutes
