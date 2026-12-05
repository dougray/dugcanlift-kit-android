package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Test

/** The copy name's rules from the spec, case by case. The shared cases are in [CopyNameCasesTest]. */
class CopyNameTest {

    @Test
    fun `a plain name gets copy`() {
        assertEquals("Turkey chili copy", CopyName.next("Turkey chili", listOf("Turkey chili")))
    }

    @Test
    fun `a taken copy name counts up`() {
        assertEquals("Chili copy 2", CopyName.next("Chili", listOf("Chili", "Chili copy")))
        assertEquals("Chili copy 3", CopyName.next("Chili", listOf("Chili", "Chili copy", "Chili copy 2")))
    }

    @Test
    fun `a copy of a copy drops the suffix to find the base`() {
        assertEquals("Chili copy 2", CopyName.next("Chili copy", listOf("Chili", "Chili copy")))
        assertEquals("Chili copy 4", CopyName.next("Chili copy 2", listOf("Chili copy", "Chili copy 2", "Chili copy 3")))
        assertEquals("Chili copy", CopyName.next("Chili copy 12", listOf("Chili copy 12")))
    }

    @Test
    fun `names compare trimmed and ignoring case`() {
        assertEquals("Chili copy 2", CopyName.next("Chili", listOf("  CHILI COPY ")))
        assertEquals("Chili copy 2", CopyName.next("Chili Copy", listOf("Chili Copy")))
    }

    @Test
    fun `the name is trimmed and a blank one is Untitled`() {
        assertEquals("Chili copy", CopyName.next("  Chili ", emptyList()))
        assertEquals("Untitled copy", CopyName.next("   ", emptyList()))
        assertEquals("Untitled copy 2", CopyName.next("", listOf("untitled copy", "", "  ")))
    }

    @Test
    fun `copy alone or without its space is part of the name`() {
        assertEquals("Copy copy", CopyName.next("Copy", listOf("Copy")))
        assertEquals("Chili copy2 copy", CopyName.next("Chili copy2", emptyList()))
        assertEquals("Chili copy x copy", CopyName.next("Chili copy x", emptyList()))
    }

    @Test
    fun `a non-ASCII name keeps its letters`() {
        assertEquals("Crème brûlée copy 2", CopyName.next("Crème brûlée", listOf("CRÈME BRÛLÉE COPY")))
    }
}
