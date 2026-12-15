package com.edenpractical.ready.core

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class PortablePackageBuilderTest {
    private val home=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
    private val w=home.selectedId!!
    private val book=home.add("Synthetic business",WorkspaceCategory.BUSINESS)
    private val other=book.selectedId!!
    private val maps=MapCatalog().create(book,w,"Linked map").create(book,w,"Unrelated map").create(book,other,"Private map")
    private val loc=LocationDirectory().create(book,w,"Shelter A").create(book,w,"Shelter B")
        .create(book,w,"Unrelated location").create(book,other,"Private location")
    private val initial=PlanCatalog().create(book,w,"Weather")
    private val plan=initial.selected(w)!!.addContact("Synthetic contact")
        .withLinks(PlanLinks(loc.forWorkspace(w)[0].id,loc.forWorkspace(w)[1].id,maps.forWorkspace(w)[0].id),loc,maps)
    private val plans=initial.replace(w,plan).create(book,w,"Unrelated plan").create(book,other,"Private plan")
    private val meta=PortableEnvelope.Metadata(Instant.parse("2026-12-14T12:00:00Z"),PortableEnvelope.Scope.SELECTED_PLANS)
    private val id="12345678-1234-4234-8234-123456789abc"
    private fun build(metadata:PortableEnvelope.Metadata=meta,ids:Set<String> = setOf(plan.id),
                      directory:LocationDirectory=loc,mapCatalog:MapCatalog=maps)=
        PortableEnvelope.decode(PortableEnvelope.encode(PortablePackageBuilder.build(id,metadata,w,book,plans,mapCatalog,directory,ids)))
            .sections.associate {it.kind to it.payload}
    @Test fun selectedPlanIncludesOnlyDependenciesAndPreservesSource() {
        val before=listOf(WorkspaceCodec.encode(book),PlanCatalogCodec.encode(plans),MapCatalogCodec.encode(maps),LocationDirectoryCodec.encode(loc))
        val result=build()
        assertEquals(listOf(w),WorkspaceCodec.decode(result.getValue("workspace")).entries.map {it.id})
        val restored=PlanCatalogCodec.decode(result.getValue("plans"))
        assertEquals(listOf(plan.id),restored.plans.map {it.id})
        assertEquals(plan.contacts,restored.plans.single().contacts)
        assertEquals(plan.links,restored.plans.single().links)
        assertTrue(restored.selections.isEmpty())
        assertEquals(listOf("Linked map"),MapCatalogCodec.decode(result.getValue("maps")).documents.map {it.name})
        assertEquals(listOf("Shelter A","Shelter B"),LocationDirectoryCodec.decode(result.getValue("locations")).locations.map {it.name})
        assertEquals(before,listOf(WorkspaceCodec.encode(book),PlanCatalogCodec.encode(plans),MapCatalogCodec.encode(maps),LocationDirectoryCodec.encode(loc)))
    }
    @Test fun wholeWorkspaceIncludesUnlinkedLocalResourcesOnly() {
        val result=build(meta.copy(scope=PortableEnvelope.Scope.WORKSPACE),emptySet())
        assertEquals(2,PlanCatalogCodec.decode(result.getValue("plans")).plans.size)
        assertEquals(2,MapCatalogCodec.decode(result.getValue("maps")).documents.size)
        assertEquals(3,LocationDirectoryCodec.decode(result.getValue("locations")).locations.size)
        assertEquals(w,WorkspaceCodec.decode(result.getValue("workspace")).selectedId)
        assertFalse(result.values.any {it.contains(other)})
    }
    @Test fun missingAndForeignDependenciesRejected() {
        assertTrue(runCatching {build(directory=LocationDirectory())}.isFailure)
        assertTrue(runCatching {build(mapCatalog=MapCatalog())}.isFailure)
        assertTrue(runCatching {build(directory=LocationDirectory(loc.locations.map {
            if(it.id==plan.links.primaryLocationId)it.copy(workspaceId=other) else it
        }))}.isFailure)
        assertTrue(runCatching {build(ids=setOf(plans.forWorkspace(other).single().id))}.isFailure)
        assertTrue(runCatching {build(ids=emptySet())}.isFailure)
    }
    @Test fun sharedDependenciesDeduplicated() {
        val second=plans.forWorkspace(w).last().withLinks(plan.links,loc,maps)
        val result=PortablePackageBuilder.build(id,meta,w,book,plans.replace(w,second),maps,loc,setOf(plan.id,second.id))
        val sections=result.sections.associate {it.kind to it.payload}
        assertEquals(2,PlanCatalogCodec.decode(sections.getValue("plans")).plans.size)
        assertEquals(1,MapCatalogCodec.decode(sections.getValue("maps")).documents.size)
        assertEquals(2,LocationDirectoryCodec.decode(sections.getValue("locations")).locations.size)
    }
}
