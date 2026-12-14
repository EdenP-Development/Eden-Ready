package com.edenpractical.ready.core

data class MapViewport(val scale:Double=1.0,val x:Double=0.0,val y:Double=0.0){
    init { require(scale in 0.25..8.0 && x.isFinite() && y.isFinite() && kotlin.math.abs(x)<=1000000 && kotlin.math.abs(y)<=1000000) }
    fun screen(p:MapPoint)=Pair(p.x*scale+x,p.y*scale+y)
    fun world(sx:Double,sy:Double)=MapPoint((sx-x)/scale,(sy-y)/scale)
    fun transform(cx:Double,cy:Double,dx:Double,dy:Double,factor:Double):MapViewport{
        require(listOf(cx,cy,dx,dy,factor).all{it.isFinite()} && factor>0)
        val s=(scale*factor).coerceIn(0.25,8.0)
        val ratio=s/scale
        return MapViewport(s,(cx-(cx-x)*ratio+dx).coerceIn(-1000000.0,1000000.0),(cy-(cy-y)*ratio+dy).coerceIn(-1000000.0,1000000.0))
    }
}
