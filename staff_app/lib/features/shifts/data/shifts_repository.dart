import '../../../core/network/api_client.dart';
import '../../../core/network/api_exception.dart';
import '../../../core/network/api_paths.dart';
import '../../../core/util/json_utils.dart';
import '../domain/shift_models.dart';

/// Gọi API ca làm việc của nhân viên. Lỗi nghiệp vụ (SHIFT_CHECK_IN_TOO_EARLY,
/// HANDOVER_REQUIRED, ...) được ném dưới dạng [ApiException] có thông điệp tiếng Việt.
class ShiftsRepository {
  ShiftsRepository(this._client);

  final ApiClient _client;

  T _parse<T>(T Function() builder) {
    try {
      return builder();
    } on FormatException {
      throw ApiException.unexpected();
    }
  }

  /// Ca của tôi trong khoảng `[from, to]` (`yyyy-MM-dd`, theo ngày làm việc).
  Future<MyShifts> myShifts({required String from, required String to}) async {
    final data = await _client.get(
      ApiPaths.shiftsMy,
      query: <String, dynamic>{'from': from, 'to': to},
    );
    return _parse(() => MyShifts.fromJson(asMap(data)));
  }

  /// Vào ca. [openingCash] chỉ gửi cho thu ngân; [checkinCode] khi nhà hàng bật mã QR.
  Future<StaffShift> checkIn(
    int shiftId, {
    int? openingCash,
    String? checkinCode,
  }) async {
    final body = <String, dynamic>{
      if (openingCash != null) 'openingCash': openingCash,
      if (checkinCode != null) 'checkinCode': checkinCode,
    };
    final data = await _client.post(ApiPaths.shiftCheckIn(shiftId), data: body);
    return _parse(() => StaffShift.fromJson(asMap(data)));
  }

  /// Ra ca thường. Thu ngân nhận `HANDOVER_REQUIRED` và phải chốt ca.
  Future<StaffShift> checkOut(int shiftId) async {
    final data = await _client.post(ApiPaths.shiftCheckOut(shiftId));
    return _parse(() => StaffShift.fromJson(asMap(data)));
  }

  Future<HandoverPreview> handoverPreview(int shiftId) async {
    final data = await _client.get(ApiPaths.handoverPreview(shiftId));
    return _parse(() => HandoverPreview.fromJson(asMap(data)));
  }

  /// Nộp biên bản và ra ca (một giao dịch). [requestId] là khóa idempotency: gửi
  /// lại cùng giá trị khi thử lại sau lỗi mạng để không nộp trùng.
  Future<ShiftHandover> submitHandover(
    int shiftId, {
    required String requestId,
    required int closingCash,
    String? note,
    int? openingCash,
  }) async {
    final data = await _client.post(
      ApiPaths.shiftHandover(shiftId),
      data: <String, dynamic>{
        'requestId': requestId,
        'closingCash': closingCash,
        if (note != null && note.trim().isNotEmpty) 'note': note.trim(),
        if (openingCash != null) 'openingCash': openingCash,
      },
    );
    return _parse(() => ShiftHandover.fromJson(asMap(data)));
  }
}
