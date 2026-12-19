package com.edenpractical.ready

import com.edenpractical.ready.core.*
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class EncryptedDocumentTest {
    private fun reviewed():ReviewedExport {
        val book=WorkspaceBook().add("Synthetic encrypted document",WorkspaceCategory.RESIDENCE)
        return ReviewedExport.prepare(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            PortableEnvelope.Metadata(Instant.parse("2026-12-15T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE),
            book.selectedId!!,book,PlanCatalog(),MapCatalog(),LocationDirectory()))
    }
    private fun password()="synthetic-document-01".toCharArray()
    private fun rejected(action:()->Unit) {
        try {action();fail("Unexpected acceptance")} catch(_:Exception) {}
    }
    @Test fun exactCiphertextReadbackAndUnlock() {
        val source=reviewed()
        val password=password()
        val prepared=EncryptedDocument.prepare(source,password)
        password.fill('\u0000')
        val destination=ByteArrayOutputStream()
        assertTrue(prepared.write({destination},{destination.toByteArray().inputStream()}))
        val encoded=destination.toByteArray()
        assertEquals(prepared.byteCount,encoded.size)
        val locked=LockedDocument.read {encoded.inputStream()}
        rejected {locked.unlock("wrong-password-000".toCharArray())}
        assertArrayEquals(source.bytesForSave(),locked.unlock(password()).bytesForImport())
        rejected {ReviewedImport.read {encoded.inputStream()}}
        rejected {LockedDocument.read {source.bytesForSave().inputStream()}.unlock(password())}
    }
    @Test fun damagedOrOversizeDocumentsNeverYieldReview() {
        val source=reviewed()
        val prepared=EncryptedDocument.prepare(source,password())
        val destination=ByteArrayOutputStream()
        assertTrue(prepared.write({destination},{destination.toByteArray().inputStream()}))
        val encoded=destination.toByteArray()
        val altered=encoded.copyOf().apply {this[lastIndex]=(this[lastIndex].toInt() xor 1).toByte()}
        assertFalse(prepared.write({ByteArrayOutputStream()},{altered.inputStream()}))
        rejected {LockedDocument.read {altered.inputStream()}.unlock(password())}
        rejected {LockedDocument.read {ByteArray(EncryptedPackage.maxBytes+1).inputStream()}}
        rejected {LockedDocument.read {null}}
    }
}
