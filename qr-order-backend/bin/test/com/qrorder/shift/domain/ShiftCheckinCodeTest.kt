package com.qrorder.shift.domain

import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Mã chấm công động TOTP (RFC 6238, HMAC-SHA256, 30 giây, 6 số). */
class ShiftCheckinCodeTest {

    private val secret = "unit-test-secret-for-shift-checkin-0123456789".toByteArray()
    private val code = ShiftCheckinCode(secret)

    @Test
    fun `rfc6238 sha256 reference vectors`() {
        // RFC 6238 Appendix B: khóa SHA-256 gồm 32 byte "12345678901234567890123456789012", 8 chữ số, bước 30 giây.
        val key = "12345678901234567890123456789012".toByteArray()
        val vectors = mapOf(
            59L to "46119246",
            1111111109L to "68084774",
            1111111111L to "67062674",
            1234567890L to "91819424",
            2000000000L to "90698825",
            20000000000L to "77737706",
        )
        vectors.forEach { (time, expected) ->
            assertEquals(expected, ShiftCheckinCode.rfc6238(key, time, 30, 8, ShiftCheckinCode.ALGORITHM), "t=$time")
        }
    }

    @Test
    fun `current code is 6 digits and verifies at the same instant`() {
        val now = Instant.parse("2026-12-01T03:00:07Z")
        val current = code.current(now)
        assertTrue(Regex("^\\d{6}$").matches(current.code))
        assertTrue(code.verify(current.code, now))
    }

    @Test
    fun `window boundaries and remaining seconds`() {
        val current = code.current(Instant.parse("2026-12-01T03:00:07Z"))
        assertEquals(Instant.parse("2026-12-01T03:00:30Z"), current.validUntil)
        assertEquals(23, current.remainingSeconds)
        assertEquals(30, code.current(Instant.parse("2026-12-01T03:00:00Z")).remainingSeconds)
    }

    @Test
    fun `code stays valid for one step of clock skew on each side and then expires`() {
        val now = Instant.parse("2026-12-01T03:00:07Z")
        val issued = code.current(now).code
        assertTrue(code.verify(issued, now.plusSeconds(30)))
        assertTrue(code.verify(issued, now.minusSeconds(30)))
        // Mã tính cho cửa sổ [03:00:00, 03:00:30) chỉ còn nhận tới hết cửa sổ kế tiếp; sau 2 khung (>= 60 giây) hết hạn.
        assertFalse(code.verify(issued, now.plusSeconds(90)))
        assertFalse(code.verify(issued, now.minusSeconds(90)))
    }

    @Test
    fun `wrong, blank, malformed and null candidates are rejected`() {
        val now = Instant.parse("2026-12-01T03:00:07Z")
        val valid = code.current(now).code
        val wrong = ((valid.toInt() + 1) % 1_000_000).toString().padStart(6, '0')
        assertFalse(code.verify(wrong, now))
        assertFalse(code.verify("", now))
        assertFalse(code.verify("   ", now))
        assertFalse(code.verify(null, now))
        assertFalse(code.verify("12345", now))
        assertFalse(code.verify("${valid}0", now))
        assertFalse(code.verify("abcdef", now))
    }

    @Test
    fun `surrounding whitespace is tolerated`() {
        val now = Instant.parse("2026-12-01T03:00:07Z")
        assertTrue(code.verify("  ${code.current(now).code} ", now))
    }

    @Test
    fun `different secrets give different codes`() {
        val other = ShiftCheckinCode("another-secret-for-shift-checkin-9876543210".toByteArray())
        val now = Instant.parse("2026-12-01T03:00:07Z")
        assertNotEquals(code.current(now).code, other.current(now).code)
        assertFalse(other.verify(code.current(now).code, now))
    }

    @Test
    fun `payload prefix is stable for the staff app`() {
        assertEquals("QRORDER-CHECKIN:", ShiftCheckinCode.QR_PAYLOAD_PREFIX)
    }

    @Test
    fun `invalid construction arguments are rejected`() {
        assertThrows<IllegalArgumentException> { ShiftCheckinCode(ByteArray(0)) }
        assertThrows<IllegalArgumentException> { ShiftCheckinCode(secret, stepSeconds = 0) }
        assertThrows<IllegalArgumentException> { ShiftCheckinCode(secret, digits = 5) }
        assertThrows<IllegalArgumentException> { ShiftCheckinCode(secret, allowedSkewSteps = 6) }
    }
}
