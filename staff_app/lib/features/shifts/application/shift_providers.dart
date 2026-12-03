import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/providers/core_providers.dart';
import '../../../core/network/api_exception.dart';
import '../../../core/realtime/realtime_message.dart';
import '../../../core/realtime/realtime_reloader.dart';
import '../../auth/application/session_controller.dart';
import '../domain/shift_models.dart';

/// Đồng hồ thiết bị; ghi đè trong test để cố định thời gian.
final shiftsClockProvider = Provider<DateTime Function()>((ref) => DateTime.now);

/// Số ngày xem trước/sau hôm nay trên màn "Ca của tôi". Lùi 1 ngày để thấy ca
/// qua đêm đã bắt đầu từ hôm qua.
const int shiftsLookBackDays = 1;
const int shiftsLookAheadDays = 7;

/// `yyyy-MM-dd` theo giờ địa phương của thiết bị.
String shiftDateParam(DateTime date) {
  final local = date.toLocal();
  String two(int v) => v.toString().padLeft(2, '0');
  return '${local.year.toString().padLeft(4, '0')}-${two(local.month)}-${two(local.day)}';
}

/// Ca của tôi: tải bằng REST, tự làm mới theo `/topic/shifts` (xem
/// [RealtimeReloader]; sự kiện chỉ là tín hiệu làm mới).
class MyShiftsController extends AsyncNotifier<MyShifts> {
  /// Độ lệch giữa giờ máy chủ và đồng hồ thiết bị ở lần tải gần nhất, để nút
  /// Vào ca bật đúng giờ dù đồng hồ máy lệch.
  Duration clockSkew = Duration.zero;

  @override
  Future<MyShifts> build() async {
    // Đổi tài khoản/đăng xuất: bỏ dữ liệu cũ.
    ref.watch(sessionControllerProvider.select((auth) => auth.user?.id));
    final reloader = RealtimeReloader(
      service: ref.watch(realtimeServiceProvider),
      topics: const <String>{StompTopics.shifts},
      onReload: _silentReload,
    )..start();
    ref.onDispose(reloader.dispose);
    return _fetch();
  }

  Future<MyShifts> _fetch() async {
    final clock = ref.read(shiftsClockProvider);
    final today = clock();
    final data = await ref
        .read(shiftsRepositoryProvider)
        .myShifts(
          from: shiftDateParam(today.subtract(const Duration(days: shiftsLookBackDays))),
          to: shiftDateParam(today.add(const Duration(days: shiftsLookAheadDays))),
        );
    clockSkew = data.serverTime.difference(clock());
    return data;
  }

  /// Kéo để làm mới / sau thao tác. Giữ dữ liệu cũ nếu lần tải mới lỗi.
  Future<void> reload() async {
    try {
      state = AsyncData<MyShifts>(await _fetch());
    } on ApiException catch (error, stack) {
      if (!state.hasValue) state = AsyncError<MyShifts>(error, stack);
      rethrow;
    }
  }

  Future<void> _silentReload() async {
    try {
      await reload();
    } on ApiException {
      // Giữ dữ liệu hiện có; lần sau thử lại.
    }
  }

  /// Giờ hiện tại theo máy chủ (đồng hồ thiết bị cộng độ lệch đã đo).
  DateTime now() => ref.read(shiftsClockProvider)().add(clockSkew);

  Future<void> checkIn(
    int shiftId, {
    int? openingCash,
    String? checkinCode,
  }) async {
    await ref
        .read(shiftsRepositoryProvider)
        .checkIn(shiftId, openingCash: openingCash, checkinCode: checkinCode);
    await _reloadQuietly();
  }

  Future<void> checkOut(int shiftId) async {
    await ref.read(shiftsRepositoryProvider).checkOut(shiftId);
    await _reloadQuietly();
  }

  Future<ShiftHandover> submitHandover(
    int shiftId, {
    required String requestId,
    required int closingCash,
    String? note,
    int? openingCash,
  }) async {
    final result = await ref
        .read(shiftsRepositoryProvider)
        .submitHandover(
          shiftId,
          requestId: requestId,
          closingCash: closingCash,
          note: note,
          openingCash: openingCash,
        );
    await _reloadQuietly();
    return result;
  }

  /// Thao tác đã thành công ở máy chủ; lỗi tải lại không được làm thao tác báo thất bại.
  Future<void> _reloadQuietly() async {
    try {
      await reload();
    } on ApiException {
      // Lần làm mới realtime/kéo-làm-mới kế tiếp sẽ cập nhật.
    }
  }
}

final myShiftsProvider = AsyncNotifierProvider<MyShiftsController, MyShifts>(
  MyShiftsController.new,
);

/// Số liệu tạm tính trước khi chốt ca của một ca.
final handoverPreviewProvider = FutureProvider.autoDispose
    .family<HandoverPreview, int>((ref, shiftId) {
      return ref.watch(shiftsRepositoryProvider).handoverPreview(shiftId);
    });
