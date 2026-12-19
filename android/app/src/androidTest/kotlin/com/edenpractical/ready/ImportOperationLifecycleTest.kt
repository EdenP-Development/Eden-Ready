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

class ImportOperationLifecycleTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun packageBytes():ByteArray {
        val book=WorkspaceBook().add("Synthetic received",WorkspaceCategory.RESIDENCE)
        val metadata=PortableEnvelope.Metadata(Instant.parse("2026-12-15T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE)
        return ReviewedExport.prepare(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            metadata,book.selectedId!!,book,PlanCatalog(),MapCatalog(),LocationDirectory())).bytesForSave()
    }
    private fun awaitReview(scenario:ActivityScenario<MainActivity>) {
        val deadline=SystemClock.elapsedRealtime()+10000
        while(SystemClock.elapsedRealtime()<deadline) {
            var finished=false
            scenario.onActivity {finished=!it.importOperation.busy}
            if(finished)return
            Thread.sleep(50)
        }
        fail("Package validation did not finish")
    }
    @Test fun selectionAndReviewSurviveRecreationWithoutImplicitCommit() {
        val bytes=packageBytes()
        val file=File.createTempFile("synthetic-received-",".edenready",context.cacheDir)
        file.writeBytes(bytes)
        lateinit var retained:ImportOperation
        lateinit var review:ReviewedImport
        try {
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                scenario.onActivity {
                    retained=it.importOperation
                    assertTrue(retained.begin())
                    assertFalse(retained.begin())
                    assertNull(retained.reviewed)
                }
                scenario.recreate()
                scenario.onActivity {
                    assertSame(retained,it.importOperation)
                    retained.result(Uri.fromFile(file),context.contentResolver,true)
                }
                scenario.recreate()
                awaitReview(scenario)
                scenario.onActivity {
                    assertSame(retained,it.importOperation)
                    review=requireNotNull(retained.reviewed)
                    assertArrayEquals(bytes,review.bytesForImport())
                    assertEquals("Package validated. Review before importing.",retained.notice)
                }
                scenario.recreate()
                scenario.onActivity {
                    assertSame(review,it.importOperation.reviewed)
                    assertFalse(it.importOperation.busy)
                    it.importOperation.result(Uri.fromFile(file),context.contentResolver,true)
                    assertSame(review,it.importOperation.reviewed)
                }
            }
            assertArrayEquals(bytes,file.readBytes())
        } finally {file.delete()}
    }
    @Test fun explicitConfirmationIsSingleUseAndCompletionSurvivesRecreation() {
        val bytes=packageBytes()
        val file=File.createTempFile("synthetic-confirm-",".edenready",context.cacheDir)
        file.writeBytes(bytes)
        var calls=0
        lateinit var completion:(Boolean)->Unit
        lateinit var retained:ImportOperation
        lateinit var review:ReviewedImport
        try {
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                scenario.onActivity {
                    retained=it.importOperation
                    assertTrue(retained.begin())
                    retained.result(Uri.fromFile(file),context.contentResolver,true)
                }
                awaitReview(scenario)
                scenario.onActivity {
                    review=requireNotNull(retained.reviewed)
                    val stale=ReviewedImport.read {bytes.inputStream()}
                    retained.confirm(stale,"Synthetic copy"){_,_,_->fail("Stale review accepted")}
                    retained.confirm(review," "){_,_,_->fail("Blank name accepted")}
                    assertEquals(0,calls)
                    retained.confirm(review," Synthetic copy "){raw,name,done->
                        calls++
                        assertArrayEquals(bytes,raw)
                        assertEquals("Synthetic copy",name)
                        completion=done
                    }
                    assertTrue(retained.busy)
                    assertNull(retained.reviewed)
                    retained.confirm(review,"Duplicate"){_,_,_->fail("Duplicate confirmation accepted")}
                    assertFalse(retained.begin())
                }
                scenario.recreate()
                scenario.onActivity {
                    assertSame(retained,it.importOperation)
                    assertTrue(retained.busy)
                    completion(true)
                    assertFalse(retained.busy)
                    assertEquals("Independent workspace imported.",retained.notice)
                    retained.confirm(review,"Duplicate"){_,_,_->fail("Consumed review accepted")}
                }
                assertEquals(1,calls)
            }
        } finally {file.delete()}
    }
    @Test fun cancelledOrUnsolicitedPickerResultCannotCreateReview() {
        val bytes=packageBytes()
        val file=File.createTempFile("synthetic-expired-",".edenready",context.cacheDir)
        file.writeBytes(bytes)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {scenario->
                scenario.onActivity {assertTrue(it.importOperation.begin())}
                scenario.recreate()
                scenario.onActivity {
                    val operation=it.importOperation
                    operation.result(null,context.contentResolver,true)
                    assertFalse(operation.busy)
                    assertNull(operation.reviewed)
                    assertEquals("Import selection cancelled.",operation.notice)
                    operation.result(Uri.fromFile(file),context.contentResolver,true)
                    assertNull(operation.reviewed)
                    val fresh=ImportOperation()
                    fresh.result(Uri.fromFile(file),context.contentResolver,true)
                    assertFalse(fresh.busy)
                    assertNull(fresh.reviewed)
                    assertEquals("Import selection expired. Choose a package again.",fresh.notice)
                    assertTrue(fresh.begin())
                    fresh.result(Uri.fromFile(file),context.contentResolver,false)
                    assertFalse(fresh.busy)
                    assertNull(fresh.reviewed)
                    assertEquals("Test package reading disabled.",fresh.notice)
                }
            }
        } finally {file.delete()}
    }
}
