package com.edenpractical.ready.core

import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class PortableImportTest {
    private val book=WorkspaceBook().add("Synthetic source",WorkspaceCategory.RESIDENCE)
    private val w=book.selectedId!!
    private val locations=LocationDirectory().create(book,w,"Synthetic shelter",address="Synthetic address")
    private val baseMaps=MapCatalog().create(book,w,"Synthetic map")
    private val drawing=baseMaps.selected(w)!!.add(MapElement(UUID.randomUUID().toString(),MapKind.EXIT,listOf(MapPoint(1.0,2.0))))
    private val maps=baseMaps.replace(w,drawing)
    private val basePlans=PlanCatalog().create(book,w,"Synthetic response")
    private val plan=basePlans.selected(w)!!.addContact("Synthetic contact")
        .withLinks(PlanLinks(locations.locations.single().id,null,drawing.id),locations,maps)
    private val plans=basePlans.replace(w,plan)
    private val meta=PortableEnvelope.Metadata(Instant.parse("2026-12-14T12:00:00Z"),PortableEnvelope.Scope.SELECTED_PLANS)
    private val pkg=PortablePackageBuilder.build(UUID.randomUUID().toString(),meta,w,book,plans,maps,locations,setOf(plan.id))
    private val raw=PortableEnvelope.encode(pkg)
    private val existing=PortableImport.Snapshot(book,plans,maps,locations)
    private fun encoded(s:PortableImport.Snapshot)=listOf(WorkspaceCodec.encode(s.book),PlanCatalogCodec.encode(s.plans),
        MapCatalogCodec.encode(s.maps),LocationDirectoryCodec.encode(s.locations))
    @Test fun previewIsReadOnlyAndPreservesMetadata() {
        val before=encoded(existing)
        val preview=PortableImport.preview(raw)
        assertEquals(pkg.id,preview.packageId)
        assertEquals(meta,preview.metadata)
        assertEquals(before,encoded(existing))
        assertEquals(before,encoded(preview.snapshot))
    }
    @Test fun independentCopyRemapsAllReferencesAndPreservesOriginals() {
        val before=encoded(existing)
        val copy=PortableImport.independentCopy(raw,existing,"Synthetic imported copy")
        val newW=copy.book.entries.last().id
        assertNotEquals(w,newW)
        assertEquals(w,copy.book.selectedId)
        val p=copy.plans.forWorkspace(newW).single()
        assertNotEquals(plan.id,p.id)
        assertEquals(plan.title,p.title)
        assertNotEquals(plan.contacts.single().id,p.contacts.single().id)
        assertEquals(plan.contacts.single().name,p.contacts.single().name)
        val m=p.resolveMap(copy.maps)!!
        assertNotEquals(drawing.id,m.id)
        assertNotEquals(drawing.elements.single().id,m.elements.single().id)
        assertEquals(drawing.elements.single().points,m.elements.single().points)
        val l=p.resolvePrimary(copy.locations)!!
        assertNotEquals(locations.locations.single().id,l.id)
        assertEquals("Synthetic address",l.address)
        assertEquals(newW,l.workspaceId)
        assertEquals(p.id,copy.plans.selections[newW])
        assertEquals(m.id,copy.maps.selections[newW])
        assertEquals(before,encoded(existing))
        assertEquals(plan.id,copy.plans.selected(w)!!.id)
        val again=PortableImport.independentCopy(raw,copy,"Synthetic second copy")
        assertEquals(3,again.book.entries.size)
        assertEquals(3,again.plans.plans.map {it.id}.toSet().size)
    }
    @Test fun invalidDomainSectionsRejectedEvenWithValidDigests() {
        fun reject(sections:List<PortableEnvelope.Section>) {
            assertTrue(runCatching {PortableImport.preview(PortableEnvelope.encode(pkg.copy(sections=sections)))}.isFailure)
        }
        reject(pkg.sections.filterNot {it.kind=="maps"})
        reject(pkg.sections.map {if(it.kind=="maps")it.copy(payload=MapCatalogCodec.encode(MapCatalog())) else it})
        val extra=locations.create(book,w,"Unrelated location")
        reject(pkg.sections.map {if(it.kind=="locations")it.copy(payload=LocationDirectoryCodec.encode(extra)) else it})
        val foreign=book.add("Synthetic foreign",WorkspaceCategory.BUSINESS)
        reject(pkg.sections.map {if(it.kind=="workspace")it.copy(payload=WorkspaceCodec.encode(foreign)) else it})
    }
    @Test fun invalidDestinationLeavesExistingStateUnchanged() {
        val before=encoded(existing)
        assertTrue(runCatching {PortableImport.independentCopy(raw,existing,"")}.isFailure)
        assertTrue(runCatching {PortableImport.independentCopy(raw,existing.copy(book=WorkspaceBook()),"Imported")}.isFailure)
        assertEquals(before,encoded(existing))
    }
}
