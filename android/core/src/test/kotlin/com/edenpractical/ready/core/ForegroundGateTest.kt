package com.edenpractical.ready.core
import org.junit.Assert.*
import org.junit.Test

class ForegroundGateTest {
    @Test fun inactiveUntilEntered() {
        val gate = ForegroundGate()
        assertNull(gate.current())
        val token = gate.enter()!!
        assertTrue(gate.accepts(token))
        assertEquals(token, gate.enter())
    }
    @Test fun interruptionInvalidatesEarlierSession() {
        val gate = ForegroundGate()
        val first = gate.enter()!!
        gate.leave()
        gate.leave()
        assertNull(gate.current())
        assertFalse(gate.accepts(first))
        val second = gate.enter()!!
        assertNotEquals(first, second)
        assertTrue(gate.accepts(second))
        assertFalse(gate.accepts(first))
    }
    @Test fun closeIsTerminal() {
        val gate = ForegroundGate()
        val token = gate.enter()!!
        gate.close()
        gate.close()
        assertNull(gate.enter())
        assertFalse(gate.accepts(token))
    }
}
