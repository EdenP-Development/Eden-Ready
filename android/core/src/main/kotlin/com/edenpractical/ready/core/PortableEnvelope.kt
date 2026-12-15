package com.edenpractical.ready.core

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import java.time.Instant
import java.util.Base64

/** Engineering plaintext envelope; digests detect corruption, not authenticity. */
object PortableEnvelope {
    const val MAX_BYTES=8*1024*1024
    const val MAX_SECTION=1024*1024
    private val kinds=setOf("workspace","plans","maps","locations")
    data class Section(val kind:String,val payload:String)
    enum class Scope { SELECTED_PLANS, WORKSPACE }
    data class Metadata(val createdUtc:Instant,val scope:Scope,val sourceLabel:String="",val revision:String="") {
        init {
            require(sourceLabel.length<=160 && revision.length<=80)
            require(sourceLabel.none {it.isISOControl()} && revision.none {it.isISOControl()})
        }
    }
    data class Package(val id:String,val sections:List<Section>,val metadata:Metadata)
    private fun metadataField(text:String)=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes(text))
    private fun readField(text:String,maxChars:Int):String {
        require(text.length<=maxChars*6)
        val decoded=utf8(Base64.getUrlDecoder().decode(text))
        require(decoded.length<=maxChars && metadataField(decoded)==text)
        return decoded
    }
    private fun manifest(id:String,metadata:Metadata)=listOf(id,metadata.createdUtc.toString(),
        metadata.scope.name,metadataField(metadata.sourceLabel),metadataField(metadata.revision)).joinToString("|")
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun utf8(bytes:ByteArray)=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    private fun bytes(text:String):ByteArray {
        val b=text.toByteArray(Charsets.UTF_8)
        require(utf8(b)==text)
        return b
    }
    private fun validate(id:String,sections:List<Section>) {
        require(UUID.fromString(id).toString()==id)
        require(sections.size in 1..kinds.size)
        require(sections.all {it.kind in kinds} && sections.map {it.kind}.toSet().size==sections.size)
    }
    fun encode(value:Package):ByteArray {
        val sections=value.sections.toList()
        validate(value.id,sections)
        val text=buildString {
            val manifest=manifest(value.id,value.metadata)
            append("eden-ready-package-v1\n").append(manifest).append('|').append(digest(bytes(manifest)))
            for(section in sections.sortedBy {it.kind}) {
                require(section.payload.length<=MAX_SECTION)
                val b=bytes(section.payload)
                require(b.size<=MAX_SECTION)
                append('\n').append(section.kind).append('|').append(b.size).append('|')
                    .append(digest(b)).append('|').append(Base64.getUrlEncoder().withoutPadding().encodeToString(b))
            }
        }
        return bytes(text+"\nEND|"+digest(bytes(text))).also {require(it.size<=MAX_BYTES)}
    }
    fun decode(input:ByteArray):Package {
        require(input.size<=MAX_BYTES)
        val all=utf8(input).split('\n',limit=8)
        require(all.size in 4..7)
        val lines=all.dropLast(1)
        require(all.last()=="END|"+digest(bytes(lines.joinToString("\n"))))
        require(lines[0]=="eden-ready-package-v1")
        val m=lines[1].split('|',limit=6)
        require(m.size==6 && m[1].length<=40)
        require(digest(bytes(m.take(5).joinToString("|")))==m[5])
        val created=Instant.parse(m[1])
        require(created.toString()==m[1])
        val metadata=Metadata(created,Scope.valueOf(m[2]),readField(m[3],160),readField(m[4],80))
        val sections=lines.drop(2).map {line ->
            val f=line.split('|',limit=4)
            require(f.size==4 && f[0] in kinds)
            val n=f[1].toIntOrNull() ?: error("Invalid length")
            require(n in 0..MAX_SECTION && f[1]==n.toString())
            require(f[3].length.toLong()==(n.toLong()*4+2)/3)
            val b=Base64.getUrlDecoder().decode(f[3])
            require(b.size==n && Base64.getUrlEncoder().withoutPadding().encodeToString(b)==f[3])
            require(digest(b)==f[2])
            Section(f[0],utf8(b))
        }
        validate(m[0],sections)
        require(sections.map {it.kind}==sections.map {it.kind}.sorted())
        return Package(m[0],sections,metadata)
    }
}
