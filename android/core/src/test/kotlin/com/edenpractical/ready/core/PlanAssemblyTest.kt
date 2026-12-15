package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*

class PlanAssemblyTest {
    private fun fixture():Pair<String,PlanCatalog> {
        val book=WorkspaceBook().add("Synthetic residence",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        return w to PlanCatalog().create(book,w,"Synthetic plan")
    }
    @Test fun assemblyRoundTripAndLegacyCompatibility() {
        val (w,catalog)=fixture()
        val legacy=PlanCatalogCodec.encode(catalog)
        assertEquals(PlanAssembly(),PlanCatalogCodec.decode(legacy).selected(w)!!.assembly)
        val assembly=PlanAssembly("Synthetic primary | α","Synthetic alternate","Coordinator","First line\nSecond line")
        val updated=catalog.replace(w,catalog.selected(w)!!.withAssembly(assembly))
        val decoded=PlanCatalogCodec.decode(PlanCatalogCodec.encode(updated))
        assertEquals(assembly,decoded.selected(w)!!.assembly)
        assertTrue(PlanCatalogCodec.same(updated,decoded))
        assertEquals(legacy,PlanCatalogCodec.encode(decoded.replace(w,decoded.selected(w)!!.withAssembly(PlanAssembly()))))
    }
    @Test fun assemblyPreservedAcrossOtherEdits() {
        val (w,catalog)=fixture()
        val a=PlanAssembly("Primary","Alternate","Coordinator","Procedure")
        val original=catalog.selected(w)!!.withAssembly(a)
        val edited=original.edit("Revised","Hazard","Notes").arrange(ContingencyTier.PRIMARY,"Arrangement").addContact("Contact")
        assertEquals(a,edited.assembly)
        assertEquals(a,edited.replaceContact(edited.contacts.single().copy(role="Role")).assembly)
        assertEquals(a,edited.removeContact(edited.contacts.single().id).assembly)
        val changed=edited.withAssembly(a.copy(primary="Revised location"))
        assertEquals(edited.contacts,changed.contacts)
        assertEquals(edited.arrangements,changed.arrangements)
        assertEquals(edited.notes,changed.notes)
        assertEquals("Primary",original.assembly.primary)
    }
    @Test fun invalidAssemblyRejected() {
        val (w,catalog)=fixture()
        assertThrows(IllegalArgumentException::class.java){PlanAssembly(primary="x".repeat(2001))}
        assertThrows(IllegalArgumentException::class.java){PlanAssembly(coordinator="Invalid\nName")}
        assertThrows(IllegalArgumentException::class.java){PlanAssembly(procedure="x".repeat(4001))}
        val raw=PlanCatalogCodec.encode(catalog.replace(w,catalog.selected(w)!!.withAssembly(PlanAssembly(primary="Synthetic"))))
        val line=raw.lines().first {it.startsWith("G|")}
        assertThrows(IllegalArgumentException::class.java){PlanCatalogCodec.decode(raw.replace(line,line+"\n"+line))}
        assertThrows(IllegalArgumentException::class.java){PlanCatalogCodec.decode(raw.replace(line,"G|invalid"))}
    }
}
