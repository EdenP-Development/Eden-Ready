package com.edenpractical.ready.core

import java.security.MessageDigest

/** Memory-only reviewed bytes. No automatic persistence or regeneration on export. */
class ReviewedExport private constructor(raw:ByteArray) {
    private val payload=raw.copyOf()
    val byteCount:Int get()=payload.size
    val sha256:String=MessageDigest.getInstance("SHA-256").digest(payload)
        .joinToString("") {"%02x".format(it.toInt() and 255)}
    val preview:PortableImport.Preview get()=PortableImport.preview(payload.copyOf())
    fun bytesForSave():ByteArray=payload.copyOf()
    companion object {
        fun prepare(pkg:PortableEnvelope.Package):ReviewedExport {
            val raw=PortableEnvelope.encode(pkg)
            PortableImport.preview(raw)
            return ReviewedExport(raw)
        }
    }
}
