import 'package:flutter_test/flutter_test.dart';
import 'package:staff_app/core/network/api_paths.dart';
import 'package:staff_app/features/shifts/application/shift_providers.dart';
import 'package:staff_app/features/shifts/domain/shift_models.dart';
import 'package:staff_app/features/shifts/domain/shift_rules.dart';

import '../support/fakes.dart';

Map<String, dynamic> _shiftJson({
  Object? id = 10,
  String status = 'SCHEDULED',
  Object? handover,
}) => <String, dynamic>{
  'id': id,
  'userId': 1,
  'userFullName': 'Nguyễn Văn A',
  'userRole': 'STAFF',
  'workDate': '2026-12-02',
  'templateId': 3,
  'shiftName': 'Ca Sáng',
  'startTime': '08:00',
  'endTime': '16:00',
  'overnight': false,
  'startAt': '2026-12-02T08:00:00+07:00',
  'endAt': '2026-12-02T16:00:00+07:00',
  'dutyRole': 'CASHIER',
  'note': null,
  'status': status,
  'checkInAt': null,
  'checkOutAt': null,
  'lateMinutes': null,
  'openingCash': null,
  'autoCheckedOut': false,
  'cancelReason': null,
  'cancelledAt': null,
  'handover': handover,
  'version': 2,
};

void main() {
  group('Parse JSON', () {
    test('StaffShift đọc đủ trường, thời điểm có offset', () {
      final shift = StaffShift.fromJson(_shiftJson());
      expect(shift.id, 10);
      expect(shift.status, ShiftStatus.scheduled);
      expect(shift.dutyRole, DutyRole.cashier);
      expect(shift.startAt.toUtc(), DateTime.utc(2026, 12, 2, 1));
      expect(shift.endAt.toUtc(), DateTime.utc(2026, 12, 2, 9));
      expect(shift.handover, isNull);
      expect(shift.version, 2);
    });

    test('StaffShift kèm tóm tắt biên bản', () {
      final shift = StaffShift.fromJson(
        _shiftJson(
          status: 'COMPLETED',
          handover: <String, dynamic>{
            'id': 5,
            'status': 'FLAGGED',
            'closingCash': 1500000,
            'variance': -50000,
            'submittedAt': '2026-12-02T16:05:00+07:00',
          },
        ),
      );
      expect(shift.hasHandover, isTrue);
      expect(shift.handover!.status, HandoverStatus.flagged);
      expect(shift.handover!.variance, -50000);
    });

    test('StaffShift thiếu id hoặc trạng thái lạ là lỗi định dạng', () {
      expect(
        () => StaffShift.fromJson(_shiftJson(id: null)),
        throwsA(isA<FormatException>()),
      );
      expect(
        () => StaffShift.fromJson(_shiftJson(status: 'KHONG_BIET')),
        throwsA(isA<FormatException>()),
      );
    });

    test('MyShifts đọc danh sách, cờ thu ngân và mã chấm công', () {
      final data = MyShifts.fromJson(<String, dynamic>{
        'shifts': <dynamic>[_shiftJson(), 'rác'],
        'cashier': true,
        'suggestedOpeningCash': 700000,
        'requireCheckinCode': true,
        'serverTime': '2026-12-02T08:00:00+07:00',
      });
      expect(data.shifts, hasLength(1));
      expect(data.cashier, isTrue);
      expect(data.suggestedOpeningCash, 700000);
      expect(data.requireCheckinCode, isTrue);
      expect(() => MyShifts.fromJson(<String, dynamic>{}), throwsFormatException);
    });

    test('HandoverPreview: expectedCash có thể null khi chưa có tiền đầu ca', () {
      final preview = HandoverPreview.fromJson(<String, dynamic>{
        'staffShiftId': 10,
        'windowFrom': '2026-12-02T08:00:00+07:00',
        'windowTo': '2026-12-02T16:00:00+07:00',
        'openingCash': null,
        'cashSales': 1000,
        'transferSales': 2000,
        'cardSales': 3000,
        'otherSales': 0,
        'totalSales': 6000,
        'cashRefunds': 0,
        'paymentCount': 3,
        'expectedCash': null,
        'pendingTransactions': 1,
        'canSubmit': false,
        'alreadySubmitted': false,
      });
      expect(preview.openingCash, isNull);
      expect(preview.expectedCash, isNull);
      expect(preview.pendingTransactions, 1);
      expect(preview.canSubmit, isFalse);
      expect(preview.totalSales, 6000);
    });

    test('ShiftHandover đọc chênh lệch và trạng thái chờ duyệt', () {
      final handover = ShiftHandover.fromJson(<String, dynamic>{
        'id': 9,
        'staffShiftId': 10,
        'openingCash': 500000,
        'cashSales': 1200000,
        'transferSales': 0,
        'cardSales': 0,
        'otherSales': 0,
        'totalSales': 1200000,
        'cashRefunds': 100000,
        'paymentCount': 4,
        'expectedCash': 1600000,
        'closingCash': 1580000,
        'variance': -20000,
        'exceedsTolerance': true,
        'note': 'Thối nhầm',
        'status': 'PENDING_REVIEW',
        'submittedAt': '2026-12-02T16:05:00+07:00',
      });
      expect(handover.variance, -20000);
      expect(handover.exceedsTolerance, isTrue);
      expect(handover.status, HandoverStatus.pendingReview);
      expect(
        () => ShiftHandover.fromJson(<String, dynamic>{'status': 'X'}),
        throwsFormatException,
      );
    });
  });

  group('ShiftRules', () {
    final now = fakeShiftNow; // 08:00 giờ VN

    test('canCheckIn: chỉ từ 30 phút trước giờ bắt đầu tới hết ca', () {
      final shift = fakeShift(startAt: now.add(const Duration(minutes: 31)));
      expect(ShiftRules.canCheckIn(shift, now), isFalse);
      expect(
        ShiftRules.canCheckIn(shift, now.add(const Duration(minutes: 1))),
        isTrue,
      );
      // Vào muộn vẫn được.
      expect(
        ShiftRules.canCheckIn(shift, now.add(const Duration(hours: 5))),
        isTrue,
      );
      // Hết giờ ca thì không.
      expect(
        ShiftRules.canCheckIn(shift, shift.endAt),
        isFalse,
      );
    });

    test('canCheckIn: chỉ ca SCHEDULED', () {
      for (final status in <ShiftStatus>[
        ShiftStatus.checkedIn,
        ShiftStatus.completed,
        ShiftStatus.absent,
        ShiftStatus.cancelled,
      ]) {
        expect(
          ShiftRules.canCheckIn(fakeShift(status: status), now),
          isFalse,
          reason: status.apiName,
        );
      }
    });

    test('isMissed: ca SCHEDULED đã qua giờ kết thúc', () {
      final shift = fakeShift(startAt: now.subtract(const Duration(hours: 9)));
      expect(ShiftRules.isMissed(shift, now), isTrue);
      expect(ShiftRules.isMissed(fakeShift(), now), isFalse);
      expect(ShiftRules.canCheckIn(shift, now), isFalse);
    });

    test('mustHandover / canPlainCheckOut phân theo thu ngân', () {
      final working = fakeShift(status: ShiftStatus.checkedIn);
      expect(ShiftRules.mustHandover(working, cashier: true), isTrue);
      expect(ShiftRules.canPlainCheckOut(working, cashier: true), isFalse);
      expect(ShiftRules.mustHandover(working, cashier: false), isFalse);
      expect(ShiftRules.canPlainCheckOut(working, cashier: false), isTrue);

      final handedOver = fakeShift(
        status: ShiftStatus.checkedIn,
        handover: const HandoverSummary(
          id: 1,
          status: HandoverStatus.pendingReview,
          closingCash: 0,
          variance: 0,
        ),
      );
      expect(ShiftRules.mustHandover(handedOver, cashier: true), isFalse);
      expect(
        ShiftRules.mustHandover(fakeShift(), cashier: true),
        isFalse,
        reason: 'chưa vào ca thì chưa chốt được',
      );
    });

    test('normalizeCheckinCode: 6 số hoặc payload QR', () {
      expect(ShiftRules.normalizeCheckinCode('123456'), '123456');
      expect(ShiftRules.normalizeCheckinCode(' 012345 '), '012345');
      expect(
        ShiftRules.normalizeCheckinCode('QRORDER-CHECKIN:654321'),
        '654321',
      );
      expect(
        ShiftRules.normalizeCheckinCode('qrorder-checkin: 654321'),
        '654321',
      );
      expect(ShiftRules.normalizeCheckinCode('12345'), isNull);
      expect(ShiftRules.normalizeCheckinCode('1234567'), isNull);
      expect(ShiftRules.normalizeCheckinCode('12a456'), isNull);
      expect(ShiftRules.normalizeCheckinCode(''), isNull);
      expect(ShiftRules.normalizeCheckinCode('OTHER:123456'), isNull);
    });

    test('parseMoney: bỏ dấu ngăn cách nghìn, chặn rỗng/âm/chữ', () {
      expect(ShiftRules.parseMoney('1.500.000'), 1500000);
      expect(ShiftRules.parseMoney('1,500,000'), 1500000);
      expect(ShiftRules.parseMoney(' 0 '), 0);
      expect(ShiftRules.parseMoney(''), isNull);
      expect(ShiftRules.parseMoney('-5'), isNull);
      expect(ShiftRules.parseMoney('12abc'), isNull);
      expect(ShiftRules.parseMoney('1' * 13), isNull);
    });

    test('variance: dương thừa, âm thiếu', () {
      expect(ShiftRules.variance(closingCash: 1600000, expectedCash: 1600000), 0);
      expect(ShiftRules.variance(closingCash: 1650000, expectedCash: 1600000), 50000);
      expect(ShiftRules.variance(closingCash: 1580000, expectedCash: 1600000), -20000);
    });

    test('sortForDisplay: đang làm, chưa vào, đã xong, đã hủy', () {
      final cancelled = fakeShift(id: 1, status: ShiftStatus.cancelled);
      final done = fakeShift(id: 2, status: ShiftStatus.completed);
      final upcomingLate = fakeShift(
        id: 3,
        startAt: now.add(const Duration(hours: 5)),
      );
      final upcomingSoon = fakeShift(id: 4);
      final working = fakeShift(id: 5, status: ShiftStatus.checkedIn);
      final sorted = ShiftRules.sortForDisplay(<StaffShift>[
        cancelled,
        done,
        upcomingLate,
        upcomingSoon,
        working,
      ]);
      expect(sorted.map((s) => s.id), <int>[5, 4, 3, 2, 1]);
    });

    test('activeShift lấy ca đang làm sớm nhất', () {
      expect(ShiftRules.activeShift(<StaffShift>[fakeShift()]), isNull);
      final a = fakeShift(id: 1, status: ShiftStatus.checkedIn);
      final b = fakeShift(
        id: 2,
        status: ShiftStatus.checkedIn,
        startAt: now.subtract(const Duration(hours: 1)),
      );
      expect(ShiftRules.activeShift(<StaffShift>[a, b])!.id, 2);
    });

    test('hint theo trạng thái', () {
      expect(ShiftRules.hint(fakeShift(), now), isNull);
      expect(
        ShiftRules.hint(
          fakeShift(startAt: now.add(const Duration(hours: 3))),
          now,
        ),
        contains('Mở Vào ca lúc'),
      );
      expect(
        ShiftRules.hint(
          fakeShift(startAt: now.subtract(const Duration(hours: 9))),
          now,
        ),
        contains('Quản lý'),
      );
      expect(
        ShiftRules.hint(
          fakeShift(
            status: ShiftStatus.checkedIn,
            checkInAt: now,
            lateMinutes: 12,
          ),
          now,
        ),
        contains('trễ 12 phút'),
      );
      expect(
        ShiftRules.hint(
          fakeShift(
            status: ShiftStatus.completed,
            checkOutAt: now,
            autoCheckedOut: true,
          ),
          now,
        ),
        contains('tự ra ca'),
      );
      expect(
        ShiftRules.hint(
          fakeShift(status: ShiftStatus.cancelled, cancelReason: 'Nghỉ lễ'),
          now,
        ),
        'Nghỉ lễ',
      );
    });

    test('timeRange đánh dấu ca qua đêm', () {
      expect(ShiftRules.timeRange(fakeShift()), '08:00 - 16:00');
    });
  });

  group('Tiện ích', () {
    test('shiftDateParam định dạng yyyy-MM-dd', () {
      expect(shiftDateParam(DateTime(2026, 1, 5)), '2026-01-05');
      expect(shiftDateParam(DateTime(2026, 12, 31)), '2026-12-31');
    });

    test('đường dẫn API khớp backend', () {
      expect(ApiPaths.shiftsMy, '/api/v1/shifts/my');
      expect(ApiPaths.shiftCheckIn(7), '/api/v1/shifts/7/check-in');
      expect(ApiPaths.shiftCheckOut(7), '/api/v1/shifts/7/check-out');
      expect(ApiPaths.handoverPreview(7), '/api/v1/shifts/7/handover-preview');
      expect(ApiPaths.shiftHandover(7), '/api/v1/shifts/7/handover');
    });
  });
}
