"use client";

import { useState } from "react";
import { ApiError } from "@/lib/api/client";
import type { AssignableStaff, ShiftTemplate, StaffShift } from "@/lib/api/types";
import { describeError, type ErrorInfo } from "@/lib/errors";
import { formatDateTime, formatVnd } from "@/lib/format";
import { useForm } from "@/hooks/useForm";
import { toast } from "@/stores/toast";
import { Button } from "@/components/ui/Button";
import { Badge, Banner } from "@/components/ui/Feedback";
import { Checkbox, Field, Input, Select, Textarea } from "@/components/ui/Field";
import { FormError } from "@/components/ui/FormError";
import { Modal } from "@/components/ui/Modal";
import { ReasonDialog } from "@/components/ui/ReasonDialog";
import { useAdjustShift, useBulkCreateShifts, useCancelShift, useCopyWeek, useCreateShift, useMarkAbsent, useUpdateShift } from "./api";
import {
  DUTY_LABEL,
  DUTY_ROLES,
  HANDOVER_STATUS_LABEL,
  HANDOVER_STATUS_TONE,
  CHECKIN_EARLY_MINUTES,
  SHIFT_ERROR_MESSAGE,
  SHIFT_STATUS_LABEL,
  SHIFT_STATUS_TONE,
  addDays,
  adjustDefaults,
  adjustTimesLocked,
  buildBulkItems,
  canAdjustShift,
  canEditShift,
  canMarkAbsent,
  dayHeader,
  formatVariance,
  isoToLocalInput,
  localInputToIso,
  parseVnd,
  rowErrorIndex,
  shiftPayload,
  timeRange,
  validateAdjustForm,
  validateCopyWeek,
  validateShiftForm,
  type AdjustForm,
  type ShiftForm,
} from "./shiftUtils";

/** Thông điệp lỗi của module ca ưu tiên bản tiếng Việt cục bộ, còn lại dùng thông điệp chung. */
function shiftErrorMessage(info: ErrorInfo): string {
  return SHIFT_ERROR_MESSAGE[info.code] ?? info.message;
}

/** Danh sách lỗi theo dòng của thao tác hàng loạt (`details[].field = "items[i]"`). */
function RowErrors({ errors }: { errors: string[] }) {
  if (errors.length === 0) return null;
  return (
    <Banner tone="danger" title="Không tạo ca nào vì có dòng lỗi (toàn bộ hoặc không có gì)">
      <ul className="mt-1 list-disc space-y-0.5 pl-4">
        {errors.slice(0, 10).map((m, i) => (
          <li key={i}>{m}</li>
        ))}
      </ul>
      {errors.length > 10 && <p className="mt-1">… và {errors.length - 10} lỗi khác.</p>}
    </Banner>
  );
}

// ------------------------------------------------------------------------------------------------ Tạo / sửa một ca

export function ShiftFormModal({
  shift,
  staff,
  templates,
  presetUserId,
  presetDate,
  onClose,
}: {
  shift: StaffShift | null;
  staff: AssignableStaff[];
  templates: ShiftTemplate[];
  presetUserId?: number;
  presetDate?: string;
  onClose: () => void;
}) {
  const create = useCreateShift();
  const update = useUpdateShift();
  const pending = create.isPending || update.isPending;
  const usable = shift?.templateId != null && templates.some((t) => t.id === shift.templateId);
  const { values, errors, set, setErrors } = useForm<ShiftForm>({
    userId: String(shift?.userId ?? presetUserId ?? ""),
    workDate: shift?.workDate ?? presetDate ?? "",
    templateId: shift ? (usable ? String(shift.templateId) : "") : templates[0] ? String(templates[0].id) : "",
    shiftName: shift?.shiftName ?? "",
    startTime: shift?.startTime ?? "08:00",
    endTime: shift?.endTime ?? "12:00",
    dutyRole: shift?.dutyRole ?? "",
    note: shift?.note ?? "",
  });
  const [apiError, setApiError] = useState<ErrorInfo | null>(null);
  const custom = values.templateId === "";

  async function submit() {
    const e = validateShiftForm(values);
    setErrors(e);
    if (Object.keys(e).length > 0) return;
    setApiError(null);
    const body = shiftPayload(values);
    try {
      if (shift) {
        await update.mutateAsync({ id: shift.id, ...body, version: shift.version });
        toast.success("Đã cập nhật ca.");
      } else {
        await create.mutateAsync(body);
        toast.success("Đã xếp ca.");
      }
      onClose();
    } catch (err) {
      const info = describeError(err);
      setErrors({
        userId: info.fields.userId,
        workDate: info.fields.workDate,
        shiftName: info.fields.shiftName,
        startTime: info.fields.startTime,
        endTime: info.fields.endTime,
        note: info.fields.note,
      });
      setApiError({ ...info, message: shiftErrorMessage(info) });
    }
  }

  return (
    <Modal
      open
      title={shift ? "Sửa ca làm việc" : "Xếp ca làm việc"}
      description={shift ? "Chỉ sửa được ca chưa vào ca và chưa kết thúc." : "Một nhân viên có thể có nhiều ca trong ngày nếu không trùng giờ."}
      onClose={onClose}
      dismissible={!pending}
      footer={
        <>
          <Button onClick={onClose} disabled={pending}>
            Hủy
          </Button>
          <Button variant="primary" loading={pending} onClick={() => void submit()}>
            {shift ? "Lưu" : "Xếp ca"}
          </Button>
        </>
      }
    >
      <form
        className="space-y-4"
        noValidate
        onSubmit={(e) => {
          e.preventDefault();
          void submit();
        }}
      >
        <FormError info={apiError} onReload={onClose} hasFieldErrors={Object.values(errors).some(Boolean)} />
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Nhân viên" required error={errors.userId}>
            <Select data-autofocus value={values.userId} onChange={(e) => set("userId", e.target.value)}>
              <option value="">Chọn nhân viên</option>
              {staff.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.fullName} ({s.username})
                </option>
              ))}
            </Select>
          </Field>
          <Field label="Ngày làm việc" required error={errors.workDate}>
            <Input type="date" value={values.workDate} onChange={(e) => set("workDate", e.target.value)} />
          </Field>
        </div>
        <Field label="Mẫu ca" hint="Chọn “Giờ riêng” để tự nhập tên và giờ cho riêng ca này.">
          <Select value={values.templateId} onChange={(e) => set("templateId", e.target.value)}>
            {templates.map((t) => (
              <option key={t.id} value={t.id}>
                {t.name} ({timeRange(t.startTime, t.endTime, t.overnight)})
              </option>
            ))}
            <option value="">Giờ riêng</option>
          </Select>
        </Field>
        {custom && (
          <div className="grid gap-4 sm:grid-cols-3">
            <Field label="Tên ca" required error={errors.shiftName}>
              <Input maxLength={100} value={values.shiftName} onChange={(e) => set("shiftName", e.target.value)} />
            </Field>
            <Field label="Bắt đầu" required error={errors.startTime}>
              <Input type="time" value={values.startTime} onChange={(e) => set("startTime", e.target.value)} />
            </Field>
            <Field label="Kết thúc" required error={errors.endTime}>
              <Input type="time" value={values.endTime} onChange={(e) => set("endTime", e.target.value)} />
            </Field>
          </div>
        )}
        <Field label="Vai trò trực" hint="Chỉ để hiển thị; quyền chốt ca theo quyền thu ngân của nhân viên.">
          <Select value={values.dutyRole} onChange={(e) => set("dutyRole", e.target.value as ShiftForm["dutyRole"])}>
            <option value="">Không chỉ định</option>
            {DUTY_ROLES.map((r) => (
              <option key={r} value={r}>
                {DUTY_LABEL[r]}
              </option>
            ))}
          </Select>
        </Field>
        <Field label="Ghi chú" error={errors.note}>
          <Textarea rows={2} maxLength={550} value={values.note} onChange={(e) => set("note", e.target.value)} />
        </Field>
        <button type="submit" className="hidden" aria-hidden="true" tabIndex={-1} />
      </form>
    </Modal>
  );
}

// ------------------------------------------------------------------------------------------------ Chỉnh chấm công

export function AdjustModal({ shift, onClose }: { shift: StaffShift; onClose: () => void }) {
  const adjust = useAdjustShift();
  const locked = adjustTimesLocked(shift);
  const defaults = adjustDefaults(shift);
  const { values, errors, set, setErrors } = useForm<AdjustForm>({
    checkIn: defaults.checkIn,
    checkOut: defaults.checkOut,
    openingCash: shift.openingCash === null ? "" : String(shift.openingCash),
    reason: "",
  });
  const [apiError, setApiError] = useState<ErrorInfo | null>(null);

  async function submit() {
    const e = validateAdjustForm(values, shift.checkInAt !== null, Date.now(), shift.startAt);
    setErrors(e);
    if (Object.keys(e).length > 0) return;
    setApiError(null);
    // Chỉ gửi trường người dùng đã đổi để audit ghi đúng thay đổi.
    const body: Parameters<typeof adjust.mutateAsync>[0] = { id: shift.id, reason: values.reason.trim(), version: shift.version };
    if (values.checkIn && values.checkIn !== isoToLocalInput(shift.checkInAt)) body.checkInAt = localInputToIso(values.checkIn) ?? undefined;
    if (values.checkOut && values.checkOut !== isoToLocalInput(shift.checkOutAt)) body.checkOutAt = localInputToIso(values.checkOut) ?? undefined;
    if (values.openingCash.trim() && parseVnd(values.openingCash) !== shift.openingCash) body.openingCash = parseVnd(values.openingCash) ?? undefined;
    try {
      await adjust.mutateAsync(body);
      toast.success("Đã chỉnh chấm công.");
      onClose();
    } catch (err) {
      const info = describeError(err);
      setErrors({ checkIn: info.fields.checkInAt, checkOut: info.fields.checkOutAt, openingCash: info.fields.openingCash, reason: info.fields.reason });
      setApiError({ ...info, message: shiftErrorMessage(info) });
    }
  }

  return (
    <Modal
      open
      title="Chỉnh chấm công"
      description={`${shift.userFullName ?? ""} · ${shift.shiftName} · ${shift.workDate}. Mọi chỉnh sửa được ghi nhật ký kèm lý do.`}
      onClose={onClose}
      dismissible={!adjust.isPending}
      footer={
        <>
          <Button onClick={onClose} disabled={adjust.isPending}>
            Hủy
          </Button>
          <Button variant="primary" loading={adjust.isPending} onClick={() => void submit()}>
            Lưu chỉnh sửa
          </Button>
        </>
      }
    >
      <form
        className="space-y-4"
        noValidate
        onSubmit={(e) => {
          e.preventDefault();
          void submit();
        }}
      >
        <FormError info={apiError} onReload={onClose} hasFieldErrors={Object.values(errors).some(Boolean)} />
        {locked && (
          <Banner tone="warn" title="Ca đã có phiếu chốt ca">
            Không đổi được giờ vào/ra vì sẽ làm lệch số liệu đã chốt. Chỉ ghi chú lý do hoặc đổi tiền đầu ca nếu cần.
          </Banner>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Giờ vào ca" required={shift.checkInAt === null} error={errors.checkIn} hint={`Giờ Việt Nam; không ở tương lai, không sớm hơn ${CHECKIN_EARLY_MINUTES} phút trước giờ bắt đầu ca.`}>
            <Input type="datetime-local" disabled={locked} value={values.checkIn} onChange={(e) => set("checkIn", e.target.value)} />
          </Field>
          <Field label="Giờ tan ca" error={errors.checkOut} hint="Để trống nếu ca vẫn đang làm.">
            <Input type="datetime-local" disabled={locked} value={values.checkOut} onChange={(e) => set("checkOut", e.target.value)} />
          </Field>
        </div>
        <Field label="Tiền mặt đầu ca (VND)" error={errors.openingCash} hint="Chỉ dùng cho ca thu ngân.">
          <Input inputMode="numeric" value={values.openingCash} onChange={(e) => set("openingCash", e.target.value)} />
        </Field>
        <Field label="Lý do chỉnh" required error={errors.reason}>
          <Textarea data-autofocus rows={2} maxLength={550} value={values.reason} onChange={(e) => set("reason", e.target.value)} />
        </Field>
        <button type="submit" className="hidden" aria-hidden="true" tabIndex={-1} />
      </form>
    </Modal>
  );
}

// ------------------------------------------------------------------------------------------------ Chi tiết một ca + thao tác

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex justify-between gap-4 border-b border-line py-2 last:border-b-0">
      <dt className="text-ink-3">{label}</dt>
      <dd className="text-right font-medium">{children}</dd>
    </div>
  );
}

export function ShiftDetailModal({
  shift,
  onEdit,
  onAdjust,
  onClose,
}: {
  shift: StaffShift;
  onEdit: () => void;
  onAdjust: () => void;
  onClose: () => void;
}) {
  const cancel = useCancelShift();
  const absent = useMarkAbsent();
  const [dialog, setDialog] = useState<"cancel" | "absent" | null>(null);
  const [now] = useState(() => Date.now()); // mốc lúc mở hộp thoại (render phải thuần, không gọi Date.now trực tiếp)
  const h = shift.handover;

  return (
    <>
      <Modal
        open={dialog === null}
        title={shift.shiftName}
        description={`${shift.userFullName ?? "Nhân viên"} · ${shift.workDate} · ${timeRange(shift.startTime, shift.endTime, shift.overnight)}`}
        onClose={onClose}
        footer={
          <>
            {canEditShift(shift, now) && <Button onClick={onEdit}>Sửa ca</Button>}
            {canEditShift(shift, now) && (
              <Button variant="danger" onClick={() => setDialog("cancel")}>
                Hủy ca
              </Button>
            )}
            {canMarkAbsent(shift, now) && <Button onClick={() => setDialog("absent")}>Đánh vắng</Button>}
            {canAdjustShift(shift, now) && <Button onClick={onAdjust}>Chỉnh chấm công</Button>}
            <Button onClick={onClose}>Đóng</Button>
          </>
        }
      >
        <dl className="text-sm">
          <Row label="Trạng thái">
            <Badge tone={SHIFT_STATUS_TONE[shift.status]}>{SHIFT_STATUS_LABEL[shift.status]}</Badge>
          </Row>
          <Row label="Vai trò trực">{shift.dutyRole ? DUTY_LABEL[shift.dutyRole] : "—"}</Row>
          <Row label="Vào ca">
            {formatDateTime(shift.checkInAt)}
            {shift.lateMinutes !== null && shift.lateMinutes > 0 && <span className="ml-1 text-warn">(muộn {shift.lateMinutes} phút)</span>}
          </Row>
          <Row label="Tan ca">
            {formatDateTime(shift.checkOutAt)}
            {shift.autoCheckedOut && <span className="ml-1 text-ink-3">(hệ thống tự tan ca)</span>}
          </Row>
          <Row label="Tiền mặt đầu ca">{formatVnd(shift.openingCash)}</Row>
          <Row label="Phiếu chốt ca">
            {h ? (
              <span className="inline-flex flex-wrap items-center justify-end gap-2">
                <Badge tone={HANDOVER_STATUS_TONE[h.status]}>{HANDOVER_STATUS_LABEL[h.status]}</Badge>
                <span>{formatVariance(h.variance)}</span>
              </span>
            ) : (
              "Chưa có"
            )}
          </Row>
          {shift.note && <Row label="Ghi chú">{shift.note}</Row>}
          {shift.status === "CANCELLED" && <Row label="Lý do hủy">{shift.cancelReason ?? "—"}</Row>}
        </dl>
      </Modal>
      <ReasonDialog
        open={dialog === "cancel"}
        title="Hủy ca làm việc"
        description={`${shift.userFullName ?? ""} · ${shift.shiftName} · ${shift.workDate}`}
        confirmLabel="Hủy ca"
        tone="danger"
        reason="required"
        reasonLabel="Lý do hủy ca"
        onSubmit={async ({ reason }) => {
          await cancel.mutateAsync({ id: shift.id, reason, version: shift.version });
          toast.success("Đã hủy ca.");
          onClose();
        }}
        onClose={() => setDialog(null)}
        onReload={() => setDialog(null)}
      />
      <ReasonDialog
        open={dialog === "absent"}
        title="Đánh vắng"
        description="Chỉ dùng cho ca đã bắt đầu mà nhân viên chưa vào ca. Hệ thống không tự đánh vắng."
        confirmLabel="Đánh vắng"
        tone="danger"
        reason="optional"
        reasonLabel="Ghi chú (tùy chọn)"
        onSubmit={async ({ reason }) => {
          await absent.mutateAsync({ id: shift.id, note: reason, version: shift.version });
          toast.success("Đã đánh vắng.");
          onClose();
        }}
        onClose={() => setDialog(null)}
        onReload={() => setDialog(null)}
      />
    </>
  );
}

// ------------------------------------------------------------------------------------------------ Xếp hàng loạt

export function BulkModal({
  staff,
  templates,
  dates,
  onClose,
}: {
  staff: AssignableStaff[];
  templates: ShiftTemplate[];
  dates: string[];
  onClose: () => void;
}) {
  const bulk = useBulkCreateShifts();
  const [templateId, setTemplateId] = useState(templates[0] ? String(templates[0].id) : "");
  const [userIds, setUserIds] = useState<number[]>([]);
  const [days, setDays] = useState<string[]>(dates);
  const [formError, setFormError] = useState<string | null>(null);
  const [apiError, setApiError] = useState<ErrorInfo | null>(null);
  const [rowErrors, setRowErrors] = useState<string[]>([]);

  const toggle = <T,>(list: T[], v: T): T[] => (list.includes(v) ? list.filter((x) => x !== v) : [...list, v]);
  const total = userIds.length * days.length;

  async function submit() {
    if (!templateId) return setFormError("Chọn mẫu ca.");
    if (userIds.length === 0) return setFormError("Chọn ít nhất một nhân viên.");
    if (days.length === 0) return setFormError("Chọn ít nhất một ngày.");
    setFormError(null);
    setApiError(null);
    setRowErrors([]);
    const items = buildBulkItems(Number(templateId), userIds, [...days].sort());
    try {
      const res = await bulk.mutateAsync({ items });
      toast.success(`Đã xếp ${res.created.length} ca.`);
      onClose();
    } catch (err) {
      const rows: string[] = [];
      if (err instanceof ApiError) {
        for (const d of err.details) {
          const i = rowErrorIndex(d.field);
          const item = i === null ? undefined : items[i];
          if (item) rows.push(`${staff.find((s) => s.id === item.userId)?.fullName ?? `#${item.userId}`} · ${dayHeader(item.workDate)}: ${d.message}`);
        }
      }
      setRowErrors(rows);
      if (rows.length === 0) setApiError(describeError(err));
    }
  }

  return (
    <Modal
      open
      title="Xếp ca hàng loạt"
      description="Một mẫu ca cho nhiều nhân viên và nhiều ngày trong tuần đang xem. Toàn bộ hoặc không có gì: một dòng lỗi thì không tạo ca nào."
      size="lg"
      onClose={onClose}
      dismissible={!bulk.isPending}
      footer={
        <>
          <Button onClick={onClose} disabled={bulk.isPending}>
            Hủy
          </Button>
          <Button variant="primary" loading={bulk.isPending} onClick={() => void submit()}>
            Xếp {total > 0 ? `${total} ca` : "ca"}
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <FormError info={apiError} onReload={onClose} />
        {formError && (
          <p role="alert" className="text-[13px] text-danger">
            {formError}
          </p>
        )}
        <RowErrors errors={rowErrors} />
        <Field label="Mẫu ca" required>
          <Select data-autofocus value={templateId} onChange={(e) => setTemplateId(e.target.value)}>
            {templates.map((t) => (
              <option key={t.id} value={t.id}>
                {t.name} ({timeRange(t.startTime, t.endTime, t.overnight)})
              </option>
            ))}
          </Select>
        </Field>
        <fieldset>
          <legend className="mb-1 text-[13px] font-medium">Ngày</legend>
          <div className="flex flex-wrap gap-x-4 gap-y-2">
            {dates.map((d) => (
              <Checkbox key={d} checked={days.includes(d)} onChange={() => setDays((p) => toggle(p, d))} label={dayHeader(d)} />
            ))}
          </div>
        </fieldset>
        <fieldset>
          <legend className="mb-1 text-[13px] font-medium">Nhân viên ({userIds.length} đã chọn)</legend>
          <div className="grid max-h-56 gap-2 overflow-y-auto rounded-ctl border border-line p-3 sm:grid-cols-2">
            {staff.map((s) => (
              <Checkbox key={s.id} checked={userIds.includes(s.id)} onChange={() => setUserIds((p) => toggle(p, s.id))} label={s.fullName} description={s.username} />
            ))}
          </div>
        </fieldset>
      </div>
    </Modal>
  );
}

// ------------------------------------------------------------------------------------------------ Sao chép tuần

export function CopyWeekModal({ source, onClose }: { source: string; onClose: () => void }) {
  const copy = useCopyWeek();
  const [target, setTarget] = useState(() => addDays(source, 7));
  const [src, setSrc] = useState(source);
  const [formError, setFormError] = useState<string | null>(null);
  const [apiError, setApiError] = useState<ErrorInfo | null>(null);
  const [rowErrors, setRowErrors] = useState<string[]>([]);

  async function submit() {
    const msg = validateCopyWeek(src, target);
    setFormError(msg);
    if (msg) return;
    setApiError(null);
    setRowErrors([]);
    try {
      const res = await copy.mutateAsync({ sourceWeekStart: src, targetWeekStart: target });
      toast.success(
        res.created.length === 0
          ? "Tuần nguồn không có ca nào để sao chép."
          : `Đã sao chép ${res.created.length} ca${res.skippedInactiveUsers > 0 ? `; bỏ qua ${res.skippedInactiveUsers} nhân viên không còn hoạt động` : ""}.`,
      );
      onClose();
    } catch (err) {
      const rows: string[] = [];
      if (err instanceof ApiError) for (const d of err.details) if (rowErrorIndex(d.field) !== null) rows.push(d.message);
      setRowErrors(rows);
      if (rows.length === 0) setApiError(describeError(err));
    }
  }

  return (
    <Modal
      open
      title="Sao chép lịch tuần"
      description="Sao chép các ca đã xếp (trừ ca đã hủy/vắng) sang tuần khác. Hai ngày đều phải là thứ Hai. Toàn bộ hoặc không có gì."
      onClose={onClose}
      dismissible={!copy.isPending}
      footer={
        <>
          <Button onClick={onClose} disabled={copy.isPending}>
            Hủy
          </Button>
          <Button variant="primary" loading={copy.isPending} onClick={() => void submit()}>
            Sao chép
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <FormError info={apiError} onReload={onClose} />
        <RowErrors errors={rowErrors} />
        {formError && (
          <p role="alert" className="text-[13px] text-danger">
            {formError}
          </p>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Tuần nguồn (thứ Hai)" required>
            <Input data-autofocus type="date" value={src} onChange={(e) => setSrc(e.target.value)} />
          </Field>
          <Field label="Tuần đích (thứ Hai)" required>
            <Input type="date" value={target} onChange={(e) => setTarget(e.target.value)} />
          </Field>
        </div>
      </div>
    </Modal>
  );
}
