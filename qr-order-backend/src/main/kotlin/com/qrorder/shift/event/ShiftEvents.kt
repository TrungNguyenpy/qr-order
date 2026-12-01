package com.qrorder.shift.event

import com.qrorder.shift.domain.HandoverStatus
import com.qrorder.shift.domain.StaffShiftStatus

/*
 * Domain Event nội bộ của module `shift`. Module `notification` nghe bằng @TransactionalEventListener(AFTER_COMMIT)
 * rồi đẩy STOMP tới `/topic/shifts`; transaction rollback thì không có thông báo nào.
 * Thông điệp KHÔNG chứa số tiền: client nhận tín hiệu rồi tải lại bằng REST theo quyền của mình.
 */

enum class ShiftChangeKind {
    CREATED, UPDATED, CANCELLED, MARKED_ABSENT, CHECKED_IN, CHECKED_OUT, AUTO_CHECKED_OUT, ADJUSTED,
}

enum class HandoverChangeKind { SUBMITTED, APPROVED, FLAGGED }

data class ShiftChangedEvent(
    val kind: ShiftChangeKind,
    val shiftId: Long,
    val userId: Long,
    val status: StaffShiftStatus,
)

data class HandoverChangedEvent(
    val kind: HandoverChangeKind,
    val handoverId: Long,
    val shiftId: Long,
    val userId: Long,
    val status: HandoverStatus,
)
