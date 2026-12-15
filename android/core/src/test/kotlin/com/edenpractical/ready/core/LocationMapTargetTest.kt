package com.edenpractical.ready.core

import java.util.UUID
import java.net.URLDecoder
import org.junit.Test
import org.junit.Assert.*

class LocationMapTargetTest {
    private fun location(address:String="",point:GeoCoordinates?=null,name:String="Synthetic place")=
        SavedLocation(UUID.randomUUID().toString(),UUID.randomUUID().toString(),name,address=address,coordinates=point)

    @Test fun addressIsEncodedAsSingleQuery() {
        val address="Synthetic & Place #5?x=1 + ü"
        val uri=LocationMapTarget.uri(location(address))!!
        assertTrue(uri.startsWith("geo:0,0?q="))
        assertFalse(uri.contains("&"))
        assertFalse(uri.contains("#"))
        assertEquals(address,URLDecoder.decode(uri.substringAfter("?q="),"UTF-8"))
    }
    @Test fun coordinatesTakePrecedenceAndPreservePrecision() {
        val uri=LocationMapTarget.uri(location("Ignored address",GeoCoordinates(0.0000001,-45.25),"Synthetic & pin"))!!
        assertTrue(uri.startsWith("geo:0.00000010,-45.25?q=") || uri.startsWith("geo:0.0000001,-45.25?q="))
        assertFalse(uri.contains("Ignored"))
        assertEquals("0.00000010,-45.25 (Synthetic & pin)".replace("00000010","0000001"),
            URLDecoder.decode(uri.substringAfter("?q="),"UTF-8").replace("00000010","0000001"))
    }
    @Test fun missingLocationHasNoTargetAndZeroCoordinatesAreValid() {
        assertNull(LocationMapTarget.uri(location(" ")))
        assertNotNull(LocationMapTarget.uri(location(point=GeoCoordinates(0.0,0.0))))
    }
}
