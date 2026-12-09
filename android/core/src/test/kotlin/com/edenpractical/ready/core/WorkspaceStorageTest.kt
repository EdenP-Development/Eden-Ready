package com.edenpractical.ready.core
import org.junit.Test
import org.junit.Assert.*

class WorkspaceStorageTest {
    private class Memory(var bytes: ByteArray? = null, var fail: Boolean = false): RecordBackend {
        override fun read(maxBytes: Int) = bytes?.copyOf()
        override fun replace(bytes: ByteArray) {
            if(fail) error("synthetic write failure")
            this.bytes=bytes.copyOf()
        }
    }
    private fun store(b: RecordBackend) = LocalStore(b,1,WorkspaceCodec,{WorkspaceBook()},{it.valid()})
    private fun sample()=WorkspaceBook().add("Synthetic Home",WorkspaceCategory.RESIDENCE)
    @Test fun independentReopenPreservesSelection() {
        val b=Memory()
        val book=sample().add("Synthetic Shop",WorkspaceCategory.BUSINESS)
        assertEquals(WriteStatus.OK,store(b).write(book))
        assertEquals(ReadResult(ReadStatus.OK,book),store(b).read())
        val selected=book.select(book.entries.first().id)
        assertEquals(WriteStatus.OK,store(b).write(selected))
        assertEquals(selected,store(b).read().value)
    }
    @Test fun malformedRecordPreserved() {
        val raw="broken".toByteArray(); val b=Memory(raw.copyOf())
        assertEquals(ReadStatus.INVALID,store(b).read().status)
        assertEquals(WriteStatus.BLOCKED,store(b).write(sample()))
        assertArrayEquals(raw,b.bytes!!)
    }
    @Test fun futureVersionPreserved() {
        val raw=("eden-local\n2\n"+WorkspaceCodec.encode(sample())).toByteArray()
        val b=Memory(raw.copyOf())
        assertEquals(ReadStatus.UNSUPPORTED,store(b).read().status)
        assertEquals(WriteStatus.BLOCKED,store(b).write(sample()))
        assertArrayEquals(raw,b.bytes!!)
    }
    @Test fun failedWritePreservesPrevious() {
        val b=Memory();val original=sample()
        assertEquals(WriteStatus.OK,store(b).write(original))
        val raw=b.bytes!!.copyOf();b.fail=true
        assertEquals(WriteStatus.UNAVAILABLE,store(b).write(original.add("Other",WorkspaceCategory.OTHER)))
        assertArrayEquals(raw,b.bytes!!)
        assertEquals(original,store(b).read().value)
    }
    @Test fun oversizedRecordPreserved() {
        val raw=ByteArray(65537){65};val b=Memory(raw.copyOf())
        assertEquals(ReadStatus.INVALID,store(b).read().status)
        assertEquals(WriteStatus.BLOCKED,store(b).write(sample()))
        assertArrayEquals(raw,b.bytes!!)
    }
}
