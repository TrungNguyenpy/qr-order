package com.qrorder.shift.service

import com.qrorder.common.audit.AuditActor
import com.qrorder.common.audit.AuditEvent
import com.qrorder.common.audit.AuditService
import com.qrorder.common.time.DbClock
import com.qrorder.shift.config.ShiftProperties
import com.qrorder.shift.domain.StaffShiftStatus
import com.qrorder.shift.event.ShiftChangeKind
import com.qrorder.shift.event.ShiftChangedEvent
import com.qrorder.shift.repository.ShiftStaffRepository
import com.qrorder.shift.repository.StaffShiftRepository
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration

/**
 * Tự tan ca (Q3): ca KHÔNG phải thu ngân vẫn CHECKED_IN sau `end_at + auto-close-grace-minutes` được đóng với
 * `check_out_at = end_at`, `auto_checked_out = true` (audit actor SYSTEM). Ca thu ngân (kể cả MANAGER) không bao giờ
 * tự đóng: thu ngân nộp phiếu muộn hoặc Manager dùng /adjust có lý do; ca đó hiện ở danh sách quá hạn.
 * Mỗi ca một transaction riêng (lỗi một ca không chặn các ca khác).
 */
@Service
class ShiftAutoCloseService(
    private val shiftRepository: StaffShiftRepository,
    private val staffRepository: ShiftStaffRepository,
    private val cashierPolicy: ShiftCashierPolicy,
    private val auditService: AuditService,
    private val dbClock: DbClock,
    private val properties: ShiftProperties,
    private val events: ApplicationEventPublisher,
    transactionManager: PlatformTransactionManager,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val tx = TransactionTemplate(transactionManager)

    /** Quét một lượt; trả số ca đã tự đóng. Test gọi trực tiếp (scheduling tắt trong profile test). */
    fun runOnce(): Int {
        val cutoff = tx.execute { dbClock.now().minus(Duration.ofMinutes(properties.autoCloseGraceMinutes)) } ?: return 0
        val candidates = tx.execute {
            shiftRepository.findAllByStatusAndEndAtBeforeOrderByEndAtAsc(StaffShiftStatus.CHECKED_IN, cutoff).mapNotNull { it.id }
        }.orEmpty()
        var closed = 0
        for (id in candidates) {
            try {
                if (tx.execute { closeOne(id, cutoff) } == true) closed++
            } catch (ex: Exception) {
                log.warn("Không tự tan ca được cho ca {}: {}", id, ex.message)
            }
        }
        if (closed > 0) log.info("Đã tự tan {} ca quá hạn", closed)
        return closed
    }

    private fun closeOne(id: Long, cutoff: java.time.OffsetDateTime): Boolean {
        val shift = shiftRepository.findByIdForUpdate(id) ?: return false
        // Nạp lại sau khi khóa: ca có thể đã tan/được chỉnh trong lúc chờ.
        if (shift.status != StaffShiftStatus.CHECKED_IN || !shift.endAt.isBefore(cutoff)) return false
        val user = staffRepository.findById(shift.userId) ?: return false
        if (cashierPolicy.isCashier(shift.userId, user.role)) return false

        val before = mapOf("status" to shift.status, "checkOutAt" to shift.checkOutAt, "autoCheckedOut" to shift.autoCheckedOut)
        shift.status = StaffShiftStatus.COMPLETED
        shift.checkOutAt = shift.endAt
        shift.autoCheckedOut = true
        val saved = shiftRepository.saveAndFlush(shift)
        auditService.record(
            AuditActor.System,
            AuditEvent(
                ShiftAuditActions.SHIFT_AUTO_CHECKED_OUT, ShiftAuditEntityTypes.STAFF_SHIFTS, id, oldValue = before,
                newValue = mapOf("status" to saved.status, "checkOutAt" to saved.checkOutAt, "autoCheckedOut" to true, "userId" to saved.userId),
            ),
        )
        events.publishEvent(ShiftChangedEvent(ShiftChangeKind.AUTO_CHECKED_OUT, id, saved.userId, saved.status))
        return true
    }
}

/** Chạy định kỳ khi bật scheduling (`app.scheduling.enabled`). Chu kỳ lấy từ `app.shift.auto-close-interval-ms`. */
@Component
class ShiftAutoCloseScheduler(private val service: ShiftAutoCloseService) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(
        fixedDelayString = "\${app.shift.auto-close-interval-ms:300000}",
        initialDelayString = "\${app.shift.auto-close-interval-ms:300000}",
    )
    fun scan() {
        try {
            service.runOnce()
        } catch (ex: Exception) {
            log.error("Quét ca quá hạn thất bại", ex)
        }
    }
}
