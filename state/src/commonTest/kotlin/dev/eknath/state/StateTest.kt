package dev.eknath.state

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StateTest {
    private enum class Field { Name, Note }

    private fun form() = FormHandler(
        mapOf(Field.Name to "", Field.Note to ""),
        check = { values -> Field.entries.filter { values.getValue(it).isBlank() }.associateWith { "needed" } },
        make = { values -> values.getValue(Field.Name) },
    )

    @Test fun contentOrEmptyOrError() = runTest {
        val seen = flowOf(emptyList(), listOf(1)).asContent { it.isEmpty() }.toList()
        assertEquals(listOf(ContentState.Empty, ContentState.Content(listOf(1))), seen)
        assertEquals(listOf<ContentState<Int>>(ContentState.Error(Cause.Unknown)), flow<Int> { error("disk") }.asContent().toList())
    }

    @Test fun anErrorWaitsUntilTheFieldIsLeft() {
        val form = form()
        assertNull(form.state.value.shown(Field.Name))
        form.leave(Field.Name)
        assertEquals("needed", form.state.value.shown(Field.Name))
        form.change(Field.Name, "Rent")
        assertNull(form.state.value.shown(Field.Name))
        assertTrue(form.state.value.changed)
    }

    @Test fun anUnreadyFormIsNotSent() = runTest {
        val form = form()
        form.submit { error("must not be called") }
        assertEquals("needed", form.state.value.shown(Field.Note))
        assertEquals(Submit.Idle, form.state.value.submit)
        assertEquals(Field.Name, form.state.value.focusOn) // the first problem, asked for once
        form.focusHandled()
        form.change(Field.Name, "Rent")
        assertNull(form.state.value.focusOn)
    }

    @Test fun aFailedSaveCanBeTriedAgain() = runTest {
        val form = form().apply { change(mapOf(Field.Name to "Rent", Field.Note to "May")) }
        form.submit { Answer.Failure(Cause.Unknown) }
        assertEquals(Submit.Failed(Cause.Unknown), form.state.value.submit)
        assertEquals("Rent", form.state.value[Field.Name]) // nothing typed is lost
        var saved = ""
        form.submit { saved = it; Answer.Success(Unit) }
        assertEquals("Rent" to Submit.Done, saved to form.state.value.submit)
        form.submit { error("must not be saved twice") }
    }

    @Test fun aCancelledSaveCanBeTriedAgain() = runTest {
        val form = form().apply { change(mapOf(Field.Name to "Rent", Field.Note to "May")) }
        val save = launch { form.submit { awaitCancellation() } }
        runCurrent()
        assertEquals(Submit.Sending, form.state.value.submit)
        save.cancelAndJoin()
        assertEquals(Submit.Idle, form.state.value.submit)
    }
}
