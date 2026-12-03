import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:staff_app/core/network/api_exception.dart';
import 'package:staff_app/core/providers/core_providers.dart';
import 'package:staff_app/core/realtime/realtime_message.dart';
import 'package:staff_app/features/auth/application/session_controller.dart';
import 'package:staff_app/features/shifts/application/shift_providers.dart';
import 'package:staff_app/features/shifts/domain/shift_models.dart';
import 'package:staff_app/features/shifts/presentation/check_in_dialog.dart';
import 'package:staff_app/features/shifts/presentation/handover_screen.dart';
import 'package:staff_app/features/shifts/presentation/my_shifts_screen.dart';
import 'package:staff_app/shared/widgets/state_views.dart';

import '../support/fakes.dart';

ApiException _apiError(String code, {int status = 409, String? message}) =>
    ApiException(
      code: code,
      message: message ?? 'Lỗi máy chủ',
      statusCode: status,
    );

Finder _checkInButton(int id) => find.byKey(Key('shift_${id}_check_in'));
Finder _checkOutButton(int id) => find.byKey(Key('shift_${id}_check_out'));
Finder _handoverButton(int id) => find.byKey(Key('shift_${id}_handover'));

/// Nút xác nhận (FilledButton thường) trong hộp thoại xác nhận đang mở.
Finder _confirmButton() => find.descendant(
      of: find.byType(AlertDialog),
      matching: find.byType(FilledButton),
    );

void main() {
  late FakeShiftsRepository repo;
  late FakeRealtimeService realtime;

  Future<void> pumpApp(WidgetTester tester, Widget home) async {
    realtime = FakeRealtimeService()..status = RealtimeStatus.connected;
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          shiftsRepositoryProvider.overrideWithValue(repo),
          realtimeServiceProvider.overrideWithValue(realtime),
          shiftsClockProvider.overrideWithValue(() => fakeShiftNow),
          sessionControllerProvider.overrideWith(
            () => FixedSessionController(fakeUser()),
          ),
        ],
        child: MaterialApp(home: home),
      ),
    );
  }

  setUp(() => repo = FakeShiftsRepository());

  group('Màn "Ca của tôi"', () {
    testWidgets('Loading: hiện skeleton', (tester) async {
      repo.myShiftsGate = Completer<void>();
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pump();
      expect(find.byType(SkeletonBox), findsWidgets);
    });

    testWidgets('Empty: chưa có ca nào', (tester) async {
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(find.text('Chưa có ca nào'), findsOneWidget);
    });

    testWidgets('Error: hiện lỗi và Thử lại tải lại được', (tester) async {
      repo.myShiftsError = ApiException.network();
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(find.byType(ErrorView), findsOneWidget);

      repo.myShiftsError = null;
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[fakeShift()]);
      await tester.tap(find.text('Thử lại'));
      await tester.pumpAndSettle();
      expect(find.text('Ca Sáng'), findsOneWidget);
    });

    testWidgets('Success: ca sắp tới hiện nút Vào ca; gọi khoảng ngày hợp lý', (
      tester,
    ) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[fakeShift()]);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(find.text('Ca Sáng'), findsOneWidget);
      expect(find.text('Chưa vào ca'), findsOneWidget);
      expect(_checkInButton(10), findsOneWidget);
      expect(repo.myShiftsRanges.single, contains('..'));
    });

    testWidgets('Ca chưa tới giờ mở: không có nút Vào ca, có gợi ý', (
      tester,
    ) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[
        fakeShift(startAt: fakeShiftNow.add(const Duration(hours: 5))),
      ]);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(_checkInButton(10), findsNothing);
      expect(find.textContaining('Mở Vào ca lúc'), findsOneWidget);
    });

    testWidgets('Ca đã qua giờ kết thúc mà chưa vào: nhắc liên hệ Quản lý', (
      tester,
    ) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[
        fakeShift(startAt: fakeShiftNow.subtract(const Duration(hours: 9))),
      ]);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(_checkInButton(10), findsNothing);
      expect(find.textContaining('liên hệ Quản lý'), findsOneWidget);
    });

    testWidgets('Vào ca (không thu ngân, không mã): gọi API và tải lại', (
      tester,
    ) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[fakeShift()]);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();

      await tester.tap(_checkInButton(10));
      await tester.pumpAndSettle();
      // Hộp thoại: không có ô nhập nào.
      expect(find.byType(TextField), findsNothing);
      await tester.tap(find.byKey(const Key('checkin_submit')));
      await tester.pumpAndSettle();

      expect(repo.calls, <String>['checkIn:10::']);
      expect(repo.myShiftsCalls, 2, reason: 'tải lại sau khi vào ca');
    });

    testWidgets('Vào ca bị từ chối: hiện thông điệp máy chủ', (tester) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[fakeShift()]);
      repo.actionError = _apiError(
        'SHIFT_CHECK_IN_TOO_EARLY',
        status: 422,
        message: 'Chưa tới giờ vào ca',
      );
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();

      await tester.tap(_checkInButton(10));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('checkin_submit')));
      await tester.pumpAndSettle();

      expect(find.text('Chưa tới giờ vào ca'), findsOneWidget);
    });

    testWidgets('Ca đang làm, không thu ngân: Ra ca có xác nhận', (
      tester,
    ) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[
        fakeShift(
          status: ShiftStatus.checkedIn,
          startAt: fakeShiftNow.subtract(const Duration(hours: 1)),
          checkInAt: fakeShiftNow.subtract(const Duration(hours: 1)),
        ),
      ]);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(_handoverButton(10), findsNothing);

      await tester.tap(_checkOutButton(10));
      await tester.pumpAndSettle();
      await tester.tap(_confirmButton());
      await tester.pumpAndSettle();
      expect(repo.calls, <String>['checkOut:10']);
    });

    testWidgets('Thu ngân đang làm: chỉ có Chốt ca & ra ca, không có Ra ca', (
      tester,
    ) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[
        fakeShift(
          status: ShiftStatus.checkedIn,
          startAt: fakeShiftNow.subtract(const Duration(hours: 1)),
          checkInAt: fakeShiftNow.subtract(const Duration(hours: 1)),
          dutyRole: DutyRole.cashier,
        ),
      ], cashier: true);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(_handoverButton(10), findsOneWidget);
      expect(_checkOutButton(10), findsNothing);
    });

    testWidgets('Ca đã chốt hiện tóm tắt biên bản', (tester) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[
        fakeShift(
          status: ShiftStatus.completed,
          checkOutAt: fakeShiftNow,
          handover: const HandoverSummary(
            id: 1,
            status: HandoverStatus.pendingReview,
            closingCash: 1500000,
            variance: -50000,
          ),
        ),
      ], cashier: true);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(find.textContaining('Chờ duyệt'), findsOneWidget);
      expect(find.textContaining('Thiếu 50.000'), findsOneWidget);
      expect(_handoverButton(10), findsNothing);
      expect(_checkOutButton(10), findsNothing);
    });

    testWidgets('Tin /topic/shifts làm tải lại danh sách', (tester) async {
      repo.myShiftsResult = fakeMyShifts(<StaffShift>[fakeShift()]);
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();
      expect(repo.myShiftsCalls, 1);

      realtime.emit(
        const RealtimeMessage(
          destination: StompTopics.shifts,
          payload: <String, dynamic>{'type': 'SHIFT_UPDATED'},
        ),
      );
      await tester.pump(const Duration(seconds: 1));
      await tester.pumpAndSettle();
      expect(repo.myShiftsCalls, 2);
    });
  });

  group('Hộp thoại Vào ca', () {
    CheckInInput? lastResult;

    Future<void> openDialog(
      WidgetTester tester, {
      required bool cashier,
      required bool requireCode,
      int? suggested,
    }) async {
      lastResult = null;
      await tester.pumpWidget(
        MaterialApp(
          home: Builder(
            builder: (context) => Scaffold(
              body: TextButton(
                onPressed: () async {
                  lastResult = await showCheckInDialog(
                    context,
                    shift: fakeShift(),
                    cashier: cashier,
                    requireCode: requireCode,
                    suggestedOpeningCash: suggested,
                  );
                },
                child: const Text('mở'),
              ),
            ),
          ),
        ),
      );
      await tester.tap(find.text('mở'));
      await tester.pumpAndSettle();
    }

    Future<void> submit(WidgetTester tester) async {
      await tester.tap(find.byKey(const Key('checkin_submit')));
      await tester.pumpAndSettle();
    }

    testWidgets('thu ngân: điền sẵn gợi ý, trả tiền đầu ca', (tester) async {
      await openDialog(
        tester,
        cashier: true,
        requireCode: false,
        suggested: 700000,
      );
      expect(
        tester
            .widget<TextField>(find.byKey(const Key('checkin_cash')))
            .controller!
            .text,
        '700000',
      );
      await submit(tester);
      expect(find.byType(AlertDialog), findsNothing);
      expect(lastResult!.openingCash, 700000);
      expect(lastResult!.checkinCode, isNull);
    });

    testWidgets('thu ngân: để trống tiền đầu ca bị chặn', (tester) async {
      await openDialog(tester, cashier: true, requireCode: false);
      await submit(tester);
      expect(find.textContaining('Nhập số tiền đầu ca'), findsOneWidget);
      expect(find.byType(AlertDialog), findsOneWidget);
      expect(lastResult, isNull);
    });

    testWidgets('bật mã QR: mã sai bị chặn, payload QR đúng được chuẩn hóa', (
      tester,
    ) async {
      await openDialog(tester, cashier: false, requireCode: true);
      await submit(tester);
      expect(find.text('Mã gồm đúng 6 chữ số.'), findsOneWidget);

      await tester.enterText(find.byKey(const Key('checkin_code')), '12345');
      await submit(tester);
      expect(find.text('Mã gồm đúng 6 chữ số.'), findsOneWidget);
      expect(find.byType(AlertDialog), findsOneWidget);

      await tester.enterText(
        find.byKey(const Key('checkin_code')),
        'QRORDER-CHECKIN:123456',
      );
      await submit(tester);
      expect(find.byType(AlertDialog), findsNothing);
      expect(lastResult!.checkinCode, '123456');
      expect(lastResult!.openingCash, isNull);
    });

    testWidgets('Hủy: không trả gì', (tester) async {
      await openDialog(tester, cashier: false, requireCode: false);
      await tester.tap(find.text('Hủy'));
      await tester.pumpAndSettle();
      expect(lastResult, isNull);
    });

    testWidgets('gửi lên máy chủ đúng mã 6 số và tiền đầu ca', (tester) async {
      repo.myShiftsResult = fakeMyShifts(
        <StaffShift>[fakeShift()],
        cashier: true,
        requireCheckinCode: true,
        suggestedOpeningCash: 700000,
      );
      await pumpApp(tester, const MyShiftsScreen());
      await tester.pumpAndSettle();

      await tester.tap(_checkInButton(10));
      await tester.pumpAndSettle();
      await tester.enterText(
        find.byKey(const Key('checkin_code')),
        'QRORDER-CHECKIN:654321',
      );
      await submit(tester);

      expect(repo.calls, <String>['checkIn:10:700000:654321']);
    });
  });

  group('Màn "Chốt ca"', () {
    /// Mở màn chốt ca bằng `push` (như trong app) để `pop` có route phía dưới.
    Future<void> openHandover(WidgetTester tester) async {
      // Form chốt ca dài hơn màn 800x600 mặc định của test: ListView chỉ dựng
      // phần nhìn thấy, nên cần màn cao để nút Nộp được dựng và bấm được.
      tester.view.physicalSize = const Size(800, 1800);
      tester.view.devicePixelRatio = 1;
      addTearDown(tester.view.reset);
      await pumpApp(tester, const Scaffold());
      final navigator = tester.state<NavigatorState>(find.byType(Navigator));
      unawaited(
        navigator.push(
          MaterialPageRoute<bool>(
            builder: (_) => HandoverScreen(
              shift: fakeShift(
                status: ShiftStatus.checkedIn,
                dutyRole: DutyRole.cashier,
              ),
            ),
          ),
        ),
      );
      await tester.pumpAndSettle();
    }

    Finder closingField() => find.byKey(const Key('handover_closing'));
    Future<void> tapSubmit(WidgetTester tester) async {
      await tester.tap(find.byKey(const Key('handover_submit')));
      await tester.pumpAndSettle();
    }

    testWidgets('Error: lỗi tải số liệu có nút Thử lại', (tester) async {
      repo.previewError = ApiException.network();
      await openHandover(tester);
      expect(find.byType(ErrorView), findsOneWidget);
    });

    testWidgets('Success: hiện số liệu và tiền mặt dự kiến', (tester) async {
      await openHandover(tester);
      // 500.000 + 1.200.000 - 100.000 = 1.600.000
      expect(find.text('1.600.000 đ'), findsOneWidget);
      expect(find.text('Nộp biên bản & ra ca'), findsOneWidget);
    });

    testWidgets('Gõ tiền đếm được: hiện chênh lệch thừa/thiếu/khớp', (
      tester,
    ) async {
      await openHandover(tester);
      await tester.enterText(closingField(), '1580000');
      await tester.pump();
      expect(find.text('Thiếu 20.000 đ'), findsOneWidget);

      await tester.enterText(closingField(), '1650000');
      await tester.pump();
      expect(find.text('Thừa 50.000 đ'), findsOneWidget);

      await tester.enterText(closingField(), '1600000');
      await tester.pump();
      expect(find.text('Khớp với số liệu hệ thống.'), findsOneWidget);
    });

    testWidgets('Bỏ trống tiền đếm được: báo lỗi, không gọi API', (
      tester,
    ) async {
      await openHandover(tester);
      await tapSubmit(tester);
      expect(find.textContaining('Nhập số tiền mặt đếm được'), findsOneWidget);
      expect(repo.submitted, isEmpty);
    });

    testWidgets('Nộp thành công: gửi requestId + closingCash, hiện kết quả', (
      tester,
    ) async {
      await openHandover(tester);
      await tester.enterText(closingField(), '1.580.000');
      await tapSubmit(tester);
      // Xác nhận.
      await tester.tap(_confirmButton());
      await tester.pumpAndSettle();

      expect(repo.submitted, hasLength(1));
      final sent = repo.submitted.single;
      expect(sent['closingCash'], 1580000);
      expect(sent['shiftId'], 10);
      expect(
        RegExp(r'^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$')
            .hasMatch(sent['requestId']! as String),
        isTrue,
      );
      expect(find.text('Đã chốt ca'), findsOneWidget);
      expect(find.text('Thiếu 20.000 đ'), findsWidgets);
    });

    testWidgets('Nộp lỗi rồi nộp lại: dùng cùng requestId (idempotent)', (
      tester,
    ) async {
      repo.submitError = ApiException.network();
      await openHandover(tester);
      await tester.enterText(closingField(), '1600000');

      Future<void> submitOnce() async {
        await tapSubmit(tester);
        await tester.tap(_confirmButton());
        await tester.pumpAndSettle();
      }

      await submitOnce();
      repo.submitError = null;
      await submitOnce();

      expect(repo.submitted, hasLength(2));
      expect(repo.submitted[0]['requestId'], repo.submitted[1]['requestId']);
    });

    testWidgets('Còn giao dịch chờ: cảnh báo và khóa nút nộp', (tester) async {
      repo.previewResult = fakePreview(pending: 2, canSubmit: false);
      await openHandover(tester);
      expect(
          find.textContaining('2 giao dịch thu/hoàn đang chờ'), findsOneWidget);
      final button = tester.widget<FilledButton>(
        find.byKey(const Key('handover_submit')),
      );
      expect(button.onPressed, isNull);
    });

    testWidgets('Chưa có tiền đầu ca: bắt nhập bổ sung', (tester) async {
      repo.previewResult = fakePreview(openingCash: null);
      await openHandover(tester);
      expect(find.byKey(const Key('handover_opening')), findsOneWidget);

      await tester.enterText(closingField(), '1600000');
      await tapSubmit(tester);
      expect(find.textContaining('Nhập tiền đầu ca'), findsOneWidget);
      expect(repo.submitted, isEmpty);
    });

    testWidgets('Đã chốt trước đó: hiện thông báo, không có form', (
      tester,
    ) async {
      repo.previewResult = fakePreview(alreadySubmitted: true);
      await openHandover(tester);
      expect(find.text('Ca này đã được chốt'), findsOneWidget);
      expect(find.byKey(const Key('handover_submit')), findsNothing);
    });
  });
}
