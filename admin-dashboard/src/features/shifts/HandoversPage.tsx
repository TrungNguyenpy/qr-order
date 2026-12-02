"use client";

import { useState } from "react";
import type { HandoverStatus, ShiftHandover } from "@/lib/api/types";
import { canReviewHandover } from "@/lib/access";
import { formatDateTime, formatVnd } from "@/lib/format";
import { defaultRange, validateRange } from "@/features/reports/reportUtils";
import { useAuthStore } from "@/stores/auth";
import { toast } from "@/stores/toast";
import { Button } from "@/components/ui/Button";
import { DataTable, Pagination, type Column } from "@/components/ui/DataTable";
import { Badge, Banner, EmptyState, QueryBoundary } from "@/components/ui/Feedback";
import { Field, Input, Select } from "@/components/ui/Field";
import { Modal } from "@/components/ui/Modal";
import { PageHeader, Toolbar } from "@/components/ui/PageHeader";
import { ReasonDialog } from "@/components/ui/ReasonDialog";
import { useHandovers, useReviewHandover } from "./api";
import { HANDOVER_STATUSES, HANDOVER_STATUS_LABEL, HANDOVER_STATUS_TONE, canReview, formatVariance, reviewNoteRequired, varianceTone, type ReviewAction } from "./shiftUtils";

const PAGE_SIZE = 20;

function VarianceBadge({ h }: { h: Pick<ShiftHandover, "variance" | "exceedsTolerance"> }) {
  return (
    <span className="inline-flex items-center gap-1.5">
      <Badge tone={varianceTone(h.variance)}>{formatVariance(h.variance)}</Badge>
      {h.exceedsTolerance && <span className="text-xs text-warn">Vượt ngưỡng</span>}
    </span>
  );
}

function Row({ label, children, strong }: { label: string; children: React.ReactNode; strong?: boolean }) {
  return (
    <div className="flex justify-between gap-4 border-b border-line py-2 last:border-b-0">
      <dt className="text-ink-3">{label}</dt>
      <dd className={strong ? "text-right font-semibold" : "text-right font-medium"}>{children}</dd>
    </div>
  );
}

function DetailModal({ handover, canReviewNow, onClose }: { handover: ShiftHandover; canReviewNow: boolean; onClose: () => void }) {
  const review = useReviewHandover();
  const [action, setAction] = useState<ReviewAction | null>(null);
  const h = handover;

  return (
    <>
      <Modal
        open={action === null}
        title={`Phiếu chốt ca #${h.id}`}
        description={`${h.userFullName ?? "Thu ngân"} · ${h.shiftName ?? "Ca"} · ${h.workDate ?? ""}`}
        size="lg"
        onClose={onClose}
        footer={
          <>
            {canReviewNow && canReview(h, "flag") && (
              <Button variant="danger" onClick={() => setAction("flag")}>
                Đánh dấu chênh lệch
              </Button>
            )}
            {canReviewNow && canReview(h, "approve") && (
              <Button variant="primary" onClick={() => setAction("approve")}>
                {h.status === "FLAGGED" ? "Duyệt (giải trình)" : "Duyệt phiếu"}
              </Button>
            )}
            <Button onClick={onClose}>Đóng</Button>
          </>
        }
      >
        <div className="space-y-4">
          {!canReviewNow && (
            <Banner tone="neutral">Chỉ Manager được duyệt hoặc đánh dấu phiếu chốt ca. Tài khoản của bạn chỉ xem.</Banner>
          )}
          {h.status === "APPROVED" && <Banner tone="ok">Phiếu đã duyệt là trạng thái cuối, không thể thay đổi.</Banner>}
          <div className="grid gap-x-8 gap-y-4 md:grid-cols-2">
            <dl className="text-sm">
              <Row label="Khoảng tổng hợp">
                {formatDateTime(h.windowFrom)} → {formatDateTime(h.windowTo)}
              </Row>
              <Row label="Số giao dịch">{h.paymentCount}</Row>
              <Row label="Tiền mặt">{formatVnd(h.cashSales)}</Row>
              <Row label="Chuyển khoản">{formatVnd(h.transferSales)}</Row>
              <Row label="Quẹt thẻ (POS)">{formatVnd(h.cardSales)}</Row>
              <Row label="Khác">{formatVnd(h.otherSales)}</Row>
              <Row label="Tổng doanh thu" strong>
                {formatVnd(h.totalSales)}
              </Row>
            </dl>
            <dl className="text-sm">
              <Row label="Tiền mặt đầu ca">{formatVnd(h.openingCash)}</Row>
              <Row label="Hoàn tiền mặt">{formatVnd(h.cashRefunds)}</Row>
              <Row label="Tiền mặt kỳ vọng">{formatVnd(h.expectedCash)}</Row>
              <Row label="Tiền mặt thực đếm">{formatVnd(h.closingCash)}</Row>
              <Row label="Chênh lệch" strong>
                <VarianceBadge h={h} />
              </Row>
              <Row label="Trạng thái">
                <Badge tone={HANDOVER_STATUS_TONE[h.status]}>{HANDOVER_STATUS_LABEL[h.status]}</Badge>
              </Row>
              <Row label="Nộp lúc">{formatDateTime(h.submittedAt)}</Row>
            </dl>
          </div>
          <p className="text-[13px] text-ink-3">Tiền mặt kỳ vọng = đầu ca + bán tiền mặt − hoàn tiền mặt. Chênh lệch = thực đếm − kỳ vọng (dương là thừa, âm là thiếu).</p>
          {h.note && (
            <div>
              <p className="text-[13px] font-medium">Ghi chú của thu ngân</p>
              <p className="mt-0.5 whitespace-pre-wrap text-ink-2">{h.note}</p>
            </div>
          )}
          {h.reviewedAt && (
            <div>
              <p className="text-[13px] font-medium">
                {h.status === "FLAGGED" ? "Đánh dấu bởi" : "Duyệt bởi"} {h.reviewedByName ?? `#${h.reviewedBy}`} · {formatDateTime(h.reviewedAt)}
              </p>
              {h.reviewNote && <p className="mt-0.5 whitespace-pre-wrap text-ink-2">{h.reviewNote}</p>}
            </div>
          )}
        </div>
      </Modal>
      {action && (
        <ReasonDialog
          open
          title={action === "flag" ? "Đánh dấu chênh lệch" : h.status === "FLAGGED" ? "Duyệt phiếu sau giải trình" : "Duyệt phiếu chốt ca"}
          description={`${h.userFullName ?? ""} · chênh lệch ${formatVariance(h.variance)}`}
          confirmLabel={action === "flag" ? "Đánh dấu" : "Duyệt"}
          tone={action === "flag" ? "danger" : "primary"}
          reason={reviewNoteRequired(h, action) ? "required" : "optional"}
          reasonLabel={action === "flag" ? "Ghi chú chênh lệch" : reviewNoteRequired(h, action) ? "Ghi chú duyệt (bắt buộc)" : "Ghi chú (tùy chọn)"}
          reasonMax={1000}
          onSubmit={async ({ reason }) => {
            await review.mutateAsync({ id: h.id, action, note: reason, version: h.version });
            toast.success(action === "flag" ? "Đã đánh dấu phiếu." : "Đã duyệt phiếu.");
            onClose();
          }}
          onClose={() => setAction(null)}
          onReload={() => setAction(null)}
        />
      )}
    </>
  );
}

export function HandoversPage() {
  const user = useAuthStore((s) => s.user);
  const [{ from: defFrom, to: defTo }] = useState(() => defaultRange());
  const [from, setFrom] = useState(defFrom);
  const [to, setTo] = useState(defTo);
  const [status, setStatus] = useState<HandoverStatus | "">("");
  const [page, setPage] = useState(0);
  const [openId, setOpenId] = useState<number | null>(null);

  const rangeError = validateRange(from, to);
  const query = useHandovers({ from: rangeError ? defFrom : from, to: rangeError ? defTo : to, status, page, size: PAGE_SIZE });
  const rows = query.data?.items ?? [];
  const open = openId === null ? null : (rows.find((r) => r.id === openId) ?? null);

  const columns: Column<ShiftHandover>[] = [
    { key: "user", header: "Thu ngân", cell: (h) => <span className="font-medium">{h.userFullName ?? `#${h.userId}`}</span> },
    {
      key: "shift",
      header: "Ca",
      cell: (h) => (
        <span>
          {h.shiftName ?? "—"}
          <span className="block text-xs text-ink-3">{h.workDate ?? ""}</span>
        </span>
      ),
    },
    { key: "submitted", header: "Nộp lúc", cell: (h) => <span className="text-ink-2">{formatDateTime(h.submittedAt)}</span> },
    { key: "sales", header: "Doanh thu", align: "right", cell: (h) => formatVnd(h.totalSales) },
    { key: "expected", header: "Kỳ vọng (tiền mặt)", align: "right", cell: (h) => formatVnd(h.expectedCash) },
    { key: "closing", header: "Thực đếm", align: "right", cell: (h) => formatVnd(h.closingCash) },
    { key: "variance", header: "Chênh lệch", align: "right", cell: (h) => <VarianceBadge h={h} /> },
    { key: "status", header: "Trạng thái", cell: (h) => <Badge tone={HANDOVER_STATUS_TONE[h.status]}>{HANDOVER_STATUS_LABEL[h.status]}</Badge> },
    {
      key: "actions",
      header: <span className="sr-only">Thao tác</span>,
      align: "right",
      cell: (h) => (
        <Button size="sm" onClick={() => setOpenId(h.id)} aria-label={`Xem phiếu chốt ca #${h.id}`}>
          Xem
        </Button>
      ),
    },
  ];

  return (
    <>
      <PageHeader title="Phiếu chốt ca" description="Đối chiếu tiền mặt thu ngân bàn giao với số liệu hệ thống. Chỉ Manager duyệt hoặc đánh dấu; Admin chỉ xem." />
      <Toolbar>
        <Field label="Từ ngày" error={rangeError ?? undefined}>
          <Input
            type="date"
            value={from}
            onChange={(e) => {
              setFrom(e.target.value);
              setPage(0);
            }}
          />
        </Field>
        <Field label="Đến ngày">
          <Input
            type="date"
            value={to}
            onChange={(e) => {
              setTo(e.target.value);
              setPage(0);
            }}
          />
        </Field>
        <Field label="Trạng thái">
          <Select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value as HandoverStatus | "");
              setPage(0);
            }}
          >
            <option value="">Tất cả</option>
            {HANDOVER_STATUSES.map((s) => (
              <option key={s} value={s}>
                {HANDOVER_STATUS_LABEL[s]}
              </option>
            ))}
          </Select>
        </Field>
      </Toolbar>
      <QueryBoundary
        query={query}
        isEmpty={(d) => d.totalElements === 0}
        empty={<EmptyState title="Không có phiếu chốt ca" description="Thử đổi khoảng ngày hoặc trạng thái. Phiếu xuất hiện khi thu ngân nộp phiếu lúc tan ca." />}
      >
        {(data) => (
          <>
            <DataTable caption="Danh sách phiếu chốt ca" columns={columns} rows={data.items} rowKey={(h) => h.id} />
            <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPage={setPage} />
          </>
        )}
      </QueryBoundary>
      {open && <DetailModal handover={open} canReviewNow={canReviewHandover(user)} onClose={() => setOpenId(null)} />}
    </>
  );
}
