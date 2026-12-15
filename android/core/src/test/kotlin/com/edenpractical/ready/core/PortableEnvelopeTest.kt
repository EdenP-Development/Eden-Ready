package com.edenpractical.ready.core

import org.junit.Test
import org.junit.Assert.*
import java.time.Instant

class PortableEnvelopeTest {
    private val id="12345678-1234-4234-8234-123456789abc"
    private val sample=PortableEnvelope.Package(id,listOf(
        PortableEnvelope.Section("workspace","Synthetic workspace"),
        PortableEnvelope.Section("plans","Synthetic plan\nUnicode: café")),
        PortableEnvelope.Metadata(Instant.parse("2026-12-14T12:00:00Z"),PortableEnvelope.Scope.SELECTED_PLANS,"Synthetic author","Rev 2"))
    private fun rejected(bytes:ByteArray) {
        assertTrue(runCatching {PortableEnvelope.decode(bytes)}.isFailure)
    }
    @Test fun deterministicRoundTrip() {
        val raw=PortableEnvelope.encode(sample)
        val decoded=PortableEnvelope.decode(raw)
        assertEquals(id,decoded.id)
        assertEquals(sample.metadata,decoded.metadata)
        assertEquals(sample.sections.sortedBy {it.kind},decoded.sections)
        assertArrayEquals(raw,PortableEnvelope.encode(decoded))
        assertArrayEquals(raw,PortableEnvelope.encode(sample.copy(sections=sample.sections.reversed())))
    }
    @Test fun corruptionAndTruncationRejected() {
        val raw=PortableEnvelope.encode(sample)
        val text=raw.toString(Charsets.UTF_8)
        val lines=text.split('\n').toMutableList()
        val fields=lines[2].split('|').toMutableList()
        fields[2]="0".repeat(64)
        lines[2]=fields.joinToString("|")
        rejected(lines.joinToString("\n").toByteArray())
        rejected(raw.copyOf(raw.size-1))
        rejected(raw+byteArrayOf(10))
    }
    @Test fun unsupportedAndDuplicateSectionsRejected() {
        val text=PortableEnvelope.encode(sample).toString(Charsets.UTF_8)
        rejected(text.replace("package-v1","package-v2").toByteArray())
        rejected(text.replace("plans|","inventory|").toByteArray())
        rejected((text+"\n"+text.split('\n')[2]).toByteArray())
        assertTrue(runCatching {PortableEnvelope.encode(sample.copy(sections=sample.sections+sample.sections.first()))}.isFailure)
    }
    @Test fun sizeAndEncodingBounds() {
        rejected(ByteArray(PortableEnvelope.MAX_BYTES+1))
        rejected(byteArrayOf(0xc3.toByte(),0x28))
        assertTrue(runCatching {PortableEnvelope.encode(sample.copy(sections=listOf(
            PortableEnvelope.Section("plans","x".repeat(PortableEnvelope.MAX_SECTION+1)))))}.isFailure)
        val text=PortableEnvelope.encode(sample).toString(Charsets.UTF_8)
        rejected(text.replaceFirst(Regex("\\|[0-9]+\\|"),"|2147483648|").toByteArray())
    }
    @Test fun metadataCorruptionAndInvalidFieldsRejected() {
        val text=PortableEnvelope.encode(sample).toString(Charsets.UTF_8)
        rejected(text.replace("SELECTED_PLANS","WORKSPACE").toByteArray())
        rejected(text.replace("2026-12-14","2026-12-15").toByteArray())
        assertTrue(runCatching {sample.metadata.copy(sourceLabel="x".repeat(161))}.isFailure)
        assertTrue(runCatching {sample.metadata.copy(revision="bad\nrevision")}.isFailure)
    }
    @Test fun completeSectionRemovalAndReorderingRejected() {
        val rows=PortableEnvelope.encode(sample).toString(Charsets.UTF_8).split('\n')
        rejected(rows.filterIndexed {i,_->i!=2}.joinToString("\n").toByteArray())
        rejected(rows.dropLast(1).joinToString("\n").toByteArray())
        rejected((rows.take(2)+rows.drop(2).dropLast(1).reversed()+rows.last()).joinToString("\n").toByteArray())
    }
}
