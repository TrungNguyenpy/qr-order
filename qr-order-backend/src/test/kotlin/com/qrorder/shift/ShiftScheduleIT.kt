package com.qrorder.shift

import com.qrorder.auth.domain.UserRole
import com.qrorder.support.ApiTestClient.Companion.isError
import com.qrorder.support.ShiftIntegrationTestBase
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/**
 * Lập lịch ca (Q1, Q4, Q8, Q9): xếp ca từ mẫu / giờ riêng, ca qua đêm, không chồng giờ (kể cả giữa các ngày),
 * không tạo/sửa/hủy ca đã kết thúc, xếp hàng loạt toàn-bộ-hoặc-không, sao chép tuần, sửa/hủy/đánh vắng/chỉnh chấm công.
 * Ngày xếp ca dùng tương lai để không phụ thuộc giờ chạy test.
 */
class ShiftScheduleIT : ShiftIntegrationTestBase() {

    private val d0: LocalDate get() = today().plusDays(5)

    private fun nextMonday(): LocalDate = today().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).plusWeeks(1)

    private fun version(shiftId: Long): Long = fx.count("SELECT version FROM staff_shifts WHERE id = $shiftId")

    private fun updateBody(userId: Long, workDate: LocalDate, version: Long, vararg extra: Pair<String, Any?>): Map<String, Any?> =
        linkedMapOf<String, Any?>("userId" to userId, "workDate" to workDate.toString(), "version" to version).apply { putAll(extra) }

    // ------------------------------------------------------------------------------------------ xếp ca

    @Test
    fun `manager schedules a shift from a template - snapshot fields, audit and a STOMP signal without money`() {
        val t = createTemplate("Ca sang", "06:00", "14:00")
        stomp.clear()
        val s = createShiftOk(worker.id, d0, t["id"].asLong(), "dutyRole" to "SERVER", "note" to "  Quầy bar ")

        assertEquals("Ca sang", s["shiftName"].asText())
        assertEquals("06:00", s["startTime"].asText())
        assertEquals("14:00", s["endTime"].asText())
        assertEquals(false, s["overnight"].asBoolean())
        assertEquals("SCHEDULED", s["status"].asText())
        assertEquals(d0.toString(), s["workDate"].asText())
        assertEquals("SERVER", s["dutyRole"].asText())
        assertEquals("Quầy bar", s["note"].asText())
        assertEquals(t["id"].asLong(), s["templateId"].asLong())
        assertNotNull(s["userFullName"].asText())

        val audit = api.auditRows("SHIFT_CREATED").single()
        assertEquals("staff_shifts", audit["entity_type"])
        assertEquals(manager.id, (audit["actor_user_id"] as Number).toLong())

        val signal = stomp.on("/topic/shifts").single { it["type"].asText() == "SHIFT_CHANGED" }
        assertEquals("CREATED", signal["change"].asText())
        assertEquals(s["id"].asLong(), signal["shiftId"].asLong())
        assertTrue(!signal.has("openingCash") && !signal.has("amount"), "Tin nhắn ca không được chứa số tiền")
    }

    @Test
    fun `editing a template later does not change shifts already scheduled`() {
        val t = createTemplate("Ca doi", "06:00", "14:00")
        val s = createShiftOk(worker.id, d0, t["id"].asLong())
        api.put("/api/v1/shift-templates/${t["id"].asLong()}", manager.accessToken,
            mapOf("name" to "Ca doi moi", "startTime" to "09:00", "endTime" to "17:00", "version" to t["version"].asLong()))
            .andExpect(status().isOk)

        val shifts = data(api.get("/api/v1/shifts?from=$d0&to=$d0", manager.accessToken).andExpect(status().isOk))
        val mine = shifts.single { it["id"].asLong() == s["id"].asLong() }
        assertEquals("Ca doi", mine["shiftName"].asText())
        assertEquals("06:00", mine["startTime"].asText())
    }

    @Test
    fun `custom hours work, mixing a template with custom hours or missing hours is rejected`() {
        val t = createTemplate("Ca mau", "06:00", "14:00")
        val custom = data(
            createShift(worker.id, d0, null, manager.accessToken, "shiftName" to "Ca le", "startTime" to "18:00", "endTime" to "22:00")
                .andExpect(status().isCreated),
        )
        assertEquals("Ca le", custom["shiftName"].asText())
        assertTrue(custom["templateId"].isNull)

        createShift(worker2.id, d0, t["id"].asLong(), manager.accessToken, "shiftName" to "Khac").isError(400, "VALIDATION_FAILED")
        createShift(worker2.id, d0, null, manager.accessToken, "shiftName" to "Thieu gio").isError(400, "VALIDATION_FAILED")
        createShift(worker2.id, d0, null, manager.accessToken, "shiftName" to "Bang nhau", "startTime" to "08:00", "endTime" to "08:00")
            .isError(400, "VALIDATION_FAILED")
        assertEquals(1L, shiftCount())
    }

    @Test
    fun `overnight shift overlaps the next morning, touching boundaries are allowed, other staff are unaffected`() {
        val night = createTemplate("Dem", "23:00", "06:00")
        val early = createTemplate("Sang som", "05:00", "08:00")
        val morning = createTemplate("Sang", "06:00", "14:00")

        val s = createShiftOk(worker.id, d0, night["id"].asLong())
        assertEquals(true, s["overnight"].asBoolean())
        assertEquals(d0.toString(), s["workDate"].asText())

        createShift(worker.id, d0.plusDays(1), early["id"].asLong()).isError(409, "SHIFT_OVERLAP")
        createShiftOk(worker.id, d0.plusDays(1), morning["id"].asLong()) // [06:00, ...) chạm mốc 06:00 nên không chồng
        createShiftOk(worker2.id, d0.plusDays(1), early["id"].asLong())
        assertEquals(3L, shiftCount())
    }

    @Test
    fun `a cancelled shift frees its slot`() {
        val t = createTemplate("Ca huy", "06:00", "14:00")
        val s = createShiftOk(worker.id, d0, t["id"].asLong())
        api.post("/api/v1/shifts/${s["id"].asLong()}/cancel", manager.accessToken, mapOf("reason" to "Nghỉ lễ", "version" to s["version"].asLong()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("CANCELLED"))
            .andExpect(jsonPath("$.data.cancelReason").value("Nghỉ lễ"))
        createShiftOk(worker.id, d0, t["id"].asLong())
    }

    @Test
    fun `shifts that already ended cannot be scheduled`() {
        val t = createTemplate("Ca cu", "06:00", "14:00")
        createShift(worker.id, today().minusDays(2), t["id"].asLong()).isError(409, "SHIFT_ALREADY_ENDED")
        assertEquals(0L, shiftCount())
    }

    @Test
    fun `only active ASSIGNABLE staff can be scheduled and the template must exist and be active`() {
        val t = createTemplate("Ca hop le", "06:00", "14:00")
        val locked = api.createUser("locked_shift", UserRole.STAFF, status = "LOCKED")
        createShift(admin.id, d0, t["id"].asLong()).isError(422, "SHIFT_USER_NOT_ASSIGNABLE")
        createShift(locked, d0, t["id"].asLong()).isError(422, "SHIFT_USER_NOT_ASSIGNABLE")
        createShift(999_999, d0, t["id"].asLong()).isError(422, "SHIFT_USER_NOT_ASSIGNABLE")

        createShift(worker.id, d0, 999_999).isError(404, "RESOURCE_NOT_FOUND")
        jdbc.update("UPDATE shift_templates SET is_active = false WHERE id = ?", t["id"].asLong())
        createShift(worker.id, d0, t["id"].asLong()).isError(422, "SHIFT_TEMPLATE_INACTIVE")
        assertEquals(0L, shiftCount())
    }

    @Test
    fun `assignable staff lists ACTIVE staff, kitchen and manager but not admin or locked users`() {
        api.createUser("locked_list", UserRole.STAFF, status = "LOCKED")
        // Các fixture khai báo `lazy`: phải tạo user TRƯỚC khi gọi API, nếu không danh sách chưa có họ.
        val expected = setOf(worker.id, kitchen.id, manager.id)
        val adminId = admin.id
        val ids = data(api.get("/api/v1/shifts/assignable-staff", manager.accessToken).andExpect(status().isOk)).map { it["id"].asLong() }.toSet()
        assertTrue(ids.containsAll(expected), "thiếu nhân viên hợp lệ: ids=$ids, expected=$expected")
        assertTrue(adminId !in ids)
        assertEquals(0L, fx.count("SELECT count(*) FROM users WHERE status = 'LOCKED' AND id IN (${ids.joinToString(",")})"))
    }

    // ------------------------------------------------------------------------------------------ hàng loạt và sao chép tuần

    @Test
    fun `bulk scheduling creates every shift`() {
        val t = createTemplate("Ca loat", "06:00", "14:00")
        val items = listOf(worker, worker2, kitchen).map { mapOf("userId" to it.id, "workDate" to d0.toString(), "templateId" to t["id"].asLong()) }
        val created = data(api.post("/api/v1/shifts/bulk", manager.accessToken, mapOf("items" to items)).andExpect(status().isCreated))["created"]
        assertEquals(3, created.size())
        assertEquals(3L, shiftCount())
        assertEquals(3, api.auditRows("SHIFT_CREATED").size)
    }

    @Test
    fun `bulk is all-or-nothing with a per-row conflict list - inside the batch and against existing shifts`() {
        val t = createTemplate("Ca loat 2", "06:00", "14:00")
        val tid = t["id"].asLong()
        fun item(userId: Long, date: LocalDate = d0) = mapOf("userId" to userId, "workDate" to date.toString(), "templateId" to tid)

        // Trùng ngay trong lô: dòng thứ hai bị báo.
        api.post("/api/v1/shifts/bulk", manager.accessToken, mapOf("items" to listOf(item(worker.id), item(worker.id), item(worker2.id))))
            .isError(409, "SHIFT_OVERLAP")
            .andExpect(jsonPath("$.error.details[0].field").value("items[1]"))
        assertEquals(0L, shiftCount())

        // Trùng với ca đã có trong DB: dòng đầu bị báo, dòng hợp lệ cũng không được tạo.
        createShiftOk(worker.id, d0, tid)
        api.post("/api/v1/shifts/bulk", manager.accessToken, mapOf("items" to listOf(item(worker.id), item(kitchen.id))))
            .isError(409, "SHIFT_OVERLAP")
            .andExpect(jsonPath("$.error.details[0].field").value("items[0]"))
        assertEquals(1L, shiftCount())
    }

    @Test
    fun `bulk rejects empty and oversized lists`() {
        val t = createTemplate("Ca loat 3", "06:00", "14:00")
        api.post("/api/v1/shifts/bulk", manager.accessToken, mapOf("items" to emptyList<Any>())).isError(400, "VALIDATION_FAILED")
        val tooMany = (0..50).map { mapOf("userId" to worker.id, "workDate" to d0.plusDays(it.toLong()).toString(), "templateId" to t["id"].asLong()) }
        api.post("/api/v1/shifts/bulk", manager.accessToken, mapOf("items" to tooMany)).isError(400, "VALIDATION_FAILED")
        assertEquals(0L, shiftCount())
    }

    @Test
    fun `copy-week duplicates the live shifts a week later and a second copy conflicts without creating anything`() {
        val src = nextMonday()
        val target = src.plusWeeks(1)
        val tid = createTemplate("Ca tuan", "06:00", "14:00")["id"].asLong()
        createShiftOk(worker.id, src, tid)
        createShiftOk(worker.id, src.plusDays(2), tid)
        createShiftOk(kitchen.id, src.plusDays(6), tid)
        val cancelled = createShiftOk(worker2.id, src.plusDays(1), tid)
        api.post("/api/v1/shifts/${cancelled["id"].asLong()}/cancel", manager.accessToken, mapOf("reason" to "Nghỉ", "version" to cancelled["version"].asLong()))
            .andExpect(status().isOk)
        assertEquals(4L, shiftCount())

        val body = mapOf("sourceWeekStart" to src.toString(), "targetWeekStart" to target.toString())
        val result = data(api.post("/api/v1/shifts/copy-week", manager.accessToken, body).andExpect(status().isCreated))
        assertEquals(3, result["created"].size())
        assertEquals(0, result["skippedInactiveUsers"].asInt())
        assertEquals(
            setOf(target.toString(), target.plusDays(2).toString(), target.plusDays(6).toString()),
            result["created"].map { it["workDate"].asText() }.toSet(),
        )
        assertEquals(7L, shiftCount())

        api.post("/api/v1/shifts/copy-week", manager.accessToken, body).isError(409, "SHIFT_OVERLAP")
        assertEquals(7L, shiftCount())
    }

    @Test
    fun `copy-week validates Mondays, filters by user and skips users who are no longer active`() {
        val src = nextMonday()
        val tid = createTemplate("Ca tuan 2", "06:00", "14:00")["id"].asLong()
        createShiftOk(worker.id, src, tid)
        createShiftOk(kitchen.id, src.plusDays(1), tid)

        api.post("/api/v1/shifts/copy-week", manager.accessToken, mapOf("sourceWeekStart" to src.plusDays(1).toString(), "targetWeekStart" to src.plusWeeks(1).toString()))
            .isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shifts/copy-week", manager.accessToken, mapOf("sourceWeekStart" to src.toString(), "targetWeekStart" to src.toString()))
            .isError(400, "VALIDATION_FAILED")

        val onlyWorker = data(
            api.post("/api/v1/shifts/copy-week", manager.accessToken,
                mapOf("sourceWeekStart" to src.toString(), "targetWeekStart" to src.plusWeeks(1).toString(), "userIds" to listOf(worker.id)))
                .andExpect(status().isCreated),
        )
        assertEquals(1, onlyWorker["created"].size())

        jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", worker.id)
        val skipped = data(
            api.post("/api/v1/shifts/copy-week", manager.accessToken,
                mapOf("sourceWeekStart" to src.toString(), "targetWeekStart" to src.plusWeeks(2).toString()))
                .andExpect(status().isCreated),
        )
        assertEquals(1, skipped["created"].size())
        assertEquals(1, skipped["skippedInactiveUsers"].asInt())
    }

    // ------------------------------------------------------------------------------------------ sửa, hủy, đánh vắng, chỉnh

    @Test
    fun `update moves a scheduled shift, bumps version, audits and may overlap only itself`() {
        val s = createShiftOk(worker.id, d0, null, "shiftName" to "Ca A", "startTime" to "08:00", "endTime" to "12:00")
        val id = s["id"].asLong()

        api.put("/api/v1/shifts/$id", manager.accessToken,
            updateBody(worker.id, d0, s["version"].asLong(), "shiftName" to "Ca A doi", "startTime" to "09:00", "endTime" to "13:00"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.shiftName").value("Ca A doi"))
            .andExpect(jsonPath("$.data.startTime").value("09:00"))
            .andExpect(jsonPath("$.data.version").value(s["version"].asLong() + 1))
        assertEquals(1, api.auditRows("SHIFT_UPDATED").size)

        api.put("/api/v1/shifts/$id", manager.accessToken,
            updateBody(worker.id, d0, s["version"].asLong(), "shiftName" to "X", "startTime" to "09:00", "endTime" to "13:00"))
            .isError(409, "CONCURRENT_MODIFICATION")

        createShiftOk(worker2.id, d0, null, "shiftName" to "Ca B", "startTime" to "14:00", "endTime" to "18:00")
        api.put("/api/v1/shifts/$id", manager.accessToken,
            updateBody(worker2.id, d0, version(id), "shiftName" to "Ca A", "startTime" to "13:00", "endTime" to "15:00"))
            .isError(409, "SHIFT_OVERLAP")
    }

    @Test
    fun `update and cancel are refused for shifts that already started or ended`() {
        val checkedIn = insertShift(worker.id, -30, 400, "CHECKED_IN", checkInMin = -20)
        val ended = insertShift(worker2.id, -900, -300)

        api.put("/api/v1/shifts/$checkedIn", manager.accessToken,
            updateBody(worker.id, d0, version(checkedIn), "shiftName" to "X", "startTime" to "08:00", "endTime" to "12:00"))
            .isError(409, "SHIFT_INVALID_STATE")
        api.put("/api/v1/shifts/$ended", manager.accessToken,
            updateBody(worker2.id, d0, version(ended), "shiftName" to "X", "startTime" to "08:00", "endTime" to "12:00"))
            .isError(409, "SHIFT_ALREADY_ENDED")

        api.post("/api/v1/shifts/$checkedIn/cancel", manager.accessToken, mapOf("reason" to "Thử", "version" to version(checkedIn)))
            .isError(409, "SHIFT_INVALID_STATE")
        api.post("/api/v1/shifts/$ended/cancel", manager.accessToken, mapOf("reason" to "Thử", "version" to version(ended)))
            .isError(409, "SHIFT_ALREADY_ENDED")
        api.post("/api/v1/shifts/$ended/cancel", manager.accessToken, mapOf("version" to version(ended))).isError(400, "VALIDATION_FAILED")
        assertEquals("CHECKED_IN", shiftStatus(checkedIn))
        assertEquals("SCHEDULED", shiftStatus(ended))
    }

    @Test
    fun `cancel records who, when and why`() {
        val s = createShiftOk(worker.id, d0, null, "shiftName" to "Ca huy", "startTime" to "08:00", "endTime" to "12:00")
        api.post("/api/v1/shifts/${s["id"].asLong()}/cancel", manager.accessToken, mapOf("reason" to "Khách đặt bàn ít", "version" to s["version"].asLong()))
            .andExpect(status().isOk)
        val row = shiftRow(s["id"].asLong())
        assertEquals("CANCELLED", row["status"])
        assertEquals(manager.id, (row["cancelled_by"] as Number).toLong())
        assertNotNull(row["cancelled_at"])
        assertEquals("Khách đặt bàn ít", api.auditRows("SHIFT_CANCELLED").single()["reason"])
    }

    @Test
    fun `absence is only marked by hand - never automatically (Q4) - and overdue shifts are listed`() {
        val future = insertShift(worker.id, 60, 400)
        val started = insertShift(worker2.id, -30, 400)
        val missed = insertShift(kitchen.id, -900, -300)
        // Ca thu ngân quá hạn không bao giờ tự đóng (Q3) nên vẫn nằm trong danh sách "chưa tan ca".
        val unclosed = insertShift(cashier.id, -900, -300, "CHECKED_IN", checkInMin = -890)

        api.post("/api/v1/shifts/$future/mark-absent", manager.accessToken, mapOf("version" to version(future))).isError(409, "SHIFT_INVALID_STATE")

        // Scheduler tự tan ca KHÔNG được đánh vắng ca nào (kể cả ca đã kết thúc mà chưa ai vào ca).
        autoClose.runOnce()
        assertEquals("SCHEDULED", shiftStatus(missed))
        assertEquals("CHECKED_IN", shiftStatus(unclosed))

        val overdue = data(api.get("/api/v1/shifts/overdue", manager.accessToken).andExpect(status().isOk))
        assertEquals(listOf(missed), overdue["notCheckedIn"].map { it["id"].asLong() })
        assertTrue(unclosed in overdue["notCheckedOut"].map { it["id"].asLong() })

        api.post("/api/v1/shifts/$started/mark-absent", manager.accessToken, mapOf("note" to "Không liên lạc được", "version" to version(started)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("ABSENT"))
        api.post("/api/v1/shifts/$missed/mark-absent", manager.accessToken, mapOf("version" to version(missed))).andExpect(status().isOk)
        assertEquals("ABSENT", shiftStatus(missed))
        assertEquals(2, api.auditRows("SHIFT_MARKED_ABSENT").size)
    }

    @Test
    fun `adjust fixes attendance with a mandatory reason - complete, reopen, and validations`() {
        val id = insertShift(worker.id, -600, -240) // đã kết thúc, chưa ai vào ca
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        val checkIn = now.minusHours(10).toString()
        val checkOut = now.minusHours(5).toString()

        api.post("/api/v1/shifts/$id/adjust", manager.accessToken, mapOf("checkInAt" to checkIn, "checkOutAt" to checkOut, "version" to version(id)))
            .isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shifts/$id/adjust", manager.accessToken,
            mapOf("checkInAt" to now.plusHours(1).toString(), "reason" to "Sai", "version" to version(id)))
            .isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shifts/$id/adjust", manager.accessToken,
            mapOf("checkInAt" to checkOut, "checkOutAt" to checkIn, "reason" to "Sai", "version" to version(id)))
            .isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shifts/$id/adjust", manager.accessToken, mapOf("reason" to "Quên", "version" to version(id)))
            .isError(400, "VALIDATION_FAILED")
        assertEquals("SCHEDULED", shiftStatus(id))

        api.post("/api/v1/shifts/$id/adjust", manager.accessToken,
            mapOf("checkInAt" to checkIn, "checkOutAt" to checkOut, "reason" to "Quên bấm chấm công", "version" to version(id)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("COMPLETED"))
            .andExpect(jsonPath("$.data.autoCheckedOut").value(false))
        val audit = api.auditRows("SHIFT_ADJUSTED").single()
        assertEquals("Quên bấm chấm công", audit["reason"])
        assertEquals("SCHEDULED", api.jsonOf(audit["old_value"])["status"].asText())

        val onlyIn = insertShift(worker2.id, -300, -100)
        api.post("/api/v1/shifts/$onlyIn/adjust", manager.accessToken, mapOf("checkInAt" to now.minusHours(4).toString(), "reason" to "Chưa tan", "version" to version(onlyIn)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("CHECKED_IN"))

        val cancelled = insertShift(kitchen.id, 600, 700).also {
            jdbc.update(
                "UPDATE staff_shifts SET status = 'CANCELLED', cancel_reason = 'x', cancelled_by = ?, cancelled_at = now() WHERE id = ?",
                manager.id, it,
            )
        }
        api.post("/api/v1/shifts/$cancelled/adjust", manager.accessToken, mapOf("checkInAt" to checkIn, "reason" to "Thử", "version" to version(cancelled)))
            .isError(409, "SHIFT_INVALID_STATE")
    }

    @Test
    fun `adjust is rejected for a future shift that has not reached its check-in window`() {
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        // Ca ngày mai: chưa tới cửa sổ mở ca. Dù nhập giờ vào hợp lệ (quá khứ) cũng không được chuyển sang CHECKED_IN.
        val tomorrow = insertShift(worker.id, 600, 900)
        api.post("/api/v1/shifts/$tomorrow/adjust", manager.accessToken,
            mapOf("checkInAt" to now.minusMinutes(5).toString(), "reason" to "Thử chỉnh ca ngày mai", "version" to version(tomorrow)))
            .isError(422, "SHIFT_NOT_STARTED_YET")
        assertEquals("SCHEDULED", shiftStatus(tomorrow))
        assertEquals(0, api.auditRows("SHIFT_ADJUSTED").size)

        // Còn 45 phút mới bắt đầu (cửa sổ mở ca là 30 phút): vẫn chưa được.
        val soon = insertShift(worker2.id, 45, 300)
        api.post("/api/v1/shifts/$soon/adjust", manager.accessToken,
            mapOf("checkInAt" to now.toString(), "reason" to "Sớm quá", "version" to version(soon)))
            .isError(422, "SHIFT_NOT_STARTED_YET")
        assertEquals("SCHEDULED", shiftStatus(soon))
    }

    @Test
    fun `adjust accepts a shift inside its check-in window and rejects a check-in earlier than the window`() {
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        // Còn 20 phút mới bắt đầu (trong cửa sổ 30 phút): được chỉnh, giờ vào = bây giờ.
        val inWindow = insertShift(worker.id, 20, 300)
        api.post("/api/v1/shifts/$inWindow/adjust", manager.accessToken,
            mapOf("checkInAt" to now.toString(), "reason" to "Quên bấm vào ca", "version" to version(inWindow)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("CHECKED_IN"))

        // Ca đã bắt đầu 60 phút trước: giờ vào ca sớm hơn 45 phút trước giờ bắt đầu (ví dụ "ngày hôm trước") bị chặn.
        val started = insertShift(worker2.id, -60, 300)
        api.post("/api/v1/shifts/$started/adjust", manager.accessToken,
            mapOf("checkInAt" to now.minusMinutes(60 + 45).toString(), "reason" to "Nhầm ngày", "version" to version(started)))
            .isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shifts/$started/adjust", manager.accessToken,
            mapOf("checkInAt" to now.minusDays(1).toString(), "reason" to "Nhầm ngày", "version" to version(started)))
            .isError(400, "VALIDATION_FAILED")
        assertEquals("SCHEDULED", shiftStatus(started))

        // Vào ca sớm 15 phút so với giờ bắt đầu (còn trong cửa sổ) thì hợp lệ.
        api.post("/api/v1/shifts/$started/adjust", manager.accessToken,
            mapOf("checkInAt" to now.minusMinutes(60 + 15).toString(), "reason" to "Vào sớm", "version" to version(started)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("CHECKED_IN"))
    }

    // ------------------------------------------------------------------------------------------ đọc và phân quyền

    @Test
    fun `list is limited by range and can be filtered by user`() {
        val t = createTemplate("Ca xem", "06:00", "14:00")["id"].asLong()
        createShiftOk(worker.id, d0, t)
        createShiftOk(worker2.id, d0, t)

        assertEquals(2, data(api.get("/api/v1/shifts?from=$d0&to=$d0", manager.accessToken).andExpect(status().isOk)).size())
        assertEquals(1, data(api.get("/api/v1/shifts?from=$d0&to=$d0&userId=${worker.id}", admin.accessToken).andExpect(status().isOk)).size())
        api.get("/api/v1/shifts?from=$d0&to=${d0.plusDays(40)}", manager.accessToken).isError(400, "VALIDATION_FAILED")
        api.get("/api/v1/shifts?from=${d0.plusDays(1)}&to=$d0", manager.accessToken).isError(400, "VALIDATION_FAILED")
    }

    @Test
    fun `scheduling endpoints are closed to STAFF, KITCHEN and anonymous callers`() {
        val id = insertShift(worker.id, 60, 400)
        listOf(staff, kitchen, cashier).forEach { u ->
            api.get("/api/v1/shifts?from=$d0&to=$d0", u.accessToken).isError(403, "PERMISSION_DENIED")
            api.get("/api/v1/shifts/assignable-staff", u.accessToken).isError(403, "PERMISSION_DENIED")
            api.get("/api/v1/shifts/overdue", u.accessToken).isError(403, "PERMISSION_DENIED")
            api.get("/api/v1/shifts/checkin-qr", u.accessToken).isError(403, "PERMISSION_DENIED")
            createShift(worker.id, d0, null, u.accessToken, "shiftName" to "X", "startTime" to "08:00", "endTime" to "12:00").isError(403, "PERMISSION_DENIED")
            api.post("/api/v1/shifts/$id/cancel", u.accessToken, mapOf("reason" to "x", "version" to 0)).isError(403, "PERMISSION_DENIED")
            api.post("/api/v1/shifts/$id/adjust", u.accessToken, mapOf("reason" to "x", "version" to 0)).isError(403, "PERMISSION_DENIED")
        }
        api.get("/api/v1/shifts?from=$d0&to=$d0", null).isError(401, "UNAUTHENTICATED")
        assertNull(api.auditRows("SHIFT_CANCELLED").firstOrNull())
    }
}
