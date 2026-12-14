package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class RoutePlacementTest {
    private fun doc() = MapDocument(UUID.randomUUID().toString(),UUID.randomUUID().toString(),"Test")
    private val a = MapPoint(0.0,0.0)
    private val b = MapPoint(10.0,0.0)
    private val c = MapPoint(10.0,20.0)
    @Test fun appendRejectsDuplicateAndLimit() {
        assertEquals(listOf(a),RoutePlacement.append(emptyList(),a))
        assertNull(RoutePlacement.append(listOf(a),a))
        val full=(0 until 100).map { MapPoint(it.toDouble(),0.0) }
        assertNull(RoutePlacement.append(full,b))
        assertEquals(listOf(a,b,c),RoutePlacement.append(listOf(a,b),c))
    }
    @Test fun primaryAndAlternatePreserveOrderAndOwnership() {
        val original=doc()
        val primary=RoutePlacement.complete(original,MapKind.PRIMARY_ROUTE,listOf(a,b,c))!!
        val next=RoutePlacement.complete(primary,MapKind.ALTERNATE_ROUTE,listOf(c,b,a))!!
        assertEquals(original.id,next.id)
        assertEquals(original.workspaceId,next.workspaceId)
        assertTrue(original.elements.isEmpty())
        assertEquals(listOf(MapKind.PRIMARY_ROUTE,MapKind.ALTERNATE_ROUTE),next.elements.map { it.kind })
        assertEquals(listOf(a,b,c),next.elements[0].points)
        assertEquals(listOf(c,b,a),next.elements[1].points)
    }
    @Test fun invalidCompletionRejected() {
        val original=doc()
        assertNull(RoutePlacement.complete(original,MapKind.PRIMARY_ROUTE,listOf(a)))
        assertNull(RoutePlacement.complete(original,MapKind.ALTERNATE_ROUTE,listOf(a,a)))
        assertNull(RoutePlacement.complete(original,MapKind.WALL,listOf(a,b)))
        assertNull(RoutePlacement.complete(original,MapKind.PRIMARY_ROUTE,(0..100).map { MapPoint(it.toDouble(),0.0) }))
        val id=UUID.randomUUID().toString()
        val next=RoutePlacement.complete(original,MapKind.PRIMARY_ROUTE,listOf(a,b),id)!!
        assertNull(RoutePlacement.complete(next,MapKind.ALTERNATE_ROUTE,listOf(b,c),id))
    }
}
