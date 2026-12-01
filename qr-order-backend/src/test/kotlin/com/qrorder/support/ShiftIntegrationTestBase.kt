package com.qrorder.support

import com.fasterxml.jackson.databind.JsonNode
import com.qrorder.auth.domain.UserRole
import com.qrorder.shift.service.ShiftAutoCloseService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Nền cho integration test chia ca & chốt ca (V5): MockMvc + PostgreSQL thật (COMMIT thật), bộ ghi STOMP.
 * Ca dùng cho test vào/ra ca được chèn bằng SQL theo đồng hồ DB (`now() + n phút`) để không phụ thuộc giờ chạy test;
 * test lập lịch qua API dùng ngày tương lai. `cashier` (STAFF + PAYMENT_PROCESS) và `manager` là thu ngân.
 */
abstract class ShiftIntegrationTestBase : BillingIntegrationTestBase() {

    @Autowired protected lateinit var autoClose: ShiftAutoCloseService

    protected val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    /** Nhân viên phục vụ thường (không có PAYMENT_PROCESS). */
    protected val worker: LoggedInUser by lazy { api.loggedIn("worker_shift", UserRole.STAFF) }
    protected val worker2: LoggedInUser by lazy { api.loggedIn("worker2_shift", UserRole.STAFF) }

    protected fun today(): LocalDate = LocalDate.now(zone)

    /**
     * Chèn một ca theo mốc tương đối với `now()` của DB (đơn vị phút). [checkInMin]/[checkOutMin] null = chưa có.
     * Giờ bắt đầu/kết thúc (start_time/end_time) lấy từ chính mốc tuyệt đối đổi sang giờ Việt Nam.
     */
    protected fun insertShift(
        userId: Long,
        startMin: Long,
        endMin: Long,
        status: String = "SCHEDULED",
        checkInMin: Long? = null,
        checkOutMin: Long? = null,
        openingCash: Long? = null,
        name: String = "Ca thử",
        autoCheckedOut: Boolean = false,
    ): Long {
        fun ts(min: Long?) = if (min == null) "NULL" else "now() + interval '$min minutes'"
        return jdbc.queryForObject(
            """WITH t AS (SELECT now() + interval '$startMin minutes' AS s, now() + interval '$endMin minutes' AS e)
               INSERT INTO staff_shifts (user_id, work_date, shift_name, start_time, end_time, start_at, end_at, status,
                                         check_in_at, check_out_at, opening_cash, auto_checked_out, created_by)
               SELECT ?, (s AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, ?, (s AT TIME ZONE 'Asia/Ho_Chi_Minh')::time,
                      (e AT TIME ZONE 'Asia/Ho_Chi_Minh')::time, s, e, ?, ${ts(checkInMin)}, ${ts(checkOutMin)}, CAST(? AS bigint), ?, ?
                 FROM t RETURNING id""",
            Long::class.java, userId, name, status, openingCash, autoCheckedOut, manager.id,
        )!!
    }

    protected fun shiftRow(id: Long): Map<String, Any?> = jdbc.queryForMap("SELECT * FROM staff_shifts WHERE id = ?", id)

    protected fun shiftStatus(id: Long): String = shiftRow(id)["status"] as String

    protected fun shiftCount(): Long = fx.count("SELECT count(*) FROM staff_shifts")

    protected fun setCheckinQrRequired(required: Boolean) {
        jdbc.update("UPDATE restaurant_settings SET require_shift_checkin_qr = ?", required)
    }

    protected fun checkIn(token: String, shiftId: Long, body: Map<String, Any?> = emptyMap()): ResultActions =
        api.post("/api/v1/shifts/$shiftId/check-in", token, body)

    protected fun checkOut(token: String, shiftId: Long): ResultActions = api.post("/api/v1/shifts/$shiftId/check-out", token, null)

    protected fun createTemplate(name: String, start: String, end: String, token: String = manager.accessToken): JsonNode =
        data(api.post("/api/v1/shift-templates", token, mapOf("name" to name, "startTime" to start, "endTime" to end)).andExpect(status().isCreated))

    /** Xếp ca qua API; [extra] thêm/ghi đè trường. */
    protected fun createShift(
        userId: Long,
        workDate: LocalDate,
        templateId: Long? = null,
        token: String = manager.accessToken,
        vararg extra: Pair<String, Any?>,
    ): ResultActions {
        val body = linkedMapOf<String, Any?>("userId" to userId, "workDate" to workDate.toString())
        if (templateId != null) body["templateId"] = templateId
        body.putAll(extra)
        return api.post("/api/v1/shifts", token, body)
    }

    protected fun createShiftOk(userId: Long, workDate: LocalDate, templateId: Long? = null, vararg extra: Pair<String, Any?>): JsonNode =
        data(createShift(userId, workDate, templateId, manager.accessToken, *extra).andExpect(status().isCreated))

    /** Một Bill 159.000 (2 Phở nhỏ + 1 Cà phê nhỏ, mọi món đã phục vụ) sẵn sàng để thu; trả billId. */
    protected fun billedOrder(tableCode: String = "T01"): Long {
        val (_, orderId, items) = tableWithStandardOrder(tableCode)
        items.forEach { advance(it, "SERVED") }
        return createBillOk(orderId)["id"].asLong()
    }

    protected fun submitHandover(
        token: String,
        shiftId: Long,
        closingCash: Long,
        requestId: UUID = UUID.randomUUID(),
        note: String? = null,
        openingCash: Long? = null,
    ): ResultActions {
        val body = linkedMapOf<String, Any?>("requestId" to requestId.toString(), "closingCash" to closingCash)
        if (note != null) body["note"] = note
        if (openingCash != null) body["openingCash"] = openingCash
        return api.post("/api/v1/shifts/$shiftId/handover", token, body)
    }

    protected fun submitHandoverOk(token: String, shiftId: Long, closingCash: Long, requestId: UUID = UUID.randomUUID()): JsonNode =
        data(submitHandover(token, shiftId, closingCash, requestId).andExpect(status().isCreated))

    protected fun review(action: String, handoverId: Long, version: Long, note: String? = null, token: String = manager.accessToken): ResultActions =
        api.post("/api/v1/shift-handovers/$handoverId/$action", token, mapOf("note" to note, "version" to version))

    protected fun handoverRow(id: Long): Map<String, Any?> = jdbc.queryForMap("SELECT * FROM shift_handovers WHERE id = ?", id)
}
