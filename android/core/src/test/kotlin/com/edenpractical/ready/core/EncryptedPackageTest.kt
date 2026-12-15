package com.edenpractical.ready.core

import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class EncryptedPackageTest {
    private fun payload():ByteArray {
        val book=WorkspaceBook().add("Private synthetic workspace",WorkspaceCategory.RESIDENCE)
        val metadata=PortableEnvelope.Metadata(Instant.parse("2026-12-15T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE,"Synthetic sender")
        return PortableEnvelope.encode(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            metadata,book.selectedId!!,book,PlanCatalog(),MapCatalog(),LocationDirectory()))
    }
    private fun password()="synthetic-passphrase-01".toCharArray()
    private fun rejected(action:()->Unit) {
        try {action();fail("Invalid package accepted")} catch(_:Exception) {}
    }
    @Test fun roundtripUsesFreshRandomSaltAndNonceAndHidesMetadata() {
        val raw=payload()
        val p=password()
        val first=EncryptedPackage.encrypt(raw,p)
        val second=EncryptedPackage.encrypt(raw,p)
        assertFalse(first.contentEquals(second))
        assertFalse(first.toString(Charsets.ISO_8859_1).contains("Synthetic sender"))
        assertFalse(first.toString(Charsets.ISO_8859_1).contains("eden-ready-package-v1"))
        assertArrayEquals(raw,EncryptedPackage.decrypt(first,p))
        assertArrayEquals(raw,EncryptedPackage.decrypt(second,p))
        assertArrayEquals(password(),p)
    }
    @Test fun wrongPasswordAndAuthenticatedTamperingRejected() {
        val encoded=EncryptedPackage.encrypt(payload(),password())
        rejected {EncryptedPackage.decrypt(encoded,"synthetic-passphrase-02".toCharArray())}
        val headerStart="eden-ready-encrypted-v1\n".length
        for(index in listOf(headerStart,headerStart+16,headerStart+28,encoded.lastIndex)) {
            val altered=encoded.copyOf()
            altered[index]=(altered[index].toInt() xor 1).toByte()
            rejected {EncryptedPackage.decrypt(altered,password())}
        }
    }
    @Test fun malformedLengthsVersionsAndPlaintextRejected() {
        val raw=payload()
        val encoded=EncryptedPackage.encrypt(raw,password())
        rejected {EncryptedPackage.decrypt(raw,password())}
        rejected {EncryptedPackage.decrypt(encoded.copyOf(10),password())}
        rejected {EncryptedPackage.decrypt(ByteArray(EncryptedPackage.maxBytes+1),password())}
        val version=encoded.copyOf().apply {this[0]=0}
        rejected {EncryptedPackage.decrypt(version,password())}
        rejected {EncryptedPackage.decrypt(encoded.copyOf(encoded.size-1),password())}
        rejected {EncryptedPackage.decrypt(encoded+byteArrayOf(0),password())}
    }
    @Test fun invalidPayloadAndPasswordRejectedBeforeEncryption() {
        rejected {EncryptedPackage.encrypt("not a package".toByteArray(),password())}
        for(p in listOf("", "short", " ".repeat(16), "a".repeat(129),"synthetic-passphrase-\u00e9")) {
            rejected {EncryptedPackage.encrypt(payload(),p.toCharArray())}
        }
    }
}
