package com.edenpractical.ready

import androidx.test.platform.app.InstrumentationRegistry
import com.edenpractical.ready.core.*
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class ReviewedImportTest {
    private fun fixture():ReviewedExport {
        val book=WorkspaceBook().add("Synthetic received household",WorkspaceCategory.RESIDENCE)
        val w=book.selectedId!!
        val metadata=PortableEnvelope.Metadata(Instant.parse("2026-12-14T12:00:00Z"),
            PortableEnvelope.Scope.WORKSPACE,"Synthetic sender","Rev 2")
        val plans=PlanCatalog().create(book,w,"Synthetic received plan")
        return ReviewedExport.prepare(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            metadata,w,book,plans,MapCatalog(),LocationDirectory()))
    }
    private fun rejected(open:()->InputStream?) {
        assertTrue(runCatching {ReviewedImport.read(open)}.isFailure)
    }
    @Test fun nativeFileReadRetainsExactReviewedBytes() {
        val source=fixture()
        val file=File.createTempFile("received-",".edenready",
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        try {
            file.writeBytes(source.bytesForSave())
            val reviewed=ReviewedImport.read {file.inputStream()}
            assertEquals(source.byteCount,reviewed.byteCount)
            assertEquals(source.preview.packageId,reviewed.preview.packageId)
            assertEquals(source.preview.metadata,reviewed.preview.metadata)
            assertEquals("Synthetic received plan",reviewed.preview.snapshot.plans.plans.single().title)
            reviewed.bytesForImport().fill(0)
            file.writeText("Changed after review")
            assertArrayEquals(source.bytesForSave(),reviewed.bytesForImport())
        } finally {file.delete()}
    }
    @Test fun rejectsCorruptionTruncationAndUnavailableFiles() {
        val valid=fixture().bytesForSave()
        rejected {null}
        rejected {throw IOException("Synthetic denied")}
        rejected {ByteArrayInputStream(byteArrayOf())}
        rejected {ByteArrayInputStream(valid.copyOf(valid.size-1))}
        rejected {ByteArrayInputStream(valid+byteArrayOf(0))}
        rejected {ByteArrayInputStream(valid.copyOf().apply {this[0]=0})}
    }
    @Test fun rejectsOversizeAndNonProgressingStreamsAndClosesThem() {
        var closed=false
        var remaining=PortableEnvelope.MAX_BYTES+1
        rejected {object:InputStream() {
            override fun read():Int=if(remaining-- >0) 65 else -1
            override fun read(b:ByteArray,off:Int,len:Int):Int {
                if(remaining<=0)return -1
                val n=minOf(remaining,len)
                b.fill(65.toByte(),off,off+n)
                remaining-=n
                return n
            }
            override fun close(){closed=true}
        }}
        assertTrue(closed)
        closed=false
        rejected {object:InputStream() {
            override fun read():Int=0
            override fun read(b:ByteArray,off:Int,len:Int):Int=0
            override fun close(){closed=true}
        }}
        assertTrue(closed)
    }
}
