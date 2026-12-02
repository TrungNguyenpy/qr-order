import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { cleanParams } from "@/lib/api/query";
import type {
  AssignableStaff,
  BulkCreateShiftsResult,
  CopyWeekResult,
  DutyRole,
  HandoverStatus,
  OverdueShifts,
  Page,
  ShiftCheckinQr,
  ShiftHandover,
  ShiftTemplate,
  StaffShift,
} from "@/lib/api/types";

/** Chu kỳ tải lại lịch/phiếu khi không có realtime (ADMIN không subscribe STOMP trong Admin Dashboard). */
export const SHIFT_POLL_MS = 30_000;

// ------------------------------------------------------------------------------------------------ Mẫu ca

export function useShiftTemplates(includeInactive: boolean) {
  return useQuery({
    queryKey: ["shift-templates", { includeInactive }],
    queryFn: () => api.get<ShiftTemplate[]>("/shift-templates", { includeInactive }),
  });
}

export interface TemplateInput {
  name: string;
  startTime: string;
  endTime: string;
}

function useTemplateMutation<TVars, TData>(fn: (v: TVars) => Promise<TData>) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: () => void qc.invalidateQueries({ queryKey: ["shift-templates"] }),
  });
}

export const useCreateTemplate = () => useTemplateMutation((v: TemplateInput) => api.post<ShiftTemplate>("/shift-templates", v));
export const useUpdateTemplate = () =>
  useTemplateMutation((v: TemplateInput & { id: number; version: number }) => {
    const { id, ...body } = v;
    return api.put<ShiftTemplate>(`/shift-templates/${id}`, body);
  });
/** Bật/tắt dùng một endpoint duy nhất: POST /shift-templates/{id}/active { active, version }. */
export const useSetTemplateActive = () =>
  useTemplateMutation((v: { id: number; active: boolean; version: number }) =>
    api.post<ShiftTemplate>(`/shift-templates/${v.id}/active`, { active: v.active, version: v.version }),
  );

// ------------------------------------------------------------------------------------------------ Lịch ca

export interface ShiftRange {
  from: string;
  to: string;
  userId?: number;
}

export function useShifts(range: ShiftRange) {
  return useQuery({
    queryKey: ["shifts", "list", range],
    queryFn: () => api.get<StaffShift[]>("/shifts", cleanParams(range)),
    placeholderData: keepPreviousData,
    refetchInterval: SHIFT_POLL_MS,
  });
}

export function useAssignableStaff() {
  return useQuery({ queryKey: ["shifts", "assignable"], queryFn: () => api.get<AssignableStaff[]>("/shifts/assignable-staff") });
}

export function useOverdueShifts() {
  return useQuery({
    queryKey: ["shifts", "overdue"],
    queryFn: () => api.get<OverdueShifts>("/shifts/overdue"),
    refetchInterval: SHIFT_POLL_MS * 2,
  });
}

/** Thân tạo/sửa ca: `templateId` HOẶC (`shiftName`, `startTime`, `endTime`). */
export interface ShiftInput {
  userId: number;
  workDate: string;
  templateId?: number;
  shiftName?: string;
  startTime?: string;
  endTime?: string;
  dutyRole?: DutyRole;
  note?: string;
}

function useShiftMutation<TVars, TData>(fn: (v: TVars) => Promise<TData>) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["shifts"] });
      void qc.invalidateQueries({ queryKey: ["shift-handovers"] }); // HandoverSummary nằm trong ca
    },
  });
}

export const useCreateShift = () => useShiftMutation((v: ShiftInput) => api.post<StaffShift>("/shifts", v));
export const useUpdateShift = () =>
  useShiftMutation((v: ShiftInput & { id: number; version: number }) => {
    const { id, ...body } = v;
    return api.put<StaffShift>(`/shifts/${id}`, body);
  });
export const useBulkCreateShifts = () =>
  useShiftMutation((v: { items: Array<{ userId: number; workDate: string; templateId: number }> }) => api.post<BulkCreateShiftsResult>("/shifts/bulk", v));
export const useCopyWeek = () =>
  useShiftMutation((v: { sourceWeekStart: string; targetWeekStart: string; userIds?: number[] }) => api.post<CopyWeekResult>("/shifts/copy-week", v));
export const useCancelShift = () =>
  useShiftMutation((v: { id: number; reason: string; version: number }) => api.post<StaffShift>(`/shifts/${v.id}/cancel`, { reason: v.reason, version: v.version }));
export const useMarkAbsent = () =>
  useShiftMutation((v: { id: number; note?: string; version: number }) => api.post<StaffShift>(`/shifts/${v.id}/mark-absent`, { note: v.note || undefined, version: v.version }));
export const useAdjustShift = () =>
  useShiftMutation((v: { id: number; checkInAt?: string; checkOutAt?: string; openingCash?: number; reason: string; version: number }) => {
    const { id, ...body } = v;
    return api.post<StaffShift>(`/shifts/${id}/adjust`, body);
  });

// ------------------------------------------------------------------------------------------------ Mã QR chấm công (TOTP)

/**
 * Mã chấm công tại quầy. Tự lấy mã mới ngay khi mã hiện tại hết hạn (`validUntil`).
 * Mã là dữ liệu nhạy cảm: không giữ trong cache sau khi đóng (gcTime 0) và không dùng lại dữ liệu cũ (staleTime 0).
 */
export function useCheckinQr(enabled: boolean) {
  return useQuery({
    queryKey: ["shifts", "checkin-qr"],
    enabled,
    queryFn: () => api.get<ShiftCheckinQr>("/shifts/checkin-qr"),
    staleTime: 0,
    gcTime: 0,
    refetchInterval: (q) => {
      const data = q.state.data;
      if (!data) return false;
      const ms = Date.parse(data.validUntil) - Date.now();
      // Mã còn hạn: lấy mã mới ngay sau khi hết hạn (+300ms tránh nhận lại mã cũ). Đã quá hạn (lần lấy trước lỗi): thử lại mỗi 3 giây.
      return ms > 0 ? ms + 300 : 3000;
    },
  });
}

// ------------------------------------------------------------------------------------------------ Phiếu chốt ca

export interface HandoverFilters {
  from: string;
  to: string;
  status: HandoverStatus | "";
  userId?: number;
  page: number;
  size: number;
}

export function useHandovers(f: HandoverFilters) {
  return useQuery({
    queryKey: ["shift-handovers", "list", f],
    queryFn: () => api.get<Page<ShiftHandover>>("/shift-handovers", cleanParams(f)),
    placeholderData: keepPreviousData,
    refetchInterval: SHIFT_POLL_MS,
  });
}

export function useHandover(id: number | null) {
  return useQuery({
    queryKey: ["shift-handovers", "detail", id],
    enabled: id !== null,
    queryFn: () => api.get<ShiftHandover>(`/shift-handovers/${id}`),
  });
}

/** `action`: approve | flag. Chỉ MANAGER (ADMIN nhận 403 PERMISSION_DENIED). */
export function useReviewHandover() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (v: { id: number; action: "approve" | "flag"; note?: string; version: number }) =>
      api.post<ShiftHandover>(`/shift-handovers/${v.id}/${v.action}`, { note: v.note || undefined, version: v.version }),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["shift-handovers"] });
      void qc.invalidateQueries({ queryKey: ["shifts"] }); // đếm handoversPendingReview + HandoverSummary
    },
  });
}
