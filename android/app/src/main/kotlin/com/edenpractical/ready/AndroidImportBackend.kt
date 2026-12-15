package com.edenpractical.ready

import com.edenpractical.ready.core.ImportTransaction
import com.edenpractical.ready.core.ImportTransaction.Record
import java.io.File
import java.io.IOException

/** Must be used on WorkspaceOwner's serialized worker, never concurrently with LocalStore. */
internal class AndroidImportBackend(dir:File):ImportTransaction.Backend {
    private val records=mapOf(
        Record.WORKSPACE to AtomicRecordBackend(File(dir,"workspaces.record")),
        Record.PLANS to AtomicRecordBackend(File(dir,"plans.record")),
        Record.MAPS to AtomicRecordBackend(File(dir,"maps.record")),
        Record.LOCATIONS to AtomicRecordBackend(File(dir,"locations.record"))
    )
    private val journalFile=File(dir,"import.journal")
    private val journal=AtomicRecordBackend(journalFile)
    override fun read(record:Record)=records.getValue(record).read(record.maxBytes)
    override fun replace(record:Record,bytes:ByteArray) {
        require(bytes.size<=record.maxBytes)
        records.getValue(record).replace(bytes)
    }
    override fun readJournal(maxBytes:Int):ByteArray? {
        require(maxBytes in 1..ImportTransaction.MAX_JOURNAL)
        return journal.read(maxBytes)
    }
    /** Serialized worker only: fail closed on pending or unreadable journal. */
    fun ordinaryWritesAllowed():Boolean =
        runCatching { readJournal(ImportTransaction.MAX_JOURNAL)==null }.getOrDefault(false)
    override fun replaceJournal(bytes:ByteArray) {
        require(bytes.size<=ImportTransaction.MAX_JOURNAL)
        journal.replace(bytes)
    }
    override fun clearJournal() {
        // A fully committed, replayable journal may survive a crash at deletion.
        // Never remove the base while an unexplained sidecar exists.
        if(File(journalFile.path+".bak").exists() || File(journalFile.path+".new").exists())
            throw IOException("Journal sidecar remains")
        if(journalFile.exists() && !journalFile.delete())throw IOException("Journal deletion failed")
    }
}
