package com.edenpractical.ready.core

import java.nio.charset.StandardCharsets

/** Non-sensitive single-owner records. Backend must replace atomically or throw. */
interface RecordBackend {
    fun read(maxBytes: Int): ByteArray?
    fun replace(bytes: ByteArray)
}
enum class ReadStatus { EMPTY, OK, INVALID, UNSUPPORTED, UNAVAILABLE }
enum class WriteStatus { OK, BLOCKED, INVALID, UNAVAILABLE }
data class ReadResult<T>(val status: ReadStatus, val value: T)
interface ValueCodec<T> {
    fun encode(value: T): String
    fun decode(text: String): T
}
class LocalStore<T>(
    private val backend: RecordBackend,
    private val version: Int,
    private val codec: ValueCodec<T>,
    private val defaults: () -> T,
    private val validate: (T) -> Boolean,
    private val maxBytes: Int = 65536
) {
    init { require(version > 0 && maxBytes in 16..1048576) }
    @Synchronized fun read(): ReadResult<T> {
        val bytes = try { backend.read(maxBytes) } catch (_: Exception) {
            return ReadResult(ReadStatus.UNAVAILABLE, defaults())
        } ?: return ReadResult(ReadStatus.EMPTY, defaults())
        if (bytes.size > maxBytes) return ReadResult(ReadStatus.INVALID, defaults())
        return try {
            val text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            val parts = text.split('\n', limit = 3)
            if (parts.size != 3 || parts[0] != "eden-local" || parts[1].toIntOrNull() == null)
                ReadResult(ReadStatus.INVALID, defaults())
            else if (parts[1] != version.toString())
                ReadResult(ReadStatus.UNSUPPORTED, defaults())
            else {
                val value = codec.decode(parts[2])
                if (validate(value)) ReadResult(ReadStatus.OK, value) else ReadResult(ReadStatus.INVALID, defaults())
            }
        } catch (_: Exception) { ReadResult(ReadStatus.INVALID, defaults()) }
    }
    @Synchronized fun write(value: T): WriteStatus {
        if (read().status !in setOf(ReadStatus.EMPTY, ReadStatus.OK)) return WriteStatus.BLOCKED
        val bytes = try {
            if (!validate(value)) return WriteStatus.INVALID
            val encoded = codec.encode(value)
            if (!validate(codec.decode(encoded))) return WriteStatus.INVALID
            "eden-local\n$version\n$encoded".toByteArray(Charsets.UTF_8)
        } catch (_: Exception) { return WriteStatus.INVALID }
        if (bytes.size > maxBytes) return WriteStatus.INVALID
        return try { backend.replace(bytes); WriteStatus.OK }
        catch (_: Exception) { WriteStatus.UNAVAILABLE }
    }
}
object CounterCodec : ValueCodec<Counter> {
    override fun encode(value: Counter) = value.value.toString()
    override fun decode(text: String) = Counter(text.toInt())
}
