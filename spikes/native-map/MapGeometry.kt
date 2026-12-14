package org.edenready.spike

data class Point(val x: Double, val y: Double) {
    init { require(x.isFinite() && y.isFinite() && kotlin.math.abs(x) <= 100000 && kotlin.math.abs(y) <= 100000) }
}
enum class Kind { WALL, DOOR, EXIT, ROUTE, RALLY, EQUIPMENT }
data class Item(val id: String, val kind: Kind, val points: List<Point>, val label: String) {
    init {
        require(id.matches(Regex("[a-zA-Z0-9_-]{1,64}")) && label.length <= 100)
        require(when(kind) { Kind.WALL, Kind.DOOR -> points.size == 2; Kind.ROUTE -> points.size in 2..100; else -> points.size == 1 })
        require(points.zipWithNext().none { (a,b) -> a == b })
    }
}
data class MapState(val items: List<Item> = emptyList()) {
    init { require(items.size <= 2000 && items.map { it.id }.toSet().size == items.size) }
    fun add(item: Item) = MapState(items + item)
    fun move(id: String, dx: Double, dy: Double): MapState {
        require(items.any { it.id == id } && dx.isFinite() && dy.isFinite())
        return MapState(items.map { if(it.id == id) it.copy(points = it.points.map { p -> Point(p.x+dx,p.y+dy) }) else it })
    }
    fun remove(id: String) = MapState(items.filterNot { it.id == id })
}
data class Viewport(val scale: Double = 1.0, val x: Double = 0.0, val y: Double = 0.0) {
    init { require(scale.isFinite() && scale in 0.25..8.0 && x.isFinite() && y.isFinite()) }
    fun screen(p: Point) = Pair(p.x*scale+x,p.y*scale+y)
    fun world(sx: Double, sy: Double) = Point((sx-x)/scale,(sy-y)/scale)
    fun transform(cx: Double, cy: Double, dx: Double, dy: Double, factor: Double): Viewport {
        require(listOf(cx,cy,dx,dy,factor).all { it.isFinite() } && factor > 0)
        val s = (scale*factor).coerceIn(0.25,8.0)
        val ratio = s/scale
        return Viewport(s,cx-(cx-x)*ratio+dx,cy-(cy-y)*ratio+dy)
    }
}
fun fixture() = MapState(listOf(
    Item("w1",Kind.WALL,listOf(Point(20.0,20.0),Point(260.0,20.0)),""),
    Item("w2",Kind.WALL,listOf(Point(260.0,20.0),Point(260.0,180.0)),""),
    Item("w3",Kind.WALL,listOf(Point(20.0,180.0),Point(120.0,180.0)),""),
    Item("w4",Kind.WALL,listOf(Point(160.0,180.0),Point(260.0,180.0)),""),
    Item("w5",Kind.WALL,listOf(Point(20.0,20.0),Point(20.0,180.0)),""),
    Item("door",Kind.DOOR,listOf(Point(120.0,180.0),Point(160.0,180.0)),"Door"),
    Item("exit",Kind.EXIT,listOf(Point(140.0,190.0)),"Exit"),
    Item("route",Kind.ROUTE,listOf(Point(70.0,70.0),Point(140.0,70.0),Point(140.0,170.0)),"Route"),
    Item("rally",Kind.RALLY,listOf(Point(140.0,230.0)),"Rally"),
    Item("equipment",Kind.EQUIPMENT,listOf(Point(230.0,140.0)),"Equipment")
))
