package org.edenready.spike
import kotlin.math.abs
fun main() {
    val m = fixture()
    check(m.items.size == 10)
    val moved = m.move("exit",5.0,10.0)
    check(m.items.first { it.id == "exit" }.points[0] == Point(140.0,190.0))
    check(moved.items.first { it.id == "exit" }.points[0] == Point(145.0,200.0))
    check(moved.remove("exit").items.size == 9)
    check(runCatching { m.add(m.items[0]) }.isFailure)
    check(runCatching { Point(Double.NaN,0.0) }.isFailure)
    check(runCatching { Item("bad",Kind.WALL,listOf(Point(0.0,0.0),Point(0.0,0.0)),"") }.isFailure)
    check(runCatching { m.move("missing",0.0,0.0) }.isFailure)
    val v = Viewport(2.0,10.0,20.0)
    val p = Point(30.0,40.0)
    val (x,y) = v.screen(p)
    check(v.world(x,y) == p)
    val zoom = v.transform(x,y,0.0,0.0,1.5)
    val (xx,yy) = zoom.screen(p)
    check(abs(xx-x)<1e-8 && abs(yy-y)<1e-8)
    check(v.transform(x,y,0.0,0.0,100.0).scale==8.0)
    println("Native geometry probe passed")
}
