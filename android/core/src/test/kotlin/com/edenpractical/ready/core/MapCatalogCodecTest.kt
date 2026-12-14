package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.util.UUID

class MapCatalogCodecTest {
    private fun id()=UUID.randomUUID().toString()
    private fun fixture():MapCatalog {
        val w=id()
        val a=MapPoint(10.25,-20.5)
        val b=MapPoint(40.0,50.0)
        val elements=MapKind.entries.map { kind ->
            MapElement(id(),kind,when(kind) {
                MapKind.WALL,MapKind.DOOR,MapKind.PRIMARY_ROUTE,MapKind.ALTERNATE_ROUTE -> listOf(a,b)
                else -> listOf(a)
            },"Label | ü")
        }
        val first=MapDocument(id(),w,"Map | α",elements)
        val other=MapDocument(id(),id(),"Other")
        return MapCatalog(listOf(first,other),mapOf(w to first.id,other.workspaceId to other.id))
    }
    private class Memory(var bytes:ByteArray?=null,var fail:Boolean=false):RecordBackend {
        override fun read(maxBytes:Int)=bytes?.copyOf()
        override fun replace(bytes:ByteArray){if(fail) error("failure");this.bytes=bytes.copyOf()}
    }
    private fun store(b:Memory)=LocalStore(b,1,MapCatalogCodec,{MapCatalog()},{true},1048576)
    @Test fun allKindsAndUnicodeRoundTrip() {
        val original=fixture()
        val result=MapCatalogCodec.decode(MapCatalogCodec.encode(original))
        assertTrue(MapCatalogCodec.same(original,result))
        assertEquals(original.documents.first().elements,result.documents.first().elements)
        assertEquals(original.selections,result.selections)
        assertTrue(MapCatalogCodec.same(MapCatalog(),MapCatalogCodec.decode("maps-v1")))
    }
    @Test fun malformedAndFutureRecordsPreserved() {
        for(raw in listOf("eden-local\n1\nmaps-v1\nE|bad","eden-local\n2\nmaps-v2")) {
            val b=Memory(raw.toByteArray())
            val s=store(b)
            assertTrue(s.read().status in setOf(ReadStatus.INVALID,ReadStatus.UNSUPPORTED))
            assertEquals(WriteStatus.BLOCKED,s.write(fixture()))
            assertArrayEquals(raw.toByteArray(),b.bytes)
        }
    }
    @Test fun failedWriteRetainsPreviousCatalog() {
        val b=Memory()
        val original=fixture()
        assertEquals(WriteStatus.OK,store(b).write(original))
        val bytes=b.bytes!!.copyOf()
        b.fail=true
        assertEquals(WriteStatus.UNAVAILABLE,store(b).write(fixture()))
        assertArrayEquals(bytes,b.bytes)
        assertTrue(MapCatalogCodec.same(original,store(b).read().value))
    }
    @Test fun invalidOwnershipAndTrailingRecordsRejected() {
        val text=MapCatalogCodec.encode(fixture())
        assertThrows(IllegalArgumentException::class.java){MapCatalogCodec.decode(text+"\nS|"+id()+"|"+id())}
        assertThrows(IllegalStateException::class.java){MapCatalogCodec.decode(text+"\nUNKNOWN")}
    }
}
