package com.qrorder.shift.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Quy đổi giờ ca sang mốc tuyệt đối (thuần, không phụ thuộc Spring để unit test).
 *
 * Quy ước trùng với `app.report.shifts` (ShiftCatalog): ca qua đêm khi `end <= start`, tính vào NGÀY BẮT ĐẦU ca
 * (work_date); mốc kết thúc là ngày hôm sau. Quy đổi theo múi giờ nghiệp vụ nên tự đúng cả khi múi giờ có DST.
 */
object ShiftTimes {

    /** Khoảng thời gian của một ca: [startAt, endAt). */
    data class Window(val startAt: OffsetDateTime, val endAt: OffsetDateTime)

    fun isOvernight(start: LocalTime, end: LocalTime): Boolean = !end.isAfter(start)

    fun window(workDate: LocalDate, start: LocalTime, end: LocalTime, zone: ZoneId): Window {
        require(start != end) { "Giờ bắt đầu và giờ kết thúc ca không được trùng nhau" }
        val endDate = if (isOvernight(start, end)) workDate.plusDays(1) else workDate
        return Window(
            ZonedDateTime.of(workDate, start, zone).toOffsetDateTime(),
            ZonedDateTime.of(endDate, end, zone).toOffsetDateTime(),
        )
    }

    /** Ngày làm việc (giờ nghiệp vụ) của một thời điểm. */
    fun workDateOf(instant: Instant, zone: ZoneId): LocalDate = instant.atZone(zone).toLocalDate()
}

/** Kết quả đánh giá thời điểm Vào ca. */
enum class CheckInDecision { OK, TOO_EARLY, ENDED }

/** Chính sách Vào ca (Q2): sớm tối đa [earlyMinutes] phút, muộn vẫn được tới hết giờ kết thúc ca. */
object CheckInPolicy {

    fun evaluate(now: Instant, startAt: Instant, endAt: Instant, earlyMinutes: Long): CheckInDecision = when {
        !now.isBefore(endAt) -> CheckInDecision.ENDED
        now.isBefore(startAt.minus(Duration.ofMinutes(earlyMinutes))) -> CheckInDecision.TOO_EARLY
        else -> CheckInDecision.OK
    }

    /** Số phút đi muộn (0 nếu vào đúng giờ hoặc sớm). */
    fun lateMinutes(checkInAt: Instant, startAt: Instant): Long =
        Duration.between(startAt, checkInAt).toMinutes().coerceAtLeast(0)
}
