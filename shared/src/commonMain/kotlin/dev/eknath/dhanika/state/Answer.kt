package dev.eknath.dhanika.state

import kotlinx.coroutines.CancellationException

/** Why something did not work, in terms a screen can act on. A server adds more cases later. */
sealed interface Cause {
    data object NotFound : Cause

    /** Not accepted, with a message key per field when one field is to blame. */
    data class Refused(val fields: Map<String, String> = emptyMap()) : Cause
    data object Unknown : Cause
}

sealed interface Answer<out T> {
    data class Success<out T>(val data: T) : Answer<T>
    data class Failure(val cause: Cause) : Answer<Nothing>
}

/** Runs [block] and turns an exception into a failure. Cancelling is not a failure. */
suspend fun <T> answerOf(block: suspend () -> T): Answer<T> = try {
    Answer.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Answer.Failure(Cause.Unknown)
}
