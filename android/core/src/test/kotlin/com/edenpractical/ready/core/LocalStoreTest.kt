package com.edenpractical.ready.core
import org.junit.Assert.*
import org.junit.Test
class LocalStoreTest {
    private class Memory(var bytes: ByteArray? = null, var fail: Boolean = false): RecordBackend {
        override fun read(maxBytes: Int) = bytes?.copyOf()
        override fun replace(bytes: ByteArray) { if(fail) error("write failure"); this.bytes=bytes.copyOf() }
    }
    private fun store(b: RecordBackend) = LocalStore(b,1,CounterCodec,::CounterDefault,{it.value>=0},64)
    private fun CounterDefault() = Counter()
    @Test fun emptyAndRoundTrip() {
        val b=Memory(); assertEquals(ReadStatus.EMPTY,store(b).read().status)
        assertEquals(WriteStatus.OK,store(b).write(Counter(12)))
        assertEquals(ReadResult(ReadStatus.OK,Counter(12)),store(b).read())
    }
    @Test fun malformedPreserved() {
        val b=Memory("broken".toByteArray()); assertEquals(ReadStatus.INVALID,store(b).read().status)
        assertEquals(WriteStatus.BLOCKED,store(b).write(Counter(1))); assertEquals("broken",String(b.bytes!!))
    }
    @Test fun futureVersionPreserved() {
        val raw="eden-local\n2\n9";val b=Memory(raw.toByteArray())
        assertEquals(ReadStatus.UNSUPPORTED,store(b).read().status)
        assertEquals(WriteStatus.BLOCKED,store(b).write(Counter(1)));assertEquals(raw,String(b.bytes!!))
    }
    @Test fun invalidPayloadAndOversize() {
        val b=Memory("eden-local\n1\n-1".toByteArray());assertEquals(ReadStatus.INVALID,store(b).read().status)
        b.bytes=ByteArray(65);assertEquals(ReadStatus.INVALID,store(b).read().status)
    }
    @Test fun failedWriteRetainsPrevious() {
        val b=Memory();val s=store(b);assertEquals(WriteStatus.OK,s.write(Counter(4)));b.fail=true
        assertEquals(WriteStatus.UNAVAILABLE,s.write(Counter(5)));assertEquals(Counter(4),s.read().value)
    }
    @Test fun unavailableReadBlocksWrites() {
        val b=object:RecordBackend { override fun read(maxBytes:Int):ByteArray?=error("read");override fun replace(bytes:ByteArray)=error("must not write") }
        assertEquals(ReadStatus.UNAVAILABLE,store(b).read().status);assertEquals(WriteStatus.BLOCKED,store(b).write(Counter(1)))
    }
    @Test fun invalidUtf8Preserved() {
        val b=Memory(byteArrayOf(0xc3.toByte(),0x28));assertEquals(ReadStatus.INVALID,store(b).read().status)
        assertEquals(WriteStatus.BLOCKED,store(b).write(Counter(2)))
    }
}
