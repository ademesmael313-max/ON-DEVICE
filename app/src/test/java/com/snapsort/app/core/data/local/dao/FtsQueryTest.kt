package com.snapsort.app.core.data.local.dao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for the FTS5 MATCH sanitizer (pure JVM, no Android). */
class FtsQueryTest {

    @Test
    fun `blank input yields null`() {
        assertNull(buildFtsQuery(""))
        assertNull(buildFtsQuery("   "))
    }

    @Test
    fun `single token becomes a bare prefix term`() {
        // Bare `coff*` prefix-matches the token "coffee"; the old
        // quoted `"coff"*` phrase prefix did not.
        assertEquals("coffee*", buildFtsQuery("coffee"))
        assertEquals("coff*", buildFtsQuery("coff"))
    }

    @Test
    fun `multiple tokens are AND joined prefix terms`() {
        assertEquals("coffee* AND receipt*", buildFtsQuery("coffee receipt"))
    }

    @Test
    fun `fts operators are stripped`() {
        // " * : ^ ( ) - + @ would otherwise break or alter the MATCH.
        assertEquals("coffee* AND 42*", buildFtsQuery("coffee* \"42\""))
        assertEquals("a* AND b*", buildFtsQuery("a-b"))
        assertEquals("x*", buildFtsQuery("(x)"))
    }

    @Test
    fun `quotes inside tokens cannot break out`() {
        val query = buildFtsQuery("\" OR 1=1 --")!!
        assertEquals("OR* AND 1=1*", query)
    }

    @Test
    fun `punctuation-only tokens are dropped`() {
        // Pure symbols tokenize to nothing under unicode61 and
        // would produce an invalid MATCH expression.
        assertNull(buildFtsQuery("€ ... —"))
        assertEquals("coffee*", buildFtsQuery("coffee €"))
    }
}
