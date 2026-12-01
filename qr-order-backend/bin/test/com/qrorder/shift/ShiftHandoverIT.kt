package com.qrorder.shift

import com.qrorder.auth.domain.Permission
import com.qrorder.auth.domain.UserRole
import com.qrorder.common.error.ErrorCode
import com.qrorder.support.ApiTestClient.Companion.isError
import com.qrorder.support.LoggedInUser
import com.qrorder.support.ShiftIntegrationTestBase
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * Chốt ca thu ngân (Q5, Q6, Q7, Q11): doanh thu theo phương thức và theo người xác nhận, hoàn tiền mặt, chặn khi còn giao dịch
 * PENDING, nộp phiếu = tan ca nguyên tử, idempotent theo requestId, nộp muộn cho ca đã tan, duyệt/đánh dấu theo quy tắc.
 */
class ShiftHandoverIT : ShiftIntegrationTestBase() {

    private val manager2: LoggedInUser by lazy { api.loggedIn("manager2_shift", UserRole.MANAGER) }

    private fun cashierShift(user: LoggedInUser = cashier, opening: Long = 1_000_000): Long =
        insertShift(user.id, -120, 360, "CHECKED_IN", checkInMin = -110, openingCash = opening)

    private fun preview(token: String, shiftId: Long) = api.get("/api/v1/shifts/$shiftId/handover-preview", token)

    /** Bill 159.000 thu bởi thu ngân: 100.000 tiền mặt + 40.000 chuyển khoản + 19.000 thẻ. */
    private fun payMixed(): Long {
        val billId = billedOrder()
        payOk(billId, 100_000)
        payOk(billId, 40_000, method = "BANK_TRANSFER")
        payOk(billId, 19_000, method = "CARD_POS")
        return billId
    }

    // ------------------------------------------------------------------------------------------ số liệu và nộp phiếu

    @Test
    fun `preview and submit - sales split by method, expected cash, variance, atomic check-out, audit and STOMP`() {
        val shiftId = cashierShift()
        payMixed()

        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.cashSales").value(100_000))
            .andExpect(jsonPath("$.data.transferSales").value(40_000))
            .andExpect(jsonPath("$.data.cardSales").value(19_000))
            .andExpect(jsonPath("$.data.otherSales").value(0))
            .andExpect(jsonPath("$.data.totalSales").value(159_000))
            .andExpect(jsonPath("$.data.cashRefunds").value(0))
            .andExpect(jsonPath("$.data.paymentCount").value(3))
            .andExpect(jsonPath("$.data.openingCash").value(1_000_000))
            .andExpect(jsonPath("$.data.expectedCash").value(1_100_000))
            .andExpect(jsonPath("$.data.pendingTransactions").value(0))
            .andExpect(jsonPath("$.data.canSubmit").value(true))
            .andExpect(jsonPath("$.data.alreadySubmitted").value(false))
        assertEquals(0L, fx.count("SELECT count(*) FROM shift_handovers"), "Xem trước không ghi dữ liệu")
        stomp.clear()

        val h = data(
            submitHandover(cashier.accessToken, shiftId, 1_095_000, note = "Thiếu 5k tiền lẻ").andExpect(status().isCreated),
        )
        assertEquals(1_100_000L, h["expectedCash"].asLong())
        assertEquals(1_095_000L, h["closingCash"].asLong())
        assertEquals(-5_000L, h["variance"].asLong())
        assertEquals(true, h["exceedsTolerance"].asBoolean())
        assertEquals(159_000L, h["totalSales"].asLong())
        assertEquals(3, h["paymentCount"].asInt())
        assertEquals("PENDING_REVIEW", h["status"].asText())
        assertEquals(shiftId, h["staffShiftId"].asLong())
        assertEquals(cashier.id, h["userId"].asLong())
        assertEquals("Thiếu 5k tiền lẻ", h["note"].asText())

        val shift = shiftRow(shiftId)
        assertEquals("COMPLETED", shift["status"])
        assertNotNull(shift["check_out_at"])
        assertEquals(false, shift["auto_checked_out"])
        assertEquals(1, api.auditRows("HANDOVER_SUBMITTED").size)
        assertEquals(1, api.auditRows("SHIFT_CHECKED_OUT").size)
        assertTrue(stomp.on("/topic/shifts").any { it["type"].asText() == "HANDOVER_CHANGED" && it["change"].asText() == "SUBMITTED" })
        assertTrue(stomp.on("/topic/shifts").none { it.has("closingCash") || it.has("variance") }, "Tín hiệu không chứa số tiền")

        // Tiền cuối ca của phiếu gần nhất là gợi ý tiền đầu ca của người kế tiếp (Q6).
        assertEquals(1_095_000L, data(api.get("/api/v1/shifts/my", cashier.accessToken).andExpect(status().isOk))["suggestedOpeningCash"].asLong())
        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(jsonPath("$.data.alreadySubmitted").value(true))
            .andExpect(jsonPath("$.data.canSubmit").value(false))
    }

    @Test
    fun `only the cashier's own confirmed transactions inside the shift window are counted`() {
        val cashier2 = api.loggedIn("cashier2_shift", UserRole.STAFF).also { fx.grant(it.id, Permission.PAYMENT_PROCESS, manager.id) }
        val shiftId = cashierShift()
        val billId = billedOrder()
        payOk(billId, 100_000)
        data(pay(billId, 59_000, method = "CARD_POS", token = cashier2.accessToken).andExpect(status().isCreated))

        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(jsonPath("$.data.cashSales").value(100_000))
            .andExpect(jsonPath("$.data.cardSales").value(0))
            .andExpect(jsonPath("$.data.paymentCount").value(1))

        // Giao dịch xác nhận TRƯỚC giờ vào ca không thuộc ca này.
        jdbc.update("UPDATE staff_shifts SET check_in_at = now() + interval '1 minute' WHERE id = ?", shiftId)
        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(jsonPath("$.data.cashSales").value(0))
            .andExpect(jsonPath("$.data.paymentCount").value(0))
    }

    @Test
    fun `cash refunds confirmed by the manager reduce the expected cash`() {
        val (_, _, billId) = paidAndClosed()
        val shiftId = insertShift(manager.id, -120, 360, "CHECKED_IN", checkInMin = -110, openingCash = 200_000)
        requestVoidOk(billId)
        refundOk(billId, 50_000)

        api.get("/api/v1/shifts/$shiftId/handover-preview", manager.accessToken)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.cashSales").value(0))
            .andExpect(jsonPath("$.data.cashRefunds").value(50_000))
            .andExpect(jsonPath("$.data.expectedCash").value(150_000))

        val h = submitHandoverOk(manager.accessToken, shiftId, 150_000)
        assertEquals(0L, h["variance"].asLong())
        assertEquals(false, h["exceedsTolerance"].asBoolean())
        assertEquals(150_000L, h["expectedCash"].asLong())
    }

    @Test
    fun `pending payments block the handover until they are confirmed`() {
        val shiftId = cashierShift()
        val billId = billedOrder()
        payOk(billId, 100_000)
        val pendingId = payOk(billId, 59_000, "PENDING", "CARD_POS")["payment"]["id"].asLong()

        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(jsonPath("$.data.pendingTransactions").value(1))
            .andExpect(jsonPath("$.data.canSubmit").value(false))
        submitHandover(cashier.accessToken, shiftId, 1_100_000).isError(409, "HANDOVER_HAS_PENDING_PAYMENT")
        assertEquals("CHECKED_IN", shiftStatus(shiftId))
        assertEquals(0L, fx.count("SELECT count(*) FROM shift_handovers"))

        confirmPayment(pendingId, "SUCCESS").andExpect(status().isOk)
        val h = submitHandoverOk(cashier.accessToken, shiftId, 1_100_000)
        assertEquals(59_000L, h["cardSales"].asLong())
        assertEquals(100_000L, h["cashSales"].asLong())
    }

    @Test
    fun `a zero revenue handover is allowed`() {
        val shiftId = cashierShift(opening = 300_000)
        val h = submitHandoverOk(cashier.accessToken, shiftId, 300_000)
        assertEquals(0L, h["totalSales"].asLong())
        assertEquals(0L, h["variance"].asLong())
    }

    // ------------------------------------------------------------------------------------------ idempotent, trùng, đồng thời

    @Test
    fun `resending the same requestId returns the same handover, a different requestId is refused`() {
        val shiftId = cashierShift()
        val requestId = UUID.randomUUID()
        val first = submitHandoverOk(cashier.accessToken, shiftId, 1_000_000, requestId)
        val again = submitHandoverOk(cashier.accessToken, shiftId, 1_000_000, requestId)
        assertEquals(first["id"].asLong(), again["id"].asLong())
        assertEquals(1L, fx.count("SELECT count(*) FROM shift_handovers"))
        assertEquals(1, api.auditRows("HANDOVER_SUBMITTED").size)

        submitHandover(cashier.accessToken, shiftId, 1_000_000, UUID.randomUUID()).isError(409, "HANDOVER_ALREADY_SUBMITTED")

        // requestId của phiếu khác không dùng lại được.
        val managerShift = insertShift(manager.id, -120, 360, "CHECKED_IN", checkInMin = -110, openingCash = 0)
        submitHandover(manager.accessToken, managerShift, 0, requestId).isError(409, "DUPLICATE_REQUEST_ID")
        assertEquals("CHECKED_IN", shiftStatus(managerShift))
    }

    @Test
    fun `concurrent submissions with the same requestId produce a single handover`() {
        val shiftId = cashierShift()
        val requestId = UUID.randomUUID()
        val calls = (1..2).map {
            CompletableFuture.supplyAsync {
                val r = submitHandover(cashier.accessToken, shiftId, 1_000_000, requestId).andReturn().response
                r.status to api.jsonOf(r.contentAsString)["data"]["id"].asLong()
            }
        }
        val results = calls.map { it.get() }
        assertTrue(results.all { it.first == 201 }, "Cả hai đều thành công (idempotent): $results")
        assertEquals(1, results.map { it.second }.toSet().size)
        assertEquals(1L, fx.count("SELECT count(*) FROM shift_handovers"))
    }

    // ------------------------------------------------------------------------------------------ điều kiện và quyền

    @Test
    fun `eligibility - cashier permission, owner, shift state and input validation`() {
        val shiftId = cashierShift()
        listOf(worker, kitchen, staff, admin).forEach {
            api.get("/api/v1/shifts/$shiftId/handover-preview", it.accessToken).isError(403, "PERMISSION_DENIED")
            submitHandover(it.accessToken, shiftId, 0).isError(403, "PERMISSION_DENIED")
        }
        // Thu ngân khác không chốt hộ được ca của người khác.
        val cashier2 = api.loggedIn("cashier3_shift", UserRole.STAFF).also { fx.grant(it.id, Permission.PAYMENT_PROCESS, manager.id) }
        submitHandover(cashier2.accessToken, shiftId, 0).isError(404, "RESOURCE_NOT_FOUND")
        preview(cashier2.accessToken, shiftId).isError(404, "RESOURCE_NOT_FOUND")

        // Ca chưa vào ca thì chưa chốt được.
        val notStarted = insertShift(cashier2.id, 30, 400)
        submitHandover(cashier2.accessToken, notStarted, 0).isError(409, "SHIFT_INVALID_STATE")

        api.post("/api/v1/shifts/$shiftId/handover", cashier.accessToken, mapOf("closingCash" to 1)).isError(400, "VALIDATION_FAILED")
        api.post("/api/v1/shifts/$shiftId/handover", cashier.accessToken, mapOf("requestId" to UUID.randomUUID().toString())).isError(400, "VALIDATION_FAILED")
        submitHandover(cashier.accessToken, shiftId, -5).isError(400, "VALIDATION_FAILED")
        assertEquals("CHECKED_IN", shiftStatus(shiftId))
    }

    @Test
    fun `late handover for a completed shift without one - window ends at check-out and a later payment is not counted`() {
        val shiftId = insertShift(cashier.id, -300, -60, "COMPLETED", checkInMin = -290, checkOutMin = -70, openingCash = 300_000)
        val billId = billedOrder()
        payOk(billId, 159_000) // xác nhận SAU giờ tan ca nên không thuộc ca này

        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.cashSales").value(0))
            .andExpect(jsonPath("$.data.canSubmit").value(true))
        val h = submitHandoverOk(cashier.accessToken, shiftId, 300_000)
        assertEquals(0L, h["variance"].asLong())
        assertEquals("COMPLETED", shiftStatus(shiftId))
        assertEquals(0, api.auditRows("SHIFT_CHECKED_OUT").size, "Ca đã tan từ trước, không tan lần nữa")
    }

    @Test
    fun `a shift fixed by the manager without opening cash needs it at handover time and then stores it`() {
        val shiftId = insertShift(cashier.id, -300, -60, "COMPLETED", checkInMin = -290, checkOutMin = -70)
        api.get("/api/v1/shifts/$shiftId/handover-preview", cashier.accessToken)
            .andExpect(jsonPath("$.data.openingCash").doesNotExist())
            .andExpect(jsonPath("$.data.expectedCash").doesNotExist())
        submitHandover(cashier.accessToken, shiftId, 400_000).isError(400, "VALIDATION_FAILED")

        val h = data(submitHandover(cashier.accessToken, shiftId, 400_000, openingCash = 400_000).andExpect(status().isCreated))
        assertEquals(400_000L, h["openingCash"].asLong())
        assertEquals(400_000L, (shiftRow(shiftId)["opening_cash"] as Number).toLong())
    }

    @Test
    fun `attendance cannot be changed by adjust after the handover was submitted`() {
        val shiftId = cashierShift()
        submitHandoverOk(cashier.accessToken, shiftId, 1_000_000)
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        val version = fx.count("SELECT version FROM staff_shifts WHERE id = $shiftId")
        api.post("/api/v1/shifts/$shiftId/adjust", manager.accessToken,
            mapOf("checkInAt" to now.minusHours(5).toString(), "reason" to "Sửa", "version" to version))
            .isError(409, "SHIFT_INVALID_STATE")
    }

    // ------------------------------------------------------------------------------------------ duyệt phiếu

    private fun handoverWithVariance(variance: Long = -5_000): Long {
        val shiftId = cashierShift()
        return submitHandoverOk(cashier.accessToken, shiftId, 1_000_000 + variance)["id"].asLong()
    }

    private fun version(handoverId: Long): Long = fx.count("SELECT version FROM shift_handovers WHERE id = $handoverId")

    @Test
    fun `only a MANAGER reviews - ADMIN is view only and the cashier cannot review`() {
        val id = handoverWithVariance()
        listOf(admin, staff, kitchen, cashier).forEach {
            review("approve", id, version(id), "ok", it.accessToken).isError(403, "PERMISSION_DENIED")
            review("flag", id, version(id), "lệch", it.accessToken).isError(403, "PERMISSION_DENIED")
        }
        assertEquals("PENDING_REVIEW", handoverRow(id)["status"])
    }

    @Test
    fun `flag and approve rules - notes, transitions, one approval after a flag, approved is final`() {
        val id = handoverWithVariance(-5_000)

        review("approve", id, version(id)).isError(400, "VALIDATION_FAILED")
        review("flag", id, version(id)).isError(400, "VALIDATION_FAILED")
        review("flag", id, 99, "Lệch").isError(409, "CONCURRENT_MODIFICATION")
        assertEquals("PENDING_REVIEW", handoverRow(id)["status"])

        stomp.clear()
        review("flag", id, version(id), "Thiếu 5k, chờ giải trình").andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("FLAGGED"))
            .andExpect(jsonPath("$.data.reviewedBy").value(manager.id))
            .andExpect(jsonPath("$.data.reviewNote").value("Thiếu 5k, chờ giải trình"))
        assertTrue(stomp.on("/topic/shifts").any { it["type"].asText() == "HANDOVER_CHANGED" && it["change"].asText() == "FLAGGED" })
        assertEquals("Thiếu 5k, chờ giải trình", api.auditRows("HANDOVER_FLAGGED").single()["reason"])
        review("flag", id, version(id), "Lần hai").isError(409, "INVALID_HANDOVER_TRANSITION")

        // Phiếu đang bị đánh dấu chỉ được duyệt một lần và phải có giải trình.
        review("approve", id, version(id)).isError(400, "VALIDATION_FAILED")
        review("approve", id, version(id), "Đã đối chiếu camera, thu ngân bù đủ", manager2.accessToken).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.status").value("APPROVED"))
            .andExpect(jsonPath("$.data.reviewedBy").value(manager2.id))
        assertEquals(1, api.auditRows("HANDOVER_APPROVED").size)

        review("approve", id, version(id), "Lại").isError(409, "INVALID_HANDOVER_TRANSITION")
        review("flag", id, version(id), "Lại").isError(409, "INVALID_HANDOVER_TRANSITION")
    }

    @Test
    fun `a handover without variance is approved without a note`() {
        val id = handoverWithVariance(0)
        review("approve", id, version(id)).andExpect(status().isOk).andExpect(jsonPath("$.data.status").value("APPROVED"))
    }

    @Test
    fun `a manager cannot review the handover of their own shift`() {
        val managerShift = insertShift(manager.id, -120, 360, "CHECKED_IN", checkInMin = -110, openingCash = 0)
        val id = submitHandoverOk(manager.accessToken, managerShift, 0)["id"].asLong()
        review("approve", id, version(id), "Tự duyệt").isError(403, "HANDOVER_SELF_REVIEW_FORBIDDEN")
        review("flag", id, version(id), "Tự đánh dấu").isError(403, "HANDOVER_SELF_REVIEW_FORBIDDEN")
        review("approve", id, version(id), "Quản lý khác duyệt", manager2.accessToken).andExpect(status().isOk)
    }

    @Test
    fun `database guards - snapshot is immutable, approved is final, no hard delete`() {
        val id = handoverWithVariance(0)
        expectDbError(ErrorCode.SHIFT_HANDOVER_SNAPSHOT_IMMUTABLE) {
            jdbc.update("UPDATE shift_handovers SET closing_cash = closing_cash + 1 WHERE id = ?", id)
        }
        review("approve", id, version(id)).andExpect(status().isOk)
        expectDbError(ErrorCode.INVALID_HANDOVER_TRANSITION) {
            jdbc.update("UPDATE shift_handovers SET status = 'PENDING_REVIEW', reviewed_by = NULL, reviewed_at = NULL WHERE id = ?", id)
        }
        expectDbError(ErrorCode.HARD_DELETE_FORBIDDEN) { jdbc.update("DELETE FROM shift_handovers WHERE id = ?", id) }
        expectDbError(ErrorCode.HARD_DELETE_FORBIDDEN) { jdbc.update("DELETE FROM staff_shifts WHERE id = (SELECT staff_shift_id FROM shift_handovers WHERE id = ?)", id) }
    }

    // ------------------------------------------------------------------------------------------ danh sách

    @Test
    fun `list and detail for ADMIN and MANAGER with filters, closed to other roles`() {
        val first = handoverWithVariance(-5_000)
        val managerShift = insertShift(manager.id, -120, 360, "CHECKED_IN", checkInMin = -110, openingCash = 0)
        val second = submitHandoverOk(manager.accessToken, managerShift, 0)["id"].asLong()
        review("flag", first, version(first), "Thiếu").andExpect(status().isOk)

        val from = today().minusDays(1)
        val to = today().plusDays(1)
        val all = data(api.get("/api/v1/shift-handovers?from=$from&to=$to", admin.accessToken).andExpect(status().isOk))
        assertEquals(2, all["items"].size())
        assertEquals(2, all["totalElements"].asInt())
        assertEquals(second, all["items"][0]["id"].asLong(), "Mới nhất trước")
        assertNotNull(all["items"][0]["userFullName"].asText())

        assertEquals(listOf(first), data(api.get("/api/v1/shift-handovers?from=$from&to=$to&status=FLAGGED", manager.accessToken).andExpect(status().isOk))["items"].map { it["id"].asLong() })
        assertEquals(listOf(second), data(api.get("/api/v1/shift-handovers?from=$from&to=$to&userId=${manager.id}", manager.accessToken).andExpect(status().isOk))["items"].map { it["id"].asLong() })
        assertEquals(1, data(api.get("/api/v1/shift-handovers?from=$from&to=$to&size=1", manager.accessToken).andExpect(status().isOk))["items"].size())

        api.get("/api/v1/shift-handovers/$first", admin.accessToken).andExpect(status().isOk)
            .andExpect(jsonPath("$.data.id").value(first)).andExpect(jsonPath("$.data.status").value("FLAGGED"))
        api.get("/api/v1/shift-handovers/999999", manager.accessToken).isError(404, "RESOURCE_NOT_FOUND")
        api.get("/api/v1/shift-handovers?from=$from&to=${from.plusDays(60)}", manager.accessToken).isError(400, "VALIDATION_FAILED")

        listOf(staff, kitchen, cashier).forEach {
            api.get("/api/v1/shift-handovers?from=$from&to=$to", it.accessToken).isError(403, "PERMISSION_DENIED")
            api.get("/api/v1/shift-handovers/$first", it.accessToken).isError(403, "PERMISSION_DENIED")
        }
    }
}
