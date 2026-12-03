import '../../../core/config/app_config.dart';
import '../../../core/util/format.dart';
import 'shift_models.dart';

/// Quy tắc hiển thị/hành động của ca, thuần và kiểm thử được. Backend luôn là
/// nguồn quyết định cuối; các hàm này chỉ để bật/tắt nút và nhắc người dùng.
class ShiftRules {
  const ShiftRules._();

  /// Thời điểm bắt đầu cho phép Vào ca (Q2: sớm tối đa [earlyMinutes] phút).
  static DateTime checkInOpensAt(
    StaffShift shift, {
    int earlyMinutes = AppConfig.shiftCheckInEarlyMinutes,
  }) => shift.startAt.subtract(Duration(minutes: earlyMinutes));

  /// Có thể bấm Vào ca: ca còn `SCHEDULED`, đã tới cửa sổ mở và chưa hết giờ ca.
  static bool canCheckIn(
    StaffShift shift,
    DateTime now, {
    int earlyMinutes = AppConfig.shiftCheckInEarlyMinutes,
  }) =>
      shift.status == ShiftStatus.scheduled &&
      !now.isBefore(checkInOpensAt(shift, earlyMinutes: earlyMinutes)) &&
      now.isBefore(shift.endAt);

  /// Ca quá giờ kết thúc mà chưa Vào ca: chỉ Quản lý mới chỉnh được (Q2).
  static bool isMissed(StaffShift shift, DateTime now) =>
      shift.status == ShiftStatus.scheduled && !now.isBefore(shift.endAt);

  /// Cần chốt ca (nộp biên bản) khi ra ca: thu ngân đang làm và chưa có biên bản (Q7).
  static bool mustHandover(StaffShift shift, {required bool cashier}) =>
      cashier && shift.status == ShiftStatus.checkedIn && !shift.hasHandover;

  /// Ra ca thường (không cần biên bản): đang làm và không phải thu ngân.
  static bool canPlainCheckOut(StaffShift shift, {required bool cashier}) =>
      shift.status == ShiftStatus.checkedIn && !cashier;

  /// Ca đang làm (nếu có) trong danh sách, theo giờ bắt đầu sớm nhất.
  static StaffShift? activeShift(List<StaffShift> shifts) {
    final active = shifts
        .where((s) => s.status == ShiftStatus.checkedIn)
        .toList()
      ..sort((a, b) => a.startAt.compareTo(b.startAt));
    return active.isEmpty ? null : active.first;
  }

  /// Sắp xếp để hiển thị: ca đang làm trước, rồi theo giờ bắt đầu tăng dần;
  /// ca đã hủy xuống cuối.
  static List<StaffShift> sortForDisplay(List<StaffShift> shifts) {
    int rank(StaffShift s) {
      switch (s.status) {
        case ShiftStatus.checkedIn:
          return 0;
        case ShiftStatus.scheduled:
          return 1;
        case ShiftStatus.completed:
        case ShiftStatus.absent:
          return 2;
        case ShiftStatus.cancelled:
          return 3;
      }
    }

    final sorted = List<StaffShift>.of(shifts)
      ..sort((a, b) {
        final byRank = rank(a).compareTo(rank(b));
        return byRank != 0 ? byRank : a.startAt.compareTo(b.startAt);
      });
    return sorted;
  }

  /// `07:00 - 15:00`.
  static String timeRange(StaffShift shift) =>
      '${shift.startTime} - ${shift.endTime}${shift.overnight ? ' (+1 ngày)' : ''}';

  /// Dòng gợi ý dưới tên ca theo trạng thái; null nếu không cần.
  static String? hint(StaffShift shift, DateTime now) {
    switch (shift.status) {
      case ShiftStatus.scheduled:
        if (isMissed(shift, now)) {
          return 'Ca đã qua giờ kết thúc, liên hệ Quản lý để chỉnh chấm công.';
        }
        if (canCheckIn(shift, now)) return null;
        return 'Mở Vào ca lúc ${formatClock(checkInOpensAt(shift))}.';
      case ShiftStatus.checkedIn:
        final at = shift.checkInAt;
        final late = shift.lateMinutes ?? 0;
        final base = at == null ? 'Đang làm' : 'Vào ca ${formatClock(at)}';
        return late > 0 ? '$base · trễ $late phút' : base;
      case ShiftStatus.completed:
        final out = shift.checkOutAt;
        final base = out == null ? 'Đã kết thúc' : 'Ra ca ${formatClock(out)}';
        return shift.autoCheckedOut ? '$base (hệ thống tự ra ca)' : base;
      case ShiftStatus.absent:
        return 'Quản lý đã ghi nhận vắng mặt.';
      case ShiftStatus.cancelled:
        return shift.cancelReason;
    }
  }

  /// Mã chấm công hợp lệ phía client: đúng 6 chữ số, hoặc payload
  /// `QRORDER-CHECKIN:<6 số>` dán từ mã QR (backend chấp nhận cả hai).
  /// Trả mã 6 số đã chuẩn hóa, hoặc null nếu không hợp lệ.
  static String? normalizeCheckinCode(String input) {
    var text = input.trim();
    const prefix = 'QRORDER-CHECKIN:';
    if (text.toUpperCase().startsWith(prefix)) {
      text = text.substring(prefix.length).trim();
    }
    return RegExp(r'^\d{6}$').hasMatch(text) ? text : null;
  }

  /// Chênh lệch tiền mặt: `closing - expected` (dương là thừa, âm là thiếu).
  static int variance({required int closingCash, required int expectedCash}) =>
      closingCash - expectedCash;

  /// Phân tích số tiền nhập tay (chữ số, cho phép dấu `.`/`,`/khoảng trắng ngăn
  /// cách nghìn). Trả null nếu trống hoặc không phải số nguyên không âm.
  static int? parseMoney(String input) {
    final cleaned = input.replaceAll(RegExp(r'[\s.,]'), '');
    if (cleaned.isEmpty || !RegExp(r'^\d{1,12}$').hasMatch(cleaned)) return null;
    return int.parse(cleaned);
  }
}
