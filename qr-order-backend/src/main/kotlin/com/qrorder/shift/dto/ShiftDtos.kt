package com.qrorder.shift.dto

import com.qrorder.auth.domain.UserRole
import com.qrorder.shift.domain.DutyRole
import com.qrorder.shift.domain.HandoverStatus
import com.qrorder.shift.domain.StaffShiftStatus
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.PositiveOrZero
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.util.UUID

/*
 * Hợp đồng API chia ca & chốt ca (V5). Giờ trong request dạng "HH:mm" (LocalTime); giờ trong response là chuỗi "HH:mm".
 * Thời điểm là ISO-8601 có offset; ngày làm việc (workDate) là ngày theo Asia/Ho_Chi_Minh của giờ bắt đầu ca.
 * Tiền là VND (Long). PUT/POST đổi dữ liệu có version thì gửi kèm version đã đọc (lệch trả 409 CONCURRENT_MODIFICATION).
 */

// ---------------------------------------------------------------------------------------------- Mẫu ca

data class CreateShiftTemplateRequest(
    @field:NotBlank(message = "Tên ca là bắt buộc")
    @field:Size(max = 100, message = "Tên ca tối đa 100 ký tự")
    val name: String? = null,
    @field:NotNull(message = "Giờ bắt đầu là bắt buộc")
    val startTime: LocalTime? = null,
    @field:NotNull(message = "Giờ kết thúc là bắt buộc")
    val endTime: LocalTime? = null,
)

data class UpdateShiftTemplateRequest(
    @field:NotBlank(message = "Tên ca là bắt buộc")
    @field:Size(max = 100, message = "Tên ca tối đa 100 ký tự")
    val name: String? = null,
    @field:NotNull(message = "Giờ bắt đầu là bắt buộc")
    val startTime: LocalTime? = null,
    @field:NotNull(message = "Giờ kết thúc là bắt buộc")
    val endTime: LocalTime? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

data class ChangeShiftTemplateActiveRequest(
    @field:NotNull(message = "Bắt buộc") val active: Boolean? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

data class ShiftTemplateResponse(
    val id: Long,
    val name: String,
    val startTime: String,
    val endTime: String,
    /** end <= start: ca qua đêm, kết thúc vào ngày hôm sau. */
    val overnight: Boolean,
    val active: Boolean,
    val createdAt: OffsetDateTime?,
    val updatedAt: OffsetDateTime?,
    val version: Long,
)

// ---------------------------------------------------------------------------------------------- Lịch phân ca

/**
 * Xếp một ca. Hoặc chọn [templateId] (giờ lấy từ mẫu), hoặc nhập giờ riêng ([shiftName] + [startTime] + [endTime]);
 * không được dùng cả hai cách cùng lúc.
 */
data class CreateShiftRequest(
    @field:NotNull(message = "Nhân viên là bắt buộc") val userId: Long? = null,
    @field:NotNull(message = "Ngày làm việc là bắt buộc") val workDate: LocalDate? = null,
    val templateId: Long? = null,
    @field:Size(max = 100, message = "Tên ca tối đa 100 ký tự") val shiftName: String? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val dutyRole: DutyRole? = null,
    @field:Size(max = 500, message = "Ghi chú tối đa 500 ký tự") val note: String? = null,
)

/** Sửa ca (chỉ ca SCHEDULED chưa kết thúc): thay thế toàn bộ các trường như [CreateShiftRequest]. */
data class UpdateShiftRequest(
    @field:NotNull(message = "Nhân viên là bắt buộc") val userId: Long? = null,
    @field:NotNull(message = "Ngày làm việc là bắt buộc") val workDate: LocalDate? = null,
    val templateId: Long? = null,
    @field:Size(max = 100, message = "Tên ca tối đa 100 ký tự") val shiftName: String? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val dutyRole: DutyRole? = null,
    @field:Size(max = 500, message = "Ghi chú tối đa 500 ký tự") val note: String? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

/** Xếp hàng loạt, toàn-bộ-hoặc-không: một dòng lỗi/xung đột thì không tạo ca nào (409/400 kèm danh sách theo dòng). */
data class BulkCreateShiftsRequest(
    @field:NotEmpty(message = "Danh sách ca không được rỗng")
    @field:Valid
    val items: List<CreateShiftRequest>? = null,
)

/**
 * Sao chép lịch một tuần sang tuần khác. Cả hai ngày phải là thứ Hai. [userIds] rỗng/null = mọi nhân viên.
 * Ca CANCELLED/ABSENT của tuần nguồn không được sao chép; nhân viên không còn hoạt động bị bỏ qua (đếm ở response).
 */
data class CopyWeekRequest(
    @field:NotNull(message = "Tuần nguồn là bắt buộc") val sourceWeekStart: LocalDate? = null,
    @field:NotNull(message = "Tuần đích là bắt buộc") val targetWeekStart: LocalDate? = null,
    val userIds: List<Long>? = null,
)

data class CancelShiftRequest(
    @field:NotBlank(message = "Lý do hủy là bắt buộc") @field:Size(max = 500, message = "Lý do tối đa 500 ký tự")
    val reason: String? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

data class MarkAbsentRequest(
    @field:Size(max = 500, message = "Ghi chú tối đa 500 ký tự") val note: String? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

/**
 * Manager/Admin chỉnh chấm công (quên vào/ra ca, vào ca quá giờ kết thúc, tan ca hộ ca thu ngân quá hạn).
 * Có [checkInAt] mà không có [checkOutAt] -> CHECKED_IN; có cả hai (hoặc ca đã CHECKED_IN và chỉ gửi [checkOutAt]) -> COMPLETED.
 * Lý do bắt buộc, ghi audit.
 */
data class AdjustShiftRequest(
    val checkInAt: OffsetDateTime? = null,
    val checkOutAt: OffsetDateTime? = null,
    @field:PositiveOrZero(message = "Tiền đầu ca không hợp lệ") val openingCash: Long? = null,
    @field:NotBlank(message = "Lý do chỉnh là bắt buộc") @field:Size(max = 500, message = "Lý do tối đa 500 ký tự")
    val reason: String? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

data class HandoverSummary(
    val id: Long,
    val status: HandoverStatus,
    val closingCash: Long,
    val variance: Long,
    val submittedAt: OffsetDateTime?,
)

data class StaffShiftResponse(
    val id: Long,
    val userId: Long,
    val userFullName: String?,
    val userRole: UserRole?,
    val workDate: LocalDate,
    val templateId: Long?,
    val shiftName: String,
    val startTime: String,
    val endTime: String,
    val overnight: Boolean,
    val startAt: OffsetDateTime,
    val endAt: OffsetDateTime,
    val dutyRole: DutyRole?,
    val note: String?,
    val status: StaffShiftStatus,
    val checkInAt: OffsetDateTime?,
    val checkOutAt: OffsetDateTime?,
    /** Số phút vào ca muộn so với giờ bắt đầu (null nếu chưa vào ca). */
    val lateMinutes: Long?,
    val openingCash: Long?,
    val autoCheckedOut: Boolean,
    val cancelReason: String?,
    val cancelledAt: OffsetDateTime?,
    val handover: HandoverSummary?,
    val version: Long,
)

data class BulkCreateShiftsResponse(val created: List<StaffShiftResponse>)

data class CopyWeekResponse(val created: List<StaffShiftResponse>, val skippedInactiveUsers: Int)

/** Nhân viên có thể được xếp ca (ACTIVE, role STAFF/KITCHEN/MANAGER); MANAGER cần danh sách này vì không gọi được /users. */
data class AssignableStaffResponse(val id: Long, val username: String, val fullName: String, val role: UserRole)

/** Ca quá hạn cần Manager xử lý: quá giờ chưa vào ca (SCHEDULED) và quá giờ chưa tan/chốt ca (CHECKED_IN). */
data class OverdueShiftsResponse(
    val notCheckedIn: List<StaffShiftResponse>,
    val notCheckedOut: List<StaffShiftResponse>,
    val handoversPendingReview: Long,
)

// ---------------------------------------------------------------------------------------------- Vào ca / Tan ca

/**
 * Vào ca. [openingCash] bắt buộc với thu ngân (người có PAYMENT_PROCESS). [checkinCode] (6 số) bắt buộc khi
 * restaurant_settings.require_shift_checkin_qr = true; chấp nhận cả chuỗi quét từ QR (`QRORDER-CHECKIN:123456`).
 */
data class CheckInRequest(
    @field:PositiveOrZero(message = "Tiền đầu ca không hợp lệ") val openingCash: Long? = null,
    @field:Size(max = 64, message = "Mã chấm công không hợp lệ") val checkinCode: String? = null,
)

data class MyShiftsResponse(
    val shifts: List<StaffShiftResponse>,
    /** Người gọi có PAYMENT_PROCESS hiệu lực: Vào ca phải nhập tiền đầu ca, Tan ca phải nộp phiếu chốt ca. */
    val cashier: Boolean,
    /** Tiền mặt cuối ca của phiếu chốt ca gần nhất của quầy: gợi ý tiền đầu ca. */
    val suggestedOpeningCash: Long?,
    val requireCheckinCode: Boolean,
    val serverTime: OffsetDateTime,
)

/** Mã chấm công tại quầy (Admin/Manager). [qrPayload] là nội dung để vẽ QR; làm mới khi hết [remainingSeconds]. */
data class ShiftCheckinQrResponse(
    val code: String,
    val qrPayload: String,
    val validUntil: OffsetDateTime,
    val remainingSeconds: Long,
    val stepSeconds: Long,
    val required: Boolean,
)

// ---------------------------------------------------------------------------------------------- Chốt ca

/** Số liệu hệ thống tổng hợp cho ca để thu ngân đối chiếu trước khi nộp (chưa ghi gì). */
data class HandoverPreviewResponse(
    val staffShiftId: Long,
    val windowFrom: OffsetDateTime,
    val windowTo: OffsetDateTime,
    val openingCash: Long?,
    val cashSales: Long,
    val transferSales: Long,
    val cardSales: Long,
    val otherSales: Long,
    val totalSales: Long,
    val cashRefunds: Long,
    val paymentCount: Long,
    /** null khi chưa biết tiền đầu ca (ca chưa ghi opening_cash: client phải gửi openingCash khi nộp). */
    val expectedCash: Long?,
    /** Giao dịch thanh toán/hoàn tiền PENDING do người này tạo: > 0 thì chưa nộp phiếu được. */
    val pendingTransactions: Long,
    val canSubmit: Boolean,
    val alreadySubmitted: Boolean,
)

data class SubmitHandoverRequest(
    /** Khóa idempotent: gửi lại cùng requestId trả lại đúng phiếu đã tạo. */
    @field:NotNull(message = "requestId là bắt buộc") val requestId: UUID? = null,
    @field:NotNull(message = "Tiền mặt thực đếm là bắt buộc") @field:PositiveOrZero(message = "Tiền mặt thực đếm không hợp lệ")
    val closingCash: Long? = null,
    @field:Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự") val note: String? = null,
    /** Chỉ dùng khi ca chưa có tiền đầu ca (ví dụ ca được Manager chỉnh hộ); nếu ca đã có thì bị bỏ qua. */
    @field:PositiveOrZero(message = "Tiền đầu ca không hợp lệ") val openingCash: Long? = null,
)

data class ReviewHandoverRequest(
    /** Bắt buộc khi đánh dấu chênh lệch, duyệt phiếu có chênh lệch, hoặc duyệt phiếu đang FLAGGED (giải trình). */
    @field:Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự") val note: String? = null,
    @field:NotNull(message = "Thiếu version") @field:PositiveOrZero(message = "version không hợp lệ")
    val version: Long? = null,
)

data class ShiftHandoverResponse(
    val id: Long,
    val staffShiftId: Long,
    val userId: Long,
    val userFullName: String?,
    val shiftName: String?,
    val workDate: LocalDate?,
    val windowFrom: OffsetDateTime,
    val windowTo: OffsetDateTime,
    val openingCash: Long,
    val cashSales: Long,
    val transferSales: Long,
    val cardSales: Long,
    val otherSales: Long,
    val totalSales: Long,
    val cashRefunds: Long,
    val paymentCount: Int,
    val expectedCash: Long,
    val closingCash: Long,
    /** Dương là thừa, âm là thiếu. */
    val variance: Long,
    /** |variance| > app.shift.handover-variance-tolerance: chỉ cảnh báo, không tự đánh dấu. */
    val exceedsTolerance: Boolean,
    val note: String?,
    val status: HandoverStatus,
    val submittedAt: OffsetDateTime?,
    val reviewedBy: Long?,
    val reviewedByName: String?,
    val reviewedAt: OffsetDateTime?,
    val reviewNote: String?,
    val version: Long,
)
