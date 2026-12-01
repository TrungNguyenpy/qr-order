package com.qrorder.shift

import com.qrorder.support.ApiTestClient.Companion.isError
import com.qrorder.support.ShiftIntegrationTestBase
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.concurrent.CompletableFuture

/**
 * Vào ca / Tan ca của nhân viên (Q2, Q6, Q7) và mã QR chấm công động tại quầy (TOTP): cửa sổ vào ca, tiền đầu ca của
 * thu ngân, chỉ chủ ca mới chấm công được, thu ngân phải chốt ca mới tan ca, mã QR bật/tắt, chống dò mã.
 */
class ShiftAttendanceIT : ShiftIntegrationTestBase() {

    // ------------------------------------------------------------------------------------------ vào ca

    @Test
    fun `check-in inside the window records the time and late minutes, writes audit and a STOMP signal`() {
        val id = insertShift(worker.id, -10, 470)
        stomp.clear()

        val shift = data(checkIn(worker.accessToken, id).andExpect(status().isOk))
        assertEquals("CHECKED_IN", shift["status"].asText())
        assertNotNull(shift["checkInAt"].asText())
        assertTrue(shift["lateMinutes"].asLong() >= 10, "vào ca muộn 10 phút trở lên")
        assertTrue(shift["openingCash"].isNull, "Người không phải thu ngân không có tiền đầu ca")

        val audit = api.auditRows("SHIFT_CHECKED_IN").single()
        assertEquals(worker.id, (audit["actor_user_id"] as Number).toLong())
        assertEquals("CHECKED_IN", api.jsonOf(audit["new_value"])["status"].asText())
        assertTrue(stomp.on("/topic/shifts").any { it["change"].asText() == "CHECKED_IN" && it["shiftId"].asLong() == id })
    }

    @Test
    fun `check-in window - too early, early enough, and already ended`() {
        val tooEarly = insertShift(worker.id, 60, 540)
        checkIn(worker.accessToken, tooEarly).isError(409, "SHIFT_CHECK_IN_TOO_EARLY")
        assertEquals("SCHEDULED", shiftStatus(tooEarly))

        val soonEnough = insertShift(worker2.id, 20, 500)
        val shift = data(checkIn(worker2.accessToken, soonEnough).andExpect(status().isOk))
        assertEquals(0L, shift["lateMinutes"].asLong())

        val ended = insertShift(kitchen.id, -600, -60)
        checkIn(kitchen.accessToken, ended).isError(409, "SHIFT_ALREADY_ENDED")
        assertEquals("SCHEDULED", shiftStatus(ended))
    }

    @Test
    fun `only the owner can check in, only once, and not while another shift is still open`() {
        val id = insertShift(worker.id, -10, 470)
        checkIn(worker2.accessToken, id).isError(404, "RESOURCE_NOT_FOUND")
        checkIn(manager.accessToken, id).isError(404, "RESOURCE_NOT_FOUND")
        checkIn(worker.accessToken, 999_999).isError(404, "RESOURCE_NOT_FOUND")

        checkIn(worker.accessToken, id).andExpect(status().isOk)
        checkIn(worker.accessToken, id).isError(409, "SHIFT_INVALID_STATE")

        val openPrevious = insertShift(worker2.id, -300, -60, "CHECKED_IN", checkInMin = -290)
        val next = insertShift(worker2.id, -30, 400)
        checkIn(worker2.accessToken, next).isError(409, "SHIFT_INVALID_STATE")
        assertEquals("CHECKED_IN", shiftStatus(openPrevious))
        assertEquals("SCHEDULED", shiftStatus(next))
    }

    @Test
    fun `cashiers must enter the opening cash, other staff cannot set one`() {
        val cashierShift = insertShift(cashier.id, -5, 400)
        checkIn(cashier.accessToken, cashierShift).isError(400, "VALIDATION_FAILED")
        checkIn(cashier.accessToken, cashierShift, mapOf("openingCash" to -1)).isError(400, "VALIDATION_FAILED")
        assertEquals("SCHEDULED", shiftStatus(cashierShift))

        checkIn(cashier.accessToken, cashierShift, mapOf("openingCash" to 1_500_000)).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.openingCash").value(1_500_000))

        // MANAGER có mọi quyền nghiệp vụ nên cũng là thu ngân khi trực ca.
        val managerShift = insertShift(manager.id, -5, 400)
        checkIn(manager.accessToken, managerShift).isError(400, "VALIDATION_FAILED")
        checkIn(manager.accessToken, managerShift, mapOf("openingCash" to 0)).andExpect(status().isOk)

        val workerShift = insertShift(worker.id, -5, 400)
        checkIn(worker.accessToken, workerShift, mapOf("openingCash" to 999)).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.openingCash").doesNotExist())
        assertTrue(shiftRow(workerShift)["opening_cash"] == null)
    }

    @Test
    fun `concurrent check-ins of the same shift - exactly one wins`() {
        val id = insertShift(worker.id, -10, 470)
        val calls = (1..2).map {
            CompletableFuture.supplyAsync { checkIn(worker.accessToken, id).andReturn().response.status }
        }
        val statuses = calls.map { it.get() }.sorted()
        assertEquals(listOf(200, 409), statuses)
        assertEquals(1, api.auditRows("SHIFT_CHECKED_IN").size)
    }

    // ------------------------------------------------------------------------------------------ ca của tôi

    @Test
    fun `my shifts returns only my own shifts with the cashier flag and the server time`() {
        val mine = insertShift(worker.id, -10, 470)
        insertShift(worker2.id, -10, 470)

        val workerView = data(api.get("/api/v1/shifts/my", worker.accessToken).andExpect(status().isOk))
        assertEquals(listOf(mine), workerView["shifts"].map { it["id"].asLong() })
        assertEquals(false, workerView["cashier"].asBoolean())
        assertEquals(false, workerView["requireCheckinCode"].asBoolean())
        assertNotNull(workerView["serverTime"].asText())
        assertTrue(workerView["suggestedOpeningCash"].isNull)

        assertEquals(true, data(api.get("/api/v1/shifts/my", cashier.accessToken).andExpect(status().isOk))["cashier"].asBoolean())
        assertEquals(true, data(api.get("/api/v1/shifts/my", manager.accessToken).andExpect(status().isOk))["cashier"].asBoolean())
        assertEquals(false, data(api.get("/api/v1/shifts/my", kitchen.accessToken).andExpect(status().isOk))["cashier"].asBoolean())
        assertEquals(0, data(api.get("/api/v1/shifts/my", admin.accessToken).andExpect(status().isOk))["shifts"].size())

        setCheckinQrRequired(true)
        assertEquals(true, data(api.get("/api/v1/shifts/my", worker.accessToken).andExpect(status().isOk))["requireCheckinCode"].asBoolean())
        api.get("/api/v1/shifts/my?from=2026-01-10&to=2026-01-01", worker.accessToken).isError(400, "VALIDATION_FAILED")
        api.get("/api/v1/shifts/my", null).isError(401, "UNAUTHENTICATED")
    }

    // ------------------------------------------------------------------------------------------ tan ca

    @Test
    fun `non-cashier checks out, the shift completes with an audit trail`() {
        val id = insertShift(worker.id, -60, 420)
        checkOut(worker.accessToken, id).isError(409, "SHIFT_INVALID_STATE")
        checkIn(worker.accessToken, id).andExpect(status().isOk)
        checkOut(worker2.accessToken, id).isError(404, "RESOURCE_NOT_FOUND")

        val done = data(checkOut(worker.accessToken, id).andExpect(status().isOk))
        assertEquals("COMPLETED", done["status"].asText())
        assertNotNull(done["checkOutAt"].asText())
        assertEquals(false, done["autoCheckedOut"].asBoolean())
        assertEquals(1, api.auditRows("SHIFT_CHECKED_OUT").size)
        checkOut(worker.accessToken, id).isError(409, "SHIFT_INVALID_STATE")
    }

    @Test
    fun `cashier and manager cannot use plain check-out - the handover is required`() {
        val cashierShift = insertShift(cashier.id, -60, 420, "CHECKED_IN", checkInMin = -55, openingCash = 500_000)
        val managerShift = insertShift(manager.id, -60, 420, "CHECKED_IN", checkInMin = -55, openingCash = 0)
        checkOut(cashier.accessToken, cashierShift).isError(409, "HANDOVER_REQUIRED")
        checkOut(manager.accessToken, managerShift).isError(409, "HANDOVER_REQUIRED")
        assertEquals("CHECKED_IN", shiftStatus(cashierShift))
        assertEquals("CHECKED_IN", shiftStatus(managerShift))
    }

    // ------------------------------------------------------------------------------------------ mã QR chấm công

    private fun currentCode(): String = data(api.get("/api/v1/shifts/checkin-qr", manager.accessToken).andExpect(status().isOk))["code"].asText()

    private fun wrongCode(): String = currentCode().let { if (it == "000000") "111111" else "000000" }

    @Test
    fun `counter QR endpoint returns a 6 digit TOTP code and a scannable payload, even when the requirement is off`() {
        val qr = data(api.get("/api/v1/shifts/checkin-qr", admin.accessToken).andExpect(status().isOk))
        assertTrue(Regex("^\\d{6}$").matches(qr["code"].asText()))
        assertEquals("QRORDER-CHECKIN:" + qr["code"].asText(), qr["qrPayload"].asText())
        assertTrue(qr["remainingSeconds"].asLong() in 1..30)
        assertEquals(30L, qr["stepSeconds"].asLong())
        assertEquals(false, qr["required"].asBoolean())
        assertNotNull(qr["validUntil"].asText())

        setCheckinQrRequired(true)
        assertEquals(true, data(api.get("/api/v1/shifts/checkin-qr", manager.accessToken).andExpect(status().isOk))["required"].asBoolean())
    }

    @Test
    fun `when the requirement is off the code is ignored`() {
        val id = insertShift(worker.id, -10, 470)
        checkIn(worker.accessToken, id, mapOf("checkinCode" to "rac")).andExpect(status().isOk)
    }

    @Test
    fun `when the requirement is on a missing, wrong or malformed code is refused and the right one - typed or scanned - works`() {
        setCheckinQrRequired(true)
        val first = insertShift(worker.id, -10, 470)
        val second = insertShift(worker2.id, -10, 470)

        checkIn(worker.accessToken, first).isError(422, "INVALID_SHIFT_CHECKIN_CODE")
        checkIn(worker.accessToken, first, mapOf("checkinCode" to wrongCode())).isError(422, "INVALID_SHIFT_CHECKIN_CODE")
        checkIn(worker.accessToken, first, mapOf("checkinCode" to "abc")).isError(422, "INVALID_SHIFT_CHECKIN_CODE")
        assertEquals("SCHEDULED", shiftStatus(first))

        checkIn(worker.accessToken, first, mapOf("checkinCode" to currentCode())).andExpect(status().isOk)
        val payload = data(api.get("/api/v1/shifts/checkin-qr", manager.accessToken).andExpect(status().isOk))["qrPayload"].asText()
        checkIn(worker2.accessToken, second, mapOf("checkinCode" to payload)).andExpect(status().isOk)
        assertEquals("CHECKED_IN", shiftStatus(second))
    }

    @Test
    fun `entering codes is rate limited per user to stop guessing the 6 digits`() {
        setCheckinQrRequired(true)
        val id = insertShift(worker.id, -10, 470)
        val other = insertShift(worker2.id, -10, 470)
        val wrong = wrongCode()

        repeat(5) { checkIn(worker.accessToken, id, mapOf("checkinCode" to wrong)).isError(422, "INVALID_SHIFT_CHECKIN_CODE") }
        // Lần thứ 6 bị chặn kể cả khi mã đúng.
        checkIn(worker.accessToken, id, mapOf("checkinCode" to currentCode())).isError(429, "RATE_LIMIT_EXCEEDED")
            .andExpect(header().exists("Retry-After"))
        assertEquals("SCHEDULED", shiftStatus(id))

        // Người khác không bị ảnh hưởng.
        checkIn(worker2.accessToken, other, mapOf("checkinCode" to currentCode())).andExpect(status().isOk)
    }

    @Test
    fun `a state error does not consume code attempts`() {
        setCheckinQrRequired(true)
        val tooEarly = insertShift(worker.id, 600, 1000)
        repeat(8) { checkIn(worker.accessToken, tooEarly, mapOf("checkinCode" to "000000")).isError(409, "SHIFT_CHECK_IN_TOO_EARLY") }
        val open = insertShift(worker.id, -10, 400)
        checkIn(worker.accessToken, open, mapOf("checkinCode" to currentCode())).andExpect(status().isOk)
    }

    @Test
    fun `only ADMIN and MANAGER may read the counter code`() {
        listOf(staff, kitchen, cashier, worker).forEach { api.get("/api/v1/shifts/checkin-qr", it.accessToken).isError(403, "PERMISSION_DENIED") }
    }
}
