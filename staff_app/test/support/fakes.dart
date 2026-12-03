import 'dart:async';

import 'package:staff_app/core/network/api_exception.dart';
import 'package:staff_app/core/realtime/realtime_message.dart';
import 'package:staff_app/core/realtime/stomp_realtime_service.dart';
import 'package:staff_app/features/auth/application/session_controller.dart';
import 'package:staff_app/features/auth/data/auth_repository.dart';
import 'package:staff_app/features/auth/domain/auth_models.dart';
import 'package:staff_app/features/billing/data/billing_repository.dart';
import 'package:staff_app/features/billing/domain/billing_models.dart';
import 'package:staff_app/features/menu/data/menu_repository.dart';
import 'package:staff_app/features/menu/domain/menu_models.dart';
import 'package:staff_app/features/orders/data/orders_repository.dart';
import 'package:staff_app/features/orders/domain/order_models.dart';
import 'package:staff_app/features/shifts/data/shifts_repository.dart';
import 'package:staff_app/features/shifts/domain/shift_models.dart';
import 'package:staff_app/features/support/data/service_call_repository.dart';
import 'package:staff_app/features/support/domain/service_call_models.dart';
import 'package:staff_app/features/tables/data/tables_repository.dart';
import 'package:staff_app/features/tables/domain/table_models.dart';

StaffUser fakeUser({
  UserRole role = UserRole.staff,
  Set<Permission> permissions = const <Permission>{},
}) => StaffUser(
  id: 1,
  username: 'staff1',
  fullName: 'Nguyễn Văn A',
  role: role,
  status: 'ACTIVE',
  permissions: permissions,
);

/// Kho đăng nhập giả: kịch bản do từng test đặt.
class FakeAuthRepository implements AuthRepository {
  StaffUser? meResult;
  ApiException? meError;
  StaffUser? loginResult;
  ApiException? loginError;
  ApiException? changePasswordError;
  final List<List<String>> loginCalls = <List<String>>[];
  int logoutCalls = 0;
  int changePasswordCalls = 0;

  @override
  Future<StaffUser> login(String username, String password) async {
    loginCalls.add(<String>[username, password]);
    final error = loginError;
    if (error != null) throw error;
    return loginResult ?? fakeUser();
  }

  @override
  Future<StaffUser> me() async {
    final error = meError;
    if (error != null) throw error;
    return meResult ?? fakeUser();
  }

  @override
  Future<void> logout() async {
    logoutCalls++;
  }

  @override
  Future<void> changePassword({
    required String currentPassword,
    required String newPassword,
  }) async {
    changePasswordCalls++;
    final error = changePasswordError;
    if (error != null) throw error;
  }

  @override
  Future<void> ping() async {}
}

/// STOMP giả: ghi lại start/stop, không mở socket.
class FakeRealtimeService implements StompRealtimeService {
  final List<UserRole> started = <UserRole>[];
  int stopCalls = 0;
  final StreamController<RealtimeMessage> _messages =
      StreamController<RealtimeMessage>.broadcast();
  final StreamController<void> _connections =
      StreamController<void>.broadcast();
  final StreamController<RealtimeStatus> _statuses =
      StreamController<RealtimeStatus>.broadcast();

  @override
  RealtimeStatus status = RealtimeStatus.disconnected;

  @override
  Stream<RealtimeMessage> get messages => _messages.stream;

  @override
  Stream<void> get connections => _connections.stream;

  @override
  Stream<RealtimeStatus> get statuses => _statuses.stream;

  void emit(RealtimeMessage message) => _messages.add(message);

  @override
  void start(UserRole role) => started.add(role);

  @override
  void stop() => stopCalls++;

  @override
  Future<void> dispose() async {
    await _messages.close();
    await _connections.close();
    await _statuses.close();
  }
}

/// Kho bàn giả.
class FakeTablesRepository implements TablesRepository {
  final List<List<int>> cleanedCalls = <List<int>>[]; // [tableId, version]
  ApiException? cleanError;

  /// Đợt 4: `sessionId:reason:version` của mỗi lần đóng cưỡng bức.
  final List<String> forceCloseCalls = <String>[];
  ApiException? forceCloseError;

  /// Phiên kết thúc gần nhất trả về cho `latestEndedSession`.
  StaffSession? endedSession;
  ApiException? endedSessionError;

  @override
  Future<List<FloorPlanTable>> floorPlan() async => const <FloorPlanTable>[];

  @override
  Future<StaffSession> forceClose(
    int sessionId, {
    required String reason,
    int? version,
  }) async {
    forceCloseCalls.add('$sessionId:$reason:${version ?? ''}');
    final error = forceCloseError;
    if (error != null) throw error;
    return StaffSession(
      id: sessionId,
      tableId: 1,
      status: SessionStatus.forceClosed,
      lastActivityAt: DateTime.utc(2026, 11, 25),
      needsAttention: false,
      deviceCount: 0,
      version: (version ?? 0) + 1,
      closeReason: reason,
    );
  }

  @override
  Future<StaffSession?> latestEndedSession(int tableId) async {
    final error = endedSessionError;
    if (error != null) throw error;
    return endedSession;
  }

  /// Chi tiết phiên trả về cho `session`; mặc định không dùng (ném lỗi).
  StaffSession? sessionResult;

  @override
  Future<StaffSession> session(int sessionId) async =>
      sessionResult ?? (throw UnimplementedError('không dùng trong test này'));

  @override
  Future<DiningTable> confirmCleaned({
    required int tableId,
    required int version,
  }) async {
    cleanedCalls.add(<int>[tableId, version]);
    final error = cleanError;
    if (error != null) throw error;
    return DiningTable(
      id: tableId,
      code: 'B',
      displayName: 'B',
      area: null,
      capacity: 4,
      status: TableStatus.available,
      active: true,
      displayOrder: 1,
      version: version + 1,
    );
  }
}

/// Dựng một ô bàn cho test giao diện.
FloorPlanTable fakeFloorTable(
  int id, {
  String? code,
  String area = 'Tầng 1',
  TableStatus status = TableStatus.available,
  int version = 1,
}) {
  return FloorPlanTable(
    table: DiningTable(
      id: id,
      code: code ?? 'B0$id',
      displayName: 'Bàn $id',
      area: area,
      capacity: 4,
      status: status,
      active: true,
      displayOrder: id,
      version: version,
    ),
    hasActiveQr: true,
  );
}

// ---------------------------------------------------------------------------
// Đợt 2/3: kho giả cho đơn hàng, hỗ trợ, thực đơn.
// ---------------------------------------------------------------------------

/// Bọc [user] thành phiên đã đăng nhập, dùng với `sessionControllerProvider.overrideWith`.
class FixedSessionController extends SessionController {
  FixedSessionController(this.user);

  final StaffUser user;

  @override
  AuthState build() => AuthState(status: AuthStatus.authenticated, user: user);
}

/// Kho đơn hàng giả: ghi lại lời gọi, lỗi do từng test đặt.
class FakeOrdersRepository implements OrdersRepository {
  final List<String> calls = <String>[];
  final List<Map<String, dynamic>> placed = <Map<String, dynamic>>[];
  ApiException? placeError;
  ApiException? actionError;

  Future<void> _record(String call) async {
    calls.add(call);
    final error = actionError;
    if (error != null) throw error;
  }

  @override
  Future<void> advanceKitchenItem(int itemId, OrderItemStatus target) =>
      _record('advance:$itemId:${target.apiName}');

  /// Order trả về cho `sessionOrder` (Đợt 4: màn kết quả đóng phiên, thu ngân).
  SessionOrder? sessionOrderResult;

  @override
  Future<SessionOrder> sessionOrder(int sessionId) async =>
      sessionOrderResult ??
      SessionOrder(sessionId: sessionId, batches: const <OrderBatch>[], billableTotal: 0);

  @override
  Future<void> serveItem(int itemId) => _record('serve:$itemId');

  @override
  Future<void> changeQuantity(
    int itemId, {
    required int quantity,
    required int version,
  }) => _record('quantity:$itemId:$quantity:v$version');

  @override
  Future<void> cancelItem(int itemId, {required String reason}) =>
      _record('cancel:$itemId:$reason');

  @override
  Future<PlacedBatch> placeForGuest(
    int sessionId, {
    required String clientRequestId,
    required List<Map<String, dynamic>> items,
  }) async {
    placed.add(<String, dynamic>{
      'sessionId': sessionId,
      'clientRequestId': clientRequestId,
      'items': items,
    });
    final error = placeError;
    if (error != null) throw error;
    return PlacedBatch(
      replayed: false,
      batch: const OrderBatch(
        id: 1,
        seq: 1,
        status: BatchStatus.pending,
        items: <OrderItem>[],
        version: 0,
      ),
      billableTotal: 0,
    );
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError(
    '${invocation.memberName} không dùng trong test',
  );
}

/// Kho yêu cầu hỗ trợ giả.
class FakeServiceCallRepository implements ServiceCallRepository {
  final List<String> calls = <String>[];

  ServiceCall _call(int id) => ServiceCall(
    id: id,
    sessionId: 1,
    type: ServiceCallType.callStaff,
    status: ServiceCallStatus.acknowledged,
    version: 1,
  );

  @override
  Future<ServiceCall> acknowledge(int id) async {
    calls.add('ack:$id');
    return _call(id);
  }

  @override
  Future<ServiceCall> resolve(int id, {String? note}) async {
    calls.add('resolve:$id:${note ?? ''}');
    return _call(id);
  }

  @override
  Future<ServiceCall> requestManager(int sessionId, {String? note}) async {
    calls.add('manager:$sessionId:${note ?? ''}');
    return _call(1);
  }

  @override
  Future<List<ServiceCall>> queue() async => const <ServiceCall>[];
}

/// Thực đơn giả: các món không có option.
class FakeMenuRepository implements MenuRepository {
  FakeMenuRepository(this.categoriesData, this.productsData);

  final List<MenuCategory> categoriesData;
  final List<MenuProduct> productsData;

  @override
  Future<List<MenuCategory>> categories() async => categoriesData;

  @override
  Future<List<MenuProduct>> availableProducts() async => productsData;

  @override
  Future<MenuProduct> product(int id) async =>
      productsData.firstWhere((p) => p.id == id);

  @override
  Future<List<OptionGroupDetail>> optionGroupsOf(MenuProduct product) async =>
      const <OptionGroupDetail>[];

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError(
    '${invocation.memberName} không dùng trong test',
  );
}

/// Kho thu ngân giả cho Đợt 4: biên lai hoàn tiền, lịch sử hoàn, Bill hiện hành.
class FakeBillingRepository implements BillingRepository {
  RefundReceipt? refundReceiptResult;
  ApiException? receiptError;

  /// Giữ lời gọi biên lai ở trạng thái đang tải cho tới khi hoàn tất (test Loading).
  Completer<void>? receiptGate;
  List<Refund> refundList = <Refund>[];
  ApiException? refundsError;
  Bill? bill;
  final List<int> receiptCalls = <int>[];

  @override
  Future<RefundReceipt> refundReceipt(int refundId) async {
    receiptCalls.add(refundId);
    final gate = receiptGate;
    if (gate != null) await gate.future;
    final error = receiptError;
    if (error != null) throw error;
    return refundReceiptResult!;
  }

  @override
  Future<List<Refund>> refunds(int billId) async {
    final error = refundsError;
    if (error != null) throw error;
    return refundList;
  }

  @override
  Future<Bill?> latestBill(int orderId) async => bill;

  @override
  dynamic noSuchMethod(Invocation invocation) => throw UnimplementedError(
    '${invocation.memberName} không dùng trong test',
  );
}


// ---------------------------------------------------------------------------
// Ca làm việc & chốt ca.
// ---------------------------------------------------------------------------

/// Thời điểm cố định dùng trong test ca làm (UTC).
final DateTime fakeShiftNow = DateTime.utc(2026, 12, 2, 1);

/// Dựng một ca cho test. Mặc định: ca chưa vào, bắt đầu sau [fakeShiftNow] 10 phút.
StaffShift fakeShift({
  int id = 10,
  ShiftStatus status = ShiftStatus.scheduled,
  DateTime? startAt,
  DateTime? endAt,
  String name = 'Ca Sáng',
  DutyRole? dutyRole = DutyRole.server,
  DateTime? checkInAt,
  DateTime? checkOutAt,
  int? lateMinutes,
  int? openingCash,
  bool autoCheckedOut = false,
  String? cancelReason,
  HandoverSummary? handover,
  String? note,
}) {
  final start = startAt ?? fakeShiftNow.add(const Duration(minutes: 10));
  return StaffShift(
    id: id,
    userId: 1,
    userFullName: 'Nguyễn Văn A',
    workDate: '2026-12-02',
    shiftName: name,
    startTime: '08:00',
    endTime: '16:00',
    overnight: false,
    startAt: start,
    endAt: endAt ?? start.add(const Duration(hours: 8)),
    dutyRole: dutyRole,
    note: note,
    status: status,
    checkInAt: checkInAt,
    checkOutAt: checkOutAt,
    lateMinutes: lateMinutes,
    openingCash: openingCash,
    autoCheckedOut: autoCheckedOut,
    cancelReason: cancelReason,
    handover: handover,
    version: 1,
  );
}

MyShifts fakeMyShifts(
  List<StaffShift> shifts, {
  bool cashier = false,
  int? suggestedOpeningCash,
  bool requireCheckinCode = false,
}) => MyShifts(
  shifts: shifts,
  cashier: cashier,
  suggestedOpeningCash: suggestedOpeningCash,
  requireCheckinCode: requireCheckinCode,
  serverTime: fakeShiftNow,
);

HandoverPreview fakePreview({
  int? openingCash = 500000,
  int cashSales = 1200000,
  int cashRefunds = 100000,
  int pending = 0,
  bool canSubmit = true,
  bool alreadySubmitted = false,
}) => HandoverPreview(
  staffShiftId: 10,
  windowFrom: fakeShiftNow,
  windowTo: fakeShiftNow.add(const Duration(hours: 8)),
  openingCash: openingCash,
  cashSales: cashSales,
  transferSales: 300000,
  cardSales: 50000,
  otherSales: 0,
  totalSales: cashSales + 350000,
  cashRefunds: cashRefunds,
  paymentCount: 7,
  expectedCash: openingCash == null ? null : openingCash + cashSales - cashRefunds,
  pendingTransactions: pending,
  canSubmit: canSubmit,
  alreadySubmitted: alreadySubmitted,
);

/// Kho ca làm giả: ghi lại lời gọi, kịch bản do từng test đặt.
class FakeShiftsRepository implements ShiftsRepository {
  MyShifts myShiftsResult = fakeMyShifts(const <StaffShift>[]);
  ApiException? myShiftsError;

  /// Giữ lời gọi `myShifts` ở trạng thái đang tải (test Loading).
  Completer<void>? myShiftsGate;
  int myShiftsCalls = 0;
  final List<String> myShiftsRanges = <String>[];

  ApiException? actionError;
  final List<String> calls = <String>[];

  HandoverPreview previewResult = fakePreview();
  ApiException? previewError;
  int previewCalls = 0;

  /// `closingCash` / `requestId` của các lần nộp biên bản.
  final List<Map<String, Object?>> submitted = <Map<String, Object?>>[];
  ApiException? submitError;

  @override
  Future<MyShifts> myShifts({required String from, required String to}) async {
    myShiftsCalls++;
    myShiftsRanges.add('$from..$to');
    final gate = myShiftsGate;
    if (gate != null) await gate.future;
    final error = myShiftsError;
    if (error != null) throw error;
    return myShiftsResult;
  }

  @override
  Future<StaffShift> checkIn(
    int shiftId, {
    int? openingCash,
    String? checkinCode,
  }) async {
    calls.add('checkIn:$shiftId:${openingCash ?? ''}:${checkinCode ?? ''}');
    final error = actionError;
    if (error != null) throw error;
    return fakeShift(id: shiftId, status: ShiftStatus.checkedIn);
  }

  @override
  Future<StaffShift> checkOut(int shiftId) async {
    calls.add('checkOut:$shiftId');
    final error = actionError;
    if (error != null) throw error;
    return fakeShift(id: shiftId, status: ShiftStatus.completed);
  }

  @override
  Future<HandoverPreview> handoverPreview(int shiftId) async {
    previewCalls++;
    final error = previewError;
    if (error != null) throw error;
    return previewResult;
  }

  @override
  Future<ShiftHandover> submitHandover(
    int shiftId, {
    required String requestId,
    required int closingCash,
    String? note,
    int? openingCash,
  }) async {
    submitted.add(<String, Object?>{
      'shiftId': shiftId,
      'requestId': requestId,
      'closingCash': closingCash,
      'note': note,
      'openingCash': openingCash,
    });
    final error = submitError;
    if (error != null) throw error;
    final expected = (openingCash ?? previewResult.openingCash ?? 0) +
        previewResult.cashSales -
        previewResult.cashRefunds;
    return ShiftHandover(
      id: 99,
      staffShiftId: shiftId,
      openingCash: openingCash ?? previewResult.openingCash ?? 0,
      cashSales: previewResult.cashSales,
      transferSales: previewResult.transferSales,
      cardSales: previewResult.cardSales,
      otherSales: previewResult.otherSales,
      totalSales: previewResult.totalSales,
      cashRefunds: previewResult.cashRefunds,
      paymentCount: previewResult.paymentCount,
      expectedCash: expected,
      closingCash: closingCash,
      variance: closingCash - expected,
      exceedsTolerance: false,
      status: HandoverStatus.pendingReview,
    );
  }
}
