package dev.eknath.widgetkit

import dev.eknath.widgetkit.WidgetLayout.Placed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WidgetKitTest {
    private val total = MutableStateFlow(10)
    private val problems = mutableListOf<String>()

    private val kit = widgetKit {
        onProblem = { name, _ -> problems += name }
        component("total", source = { total }) { text("$it", TextStyle.Title) }
        component("add") { button("Add", action = "add") }
        component("fails_later", source = { flow<Int> { error("no data") } }) { text("$it") }
        component("fails_at_once", source = { error("no source") }) { _: Int -> text("never") }
        component("bad_content") { error("bug") }
        component("labelled", source = { settings -> MutableStateFlow(settings["label"] ?: "none") }) { text(it) }
    }

    private fun layout(vararg names: String) = WidgetLayout(names.map { Placed(it) })

    @Test fun drawsInTheOrderOfTheLayout() = runTest {
        assertEquals(
            Node.Column(listOf(Node.Button("Add", "add"), Node.Text("10", TextStyle.Title))),
            kit.observe(layout("add", "total")).first()
        )
    }

    @Test fun drawsAgainWhenDataChanges() = runTest {
        val seen = mutableListOf<Node.Column>()
        val job = launch { kit.observe(layout("total")).take(2).toList(seen) }
        runCurrent()
        total.value = 25
        job.join()
        assertEquals(listOf("10", "25"), seen.map { (it.children.single() as Node.Text).text })
    }

    @Test fun oneBrokenComponentDoesNotBreakTheWidget() = runTest {
        val broken = listOf("not_there", "fails_later", "fails_at_once", "bad_content")
        val drawn = kit.observe(layout(*broken.toTypedArray(), "add")).first()
        assertEquals(listOf<Node>(Node.Button("Add", "add")), drawn.children)
        assertEquals(broken.toSet(), problems.toSet())
    }

    @Test fun anEmptyLayoutIsFine() = runTest {
        assertEquals(Node.Column(emptyList()), kit.observe(layout()).first())
    }

    @Test fun settingsReachTheSource() = runTest {
        val layout = WidgetLayout.fromJson(
            """{"version":1,"later":true,"components":[{"name":"labelled","settings":{"label":"Hi"}}]}"""
        )
        assertEquals(listOf<Node>(Node.Text("Hi")), kit.observe(layout).first().children)
        assertEquals(layout, WidgetLayout.fromJson(layout.toJson()))
    }

    @Test fun textThatIsNotALayoutIsRefused() {
        listOf("", "[]", "{}", "hello").forEach {
            assertFailsWith<IllegalArgumentException>(it) { WidgetLayout.fromJson(it) }
        }
    }

    @Test fun twoComponentsCannotShareAName() {
        assertFailsWith<IllegalArgumentException> {
            widgetKit { component("a") {}; component("a") {} }
        }
    }

    @Test fun onlyWhatFitsIsAddedAndDrawn() = runTest {
        val small = widgetKit {
            maxHeight = 100
            component("a", height = 60) { text("a") }
            component("b", height = 40) { text("b") }
            component("c", height = 40) { text("c") }
        }
        val full = layout("a", "b")
        assertEquals(AddCheck.Fits, small.check(layout("a"), Placed("b")))
        assertEquals(AddCheck.NoRoom, small.check(full, Placed("c")))
        assertEquals(AddCheck.AlreadyThere, small.check(full, Placed("a")))
        assertEquals(AddCheck.Unknown, small.check(full, Placed("x")))
        assertEquals(listOf<Node>(Node.Text("a"), Node.Text("b")), small.observe(layout("a", "a", "b", "c")).first().children)
        assertEquals(listOf<Node>(Node.Text("a")), small.observe(full, height = 70).first().children) // a smaller widget
    }

    /** The Swift renderer depends on these names. */
    @Test fun snapshotsHaveStableNames() = runTest {
        val json = kit.snapshots(layout("total", "add")).first()
        assertContains(
            json,
            """"content":{"type":"column","children":[{"type":"text","text":"10","style":"title"},{"type":"button","text":"Add","action":"add"}]}"""
        )
        assertContains(json, """"background":{"light":4294967295,"dark":""")
        assertContains(json, """"version":1""")
    }
}
