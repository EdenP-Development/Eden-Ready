package com.edenpractical.ready

import com.edenpractical.ready.core.EncryptedPackage
import com.edenpractical.ready.core.ReviewedExport
import java.io.InputStream
import java.io.OutputStream

/** Exact ciphertext prepared before choosing a destination; no password retained. */
internal class EncryptedDocument private constructor(encoded:ByteArray) {
    private val payload=encoded.copyOf()
    val byteCount:Int get()=payload.size
    fun write(openOutput:()->OutputStream?,openInput:()->InputStream?):Boolean =
        PortableDocumentWriter.writeExact(payload.copyOf(),openOutput,openInput)
    companion object {
        /** Caller must invoke off main thread and owns password clearing. */
        fun prepare(reviewed:ReviewedExport,password:CharArray):EncryptedDocument {
            val raw=reviewed.bytesForSave()
            try {return EncryptedDocument(EncryptedPackage.encrypt(raw,password))}
            finally {raw.fill(0)}
        }
    }
}

/** Bounded ciphertext read; does not expose a review until authentication succeeds. */
internal class LockedDocument private constructor(encoded:ByteArray) {
    private val payload=encoded.copyOf()
    fun unlock(password:CharArray):ReviewedImport {
        val raw=EncryptedPackage.decrypt(payload,password)
        try {return ReviewedImport.fromValidated(raw)}
        finally {raw.fill(0)}
    }
    companion object {
        fun read(open:()->InputStream?):LockedDocument =
            LockedDocument(readBounded(open,EncryptedPackage.maxBytes))
    }
}
