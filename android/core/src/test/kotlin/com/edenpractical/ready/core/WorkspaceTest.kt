package com.edenpractical.ready.core
import org.junit.Test
import org.junit.Assert.*
class WorkspaceTest {
    @Test fun categoriesRoundTrip() {
        var book=WorkspaceBook()
        WorkspaceCategory.entries.forEach { book=book.add("Sample "+it.name+" 🥔",it) }
        assertEquals(book,WorkspaceCodec.decode(WorkspaceCodec.encode(book)))
        assertEquals(4,book.entries.size)
    }
    @Test fun selectionAndImmutability() {
        val a=WorkspaceBook().add("Home",WorkspaceCategory.RESIDENCE)
        val b=a.add("Shop",WorkspaceCategory.BUSINESS)
        assertEquals(1,a.entries.size)
        assertEquals(a.selectedId,b.select(a.selectedId!!).selectedId)
    }
    @Test fun invalidInputRejected() {
        assertTrue(runCatching { WorkspaceBook().add(" ",WorkspaceCategory.OTHER) }.isFailure)
        assertTrue(runCatching { WorkspaceBook().add("a\nb",WorkspaceCategory.OTHER) }.isFailure)
        assertTrue(runCatching { WorkspaceCodec.decode("unknown") }.isFailure)
        assertTrue(runCatching { WorkspaceBook().select("missing") }.isFailure)
    }
    @Test fun emptyRoundTrip() { assertEquals(WorkspaceBook(),WorkspaceCodec.decode(WorkspaceCodec.encode(WorkspaceBook()))) }
    @Test fun duplicateRejected() {
        val a=WorkspaceBook().add("Home",WorkspaceCategory.RESIDENCE)
        assertTrue(runCatching { a.add("Duplicate",WorkspaceCategory.OTHER,a.selectedId!!) }.isFailure)
    }
}
