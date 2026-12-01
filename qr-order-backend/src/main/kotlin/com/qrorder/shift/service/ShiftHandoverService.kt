package com.qrorder.shift.service

import com.qrorder.auth.domain.UserRole
import com.qrorder.billing.domain.PaymentMethod
import com.qrorder.billing.domain.TransactionStatus
import com.qrorder.common.api.ErrorDetail
import com.qrorder.common.api.PageResponse
import com.qrorder.common.audit.AuditActor
import com.qrorder.common.audit.AuditEvent
import com.qrorder.common.audit.AuditService
import com.qrorder.common.config.BusinessTime
import com.qrorder.common.error.BusinessException
import com.qrorder.common.error.ErrorCode
import com.qrorder.common.error.ResourceNotFoundException
import com.qrorder.common.time.DbClock
import com.qrorder.shift.config.ShiftProperties
import com.qrorder.shift.domain.HandoverStatus
import com.qrorder.shift.domain.ShiftHandover
import com.qrorder.shift.domain.StaffShift
import com.qrorder.shift.domain.StaffShiftStatus
import com.qrorder.shift.dto.HandoverPreviewResponse
import com.qrorder.shift.dto.ReviewHandoverRequest
import com.qrorder.shift.dto.ShiftHandoverResponse
import com.qrorder.shift.dto.SubmitHandoverRequest
import com.qrorder.shift.event.HandoverChangeKind
import com.qrorder.shift.event.HandoverChangedEvent
import com.qrorder.shift.event.ShiftChangeKind
import com.qrorder.shift.event.ShiftChangedEvent
import com.qrorder.shift.repository.ShiftHandoverRepository
import com.qrorder.shift.repository.ShiftHandoverSpecifications
import com.qrorder.shift.repository.ShiftRevenueRepository
import com.qrorder.shift.repository.StaffShiftRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/** Số liệu hệ thống của một ca (Q5). */
private data class Figures(
    val cash: Long, val transfer: Long, val card: Long, val other: Long, val count: Long, val cashRefunds: Long, val pending: Long,
)

/**
 * Chốt ca thu ngân (Q5-Q7, Q11).
 *
 * Doanh thu ca = giao dịch `payment_transaction` SUCCESS do chính thu ngân xác nhận (`confirmed_by`) trong
 * [vào ca, lúc nộp phiếu], chia theo phương thức; trừ hoàn tiền mặt SUCCESS do cùng người xác nhận trong cùng khoảng.
 * `expected_cash = opening_cash + cash_sales - cash_refunds`; `variance = closing_cash - expected_cash` (dương là thừa).
 * Còn giao dịch PENDING do người này tạo thì chặn nộp. Nộp phiếu cho ca đang CHECKED_IN thực hiện luôn Tan ca (nguyên tử).
 * Số liệu trong phiếu là ảnh chụp bất biến (trigger V5); chỉ trạng thái duyệt đổi được.
 */
@Service
class ShiftHandoverService(
    private val shiftRepository: StaffShiftRepository,
    private val handoverRepository: ShiftHandoverRepository,
    private val revenueRepository: ShiftRevenueRepository,
    private val cashierPolicy: ShiftCashierPolicy,
    private val mapper: ShiftViewMapper,
    private val auditService: AuditService,
    private val dbClock: DbClock,
    private val properties: ShiftProperties,
    private val events: ApplicationEventPublisher,
) {
    // ------------------------------------------------------------------------------------------ thu ngân

    @Transactional(readOnly = true)
    fun preview(userId: Long, role: UserRole, shiftId: Long): HandoverPreviewResponse {
        val shift = shiftRepository.findById(shiftId).orElse(null)
        if (shift == null || shift.userId != userId) throw ResourceNotFoundException("ca làm việc", shiftId)
        requireCashier(userId, role)

        handoverRepository.findByStaffShiftId(shiftId)?.let { h ->
            return HandoverPreviewResponse(
                staffShiftId = shiftId, windowFrom = h.windowFrom, windowTo = h.windowTo, openingCash = h.openingCash,
                cashSales = h.cashSales, transferSales = h.transferSales, cardSales = h.cardSales, otherSales = h.otherSales,
                totalSales = h.totalSales, cashRefunds = h.cashRefunds, paymentCount = h.paymentCount.toLong(),
                expectedCash = h.expectedCash, pendingTransactions = 0, canSubmit = false, alreadySubmitted = true,
            )
        }
        requireEligible(shift)
        val now = dbClock.now()
        val from = requireNotNull(shift.checkInAt)
        val to = shift.checkOutAt ?: now
        val f = figures(userId, from, to)
        val opening = shift.openingCash
        return HandoverPreviewResponse(
            staffShiftId = shiftId, windowFrom = from, windowTo = to, openingCash = opening,
            cashSales = f.cash, transferSales = f.transfer, cardSales = f.card, otherSales = f.other,
            totalSales = f.cash + f.transfer + f.card + f.other, cashRefunds = f.cashRefunds, paymentCount = f.count,
            expectedCash = opening?.let { it + f.cash - f.cashRefunds }, pendingTransactions = f.pending,
            canSubmit = f.pending == 0L, alreadySubmitted = false,
        )
    }

    @Transactional
    fun submit(userId: Long, role: UserRole, shiftId: Long, request: SubmitHandoverRequest): ShiftHandoverResponse {
        val requestId = requireNotNull(request.requestId)
        val closing = requireNotNull(request.closingCash)
        val shift = shiftRepository.findByIdForUpdate(shiftId)
        if (shift == null || shift.userId != userId) throw ResourceNotFoundException("ca làm việc", shiftId)
        requireCashier(userId, role)

        // Idempotent: gửi lại cùng requestId (sau khi đã khóa ca) trả đúng phiếu cũ thay vì báo trùng.
        handoverRepository.findByRequestId(requestId)?.let {
            if (it.staffShiftId == shiftId && it.userId == userId) return mapper.handover(it)
            throw BusinessException(ErrorCode.DUPLICATE_REQUEST_ID)
        }
        if (handoverRepository.findByStaffShiftId(shiftId) != null) throw BusinessException(ErrorCode.HANDOVER_ALREADY_SUBMITTED)
        requireEligible(shift)

        val now = dbClock.now()
        val from = requireNotNull(shift.checkInAt)
        val to = (shift.checkOutAt ?: now).let { if (it.isBefore(from)) from else it }
        val f = figures(userId, from, to)
        if (f.pending > 0) throw BusinessException(ErrorCode.HANDOVER_HAS_PENDING_PAYMENT)

        val opening = shift.openingCash ?: request.openingCash ?: throw BusinessException(
            ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("openingCash", "Ca chưa có tiền đầu ca, cần nhập tiền đầu ca")),
        )
        val expected = opening + f.cash - f.cashRefunds
        val handover = handoverRepository.saveAndFlush(
            ShiftHandover(
                staffShiftId = shiftId, userId = userId, requestId = requestId, windowFrom = from, windowTo = to, openingCash = opening,
                cashSales = f.cash, transferSales = f.transfer, cardSales = f.card, otherSales = f.other, cashRefunds = f.cashRefunds,
                paymentCount = f.count.toInt(), expectedCash = expected, closingCash = closing, variance = closing - expected,
                note = ShiftGuards.optionalText(request.note),
            ),
        )

        val shiftBefore = mapOf("status" to shift.status, "checkOutAt" to shift.checkOutAt, "openingCash" to shift.openingCash)
        val checkedOut = shift.status == StaffShiftStatus.CHECKED_IN
        if (checkedOut) {
            shift.status = StaffShiftStatus.COMPLETED
            shift.checkOutAt = now
        }
        shift.openingCash = opening
        val savedShift = shiftRepository.saveAndFlush(shift)

        auditService.record(
            AuditActor.User(userId),
            AuditEvent(ShiftAuditActions.HANDOVER_SUBMITTED, ShiftAuditEntityTypes.SHIFT_HANDOVERS, handover.id, newValue = snapshot(handover)),
        )
        if (checkedOut) {
            auditService.record(
                AuditActor.User(userId),
                AuditEvent(
                    ShiftAuditActions.SHIFT_CHECKED_OUT, ShiftAuditEntityTypes.STAFF_SHIFTS, shiftId, oldValue = shiftBefore,
                    newValue = mapOf("status" to savedShift.status, "checkOutAt" to savedShift.checkOutAt, "openingCash" to savedShift.openingCash),
                ),
            )
            events.publishEvent(ShiftChangedEvent(ShiftChangeKind.CHECKED_OUT, shiftId, userId, savedShift.status))
        }
        events.publishEvent(HandoverChangedEvent(HandoverChangeKind.SUBMITTED, requireNotNull(handover.id), shiftId, userId, handover.status))
        return mapper.handover(handover)
    }

    // ------------------------------------------------------------------------------------------ duyệt (MANAGER)

    @Transactional
    fun approve(reviewerId: Long, id: Long, request: ReviewHandoverRequest): ShiftHandoverResponse = review(reviewerId, id, request, approve = true)

    @Transactional
    fun flag(reviewerId: Long, id: Long, request: ReviewHandoverRequest): ShiftHandoverResponse = review(reviewerId, id, request, approve = false)

    private fun review(reviewerId: Long, id: Long, request: ReviewHandoverRequest, approve: Boolean): ShiftHandoverResponse {
        val handover = handoverRepository.findByIdForUpdate(id) ?: throw ResourceNotFoundException("phiếu chốt ca", id)
        ShiftGuards.requireVersion(request.version, handover.version)
        if (handover.userId == reviewerId) throw BusinessException(ErrorCode.HANDOVER_SELF_REVIEW_FORBIDDEN)

        val note = ShiftGuards.optionalText(request.note)
        val target: HandoverStatus
        if (approve) {
            // APPROVED là trạng thái cuối; FLAGGED -> APPROVED được đúng một lần kèm giải trình (Q11).
            if (handover.status == HandoverStatus.APPROVED) throw BusinessException(ErrorCode.INVALID_HANDOVER_TRANSITION)
            if (note == null && (handover.variance != 0L || handover.status == HandoverStatus.FLAGGED)) {
                throw BusinessException(
                    ErrorCode.VALIDATION_FAILED,
                    details = listOf(ErrorDetail("note", "Cần ghi chú khi duyệt phiếu có chênh lệch hoặc phiếu đang bị đánh dấu")),
                )
            }
            target = HandoverStatus.APPROVED
        } else {
            if (handover.status != HandoverStatus.PENDING_REVIEW) throw BusinessException(ErrorCode.INVALID_HANDOVER_TRANSITION)
            if (note == null) {
                throw BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("note", "Cần ghi chú khi đánh dấu chênh lệch")))
            }
            target = HandoverStatus.FLAGGED
        }

        val before = mapOf("status" to handover.status, "reviewedBy" to handover.reviewedBy, "reviewNote" to handover.reviewNote)
        handover.status = target
        handover.reviewedBy = reviewerId
        handover.reviewedAt = dbClock.now()
        handover.reviewNote = note
        val saved = handoverRepository.saveAndFlush(handover)
        auditService.record(
            AuditActor.User(reviewerId),
            AuditEvent(
                if (approve) ShiftAuditActions.HANDOVER_APPROVED else ShiftAuditActions.HANDOVER_FLAGGED,
                ShiftAuditEntityTypes.SHIFT_HANDOVERS, id, oldValue = before,
                newValue = mapOf("status" to saved.status, "reviewedBy" to reviewerId, "variance" to saved.variance), reason = note,
            ),
        )
        events.publishEvent(
            HandoverChangedEvent(
                if (approve) HandoverChangeKind.APPROVED else HandoverChangeKind.FLAGGED, id, saved.staffShiftId, saved.userId, saved.status,
            ),
        )
        return mapper.handover(saved)
    }

    // ------------------------------------------------------------------------------------------ đọc (ADMIN, MANAGER)

    @Transactional(readOnly = true)
    fun list(from: LocalDate, to: LocalDate, status: HandoverStatus?, userId: Long?, pageable: Pageable): PageResponse<ShiftHandoverResponse> {
        if (to.isBefore(from)) throw BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("to", "Ngày kết thúc phải sau ngày bắt đầu")))
        if (ChronoUnit.DAYS.between(from, to) + 1 > properties.maxRangeDays) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("to", "Khoảng ngày tối đa ${properties.maxRangeDays} ngày")))
        }
        val spec = ShiftHandoverSpecifications.of(
            from.atStartOfDay(BusinessTime.ZONE).toOffsetDateTime(), to.plusDays(1).atStartOfDay(BusinessTime.ZONE).toOffsetDateTime(), status, userId,
        )
        val page = handoverRepository.findAll(spec, pageable)
        val items = mapper.handovers(page.content)
        return PageResponse(items, page.number, page.size, page.totalElements, page.totalPages)
    }

    @Transactional(readOnly = true)
    fun get(id: Long): ShiftHandoverResponse =
        mapper.handover(handoverRepository.findById(id).orElseThrow { ResourceNotFoundException("phiếu chốt ca", id) })

    // ------------------------------------------------------------------------------------------ nội bộ

    private fun requireCashier(userId: Long, role: UserRole) {
        if (!cashierPolicy.isCashier(userId, role)) throw BusinessException(ErrorCode.HANDOVER_NOT_ALLOWED)
    }

    /** Chốt được ca đang làm, hoặc ca đã tan (Manager chỉnh hộ / tự đóng) nhưng chưa có phiếu. */
    private fun requireEligible(shift: StaffShift) {
        if (shift.status != StaffShiftStatus.CHECKED_IN && shift.status != StaffShiftStatus.COMPLETED) {
            throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Chỉ chốt được ca đã vào ca")
        }
    }

    private fun figures(userId: Long, from: OffsetDateTime, to: OffsetDateTime): Figures {
        val totals = revenueRepository.paymentTotalsByMethod(userId, from, to, TransactionStatus.SUCCESS).associateBy { it.method }
        return Figures(
            cash = totals[PaymentMethod.CASH]?.total ?: 0L,
            transfer = totals[PaymentMethod.BANK_TRANSFER]?.total ?: 0L,
            card = totals[PaymentMethod.CARD_POS]?.total ?: 0L,
            other = totals[PaymentMethod.OTHER]?.total ?: 0L,
            count = totals.values.sumOf { it.cnt },
            cashRefunds = revenueRepository.refundTotal(userId, from, to, TransactionStatus.SUCCESS, PaymentMethod.CASH),
            pending = revenueRepository.countPaymentsByCreatorAndStatus(userId, TransactionStatus.PENDING) +
                revenueRepository.countRefundsByCreatorAndStatus(userId, TransactionStatus.PENDING),
        )
    }

    private fun snapshot(h: ShiftHandover): Map<String, Any?> = mapOf(
        "staffShiftId" to h.staffShiftId, "userId" to h.userId, "windowFrom" to h.windowFrom, "windowTo" to h.windowTo,
        "openingCash" to h.openingCash, "cashSales" to h.cashSales, "transferSales" to h.transferSales, "cardSales" to h.cardSales,
        "otherSales" to h.otherSales, "cashRefunds" to h.cashRefunds, "paymentCount" to h.paymentCount,
        "expectedCash" to h.expectedCash, "closingCash" to h.closingCash, "variance" to h.variance,
    )
}
