package com.qrorder.shift.domain

/** SCHEDULED -> CHECKED_IN -> COMPLETED; SCHEDULED -> ABSENT | CANCELLED (ck_staff_shifts_status). */
enum class StaffShiftStatus { SCHEDULED, CHECKED_IN, COMPLETED, ABSENT, CANCELLED }

/** Vai trò trực ca - chỉ để hiển thị, KHÔNG quyết định quyền chốt ca (Q7: quyền chốt ca theo PAYMENT_PROCESS). */
enum class DutyRole { CASHIER, SERVER, KITCHEN, SUPERVISOR }

/** PENDING_REVIEW -> APPROVED | FLAGGED; FLAGGED -> APPROVED (một lần, kèm giải trình). APPROVED là trạng thái cuối. */
enum class HandoverStatus { PENDING_REVIEW, APPROVED, FLAGGED }
