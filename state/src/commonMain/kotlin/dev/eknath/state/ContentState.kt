package dev.eknath.state

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What a screen that shows data can be in. An error replaces the screen only when there is nothing to show. */
public sealed interface ContentState<out T> {
    public data object Loading : ContentState<Nothing>
    public data object Empty : ContentState<Nothing>
    public data class Error(val cause: Cause) : ContentState<Nothing>

    /** [refreshing] and [notice] are for data that also comes from a server. */
    public data class Content<out T>(
        public val data: T,
        public val refreshing: Boolean = false,
        public val notice: Cause? = null,
    ) : ContentState<T>
}

/** Follows local data: Loading until the first value, then Empty or Content. */
public fun <T> Flow<T>.asContent(isEmpty: (T) -> Boolean = { false }): Flow<ContentState<T>> =
    map<T, ContentState<T>> { if (isEmpty(it)) ContentState.Empty else ContentState.Content(it) }
        .catch { emit(ContentState.Error(Cause.Unknown)) }

public fun <T> Flow<ContentState<T>>.stateFor(scope: CoroutineScope): StateFlow<ContentState<T>> =
    stateIn(scope, SharingStarted.WhileSubscribed(5_000), ContentState.Loading)
