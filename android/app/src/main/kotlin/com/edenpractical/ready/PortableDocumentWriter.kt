package com.edenpractical.ready

import com.edenpractical.ready.core.ReviewedExport
import java.io.InputStream
import java.io.OutputStream

/** Success requires exact readback, including EOF; caller owns explicit destination consent. */
internal object PortableDocumentWriter {
    fun write(reviewed:ReviewedExport,openOutput:()->OutputStream?,openInput:()->InputStream?):Boolean =
        writeExact(reviewed.bytesForSave(),openOutput,openInput)

    internal fun writeExact(expected:ByteArray,openOutput:()->OutputStream?,openInput:()->InputStream?):Boolean =
        runCatching {
            requireNotNull(openOutput()).use {it.write(expected)}
            requireNotNull(openInput()).use {input->
                val buffer=ByteArray(expected.size+1)
                var count=0
                while(count<buffer.size) {
                    val n=input.read(buffer,count,buffer.size-count)
                    if(n<0)break
                    require(n>0)
                    count+=n
                }
                require(count==expected.size && buffer.copyOf(count).contentEquals(expected))
            }
        }.isSuccess
}
