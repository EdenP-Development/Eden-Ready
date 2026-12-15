package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*

class LocationDirectoryTest {
    @Test fun coordinatesRequireFiniteValidPairs() {
        assertEquals(0.0,GeoCoordinates(0.0,0.0).latitude,0.0)
        GeoCoordinates(-90.0,180.0)
        assertThrows(IllegalArgumentException::class.java){GeoCoordinates(90.1,0.0)}
        assertThrows(IllegalArgumentException::class.java){GeoCoordinates(0.0,-180.1)}
        assertThrows(IllegalArgumentException::class.java){GeoCoordinates(Double.NaN,0.0)}
        assertThrows(IllegalArgumentException::class.java){GeoCoordinates(0.0,Double.POSITIVE_INFINITY)}
    }
    @Test fun workspaceIsolationAndIndependentEdits() {
        val first=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
        val a=first.selectedId!!
        val book=first.add("Synthetic facility",WorkspaceCategory.BUSINESS)
        val b=book.selectedId!!
        val initial=LocationDirectory().create(book,a,"Shelter",LocationCategory.SHELTER)
            .create(book,b,"Facility")
        val location=initial.forWorkspace(a).single()
        assertNull(initial.find(b,location.id))
        assertThrows(IllegalArgumentException::class.java){initial.replace(b,location)}
        val edited=initial.replace(a,location.copy(address="Synthetic address"))
        assertEquals(initial.forWorkspace(b),edited.forWorkspace(b))
        assertFalse(location.canOpenMap)
        assertTrue(edited.find(a,location.id)!!.canOpenMap)
        assertThrows(IllegalArgumentException::class.java){initial.create(book,"unknown","Place")}
        assertThrows(IllegalArgumentException::class.java){initial.create(book,a,"Duplicate",id=location.id)}
    }
    @Test fun roundTripPreservesOptionalAddressCoordinatesAndNotes() {
        val book=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        val directory=LocationDirectory().create(book,w,"Named place")
            .create(book,w,"Address only",address="Synthetic | address")
            .create(book,w,"Pin only",coordinates=GeoCoordinates(0.0,0.0))
            .create(book,w,"Both",LocationCategory.SHELTER,"Synthetic address",GeoCoordinates(12.5,-45.25),"Line one\nLine two ü")
        val raw=LocationDirectoryCodec.encode(directory)
        assertTrue(LocationDirectoryCodec.same(directory,LocationDirectoryCodec.decode(raw)))
        assertEquals(raw,LocationDirectoryCodec.encode(LocationDirectoryCodec.decode(raw)))
        assertEquals(listOf(false,true,true,true),directory.locations.map {it.canOpenMap})
        assertTrue(LocationDirectoryCodec.decode("locations-v1").locations.isEmpty())
    }
    @Test fun malformedRecordsRejected() {
        val book=WorkspaceBook().add("Synthetic",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        val raw=LocationDirectoryCodec.encode(LocationDirectory().create(book,w,"Pin",coordinates=GeoCoordinates(12.5,45.0)))
        val line=raw.lines().last()
        assertThrows(IllegalArgumentException::class.java){LocationDirectoryCodec.decode(raw+"\n"+line)}
        assertThrows(IllegalArgumentException::class.java){LocationDirectoryCodec.decode(raw.replace("|12.5|45.0|","|12.5||"))}
        assertThrows(IllegalArgumentException::class.java){LocationDirectoryCodec.decode(raw.replace("|12.5|45.0|","|NaN|45.0|"))}
        assertThrows(IllegalArgumentException::class.java){LocationDirectoryCodec.decode(raw.replace("locations-v1","locations-v2"))}
        assertThrows(IllegalArgumentException::class.java){LocationDirectoryCodec.decode(raw+"\nUnknown")}
    }
}
