package com.edenpractical.ready

import androidx.test.platform.app.InstrumentationRegistry
import com.edenpractical.ready.core.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class PortableDocumentWriterTest {
    private fun reviewed():ReviewedExport {
        val book=WorkspaceBook().add("Synthetic export",WorkspaceCategory.RESIDENCE)
        val meta=PortableEnvelope.Metadata(Instant.parse("2026-12-14T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE)
        return ReviewedExport.prepare(PortablePackageBuilder.build(UUID.randomUUID().toString(),
            meta,book.selectedId!!,book,PlanCatalog(),MapCatalog(),LocationDirectory()))
    }
    @Test fun exactNativeFileRoundtrip() {
        val reviewed=reviewed()
        val file=File.createTempFile("synthetic-export-",".edenready",
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)
        try {
            assertTrue(PortableDocumentWriter.write(reviewed,{file.outputStream()},{file.inputStream()}))
            assertArrayEquals(reviewed.bytesForSave(),file.readBytes())
            assertEquals(reviewed.preview.packageId,PortableImport.preview(file.readBytes()).packageId)
        } finally {file.delete()}
    }
    @Test fun failedOrAlteredDestinationNeverReportsSuccess() {
        val reviewed=reviewed()
        val expected=reviewed.bytesForSave()
        assertFalse(PortableDocumentWriter.write(reviewed,{null},{ByteArrayInputStream(expected)}))
        assertFalse(PortableDocumentWriter.write(reviewed,{throw IOException("Synthetic denied")},{null}))
        assertFalse(PortableDocumentWriter.write(reviewed,{ByteArrayOutputStream()},{null}))
        for(actual in listOf(expected.copyOf(expected.size-1),expected+byteArrayOf(0),
            expected.copyOf().apply {this[0]=(this[0].toInt() xor 1).toByte()})) {
            assertFalse(PortableDocumentWriter.write(reviewed,{ByteArrayOutputStream()},{ByteArrayInputStream(actual)}))
        }
        assertArrayEquals(expected,reviewed.bytesForSave())
    }
}
