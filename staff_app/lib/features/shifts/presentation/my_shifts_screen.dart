import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../app/theme.dart';
import '../../../core/config/app_config.dart';
import '../../../core/util/format.dart';
import '../../../shared/ui_actions.dart';
import '../../../shared/widgets/app_card.dart';
import '../../../shared/widgets/live_list_view.dart';
import '../../../shared/widgets/state_views.dart';
import '../application/shift_providers.dart';
import '../domain/shift_models.dart';
import '../domain/shift_rules.dart';
import 'check_in_dialog.dart';
import 'handover_screen.dart';

/// Tab "Ca làm": ca của tôi, Vào ca / Ra ca và chốt ca (thu ngân).
class MyShiftsScreen extends ConsumerStatefulWidget {
  const MyShiftsScreen({super.key});

  @override
  ConsumerState<MyShiftsScreen> createState() => _MyShiftsScreenState();
}

class _MyShiftsScreenState extends ConsumerState<MyShiftsScreen> {
  Timer? _tick;

  @override
  void initState() {
    super.initState();
    // Làm mới đồng hồ để nút Vào ca tự mở đúng giờ mà không cần tải lại.
    _tick = Timer.periodic(AppConfig.shiftClockTick, (_) {
      if (mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    _tick?.cancel();
    super.dispose();
  }

  Future<void> _refresh() async {
    final messenger = ScaffoldMessenger.of(context);
    try {
      await ref.read(myShiftsProvider.notifier).reload();
    } on Object catch (error) {
      messenger
        ..hideCurrentSnackBar()
        ..showSnackBar(SnackBar(content: Text(errorMessage(error))));
    }
  }

  Future<void> _checkIn(StaffShift shift, MyShifts data) async {
    final input = await showCheckInDialog(
      context,
      shift: shift,
      cashier: data.cashier,
      requireCode: data.requireCheckinCode,
      suggestedOpeningCash: data.suggestedOpeningCash,
    );
    if (input == null || !mounted) return;
    final controller = ref.read(myShiftsProvider.notifier);
    await runGuarded(
      context,
      () => controller.checkIn(
        shift.id,
        openingCash: input.openingCash,
        checkinCode: input.checkinCode,
      ),
      success: 'Đã vào ca ${shift.shiftName}.',
      onError: (_) => controller.reload().catchError((_) {}),
    );
  }

  Future<void> _checkOut(StaffShift shift) async {
    final confirmed = await confirmDialog(
      context,
      title: 'Ra ca?',
      message: 'Kết thúc ${shift.shiftName} và ghi nhận giờ ra ca bây giờ.',
      confirmLabel: 'Ra ca',
    );
    if (!confirmed || !mounted) return;
    final controller = ref.read(myShiftsProvider.notifier);
    await runGuarded(
      context,
      () => controller.checkOut(shift.id),
      success: 'Đã ra ca.',
      // HANDOVER_REQUIRED / ca đã đổi trạng thái: tải lại để hiện đúng nút.
      onError: (_) => controller.reload().catchError((_) {}),
    );
  }

  Future<void> _handover(StaffShift shift) async {
    final done = await Navigator.of(context).push<bool>(
      MaterialPageRoute<bool>(builder: (_) => HandoverScreen(shift: shift)),
    );
    if (done == true) await _refresh();
  }

  @override
  Widget build(BuildContext context) {
    final async = ref.watch(myShiftsProvider);
    final controller = ref.read(myShiftsProvider.notifier);
    final now = controller.now();

    return Scaffold(
      appBar: AppBar(title: const Text('Ca của tôi')),
      body: async.when(
        loading: () => const ListSkeleton(),
        error: (error, _) => ErrorView(
          error: error,
          onRetry: () => ref.invalidate(myShiftsProvider),
        ),
        data: (data) {
          final shifts = ShiftRules.sortForDisplay(data.shifts);
          return RefreshIndicator(
            onRefresh: _refresh,
            child: shifts.isEmpty
                ? ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    children: const <Widget>[
                      SizedBox(height: 80),
                      EmptyView(
                        icon: Icons.event_busy_outlined,
                        title: 'Chưa có ca nào',
                        message:
                            'Bạn chưa được xếp ca trong những ngày tới. Liên hệ Quản lý nếu cần.',
                      ),
                    ],
                  )
                : ListView.separated(
                    physics: const AlwaysScrollableScrollPhysics(),
                    padding: const EdgeInsets.all(AppSpacing.lg),
                    itemCount: shifts.length,
                    separatorBuilder: (_, __) =>
                        const SizedBox(height: AppSpacing.sm),
                    itemBuilder: (context, index) {
                      final shift = shifts[index];
                      return ShiftCard(
                        shift: shift,
                        cashier: data.cashier,
                        now: now,
                        onCheckIn: () => _checkIn(shift, data),
                        onCheckOut: () => _checkOut(shift),
                        onHandover: () => _handover(shift),
                      );
                    },
                  ),
          );
        },
      ),
    );
  }
}

/// Thẻ một ca: tên, giờ, trạng thái và hành động hợp lệ ở thời điểm [now].
class ShiftCard extends StatelessWidget {
  const ShiftCard({
    super.key,
    required this.shift,
    required this.cashier,
    required this.now,
    required this.onCheckIn,
    required this.onCheckOut,
    required this.onHandover,
  });

  final StaffShift shift;
  final bool cashier;
  final DateTime now;
  final VoidCallback onCheckIn;
  final VoidCallback onCheckOut;
  final VoidCallback onHandover;

  (Color, Color) _colors() {
    switch (shift.status) {
      case ShiftStatus.checkedIn:
        return (AppColors.success, AppColors.successSoft);
      case ShiftStatus.scheduled:
        return (AppColors.info, AppColors.infoSoft);
      case ShiftStatus.completed:
        return (AppColors.muted, AppColors.neutralSoft);
      case ShiftStatus.absent:
        return (AppColors.danger, AppColors.dangerSoft);
      case ShiftStatus.cancelled:
        return (AppColors.muted, AppColors.neutralSoft);
    }
  }

  @override
  Widget build(BuildContext context) {
    final (fg, bg) = _colors();
    final hint = ShiftRules.hint(shift, now);
    final handover = shift.handover;
    final canCheckIn = ShiftRules.canCheckIn(shift, now);
    final mustHandover = ShiftRules.mustHandover(shift, cashier: cashier);
    final plainOut = ShiftRules.canPlainCheckOut(shift, cashier: cashier);

    return AppCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Row(
            children: <Widget>[
              Expanded(
                child: Text(
                  shift.shiftName,
                  style: const TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ),
              StatusPill(label: shift.status.label, foreground: fg, background: bg),
            ],
          ),
          const SizedBox(height: 2),
          Text(
            '${shift.workDate} · ${ShiftRules.timeRange(shift)}'
            '${shift.dutyRole == null ? '' : ' · ${shift.dutyRole!.label}'}',
            style: const TextStyle(color: AppColors.muted, fontSize: 12.5),
          ),
          if (hint != null) ...<Widget>[
            const SizedBox(height: AppSpacing.xs),
            Text(hint, style: const TextStyle(fontSize: 13)),
          ],
          if (shift.note != null && shift.note!.isNotEmpty) ...<Widget>[
            const SizedBox(height: AppSpacing.xs),
            Text(
              shift.note!,
              style: const TextStyle(color: AppColors.muted, fontSize: 12.5),
            ),
          ],
          if (handover != null) ...<Widget>[
            const SizedBox(height: AppSpacing.sm),
            _HandoverLine(handover: handover),
          ],
          if (canCheckIn || mustHandover || plainOut) ...<Widget>[
            const SizedBox(height: AppSpacing.md),
            if (canCheckIn)
              FilledButton.icon(
                key: Key('shift_${shift.id}_check_in'),
                onPressed: onCheckIn,
                icon: const Icon(Icons.login_rounded, size: 18),
                label: const Text('Vào ca'),
              ),
            if (mustHandover)
              FilledButton.icon(
                key: Key('shift_${shift.id}_handover'),
                onPressed: onHandover,
                icon: const Icon(Icons.task_alt_rounded, size: 18),
                label: const Text('Chốt ca & ra ca'),
              ),
            if (plainOut)
              OutlinedButton.icon(
                key: Key('shift_${shift.id}_check_out'),
                onPressed: onCheckOut,
                icon: const Icon(Icons.logout_rounded, size: 18),
                label: const Text('Ra ca'),
              ),
          ],
        ],
      ),
    );
  }
}

class _HandoverLine extends StatelessWidget {
  const _HandoverLine({required this.handover});

  final HandoverSummary handover;

  @override
  Widget build(BuildContext context) {
    final variance = handover.variance;
    final text = variance == 0
        ? 'Khớp tiền mặt'
        : variance > 0
        ? 'Thừa ${formatVnd(variance)}'
        : 'Thiếu ${formatVnd(-variance)}';
    final color = switch (handover.status) {
      HandoverStatus.approved => AppColors.success,
      HandoverStatus.flagged => AppColors.danger,
      HandoverStatus.pendingReview => AppColors.warning,
    };
    return Row(
      children: <Widget>[
        Icon(Icons.receipt_long_outlined, size: 16, color: color),
        const SizedBox(width: 6),
        Expanded(
          child: Text(
            'Biên bản: ${handover.status.label} · $text',
            style: TextStyle(color: color, fontSize: 13),
          ),
        ),
      ],
    );
  }
}
