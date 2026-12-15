package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*

class PlanCatalogCodecTest {
    private fun fixture():PlanCatalog {
        val first=WorkspaceBook().add("Synthetic home",WorkspaceCategory.RESIDENCE)
        val a=first.selectedId!!
        val book=first.add("Synthetic office",WorkspaceCategory.BUSINESS)
        val b=book.selectedId!!
        val catalog=PlanCatalog().create(book,a,"Plan | α").create(book,b,"Office")
        var plan=catalog.selected(a)!!.edit("Plan | α","Synthetic hazard","Line one\nLine two\tü")
        for(t in ContingencyTier.entries) plan=plan.arrange(t,"Synthetic | "+t.name)
        return catalog.replace(a,plan)
    }
    private class Memory(var bytes:ByteArray?=null,var fail:Boolean=false):RecordBackend {
        override fun read(maxBytes:Int)=bytes?.copyOf()
        override fun replace(bytes:ByteArray){if(fail) error("failure");this.bytes=bytes.copyOf()}
    }
    private fun store(b:Memory)=LocalStore(b,1,PlanCatalogCodec,{PlanCatalog()},{true},1048576)
    @Test fun roundTripPreservesTextAndSelections() {
        val value=fixture()
        val decoded=PlanCatalogCodec.decode(PlanCatalogCodec.encode(value))
        assertTrue(PlanCatalogCodec.same(value,decoded))
        assertEquals(value.selections,decoded.selections)
        assertEquals(value.plans.first().notes,decoded.plans.first().notes)
        assertEquals(value.plans.first().arrangements,decoded.plans.first().arrangements)
        assertTrue(PlanCatalogCodec.decode("plans-v1").plans.isEmpty())
    }
    @Test fun malformedAndFutureRecordsPreserved() {
        for(raw in listOf("eden-local\n1\nplans-v1\nA|PRIMARY|","eden-local\n2\nplans-v2")) {
            val b=Memory(raw.toByteArray())
            val s=store(b)
            assertTrue(s.read().status in setOf(ReadStatus.INVALID,ReadStatus.UNSUPPORTED))
            assertEquals(WriteStatus.BLOCKED,s.write(fixture()))
            assertArrayEquals(raw.toByteArray(),b.bytes)
        }
    }
    @Test fun failedWritePreservesOriginal() {
        val b=Memory()
        val value=fixture()
        assertEquals(WriteStatus.OK,store(b).write(value))
        val bytes=b.bytes!!.copyOf()
        b.fail=true
        assertEquals(WriteStatus.UNAVAILABLE,store(b).write(PlanCatalog()))
        assertArrayEquals(bytes,b.bytes)
        assertTrue(PlanCatalogCodec.same(value,store(b).read().value))
    }
}
