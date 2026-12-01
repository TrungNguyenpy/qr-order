package com.qrorder.shift

import com.qrorder.support.ShiftIntegrationTestBase
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Tự tan ca (Q3, grace 120 phút): ca KHÔNG phải thu ngân còn CHECKED_IN sau `end_at + grace` được đóng với
 * `check_out_at = end_at`, audit SYSTEM. Ca thu ngân (cả MANAGER) không bao giờ tự đóng: nộp phiếu muộn hoặc Manager /adjust.
 */
class ShiftAutoCloseIT : ShiftIntegrationTestBase() {

    @Test
    fun `non-cashier shift past the grace period is closed at its end time and audited as SYSTEM`() {
        val id = insertShift(worker.id, -500, -200, "CHECKED_IN", checkInMin = -490) // kết thúc 200 phút trước > 120
        stomp.clear()

        assertEquals(1, autoClose.runOnce())

        val row = shiftRow(id)
        assertEquals("COMPLETED", row["status"])
        assertEquals(true, row["auto_checked_out"])
        assertEquals(row["end_at"], row["check_out_at"], "check_out_at = end_at")

        val audit = api.auditRows("SHIFT_AUTO_CHECKED_OUT").single()
        assertEquals("SYSTEM", audit["actor_type"])
        assertNull(audit["actor_user_id"])
        assertEquals(id, (audit["entity_id"] as Number).toLong())
        assertEquals("CHECKED_IN", api.jsonOf(audit["old_value"])["status"].asText())
        assertTrue(stomp.on("/topic/shifts").any { it["change"].asText() == "AUTO_CHECKED_OUT" && it["shiftId"].asLong() == id })

        // Chạy lại không đóng thêm.
        assertEquals(0, autoClose.runOnce())
        assertEquals(1, api.auditRows("SHIFT_AUTO_CHECKED_OUT").size)
    }

    @Test
    fun `shifts inside the grace period, still running, or not checked in are left alone`() {
        val withinGrace = insertShift(worker.id, -300, -60, "CHECKED_IN", checkInMin = -290)
        val running = insertShift(worker2.id, -60, 400, "CHECKED_IN", checkInMin = -55)
        val notCheckedIn = insertShift(kitchen.id, -500, -200)

        assertEquals(0, autoClose.runOnce())
        assertEquals("CHECKED_IN", shiftStatus(withinGrace))
        assertEquals("CHECKED_IN", shiftStatus(running))
        assertEquals("SCHEDULED", shiftStatus(notCheckedIn))
    }

    @Test
    fun `cashier and manager shifts are never closed automatically, only non-cashier ones are`() {
        val cashierShift = insertShift(cashier.id, -900, -500, "CHECKED_IN", checkInMin = -890, openingCash = 100_000)
        val managerShift = insertShift(manager.id, -900, -500, "CHECKED_IN", checkInMin = -890, openingCash = 0)
        val plain = insertShift(worker.id, -900, -500, "CHECKED_IN", checkInMin = -890)

        assertEquals(1, autoClose.runOnce())
        assertEquals("CHECKED_IN", shiftStatus(cashierShift))
        assertEquals("CHECKED_IN", shiftStatus(managerShift))
        assertEquals("COMPLETED", shiftStatus(plain))

        val overdue = data(api.get("/api/v1/shifts/overdue", manager.accessToken).andExpect(status().isOk))
        assertEquals(setOf(cashierShift, managerShift), overdue["notCheckedOut"].map { it["id"].asLong() }.toSet())
    }

    @Test
    fun `an overdue cashier can still submit the handover late and the shift completes at that time`() {
        val id = insertShift(cashier.id, -900, -500, "CHECKED_IN", checkInMin = -890, openingCash = 100_000)
        autoClose.runOnce()
        assertEquals("CHECKED_IN", shiftStatus(id))

        val h = submitHandoverOk(cashier.accessToken, id, 100_000)
        assertEquals(0L, h["variance"].asLong())
        val row = shiftRow(id)
        assertEquals("COMPLETED", row["status"])
        assertEquals(false, row["auto_checked_out"])
        assertNotNull(row["check_out_at"])
    }

    @Test
    fun `the manager can close an overdue cashier shift with a reason and the cashier then submits the handover`() {
        val id = insertShift(cashier.id, -900, -500, "CHECKED_IN", checkInMin = -890, openingCash = 100_000)
        val checkOut = OffsetDateTime.now(ZoneOffset.UTC).minusHours(8).toString()
        val version = fx.count("SELECT version FROM staff_shifts WHERE id = $id")

        api.post("/api/v1/shifts/$id/adjust", manager.accessToken, mapOf("checkOutAt" to checkOut, "reason" to "Thu ngân quên tan ca", "version" to version))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("COMPLETED"))
        assertEquals("Thu ngân quên tan ca", api.auditRows("SHIFT_ADJUSTED").single()["reason"])

        val h = submitHandoverOk(cashier.accessToken, id, 100_000)
        assertEquals(0L, h["variance"].asLong())
        assertEquals(1, api.auditRows("HANDOVER_SUBMITTED").size)
        assertEquals(0, api.auditRows("SHIFT_CHECKED_OUT").size, "Ca đã được Manager tan hộ")
    }
}
