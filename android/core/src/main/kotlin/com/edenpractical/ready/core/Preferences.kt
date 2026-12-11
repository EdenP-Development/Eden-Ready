package com.edenpractical.ready.core

/** Product preference; not an override for the platform accessibility policy. */
data class Preferences(val reduceMotion: Boolean = false)
object PreferencesCodec : ValueCodec<Preferences> {
    override fun encode(value: Preferences) = if (value.reduceMotion) "true" else "false"
    override fun decode(text: String) = Preferences(when (text) {
        "true" -> true
        "false" -> false
        else -> throw IllegalArgumentException("Invalid preference")
    })
}
fun motionAllowed(preferences: Preferences, systemAllowsMotion: Boolean): Boolean =
    systemAllowsMotion && !preferences.reduceMotion
