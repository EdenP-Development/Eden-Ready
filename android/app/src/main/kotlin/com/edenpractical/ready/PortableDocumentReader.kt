package com.edenpractical.ready

import com.edenpractical.ready.core.*
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal class ReviewedImport private constructor(raw:ByteArray) {
    private val payload=raw.copyOf()
    val byteCount:Int get()=payload.size
    val preview:PortableImport.Preview get()=PortableImport.preview(payload.copyOf())
    fun bytesForImport()=payload.copyOf()
    companion object {
        fun read(open:()->InputStream?):ReviewedImport {
            return fromValidated(readBounded(open,PortableEnvelope.MAX_BYTES))
        }
        internal fun fromValidated(bytes:ByteArray):ReviewedImport {
            PortableImport.preview(bytes)
            return ReviewedImport(bytes)
        }
    }
}

internal fun readBounded(open:()->InputStream?,limit:Int):ByteArray =
            requireNotNull(open()).use {input->
                val out=ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                while(true) {
                    val n=input.read(buffer)
                    if(n<0)break
                    require(n>0 && n<=limit-out.size())
                    out.write(buffer,0,n)
                }
                out.toByteArray()
            }
