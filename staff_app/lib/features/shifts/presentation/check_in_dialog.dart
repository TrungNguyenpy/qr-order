import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../app/theme.dart';
import '../../../core/util/format.dart';
import '../domain/shift_models.dart';
import '../domain/shift_rules.dart';

/// Dữ liệu người dùng nhập khi Vào ca.
class CheckInInput {
  const CheckInInput({this.openingCash, this.checkinCode});

  /// Chỉ có khi là thu ngân.
  final int? openingCash;

  /// 6 chữ số đã chuẩn hóa; chỉ có khi nhà hàng bật mã QR chấm công.
  final String? checkinCode;
}

/// Hộp thoại Vào ca. Thu ngân nhập tiền đầu ca (gợi ý [suggestedOpeningCash]);
/// khi [requireCode] thì phải nhập mã 6 số hiện trên màn hình quản lý (hoặc dán
/// nội dung `QRORDER-CHECKIN:<mã>` của mã QR). Trả null nếu hủy.
Future<CheckInInput?> showCheckInDialog(
  BuildContext context, {
  required StaffShift shift,
  required bool cashier,
  required bool requireCode,
  int? suggestedOpeningCash,
}) {
  return showDialog<CheckInInput>(
    context: context,
    builder: (_) => CheckInDialog(
      shift: shift,
      cashier: cashier,
      requireCode: requireCode,
      suggestedOpeningCash: suggestedOpeningCash,
    ),
  );
}

class CheckInDialog extends StatefulWidget {
  const CheckInDialog({
    super.key,
    required this.shift,
    required this.cashier,
    required this.requireCode,
    this.suggestedOpeningCash,
  });

  final StaffShift shift;
  final bool cashier;
  final bool requireCode;
  final int? suggestedOpeningCash;

  @override
  State<CheckInDialog> createState() => _CheckInDialogState();
}

class _CheckInDialogState extends State<CheckInDialog> {
  late final TextEditingController _cash = TextEditingController(
    text: widget.suggestedOpeningCash?.toString() ?? '',
  );
  final TextEditingController _code = TextEditingController();
  String? _cashError;
  String? _codeError;

  @override
  void dispose() {
    _cash.dispose();
    _code.dispose();
    super.dispose();
  }

  void _submit() {
    int? openingCash;
    String? code;
    String? cashError;
    String? codeError;

    if (widget.cashier) {
      openingCash = ShiftRules.parseMoney(_cash.text);
      if (openingCash == null) {
        cashError = 'Nhập số tiền đầu ca (0 nếu không có).';
      }
    }
    if (widget.requireCode) {
      code = ShiftRules.normalizeCheckinCode(_code.text);
      if (code == null) {
        codeError = 'Mã gồm đúng 6 chữ số.';
      }
    }
    if (cashError != null || codeError != null) {
      setState(() {
        _cashError = cashError;
        _codeError = codeError;
      });
      return;
    }
    Navigator.of(
      context,
    ).pop(CheckInInput(openingCash: openingCash, checkinCode: code));
  }

  @override
  Widget build(BuildContext context) {
    final shift = widget.shift;
    return AlertDialog(
      title: const Text('Vào ca'),
      content: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            Text(
              '${shift.shiftName} · ${ShiftRules.timeRange(shift)}',
              style: const TextStyle(fontWeight: FontWeight.w600),
            ),
            if (widget.requireCode) ...<Widget>[
              const SizedBox(height: AppSpacing.md),
              const Text(
                'Nhập mã chấm công đang hiện trên màn hình của Quản lý (đổi mỗi 30 giây).',
                style: TextStyle(color: AppColors.muted),
              ),
              const SizedBox(height: AppSpacing.sm),
              TextField(
                key: const Key('checkin_code'),
                controller: _code,
                autofocus: true,
                keyboardType: TextInputType.number,
                maxLength: 40,
                decoration: InputDecoration(
                  labelText: 'Mã chấm công (6 số)',
                  errorText: _codeError,
                ),
              ),
            ],
            if (widget.cashier) ...<Widget>[
              const SizedBox(height: AppSpacing.sm),
              TextField(
                key: const Key('checkin_cash'),
                controller: _cash,
                keyboardType: TextInputType.number,
                inputFormatters: <TextInputFormatter>[
                  FilteringTextInputFormatter.allow(RegExp(r'[0-9.,\s]')),
                ],
                decoration: InputDecoration(
                  labelText: 'Tiền mặt đầu ca (đ)',
                  helperText: widget.suggestedOpeningCash == null
                      ? 'Đếm tiền trong két và nhập vào.'
                      : 'Gợi ý theo cuối ca trước: ${formatVnd(widget.suggestedOpeningCash!)}',
                  errorText: _cashError,
                ),
              ),
            ],
          ],
        ),
      ),
      actions: <Widget>[
        TextButton(
          onPressed: () => Navigator.of(context).pop(),
          child: const Text('Hủy'),
        ),
        FilledButton(
          key: const Key('checkin_submit'),
          onPressed: _submit,
          child: const Text('Vào ca'),
        ),
      ],
    );
  }
}
