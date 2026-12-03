import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../app/theme.dart';
import '../../../core/util/format.dart';
import '../../../core/util/uuid.dart';
import '../../../shared/ui_actions.dart';
import '../../../shared/widgets/app_card.dart';
import '../../../shared/widgets/state_views.dart';
import '../application/shift_providers.dart';
import '../domain/shift_models.dart';
import '../domain/shift_rules.dart';

/// Chốt ca của thu ngân: xem số liệu tạm tính, nhập tiền mặt cuối ca, ghi chú rồi
/// nộp. Nộp biên bản đồng thời ra ca (Q7). Trả `true` khi đã chốt thành công.
class HandoverScreen extends ConsumerStatefulWidget {
  const HandoverScreen({super.key, required this.shift});

  final StaffShift shift;

  @override
  ConsumerState<HandoverScreen> createState() => _HandoverScreenState();
}

class _HandoverScreenState extends ConsumerState<HandoverScreen> {
  /// Một khóa cho cả màn hình: bấm lại sau lỗi mạng không nộp trùng (idempotent).
  late final String _requestId = generateUuidV4();
  final TextEditingController _closing = TextEditingController();
  final TextEditingController _opening = TextEditingController();
  final TextEditingController _note = TextEditingController();
  String? _closingError;
  String? _openingError;
  bool _submitting = false;

  @override
  void initState() {
    super.initState();
    _closing.addListener(() => setState(() {}));
  }

  @override
  void dispose() {
    _closing.dispose();
    _opening.dispose();
    _note.dispose();
    super.dispose();
  }

  Future<void> _submit(HandoverPreview preview) async {
    final closing = ShiftRules.parseMoney(_closing.text);
    final needsOpening = preview.openingCash == null;
    final opening = needsOpening ? ShiftRules.parseMoney(_opening.text) : null;
    setState(() {
      _closingError = closing == null
          ? 'Nhập số tiền mặt đếm được trong két (0 nếu không có).'
          : null;
      _openingError = needsOpening && opening == null
          ? 'Nhập tiền đầu ca (0 nếu không có).'
          : null;
    });
    if (closing == null || (needsOpening && opening == null)) return;

    final expected = preview.expectedCash ??
        ((opening ?? 0) + preview.cashSales - preview.cashRefunds);
    final variance =
        ShiftRules.variance(closingCash: closing, expectedCash: expected);
    final confirmed = await confirmDialog(
      context,
      title: 'Chốt ca và ra ca?',
      message: variance == 0
          ? 'Tiền mặt khớp với số liệu hệ thống. Sau khi nộp, bạn không sửa được biên bản.'
          : '${_varianceText(variance)}. Sau khi nộp, bạn không sửa được biên bản.',
      confirmLabel: 'Nộp biên bản',
      destructive: variance != 0,
    );
    if (!confirmed || !mounted) return;

    setState(() => _submitting = true);
    final controller = ref.read(myShiftsProvider.notifier);
    ShiftHandover? result;
    final ok = await runGuarded(
      context,
      () async {
        result = await controller.submitHandover(
          widget.shift.id,
          requestId: _requestId,
          closingCash: closing,
          note: _note.text,
          openingCash: opening,
        );
      },
      onError: (error) async {
        // Số liệu có thể đã đổi (giao dịch mới/đang chờ): tải lại để thấy đúng.
        ref.invalidate(handoverPreviewProvider(widget.shift.id));
        if (error.isConcurrentModification) {
          await controller.reload().catchError((_) {});
        }
      },
    );
    if (!mounted) return;
    setState(() => _submitting = false);
    final handover = result;
    if (!ok || handover == null) return;
    await _showResult(handover);
    if (mounted) Navigator.of(context).pop(true);
  }

  Future<void> _showResult(ShiftHandover handover) {
    return showDialog<void>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Đã chốt ca'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            _Line('Tiền mặt dự kiến', formatVnd(handover.expectedCash)),
            _Line('Tiền mặt đếm được', formatVnd(handover.closingCash)),
            _Line(
              'Chênh lệch',
              handover.variance == 0
                  ? 'Khớp'
                  : _varianceText(handover.variance),
              color:
                  handover.variance == 0 ? AppColors.success : AppColors.danger,
            ),
            const SizedBox(height: AppSpacing.sm),
            const Text(
              'Biên bản chờ Quản lý duyệt. Bạn đã được ra ca.',
              style: TextStyle(color: AppColors.muted),
            ),
          ],
        ),
        actions: <Widget>[
          FilledButton(
            onPressed: () => Navigator.of(dialogContext).pop(),
            child: const Text('Xong'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final preview = ref.watch(handoverPreviewProvider(widget.shift.id));
    return Scaffold(
      appBar: AppBar(title: const Text('Chốt ca')),
      body: preview.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (error, _) => ErrorView(
          error: error,
          onRetry: () =>
              ref.invalidate(handoverPreviewProvider(widget.shift.id)),
        ),
        data: _buildForm,
      ),
    );
  }

  Widget _buildForm(HandoverPreview preview) {
    if (preview.alreadySubmitted) {
      return const EmptyView(
        icon: Icons.task_alt_rounded,
        title: 'Ca này đã được chốt',
        message: 'Biên bản đã nộp, không thể nộp lại.',
      );
    }
    final needsOpening = preview.openingCash == null;
    final closing = ShiftRules.parseMoney(_closing.text);
    final opening = needsOpening ? ShiftRules.parseMoney(_opening.text) : null;
    final expected = preview.expectedCash ??
        (needsOpening && opening == null
            ? null
            : (opening ?? 0) + preview.cashSales - preview.cashRefunds);
    final variance = closing == null || expected == null
        ? null
        : ShiftRules.variance(closingCash: closing, expectedCash: expected);

    return ListView(
      padding: const EdgeInsets.all(AppSpacing.lg),
      children: <Widget>[
        Text(
          '${widget.shift.shiftName} · ${ShiftRules.timeRange(widget.shift)}',
          style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600),
        ),
        const SizedBox(height: 2),
        Text(
          'Từ ${formatDayClock(preview.windowFrom)} đến ${formatDayClock(preview.windowTo)} · ${preview.paymentCount} giao dịch',
          style: const TextStyle(color: AppColors.muted, fontSize: 12.5),
        ),
        const SizedBox(height: AppSpacing.md),
        if (preview.pendingTransactions > 0)
          Padding(
            padding: const EdgeInsets.only(bottom: AppSpacing.md),
            child: InlineBanner(
              icon: Icons.hourglass_bottom_rounded,
              message:
                  'Còn ${preview.pendingTransactions} giao dịch thu/hoàn đang chờ xác nhận. Hãy xác nhận hoặc hủy trước khi chốt ca.',
              foreground: AppColors.danger,
              background: AppColors.dangerSoft,
            ),
          ),
        AppCard(
          child: Column(
            children: <Widget>[
              _Line(
                  'Tiền mặt đầu ca',
                  preview.openingCash == null
                      ? 'Chưa nhập'
                      : formatVnd(preview.openingCash!)),
              _Line('Thu tiền mặt', formatVnd(preview.cashSales)),
              _Line('Hoàn tiền mặt', '- ${formatVnd(preview.cashRefunds)}'),
              const Divider(height: AppSpacing.lg),
              _Line('Tiền mặt dự kiến trong két',
                  expected == null ? '—' : formatVnd(expected),
                  bold: true),
              const Divider(height: AppSpacing.lg),
              _Line('Chuyển khoản', formatVnd(preview.transferSales)),
              _Line('Quẹt thẻ (POS)', formatVnd(preview.cardSales)),
              _Line('Khác', formatVnd(preview.otherSales)),
              _Line('Tổng doanh thu ca', formatVnd(preview.totalSales),
                  bold: true),
            ],
          ),
        ),
        const SizedBox(height: AppSpacing.lg),
        if (needsOpening) ...<Widget>[
          TextField(
            key: const Key('handover_opening'),
            controller: _opening,
            enabled: !_submitting,
            keyboardType: TextInputType.number,
            inputFormatters: <TextInputFormatter>[
              FilteringTextInputFormatter.allow(RegExp(r'[0-9.,\s]')),
            ],
            onChanged: (_) => setState(() {}),
            decoration: InputDecoration(
              labelText: 'Tiền mặt đầu ca (đ)',
              helperText: 'Chưa nhập khi Vào ca, nhập bổ sung tại đây.',
              errorText: _openingError,
            ),
          ),
          const SizedBox(height: AppSpacing.md),
        ],
        TextField(
          key: const Key('handover_closing'),
          controller: _closing,
          enabled: !_submitting,
          keyboardType: TextInputType.number,
          inputFormatters: <TextInputFormatter>[
            FilteringTextInputFormatter.allow(RegExp(r'[0-9.,\s]')),
          ],
          decoration: InputDecoration(
            labelText: 'Tiền mặt đếm được cuối ca (đ)',
            errorText: _closingError,
          ),
        ),
        if (variance != null) ...<Widget>[
          const SizedBox(height: AppSpacing.sm),
          Text(
            variance == 0
                ? 'Khớp với số liệu hệ thống.'
                : _varianceText(variance),
            style: TextStyle(
              fontWeight: FontWeight.w600,
              color: variance == 0 ? AppColors.success : AppColors.danger,
            ),
          ),
        ],
        const SizedBox(height: AppSpacing.md),
        TextField(
          key: const Key('handover_note'),
          controller: _note,
          enabled: !_submitting,
          maxLength: 1000,
          maxLines: 2,
          decoration: const InputDecoration(
            labelText: 'Ghi chú (giải trình chênh lệch, nếu có)',
          ),
        ),
        const SizedBox(height: AppSpacing.lg),
        FilledButton.icon(
          key: const Key('handover_submit'),
          onPressed:
              _submitting || !preview.canSubmit ? null : () => _submit(preview),
          icon: _submitting
              ? const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(strokeWidth: 2),
                )
              : const Icon(Icons.task_alt_rounded, size: 18),
          label: const Text('Nộp biên bản & ra ca'),
        ),
        if (!preview.canSubmit)
          const Padding(
            padding: EdgeInsets.only(top: AppSpacing.sm),
            child: Text(
              'Chưa thể nộp: hãy xử lý hết giao dịch đang chờ rồi kéo quay lại.',
              style: TextStyle(color: AppColors.muted, fontSize: 12.5),
            ),
          ),
      ],
    );
  }
}

/// `Thừa 20.000 đ` / `Thiếu 50.000 đ`.
String _varianceText(int variance) => variance > 0
    ? 'Thừa ${formatVnd(variance)}'
    : 'Thiếu ${formatVnd(-variance)}';

class _Line extends StatelessWidget {
  const _Line(this.label, this.value, {this.bold = false, this.color});

  final String label;
  final String value;
  final bool bold;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final style = TextStyle(
      fontWeight: bold ? FontWeight.w700 : FontWeight.w400,
      color: color,
    );
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 3),
      child: Row(
        children: <Widget>[
          Expanded(child: Text(label, style: style)),
          Text(value, style: style),
        ],
      ),
    );
  }
}
