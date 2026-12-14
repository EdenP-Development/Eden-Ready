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
        if (start == end) return null
        return try {
            doc.add(MapElement(id, MapKind.WALL, listOf(start, end)))
        } catch (_: IllegalArgumentException) { null }
    }
}
