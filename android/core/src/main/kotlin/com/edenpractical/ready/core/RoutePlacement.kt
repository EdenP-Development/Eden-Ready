package com.edenpractical.ready.core

import java.util.UUID

/** Draft geometry only; no inference of traversability or safety. */
object RoutePlacement {
    fun append(points: List<MapPoint>, point: MapPoint): List<MapPoint>? {
        if (points.size >= 100 || points.lastOrNull() == point) return null
        return points + point
    }

    fun complete(doc: MapDocument, kind: MapKind, points: List<MapPoint>,
                 id: String = UUID.randomUUID().toString()): MapDocument? {
        if (kind != MapKind.PRIMARY_ROUTE && kind != MapKind.ALTERNATE_ROUTE) return null
        return try {
            doc.add(MapElement(id, kind, points))
        } catch (_: IllegalArgumentException) { null }
    }
}
