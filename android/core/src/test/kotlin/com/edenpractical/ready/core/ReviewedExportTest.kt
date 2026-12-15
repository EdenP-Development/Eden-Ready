package com.edenpractical.ready.core

import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class ReviewedExportTest {
    @Test fun exactBytesRemainIndependent() {
        val book=WorkspaceBook().add("Synthetic export",WorkspaceCategory.RESIDENCE)
        val meta=PortableEnvelope.Metadata(Instant.parse("2026-12-14T12:00:00Z"),PortableEnvelope.Scope.WORKSPACE)
        val pkg=PortablePackageBuilder.build(UUID.randomUUID().toString(),meta,book.selectedId!!,book,
            PlanCatalog(),MapCatalog(),LocationDirectory())
        val expected=PortableEnvelope.encode(pkg)
        val reviewed=ReviewedExport.prepare(pkg)
        reviewed.bytesForSave().fill(0)
        assertArrayEquals(expected,reviewed.bytesForSave())
        assertEquals(expected.size,reviewed.byteCount)
        assertEquals(pkg.id,reviewed.preview.packageId)
        assertEquals(meta,reviewed.preview.metadata)
        assertEquals(64,reviewed.sha256.length)
    }
}
