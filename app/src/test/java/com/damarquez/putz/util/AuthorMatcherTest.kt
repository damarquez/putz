package com.damarquez.putz.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The batch send-to-Calibre sheet's author-field colouring (green / yellow / red). */
class AuthorMatcherTest {
    private val index = AuthorIndex(listOf("Stephen King", "Gabriel García Márquez", "J.R.R. Tolkien", "Neil Gaiman"))

    private fun level(field: String) = index.match(field)?.level

    @Test
    fun `same name ignoring case and spacing is exact`() {
        assertEquals(AuthorMatchLevel.EXACT, level("Stephen King"))
        assertEquals(AuthorMatchLevel.EXACT, level("stephen  KING "))
    }

    @Test
    fun `accent or punctuation variants are close, not exact`() {
        val match = index.match("Gabriel Garcia Marquez")!!
        assertEquals(AuthorMatchLevel.CLOSE, match.level)
        assertEquals("Gabriel García Márquez", match.libraryName)
        assertEquals(AuthorMatchLevel.CLOSE, level("J R R Tolkien"))
    }

    @Test
    fun `unknown author is no match`() {
        assertEquals(AuthorMatchLevel.NONE, level("Stephen Kings"))
        assertNull(index.match("Someone Else")!!.libraryName)
    }

    @Test
    fun `multi-author field reports its weakest author`() {
        assertEquals(AuthorMatchLevel.EXACT, level("Stephen King & Neil Gaiman"))
        assertEquals(AuthorMatchLevel.EXACT, level("Stephen King, Neil Gaiman"))
        assertEquals(AuthorMatchLevel.CLOSE, level("Neil Gaiman, Gabriel Garcia Marquez"))
        assertEquals(AuthorMatchLevel.NONE, level("Stephen King, Peter Straub"))
        // One comma = two authors, as the daemon files it.
        assertEquals(AuthorMatchLevel.NONE, level("King, Stephen"))
    }

    @Test
    fun `blank field has no result`() {
        assertNull(index.match(""))
        assertNull(index.match(" , & "))
    }

    @Test
    fun `thresholds map scores to levels`() {
        assertEquals(AuthorMatchLevel.EXACT, AuthorIndex.levelFor(1.0))
        assertEquals(AuthorMatchLevel.CLOSE, AuthorIndex.levelFor(0.9))
        assertEquals(AuthorMatchLevel.NONE, AuthorIndex.levelFor(0.89))
    }
}
