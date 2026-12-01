package com.qrorder.shift.domain

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Mã chấm công động tại quầy theo TOTP (RFC 6238): HMAC-SHA256, khung 30 giây, 6 chữ số.
 *
 * Khóa dẫn xuất từ `QR_TOKEN_SECRET` có sẵn: `HMAC-SHA256(secret, "shift-checkin:v1")`, nên không lưu secret mới ở
 * database và khóa này khác khóa sinh qrToken của bàn (tách ngữ cảnh). Hiển thị tại quầy (Admin/Manager); nhân viên
 * quét QR hoặc nhập 6 số khi Vào ca. Kiểm tra cho phép lệch ±[allowedSkewSteps] khung (mặc định ±30 giây) để bù trễ mạng.
 * Chỉ là rào cản chống chấm công từ xa, không thay thế kiểm soát tại chỗ: ai đứng cạnh quầy chụp lại màn hình trong
 * 30 giây vẫn dùng được.
 */
class ShiftCheckinCode(
    secret: ByteArray,
    private val stepSeconds: Long = DEFAULT_STEP_SECONDS,
    private val digits: Int = DEFAULT_DIGITS,
    private val allowedSkewSteps: Int = DEFAULT_SKEW_STEPS,
) {
    private val key: ByteArray

    init {
        require(secret.isNotEmpty()) { "Khóa chấm công không được rỗng" }
        require(stepSeconds > 0) { "stepSeconds phải > 0" }
        require(digits in 6..9) { "digits phải từ 6 đến 9" }
        require(allowedSkewSteps in 0..5) { "allowedSkewSteps phải từ 0 đến 5" }
        key = hmac(SecretKeySpec(secret, ALGORITHM), CONTEXT.toByteArray(Charsets.UTF_8))
    }

    /** Mã đang hiệu lực tại [now] kèm thời điểm hết hạn của khung hiện tại. */
    data class Current(val code: String, val validUntil: Instant, val remainingSeconds: Long)

    fun current(now: Instant): Current {
        val second = now.epochSecond
        val counter = Math.floorDiv(second, stepSeconds)
        val validUntilSecond = (counter + 1) * stepSeconds
        return Current(
            code = codeForCounter(counter),
            validUntil = Instant.ofEpochSecond(validUntilSecond),
            remainingSeconds = (validUntilSecond - second).coerceAtLeast(0),
        )
    }

    /** Đúng khi [candidate] khớp một trong các khung từ -skew đến +skew quanh [now] (so sánh thời gian hằng). */
    fun verify(candidate: String?, now: Instant): Boolean {
        val cleaned = candidate?.trim() ?: return false
        if (cleaned.length != digits || !cleaned.all { it in '0'..'9' }) return false
        val counter = Math.floorDiv(now.epochSecond, stepSeconds)
        val given = cleaned.toByteArray(Charsets.US_ASCII)
        var matched = false
        for (offset in -allowedSkewSteps..allowedSkewSteps) {
            val expected = codeForCounter(counter + offset).toByteArray(Charsets.US_ASCII)
            // Không thoát sớm để thời gian xử lý không lộ khung nào khớp.
            matched = MessageDigest.isEqual(given, expected) or matched
        }
        return matched
    }

    private fun codeForCounter(counter: Long): String {
        val hash = hmac(SecretKeySpec(key, ALGORITHM), ByteBuffer.allocate(Long.SIZE_BYTES).putLong(counter).array())
        return truncate(hash, digits)
    }

    companion object {
        const val ALGORITHM = "HmacSHA256"
        const val CONTEXT = "shift-checkin:v1"
        const val DEFAULT_STEP_SECONDS = 30L
        const val DEFAULT_DIGITS = 6
        const val DEFAULT_SKEW_STEPS = 1

        /** Tiền tố trong nội dung QR để app nhận biết đây là mã chấm công (xem ShiftCheckinQrResponse.qrPayload). */
        const val QR_PAYLOAD_PREFIX = "QRORDER-CHECKIN:"

        /**
         * TOTP chuẩn RFC 6238 với khóa thô [key] (không qua dẫn xuất) - dùng kiểm chứng theo vector chuẩn trong test.
         */
        fun rfc6238(key: ByteArray, epochSecond: Long, stepSeconds: Long, digits: Int, algorithm: String): String {
            val counter = Math.floorDiv(epochSecond, stepSeconds)
            val hash = hmac(SecretKeySpec(key, algorithm), ByteBuffer.allocate(Long.SIZE_BYTES).putLong(counter).array())
            return truncate(hash, digits)
        }

        private fun hmac(key: SecretKeySpec, data: ByteArray): ByteArray {
            val mac = Mac.getInstance(key.algorithm)
            mac.init(key)
            return mac.doFinal(data)
        }

        /** Dynamic truncation (RFC 4226 §5.3). */
        private fun truncate(hash: ByteArray, digits: Int): String {
            val offset = hash[hash.size - 1].toInt() and 0x0f
            val binary = ((hash[offset].toInt() and 0x7f) shl 24) or
                ((hash[offset + 1].toInt() and 0xff) shl 16) or
                ((hash[offset + 2].toInt() and 0xff) shl 8) or
                (hash[offset + 3].toInt() and 0xff)
            var modulus = 1L
            repeat(digits) { modulus *= 10 }
            return (binary.toLong() % modulus).toString().padStart(digits, '0')
        }
    }
}
