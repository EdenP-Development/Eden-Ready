package com.edenpractical.ready.core

import org.junit.Assert.*
import org.junit.Test
import com.edenpractical.ready.core.ImportTransaction.Record
import com.edenpractical.ready.core.ImportTransaction.Status

class ImportTransactionTest {
    private class MemoryBackend:ImportTransaction.Backend {
        val records=mutableMapOf<Record,ByteArray>()
        var pending:ByteArray?=null
        var failAt:Int?=null
        var writes=0
        private fun boundary() {if(++writes==failAt) error("Synthetic interruption")}
        override fun read(record:Record)=records[record]?.copyOf()
        override fun replace(record:Record,bytes:ByteArray) {boundary(); records[record]=bytes.copyOf()}
        override fun readJournal(maxBytes:Int)=pending?.copyOf()?.also {require(it.size<=maxBytes)}
        override fun replaceJournal(bytes:ByteArray) {boundary();pending=bytes.copyOf()}
        override fun clearJournal() {boundary();pending=null}
    }
    private fun raw(s:String)=("eden-local\n1\n"+s).toByteArray(Charsets.UTF_8)
    private fun candidate():Map<Record,ByteArray> {
        val book=WorkspaceBook().add("Synthetic import",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        return mapOf(Record.WORKSPACE to raw(WorkspaceCodec.encode(book)),
            Record.PLANS to raw(PlanCatalogCodec.encode(PlanCatalog().create(book,w,"Synthetic plan"))),
            Record.MAPS to raw(MapCatalogCodec.encode(MapCatalog().create(book,w,"Synthetic map"))),
            Record.LOCATIONS to raw(LocationDirectoryCodec.encode(LocationDirectory().create(book,w,"Synthetic shelter"))))
    }
    private fun empty()=Record.entries.associateWith {null as ByteArray?}
    private fun assertRecords(expected:Map<Record,ByteArray>,backend:MemoryBackend) {
        assertEquals(expected.keys,backend.records.keys)
        expected.forEach { (r,b)->assertArrayEquals(b,backend.records[r]) }
    }
    @Test fun successfulCommitAndIdempotentRecovery() {
        val b=MemoryBackend()
        val next=candidate()
        assertEquals(Status.COMMITTED,ImportTransaction(b).commit(empty(),next))
        assertRecords(next,b)
        assertNull(b.pending)
        assertEquals(Status.NO_PENDING,ImportTransaction(b).recover())
    }
    @Test fun interruptionsBeforeEachWriteRecoverToCompleteState() {
        val next=candidate()
        for(point in 1..6) {
            val b=MemoryBackend()
            b.failAt=point
            assertEquals(Status.BLOCKED,ImportTransaction(b).commit(empty(),next))
            b.failAt=null
            if(point==1) {
                assertEquals(Status.NO_PENDING,ImportTransaction(b).recover())
                assertTrue(b.records.isEmpty())
            } else {
                assertEquals(Status.RECOVERED,ImportTransaction(b).recover())
                assertRecords(next,b)
                assertNull(b.pending)
                assertEquals(Status.NO_PENDING,ImportTransaction(b).recover())
            }
        }
    }
    @Test fun staleExpectedSnapshotDoesNotWriteJournal() {
        val b=MemoryBackend()
        val existing=candidate()
        b.records.putAll(existing)
        assertEquals(Status.BLOCKED,ImportTransaction(b).commit(empty(),candidate()))
        assertEquals(0,b.writes)
        assertNull(b.pending)
        assertRecords(existing,b)
    }
    @Test fun unexpectedRecordBlocksRecoveryWithoutMoreWrites() {
        val b=MemoryBackend()
        b.failAt=3
        assertEquals(Status.BLOCKED,ImportTransaction(b).commit(empty(),candidate()))
        b.records[Record.LOCATIONS]=byteArrayOf(9)
        b.failAt=null
        val writes=b.writes
        val journal=b.pending!!.copyOf()
        assertEquals(Status.BLOCKED,ImportTransaction(b).recover())
        assertEquals(writes,b.writes)
        assertArrayEquals(byteArrayOf(9),b.records[Record.LOCATIONS])
        assertArrayEquals(journal,b.pending)
    }
    @Test fun corruptedJournalAndInvalidCandidatePreservedWithoutWrites() {
        val b=MemoryBackend()
        b.pending=byteArrayOf(1,2,3)
        assertEquals(Status.BLOCKED,ImportTransaction(b).recover())
        assertEquals(0,b.writes)
        assertArrayEquals(byteArrayOf(1,2,3),b.pending)
        b.pending=null
        val bad=candidate().toMutableMap()
        bad[Record.WORKSPACE]=byteArrayOf(2)
        assertEquals(Status.BLOCKED,ImportTransaction(b).commit(empty(),bad))
        assertEquals(0,b.writes)
    }
}
