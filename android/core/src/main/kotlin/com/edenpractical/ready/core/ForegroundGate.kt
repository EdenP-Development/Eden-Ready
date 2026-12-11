package com.edenpractical.ready.core

/** Single UI-thread owner. Lease changes invalidate callbacks from an earlier foreground session.
 * No automatic resource acquisition or restart; consumer owns resource cleanup.
 */
class ForegroundGate {
    private var active = false
    private var closed = false
    private var epoch = 0L
    fun enter(): Long? {
        if (closed) return null
        if (!active) { active = true; epoch++ }
        return epoch
    }
    fun leave() {
        if (active) { active = false; epoch++ }
    }
    fun close() { leave(); closed = true }
    fun current(): Long? = if (active && !closed) epoch else null
    fun accepts(lease: Long): Boolean = current() == lease
}
