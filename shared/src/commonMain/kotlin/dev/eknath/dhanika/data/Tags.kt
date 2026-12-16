package dev.eknath.dhanika.data

/** The words of a note that start with #, without it. They are a part of the text, so there is nothing more to fill in, search or back up. */
fun tagsOf(note: String): List<String> = note.split(' ', '\n').mapNotNull(::tagIn).distinct()

/** A note without its tags. */
fun withoutTags(note: String): String = note.split(' ', '\n').filter { tagIn(it) == null }.joinToString(" ").trim()

private fun tagIn(word: String): String? = if (word.startsWith("#")) word.trim('#', ',', '.', ';', ':', '!', '?', '(', ')').lowercase().ifEmpty { null } else null
