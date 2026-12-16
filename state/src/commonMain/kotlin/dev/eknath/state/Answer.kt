package dev.eknath.state

import kotlinx.coroutines.CancellationException

/** Why something did not work, in terms a screen can act on. A server adds more cases later. */
public sealed interface Cause {
    public data object NotFound : Cause

    /** Not accepted, with a message key per field when one field is to blame. */
    public data class Refused(val fields: Map<String, String> = emptyMap()) : Cause
    public data object Unknown : Cause
}

public sealed interface Answer<out T> {
    public data class Success<out T>(val data: T) : Answer<T>
    public data class Failure(val cause: Cause) : Answer<Nothing>
}

/** Runs [block] and turns an exception into a failure. Cancelling is not a failure. */
public suspend fun <T> answerOf(block: suspend () -> T): Answer<T> = try {
    Answer.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Answer.Failure(Cause.Unknown)
}
