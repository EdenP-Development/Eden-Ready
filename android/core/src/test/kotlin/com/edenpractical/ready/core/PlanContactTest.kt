package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*

class PlanContactTest {
    private fun fixture():Pair<WorkspaceBook,PlanCatalog> {
        val book=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
        return book to PlanCatalog().create(book,book.selectedId!!,"Synthetic plan")
    }
    @Test fun contactRoundTripPreservesAllFields() {
        val (book,catalog)=fixture()
        val w=book.selectedId!!
        val initial=catalog.selected(w)!!.addContact("Synthetic contact")
        val contact=initial.contacts.single().copy(role="Coordinator",phone="555-0100",
            responsibility="Synthetic duty",backup="Synthetic backup",notes="Line one\nLine two | ü")
        val updated=catalog.replace(w,initial.replaceContact(contact))
        val decoded=PlanCatalogCodec.decode(PlanCatalogCodec.encode(updated))
        assertEquals(contact,decoded.selected(w)!!.contacts.single())
        assertTrue(PlanCatalogCodec.same(updated,decoded))
    }
    @Test fun editAndRemovePreserveOtherPlanContent() {
        val (book,catalog)=fixture()
        val w=book.selectedId!!
        val original=catalog.selected(w)!!.edit("Synthetic plan","Synthetic hazard","Notes")
            .arrange(ContingencyTier.PRIMARY,"Synthetic arrangement")
            .addContact("First").addContact("Second")
        val edited=original.replaceContact(original.contacts.first().copy(responsibility="Changed"))
            .removeContact(original.contacts.last().id)
        assertEquals("Changed",edited.contacts.single().responsibility)
        assertEquals(original.arrangements,edited.arrangements)
        assertEquals(original.notes,edited.notes)
        assertEquals(original.hazard,edited.hazard)
        assertEquals(2,original.contacts.size)
        assertEquals(edited.contacts,edited.edit("New title","","").contacts)
        assertEquals(edited.contacts,edited.arrange(ContingencyTier.ALTERNATE,"Fallback").contacts)
    }
    @Test fun invalidAndDuplicateContactsRejected() {
        val (book,catalog)=fixture()
        val plan=catalog.selected(book.selectedId!!)!!.addContact("Synthetic")
        val contact=plan.contacts.single()
        assertThrows(IllegalArgumentException::class.java){plan.addContact(" ")}
        assertThrows(IllegalArgumentException::class.java){plan.addContact("Duplicate",contact.id)}
        assertThrows(IllegalArgumentException::class.java){contact.copy(phone="a".repeat(161))}
        assertThrows(IllegalArgumentException::class.java){contact.copy(notes="a".repeat(2001))}
        assertThrows(IllegalArgumentException::class.java){plan.removeContact("unknown")}
        val raw=PlanCatalogCodec.encode(catalog.replace(book.selectedId!!,plan))
        val line=raw.lines().first {it.startsWith("C|")}
        assertThrows(IllegalArgumentException::class.java){PlanCatalogCodec.decode(raw.replace(line,line+"\n"+line))}
    }
}
