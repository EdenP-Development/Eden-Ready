package com.edenpractical.ready.core
import org.junit.Test
import org.junit.Assert.*

class MapCatalogTest {
    private fun workspaces()=WorkspaceBook().add("Home",WorkspaceCategory.RESIDENCE).add("Shop",WorkspaceCategory.BUSINESS)
    private fun rejects(block:()->Unit){ assertTrue(runCatching(block).isFailure) }
    @Test fun independentSelections(){
        val w=workspaces();val a=w.entries[0].id;val b=w.entries[1].id
        val c=MapCatalog().create(w,a,"Floor one").create(w,b,"Shop plan").create(w,a,"Floor two")
        assertEquals(2,c.forWorkspace(a).size);assertEquals(1,c.forWorkspace(b).size)
        val first=c.forWorkspace(a).first()
        val next=c.select(a,first.id)
        assertEquals(first.id,next.selected(a)?.id)
        assertEquals(c.selected(b)?.id,next.selected(b)?.id)
        assertEquals("Floor two",c.selected(a)?.name)
    }
    @Test fun crossWorkspaceOperationsRejected(){
        val w=workspaces();val a=w.entries[0].id;val b=w.entries[1].id
        val c=MapCatalog().create(w,a,"Floor");val doc=c.selected(a)!!
        rejects { c.select(b,doc.id) };rejects { c.replace(b,doc) }
        rejects { c.rename(b,doc.id,"Wrong") }
        rejects { c.create(w,"missing","Map") }
        rejects { c.replace(a,MapDocument(doc.id,b,"Wrong")) }
    }
    @Test fun renamePreservesIdentityAndElements(){
        val w=workspaces();val a=w.entries[0].id
        val c=MapCatalog().create(w,a,"Original");val d=c.selected(a)!!
        val e=MapElement(java.util.UUID.randomUUID().toString(),MapKind.EXIT,listOf(MapPoint(1.0,2.0)))
        val updated=c.replace(a,d.add(e)).rename(a,d.id," Revised ")
        assertEquals("Revised",updated.selected(a)?.name)
        assertEquals(d.id,updated.selected(a)?.id);assertEquals(a,updated.selected(a)?.workspaceId)
        assertEquals(listOf(e),updated.selected(a)?.elements)
        assertEquals("Original",c.selected(a)?.name)
    }
    @Test fun boundsAndDuplicates(){
        val w=workspaces();val a=w.entries[0].id;var c=MapCatalog()
        repeat(20){c=c.create(w,a,"Map "+it)}
        rejects { c.create(w,a,"Extra") }
        rejects { MapCatalog(listOf(c.documents.first(),c.documents.first())) }
        rejects { MapCatalog(c.documents,mapOf(a to "missing")) }
    }
    @Test fun defensiveCatalogCopies(){
        val w=workspaces();val a=w.entries[0].id
        val c=MapCatalog().create(w,a,"Map")
        val docs=c.documents.toMutableList();val selected=c.selections.toMutableMap()
        val copy=MapCatalog(docs,selected);docs.clear();selected.clear()
        assertEquals(1,copy.documents.size);assertNotNull(copy.selected(a))
        rejects { (copy.documents as MutableList<MapDocument>).clear() }
        rejects { (copy.selections as MutableMap<String,String>).clear() }
    }
}
