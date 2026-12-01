package com.qrorder.shift.api

import com.qrorder.auth.security.CurrentPrincipal
import com.qrorder.common.api.ApiResponse
import com.qrorder.common.api.PageResponse
import com.qrorder.shift.domain.HandoverStatus
import com.qrorder.shift.dto.AdjustShiftRequest
import com.qrorder.shift.dto.AssignableStaffResponse
import com.qrorder.shift.dto.BulkCreateShiftsRequest
import com.qrorder.shift.dto.BulkCreateShiftsResponse
import com.qrorder.shift.dto.CancelShiftRequest
import com.qrorder.shift.dto.ChangeShiftTemplateActiveRequest
import com.qrorder.shift.dto.CheckInRequest
import com.qrorder.shift.dto.CopyWeekRequest
import com.qrorder.shift.dto.CopyWeekResponse
import com.qrorder.shift.dto.CreateShiftRequest
import com.qrorder.shift.dto.CreateShiftTemplateRequest
import com.qrorder.shift.dto.HandoverPreviewResponse
import com.qrorder.shift.dto.MarkAbsentRequest
import com.qrorder.shift.dto.MyShiftsResponse
import com.qrorder.shift.dto.OverdueShiftsResponse
import com.qrorder.shift.dto.ReviewHandoverRequest
import com.qrorder.shift.dto.ShiftCheckinQrResponse
import com.qrorder.shift.dto.ShiftHandoverResponse
import com.qrorder.shift.dto.ShiftTemplateResponse
import com.qrorder.shift.dto.StaffShiftResponse
import com.qrorder.shift.dto.SubmitHandoverRequest
import com.qrorder.shift.dto.UpdateShiftRequest
import com.qrorder.shift.dto.UpdateShiftTemplateRequest
import com.qrorder.shift.service.ShiftAttendanceService
import com.qrorder.shift.service.ShiftHandoverService
import com.qrorder.shift.service.ShiftScheduleService
import com.qrorder.shift.service.ShiftTemplateService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

/** Phân quyền chia ca & chốt ca (Q1): ADMIN và MANAGER lập lịch; chỉ MANAGER duyệt phiếu; chốt ca theo PAYMENT_PROCESS. */
object ShiftAccess {
    const val MANAGE = "hasAnyRole('ADMIN','MANAGER')"
    const val ALL_STAFF = "hasAnyRole('ADMIN','MANAGER','STAFF','KITCHEN')"
    const val CASHIER = "@perm.has('PAYMENT_PROCESS')"
    const val REVIEW = "hasRole('MANAGER')"
    const val MAX_PAGE_SIZE = 100
}

@Tag(name = "Shifts - Templates", description = "Mẫu ca làm việc (ADMIN, MANAGER)")
@RestController
@RequestMapping("/api/v1/shift-templates")
@PreAuthorize(ShiftAccess.MANAGE)
class ShiftTemplateController(private val templates: ShiftTemplateService) {

    @Operation(summary = "Danh sách mẫu ca (mặc định chỉ mẫu đang dùng)")
    @GetMapping
    fun list(@RequestParam(defaultValue = "false") includeInactive: Boolean): ApiResponse<List<ShiftTemplateResponse>> =
        ApiResponse.ok(templates.list(includeInactive))

    @Operation(summary = "Tạo mẫu ca", description = "409 SHIFT_TEMPLATE_NAME_TAKEN. end <= start là ca qua đêm.")
    @PostMapping
    fun create(@Valid @RequestBody request: CreateShiftTemplateRequest): ResponseEntity<ApiResponse<ShiftTemplateResponse>> =
        ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(templates.create(CurrentPrincipal.requireStaff().userId, request)))

    @Operation(summary = "Sửa mẫu ca (không ảnh hưởng ca đã xếp)", description = "409 CONCURRENT_MODIFICATION / SHIFT_TEMPLATE_NAME_TAKEN")
    @PutMapping("/{id}")
    fun update(@PathVariable id: Long, @Valid @RequestBody request: UpdateShiftTemplateRequest): ApiResponse<ShiftTemplateResponse> =
        ApiResponse.ok(templates.update(CurrentPrincipal.requireStaff().userId, id, request))

    @Operation(summary = "Bật/tắt mẫu ca")
    @PostMapping("/{id}/active")
    fun setActive(@PathVariable id: Long, @Valid @RequestBody request: ChangeShiftTemplateActiveRequest): ApiResponse<ShiftTemplateResponse> =
        ApiResponse.ok(templates.setActive(CurrentPrincipal.requireStaff().userId, id, request))
}

@Tag(name = "Shifts - Schedule", description = "Lịch phân ca (ADMIN, MANAGER)")
@RestController
@RequestMapping("/api/v1/shifts")
class ShiftScheduleController(
    private val schedule: ShiftScheduleService,
    private val attendance: ShiftAttendanceService,
) {
    // ---------------------------------------------------------------- quản lý lịch (ADMIN, MANAGER)

    @Operation(summary = "Lịch ca theo khoảng ngày làm việc (tối đa app.shift.max-range-days ngày), lọc theo nhân viên")
    @PreAuthorize(ShiftAccess.MANAGE)
    @GetMapping
    fun list(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate,
        @RequestParam(required = false) userId: Long?,
    ): ApiResponse<List<StaffShiftResponse>> = ApiResponse.ok(schedule.list(from, to, userId))

    @Operation(summary = "Nhân viên có thể xếp ca (ACTIVE; STAFF, KITCHEN, MANAGER)")
    @PreAuthorize(ShiftAccess.MANAGE)
    @GetMapping("/assignable-staff")
    fun assignableStaff(): ApiResponse<List<AssignableStaffResponse>> = ApiResponse.ok(schedule.assignableStaff())

    @Operation(summary = "Ca quá hạn cần xử lý (chưa vào ca, chưa tan ca) và số phiếu chờ duyệt")
    @PreAuthorize(ShiftAccess.MANAGE)
    @GetMapping("/overdue")
    fun overdue(): ApiResponse<OverdueShiftsResponse> = ApiResponse.ok(schedule.overdue())

    @Operation(
        summary = "Mã QR chấm công động tại quầy (TOTP 30 giây)",
        description = "503 QR_NOT_CONFIGURED nếu thiếu QR_TOKEN_SECRET. Client làm mới khi hết remainingSeconds.",
    )
    @PreAuthorize(ShiftAccess.MANAGE)
    @GetMapping("/checkin-qr")
    fun checkinQr(): ApiResponse<ShiftCheckinQrResponse> = ApiResponse.ok(attendance.checkinQr())

    @Operation(summary = "Xếp một ca", description = "409 SHIFT_OVERLAP / SHIFT_ALREADY_ENDED, 422 SHIFT_USER_NOT_ASSIGNABLE / SHIFT_TEMPLATE_INACTIVE")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PostMapping
    fun create(@Valid @RequestBody request: CreateShiftRequest): ResponseEntity<ApiResponse<StaffShiftResponse>> =
        ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(schedule.create(CurrentPrincipal.requireStaff().userId, request)))

    @Operation(summary = "Xếp hàng loạt (toàn-bộ-hoặc-không; lỗi kèm danh sách theo dòng items[i])")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PostMapping("/bulk")
    fun bulk(@Valid @RequestBody request: BulkCreateShiftsRequest): ResponseEntity<ApiResponse<BulkCreateShiftsResponse>> =
        ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(schedule.bulkCreate(CurrentPrincipal.requireStaff().userId, request)))

    @Operation(summary = "Sao chép lịch tuần (thứ Hai -> thứ Hai), toàn-bộ-hoặc-không")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PostMapping("/copy-week")
    fun copyWeek(@Valid @RequestBody request: CopyWeekRequest): ResponseEntity<ApiResponse<CopyWeekResponse>> =
        ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(schedule.copyWeek(CurrentPrincipal.requireStaff().userId, request)))

    @Operation(summary = "Sửa ca (chỉ ca chưa vào ca và chưa kết thúc)")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PutMapping("/{id}")
    fun update(@PathVariable id: Long, @Valid @RequestBody request: UpdateShiftRequest): ApiResponse<StaffShiftResponse> =
        ApiResponse.ok(schedule.update(CurrentPrincipal.requireStaff().userId, id, request))

    @Operation(summary = "Hủy ca (bắt buộc lý do; chỉ ca chưa vào ca và chưa kết thúc)")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PostMapping("/{id}/cancel")
    fun cancel(@PathVariable id: Long, @Valid @RequestBody request: CancelShiftRequest): ApiResponse<StaffShiftResponse> =
        ApiResponse.ok(schedule.cancel(CurrentPrincipal.requireStaff().userId, id, request))

    @Operation(summary = "Đánh vắng thủ công (ca đã bắt đầu mà chưa vào ca)")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PostMapping("/{id}/mark-absent")
    fun markAbsent(@PathVariable id: Long, @Valid @RequestBody request: MarkAbsentRequest): ApiResponse<StaffShiftResponse> =
        ApiResponse.ok(schedule.markAbsent(CurrentPrincipal.requireStaff().userId, id, request))

    @Operation(summary = "Chỉnh chấm công (bắt buộc lý do, ghi audit)")
    @PreAuthorize(ShiftAccess.MANAGE)
    @PostMapping("/{id}/adjust")
    fun adjust(@PathVariable id: Long, @Valid @RequestBody request: AdjustShiftRequest): ApiResponse<StaffShiftResponse> =
        ApiResponse.ok(schedule.adjust(CurrentPrincipal.requireStaff().userId, id, request))

    // ---------------------------------------------------------------- nhân viên tự chấm công

    @Operation(summary = "Ca của tôi (mặc định từ hôm qua tới 7 ngày tới) kèm cờ thu ngân, gợi ý tiền đầu ca, yêu cầu mã chấm công")
    @PreAuthorize(ShiftAccess.ALL_STAFF)
    @GetMapping("/my")
    fun my(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate?,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate?,
    ): ApiResponse<MyShiftsResponse> {
        val me = CurrentPrincipal.requireStaff()
        return ApiResponse.ok(attendance.myShifts(me.userId, me.role, from, to))
    }

    @Operation(
        summary = "Vào ca",
        description = "409 SHIFT_CHECK_IN_TOO_EARLY / SHIFT_ALREADY_ENDED / SHIFT_INVALID_STATE, " +
            "422 INVALID_SHIFT_CHECKIN_CODE (khi bật QR chấm công) / VALIDATION_FAILED (thu ngân thiếu openingCash), 429 nhập sai mã quá nhiều.",
    )
    @PreAuthorize(ShiftAccess.ALL_STAFF)
    @PostMapping("/{id}/check-in")
    fun checkIn(@PathVariable id: Long, @Valid @RequestBody request: CheckInRequest): ApiResponse<StaffShiftResponse> {
        val me = CurrentPrincipal.requireStaff()
        return ApiResponse.ok(attendance.checkIn(me.userId, me.role, id, request))
    }

    @Operation(summary = "Tan ca (thu ngân phải chốt ca: 409 HANDOVER_REQUIRED)")
    @PreAuthorize(ShiftAccess.ALL_STAFF)
    @PostMapping("/{id}/check-out")
    fun checkOut(@PathVariable id: Long): ApiResponse<StaffShiftResponse> {
        val me = CurrentPrincipal.requireStaff()
        return ApiResponse.ok(attendance.checkOut(me.userId, me.role, id))
    }
}

@Tag(name = "Shifts - Handover", description = "Chốt ca thu ngân và duyệt phiếu")
@RestController
@RequestMapping("/api/v1")
class ShiftHandoverController(private val handovers: ShiftHandoverService) {

    @Operation(summary = "Xem trước số liệu chốt ca (không ghi dữ liệu)", description = "403 HANDOVER_NOT_ALLOWED nếu không phải thu ngân")
    @PreAuthorize(ShiftAccess.CASHIER)
    @GetMapping("/shifts/{id}/handover-preview")
    fun preview(@PathVariable id: Long): ApiResponse<HandoverPreviewResponse> {
        val me = CurrentPrincipal.requireStaff()
        return ApiResponse.ok(handovers.preview(me.userId, me.role, id))
    }

    @Operation(
        summary = "Nộp phiếu chốt ca (đồng thời Tan ca nếu ca đang CHECKED_IN); idempotent theo requestId",
        description = "409 HANDOVER_HAS_PENDING_PAYMENT / HANDOVER_ALREADY_SUBMITTED / SHIFT_INVALID_STATE, 403 HANDOVER_NOT_ALLOWED",
    )
    @PreAuthorize(ShiftAccess.CASHIER)
    @PostMapping("/shifts/{id}/handover")
    fun submit(@PathVariable id: Long, @Valid @RequestBody request: SubmitHandoverRequest): ResponseEntity<ApiResponse<ShiftHandoverResponse>> {
        val me = CurrentPrincipal.requireStaff()
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(handovers.submit(me.userId, me.role, id, request)))
    }

    @Operation(summary = "Danh sách phiếu chốt ca (lọc theo ngày nộp, trạng thái, thu ngân; page từ 0)")
    @PreAuthorize(ShiftAccess.MANAGE)
    @GetMapping("/shift-handovers")
    fun list(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) from: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) to: LocalDate,
        @RequestParam(required = false) status: HandoverStatus?,
        @RequestParam(required = false) userId: Long?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): ApiResponse<PageResponse<ShiftHandoverResponse>> {
        val pageable = PageRequest.of(
            page.coerceAtLeast(0), size.coerceIn(1, ShiftAccess.MAX_PAGE_SIZE), Sort.by(Sort.Order.desc("submittedAt"), Sort.Order.desc("id")),
        )
        return ApiResponse.ok(handovers.list(from, to, status, userId, pageable))
    }

    @Operation(summary = "Chi tiết phiếu chốt ca")
    @PreAuthorize(ShiftAccess.MANAGE)
    @GetMapping("/shift-handovers/{id}")
    fun get(@PathVariable id: Long): ApiResponse<ShiftHandoverResponse> = ApiResponse.ok(handovers.get(id))

    @Operation(
        summary = "Duyệt phiếu (chỉ MANAGER; không duyệt phiếu của chính mình)",
        description = "Cần note nếu chênh lệch ≠ 0 hoặc phiếu đang FLAGGED. 409 INVALID_HANDOVER_TRANSITION, 403 HANDOVER_SELF_REVIEW_FORBIDDEN",
    )
    @PreAuthorize(ShiftAccess.REVIEW)
    @PostMapping("/shift-handovers/{id}/approve")
    fun approve(@PathVariable id: Long, @Valid @RequestBody request: ReviewHandoverRequest): ApiResponse<ShiftHandoverResponse> =
        ApiResponse.ok(handovers.approve(CurrentPrincipal.requireStaff().userId, id, request))

    @Operation(summary = "Đánh dấu chênh lệch (chỉ MANAGER, bắt buộc note)")
    @PreAuthorize(ShiftAccess.REVIEW)
    @PostMapping("/shift-handovers/{id}/flag")
    fun flag(@PathVariable id: Long, @Valid @RequestBody request: ReviewHandoverRequest): ApiResponse<ShiftHandoverResponse> =
        ApiResponse.ok(handovers.flag(CurrentPrincipal.requireStaff().userId, id, request))
}
