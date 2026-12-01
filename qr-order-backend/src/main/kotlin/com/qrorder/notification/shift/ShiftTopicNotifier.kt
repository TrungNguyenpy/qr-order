package com.qrorder.notification.shift

import com.qrorder.notification.websocket.StompTopicAuthorizer
import com.qrorder.shift.event.HandoverChangeKind
import com.qrorder.shift.event.HandoverChangedEvent
import com.qrorder.shift.event.ShiftChangeKind
import com.qrorder.shift.event.ShiftChangedEvent
import org.slf4j.LoggerFactory
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.time.Clock
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong

/** Tín hiệu đổi lịch/chấm công (không chứa tiền). */
data class ShiftTopicMessage(
    val eventId: Long,
    val type: String,
    val change: ShiftChangeKind,
    val shiftId: Long,
    val userId: Long,
    val status: String,
    val occurredAt: String,
) {
    companion object {
        const val TYPE = "SHIFT_CHANGED"
    }
}

/** Tín hiệu có phiếu chốt ca mới / đã duyệt / đã đánh dấu (không chứa tiền). */
data class HandoverTopicMessage(
    val eventId: Long,
    val type: String,
    val change: HandoverChangeKind,
    val handoverId: Long,
    val shiftId: Long,
    val userId: Long,
    val status: String,
    val occurredAt: String,
) {
    companion object {
        const val TYPE = "HANDOVER_CHANGED"
    }
}

/**
 * Đẩy tín hiệu ca làm việc tới `/topic/shifts` (mọi nhân viên đã đăng nhập, kể cả ADMIN). SAU COMMIT; lỗi gửi chỉ ghi
 * cảnh báo, client tự đồng bộ lại bằng REST. Số liệu tiền chỉ lấy được qua REST có phân quyền.
 */
@Component
class ShiftTopicNotifier(
    private val messagingTemplate: SimpMessagingTemplate,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val sequence = AtomicLong(clock.millis())

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onShiftChanged(event: ShiftChangedEvent) = send(
        ShiftTopicMessage(
            eventId = sequence.incrementAndGet(), type = ShiftTopicMessage.TYPE, change = event.kind, shiftId = event.shiftId,
            userId = event.userId, status = event.status.name, occurredAt = Instant.now(clock).toString(),
        ),
    )

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onHandoverChanged(event: HandoverChangedEvent) = send(
        HandoverTopicMessage(
            eventId = sequence.incrementAndGet(), type = HandoverTopicMessage.TYPE, change = event.kind,
            handoverId = event.handoverId, shiftId = event.shiftId, userId = event.userId, status = event.status.name,
            occurredAt = Instant.now(clock).toString(),
        ),
    )

    private fun send(payload: Any) {
        try {
            messagingTemplate.convertAndSend(StompTopicAuthorizer.TOPIC_SHIFTS, payload)
        } catch (ex: Exception) {
            log.warn("Không gửi được sự kiện ca làm việc: {}", ex.message)
        }
    }
}
