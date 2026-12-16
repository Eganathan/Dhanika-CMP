package dev.eknath.dhanika

import dev.eknath.dhanika.state.Answer
import dev.eknath.dhanika.state.Cause
import dev.eknath.dhanika.state.ContentState
import dev.eknath.dhanika.state.FormHandler
import dev.eknath.dhanika.state.Submit
import dev.eknath.dhanika.state.asContent
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateTest {
    private enum class Field { Name, Note }

    private fun form() = FormHandler(mapOf(Field.Name to "", Field.Note to "")) { values ->
        if (values.getValue(Field.Name).isBlank()) mapOf(Field.Name to "needed") else emptyMap()
    }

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
        assertEquals("needed", form.state.value.shown(Field.Name))
        assertEquals(Submit.Idle, form.state.value.submit)
    }

    @Test fun aFailedSaveCanBeTriedAgain() = runTest {
        val form = form().apply { change(Field.Name, "Rent") }
        form.submit { Answer.Failure(Cause.Unknown) }
        assertEquals(Submit.Failed(Cause.Unknown), form.state.value.submit)
        form.submit { Answer.Success(Unit) }
        assertEquals(Submit.Done, form.state.value.submit)
    }
}
