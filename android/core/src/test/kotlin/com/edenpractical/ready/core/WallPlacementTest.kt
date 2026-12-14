package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class WallPlacementTest {
    private fun doc() = MapDocument(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Test")
    @Test fun inverseViewportAndSnap() {
        val view = MapViewport(2.0, 30.0, 40.0)
        assertEquals(MapPoint(13.0, 17.0), WallPlacement.point(view, 56.0, 74.0, false))
        assertEquals(MapPoint(10.0, 20.0), WallPlacement.point(view, 56.0, 74.0, true))
    }
    @Test fun invalidCoordinatesRejected() {
        assertNull(WallPlacement.point(MapViewport(), Double.NaN, 0.0, false))
        assertNull(WallPlacement.point(MapViewport(), 100001.0, 0.0, true))
    }
    @Test fun successfulPlacementPreservesOriginal() {
        val original = doc()
        val start = MapPoint(0.0, 0.0)
        val end = MapPoint(20.0, 10.0)
        val next = WallPlacement.complete(original, start, end)!!
        assertEquals(original.id, next.id)
        assertEquals(original.workspaceId, next.workspaceId)
        assertTrue(original.elements.isEmpty())
        assertEquals(MapKind.WALL, next.elements.single().kind)
        assertEquals(listOf(start, end), next.elements.single().points)
    }
    @Test fun invalidSegmentsAndDuplicateIdsRejected() {
        val original = doc()
        val a = MapPoint(0.0, 0.0)
        val b = MapPoint(10.0, 0.0)
        val id = UUID.randomUUID().toString()
        assertNull(WallPlacement.complete(original, a, a))
        val next = WallPlacement.complete(original, a, b, id)!!
        assertNull(WallPlacement.complete(next, b, a, id))
        assertEquals(1, next.elements.size)
    }
}
