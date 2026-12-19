package com.edenpractical.ready

import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.edenpractical.ready.core.*
import java.io.File
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class ExportOperationLifecycleTest {
    private fun reviewed():ReviewedExport {
        val book=WorkspaceBook().add("Synthetic lifecycle",WorkspaceCategory.RESIDENCE)
        val metadata=PortableEnvelope.Metadata(Instant.parse("2026-12-15T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE)
        return ReviewedExport.prepare(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            metadata,book.selectedId!!,book,PlanCatalog(),MapCatalog(),LocationDirectory()))
    }
    @Test fun approvedExportSurvivesActivityRecreationAndWritesExactBytes() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("synthetic-lifecycle-",".edenready",context.cacheDir)
        val approved=reviewed()
        lateinit var original:ExportOperation
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario->
                scenario.onActivity { activity->
                    original=activity.exportOperation
                    assertTrue(original.begin(approved))
                    assertFalse(original.begin(reviewed()))
                }
                scenario.recreate()
                scenario.onActivity { activity->
                    assertSame(original,activity.exportOperation)
                    assertTrue(original.saving)
                    original.result(Uri.fromFile(file),context.contentResolver,true)
                }
                val deadline=android.os.SystemClock.elapsedRealtime()+10000
                var finished=false
                while(android.os.SystemClock.elapsedRealtime()<deadline) {
                    scenario.onActivity {finished=!original.saving}
                    if(finished)break
                    Thread.sleep(50)
                }
                assertTrue("Export completion not observed",finished)
                scenario.onActivity {assertEquals("Package saved and verified.",original.notice)}
                assertArrayEquals(approved.bytesForSave(),file.readBytes())
                scenario.recreate()
                scenario.onActivity {assertSame(original,it.exportOperation);assertEquals("Package saved and verified.",it.exportOperation.notice)}
            }
        } finally {file.delete()}
    }
    @Test fun cancellationSurvivesRecreationAndFreshControllerCannotWriteUnreviewedBytes() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val file=File.createTempFile("synthetic-unapproved-",".edenready",context.cacheDir)
        val sentinel="unchanged synthetic destination".toByteArray()
        file.writeBytes(sentinel)
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario->
                scenario.onActivity {assertTrue(it.exportOperation.begin(reviewed()))}
                scenario.recreate()
                scenario.onActivity {
                    val operation=it.exportOperation
                    operation.result(null,context.contentResolver,true)
                    assertFalse(operation.saving)
                    assertEquals("Export cancelled.",operation.notice)
                    val fresh=ExportOperation()
                    fresh.result(Uri.fromFile(file),context.contentResolver,true)
                    assertFalse(fresh.saving)
                    assertEquals("Export not written. Prepare and review a new package.",fresh.notice)
                }
            }
            assertArrayEquals(sentinel,file.readBytes())
        } finally {file.delete()}
    }
}
