package com.snapsort.app.core.data.local.dao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Unit tests for the FTS4 MATCH sanitizer (pure JVM, no Android). */
class FtsQueryTest {

    @Test
    fun `blank input yields null`() {
        assertNull(buildFtsQuery(""))
        assertNull(buildFtsQuery("   "))
    }

    @Test
    fun `single token becomes quoted prefix query`() {
        assertEquals("\"coffee\"*", buildFtsQuery("coffee"))
    }

    @Test
    fun `multiple tokens are space joined prefix queries`() {
        assertEquals("\"coffee\"* \"receipt\"*", buildFtsQuery("coffee receipt"))
    }

    @Test
    fun `fts operators are stripped`() {
        // " * : ^ ( ) - + @ would otherwise break or alter the MATCH.
        assertEquals("\"coffee\"* \"42\"*", buildFtsQuery("coffee* \"42\""))
        assertEquals("\"a\"* \"b\"*", buildFtsQuery("a-b"))
        assertEquals("\"x\"*", buildFtsQuery("(x)"))
    }

    @Test
    fun `quotes inside tokens cannot break out`() {
        val query = buildFtsQuery("\" OR 1=1 --")!!
        assertEquals("\"OR\"* \"1=1\"*", query)
    }
}
