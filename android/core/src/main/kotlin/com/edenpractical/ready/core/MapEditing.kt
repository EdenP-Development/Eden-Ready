package com.edenpractical.ready.core

import kotlin.math.hypot

/** Hit testing in world units; ties prefer the last drawn element. */
object MapHitTest {
    fun nearest(doc: MapDocument, point: MapPoint, tolerance: Double): MapElement? {
        require(tolerance.isFinite() && tolerance >= 0)
        var best: MapElement? = null
        var distance = tolerance
        for (element in doc.elements) {
            val d = if (element.points.size == 1) {
                val p = element.points.single()
                hypot(point.x - p.x, point.y - p.y)
            } else element.points.zipWithNext().minOf { (a,b) ->
                val dx = b.x-a.x
                val dy = b.y-a.y
                val t = (((point.x-a.x)*dx + (point.y-a.y)*dy)/(dx*dx+dy*dy)).coerceIn(0.0,1.0)
                hypot(point.x-a.x-t*dx,point.y-a.y-t*dy)
            }
            if (d <= distance) { best=element; distance=d }
        }
        return best
    }
}

/** Session-only geometry history. Names are retained from the current document. */
class MapEditHistory private constructor(
    val current: MapDocument,
    private val past: List<List<MapElement>>,
    private val future: List<List<MapElement>>
) {
    constructor(doc: MapDocument):this(doc,emptyList(),emptyList())
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()
    private fun withElements(elements: List<MapElement>) =
        MapDocument(current.id,current.workspaceId,current.name,elements)

    fun record(next: MapDocument): MapEditHistory {
        require(next.id==current.id && next.workspaceId==current.workspaceId)
        if(next.elements==current.elements) return MapEditHistory(next,past,future)
        return MapEditHistory(next,(past+listOf(current.elements)).takeLast(30),emptyList())
    }
    fun undo(): MapEditHistory {
        if(!canUndo) return this
        return MapEditHistory(withElements(past.last()),past.dropLast(1),listOf(current.elements)+future)
    }
    fun redo(): MapEditHistory {
        if(!canRedo) return this
        return MapEditHistory(withElements(future.first()),(past+listOf(current.elements)).takeLast(30),future.drop(1))
    }
}
