package com.qrorder.shift.service

import com.qrorder.auth.domain.Permission
import com.qrorder.auth.domain.User
import com.qrorder.auth.domain.UserRole
import com.qrorder.auth.repository.UserPermissionRepository
import com.qrorder.common.error.BusinessException
import com.qrorder.common.error.ErrorCode
import com.qrorder.common.error.RateLimitExceededException
import com.qrorder.shift.config.ShiftProperties
import com.qrorder.shift.domain.CheckInPolicy
import com.qrorder.shift.domain.ShiftCheckinCode
import com.qrorder.shift.domain.ShiftHandover
import com.qrorder.shift.domain.ShiftTemplate
import com.qrorder.shift.domain.ShiftTimes
import com.qrorder.shift.domain.StaffShift
import com.qrorder.shift.domain.StaffShiftStatus
import com.qrorder.shift.dto.HandoverSummary
import com.qrorder.shift.dto.ShiftHandoverResponse
import com.qrorder.shift.dto.ShiftTemplateResponse
import com.qrorder.shift.dto.StaffShiftResponse
import com.qrorder.shift.repository.ShiftHandoverRepository
import com.qrorder.shift.repository.ShiftStaffRepository
import com.qrorder.shift.repository.StaffShiftRepository
import com.qrorder.table.config.QrProperties
import com.qrorder.table.session.JoinRateLimiter
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Base64

/** Action audit_log của module chia ca & chốt ca. */
object ShiftAuditActions {
    const val SHIFT_TEMPLATE_CREATED = "SHIFT_TEMPLATE_CREATED"
    const val SHIFT_TEMPLATE_UPDATED = "SHIFT_TEMPLATE_UPDATED"
    const val SHIFT_TEMPLATE_ACTIVATED = "SHIFT_TEMPLATE_ACTIVATED"
    const val SHIFT_TEMPLATE_DEACTIVATED = "SHIFT_TEMPLATE_DEACTIVATED"
    const val SHIFT_CREATED = "SHIFT_CREATED"
    const val SHIFT_UPDATED = "SHIFT_UPDATED"
    const val SHIFT_CANCELLED = "SHIFT_CANCELLED"
    const val SHIFT_MARKED_ABSENT = "SHIFT_MARKED_ABSENT"
    const val SHIFT_CHECKED_IN = "SHIFT_CHECKED_IN"
    const val SHIFT_CHECKED_OUT = "SHIFT_CHECKED_OUT"
    const val SHIFT_AUTO_CHECKED_OUT = "SHIFT_AUTO_CHECKED_OUT"
    const val SHIFT_ADJUSTED = "SHIFT_ADJUSTED"
    const val HANDOVER_SUBMITTED = "HANDOVER_SUBMITTED"
    const val HANDOVER_APPROVED = "HANDOVER_APPROVED"
    const val HANDOVER_FLAGGED = "HANDOVER_FLAGGED"
}

/** audit_log.entity_type của module chia ca (tên bảng, chữ thường). */
object ShiftAuditEntityTypes {
    const val SHIFT_TEMPLATES = "shift_templates"
    const val STAFF_SHIFTS = "staff_shifts"
    const val SHIFT_HANDOVERS = "shift_handovers"
}

internal object ShiftGuards {
    /** Optimistic lock theo version client gửi (NFR-05); @Version của entity là hàng rào cuối khi ghi đồng thời. */
    fun requireVersion(requested: Long?, current: Long) {
        if (requested != current) throw BusinessException(ErrorCode.CONCURRENT_MODIFICATION)
    }

    fun optionalText(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }

    /** Trạng thái còn hiệu lực với ràng buộc không chồng giờ (ex_staff_shifts_no_overlap). */
    val OVERLAP_STATUSES: Set<StaffShiftStatus> =
        setOf(StaffShiftStatus.SCHEDULED, StaffShiftStatus.CHECKED_IN, StaffShiftStatus.COMPLETED)

    /** Role được xếp ca: ADMIN không trực ca. */
    val ASSIGNABLE_ROLES: Set<UserRole> = setOf(UserRole.STAFF, UserRole.KITCHEN, UserRole.MANAGER)

    val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
}

/**
 * Thu ngân = người có PAYMENT_PROCESS hiệu lực (Q7): MANAGER mặc định có đủ quyền nghiệp vụ, STAFF cần được cấp,
 * KITCHEN/ADMIN chỉ khi có cấp quyền tường minh. Không phụ thuộc duty_role (chỉ để hiển thị).
 */
@Component
class ShiftCashierPolicy(private val userPermissionRepository: UserPermissionRepository) {
    fun isCashier(userId: Long, role: UserRole): Boolean =
        role == UserRole.MANAGER ||
            userPermissionRepository.existsByUserIdAndPermissionAndRevokedAtIsNull(userId, Permission.PAYMENT_PROCESS)
}

/**
 * Mã chấm công động tại quầy (TOTP 30 giây, khóa suy ra từ QR_TOKEN_SECRET - không thêm secret mới).
 * Thiếu QR_TOKEN_SECRET: trả 503 QR_NOT_CONFIGURED khi cần sinh/kiểm tra mã. Mọi lần nhập mã đều bị đếm
 * (app.shift.checkin-max-attempts-per-window trong checkin-attempt-window-seconds) để chặn dò mã 6 số.
 */
@Component
class ShiftCheckinCodeService(
    qrProperties: QrProperties,
    private val properties: ShiftProperties,
    private val rateLimiter: JoinRateLimiter,
    private val clock: Clock,
) {
    private val totp: ShiftCheckinCode? = qrProperties.tokenSecret.trim().takeIf { it.isNotEmpty() }?.let { raw ->
        val bytes = try {
            Base64.getDecoder().decode(raw)
        } catch (ex: IllegalArgumentException) {
            throw IllegalStateException("QR_TOKEN_SECRET phải là chuỗi Base64 hợp lệ", ex)
        }
        ShiftCheckinCode(bytes)
    }

    /** Mã đang hiệu lực (cho màn hình quầy của Admin/Manager). */
    fun current(): ShiftCheckinCode.Current =
        (totp ?: throw BusinessException(ErrorCode.QR_NOT_CONFIGURED)).current(clock.instant())

    /** Chuỗi đưa vào QR để app nhân viên quét. */
    fun payloadOf(code: String): String = ShiftCheckinCode.QR_PAYLOAD_PREFIX + code

    /** Kiểm tra mã nhân viên gửi (6 số hoặc nguyên chuỗi quét từ QR); sai/thiếu/hết hạn: INVALID_SHIFT_CHECKIN_CODE. */
    fun verifyOrThrow(userId: Long, submitted: String?) {
        val engine = totp ?: throw BusinessException(ErrorCode.QR_NOT_CONFIGURED)
        val decision = rateLimiter.tryAcquire(
            "shift-checkin:$userId", properties.checkinMaxAttemptsPerWindow, Duration.ofSeconds(properties.checkinAttemptWindowSeconds),
        )
        if (!decision.allowed) throw RateLimitExceededException(decision.retryAfterSeconds)
        val candidate = submitted?.trim()?.removePrefix(ShiftCheckinCode.QR_PAYLOAD_PREFIX)?.trim()
        if (candidate.isNullOrEmpty() || !engine.verify(candidate, clock.instant())) {
            throw BusinessException(ErrorCode.INVALID_SHIFT_CHECKIN_CODE)
        }
    }
}

/** Dựng phản hồi (tải tên nhân viên và phiếu chốt ca theo lô, không N+1). */
@Component
class ShiftViewMapper(
    private val staffRepository: ShiftStaffRepository,
    private val handoverRepository: ShiftHandoverRepository,
    private val shiftRepository: StaffShiftRepository,
    private val properties: ShiftProperties,
) {
    fun template(t: ShiftTemplate) = ShiftTemplateResponse(
        id = requireNotNull(t.id), name = t.name, startTime = t.startTime.format(ShiftGuards.TIME_FORMAT),
        endTime = t.endTime.format(ShiftGuards.TIME_FORMAT), overnight = ShiftTimes.isOvernight(t.startTime, t.endTime),
        active = t.active, createdAt = t.createdAt, updatedAt = t.updatedAt, version = t.version,
    )

    fun shifts(shifts: List<StaffShift>): List<StaffShiftResponse> {
        if (shifts.isEmpty()) return emptyList()
        val users = staffRepository.findAllByIdIn(shifts.map { it.userId }.toSet()).associateBy { it.id }
        val handovers = handoverRepository.findAllByStaffShiftIdIn(shifts.map { requireNotNull(it.id) }).associateBy { it.staffShiftId }
        return shifts.map { shift(it, users[it.userId], handovers[it.id]) }
    }

    fun shift(s: StaffShift): StaffShiftResponse = shifts(listOf(s)).single()

    private fun shift(s: StaffShift, user: User?, handover: ShiftHandover?) = StaffShiftResponse(
        id = requireNotNull(s.id), userId = s.userId, userFullName = user?.fullName, userRole = user?.role, workDate = s.workDate,
        templateId = s.templateId, shiftName = s.shiftName, startTime = s.startTime.format(ShiftGuards.TIME_FORMAT),
        endTime = s.endTime.format(ShiftGuards.TIME_FORMAT), overnight = ShiftTimes.isOvernight(s.startTime, s.endTime),
        startAt = s.startAt, endAt = s.endAt, dutyRole = s.dutyRole, note = s.note, status = s.status, checkInAt = s.checkInAt,
        checkOutAt = s.checkOutAt, lateMinutes = s.checkInAt?.let { CheckInPolicy.lateMinutes(it.toInstant(), s.startAt.toInstant()) },
        openingCash = s.openingCash, autoCheckedOut = s.autoCheckedOut, cancelReason = s.cancelReason, cancelledAt = s.cancelledAt,
        handover = handover?.let {
            HandoverSummary(requireNotNull(it.id), it.status, it.closingCash, it.variance, it.submittedAt)
        },
        version = s.version,
    )

    fun handovers(handovers: List<ShiftHandover>): List<ShiftHandoverResponse> {
        if (handovers.isEmpty()) return emptyList()
        val shifts = handoverShiftMap(handovers)
        val userIds = handovers.map { it.userId } + handovers.mapNotNull { it.reviewedBy }
        val users = staffRepository.findAllByIdIn(userIds.toSet()).associateBy { it.id }
        return handovers.map { h ->
            val shift = shifts[h.staffShiftId]
            ShiftHandoverResponse(
                id = requireNotNull(h.id), staffShiftId = h.staffShiftId, userId = h.userId, userFullName = users[h.userId]?.fullName,
                shiftName = shift?.shiftName, workDate = shift?.workDate, windowFrom = h.windowFrom, windowTo = h.windowTo,
                openingCash = h.openingCash, cashSales = h.cashSales, transferSales = h.transferSales, cardSales = h.cardSales,
                otherSales = h.otherSales, totalSales = h.totalSales, cashRefunds = h.cashRefunds, paymentCount = h.paymentCount,
                expectedCash = h.expectedCash, closingCash = h.closingCash, variance = h.variance,
                exceedsTolerance = kotlin.math.abs(h.variance) > properties.handoverVarianceTolerance, note = h.note,
                status = h.status, submittedAt = h.submittedAt, reviewedBy = h.reviewedBy,
                reviewedByName = h.reviewedBy?.let { users[it]?.fullName }, reviewedAt = h.reviewedAt, reviewNote = h.reviewNote,
                version = h.version,
            )
        }
    }

    fun handover(h: ShiftHandover): ShiftHandoverResponse = handovers(listOf(h)).single()

    private fun handoverShiftMap(handovers: List<ShiftHandover>): Map<Long, StaffShift> =
        shiftRepository.findAllById(handovers.map { it.staffShiftId }.toSet()).associateBy { requireNotNull(it.id) }
}
