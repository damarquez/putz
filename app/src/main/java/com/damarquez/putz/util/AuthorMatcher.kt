package com.damarquez.putz.util

import java.text.Normalizer

/** How well an author typed on a send-to-Calibre sheet matches the library's author list. */
enum class AuthorMatchLevel {
    /** Calibre will file the book under an author it already has. */
    EXACT,
    /** Not the same record, but close enough that it's probably a variant of an existing author. */
    CLOSE,
    /** Calibre will create a new author. */
    NONE,
}

/**
 * The library's author names, indexed for [match]. Built once per batch sheet from metadata.db's
 * `authors` table (see CalibreRepository.loadAuthorNames).
 *
 * Scoring lives in [score]: 1.0 = the same author record, anything at or above
 * [CLOSE_THRESHOLD] = close, below = no match. To add real approximate matching (edit distance,
 * initials, word order...), change [score] and [candidates] — [match] and the UI only read the
 * resulting level. Note [match] runs once per distinct author per sheet (memoized) off the main
 * thread, so a scan over every library name per lookup is affordable.
 */
class AuthorIndex(libraryAuthors: Collection<String>) {
    private val byExactKey: Map<String, String> = libraryAuthors.associateBy { exactKey(it) }
    private val byLooseKey: Map<String, String> = libraryAuthors.associateBy { looseKey(it) }
    private val memo = HashMap<String, AuthorMatch>()

    val size: Int get() = byExactKey.size

    /**
     * Matches one author field. A field holding several authors ("A, B" or "A & B" — the daemon
     * turns commas into calibre's "&", see _format_authors_for_calibredb) is matched per author
     * and reported at the WORST level among them, since any one new author still means a new
     * author record. That also makes a one-comma "King, Stephen" read as two unknown authors —
     * which is exactly how the daemon would file it.
     */
    fun match(authorField: String): AuthorMatch? = synchronized(memo) {
        memo.getOrPut(authorField) { computeMatch(authorField) ?: return null }
    }

    /** [match]'s memoized result, or null if it hasn't run for [authorField] yet — lets the UI
     *  paint a row that scrolls back into view without waiting on a background recompute. */
    fun peek(authorField: String): AuthorMatch? = synchronized(memo) { memo[authorField] }

    private fun computeMatch(authorField: String): AuthorMatch? {
        val parts = splitAuthors(authorField)
        if (parts.isEmpty()) return null
        return parts.map { matchOne(it) }.minByOrNull { it.score }
    }

    private fun matchOne(author: String): AuthorMatch {
        var best = AuthorMatch(author, null, 0.0)
        for (candidate in candidates(author)) {
            val s = score(author, candidate)
            if (s > best.score) best = AuthorMatch(author, candidate, s)
            if (s >= 1.0) break
        }
        return best
    }

    /** Library names worth scoring against [author]. Today only the hash hits; a fuzzy [score]
     *  would return every name here (or a pre-filtered subset, e.g. by length). */
    private fun candidates(author: String): List<String> =
        listOfNotNull(byExactKey[exactKey(author)], byLooseKey[looseKey(author)]).distinct()

    companion object {
        /** Scores at or above this (and below 1.0) are [AuthorMatchLevel.CLOSE]. */
        const val CLOSE_THRESHOLD = 0.9

        /**
         * 0.0..1.0 similarity between a typed author and one library author.
         *  - 1.0: same name ignoring case and extra whitespace — what calibre treats as the same
         *    author record.
         *  - 0.95: same once accents and punctuation are also ignored ("Garcia Marquez" vs
         *    "García Márquez", "J R R Tolkien" vs "J.R.R. Tolkien") — calibre would create a new
         *    author, but it's almost certainly a variant of the existing one.
         *  - 0.0: anything else (for now).
         */
        fun score(author: String, libraryAuthor: String): Double = when {
            exactKey(author) == exactKey(libraryAuthor) -> 1.0
            looseKey(author) == looseKey(libraryAuthor) -> 0.95
            else -> 0.0
        }

        fun levelFor(score: Double): AuthorMatchLevel = when {
            score >= 1.0 -> AuthorMatchLevel.EXACT
            score >= CLOSE_THRESHOLD -> AuthorMatchLevel.CLOSE
            else -> AuthorMatchLevel.NONE
        }

        /** Splits an author field the way the daemon files it: on "," and "&". */
        fun splitAuthors(authorField: String): List<String> =
            authorField.split(',', '&').map { it.trim() }.filter { it.isNotEmpty() }

        private val WHITESPACE = Regex("\\s+")
        private val COMBINING_MARKS = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val NON_ALNUM = Regex("[^\\p{L}\\p{N}]+")

        private fun exactKey(name: String): String = name.replace(WHITESPACE, " ").trim().lowercase()

        private fun looseKey(name: String): String =
            Normalizer.normalize(name, Normalizer.Form.NFD)
                .replace(COMBINING_MARKS, "")
                .replace(NON_ALNUM, " ")
                .replace(WHITESPACE, " ")
                .trim()
                .lowercase()
    }
}

/** The weakest-matching author of a field: [author] as typed, its best library [libraryName]
 *  (null when nothing scored above 0), and the [score] behind [level]. */
data class AuthorMatch(val author: String, val libraryName: String?, val score: Double) {
    val level: AuthorMatchLevel get() = AuthorIndex.levelFor(score)
}
