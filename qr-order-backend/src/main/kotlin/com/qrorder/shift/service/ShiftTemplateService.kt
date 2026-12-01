package com.qrorder.shift.service

import com.qrorder.common.api.ErrorDetail
import com.qrorder.common.audit.AuditActor
import com.qrorder.common.audit.AuditEvent
import com.qrorder.common.audit.AuditService
import com.qrorder.common.error.BusinessException
import com.qrorder.common.error.ErrorCode
import com.qrorder.common.error.ResourceNotFoundException
import com.qrorder.shift.domain.ShiftTemplate
import com.qrorder.shift.dto.ChangeShiftTemplateActiveRequest
import com.qrorder.shift.dto.CreateShiftTemplateRequest
import com.qrorder.shift.dto.ShiftTemplateResponse
import com.qrorder.shift.dto.UpdateShiftTemplateRequest
import com.qrorder.shift.repository.ShiftTemplateRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalTime

/**
 * Mẫu ca (Q1: ADMIN và MANAGER quản lý). Đổi/tắt mẫu KHÔNG ảnh hưởng ca đã xếp vì mỗi ca lưu ảnh chụp tên và giờ.
 * Tên duy nhất không phân biệt hoa thường: kiểm tra sớm ở đây, ràng buộc ux_shift_templates_name_lower là hàng rào cuối.
 */
@Service
class ShiftTemplateService(
    private val repository: ShiftTemplateRepository,
    private val mapper: ShiftViewMapper,
    private val auditService: AuditService,
) {
    @Transactional(readOnly = true)
    fun list(includeInactive: Boolean): List<ShiftTemplateResponse> =
        (if (includeInactive) repository.findAllByOrderByActiveDescStartTimeAscIdAsc() else repository.findAllByActiveTrueOrderByStartTimeAscIdAsc())
            .map(mapper::template)

    @Transactional
    fun create(actorId: Long, request: CreateShiftTemplateRequest): ShiftTemplateResponse {
        val name = cleanName(request.name)
        val (start, end) = cleanTimes(request.startTime, request.endTime)
        if (repository.existsByNameIgnoreCase(name)) throw BusinessException(ErrorCode.SHIFT_TEMPLATE_NAME_TAKEN)
        val saved = repository.saveAndFlush(ShiftTemplate(name = name, startTime = start, endTime = end, createdBy = actorId))
        auditService.record(
            AuditActor.User(actorId),
            AuditEvent(
                ShiftAuditActions.SHIFT_TEMPLATE_CREATED, ShiftAuditEntityTypes.SHIFT_TEMPLATES, saved.id,
                newValue = snapshot(saved),
            ),
        )
        return mapper.template(saved)
    }

    @Transactional
    fun update(actorId: Long, id: Long, request: UpdateShiftTemplateRequest): ShiftTemplateResponse {
        val template = find(id)
        ShiftGuards.requireVersion(request.version, template.version)
        val name = cleanName(request.name)
        val (start, end) = cleanTimes(request.startTime, request.endTime)
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) throw BusinessException(ErrorCode.SHIFT_TEMPLATE_NAME_TAKEN)
        val before = snapshot(template)
        template.name = name
        template.startTime = start
        template.endTime = end
        val saved = repository.saveAndFlush(template)
        auditService.record(
            AuditActor.User(actorId),
            AuditEvent(
                ShiftAuditActions.SHIFT_TEMPLATE_UPDATED, ShiftAuditEntityTypes.SHIFT_TEMPLATES, id,
                oldValue = before, newValue = snapshot(saved),
            ),
        )
        return mapper.template(saved)
    }

    @Transactional
    fun setActive(actorId: Long, id: Long, request: ChangeShiftTemplateActiveRequest): ShiftTemplateResponse {
        val template = find(id)
        ShiftGuards.requireVersion(request.version, template.version)
        val target = requireNotNull(request.active)
        if (template.active == target) return mapper.template(template) // idempotent: không đổi thì không ghi audit
        val before = snapshot(template)
        template.active = target
        val saved = repository.saveAndFlush(template)
        auditService.record(
            AuditActor.User(actorId),
            AuditEvent(
                if (target) ShiftAuditActions.SHIFT_TEMPLATE_ACTIVATED else ShiftAuditActions.SHIFT_TEMPLATE_DEACTIVATED,
                ShiftAuditEntityTypes.SHIFT_TEMPLATES, id, oldValue = before, newValue = snapshot(saved),
            ),
        )
        return mapper.template(saved)
    }

    private fun find(id: Long): ShiftTemplate = repository.findById(id).orElseThrow { ResourceNotFoundException("mẫu ca", id) }

    private fun cleanName(raw: String?): String {
        val name = raw?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
        if (name.isEmpty()) throw validation("name", "Tên ca là bắt buộc")
        if (name.length > 100) throw validation("name", "Tên ca tối đa 100 ký tự")
        return name
    }

    private fun cleanTimes(start: LocalTime?, end: LocalTime?): Pair<LocalTime, LocalTime> {
        if (start == null) throw validation("startTime", "Giờ bắt đầu là bắt buộc")
        if (end == null) throw validation("endTime", "Giờ kết thúc là bắt buộc")
        val s = start.withSecond(0).withNano(0)
        val e = end.withSecond(0).withNano(0)
        if (s == e) throw validation("endTime", "Giờ kết thúc phải khác giờ bắt đầu")
        return s to e
    }

    private fun validation(field: String, message: String) =
        BusinessException(ErrorCode.VALIDATION_FAILED, details = listOf(ErrorDetail(field, message)))

    private fun snapshot(t: ShiftTemplate): Map<String, Any?> =
        mapOf("name" to t.name, "startTime" to t.startTime.toString(), "endTime" to t.endTime.toString(), "active" to t.active)
}
