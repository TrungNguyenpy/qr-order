"use client";

import { useState } from "react";
import type { ShiftTemplate } from "@/lib/api/types";
import { describeError, type ErrorInfo } from "@/lib/errors";
import { formatDateTime } from "@/lib/format";
import { useForm } from "@/hooks/useForm";
import { toast } from "@/stores/toast";
import { Button } from "@/components/ui/Button";
import { DataTable, type Column } from "@/components/ui/DataTable";
import { Badge, EmptyState, QueryBoundary } from "@/components/ui/Feedback";
import { Checkbox, Field, Input } from "@/components/ui/Field";
import { FormError } from "@/components/ui/FormError";
import { Modal } from "@/components/ui/Modal";
import { PageHeader, Toolbar } from "@/components/ui/PageHeader";
import { RowMenu } from "@/components/ui/RowMenu";
import { useCreateTemplate, useSetTemplateActive, useShiftTemplates, useUpdateTemplate } from "./api";
import { SHIFT_ERROR_MESSAGE, timeRange, validateTemplateForm, type TemplateForm } from "./shiftUtils";

function TemplateModal({ template, onClose }: { template: ShiftTemplate | null; onClose: () => void }) {
  const create = useCreateTemplate();
  const update = useUpdateTemplate();
  const pending = create.isPending || update.isPending;
  const { values, errors, set, setErrors } = useForm<TemplateForm>({
    name: template?.name ?? "",
    startTime: template?.startTime ?? "08:00",
    endTime: template?.endTime ?? "12:00",
  });
  const [apiError, setApiError] = useState<ErrorInfo | null>(null);

  const overnight = values.startTime !== "" && values.endTime !== "" && values.endTime < values.startTime;

  async function submit() {
    const e = validateTemplateForm(values);
    setErrors(e);
    if (Object.keys(e).length > 0) return;
    setApiError(null);
    const body = { name: values.name.trim(), startTime: values.startTime, endTime: values.endTime };
    try {
      if (template) {
        await update.mutateAsync({ id: template.id, ...body, version: template.version });
        toast.success("Đã cập nhật mẫu ca. Các ca đã xếp không bị đổi giờ.");
      } else {
        await create.mutateAsync(body);
        toast.success("Đã thêm mẫu ca.");
      }
      onClose();
    } catch (err) {
      const info = describeError(err);
      const taken = info.code === "SHIFT_TEMPLATE_NAME_TAKEN";
      setErrors({
        name: taken ? SHIFT_ERROR_MESSAGE.SHIFT_TEMPLATE_NAME_TAKEN : info.fields.name,
        startTime: info.fields.startTime,
        endTime: info.fields.endTime,
      });
      setApiError(taken ? null : info);
    }
  }

  return (
    <Modal
      open
      title={template ? "Sửa mẫu ca" : "Thêm mẫu ca"}
      description="Mẫu ca chỉ là giờ gợi ý; mỗi ca đã xếp giữ bản chụp giờ riêng nên sửa mẫu không làm đổi lịch cũ."
      onClose={onClose}
      dismissible={!pending}
      footer={
        <>
          <Button onClick={onClose} disabled={pending}>
            Hủy
          </Button>
          <Button variant="primary" loading={pending} onClick={() => void submit()}>
            {template ? "Lưu" : "Thêm mẫu ca"}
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
        <Field label="Tên ca" required error={errors.name} hint="Ví dụ: Ca sáng, Ca tối.">
          <Input data-autofocus maxLength={100} value={values.name} onChange={(e) => set("name", e.target.value)} />
        </Field>
        <div className="grid grid-cols-2 gap-4">
          <Field label="Giờ bắt đầu" required error={errors.startTime}>
            <Input type="time" value={values.startTime} onChange={(e) => set("startTime", e.target.value)} />
          </Field>
          <Field label="Giờ kết thúc" required error={errors.endTime}>
            <Input type="time" value={values.endTime} onChange={(e) => set("endTime", e.target.value)} />
          </Field>
        </div>
        {overnight && <p className="text-[13px] text-ink-2">Ca qua đêm: kết thúc vào ngày hôm sau.</p>}
        <button type="submit" className="hidden" aria-hidden="true" tabIndex={-1} />
      </form>
    </Modal>
  );
}

export function TemplatesPage() {
  const [showInactive, setShowInactive] = useState(false);
  const [editing, setEditing] = useState<ShiftTemplate | "new" | null>(null);
  const query = useShiftTemplates(showInactive);
  const setActive = useSetTemplateActive();

  async function toggle(t: ShiftTemplate) {
    try {
      await setActive.mutateAsync({ id: t.id, active: !t.active, version: t.version });
      toast.success(t.active ? "Đã ngừng dùng mẫu ca." : "Đã bật lại mẫu ca.");
    } catch (err) {
      toast.error(describeError(err).message);
    }
  }

  const columns: Column<ShiftTemplate>[] = [
    { key: "name", header: "Tên ca", cell: (t) => <span className="font-medium">{t.name}</span> },
    { key: "time", header: "Giờ làm", cell: (t) => timeRange(t.startTime, t.endTime, t.overnight) },
    {
      key: "status",
      header: "Trạng thái",
      cell: (t) => <Badge tone={t.active ? "ok" : "neutral"}>{t.active ? "Đang dùng" : "Ngừng dùng"}</Badge>,
    },
    { key: "updated", header: "Cập nhật", cell: (t) => <span className="text-ink-2">{formatDateTime(t.updatedAt)}</span> },
    {
      key: "actions",
      header: <span className="sr-only">Thao tác</span>,
      align: "right",
      cell: (t) => (
        <RowMenu
          label={`Thao tác với ${t.name}`}
          items={[
            { label: "Sửa", onSelect: () => setEditing(t) },
            { label: t.active ? "Ngừng dùng" : "Bật lại", onSelect: () => void toggle(t), danger: t.active },
          ]}
        />
      ),
    },
  ];

  return (
    <>
      <PageHeader
        title="Mẫu ca làm việc"
        description="Các ca có giờ cố định (Ca sáng, Ca tối...) để xếp lịch nhanh. Hỗ trợ ca qua đêm."
        actions={
          <Button variant="primary" onClick={() => setEditing("new")}>
            Thêm mẫu ca
          </Button>
        }
      />
      <Toolbar>
        <Checkbox checked={showInactive} onChange={setShowInactive} label="Hiện cả mẫu đã ngừng dùng" />
      </Toolbar>
      <QueryBoundary
        query={query}
        isEmpty={(d) => d.length === 0}
        empty={
          <EmptyState
            title="Chưa có mẫu ca"
            description="Tạo mẫu ca (ví dụ Ca sáng 07:00 - 12:00) rồi dùng để xếp lịch cho nhân viên."
            action={
              <Button variant="primary" onClick={() => setEditing("new")}>
                Thêm mẫu ca
              </Button>
            }
          />
        }
      >
        {(rows) => <DataTable caption="Danh sách mẫu ca" columns={columns} rows={rows} rowKey={(t) => t.id} rowClassName={(t) => (t.active ? undefined : "opacity-60")} />}
      </QueryBoundary>
      {editing && <TemplateModal template={editing === "new" ? null : editing} onClose={() => setEditing(null)} />}
    </>
  );
}
