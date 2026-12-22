package dev.eknath.find

/** One way into a destination, such as one of several teams. [to] is whatever the app navigates with. */
public class Choice<out T>(public val label: String, public val to: T)

/**
 * A screen or an action people can look for. [title] and [keywords] come in the person's language, so the app
 * reads them from its localized strings.
 */
public class Destination<out T>(
    public val to: T,
    public val title: String,
    public val keywords: List<String> = emptyList(),
    public val choices: List<Choice<T>> = emptyList(),
)

/**
 * The destinations that answer [query], best first. Every word typed has to match a word of the title, a keyword
 * or a choice: its start, its inside, or with one letter wrong, missing or extra. An empty query gives everything.
 */
public fun <T> search(query: String, all: List<Destination<T>>): List<Destination<T>> {
    val typed = words(query)
    if (typed.isEmpty()) return all
    return all.mapNotNull { destination ->
        val title = words(destination.title)
        val other = (destination.keywords + destination.choices.map { it.label }).flatMap(::words)
        val scores = typed.map { word -> maxOf(score(word, title) * 2, score(word, other)) }
        if (scores.any { it == 0 }) null else destination to scores.sum()
    }.sortedByDescending { it.second }.map { it.first }
}

// Split on spaces and punctuation only: the marks of Tamil, Hindi or Bengali are not letters and must stay.
private val Between = Regex("[\\s,;:/()&.\\-]+")

private fun words(text: String) = text.lowercase().split(Between).filter { it.isNotEmpty() }

private fun score(word: String, among: List<String>): Int = when {
    among.any { it == word } -> 4
    among.any { it.startsWith(word) } -> 3
    word.length >= 3 && among.any { word in it } -> 2
    word.length >= 4 && among.any { candidate -> (-1..1).any { near(word, candidate.take(word.length + it)) } } -> 1
    else -> 0
}

/** Whether one letter changed, added or removed turns [a] into [b]. */
private fun near(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    val start = a.commonPrefixWith(b).length
    val end = a.substring(start).commonSuffixWith(b.substring(start)).length
    return maxOf(a.length, b.length) - start - end <= 1
}
