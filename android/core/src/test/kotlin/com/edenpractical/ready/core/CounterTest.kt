package com.edenpractical.ready.core
import org.junit.Assert.*
import org.junit.Test
class CounterTest {
    @Test fun defaultAndIncrement() { assertEquals(1, Counter().increment().value) }
    @Test fun saturation() { assertEquals(Int.MAX_VALUE, Counter(Int.MAX_VALUE).increment().value) }
    @Test(expected = IllegalArgumentException::class) fun negativeRejected() { Counter(-1) }
}
