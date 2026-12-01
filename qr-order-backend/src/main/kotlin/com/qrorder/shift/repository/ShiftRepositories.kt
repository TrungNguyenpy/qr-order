package com.qrorder.shift.repository

import com.qrorder.auth.domain.User
import com.qrorder.auth.domain.UserRole
import com.qrorder.auth.domain.UserStatus
import com.qrorder.billing.domain.PaymentMethod
import com.qrorder.billing.domain.TransactionStatus
import com.qrorder.shift.domain.HandoverStatus
import com.qrorder.shift.domain.ShiftHandover
import com.qrorder.shift.domain.ShiftTemplate
import com.qrorder.shift.domain.StaffShift
import com.qrorder.shift.domain.StaffShiftStatus
import jakarta.persistence.LockModeType
import jakarta.persistence.criteria.Predicate
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

interface ShiftTemplateRepository : JpaRepository<ShiftTemplate, Long> {
    /** Tên mẫu ca duy nhất không phân biệt hoa thường (khớp ux_shift_templates_name_lower: lower(btrim(name))). */
    @Query("select count(t) > 0 from ShiftTemplate t where lower(trim(t.name)) = lower(:name)")
    fun existsByNameIgnoreCase(@Param("name") name: String): Boolean

    @Query("select count(t) > 0 from ShiftTemplate t where lower(trim(t.name)) = lower(:name) and t.id <> :id")
    fun existsByNameIgnoreCaseAndIdNot(@Param("name") name: String, @Param("id") id: Long): Boolean

    fun findAllByOrderByActiveDescStartTimeAscIdAsc(): List<ShiftTemplate>

    fun findAllByActiveTrueOrderByStartTimeAscIdAsc(): List<ShiftTemplate>
}

interface StaffShiftRepository : JpaRepository<StaffShift, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StaffShift s where s.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): StaffShift?

    fun findAllByWorkDateBetweenOrderByWorkDateAscStartAtAscIdAsc(from: LocalDate, to: LocalDate): List<StaffShift>

    fun findAllByUserIdAndWorkDateBetweenOrderByWorkDateAscStartAtAscIdAsc(userId: Long, from: LocalDate, to: LocalDate): List<StaffShift>

    /**
     * Ca còn hiệu lực (không CANCELLED/ABSENT) của nhân viên giao với [startAt, endAt), trừ ca [excludeId] (-1 = không loại).
     * Kiểm tra sớm để báo lỗi rõ; ràng buộc EXCLUDE ex_staff_shifts_no_overlap là hàng rào cuối khi ghi đồng thời.
     */
    @Query(
        "select s from StaffShift s where s.userId = :userId and s.status in :statuses " +
            "and s.startAt < :endAt and s.endAt > :startAt and s.id <> :excludeId order by s.startAt",
    )
    fun findOverlapping(
        @Param("userId") userId: Long,
        @Param("startAt") startAt: OffsetDateTime,
        @Param("endAt") endAt: OffsetDateTime,
        @Param("excludeId") excludeId: Long,
        @Param("statuses") statuses: Collection<StaffShiftStatus>,
    ): List<StaffShift>

    fun existsByUserIdAndStatus(userId: Long, status: StaffShiftStatus): Boolean

    /** Ca đang ở trạng thái [status] đã quá [cutoff] (so với giờ kết thúc ca): scheduler tự tan ca, danh sách quá hạn. */
    fun findByStatusAndEndAtBeforeOrderByEndAtAsc(status: StaffShiftStatus, cutoff: OffsetDateTime, pageable: Pageable): List<StaffShift>

    fun findAllByStatusAndEndAtBeforeOrderByEndAtAsc(status: StaffShiftStatus, cutoff: OffsetDateTime): List<StaffShift>
}

/** Tổng hợp doanh thu theo phương thức thanh toán trong khoảng thời gian (chốt ca). */
interface MethodTotal {
    val method: PaymentMethod
    val total: Long
    val cnt: Long
}

/**
 * Truy vấn tổng hợp số liệu chốt ca từ payment_transaction / refund_transaction (chỉ đọc, không đổi module billing).
 * Quy ước (Q5): thu ngân = `confirmed_by`, thời điểm = `confirmed_at`, chỉ giao dịch SUCCESS.
 */
interface ShiftRevenueRepository : Repository<ShiftHandover, Long> {

    @Query(
        "select p.method as method, coalesce(sum(p.amount), 0L) as total, count(p) as cnt " +
            "from PaymentTransaction p where p.status = :status and p.confirmedBy = :userId " +
            "and p.confirmedAt >= :from and p.confirmedAt <= :to group by p.method",
    )
    fun paymentTotalsByMethod(
        @Param("userId") userId: Long,
        @Param("from") from: OffsetDateTime,
        @Param("to") to: OffsetDateTime,
        @Param("status") status: TransactionStatus,
    ): List<MethodTotal>

    @Query(
        "select coalesce(sum(r.amount), 0L) from RefundTransaction r where r.status = :status and r.method = :method " +
            "and r.confirmedBy = :userId and r.confirmedAt >= :from and r.confirmedAt <= :to",
    )
    fun refundTotal(
        @Param("userId") userId: Long,
        @Param("from") from: OffsetDateTime,
        @Param("to") to: OffsetDateTime,
        @Param("status") status: TransactionStatus,
        @Param("method") method: PaymentMethod,
    ): Long

    @Query("select count(p) from PaymentTransaction p where p.createdBy = :userId and p.status = :status")
    fun countPaymentsByCreatorAndStatus(@Param("userId") userId: Long, @Param("status") status: TransactionStatus): Long

    @Query("select count(r) from RefundTransaction r where r.createdBy = :userId and r.status = :status")
    fun countRefundsByCreatorAndStatus(@Param("userId") userId: Long, @Param("status") status: TransactionStatus): Long
}

interface ShiftHandoverRepository : JpaRepository<ShiftHandover, Long>, JpaSpecificationExecutor<ShiftHandover> {
    fun findByStaffShiftId(staffShiftId: Long): ShiftHandover?

    fun findAllByStaffShiftIdIn(staffShiftIds: Collection<Long>): List<ShiftHandover>

    fun findByRequestId(requestId: UUID): ShiftHandover?

    /** Phiếu nộp gần nhất của cả quầy: tiền mặt cuối ca của người trước là gợi ý tiền đầu ca cho người sau. */
    fun findFirstByOrderBySubmittedAtDescIdDesc(): ShiftHandover?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from ShiftHandover h where h.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): ShiftHandover?

    fun countByStatus(status: HandoverStatus): Long
}

/** Tài khoản nhân viên để xếp ca (repository riêng của module shift, không sửa module auth). */
interface ShiftStaffRepository : Repository<User, Long> {
    fun findAllByStatusAndRoleInOrderByFullNameAscIdAsc(status: UserStatus, roles: Collection<UserRole>): List<User>

    fun findAllByIdIn(ids: Collection<Long>): List<User>

    fun findById(id: Long): User?
}

object ShiftHandoverSpecifications {
    /** Lọc phiếu theo khoảng thời gian nộp [from, to), trạng thái và người nộp (đều tùy chọn trừ khoảng thời gian). */
    fun of(from: OffsetDateTime, to: OffsetDateTime, status: HandoverStatus?, userId: Long?): Specification<ShiftHandover> =
        Specification { root, _, cb ->
            val predicates = mutableListOf<Predicate>()
            predicates += cb.greaterThanOrEqualTo(root.get<OffsetDateTime>("submittedAt"), from)
            predicates += cb.lessThan(root.get<OffsetDateTime>("submittedAt"), to)
            if (status != null) predicates += cb.equal(root.get<HandoverStatus>("status"), status)
            if (userId != null) predicates += cb.equal(root.get<Long>("userId"), userId)
            cb.and(*predicates.toTypedArray())
        }
}
