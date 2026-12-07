package com.edenpractical.ready
import androidx.test.platform.app.InstrumentationRegistry
import com.edenpractical.ready.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID
class AtomicRecordTest {
    @Test fun independentStoreReopensAndPreservesMalformedBytes() {
        val dir=InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        val file=File(dir,"record-test-"+UUID.randomUUID())
        fun store()=LocalStore(AtomicRecordBackend(file),1,CounterCodec,{Counter()},{it.value>=0})
        try {
            assertEquals(ReadStatus.EMPTY,store().read().status)
            assertEquals(WriteStatus.OK,store().write(Counter(42)))
            assertEquals(Counter(42),store().read().value)
            val raw="eden-local\n9\n42".toByteArray()
            file.writeBytes(raw)
            assertEquals(ReadStatus.UNSUPPORTED,store().read().status)
            assertEquals(WriteStatus.BLOCKED,store().write(Counter(3)))
            assertArrayEquals(raw,file.readBytes())
        } finally { android.util.AtomicFile(file).delete() }
    }
}
