package com.edenpractical.ready.core

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import java.util.Base64

/** Engineering plaintext envelope; digests detect corruption, not authenticity. */
object PortableEnvelope {
    const val MAX_BYTES=8*1024*1024
    const val MAX_SECTION=1024*1024
    private val kinds=setOf("workspace","plans","maps","locations")
    data class Section(val kind:String,val payload:String)
    data class Package(val id:String,val sections:List<Section>)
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
            append("eden-ready-package-v1\n").append(value.id)
            for(section in sections.sortedBy {it.kind}) {
                val b=bytes(section.payload)
                require(b.size<=MAX_SECTION)
                append('\n').append(section.kind).append('|').append(b.size).append('|')
                    .append(digest(b)).append('|').append(Base64.getUrlEncoder().withoutPadding().encodeToString(b))
            }
        }
        return bytes(text).also {require(it.size<=MAX_BYTES)}
    }
    fun decode(input:ByteArray):Package {
        require(input.size<=MAX_BYTES)
        val lines=utf8(input).split('\n',limit=7)
        require(lines.size in 3..6 && lines[0]=="eden-ready-package-v1")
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
        validate(lines[1],sections)
        return Package(lines[1],sections)
    }
}
