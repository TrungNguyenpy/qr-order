package com.qrorder.shift.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.Generated
import org.hibernate.annotations.UpdateTimestamp
import org.hibernate.generator.EventType
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.util.UUID

/** Mẫu ca làm việc (shift_templates). Tắt bằng [active], không xóa cứng (BR-A03). end <= start là ca qua đêm. */
@Entity
@Table(name = "shift_templates")
class ShiftTemplate(
    @Column(name = "name", nullable = false, length = 100)
    var name: String,

    @Column(name = "start_time", nullable = false)
    var startTime: LocalTime,

    @Column(name = "end_time", nullable = false)
    var endTime: LocalTime,

    @Column(name = "created_by", nullable = false, updatable = false)
    var createdBy: Long,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    var id: Long? = null
        protected set

    @Column(name = "is_active", nullable = false)
    var active: Boolean = true

    @Generated(event = [EventType.INSERT])
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false, columnDefinition = "timestamptz")
    var createdAt: OffsetDateTime? = null
        protected set

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamptz")
    var updatedAt: OffsetDateTime? = null
        protected set

    @Version
    @Column(name = "version", nullable = false)
    var version: Long = 0
        protected set
}

/**
 * Ca phân công cho một nhân viên (staff_shifts). [shiftName], [startTime], [endTime] là ảnh chụp lúc xếp ca;
 * [startAt]/[endAt] là mốc tuyệt đối đã quy đổi theo Asia/Ho_Chi_Minh. Hủy bằng trạng thái CANCELLED, không xóa cứng.
 */
@Entity
@Table(name = "staff_shifts")
class StaffShift(
    @Column(name = "user_id", nullable = false)
    var userId: Long,

    @Column(name = "work_date", nullable = false)
    var workDate: LocalDate,

    @Column(name = "shift_name", nullable = false, length = 100)
    var shiftName: String,

    @Column(name = "start_time", nullable = false)
    var startTime: LocalTime,

    @Column(name = "end_time", nullable = false)
    var endTime: LocalTime,

    @Column(name = "start_at", nullable = false, columnDefinition = "timestamptz")
    var startAt: OffsetDateTime,

    @Column(name = "end_at", nullable = false, columnDefinition = "timestamptz")
    var endAt: OffsetDateTime,

    @Column(name = "created_by", nullable = false, updatable = false)
    var createdBy: Long,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    var id: Long? = null
        protected set

    @Column(name = "template_id")
    var templateId: Long? = null

    @Enumerated(EnumType.STRING)
    @Column(name = "duty_role", length = 16)
    var dutyRole: DutyRole? = null

    @Column(name = "note", columnDefinition = "text")
    var note: String? = null

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    var status: StaffShiftStatus = StaffShiftStatus.SCHEDULED

    @Column(name = "check_in_at", columnDefinition = "timestamptz")
    var checkInAt: OffsetDateTime? = null

    @Column(name = "check_out_at", columnDefinition = "timestamptz")
    var checkOutAt: OffsetDateTime? = null

    /** Tiền mặt đầu ca do thu ngân nhập lúc Vào ca. */
    @Column(name = "opening_cash")
    var openingCash: Long? = null

    @Column(name = "auto_checked_out", nullable = false)
    var autoCheckedOut: Boolean = false

    @Column(name = "cancel_reason", columnDefinition = "text")
    var cancelReason: String? = null

    @Column(name = "cancelled_by")
    var cancelledBy: Long? = null

    @Column(name = "cancelled_at", columnDefinition = "timestamptz")
    var cancelledAt: OffsetDateTime? = null

    @Generated(event = [EventType.INSERT])
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false, columnDefinition = "timestamptz")
    var createdAt: OffsetDateTime? = null
        protected set

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "timestamptz")
    var updatedAt: OffsetDateTime? = null
        protected set

    @Version
    @Column(name = "version", nullable = false)
    var version: Long = 0
        protected set
}

/**
 * Phiếu chốt ca thu ngân (shift_handovers). Số liệu là ảnh chụp bất biến tại lúc nộp (trigger trg_shift_handovers_guard);
 * chỉ [status], [reviewedBy], [reviewedAt], [reviewNote] đổi được sau đó.
 * [variance] = closingCash - expectedCash: dương là thừa, âm là thiếu.
 */
@Entity
@Table(name = "shift_handovers")
class ShiftHandover(
    @Column(name = "staff_shift_id", nullable = false, updatable = false)
    var staffShiftId: Long,

    @Column(name = "user_id", nullable = false, updatable = false)
    var userId: Long,

    @Column(name = "request_id", nullable = false, updatable = false)
    var requestId: UUID,

    @Column(name = "window_from", nullable = false, updatable = false, columnDefinition = "timestamptz")
    var windowFrom: OffsetDateTime,

    @Column(name = "window_to", nullable = false, updatable = false, columnDefinition = "timestamptz")
    var windowTo: OffsetDateTime,

    @Column(name = "opening_cash", nullable = false, updatable = false)
    var openingCash: Long,

    @Column(name = "cash_sales", nullable = false, updatable = false)
    var cashSales: Long,

    @Column(name = "transfer_sales", nullable = false, updatable = false)
    var transferSales: Long,

    @Column(name = "card_sales", nullable = false, updatable = false)
    var cardSales: Long,

    @Column(name = "other_sales", nullable = false, updatable = false)
    var otherSales: Long,

    @Column(name = "cash_refunds", nullable = false, updatable = false)
    var cashRefunds: Long,

    @Column(name = "payment_count", nullable = false, updatable = false)
    var paymentCount: Int,

    @Column(name = "expected_cash", nullable = false, updatable = false)
    var expectedCash: Long,

    @Column(name = "closing_cash", nullable = false, updatable = false)
    var closingCash: Long,

    @Column(name = "variance", nullable = false, updatable = false)
    var variance: Long,

    @Column(name = "note", updatable = false, columnDefinition = "text")
    var note: String?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    var id: Long? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    var status: HandoverStatus = HandoverStatus.PENDING_REVIEW

    @Generated(event = [EventType.INSERT])
    @Column(name = "submitted_at", nullable = false, insertable = false, updatable = false, columnDefinition = "timestamptz")
    var submittedAt: OffsetDateTime? = null
        protected set

    @Column(name = "reviewed_by")
    var reviewedBy: Long? = null

    @Column(name = "reviewed_at", columnDefinition = "timestamptz")
    var reviewedAt: OffsetDateTime? = null

    @Column(name = "review_note", columnDefinition = "text")
    var reviewNote: String? = null

    @Version
    @Column(name = "version", nullable = false)
    var version: Long = 0
        protected set

    val totalSales: Long get() = cashSales + transferSales + cardSales + otherSales
}
