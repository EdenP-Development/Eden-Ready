package com.edenpractical.ready.core
import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class MapDocumentTest {
    private fun id()=UUID.randomUUID().toString()
    private fun doc()=MapDocument(id(),id(),"Synthetic floor")
    private fun point(x:Double=0.0,y:Double=0.0)=MapPoint(x,y)
    private fun wall()=MapElement(id(),MapKind.WALL,listOf(point(),point(20.0,10.0)))
    private fun rejects(block:()->Unit) { assertTrue(runCatching(block).isFailure) }
    @Test fun addMoveRemovePreservesSourceAndOwnership(){
        val empty=doc();val w=wall();val added=empty.add(w);val moved=added.move(w.id,5.0,2.0)
        assertTrue(empty.elements.isEmpty())
        assertEquals(point(),added.elements.single().points.first())
        assertEquals(point(5.0,2.0),moved.elements.single().points.first())
        assertEquals(empty.workspaceId,moved.workspaceId);assertEquals(empty.id,moved.id)
        assertTrue(moved.remove(w.id).elements.isEmpty())
        rejects { moved.remove(id()) };rejects { moved.move(id(),1.0,1.0) }
    }
    @Test fun defensiveCopies(){
        val points=mutableListOf(point(),point(2.0,3.0))
        val item=MapElement(id(),MapKind.WALL,points);points.clear()
        assertEquals(2,item.points.size)
        val items=mutableListOf(item);val map=MapDocument(id(),id(),"Synthetic",items);items.clear()
        assertEquals(1,map.elements.size)
        rejects { (item.points as MutableList<MapPoint>).clear() }
        rejects { (map.elements as MutableList<MapElement>).clear() }
    }
    @Test fun finiteBoundedCoordinates(){
        rejects { point(Double.NaN) };rejects { point(Double.POSITIVE_INFINITY) };rejects { point(100001.0) }
        val map=doc().add(wall());rejects { map.move(map.elements.single().id,100001.0,0.0) }
        rejects { map.move(map.elements.single().id,Double.NaN,0.0) }
    }
    @Test fun kindSpecificGeometry(){
        for(kind in MapKind.entries){
            val points=when(kind){MapKind.WALL,MapKind.DOOR,MapKind.PRIMARY_ROUTE,MapKind.ALTERNATE_ROUTE->listOf(point(),point(1.0));else->listOf(point())}
            assertEquals(kind,MapElement(id(),kind,points).kind)
            rejects { MapElement(id(),kind,emptyList()) }
        }
        rejects { MapElement(id(),MapKind.WALL,listOf(point(),point(-0.0,0.0))) }
        rejects { MapElement(id(),MapKind.PRIMARY_ROUTE,List(101){point(it.toDouble())}) }
        rejects { MapElement(id(),MapKind.EXIT,listOf(point(),point(1.0))) }
    }
    @Test fun identityAndLabels(){
        val w=wall();val map=doc().add(w)
        rejects { map.add(w) };rejects { MapDocument(id(),"invalid","Map") }
        rejects { MapDocument(id(),id()," ") }
        rejects { MapElement(id(),MapKind.RALLY,listOf(point()),"bad\nlabel") }
    }
    @Test fun aggregatePointBudget(){
        val points=List(100){point(it.toDouble())}
        val items=List(201){MapElement(id(),MapKind.ALTERNATE_ROUTE,points)}
        assertEquals(200,MapDocument(id(),id(),"Map",items.take(200)).elements.size)
        rejects { MapDocument(id(),id(),"Map",items) }
    }
}
