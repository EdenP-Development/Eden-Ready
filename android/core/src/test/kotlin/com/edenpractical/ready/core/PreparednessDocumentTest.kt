package com.edenpractical.ready.core

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class PreparednessDocumentTest {
    private val home=WorkspaceBook().add("Synthetic household",WorkspaceCategory.RESIDENCE)
    private val w=home.selectedId!!
    private val book=home.add("Other private workspace",WorkspaceCategory.BUSINESS)
    private val other=book.selectedId!!
    private val locations=LocationDirectory()
        .create(book,w,"Shelter",LocationCategory.SHELTER,"Synthetic address",GeoCoordinates(1.25,-2.5),"Location note")
        .create(book,w,"Unrelated location").create(book,other,"Private location")
    private val maps=MapCatalog().create(book,w,"Linked map").create(book,w,"Unrelated map").create(book,other,"Private map")
    private val initial=PlanCatalog().create(book,w,"Synthetic weather")
    private val longNote="Line one\n\tUnicode café — "+ "x".repeat(7000)
    private val contactName="Synthetic contact"
    private val contact=PlanContact("12345678-1234-4234-8234-123456789abc",contactName,"Coordinator","555-0100","Responsibility","Backup","Contact note","example@example.invalid")
    private val plan=initial.selected(w)!!.edit("Synthetic weather","Weather",longNote)
        .arrange(ContingencyTier.EMERGENCY,"Emergency instructions").arrange(ContingencyTier.PRIMARY,"Primary instructions")
        .addContact(contact.name,contact.id).replaceContact(contact)
        .withAssembly(PlanAssembly("Primary meeting","Alternate meeting","Coordinator","Accountability procedure"))
        .withLinks(PlanLinks(locations.forWorkspace(w).first().id,null,maps.forWorkspace(w).first().id),locations,maps)
    private val plans=initial.replace(w,plan).create(book,w,"Unrelated plan").create(book,other,"Private plan")
    private val metadata=PortableEnvelope.Metadata(Instant.parse("2026-12-18T12:00:00Z"),PortableEnvelope.Scope.SELECTED_PLANS,"Synthetic author","Revision 1")
    private fun reviewed(scope:PortableEnvelope.Scope=PortableEnvelope.Scope.SELECTED_PLANS,
                         directory:LocationDirectory=locations)=ReviewedExport.prepare(PortablePackageBuilder.build(
        "abcdefab-1234-4234-8234-123456789abc",metadata.copy(scope=scope),w,book,plans,maps,directory,
        if(scope==PortableEnvelope.Scope.SELECTED_PLANS)setOf(plan.id) else emptySet()))
    private fun PreparednessDocument.Content.values()=sections.flatMap {it.fields}.map {it.value}
    @Test fun selectedScopeAndLinkedResourcesOnly() {
        val doc=PreparednessDocument.prepare(reviewed())
        assertEquals(listOf("Preparedness plan","Plan 1: Synthetic weather","Location 1: Shelter","Map 1: Linked map"),doc.sections.map {it.title})
        assertTrue(doc.values().containsAll(listOf("Location 1: Shelter","Map 1: Linked map")))
        assertFalse((doc.sections.map {it.title}+doc.values()).any {it.contains("Private")||it.contains("Unrelated")})
    }
    @Test fun completeTextAndStableOrdering() {
        val doc=PreparednessDocument.prepare(reviewed())
        assertTrue(doc.values().containsAll(listOf(longNote,"Weather","Primary instructions","Emergency instructions",
            "Primary meeting","Alternate meeting","Coordinator","Accountability procedure",contactName,"555-0100",
            "example@example.invalid","Responsibility","Backup","Contact note","Synthetic address","1.25","-2.5","Location note",
            "Synthetic author","Revision 1","2026-12-18T12:00:00Z")))
        val fields=doc.sections[1].fields
        assertTrue(fields.indexOfFirst {it.label=="PRIMARY"} < fields.indexOfFirst {it.label=="EMERGENCY"})
        assertTrue(fields.none {it.value.isEmpty()})
    }
    @Test fun wholeWorkspaceIncludesOnlyItsOwnUnlinkedResources() {
        val doc=PreparednessDocument.prepare(reviewed(PortableEnvelope.Scope.WORKSPACE))
        assertTrue(doc.sections.map {it.title}.containsAll(listOf("Plan 2: Unrelated plan","Location 2: Unrelated location","Map 2: Unrelated map")))
        assertFalse((doc.sections.map {it.title}+doc.values()).any {it.contains("Private")})
    }
    @Test fun reviewedBytesRetainedAndMissingDependencyRejected() {
        val snapshot=reviewed()
        val before=snapshot.bytesForSave()
        val first=PreparednessDocument.prepare(snapshot)
        val copy=snapshot.bytesForSave()
        copy.fill(0)
        val second=PreparednessDocument.prepare(snapshot)
        assertEquals(snapshot.sha256,first.sourceSha256)
        assertEquals(first.values(),second.values())
        assertArrayEquals(before,snapshot.bytesForSave())
        assertTrue(runCatching {reviewed(directory=LocationDirectory())}.isFailure)
    }
}
