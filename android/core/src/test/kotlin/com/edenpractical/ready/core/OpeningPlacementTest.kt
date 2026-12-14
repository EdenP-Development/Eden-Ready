package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class OpeningPlacementTest {
    private fun doc() = MapDocument(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Test")
    private val a = MapPoint(10.0, 20.0)
    private val b = MapPoint(30.0, 20.0)

    @Test fun doorAndExitPreserveOwnership() {
        val original = doc()
        val door = WallPlacement.place(original, MapKind.DOOR, listOf(a,b))!!
        val exit = WallPlacement.place(door, MapKind.EXIT, listOf(b))!!
        assertTrue(original.elements.isEmpty())
        assertEquals(original.id, exit.id)
        assertEquals(original.workspaceId, exit.workspaceId)
        assertEquals(listOf(MapKind.DOOR, MapKind.EXIT), exit.elements.map { it.kind })
        assertEquals(listOf(a,b), exit.elements[0].points)
        assertEquals(listOf(b), exit.elements[1].points)
    }
    @Test fun wrongGeometryAndUnsupportedKindsRejected() {
        val original = doc()
        assertNull(WallPlacement.place(original, MapKind.DOOR, listOf(a)))
        assertNull(WallPlacement.place(original, MapKind.DOOR, listOf(a,a)))
        assertNull(WallPlacement.place(original, MapKind.EXIT, listOf(a,b)))
        assertNull(WallPlacement.place(original, MapKind.EXIT, emptyList()))
        assertNull(WallPlacement.place(original, MapKind.PRIMARY_ROUTE, listOf(a,b)))
        assertTrue(original.elements.isEmpty())
    }
}
