package com.edenpractical.ready.core

/** Disposable demonstration logic, not a required gameplay model. */
data class Counter(val value: Int = 0) {
    init { require(value >= 0) }
    fun increment(): Counter = if (value == Int.MAX_VALUE) this else Counter(value + 1)
}
