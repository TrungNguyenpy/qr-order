"use client";

import { useMemo, useState } from "react";
import type { UseQueryResult } from "@tanstack/react-query";
import type { AssignableStaff, OverdueShifts, StaffShift } from "@/lib/api/types";
import { cn } from "@/lib/cn";
import { vnDate } from "@/features/reports/reportUtils";
import { Button } from "@/components/ui/Button";
import { Badge, Banner, EmptyState, ErrorState, QueryBoundary, TableSkeleton } from "@/components/ui/Feedback";
import { PageHeader } from "@/components/ui/PageHeader";
import { useAssignableStaff, useOverdueShifts, useShiftTemplates, useShifts } from "./api";
import { CheckinQrModal } from "./CheckinQrModal";
import { AdjustModal, BulkModal, CopyWeekModal, ShiftDetailModal, ShiftFormModal } from "./ShiftModals";
import { SHIFT_STATUS_LABEL, SHIFT_STATUS_TONE, addDays, dayHeader, groupShifts, mondayOf, shiftKey, timeRange, weekDates } from "./shiftUtils";

type Overlay =
  | { kind: "create"; userId?: number; date?: string }
  | { kind: "detail"; id: number }
  | { kind: "edit"; id: number }
  | { kind: "adjust"; id: number }
  | { kind: "bulk" }
  | { kind: "copy" }
  | { kind: "qr" }
  | null;

/** Chip một ca trong ô lưới. Ca đã hủy hiển thị mờ + gạch ngang để không nhầm là ca còn hiệu lực. */
function ShiftChip({ shift, onOpen }: { shift: StaffShift; onOpen: () => void }) {
  const cancelled = shift.status === "CANCELLED";
  return (
    <button
      type="button"
      onClick={onOpen}
      aria-label={`${shift.shiftName}, ${timeRange(shift.startTime, shift.endTime, shift.overnight)}, ${SHIFT_STATUS_LABEL[shift.status]}`}
      className={cn(
        "w-full rounded-ctl border border-line bg-surface px-2 py-1.5 text-left text-xs transition-colors hover:border-line-strong focus-visible:outline-2 focus-visible:outline-accent",
        cancelled && "opacity-50",
      )}
    >
      <span className={cn("block truncate font-medium", cancelled && "line-through")}>{shift.shiftName}</span>
      <span className="block text-ink-3">{timeRange(shift.startTime, shift.endTime, shift.overnight)}</span>
      <Badge tone={SHIFT_STATUS_TONE[shift.status]} className="mt-1">
        {SHIFT_STATUS_LABEL[shift.status]}
      </Badge>
      {shift.handover?.status === "PENDING_REVIEW" && <span className="mt-1 block text-warn">Chờ duyệt chốt ca</span>}
    </button>
  );
}

/** Ca quá hạn cần Manager xử lý: chưa vào ca (có thể đánh vắng) và chưa tan/chốt ca (có thể chỉnh chấm công). */
function OverduePanel({ query, onOpen }: { query: UseQueryResult<OverdueShifts>; onOpen: (id: number) => void }) {
  const d = query.data;
  if (query.isError && !d) return <ErrorState compact error={query.error} onRetry={() => void query.refetch()} />;
  if (!d) return null;
  const total = d.notCheckedIn.length + d.notCheckedOut.length;
  if (total === 0 && d.handoversPendingReview === 0) return null;

  const list = (title: string, items: StaffShift[]) =>
    items.length > 0 && (
      <div>
        <p className="mb-1 text-[13px] font-medium">
          {title} ({items.length})
        </p>
        <ul className="flex flex-wrap gap-2">
          {items.map((s) => (
            <li key={s.id}>
              <Button size="sm" onClick={() => onOpen(s.id)}>
                {s.userFullName ?? `#${s.userId}`} · {s.shiftName} · {s.workDate}
              </Button>
            </li>
          ))}
        </ul>
      </div>
    );

  return (
    <Banner tone="warn" title="Cần xử lý">
      <div className="mt-2 space-y-3">
        {list("Quá giờ chưa vào ca (đánh vắng hoặc chỉnh chấm công)", d.notCheckedIn)}
        {list("Quá giờ chưa tan ca / chưa chốt ca", d.notCheckedOut)}
        {d.handoversPendingReview > 0 && <p className="text-[13px]">{d.handoversPendingReview} phiếu chốt ca đang chờ Manager duyệt (mục Chốt ca).</p>}
      </div>
    </Banner>
  );
}

export function SchedulePage() {
  const today = vnDate(new Date());
  const [monday, setMonday] = useState(() => mondayOf(today));
  const [overlay, setOverlay] = useState<Overlay>(null);

  const days = useMemo(() => weekDates(monday), [monday]);
  const shiftsQuery = useShifts({ from: monday, to: addDays(monday, 6) });
  const staffQuery = useAssignableStaff();
  const templatesQuery = useShiftTemplates(false);
  const overdueQuery = useOverdueShifts();

  const staff = useMemo(() => staffQuery.data ?? [], [staffQuery.data]);
  const templates = useMemo(() => templatesQuery.data ?? [], [templatesQuery.data]);
  const shifts = useMemo(() => shiftsQuery.data ?? [], [shiftsQuery.data]);

  /** Hàng lưới = nhân viên có thể xếp ca + người đã có ca trong tuần nhưng không còn trong danh sách (bị khóa...). */
  const rows: AssignableStaff[] = useMemo(() => {
    const map = new Map<number, AssignableStaff>(staff.map((s) => [s.id, s]));
    for (const s of shifts) {
      if (!map.has(s.userId)) map.set(s.userId, { id: s.userId, username: "", fullName: s.userFullName ?? `#${s.userId}`, role: s.userRole ?? "STAFF" });
    }
    return [...map.values()].sort((a, b) => a.fullName.localeCompare(b.fullName, "vi"));
  }, [staff, shifts]);

  const grouped = useMemo(() => groupShifts(shifts), [shifts]);
  /** Ca quá hạn có thể thuộc tuần khác tuần đang xem, nên tìm cả trong danh sách quá hạn. */
  const byId = (id: number): StaffShift | null =>
    shifts.find((s) => s.id === id) ??
    overdueQuery.data?.notCheckedIn.find((s) => s.id === id) ??
    overdueQuery.data?.notCheckedOut.find((s) => s.id === id) ??
    null;
  const close = () => setOverlay(null);

  const detail = overlay?.kind === "detail" ? byId(overlay.id) : null;
  const editing = overlay?.kind === "edit" ? byId(overlay.id) : null;
  const adjusting = overlay?.kind === "adjust" ? byId(overlay.id) : null;

  return (
    <>
      <PageHeader
        title="Lịch ca làm việc"
        description="Xếp ca theo tuần, theo dõi chấm công và xử lý ca quá hạn."
        actions={
          <>
            <Button onClick={() => setOverlay({ kind: "qr" })}>Mã QR chấm công</Button>
            <Button onClick={() => setOverlay({ kind: "copy" })}>Sao chép tuần</Button>
            <Button onClick={() => setOverlay({ kind: "bulk" })} disabled={templates.length === 0 || staff.length === 0}>
              Xếp hàng loạt
            </Button>
            <Button variant="primary" onClick={() => setOverlay({ kind: "create" })}>
              Xếp ca
            </Button>
          </>
        }
      />

      <div className="mb-4 space-y-3">
        <OverduePanel query={overdueQuery} onOpen={(id) => setOverlay({ kind: "detail", id })} />
        {templatesQuery.isSuccess && templates.length === 0 && (
          <Banner tone="neutral" title="Chưa có mẫu ca đang dùng">
            Vẫn xếp được ca bằng giờ riêng. Tạo mẫu ca ở mục Mẫu ca để xếp nhanh và xếp hàng loạt.
          </Banner>
        )}
      </div>

      <div className="mb-3 flex flex-wrap items-center gap-2" role="group" aria-label="Chuyển tuần">
        <Button size="sm" onClick={() => setMonday(addDays(monday, -7))} aria-label="Tuần trước">
          ‹ Tuần trước
        </Button>
        <Button size="sm" onClick={() => setMonday(mondayOf(today))} disabled={monday === mondayOf(today)}>
          Tuần này
        </Button>
        <Button size="sm" onClick={() => setMonday(addDays(monday, 7))} aria-label="Tuần sau">
          Tuần sau ›
        </Button>
        <span className="ml-2 text-[13px] text-ink-2">
          {dayHeader(days[0]!)} – {dayHeader(days[6]!)}
        </span>
      </div>

      {staffQuery.isPending ? (
        <TableSkeleton rows={5} cols={8} />
      ) : staffQuery.isError && staff.length === 0 ? (
        <ErrorState error={staffQuery.error} onRetry={() => void staffQuery.refetch()} />
      ) : (
        <QueryBoundary
          query={shiftsQuery}
          skeleton={<TableSkeleton rows={5} cols={8} />}
          isEmpty={() => rows.length === 0}
          empty={<EmptyState title="Chưa có nhân viên để xếp ca" description="Tạo tài khoản STAFF, KITCHEN hoặc MANAGER ở mục Nhân viên trước." />}
        >
          {(data) => (
            <div className="space-y-3">
              {data.length === 0 && (
                <Banner tone="neutral" title="Tuần này chưa có ca nào">
                  Bấm “+” ở ô của nhân viên để xếp ca, hoặc dùng Xếp hàng loạt / Sao chép tuần.
                </Banner>
              )}
              <div className="overflow-x-auto rounded-card border border-line">
                <table className="w-full min-w-[960px] table-fixed border-collapse text-sm">
                  <caption className="sr-only">Lịch ca tuần từ {monday}</caption>
                  <thead>
                    <tr className="border-b border-line bg-surface">
                      <th scope="col" className="w-44 px-3 py-2.5 text-left text-xs font-medium uppercase tracking-wide text-ink-3">
                        Nhân viên
                      </th>
                      {days.map((d) => (
                        <th key={d} scope="col" className={cn("px-2 py-2.5 text-left text-xs font-medium uppercase tracking-wide", d === today ? "text-accent" : "text-ink-3")}>
                          {dayHeader(d)}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((u) => (
                      <tr key={u.id} className="border-b border-line align-top last:border-b-0">
                        <th scope="row" className="px-3 py-2 text-left font-normal">
                          <span className="block truncate font-medium">{u.fullName}</span>
                          <span className="text-xs text-ink-3">{u.role}</span>
                        </th>
                        {days.map((d) => {
                          const cell = grouped.get(shiftKey(u.id, d)) ?? [];
                          return (
                            <td key={d} className={cn("space-y-1 px-2 py-2", d === today && "bg-accent-soft/30")}>
                              {cell.map((s) => (
                                <ShiftChip key={s.id} shift={s} onOpen={() => setOverlay({ kind: "detail", id: s.id })} />
                              ))}
                              <button
                                type="button"
                                aria-label={`Xếp ca cho ${u.fullName} ngày ${dayHeader(d)}`}
                                onClick={() => setOverlay({ kind: "create", userId: u.id, date: d })}
                                className="w-full rounded-ctl border border-dashed border-line py-1 text-xs text-ink-3 hover:border-line-strong hover:text-ink"
                              >
                                +
                              </button>
                            </td>
                          );
                        })}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </QueryBoundary>
      )}

      {overlay?.kind === "qr" && <CheckinQrModal onClose={close} />}
      {overlay?.kind === "create" && <ShiftFormModal shift={null} staff={staff} templates={templates} presetUserId={overlay.userId} presetDate={overlay.date} onClose={close} />}
      {editing && <ShiftFormModal shift={editing} staff={staff} templates={templates} onClose={close} />}
      {adjusting && <AdjustModal shift={adjusting} onClose={close} />}
      {overlay?.kind === "bulk" && <BulkModal staff={staff} templates={templates} dates={days} onClose={close} />}
      {overlay?.kind === "copy" && <CopyWeekModal source={monday} onClose={close} />}
      {detail && (
        <ShiftDetailModal
          shift={detail}
          onEdit={() => setOverlay({ kind: "edit", id: detail.id })}
          onAdjust={() => setOverlay({ kind: "adjust", id: detail.id })}
          onClose={close}
        />
      )}
    </>
  );
}
