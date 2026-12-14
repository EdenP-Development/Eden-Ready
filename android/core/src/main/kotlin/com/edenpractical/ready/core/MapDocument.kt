package com.edenpractical.ready.core

import java.util.UUID
import java.util.Collections
import kotlin.math.abs

data class MapPoint(val x: Double, val y: Double) {
    init { require(x.isFinite() && y.isFinite() && abs(x)<=100000 && abs(y)<=100000) }
}
enum class MapKind { WALL, DOOR, EXIT, PRIMARY_ROUTE, ALTERNATE_ROUTE, RALLY, EQUIPMENT }
private fun validMapId(id:String)=runCatching { UUID.fromString(id).toString()==id }.getOrDefault(false)
class MapElement(val id:String, val kind:MapKind, points:List<MapPoint>, val label:String="") {
    val points:List<MapPoint> = Collections.unmodifiableList(ArrayList(points))
    init {
        require(validMapId(id) && label.length<=100 && label.none { it.isISOControl() })
        require(when(kind){
            MapKind.WALL,MapKind.DOOR -> this.points.size==2
            MapKind.PRIMARY_ROUTE,MapKind.ALTERNATE_ROUTE -> this.points.size in 2..100
            else -> this.points.size==1
        })
        require(this.points.zipWithNext().none { (a,b)->a.x==b.x && a.y==b.y })
    }
    fun translated(dx:Double,dy:Double):MapElement {
        require(dx.isFinite() && dy.isFinite())
        return MapElement(id,kind,points.map { MapPoint(it.x+dx,it.y+dy) },label)
    }
    override fun equals(other:Any?)=other is MapElement && id==other.id && kind==other.kind && points==other.points && label==other.label
    override fun hashCode()=listOf(id,kind,points,label).hashCode()
}
/** Abstract drawing units, not measured distances. No routing or safety certification. */
class MapDocument(val id:String,val workspaceId:String,val name:String,elements:List<MapElement> = emptyList()) {
    val elements:List<MapElement> = Collections.unmodifiableList(ArrayList(elements))
    init {
        require(validMapId(id) && validMapId(workspaceId))
        require(name.isNotBlank() && name==name.trim() && name.length<=80 && name.none { it.isISOControl() })
        require(this.elements.size<=2000 && this.elements.map { it.id }.toSet().size==this.elements.size)
        require(this.elements.sumOf { it.points.size }<=20000)
    }
    private fun withElements(items:List<MapElement>)=MapDocument(id,workspaceId,name,items)
    fun add(element:MapElement)=withElements(elements+element)
    fun move(elementId:String,dx:Double,dy:Double):MapDocument {
        require(elements.any { it.id==elementId })
        return withElements(elements.map { if(it.id==elementId) it.translated(dx,dy) else it })
    }
    fun relabel(elementId:String,label:String):MapDocument {
        require(elements.any { it.id==elementId })
        return withElements(elements.map { if(it.id==elementId) MapElement(it.id,it.kind,it.points,label.trim()) else it })
    }
    fun movePoint(elementId:String,index:Int,dx:Double,dy:Double):MapDocument {
        val element=elements.first { it.id==elementId }
        require(index in element.points.indices && dx.isFinite() && dy.isFinite())
        val points=element.points.mapIndexed { i,p -> if(i==index) MapPoint(p.x+dx,p.y+dy) else p }
        return withElements(elements.map { if(it.id==elementId) MapElement(it.id,it.kind,points,it.label) else it })
    }
    fun remove(elementId:String):MapDocument {
        require(elements.any { it.id==elementId })
        return withElements(elements.filterNot { it.id==elementId })
    }
}
