package com.edenpractical.ready

import android.net.Uri
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.edenpractical.ready.core.*
import java.io.File
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class EncryptedOperationTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun password()="synthetic-operation-01".toCharArray()
    private fun reviewed():ReviewedExport {
        val book=WorkspaceBook().add("Synthetic encrypted operation",WorkspaceCategory.RESIDENCE)
        return ReviewedExport.prepare(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            PortableEnvelope.Metadata(Instant.parse("2026-12-15T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE),
            book.selectedId!!,book,PlanCatalog(),MapCatalog(),LocationDirectory()))
    }
    private fun awaitIdle(s:ActivityScenario<MainActivity>,predicate:(MainActivity)->Boolean) {
        val deadline=SystemClock.elapsedRealtime()+30000
        while(SystemClock.elapsedRealtime()<deadline) {
            var idle=false
            s.onActivity {idle=predicate(it)}
            if(idle)return
            Thread.sleep(50)
        }
        fail("Encrypted operation did not complete")
    }
    @Test fun measureAuthenticatedPackageOperations() {
        val raw=reviewed().bytesForSave()
        val secret=password()
        try {
            repeat(3) { sample->
                val start=SystemClock.elapsedRealtimeNanos()
                val encoded=EncryptedPackage.encrypt(raw,secret)
                val encryptedAt=SystemClock.elapsedRealtimeNanos()
                val decoded=EncryptedPackage.decrypt(encoded,secret)
                val decryptedAt=SystemClock.elapsedRealtimeNanos()
                try {
                    assertArrayEquals(raw,decoded)
                    val wrong="synthetic-operation-02".toCharArray()
                    val wrongStart=SystemClock.elapsedRealtimeNanos()
                    try {
                        assertTrue(runCatching {EncryptedPackage.decrypt(encoded,wrong)}.isFailure)
                    } finally {wrong.fill('\u0000')}
                    val rejectedAt=SystemClock.elapsedRealtimeNanos()
                    // Synthetic test only; no plaintext, keys, passwords or device identifiers.
                    android.util.Log.i("EdenCryptoPerf",
                        "CRYPTO_PERF api="+android.os.Build.VERSION.SDK_INT+
                        " sample="+(sample+1)+" bytes="+raw.size+
                        " encrypt_ms="+((encryptedAt-start)/1000000)+
                        " decrypt_ms="+((decryptedAt-encryptedAt)/1000000)+
                        " reject_ms="+((rejectedAt-wrongStart)/1000000))
                } finally {decoded.fill(0)}
            }
        } finally {raw.fill(0);secret.fill('\u0000')}
    }
    @Test fun encryptedPreparationAndWriteSurviveRecreationWithoutPlaintextFallback() {
        val source=reviewed()
        val secret=password()
        val duplicate=password()
        val file=File.createTempFile("synthetic-encrypted-op-",".edenready",context.cacheDir)
        lateinit var retained:ExportOperation
        try {
            ActivityScenario.launch(MainActivity::class.java).use {s->
                s.onActivity {
                    retained=it.exportOperation
                    retained.prepareEncrypted(source,secret)
                    assertTrue(retained.saving)
                    retained.prepareEncrypted(source,duplicate)
                    assertTrue(duplicate.all {c->c=='\u0000'})
                    assertFalse(retained.begin(source))
                }
                s.recreate()
                awaitIdle(s){!it.exportOperation.saving}
                s.onActivity {
                    assertSame(retained,it.exportOperation)
                    assertNotNull(retained.preparedEncrypted)
                    assertTrue(secret.all {c->c=='\u0000'})
                    assertFalse(retained.begin(source))
                    assertTrue(retained.beginEncrypted())
                    assertFalse(retained.beginEncrypted())
                }
                s.recreate()
                s.onActivity {it.exportOperation.result(Uri.fromFile(file),context.contentResolver,true)}
                awaitIdle(s){!it.exportOperation.saving}
                s.onActivity {assertEquals("Package saved and verified.",it.exportOperation.notice)}
                val encoded=file.readBytes()
                assertFalse(encoded.contentEquals(source.bytesForSave()))
                assertArrayEquals(source.bytesForSave(),EncryptedPackage.decrypt(encoded,password()))
            }
        } finally {file.delete()}
    }
    @Test fun wrongPasswordCanRetryAfterRecreationAndUnlockNeverCommits() {
        val source=reviewed()
        val file=File.createTempFile("synthetic-locked-op-",".edenready",context.cacheDir)
        file.writeBytes(EncryptedPackage.encrypt(source.bytesForSave(),password()))
        val wrong="synthetic-operation-02".toCharArray()
        val correct=password()
        lateinit var retained:ImportOperation
        try {
            ActivityScenario.launch(MainActivity::class.java).use {s->
                s.onActivity {
                    retained=it.importOperation
                    assertTrue(retained.begin(encrypted=true))
                }
                s.recreate()
                s.onActivity {
                    assertSame(retained,it.importOperation)
                    retained.result(Uri.fromFile(file),context.contentResolver,true)
                }
                awaitIdle(s){!it.importOperation.busy}
                s.onActivity {
                    assertNotNull(retained.locked)
                    assertNull(retained.reviewed)
                    retained.unlock(wrong)
                    assertTrue(retained.busy)
                }
                s.recreate()
                awaitIdle(s){!it.importOperation.busy}
                s.onActivity {
                    assertTrue(wrong.all {c->c=='\u0000'})
                    assertNotNull(retained.locked)
                    assertNull(retained.reviewed)
                    retained.unlock(correct)
                }
                s.recreate()
                awaitIdle(s){!it.importOperation.busy}
                s.onActivity {
                    assertSame(retained,it.importOperation)
                    assertTrue(correct.all {c->c=='\u0000'})
                    assertNull(retained.locked)
                    assertArrayEquals(source.bytesForSave(),requireNotNull(retained.reviewed).bytesForImport())
                    assertEquals("Package validated. Review before importing.",retained.notice)
                }
            }
        } finally {file.delete()}
    }
    @Test fun cancellationAndDiscardDoNotProduceFilesOrReviews() {
        val source=reviewed()
        val file=File.createTempFile("synthetic-cancel-op-",".edenready",context.cacheDir)
        val sentinel="unchanged synthetic destination".toByteArray()
        file.writeBytes(sentinel)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {s->
                s.onActivity {it.exportOperation.prepareEncrypted(source,password())}
                awaitIdle(s){!it.exportOperation.saving}
                s.onActivity {
                    assertNotNull(it.exportOperation.preparedEncrypted)
                    it.exportOperation.discardEncrypted()
                    assertFalse(it.exportOperation.beginEncrypted())
                    it.exportOperation.result(Uri.fromFile(file),context.contentResolver,true)
                    assertTrue(it.importOperation.begin(encrypted=true))
                    it.importOperation.result(null,context.contentResolver,true)
                    val unused=password()
                    it.importOperation.unlock(unused)
                    assertTrue(unused.all {c->c=='\u0000'})
                    assertNull(it.importOperation.locked)
                    assertNull(it.importOperation.reviewed)
                }
                assertArrayEquals(sentinel,file.readBytes())
            }
        } finally {file.delete()}
    }
}
