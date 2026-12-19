package com.edenpractical.ready

import com.edenpractical.ready.core.*
import java.util.Base64
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class EncryptedInteropAndroidTest {
    @Test fun independentlyGeneratedPythonFixtureDecryptsExactly() {
        val fixture=Base64.getDecoder().decode("ZWRlbi1yZWFkeS1lbmNyeXB0ZWQtdjEKAAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaG45lz8M5Ty+TtubDu8QfjvEwS556m0w/OI81rX82T2nH7AD7Odr/CkDtC/Pc3axcdpqfoKB78dmXIGRIA/gqJVxr8XuLW8hskRe+n5jDfqhIvakE+AFScObhTn0ze47XNpVQVeJmXvXIbL7ZCPplluT4m9i6D088M9wMFYzqIHTdtSUoHCWtgtPIaQFyV/MX1YM6R0LWRHzUsnufh+blx75dCNMhJjUcNZCf3jOOpZ9Qm0RJR5R2h0ZCcXUsVB0gP4fKedB/f7RabvJhfBKU3JF3l5WXWRwTjJfPdB6iQ/d1bGBvm/8wwUCoGJhre0oFNzrRF1BNBWBpGdyo4bzp+SFxt6QU/IeUH/mlHrGbwvrbGMi9MRV3ntBL/G/Hy3XDZhP9Jh2/PcvB/sERo8ndkltHN/ah4Qe/u/A/p5Wv1rAm+gN58tHnmzL+SNJMld7n8HexzqyIvyUc0wi+kiOiB2eohCdsDcpscY1QrX+99Cmh/faV5EX+3Rx9n52ZigwIogmY2lCTUcyCgRzjz2Cm2EEy6oxlTPS4yJJiU4JZym3uNBYkh8iER+AiAw0dpbfxTVRQXMpXprmK2vrRK8MMGuMbduys7deFLXX2GoYQ/5WN7SrHzSMDnOps3SEHC1M1AxARqgm7Az7kEocDx9GBQ71Ihb7Z8rR85bPgpuFQRFGPoVYt9KNMU8ftUd2pC1wXswXcDFgy/a0oWzr2rMkxo1Bv493qEXfUTBaA5afUHaUcnjnyc+MRpk32hXP7sshSAEt9F5sEMTlHvxY0FUyMn636lb+k9KC8nVTnda8/Rxw9Jt9Uz29yYMFn2aMPZwMPEDNa4uvbU1bYfXzET4Q/PDYa9DpU1D/6g9etJg2tvD0VwyOtLPfi98zk73RjA4UXx8hvzKBq6SYoIYf2yY0FeapsvT1eBgKlwAW9dKTqZtlXRc0/pjJTPG3cT44qw6ERroqWDHdU9wA=")
        val password="synthetic-interop-01".toCharArray()
        val raw=EncryptedPackage.decrypt(fixture,password)
        val digest=MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") {"%02x".format(it.toInt() and 255)}
        assertEquals("5c27a1eefdf5581445dcd30b4542f6c8ccaf5823ef2635033b4e5e17d431ab62",digest)
        assertEquals("Synthetic interop",PortableImport.preview(raw).snapshot.book.entries.single().name)
        assertArrayEquals(raw,EncryptedPackage.decrypt(EncryptedPackage.encrypt(raw,password),password))
        password.fill('\u0000')
    }
}
