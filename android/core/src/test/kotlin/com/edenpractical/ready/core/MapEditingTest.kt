package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class MapEditingTest {
    private fun id() = UUID.randomUUID().toString()
    private fun p(x:Double,y:Double)=MapPoint(x,y)
    private fun doc()=MapDocument(id(),id(),"Test")
    private fun marker()=MapElement(id(),MapKind.EQUIPMENT,listOf(p(10.0,0.0)))
    @Test fun nearestSegmentAndTie() {
        val wall=MapElement(id(),MapKind.WALL,listOf(p(0.0,0.0),p(20.0,0.0)))
        val m=marker()
        val d=doc().add(wall).add(m)
        assertEquals(wall,MapHitTest.nearest(d,p(2.0,2.0),3.0))
        assertEquals(m,MapHitTest.nearest(d,p(10.0,1.0),3.0))
        assertNull(MapHitTest.nearest(d,p(50.0,50.0),3.0))
    }
    @Test fun undoRedoAndNewEdit() {
        val d=doc()
        val m=marker()
        val a=MapEditHistory(d).record(d.add(m))
        val moved=a.record(a.current.move(m.id,5.0,0.0))
        val undone=moved.undo()
        assertEquals(a.current.elements,undone.current.elements)
        assertEquals(moved.current.elements,undone.redo().current.elements)
        assertFalse(undone.record(undone.current.remove(m.id)).canRedo)
    }
    @Test fun historyPreservesNameAndRejectsForeignMap() {
        val d=doc()
        val a=MapEditHistory(d).record(d.add(marker()))
        val renamed=a.record(MapDocument(d.id,d.workspaceId,"New name",a.current.elements))
        assertEquals("New name",renamed.undo().current.name)
        assertThrows(IllegalArgumentException::class.java){a.record(doc())}
        assertThrows(IllegalArgumentException::class.java){a.record(MapDocument(d.id,id(),"Test"))}
    }
    @Test fun boundedHistory() {
        var h=MapEditHistory(doc())
        repeat(35){h=h.record(h.current.add(marker()))}
        repeat(30){h=h.undo()}
        assertFalse(h.canUndo)
        assertEquals(5,h.current.elements.size)
        repeat(30){h=h.redo()}
        assertFalse(h.canRedo)
        assertEquals(35,h.current.elements.size)
    }
    @Test fun pointAndLabelEditsPreserveIdentity() {
        val wall=MapElement(id(),MapKind.WALL,listOf(p(0.0,0.0),p(20.0,0.0)))
        val original=doc().add(wall)
        val next=original.movePoint(wall.id,1,0.0,10.0).relabel(wall.id," North wall ")
        assertEquals(wall.id,next.elements.single().id)
        assertEquals(listOf(p(0.0,0.0),p(20.0,10.0)),next.elements.single().points)
        assertEquals("North wall",next.elements.single().label)
        assertEquals(wall,original.elements.single())
        assertThrows(IllegalArgumentException::class.java){original.movePoint(wall.id,1,-20.0,0.0)}
        assertThrows(IllegalArgumentException::class.java){original.relabel(wall.id,"x".repeat(101))}
    }
}
