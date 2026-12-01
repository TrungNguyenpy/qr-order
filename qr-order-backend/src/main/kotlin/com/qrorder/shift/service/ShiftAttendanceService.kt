package com.qrorder.shift.service

import com.qrorder.auth.domain.UserRole
import com.qrorder.common.api.ErrorDetail
import com.qrorder.common.audit.AuditActor
import com.qrorder.common.audit.AuditEvent
import com.qrorder.common.audit.AuditService
import com.qrorder.common.config.BusinessTime
import com.qrorder.common.error.BusinessException
import com.qrorder.common.error.ErrorCode
import com.qrorder.common.error.ResourceNotFoundException
import com.qrorder.common.settings.RestaurantSettingsService
import com.qrorder.common.time.DbClock
import com.qrorder.shift.config.ShiftProperties
import com.qrorder.shift.domain.CheckInDecision
import com.qrorder.shift.domain.CheckInPolicy
import com.qrorder.shift.domain.StaffShift
import com.qrorder.shift.domain.StaffShiftStatus
import com.qrorder.shift.dto.CheckInRequest
import com.qrorder.shift.dto.MyShiftsResponse
import com.qrorder.shift.dto.ShiftCheckinQrResponse
import com.qrorder.shift.dto.StaffShiftResponse
import com.qrorder.shift.event.ShiftChangeKind
import com.qrorder.shift.event.ShiftChangedEvent
import com.qrorder.shift.repository.ShiftHandoverRepository
import com.qrorder.shift.repository.ShiftStaffRepository
import com.qrorder.shift.repository.StaffShiftRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

/**
 * Vào ca / Tan ca của chính nhân viên (Q2, Q6, Q7) và mã QR chấm công tại quầy.
 *
 * - Vào ca: từ `check-in-early-minutes` trước giờ bắt đầu tới hết giờ kết thúc ca (muộn vẫn được, tính số phút muộn).
 *   Thu ngân (PAYMENT_PROCESS hiệu lực) bắt buộc nhập tiền đầu ca. Khi `require_shift_checkin_qr` bật phải có mã động đúng.
 * - Tan ca: thu ngân phải nộp phiếu chốt ca (tan ca xảy ra nguyên tử trong lúc nộp), người khác tan ca ở đây.
 * Người không phải chủ ca nhận 404 (không lộ sự tồn tại của ca người khác).
 */
@Service
class ShiftAttendanceService(
    private val shiftRepository: StaffShiftRepository,
    private val handoverRepository: ShiftHandoverRepository,
    private val staffRepository: ShiftStaffRepository,
    private val settingsService: RestaurantSettingsService,
    private val cashierPolicy: ShiftCashierPolicy,
    private val checkinCodeService: ShiftCheckinCodeService,
    private val mapper: ShiftViewMapper,
    private val auditService: AuditService,
    private val dbClock: DbClock,
    private val properties: ShiftProperties,
    private val events: ApplicationEventPublisher,
) {
    /** Ca của tôi trong khoảng ngày (mặc định từ hôm qua tới 7 ngày tới, theo ngày nghiệp vụ). */
    @Transactional(readOnly = true)
    fun myShifts(userId: Long, role: UserRole, from: LocalDate?, to: LocalDate?): MyShiftsResponse {
        val now = dbClock.now()
        val today = now.atZoneSameInstant(BusinessTime.ZONE).toLocalDate()
        val start = from ?: today.minusDays(1)
        val end = to ?: today.plusDays(7)
        if (end.isBefore(start)) throw BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("to", "Ngày kết thúc phải sau ngày bắt đầu")))
        if (java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1 > properties.maxRangeDays) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("to", "Khoảng ngày tối đa ${properties.maxRangeDays} ngày")))
        }
        val shifts = shiftRepository.findAllByUserIdAndWorkDateBetweenOrderByWorkDateAscStartAtAscIdAsc(userId, start, end)
        return MyShiftsResponse(
            shifts = mapper.shifts(shifts),
            cashier = cashierPolicy.isCashier(userId, role),
            suggestedOpeningCash = handoverRepository.findFirstByOrderBySubmittedAtDescIdDesc()?.closingCash,
            requireCheckinCode = settingsService.current().requireShiftCheckinQr,
            serverTime = now,
        )
    }

    /** Mã chấm công hiện tại cho màn hình quầy (Admin/Manager). */
    @Transactional(readOnly = true)
    fun checkinQr(): ShiftCheckinQrResponse {
        val current = checkinCodeService.current()
        return ShiftCheckinQrResponse(
            code = current.code, qrPayload = checkinCodeService.payloadOf(current.code),
            validUntil = current.validUntil.atOffset(java.time.ZoneOffset.UTC), remainingSeconds = current.remainingSeconds,
            stepSeconds = 30, required = settingsService.current().requireShiftCheckinQr,
        )
    }

    @Transactional
    fun checkIn(userId: Long, role: UserRole, shiftId: Long, request: CheckInRequest): StaffShiftResponse {
        val shift = lockOwned(userId, shiftId)
        if (shift.status != StaffShiftStatus.SCHEDULED) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Ca này không ở trạng thái chờ vào ca")
        val now = dbClock.now()
        when (CheckInPolicy.evaluate(now.toInstant(), shift.startAt.toInstant(), shift.endAt.toInstant(), properties.checkInEarlyMinutes)) {
            CheckInDecision.TOO_EARLY -> throw BusinessException(
                ErrorCode.SHIFT_CHECK_IN_TOO_EARLY,
                "Chỉ được vào ca sớm tối đa ${properties.checkInEarlyMinutes} phút trước giờ bắt đầu",
            )
            CheckInDecision.ENDED -> throw BusinessException(ErrorCode.SHIFT_ALREADY_ENDED, "Ca đã kết thúc, liên hệ quản lý để chỉnh chấm công")
            CheckInDecision.OK -> Unit
        }
        if (shiftRepository.existsByUserIdAndStatus(userId, StaffShiftStatus.CHECKED_IN)) {
            throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Bạn còn một ca chưa tan, hãy tan ca trước khi vào ca mới")
        }
        val cashier = cashierPolicy.isCashier(userId, role)
        val openingCash = if (cashier) {
            request.openingCash ?: throw BusinessException(
                ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail("openingCash", "Thu ngân phải nhập tiền mặt đầu ca")),
            )
        } else {
            null
        }
        // Kiểm tra mã sau cùng: lỗi trạng thái/giờ không tiêu hao lượt thử mã.
        if (settingsService.current().requireShiftCheckinQr) checkinCodeService.verifyOrThrow(userId, request.checkinCode)

        val before = snapshot(shift)
        shift.status = StaffShiftStatus.CHECKED_IN
        shift.checkInAt = now
        shift.openingCash = openingCash
        val saved = shiftRepository.saveAndFlush(shift)
        audit(userId, ShiftAuditActions.SHIFT_CHECKED_IN, saved, before)
        events.publishEvent(ShiftChangedEvent(ShiftChangeKind.CHECKED_IN, requireNotNull(saved.id), saved.userId, saved.status))
        return mapper.shift(saved)
    }

    /** Tan ca cho nhân viên không phải thu ngân. Thu ngân phải nộp phiếu chốt ca (HANDOVER_REQUIRED). */
    @Transactional
    fun checkOut(userId: Long, role: UserRole, shiftId: Long): StaffShiftResponse {
        val shift = lockOwned(userId, shiftId)
        if (shift.status != StaffShiftStatus.CHECKED_IN) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Ca này chưa vào ca hoặc đã tan ca")
        if (cashierPolicy.isCashier(userId, role)) throw BusinessException(ErrorCode.HANDOVER_REQUIRED)
        val before = snapshot(shift)
        shift.status = StaffShiftStatus.COMPLETED
        shift.checkOutAt = dbClock.now()
        val saved = shiftRepository.saveAndFlush(shift)
        audit(userId, ShiftAuditActions.SHIFT_CHECKED_OUT, saved, before)
        events.publishEvent(ShiftChangedEvent(ShiftChangeKind.CHECKED_OUT, requireNotNull(saved.id), saved.userId, saved.status))
        return mapper.shift(saved)
    }

    private fun lockOwned(userId: Long, shiftId: Long): StaffShift {
        val shift = shiftRepository.findByIdForUpdate(shiftId)
        if (shift == null || shift.userId != userId) throw ResourceNotFoundException("ca làm việc", shiftId)
        return shift
    }

    private fun snapshot(s: StaffShift): Map<String, Any?> = mapOf(
        "status" to s.status, "checkInAt" to s.checkInAt, "checkOutAt" to s.checkOutAt, "openingCash" to s.openingCash,
    )

    private fun audit(userId: Long, action: String, shift: StaffShift, before: Map<String, Any?>) {
        val after = snapshot(shift) + mapOf(
            "lateMinutes" to shift.checkInAt?.let { CheckInPolicy.lateMinutes(it.toInstant(), shift.startAt.toInstant()) },
        )
        auditService.record(
            AuditActor.User(userId),
            AuditEvent(action, ShiftAuditEntityTypes.STAFF_SHIFTS, shift.id, oldValue = before, newValue = after),
        )
    }
}
