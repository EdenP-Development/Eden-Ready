package com.edenpractical.ready.core
import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class MarkerPlacementTest {
    private fun doc() = MapDocument(UUID.randomUUID().toString(), UUID.randomUUID().toString(), "Test")
    private val p = MapPoint(10.0, 20.0)
    @Test fun labeledMarkersPreserveMapOwnership() {
        val original = doc()
        val equipment = WallPlacement.place(original, MapKind.EQUIPMENT, listOf(p), label=" AED ")!!
        val next = WallPlacement.place(equipment, MapKind.RALLY, listOf(p), label="North lot")!!
        assertEquals(original.id,next.id)
        assertEquals(original.workspaceId,next.workspaceId)
        assertEquals(listOf("AED","North lot"),next.elements.map { it.label })
        assertEquals(listOf(MapKind.EQUIPMENT,MapKind.RALLY),next.elements.map { it.kind })
        assertTrue(original.elements.isEmpty())
    }
    @Test fun invalidMarkersRejected() {
        val original = doc()
        assertNull(WallPlacement.place(original,MapKind.EQUIPMENT,emptyList()))
        assertNull(WallPlacement.place(original,MapKind.RALLY,listOf(p,MapPoint(30.0,40.0))))
        assertNull(WallPlacement.place(original,MapKind.EQUIPMENT,listOf(p),label="x".repeat(101)))
        assertNull(WallPlacement.place(original,MapKind.RALLY,listOf(p),label="a\nb"))
    }
}
