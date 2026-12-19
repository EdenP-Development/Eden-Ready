package com.edenpractical.ready.core

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Base64

/**
 * Single-owner transaction engine. All ordinary record access must be excluded
 * during commit/recovery. Native integration must enforce that contract.
 * Backend replacements must be durable and atomic, or throw.
 */
class ImportTransaction(private val backend:Backend) {
    enum class Record(val maxBytes:Int) {
        WORKSPACE(65536), PLANS(1048576), MAPS(1048576), LOCATIONS(1048576)
    }
    interface Backend {
        fun read(record:Record):ByteArray?
        fun replace(record:Record,bytes:ByteArray)
        fun readJournal(maxBytes:Int):ByteArray?
        fun replaceJournal(bytes:ByteArray)
        fun clearJournal()
    }
    enum class Status { COMMITTED, NO_PENDING, RECOVERED, BLOCKED }
    private data class Entry(val before:ByteArray?,val after:ByteArray)
    companion object { const val MAX_JOURNAL=9*1024*1024 }
    private fun hash(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun same(a:ByteArray?,b:ByteArray?)=if(a==null)b==null else b!=null && a.contentEquals(b)
    private fun encoded(bytes:ByteArray?)=bytes?.let {Base64.getUrlEncoder().withoutPadding().encodeToString(it)} ?: "-"
    private fun decoded(s:String,max:Int):ByteArray? {
        if(s=="-")return null
        require(s.length.toLong()<=(max.toLong()*4+2)/3)
        return Base64.getUrlDecoder().decode(s).also {require(it.size<=max && encoded(it)==s)}
    }
    private fun recordText(bytes:ByteArray):String {
        val text=Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        require(text.startsWith("eden-local\n1\n"))
        return text.substring("eden-local\n1\n".length)
    }
    private fun validate(record:Record,bytes:ByteArray?) {
        if(bytes==null)return
        require(bytes.size<=record.maxBytes)
        val text=recordText(bytes)
        when(record) {
            Record.WORKSPACE -> WorkspaceCodec.decode(text)
            Record.PLANS -> PlanCatalogCodec.decode(text)
            Record.MAPS -> MapCatalogCodec.decode(text)
            Record.LOCATIONS -> LocationDirectoryCodec.decode(text)
        }
    }
    private fun validateSet(records:Map<Record,ByteArray?>) {
        require(records.keys==Record.entries.toSet())
        records.forEach { (r,b)->validate(r,b) }
        val book=records[Record.WORKSPACE]?.let {WorkspaceCodec.decode(recordText(it))} ?: WorkspaceBook()
        val plans=records[Record.PLANS]?.let {PlanCatalogCodec.decode(recordText(it))} ?: PlanCatalog()
        val maps=records[Record.MAPS]?.let {MapCatalogCodec.decode(recordText(it))} ?: MapCatalog()
        val locations=records[Record.LOCATIONS]?.let {LocationDirectoryCodec.decode(recordText(it))} ?: LocationDirectory()
        val ids=book.entries.map {it.id}.toSet()
        require(plans.plans.all {it.workspaceId in ids} && maps.documents.all {it.workspaceId in ids} && locations.locations.all {it.workspaceId in ids})
    }
    private fun journal(entries:Map<Record,Entry>):ByteArray {
        val body=Record.entries.joinToString("\n") {r->
            val e=entries.getValue(r)
            listOf(r.name,encoded(e.before),encoded(e.after)).joinToString("|")
        }.toByteArray(Charsets.UTF_8)
        return ("eden-import-journal-v1\n"+encoded(hash(body))+"\n").toByteArray(Charsets.UTF_8)+body
    }
    private fun parse(raw:ByteArray):Map<Record,Entry> {
        require(raw.size<=MAX_JOURNAL)
        val lines=Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString().split('\n',limit=7)
        require(lines.size==6 && lines[0]=="eden-import-journal-v1")
        val body=lines.drop(2).joinToString("\n").toByteArray(Charsets.UTF_8)
        require(encoded(hash(body))==lines[1])
        val pairs=lines.drop(2).map {line->
            val p=line.split('|',limit=3)
            require(p.size==3)
            val r=Record.valueOf(p[0])
            r to Entry(decoded(p[1],r.maxBytes),requireNotNull(decoded(p[2],r.maxBytes)))
        }
        require(pairs.map {it.first}==Record.entries)
        return pairs.toMap().also {entries->
            validateSet(entries.mapValues {it.value.before})
            validateSet(entries.mapValues {it.value.after})
        }
    }
    private fun finish(entries:Map<Record,Entry>) {
        // Preflight every record before touching any: unexpected data blocks recovery.
        for(r in Record.entries) {
            val e=entries.getValue(r); val actual=backend.read(r)
            require(same(actual,e.before)||same(actual,e.after)) {"Unexpected record during recovery"}
        }
        for(r in Record.entries) {
            val e=entries.getValue(r)
            if(!same(backend.read(r),e.after))backend.replace(r,e.after.copyOf())
            require(same(backend.read(r),e.after))
        }
        backend.clearJournal()
        require(backend.readJournal(MAX_JOURNAL)==null)
    }
    @Synchronized fun commit(expected:Map<Record,ByteArray?>,candidate:Map<Record,ByteArray>):Status = try {
        require(backend.readJournal(MAX_JOURNAL)==null)
        val before=expected.mapValues {it.value?.copyOf()}
        val after=candidate.mapValues {it.value.copyOf()}
        validateSet(before); validateSet(after)
        require(Record.entries.all {same(backend.read(it),before.getValue(it))})
        val entries=Record.entries.associateWith {Entry(before.getValue(it),after.getValue(it))}
        val raw=journal(entries)
        require(raw.size<=MAX_JOURNAL)
        backend.replaceJournal(raw)
        require(same(backend.readJournal(MAX_JOURNAL),raw))
        finish(entries)
        Status.COMMITTED
    } catch(_:Exception) {Status.BLOCKED}
    @Synchronized fun recover():Status {
        return try {
            val raw=backend.readJournal(MAX_JOURNAL) ?: return Status.NO_PENDING
            finish(parse(raw))
            Status.RECOVERED
        } catch(_:Exception) {Status.BLOCKED}
    }
}
