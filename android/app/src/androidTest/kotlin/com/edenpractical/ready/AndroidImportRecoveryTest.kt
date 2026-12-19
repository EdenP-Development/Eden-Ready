package com.edenpractical.ready

import androidx.test.platform.app.InstrumentationRegistry
import com.edenpractical.ready.core.*
import com.edenpractical.ready.core.ImportTransaction.Record
import com.edenpractical.ready.core.ImportTransaction.Status
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class AndroidImportRecoveryTest {
    private fun isolated(block:(File)->Unit) {
        val dir=kotlin.io.path.createTempDirectory(
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir.toPath(),
            "synthetic-import-").toFile()
        try {block(dir)} finally {dir.deleteRecursively()}
    }
    private fun raw(text:String)=("eden-local\n1\n"+text).toByteArray(Charsets.UTF_8)
    private fun records():Map<Record,ByteArray> {
        val book=WorkspaceBook().add("Synthetic imported workspace",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        return mapOf(Record.WORKSPACE to raw(WorkspaceCodec.encode(book)),
            Record.PLANS to raw(PlanCatalogCodec.encode(PlanCatalog().create(book,w,"Synthetic plan"))),
            Record.MAPS to raw(MapCatalogCodec.encode(MapCatalog().create(book,w,"Synthetic map"))),
            Record.LOCATIONS to raw(LocationDirectoryCodec.encode(LocationDirectory().create(book,w,"Synthetic shelter"))))
    }
    private fun empty()=Record.entries.associateWith {null as ByteArray?}
    @Test fun freshDirectoryAndNativeCommit()=isolated {dir->
        val backend=AndroidImportBackend(dir)
        assertEquals(Status.NO_PENDING,ImportTransaction(backend).recover())
        val expected=records()
        assertEquals(Status.COMMITTED,ImportTransaction(backend).commit(empty(),expected))
        val reopened=AndroidImportBackend(dir)
        expected.forEach {(r,bytes)->assertArrayEquals(bytes,reopened.read(r))}
        assertEquals(Status.NO_PENDING,ImportTransaction(reopened).recover())
        assertNull(reopened.readJournal(ImportTransaction.MAX_JOURNAL))
    }
    @Test fun interruptedNativeWritesRecoverWithFreshBackend()=isolated {root->
        for(point in 1..5) {
            val dir=File(root,"boundary-$point").apply {check(mkdir())}
            val backend=AndroidImportBackend(dir)
            val expected=records()
            var writes=0
            val interrupted=object:ImportTransaction.Backend by backend {
                override fun replace(record:Record,bytes:ByteArray) {
                    if(++writes==point)error("Synthetic interruption before record write")
                    backend.replace(record,bytes)
                }
                override fun clearJournal() {
                    if(point==5)error("Synthetic interruption before journal removal")
                    backend.clearJournal()
                }
            }
            assertEquals(Status.BLOCKED,ImportTransaction(interrupted).commit(empty(),expected))
            assertNotNull(backend.readJournal(ImportTransaction.MAX_JOURNAL))
            val reopened=AndroidImportBackend(dir)
            assertEquals(Status.RECOVERED,ImportTransaction(reopened).recover())
            expected.forEach {(r,bytes)->assertArrayEquals(bytes,reopened.read(r))}
            assertEquals(Status.NO_PENDING,ImportTransaction(AndroidImportBackend(dir)).recover())
        }
    }
    @Test fun ordinaryWriteGateTracksPendingRecovery()=isolated {dir->
        val backend=AndroidImportBackend(dir)
        assertTrue(backend.ordinaryWritesAllowed())
        val expected=records()
        val interrupted=object:ImportTransaction.Backend by backend {
            override fun replace(record:Record,bytes:ByteArray) {
                error("Synthetic interruption before first record write")
            }
        }
        assertEquals(Status.BLOCKED,ImportTransaction(interrupted).commit(empty(),expected))
        assertFalse(AndroidImportBackend(dir).ordinaryWritesAllowed())
        Record.entries.forEach {assertNull(backend.read(it))}
        assertEquals(Status.RECOVERED,ImportTransaction(AndroidImportBackend(dir)).recover())
        assertTrue(AndroidImportBackend(dir).ordinaryWritesAllowed())
        expected.forEach {(r,bytes)->assertArrayEquals(bytes,backend.read(r))}
    }
    @Test fun corruptedJournalPreservesNativeRecords()=isolated {dir->
        val backend=AndroidImportBackend(dir)
        val expected=records()
        assertEquals(Status.COMMITTED,ImportTransaction(backend).commit(empty(),expected))
        val corrupt=byteArrayOf(1,2,3,4)
        backend.replaceJournal(corrupt)
        val reopened=AndroidImportBackend(dir)
        assertFalse(reopened.ordinaryWritesAllowed())
        assertEquals(Status.BLOCKED,ImportTransaction(reopened).recover())
        assertFalse(reopened.ordinaryWritesAllowed())
        expected.forEach {(r,bytes)->assertArrayEquals(bytes,reopened.read(r))}
        assertArrayEquals(corrupt,reopened.readJournal(ImportTransaction.MAX_JOURNAL))
    }
}
