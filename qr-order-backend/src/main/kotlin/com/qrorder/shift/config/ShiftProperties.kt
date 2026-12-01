package com.qrorder.shift.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Cấu hình chia ca & chốt ca (`app.shift.*`). Không hardcode trong code: đổi bằng application.yml / biến môi trường.
 *
 * - [checkInEarlyMinutes]: được Vào ca sớm tối đa bao nhiêu phút trước giờ bắt đầu (Q2); muộn thì vẫn được tới hết ca.
 * - [autoCloseGraceMinutes]: sau giờ kết thúc ca bao lâu thì scheduler tự Tan ca cho ca KHÔNG phải thu ngân (Q3).
 * - [autoCloseIntervalMs]: chu kỳ quét ca quá hạn.
 * - [overdueBatchSize]: số ca tối đa xử lý mỗi lượt quét.
 * - [handoverVarianceTolerance]: ngưỡng chênh lệch tiền mặt (VND) chỉ để cảnh báo trên giao diện, không tự đánh dấu (Q11).
 * - [checkinMaxAttemptsPerWindow] / [checkinAttemptWindowSeconds]: giới hạn số lần nhập mã chấm công của mỗi nhân viên
 *   (chặn dò mã 6 số).
 * - [maxRangeDays]: khoảng ngày tối đa của danh sách lịch / phiếu chốt ca; [bulkMaxItems]: số ca tối đa mỗi lần xếp hàng loạt.
 */
@ConfigurationProperties(prefix = "app.shift")
data class ShiftProperties(
    val checkInEarlyMinutes: Long = 30,
    val autoCloseGraceMinutes: Long = 120,
    val autoCloseIntervalMs: Long = 300_000,
    val overdueBatchSize: Int = 200,
    val handoverVarianceTolerance: Long = 0,
    val checkinMaxAttemptsPerWindow: Int = 10,
    val checkinAttemptWindowSeconds: Long = 300,
    val maxRangeDays: Int = 31,
    val bulkMaxItems: Int = 500,
) {
    init {
        require(checkInEarlyMinutes in 0..720) { "app.shift.check-in-early-minutes phải từ 0 đến 720" }
        require(autoCloseGraceMinutes in 0..2880) { "app.shift.auto-close-grace-minutes phải từ 0 đến 2880" }
        require(autoCloseIntervalMs >= 1_000) { "app.shift.auto-close-interval-ms phải >= 1000" }
        require(overdueBatchSize in 1..5000) { "app.shift.overdue-batch-size phải từ 1 đến 5000" }
        require(handoverVarianceTolerance >= 0) { "app.shift.handover-variance-tolerance phải >= 0" }
        require(checkinMaxAttemptsPerWindow >= 1) { "app.shift.checkin-max-attempts-per-window phải >= 1" }
        require(checkinAttemptWindowSeconds >= 1) { "app.shift.checkin-attempt-window-seconds phải >= 1" }
        require(maxRangeDays in 1..366) { "app.shift.max-range-days phải từ 1 đến 366" }
        require(bulkMaxItems in 1..5000) { "app.shift.bulk-max-items phải từ 1 đến 5000" }
    }
}
