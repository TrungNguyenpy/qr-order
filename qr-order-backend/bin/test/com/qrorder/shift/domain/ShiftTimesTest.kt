package com.qrorder.shift.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ShiftTimesTest {

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val date = LocalDate.of(2026, 12, 1)

    @Test
    fun `day shift stays within the work date`() {
        val w = ShiftTimes.window(date, LocalTime.of(6, 0), LocalTime.of(14, 0), zone)
        assertEquals(Instant.parse("2026-11-30T23:00:00Z"), w.startAt.toInstant())
        assertEquals(Instant.parse("2026-12-01T07:00:00Z"), w.endAt.toInstant())
        assertFalse(ShiftTimes.isOvernight(LocalTime.of(6, 0), LocalTime.of(14, 0)))
    }

    @Test
    fun `overnight shift ends on the next day and keeps the start date as work date`() {
        val w = ShiftTimes.window(date, LocalTime.of(23, 0), LocalTime.of(6, 0), zone)
        assertEquals(Instant.parse("2026-12-01T16:00:00Z"), w.startAt.toInstant())
        assertEquals(Instant.parse("2026-12-01T23:00:00Z"), w.endAt.toInstant())
        assertTrue(ShiftTimes.isOvernight(LocalTime.of(23, 0), LocalTime.of(6, 0)))
        assertEquals(date, ShiftTimes.workDateOf(w.startAt.toInstant(), zone))
    }

    @Test
    fun `equal start and end is rejected`() {
        assertThrows<IllegalArgumentException> { ShiftTimes.window(date, LocalTime.of(8, 0), LocalTime.of(8, 0), zone) }
    }

    @Test
    fun `work date is computed in the business zone, not UTC`() {
        // 2026-11-30T20:00Z = 03:00 ngày 01/12 giờ Việt Nam.
        assertEquals(date, ShiftTimes.workDateOf(Instant.parse("2026-11-30T20:00:00Z"), zone))
    }
}

class CheckInPolicyTest {

    private val start = Instant.parse("2026-12-01T01:00:00Z")
    private val end = Instant.parse("2026-12-01T09:00:00Z")

    private fun eval(now: String, early: Long = 30) = CheckInPolicy.evaluate(Instant.parse(now), start, end, early)

    @Test
    fun `too early before the allowed window`() {
        assertEquals(CheckInDecision.TOO_EARLY, eval("2026-12-01T00:29:59Z"))
    }

    @Test
    fun `allowed from early minutes before start, at start and when late`() {
        assertEquals(CheckInDecision.OK, eval("2026-12-01T00:30:00Z"))
        assertEquals(CheckInDecision.OK, eval("2026-12-01T01:00:00Z"))
        assertEquals(CheckInDecision.OK, eval("2026-12-01T08:59:59Z"))
    }

    @Test
    fun `ended at and after the end time`() {
        assertEquals(CheckInDecision.ENDED, eval("2026-12-01T09:00:00Z"))
        assertEquals(CheckInDecision.ENDED, eval("2026-12-01T12:00:00Z"))
    }

    @Test
    fun `zero early minutes means not before start`() {
        assertEquals(CheckInDecision.TOO_EARLY, eval("2026-12-01T00:59:59Z", early = 0))
        assertEquals(CheckInDecision.OK, eval("2026-12-01T01:00:00Z", early = 0))
    }

    @Test
    fun `late minutes never negative`() {
        assertEquals(0, CheckInPolicy.lateMinutes(Instant.parse("2026-12-01T00:40:00Z"), start))
        assertEquals(0, CheckInPolicy.lateMinutes(start, start))
        assertEquals(17, CheckInPolicy.lateMinutes(Instant.parse("2026-12-01T01:17:30Z"), start))
    }
}
