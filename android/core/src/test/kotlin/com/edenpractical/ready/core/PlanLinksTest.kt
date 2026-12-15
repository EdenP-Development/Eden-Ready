package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*

class PlanLinksTest {
    private val first=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
    private val w=first.selectedId!!
    private val book=first.add("Synthetic business",WorkspaceCategory.BUSINESS)
    private val other=book.selectedId!!
    private val locations=LocationDirectory().create(book,w,"Primary shelter")
        .create(book,w,"Alternate shelter").create(book,other,"Other location")
    private val maps=MapCatalog().create(book,w,"Home map").create(book,other,"Other map")
    private val catalog=PlanCatalog().create(book,w,"Synthetic plan")
    private val plan=catalog.selected(w)!!
    private val links=PlanLinks(locations.forWorkspace(w)[0].id,locations.forWorkspace(w)[1].id,maps.selected(w)!!.id)

    @Test fun linksResolveUpdatedWorkspaceResources() {
        val linked=plan.withLinks(links,locations,maps)
        assertEquals("Primary shelter",linked.resolvePrimary(locations)!!.name)
        assertEquals("Alternate shelter",linked.resolveAlternate(locations)!!.name)
        val updated=locations.replace(w,linked.resolvePrimary(locations)!!.copy(address="New synthetic address"))
        assertEquals("New synthetic address",linked.resolvePrimary(updated)!!.address)
        assertEquals("Renamed map",linked.resolveMap(maps.rename(w,links.mapId!!,"Renamed map"))!!.name)
    }
    @Test fun crossWorkspaceAndUnknownReferencesRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            plan.withLinks(links.copy(primaryLocationId=locations.forWorkspace(other).single().id),locations,maps)
        }
        assertThrows(IllegalArgumentException::class.java) {
            plan.withLinks(links.copy(mapId=maps.selected(other)!!.id),locations,maps)
        }
        assertThrows(IllegalArgumentException::class.java) {
            plan.withLinks(links.copy(alternateLocationId=java.util.UUID.randomUUID().toString()),locations,maps)
        }
    }
    @Test fun allPlanEditsPreserveLinksAndCodecRoundTrips() {
        val linked=plan.withLinks(links,locations,maps)
            .edit("Edited plan","Synthetic hazard","Notes")
            .arrange(ContingencyTier.PRIMARY,"Synthetic arrangement")
            .withAssembly(PlanAssembly(primary="Synthetic instructions"))
            .addContact("Synthetic contact")
        val edited=linked.replaceContact(linked.contacts.single().copy(email="test@example.invalid"))
        assertEquals(links,edited.removeContact(edited.contacts.single().id).links)
        val raw=PlanCatalogCodec.encode(catalog.replace(w,edited))
        val restored=PlanCatalogCodec.decode(raw)
        assertEquals(links,restored.selected(w)!!.links)
        assertEquals(raw,PlanCatalogCodec.encode(restored))
        assertEquals(PlanLinks(),PlanCatalogCodec.decode(PlanCatalogCodec.encode(catalog)).selected(w)!!.links)
    }
    @Test fun unresolvedReferencesRemainReadableAndCannotResolveAcrossWorkspaces() {
        val linked=plan.withLinks(links,locations,maps)
        val restored=PlanCatalogCodec.decode(PlanCatalogCodec.encode(catalog.replace(w,linked))).selected(w)!!
        assertEquals(links,restored.links)
        assertNull(restored.resolvePrimary(LocationDirectory()))
        assertNull(restored.resolveMap(MapCatalog()))
        val moved=locations.forWorkspace(w).first().copy(workspaceId=other)
        assertNull(restored.resolvePrimary(LocationDirectory(listOf(moved))))
        assertEquals(PlanLinks(),restored.withLinks(PlanLinks(),LocationDirectory(),MapCatalog()).links)
    }
}
