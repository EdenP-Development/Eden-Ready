package com.edenpractical.ready.core

import java.util.UUID
import kotlin.math.round

/** Grid spacing is in abstract drawing units, never physical measurements. */
object WallPlacement {
    fun point(view: MapViewport, screenX: Double, screenY: Double, snap: Boolean): MapPoint? {
        if (!screenX.isFinite() || !screenY.isFinite()) return null
        return try {
            val p = view.world(screenX, screenY)
            if (snap) MapPoint(round(p.x / 10.0) * 10.0, round(p.y / 10.0) * 10.0) else p
        } catch (_: IllegalArgumentException) { null }
    }

    fun complete(doc: MapDocument, start: MapPoint, end: MapPoint,
                 id: String = UUID.randomUUID().toString()): MapDocument? {
        return place(doc, MapKind.WALL, listOf(start, end), id)
    }

    /** Independent drawing symbols, not verified openings or traversable exits. */
    fun place(doc: MapDocument, kind: MapKind, points: List<MapPoint>,
              id: String = UUID.randomUUID().toString(), label: String = ""): MapDocument? {
        if (kind !in setOf(MapKind.WALL, MapKind.DOOR, MapKind.EXIT, MapKind.RALLY, MapKind.EQUIPMENT)) return null
        return try {
            doc.add(MapElement(id, kind, points, label.trim()))
        } catch (_: IllegalArgumentException) { null }
    }
}
