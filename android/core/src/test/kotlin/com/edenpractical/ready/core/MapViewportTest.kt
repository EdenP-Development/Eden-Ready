package com.edenpractical.ready.core
import org.junit.Test
import org.junit.Assert.*
class MapViewportTest {
    @Test fun coordinateRoundTrip(){
        val p=MapPoint(30.0,40.0);val v=MapViewport(2.0,10.0,-20.0)
        val (x,y)=v.screen(p);assertEquals(p,v.world(x,y))
    }
    @Test fun focalZoom(){
        val v=MapViewport();val p=v.world(80.0,90.0)
        val next=v.transform(80.0,90.0,0.0,0.0,2.0)
        val (x,y)=next.screen(p);assertEquals(80.0,x,0.0001);assertEquals(90.0,y,0.0001)
    }
    @Test fun pan(){
        val v=MapViewport().transform(0.0,0.0,50.0,-40.0,1.0)
        assertEquals(50.0,v.x,0.0);assertEquals(-40.0,v.y,0.0)
    }
    @Test fun zoomBounds(){
        assertEquals(8.0,MapViewport().transform(0.0,0.0,0.0,0.0,100.0).scale,0.0)
        assertEquals(0.25,MapViewport().transform(0.0,0.0,0.0,0.0,0.001).scale,0.0)
    }
    @Test fun invalidTransform(){
        assertTrue(runCatching{MapViewport().transform(0.0,0.0,0.0,0.0,0.0)}.isFailure)
        assertTrue(runCatching{MapViewport().transform(Double.NaN,0.0,0.0,0.0,1.0)}.isFailure)
    }
}
