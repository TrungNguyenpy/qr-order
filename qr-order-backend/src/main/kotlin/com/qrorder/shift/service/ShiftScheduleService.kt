package com.qrorder.shift.service

import com.qrorder.auth.domain.User
import com.qrorder.auth.domain.UserStatus
import com.qrorder.common.api.ErrorDetail
import com.qrorder.common.audit.AuditActor
import com.qrorder.common.audit.AuditEvent
import com.qrorder.common.audit.AuditService
import com.qrorder.common.config.BusinessTime
import com.qrorder.common.error.BusinessException
import com.qrorder.common.error.ErrorCode
import com.qrorder.common.error.ResourceNotFoundException
import com.qrorder.common.time.DbClock
import com.qrorder.shift.config.ShiftProperties
import com.qrorder.shift.domain.DutyRole
import com.qrorder.shift.domain.ShiftTemplate
import com.qrorder.shift.domain.ShiftTimes
import com.qrorder.shift.domain.StaffShift
import com.qrorder.shift.domain.StaffShiftStatus
import com.qrorder.shift.dto.AdjustShiftRequest
import com.qrorder.shift.dto.AssignableStaffResponse
import com.qrorder.shift.dto.BulkCreateShiftsRequest
import com.qrorder.shift.dto.BulkCreateShiftsResponse
import com.qrorder.shift.dto.CancelShiftRequest
import com.qrorder.shift.dto.CopyWeekRequest
import com.qrorder.shift.dto.CopyWeekResponse
import com.qrorder.shift.dto.CreateShiftRequest
import com.qrorder.shift.dto.MarkAbsentRequest
import com.qrorder.shift.dto.OverdueShiftsResponse
import com.qrorder.shift.dto.StaffShiftResponse
import com.qrorder.shift.dto.UpdateShiftRequest
import com.qrorder.shift.event.ShiftChangeKind
import com.qrorder.shift.event.ShiftChangedEvent
import com.qrorder.shift.repository.ShiftHandoverRepository
import com.qrorder.shift.repository.ShiftStaffRepository
import com.qrorder.shift.repository.ShiftTemplateRepository
import com.qrorder.shift.repository.StaffShiftRepository
import com.qrorder.shift.domain.HandoverStatus
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

/** Một ca đã được kiểm tra hợp lệ, sẵn sàng ghi. */
internal data class PreparedShift(
    val userId: Long,
    val userName: String,
    val workDate: LocalDate,
    val templateId: Long?,
    val shiftName: String,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val window: ShiftTimes.Window,
    val dutyRole: DutyRole?,
    val note: String?,
)

private data class RowError(val index: Int, val code: ErrorCode, val message: String)

/**
 * Lập lịch ca (Q1, Q8, Q9): xếp từng ca, hàng loạt (toàn-bộ-hoặc-không), sao chép tuần, sửa/hủy ca chưa kết thúc,
 * đánh vắng thủ công, chỉnh chấm công có lý do. Mọi thao tác ghi khóa dòng ca (`FOR UPDATE`) + khóa lạc quan theo version.
 * Không chồng giờ: kiểm tra sớm bằng `findOverlapping`, hàng rào cuối là ràng buộc EXCLUDE ex_staff_shifts_no_overlap
 * (SQLSTATE 23P01 -> SHIFT_OVERLAP).
 */
@Service
class ShiftScheduleService(
    private val shiftRepository: StaffShiftRepository,
    private val templateRepository: ShiftTemplateRepository,
    private val handoverRepository: ShiftHandoverRepository,
    private val staffRepository: ShiftStaffRepository,
    private val mapper: ShiftViewMapper,
    private val auditService: AuditService,
    private val dbClock: DbClock,
    private val properties: ShiftProperties,
    private val events: ApplicationEventPublisher,
) {
    // ------------------------------------------------------------------------------------------ đọc

    @Transactional(readOnly = true)
    fun list(from: LocalDate, to: LocalDate, userId: Long?): List<StaffShiftResponse> {
        if (to.isBefore(from)) throw validation("to", "Ngày kết thúc phải sau ngày bắt đầu")
        if (ChronoUnit.DAYS.between(from, to) + 1 > properties.maxRangeDays) {
            throw validation("to", "Khoảng ngày tối đa ${properties.maxRangeDays} ngày")
        }
        val shifts = if (userId == null) {
            shiftRepository.findAllByWorkDateBetweenOrderByWorkDateAscStartAtAscIdAsc(from, to)
        } else {
            shiftRepository.findAllByUserIdAndWorkDateBetweenOrderByWorkDateAscStartAtAscIdAsc(userId, from, to)
        }
        return mapper.shifts(shifts)
    }

    @Transactional(readOnly = true)
    fun assignableStaff(): List<AssignableStaffResponse> =
        staffRepository.findAllByStatusAndRoleInOrderByFullNameAscIdAsc(UserStatus.ACTIVE, ShiftGuards.ASSIGNABLE_ROLES)
            .map { AssignableStaffResponse(requireNotNull(it.id), it.username, it.fullName, it.role) }

    /** Ca quá hạn cần Manager xử lý (đánh vắng, chỉnh chấm công, nhắc thu ngân nộp phiếu). */
    @Transactional(readOnly = true)
    fun overdue(): OverdueShiftsResponse {
        val now = dbClock.now()
        val page = PageRequest.of(0, properties.overdueBatchSize)
        return OverdueShiftsResponse(
            notCheckedIn = mapper.shifts(shiftRepository.findByStatusAndEndAtBeforeOrderByEndAtAsc(StaffShiftStatus.SCHEDULED, now, page)),
            notCheckedOut = mapper.shifts(shiftRepository.findByStatusAndEndAtBeforeOrderByEndAtAsc(StaffShiftStatus.CHECKED_IN, now, page)),
            handoversPendingReview = handoverRepository.countByStatus(HandoverStatus.PENDING_REVIEW),
        )
    }

    // ------------------------------------------------------------------------------------------ xếp ca

    @Transactional
    fun create(actorId: Long, request: CreateShiftRequest): StaffShiftResponse {
        val now = dbClock.now()
        val (prepared, errors) = prepareAll(listOf(request), now)
        errors.firstOrNull()?.let { throw BusinessException(it.code, it.message) }
        return mapper.shift(insertAll(actorId, prepared).single())
    }

    @Transactional
    fun bulkCreate(actorId: Long, request: BulkCreateShiftsRequest): BulkCreateShiftsResponse {
        val items = request.items.orEmpty()
        if (items.isEmpty()) throw validation("items", "Danh sách ca không được rỗng")
        if (items.size > properties.bulkMaxItems) throw validation("items", "Tối đa ${properties.bulkMaxItems} ca mỗi lần")
        val now = dbClock.now()
        val (prepared, errors) = prepareAll(items, now)
        throwRowErrors(errors)
        return BulkCreateShiftsResponse(mapper.shifts(insertAll(actorId, prepared)))
    }

    @Transactional
    fun copyWeek(actorId: Long, request: CopyWeekRequest): CopyWeekResponse {
        val source = requireNotNull(request.sourceWeekStart)
        val target = requireNotNull(request.targetWeekStart)
        if (source.dayOfWeek != DayOfWeek.MONDAY) throw validation("sourceWeekStart", "Tuần nguồn phải bắt đầu từ thứ Hai")
        if (target.dayOfWeek != DayOfWeek.MONDAY) throw validation("targetWeekStart", "Tuần đích phải bắt đầu từ thứ Hai")
        if (source == target) throw validation("targetWeekStart", "Tuần đích phải khác tuần nguồn")
        val now = dbClock.now()
        val delta = ChronoUnit.DAYS.between(source, target)
        val wanted = request.userIds.orEmpty().toSet()
        val sourceShifts = shiftRepository.findAllByWorkDateBetweenOrderByWorkDateAscStartAtAscIdAsc(source, source.plusDays(6))
            .filter { it.status in ShiftGuards.OVERLAP_STATUSES && (wanted.isEmpty() || it.userId in wanted) }
        if (sourceShifts.isEmpty()) return CopyWeekResponse(emptyList(), 0)
        if (sourceShifts.size > properties.bulkMaxItems) throw validation("sourceWeekStart", "Tuần nguồn có quá nhiều ca (tối đa ${properties.bulkMaxItems})")

        val users = staffRepository.findAllByIdIn(sourceShifts.map { it.userId }.toSet()).associateBy { it.id }
        val (copyable, skipped) = sourceShifts.partition { users[it.userId]?.let(this::isAssignable) == true }
        val rows = copyable.map { s ->
            val workDate = s.workDate.plusDays(delta)
            PreparedShift(
                userId = s.userId, userName = users.getValue(s.userId).fullName, workDate = workDate, templateId = s.templateId,
                shiftName = s.shiftName, startTime = s.startTime, endTime = s.endTime,
                window = ShiftTimes.window(workDate, s.startTime, s.endTime, BusinessTime.ZONE), dutyRole = s.dutyRole, note = s.note,
            )
        }
        val errors = checkPrepared(rows, now)
        throwRowErrors(errors)
        return CopyWeekResponse(mapper.shifts(insertAll(actorId, rows)), skipped.map { it.userId }.toSet().size)
    }

    @Transactional
    fun update(actorId: Long, id: Long, request: UpdateShiftRequest): StaffShiftResponse {
        val shift = lock(id)
        ShiftGuards.requireVersion(request.version, shift.version)
        if (shift.status != StaffShiftStatus.SCHEDULED) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Chỉ sửa được ca chưa vào ca")
        val now = dbClock.now()
        if (!shift.endAt.isAfter(now)) throw BusinessException(ErrorCode.SHIFT_ALREADY_ENDED)

        val asCreate = CreateShiftRequest(
            request.userId, request.workDate, request.templateId, request.shiftName, request.startTime, request.endTime,
            request.dutyRole, request.note,
        )
        val (prepared, errors) = prepareAll(listOf(asCreate), now, excludeShiftId = id)
        errors.firstOrNull()?.let { throw BusinessException(it.code, it.message) }
        val row = prepared.single()

        val before = snapshot(shift)
        shift.userId = row.userId
        shift.workDate = row.workDate
        shift.templateId = row.templateId
        shift.shiftName = row.shiftName
        shift.startTime = row.startTime
        shift.endTime = row.endTime
        shift.startAt = row.window.startAt
        shift.endAt = row.window.endAt
        shift.dutyRole = row.dutyRole
        shift.note = row.note
        val saved = shiftRepository.saveAndFlush(shift)
        audit(actorId, ShiftAuditActions.SHIFT_UPDATED, saved, before = before)
        publish(ShiftChangeKind.UPDATED, saved)
        return mapper.shift(saved)
    }

    @Transactional
    fun cancel(actorId: Long, id: Long, request: CancelShiftRequest): StaffShiftResponse {
        val shift = lock(id)
        ShiftGuards.requireVersion(request.version, shift.version)
        if (shift.status != StaffShiftStatus.SCHEDULED) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Chỉ hủy được ca chưa vào ca")
        val now = dbClock.now()
        if (!shift.endAt.isAfter(now)) throw BusinessException(ErrorCode.SHIFT_ALREADY_ENDED)
        val reason = ShiftGuards.optionalText(request.reason) ?: throw validation("reason", "Lý do hủy là bắt buộc")
        val before = snapshot(shift)
        shift.status = StaffShiftStatus.CANCELLED
        shift.cancelReason = reason
        shift.cancelledBy = actorId
        shift.cancelledAt = now
        val saved = shiftRepository.saveAndFlush(shift)
        audit(actorId, ShiftAuditActions.SHIFT_CANCELLED, saved, before = before, reason = reason)
        publish(ShiftChangeKind.CANCELLED, saved)
        return mapper.shift(saved)
    }

    /** Q4: không tự đánh vắng; Manager đánh vắng thủ công khi ca đã bắt đầu mà nhân viên chưa vào ca. */
    @Transactional
    fun markAbsent(actorId: Long, id: Long, request: MarkAbsentRequest): StaffShiftResponse {
        val shift = lock(id)
        ShiftGuards.requireVersion(request.version, shift.version)
        if (shift.status != StaffShiftStatus.SCHEDULED) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Chỉ đánh vắng được ca chưa vào ca")
        val now = dbClock.now()
        if (shift.startAt.isAfter(now)) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Ca chưa bắt đầu, chưa thể đánh vắng")
        val before = snapshot(shift)
        shift.status = StaffShiftStatus.ABSENT
        ShiftGuards.optionalText(request.note)?.let { shift.note = it }
        val saved = shiftRepository.saveAndFlush(shift)
        audit(actorId, ShiftAuditActions.SHIFT_MARKED_ABSENT, saved, before = before, reason = ShiftGuards.optionalText(request.note))
        publish(ShiftChangeKind.MARKED_ABSENT, saved)
        return mapper.shift(saved)
    }

    /**
     * Chỉnh chấm công (Q2, Q3): quên vào/ra ca, vào ca sau khi ca kết thúc, tan ca hộ thu ngân quá hạn. Bắt buộc lý do.
     * Sau khi gộp giá trị cũ và mới: có giờ vào, chưa có giờ ra -> CHECKED_IN; có cả hai -> COMPLETED.
     * Không tạo phiếu chốt ca: thu ngân vẫn có thể nộp phiếu muộn cho ca COMPLETED chưa có phiếu.
     */
    @Transactional
    fun adjust(actorId: Long, id: Long, request: AdjustShiftRequest): StaffShiftResponse {
        val shift = lock(id)
        ShiftGuards.requireVersion(request.version, shift.version)
        if (shift.status == StaffShiftStatus.CANCELLED) throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Ca đã hủy, không thể chỉnh chấm công")
        val reason = ShiftGuards.optionalText(request.reason) ?: throw validation("reason", "Lý do chỉnh là bắt buộc")
        val now = dbClock.now()

        // Ca tương lai (chưa tới cửa sổ mở ca) không có chấm công để chỉnh: đổi giờ dùng PUT /shifts/{id}, bỏ ca thì hủy ca.
        val windowOpensAt = shift.startAt.minusMinutes(properties.checkInEarlyMinutes)
        if (now.isBefore(windowOpensAt)) {
            throw BusinessException(
                ErrorCode.SHIFT_NOT_STARTED_YET,
                "Ca chưa tới giờ mở ca (từ ${properties.checkInEarlyMinutes} phút trước giờ bắt đầu), chưa thể chỉnh chấm công. Đổi giờ ca bằng thao tác Sửa ca.",
            )
        }

        val checkIn = request.checkInAt ?: shift.checkInAt ?: throw validation("checkInAt", "Thiếu giờ vào ca")
        val checkOut = request.checkOutAt ?: shift.checkOutAt
        // Đã có phiếu chốt ca thì không được kéo giờ ra ngược lại làm lệch cửa sổ số liệu đã chốt (kiểm tra trước các ràng buộc giờ).
        val handover = handoverRepository.findByStaffShiftId(requireNotNull(shift.id))
        if (handover != null && (checkIn != shift.checkInAt || checkOut != shift.checkOutAt)) {
            throw BusinessException(ErrorCode.SHIFT_INVALID_STATE, "Ca đã có phiếu chốt ca, không chỉnh giờ chấm công được")
        }
        if (checkIn.isAfter(now)) throw validation("checkInAt", "Giờ vào ca không được ở tương lai")
        // Giờ vào ca không được sớm hơn cửa sổ mở ca (cùng quy tắc Vào ca thật): không nhập giờ của ngày hôm trước cho ca hôm sau.
        if (checkIn.isBefore(windowOpensAt)) {
            throw validation("checkInAt", "Giờ vào ca không được sớm hơn ${properties.checkInEarlyMinutes} phút trước giờ bắt đầu ca")
        }
        if (checkOut != null) {
            if (checkOut.isAfter(now)) throw validation("checkOutAt", "Giờ tan ca không được ở tương lai")
            if (checkOut.isBefore(checkIn)) throw validation("checkOutAt", "Giờ tan ca phải sau giờ vào ca")
        }

        val before = snapshot(shift)
        shift.checkInAt = checkIn
        shift.checkOutAt = checkOut
        shift.status = if (checkOut == null) StaffShiftStatus.CHECKED_IN else StaffShiftStatus.COMPLETED
        if (request.checkOutAt != null) shift.autoCheckedOut = false
        if (checkOut == null) shift.autoCheckedOut = false
        request.openingCash?.let { shift.openingCash = it }
        val saved = shiftRepository.saveAndFlush(shift)
        audit(actorId, ShiftAuditActions.SHIFT_ADJUSTED, saved, before = before, reason = reason)
        publish(ShiftChangeKind.ADJUSTED, saved)
        return mapper.shift(saved)
    }

    // ------------------------------------------------------------------------------------------ nội bộ

    private fun lock(id: Long): StaffShift = shiftRepository.findByIdForUpdate(id) ?: throw ResourceNotFoundException("ca làm việc", id)

    private fun isAssignable(user: User): Boolean = user.status == UserStatus.ACTIVE && user.role in ShiftGuards.ASSIGNABLE_ROLES

    /** Kiểm tra từng dòng yêu cầu (không ghi). Lỗi theo dòng được gom, không dừng ở dòng đầu tiên. */
    private fun prepareAll(
        requests: List<CreateShiftRequest>,
        now: OffsetDateTime,
        excludeShiftId: Long = NO_SHIFT,
    ): Pair<List<PreparedShift>, List<RowError>> {
        val users = staffRepository.findAllByIdIn(requests.mapNotNull { it.userId }.toSet()).associateBy { it.id }
        val templates = templateRepository.findAllById(requests.mapNotNull { it.templateId }.toSet()).associateBy { it.id }
        val prepared = mutableListOf<PreparedShift>()
        val errors = mutableListOf<RowError>()
        requests.forEachIndexed { index, request ->
            try {
                prepared += prepareRow(request, users, templates)
            } catch (ex: BusinessException) {
                errors += RowError(index, ex.errorCode, ex.message ?: ex.errorCode.defaultMessage)
            }
        }
        if (errors.isEmpty()) errors += checkPrepared(prepared, now, excludeShiftId)
        return prepared to errors
    }

    private fun prepareRow(request: CreateShiftRequest, users: Map<Long?, User>, templates: Map<Long?, ShiftTemplate>): PreparedShift {
        val userId = request.userId ?: throw validation("userId", "Nhân viên là bắt buộc")
        val workDate = request.workDate ?: throw validation("workDate", "Ngày làm việc là bắt buộc")
        val user = users[userId]?.takeIf(this::isAssignable) ?: throw BusinessException(ErrorCode.SHIFT_USER_NOT_ASSIGNABLE)

        val templateId = request.templateId
        val name: String
        val start: LocalTime
        val end: LocalTime
        if (templateId != null) {
            if (request.shiftName != null || request.startTime != null || request.endTime != null) {
                throw validation("templateId", "Chọn mẫu ca hoặc nhập giờ riêng, không dùng cả hai")
            }
            val template = templates[templateId] ?: throw ResourceNotFoundException("mẫu ca", templateId)
            if (!template.active) throw BusinessException(ErrorCode.SHIFT_TEMPLATE_INACTIVE)
            name = template.name
            start = template.startTime
            end = template.endTime
        } else {
            name = ShiftGuards.optionalText(request.shiftName)?.replace(Regex("\\s+"), " ") ?: throw validation("shiftName", "Tên ca là bắt buộc")
            start = (request.startTime ?: throw validation("startTime", "Giờ bắt đầu là bắt buộc")).withSecond(0).withNano(0)
            end = (request.endTime ?: throw validation("endTime", "Giờ kết thúc là bắt buộc")).withSecond(0).withNano(0)
            if (start == end) throw validation("endTime", "Giờ kết thúc phải khác giờ bắt đầu")
        }
        return PreparedShift(
            userId = userId, userName = user.fullName, workDate = workDate, templateId = templateId, shiftName = name,
            startTime = start, endTime = end, window = ShiftTimes.window(workDate, start, end, BusinessTime.ZONE),
            dutyRole = request.dutyRole, note = ShiftGuards.optionalText(request.note),
        )
    }

    /** Ca chưa kết thúc (Q8) và không chồng giờ - với DB và giữa các dòng trong cùng lô. Trả lỗi theo chỉ số dòng. */
    private fun checkPrepared(rows: List<PreparedShift>, now: OffsetDateTime, excludeShiftId: Long = NO_SHIFT): List<RowError> {
        val errors = mutableListOf<RowError>()
        rows.forEachIndexed { index, row ->
            if (!row.window.endAt.isAfter(now)) {
                errors += RowError(index, ErrorCode.SHIFT_ALREADY_ENDED, "Ca ${label(row)} đã kết thúc, không thể xếp")
                return@forEachIndexed
            }
            val clash = shiftRepository.findOverlapping(row.userId, row.window.startAt, row.window.endAt, excludeShiftId, ShiftGuards.OVERLAP_STATUSES)
            if (clash.isNotEmpty()) {
                val c = clash.first()
                errors += RowError(index, ErrorCode.SHIFT_OVERLAP, "${row.userName} đã có ca ${c.shiftName} (${c.startTime}-${c.endTime} ngày ${c.workDate}) trùng giờ với ca ${label(row)}")
                return@forEachIndexed
            }
            val earlier = rows.subList(0, index).firstOrNull { it.userId == row.userId && it.window.startAt < row.window.endAt && it.window.endAt > row.window.startAt }
            if (earlier != null) {
                errors += RowError(index, ErrorCode.SHIFT_OVERLAP, "${row.userName}: ca ${label(row)} trùng giờ với ca ${label(earlier)} trong cùng danh sách")
            }
        }
        return errors
    }

    private fun label(row: PreparedShift) = "${row.shiftName} ${row.startTime}-${row.endTime} ngày ${row.workDate}"

    private fun insertAll(actorId: Long, rows: List<PreparedShift>): List<StaffShift> = rows.map { row ->
        val shift = StaffShift(
            userId = row.userId, workDate = row.workDate, shiftName = row.shiftName, startTime = row.startTime, endTime = row.endTime,
            startAt = row.window.startAt, endAt = row.window.endAt, createdBy = actorId,
        ).apply {
            templateId = row.templateId
            dutyRole = row.dutyRole
            note = row.note
        }
        val saved = shiftRepository.saveAndFlush(shift) // lỗi 23P01 khi ghi đồng thời được DatabaseErrorTranslator đổi thành SHIFT_OVERLAP
        audit(actorId, ShiftAuditActions.SHIFT_CREATED, saved, before = null)
        publish(ShiftChangeKind.CREATED, saved)
        saved
    }

    /** Toàn-bộ-hoặc-không (Q9): một dòng lỗi thì không ghi dòng nào, trả danh sách lỗi theo dòng. */
    private fun throwRowErrors(errors: List<RowError>) {
        if (errors.isEmpty()) return
        val code = errors.map { it.code }.distinct().singleOrNull() ?: ErrorCode.VALIDATION_FAILED
        throw BusinessException(
            code, "Có ${errors.size} ca không hợp lệ, không ca nào được tạo",
            details = errors.map { ErrorDetail("items[${it.index}]", it.message) },
        )
    }

    private fun snapshot(s: StaffShift): Map<String, Any?> = mapOf(
        "userId" to s.userId, "workDate" to s.workDate, "templateId" to s.templateId, "shiftName" to s.shiftName,
        "startAt" to s.startAt, "endAt" to s.endAt, "dutyRole" to s.dutyRole, "status" to s.status,
        "checkInAt" to s.checkInAt, "checkOutAt" to s.checkOutAt, "openingCash" to s.openingCash, "autoCheckedOut" to s.autoCheckedOut,
    )

    private fun audit(actorId: Long, action: String, shift: StaffShift, before: Map<String, Any?>?, reason: String? = null) {
        auditService.record(
            AuditActor.User(actorId),
            AuditEvent(action, ShiftAuditEntityTypes.STAFF_SHIFTS, shift.id, oldValue = before, newValue = snapshot(shift), reason = reason),
        )
    }

    private fun publish(kind: ShiftChangeKind, shift: StaffShift) {
        events.publishEvent(ShiftChangedEvent(kind, requireNotNull(shift.id), shift.userId, shift.status))
    }

    private fun validation(field: String, message: String) =
        BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail(field, message)))

    private companion object {
        /** findOverlapping dùng -1 nghĩa là không loại ca nào. */
        const val NO_SHIFT = -1L
    }
}
