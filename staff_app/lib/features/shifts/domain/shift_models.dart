import '../../../core/util/json_utils.dart';

T? _parseEnum<T>(Iterable<T> values, String Function(T) name, Object? raw) {
  final text = asStringOrNull(raw);
  for (final value in values) {
    if (name(value) == text) return value;
  }
  return null;
}

/// Trạng thái chấm công của một ca (backend `StaffShiftStatus`).
enum ShiftStatus {
  scheduled('SCHEDULED', 'Chưa vào ca'),
  checkedIn('CHECKED_IN', 'Đang làm'),
  completed('COMPLETED', 'Đã kết thúc'),
  absent('ABSENT', 'Vắng mặt'),
  cancelled('CANCELLED', 'Đã hủy');

  const ShiftStatus(this.apiName, this.label);

  final String apiName;
  final String label;

  static ShiftStatus? parse(Object? raw) =>
      _parseEnum(ShiftStatus.values, (e) => e.apiName, raw);
}

/// Vai trò trực ca (backend `DutyRole`), chỉ để hiển thị.
enum DutyRole {
  cashier('CASHIER', 'Thu ngân'),
  server('SERVER', 'Phục vụ'),
  kitchen('KITCHEN', 'Bếp'),
  supervisor('SUPERVISOR', 'Giám sát');

  const DutyRole(this.apiName, this.label);

  final String apiName;
  final String label;

  static DutyRole? parse(Object? raw) =>
      _parseEnum(DutyRole.values, (e) => e.apiName, raw);
}

/// Trạng thái duyệt biên bản chốt ca (backend `HandoverStatus`).
enum HandoverStatus {
  pendingReview('PENDING_REVIEW', 'Chờ duyệt'),
  approved('APPROVED', 'Đã duyệt'),
  flagged('FLAGGED', 'Bị đánh dấu');

  const HandoverStatus(this.apiName, this.label);

  final String apiName;
  final String label;

  static HandoverStatus? parse(Object? raw) =>
      _parseEnum(HandoverStatus.values, (e) => e.apiName, raw);
}

/// Tóm tắt biên bản chốt ca đính kèm ca (backend `HandoverSummary`).
class HandoverSummary {
  const HandoverSummary({
    required this.id,
    required this.status,
    required this.closingCash,
    required this.variance,
    this.submittedAt,
  });

  factory HandoverSummary.fromJson(Map<String, dynamic> json) {
    final id = asIntOrNull(json['id']);
    final status = HandoverStatus.parse(json['status']);
    if (id == null || status == null) {
      throw const FormatException('Biên bản chốt ca không hợp lệ.');
    }
    return HandoverSummary(
      id: id,
      status: status,
      closingCash: asInt(json['closingCash']),
      variance: asInt(json['variance']),
      submittedAt: asDateTime(json['submittedAt']),
    );
  }

  final int id;
  final HandoverStatus status;
  final int closingCash;

  /// Dương là thừa, âm là thiếu.
  final int variance;
  final DateTime? submittedAt;
}

/// Một ca làm của nhân viên (backend `StaffShiftResponse`).
class StaffShift {
  const StaffShift({
    required this.id,
    required this.userId,
    required this.workDate,
    required this.shiftName,
    required this.startTime,
    required this.endTime,
    required this.overnight,
    required this.startAt,
    required this.endAt,
    required this.status,
    required this.autoCheckedOut,
    required this.version,
    this.userFullName,
    this.dutyRole,
    this.note,
    this.checkInAt,
    this.checkOutAt,
    this.lateMinutes,
    this.openingCash,
    this.cancelReason,
    this.handover,
  });

  /// Ném [FormatException] nếu thiếu trường bắt buộc (id, thời điểm, trạng thái).
  factory StaffShift.fromJson(Map<String, dynamic> json) {
    final id = asIntOrNull(json['id']);
    final startAt = asDateTime(json['startAt']);
    final endAt = asDateTime(json['endAt']);
    final status = ShiftStatus.parse(json['status']);
    if (id == null || startAt == null || endAt == null || status == null) {
      throw const FormatException('Ca làm không hợp lệ.');
    }
    final handoverRaw = json['handover'];
    return StaffShift(
      id: id,
      userId: asInt(json['userId']),
      userFullName: asStringOrNull(json['userFullName']),
      workDate: asString(json['workDate']),
      shiftName: asString(json['shiftName']),
      startTime: asString(json['startTime']),
      endTime: asString(json['endTime']),
      overnight: asBool(json['overnight']),
      startAt: startAt,
      endAt: endAt,
      dutyRole: DutyRole.parse(json['dutyRole']),
      note: asStringOrNull(json['note']),
      status: status,
      checkInAt: asDateTime(json['checkInAt']),
      checkOutAt: asDateTime(json['checkOutAt']),
      lateMinutes: asIntOrNull(json['lateMinutes']),
      openingCash: asIntOrNull(json['openingCash']),
      autoCheckedOut: asBool(json['autoCheckedOut']),
      cancelReason: asStringOrNull(json['cancelReason']),
      handover: handoverRaw is Map
          ? HandoverSummary.fromJson(asMap(handoverRaw))
          : null,
      version: asInt(json['version']),
    );
  }

  final int id;
  final int userId;
  final String? userFullName;

  /// `yyyy-MM-dd` (ngày làm việc theo múi giờ nhà hàng).
  final String workDate;
  final String shiftName;

  /// `HH:mm`.
  final String startTime;
  final String endTime;
  final bool overnight;
  final DateTime startAt;
  final DateTime endAt;
  final DutyRole? dutyRole;
  final String? note;
  final ShiftStatus status;
  final DateTime? checkInAt;
  final DateTime? checkOutAt;
  final int? lateMinutes;
  final int? openingCash;
  final bool autoCheckedOut;
  final String? cancelReason;
  final HandoverSummary? handover;
  final int version;

  bool get hasHandover => handover != null;
}

/// Phản hồi `GET /shifts/my`.
class MyShifts {
  const MyShifts({
    required this.shifts,
    required this.cashier,
    required this.requireCheckinCode,
    required this.serverTime,
    this.suggestedOpeningCash,
  });

  factory MyShifts.fromJson(Map<String, dynamic> json) {
    final serverTime = asDateTime(json['serverTime']);
    if (serverTime == null) {
      throw const FormatException('Thiếu serverTime.');
    }
    return MyShifts(
      shifts: asMapList(json['shifts']).map(StaffShift.fromJson).toList(),
      cashier: asBool(json['cashier']),
      suggestedOpeningCash: asIntOrNull(json['suggestedOpeningCash']),
      requireCheckinCode: asBool(json['requireCheckinCode']),
      serverTime: serverTime,
    );
  }

  final List<StaffShift> shifts;

  /// Người dùng đang giữ quyền PAYMENT_PROCESS (hoặc MANAGER): phải chốt ca khi ra ca.
  final bool cashier;

  /// Gợi ý tiền đầu ca = tiền cuối ca của biên bản gần nhất.
  final int? suggestedOpeningCash;

  /// Nhà hàng bật bắt buộc quét/nhập mã QR chấm công khi Vào ca.
  final bool requireCheckinCode;

  /// Giờ máy chủ: dùng để tính trạng thái nút, tránh lệch đồng hồ thiết bị.
  final DateTime serverTime;
}

/// Phản hồi `GET /shifts/{id}/handover-preview` (số liệu tạm tính trước khi chốt).
class HandoverPreview {
  const HandoverPreview({
    required this.staffShiftId,
    required this.windowFrom,
    required this.windowTo,
    required this.cashSales,
    required this.transferSales,
    required this.cardSales,
    required this.otherSales,
    required this.totalSales,
    required this.cashRefunds,
    required this.paymentCount,
    required this.pendingTransactions,
    required this.canSubmit,
    required this.alreadySubmitted,
    this.openingCash,
    this.expectedCash,
  });

  factory HandoverPreview.fromJson(Map<String, dynamic> json) {
    final shiftId = asIntOrNull(json['staffShiftId']);
    final from = asDateTime(json['windowFrom']);
    final to = asDateTime(json['windowTo']);
    if (shiftId == null || from == null || to == null) {
      throw const FormatException('Số liệu chốt ca không hợp lệ.');
    }
    return HandoverPreview(
      staffShiftId: shiftId,
      windowFrom: from,
      windowTo: to,
      openingCash: asIntOrNull(json['openingCash']),
      cashSales: asInt(json['cashSales']),
      transferSales: asInt(json['transferSales']),
      cardSales: asInt(json['cardSales']),
      otherSales: asInt(json['otherSales']),
      totalSales: asInt(json['totalSales']),
      cashRefunds: asInt(json['cashRefunds']),
      paymentCount: asInt(json['paymentCount']),
      expectedCash: asIntOrNull(json['expectedCash']),
      pendingTransactions: asInt(json['pendingTransactions']),
      canSubmit: asBool(json['canSubmit']),
      alreadySubmitted: asBool(json['alreadySubmitted']),
    );
  }

  final int staffShiftId;
  final DateTime windowFrom;
  final DateTime windowTo;
  final int? openingCash;
  final int cashSales;
  final int transferSales;
  final int cardSales;
  final int otherSales;
  final int totalSales;
  final int cashRefunds;
  final int paymentCount;

  /// Null khi chưa có tiền đầu ca (chưa Vào ca hoặc chưa nhập).
  final int? expectedCash;

  /// Số giao dịch thu/hoàn còn PENDING của chính người này: chặn chốt ca.
  final int pendingTransactions;
  final bool canSubmit;
  final bool alreadySubmitted;
}

/// Biên bản chốt ca vừa gửi (backend `ShiftHandoverResponse`).
class ShiftHandover {
  const ShiftHandover({
    required this.id,
    required this.staffShiftId,
    required this.openingCash,
    required this.cashSales,
    required this.transferSales,
    required this.cardSales,
    required this.otherSales,
    required this.totalSales,
    required this.cashRefunds,
    required this.paymentCount,
    required this.expectedCash,
    required this.closingCash,
    required this.variance,
    required this.exceedsTolerance,
    required this.status,
    this.note,
    this.submittedAt,
  });

  factory ShiftHandover.fromJson(Map<String, dynamic> json) {
    final id = asIntOrNull(json['id']);
    final status = HandoverStatus.parse(json['status']);
    if (id == null || status == null) {
      throw const FormatException('Biên bản chốt ca không hợp lệ.');
    }
    return ShiftHandover(
      id: id,
      staffShiftId: asInt(json['staffShiftId']),
      openingCash: asInt(json['openingCash']),
      cashSales: asInt(json['cashSales']),
      transferSales: asInt(json['transferSales']),
      cardSales: asInt(json['cardSales']),
      otherSales: asInt(json['otherSales']),
      totalSales: asInt(json['totalSales']),
      cashRefunds: asInt(json['cashRefunds']),
      paymentCount: asInt(json['paymentCount']),
      expectedCash: asInt(json['expectedCash']),
      closingCash: asInt(json['closingCash']),
      variance: asInt(json['variance']),
      exceedsTolerance: asBool(json['exceedsTolerance']),
      note: asStringOrNull(json['note']),
      status: status,
      submittedAt: asDateTime(json['submittedAt']),
    );
  }

  final int id;
  final int staffShiftId;
  final int openingCash;
  final int cashSales;
  final int transferSales;
  final int cardSales;
  final int otherSales;
  final int totalSales;
  final int cashRefunds;
  final int paymentCount;
  final int expectedCash;
  final int closingCash;

  /// Dương là thừa, âm là thiếu.
  final int variance;
  final bool exceedsTolerance;
  final String? note;
  final HandoverStatus status;
  final DateTime? submittedAt;
}
