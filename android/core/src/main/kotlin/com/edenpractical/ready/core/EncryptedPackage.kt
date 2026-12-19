package com.edenpractical.ready.core

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Standalone engineering format. No persistent credentials or automatic plaintext fallback. */
object EncryptedPackage {
    private val magic="eden-ready-encrypted-v1\n".toByteArray(Charsets.US_ASCII)
    const val ITERATIONS=600000
    private const val SALT_BYTES=16
    private const val NONCE_BYTES=12
    private const val TAG_BYTES=16
    private val headerBytes=magic.size+SALT_BYTES+NONCE_BYTES
    val maxBytes:Int get()=PortableEnvelope.MAX_BYTES+headerBytes+TAG_BYTES
    private val random=SecureRandom()

    private fun validatePassword(password:CharArray) {
        // Printable ASCII defines identical password octets across JCA providers.
        require(password.size in 16..128 && password.all {it in ' '..'~'})
        require(password.any {it!=' '})
    }
    private fun transform(mode:Int,password:CharArray,header:ByteArray,input:ByteArray):ByteArray {
        val salt=header.copyOfRange(magic.size,magic.size+SALT_BYTES)
        val nonce=header.copyOfRange(magic.size+SALT_BYTES,headerBytes)
        val spec=PBEKeySpec(password,salt,ITERATIONS,256)
        val key=try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {spec.clearPassword()}
        try {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode,SecretKeySpec(key,"AES"),GCMParameterSpec(TAG_BYTES*8,nonce))
            cipher.updateAAD(header)
            return cipher.doFinal(input)
        } finally {key.fill(0)}
    }
    fun encrypt(plaintext:ByteArray,password:CharArray):ByteArray {
        validatePassword(password)
        require(plaintext.size in 1..PortableEnvelope.MAX_BYTES)
        val frozen=plaintext.copyOf()
        try {
            PortableImport.preview(frozen)
            val salt=ByteArray(SALT_BYTES).also(random::nextBytes)
            val nonce=ByteArray(NONCE_BYTES).also(random::nextBytes)
            val header=magic+salt+nonce
            return header+transform(Cipher.ENCRYPT_MODE,password,header,frozen)
        } finally {frozen.fill(0)}
    }
    fun decrypt(encoded:ByteArray,password:CharArray):ByteArray {
        validatePassword(password)
        require(encoded.size in (headerBytes+TAG_BYTES+1)..maxBytes)
        val header=encoded.copyOfRange(0,headerBytes)
        require(header.copyOfRange(0,magic.size).contentEquals(magic))
        val plaintext=transform(Cipher.DECRYPT_MODE,password,header,encoded.copyOfRange(headerBytes,encoded.size))
        try {
            PortableImport.preview(plaintext)
            return plaintext
        } catch(e:Exception) {
            plaintext.fill(0)
            throw e
        }
    }
}
