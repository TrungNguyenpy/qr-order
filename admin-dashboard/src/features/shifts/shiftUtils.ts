import type { DutyRole, HandoverStatus, ShiftHandover, StaffShift, StaffShiftStatus } from "@/lib/api/types";

/**
 * Hàm thuần cho Ca làm việc & chốt ca (không React, không gọi API) để kiểm thử bằng Vitest.
 * Quy tắc phản chiếu backend (ShiftScheduleService / ShiftHandoverService); backend vẫn là nơi kiểm tra cuối cùng.
 */

// ------------------------------------------------------------------------------------------------ Nhãn

export const SHIFT_STATUS_LABEL: Record<StaffShiftStatus, string> = {
  SCHEDULED: "Chưa vào ca",
  CHECKED_IN: "Đang làm",
  COMPLETED: "Đã tan ca",
  ABSENT: "Vắng",
  CANCELLED: "Đã hủy",
};
export const SHIFT_STATUS_TONE = { SCHEDULED: "neutral", CHECKED_IN: "accent", COMPLETED: "ok", ABSENT: "danger", CANCELLED: "neutral" } as const;

export const DUTY_LABEL: Record<DutyRole, string> = {
  CASHIER: "Thu ngân",
  SERVER: "Phục vụ",
  KITCHEN: "Bếp",
  SUPERVISOR: "Giám sát",
};
export const DUTY_ROLES: DutyRole[] = ["CASHIER", "SERVER", "KITCHEN", "SUPERVISOR"];

export const HANDOVER_STATUS_LABEL: Record<HandoverStatus, string> = {
  PENDING_REVIEW: "Chờ duyệt",
  APPROVED: "Đã duyệt",
  FLAGGED: "Đã đánh dấu",
};
export const HANDOVER_STATUS_TONE = { PENDING_REVIEW: "warn", APPROVED: "ok", FLAGGED: "danger" } as const;
export const HANDOVER_STATUSES: HandoverStatus[] = ["PENDING_REVIEW", "FLAGGED", "APPROVED"];

/** Thông điệp tiếng Việt cho mã lỗi của module ca (bổ sung cho `friendlyError`). */
export const SHIFT_ERROR_MESSAGE: Record<string, string> = {
  SHIFT_OVERLAP: "Nhân viên đã có ca trùng giờ.",
  SHIFT_ALREADY_ENDED: "Ca đã kết thúc, không thể tạo, sửa hoặc hủy.",
  SHIFT_USER_NOT_ASSIGNABLE: "Nhân viên không thể được xếp ca (không hoạt động hoặc sai vai trò).",
  SHIFT_TEMPLATE_INACTIVE: "Mẫu ca đã ngừng sử dụng.",
  SHIFT_TEMPLATE_NAME_TAKEN: "Tên mẫu ca đã tồn tại.",
  SHIFT_INVALID_STATE: "Ca không ở trạng thái cho phép thao tác này.",
  HANDOVER_SELF_REVIEW_FORBIDDEN: "Không được duyệt phiếu chốt ca của chính mình.",
  INVALID_HANDOVER_TRANSITION: "Phiếu đã ở trạng thái cuối hoặc không thể chuyển sang trạng thái này.",
  SHIFT_NOT_STARTED_YET: "Ca chưa tới giờ mở ca nên chưa thể chỉnh chấm công. Muốn đổi giờ ca, dùng Sửa ca.",
};

// ------------------------------------------------------------------------------------------------ Ngày / tuần (yyyy-MM-dd, tính theo UTC để không lệch múi giờ)

const YMD = /^\d{4}-\d{2}-\d{2}$/;
const DAY_MS = 86_400_000;

function toUtc(ymd: string): number {
  return Date.parse(`${ymd}T00:00:00Z`);
}
function fromUtc(ms: number): string {
  return new Date(ms).toISOString().slice(0, 10);
}

export function isYmd(v: string): boolean {
  return YMD.test(v) && !Number.isNaN(toUtc(v)) && fromUtc(toUtc(v)) === v;
}

export function addDays(ymd: string, days: number): string {
  return fromUtc(toUtc(ymd) + days * DAY_MS);
}

/** 0 = Chủ nhật ... 6 = Thứ bảy. */
function dayOfWeek(ymd: string): number {
  return new Date(toUtc(ymd)).getUTCDay();
}

export function isMonday(ymd: string): boolean {
  return isYmd(ymd) && dayOfWeek(ymd) === 1;
}

/** Thứ Hai của tuần chứa `ymd` (tuần bắt đầu thứ Hai, như backend copy-week). */
export function mondayOf(ymd: string): string {
  const back = (dayOfWeek(ymd) + 6) % 7;
  return addDays(ymd, -back);
}

export function weekDates(monday: string): string[] {
  return Array.from({ length: 7 }, (_, i) => addDays(monday, i));
}

const DAY_NAMES = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];

/** "T2 01/12" */
export function dayHeader(ymd: string): string {
  const [, m, d] = ymd.split("-");
  return `${DAY_NAMES[dayOfWeek(ymd)]} ${d}/${m}`;
}

// ------------------------------------------------------------------------------------------------ Giờ / tiền

const TIME_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
export function isTime(v: string): boolean {
  return TIME_RE.test(v);
}

/** "22:00 - 02:00 (+1)" cho ca qua đêm. */
export function timeRange(start: string, end: string, overnight: boolean): string {
  return `${start} - ${end}${overnight ? " (+1)" : ""}`;
}

/** Nhập tiền VND: chấp nhận "1.500.000", "1,500,000", "1 500 000"; từ chối âm/thập phân/chữ. */
export function parseVnd(raw: string): number | null {
  const t = raw.trim().replace(/[\s.,]/g, "");
  if (!/^\d+$/.test(t)) return null;
  const n = Number(t);
  return Number.isSafeInteger(n) ? n : null;
}

/** "+1.000đ" (thừa), "-2.000đ" (thiếu), "Khớp". */
export function formatVariance(v: number): string {
  if (v === 0) return "Khớp";
  const abs = new Intl.NumberFormat("vi-VN").format(Math.abs(v));
  return `${v > 0 ? "+" : "-"}${abs}đ`;
}

export function varianceTone(v: number): "ok" | "warn" | "danger" {
  return v === 0 ? "ok" : v > 0 ? "warn" : "danger";
}

// ------------------------------------------------------------------------------------------------ datetime-local <-> ISO (giờ Việt Nam, UTC+7)

const VN_OFFSET = "+07:00";
const vnParts = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Asia/Ho_Chi_Minh",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});

/** Giá trị cho `<input type="datetime-local">` (yyyy-MM-ddTHH:mm, giờ Việt Nam) từ ISO. */
export function isoToLocalInput(iso: string | null | undefined): string {
  if (!iso) return "";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "";
  const p = Object.fromEntries(vnParts.formatToParts(d).map((x) => [x.type, x.value]));
  return `${p.year}-${p.month}-${p.day}T${p.hour}:${p.minute}`;
}

/** Ngược lại: coi chuỗi nhập là giờ Việt Nam; trả null nếu sai định dạng. */
export function localInputToIso(v: string): string | null {
  if (!/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/.test(v)) return null;
  const ms = Date.parse(`${v}:00${VN_OFFSET}`);
  return Number.isNaN(ms) ? null : new Date(ms).toISOString();
}

// ------------------------------------------------------------------------------------------------ Quyền thao tác trên một ca

/** Sửa/hủy: chỉ ca chưa vào ca và chưa kết thúc (Q8). */
export function canEditShift(s: Pick<StaffShift, "status" | "endAt">, now: number = Date.now()): boolean {
  return s.status === "SCHEDULED" && Date.parse(s.endAt) > now;
}

/** Đánh vắng: ca chưa vào ca và đã bắt đầu (Q4, thủ công). */
export function canMarkAbsent(s: Pick<StaffShift, "status" | "startAt">, now: number = Date.now()): boolean {
  return s.status === "SCHEDULED" && Date.parse(s.startAt) <= now;
}

/** Số phút được Vào ca sớm trước giờ bắt đầu: khớp `app.shift.check-in-early-minutes` (mặc định 30). Backend là nơi quyết định. */
export const CHECKIN_EARLY_MINUTES = 30;

/** Thời điểm mở ca (ms): giờ bắt đầu trừ cửa sổ vào ca sớm. */
export function windowOpensAt(s: Pick<StaffShift, "startAt">, earlyMinutes: number = CHECKIN_EARLY_MINUTES): number {
  return Date.parse(s.startAt) - earlyMinutes * 60_000;
}

/**
 * Chỉnh chấm công: ca đã tới (hoặc qua) thời điểm mở ca và chưa hủy (Q2, Q3).
 * Ca tương lai không có chấm công để chỉnh: đổi giờ bằng "Sửa ca", bỏ ca thì "Hủy ca".
 */
export function canAdjustShift(s: Pick<StaffShift, "status" | "startAt">, now: number = Date.now()): boolean {
  return s.status !== "CANCELLED" && now >= windowOpensAt(s);
}

/**
 * Giá trị mặc định cho ô giờ trong form chỉnh chấm công, theo ngày/giờ của CA (không phải ngày hôm nay):
 * giờ vào = giờ vào đã có hoặc giờ bắt đầu ca; giờ tan = giờ tan đã có, nếu không thì để trống (ca vẫn đang làm).
 */
export function adjustDefaults(s: Pick<StaffShift, "startAt" | "checkInAt" | "checkOutAt">): { checkIn: string; checkOut: string } {
  return { checkIn: isoToLocalInput(s.checkInAt ?? s.startAt), checkOut: isoToLocalInput(s.checkOutAt) };
}

/** Chỉnh giờ vào/ra bị chặn khi ca đã có phiếu chốt ca (backend: SHIFT_INVALID_STATE). */
export function adjustTimesLocked(s: Pick<StaffShift, "handover">): boolean {
  return s.handover !== null;
}

// ------------------------------------------------------------------------------------------------ Kiểm tra form

export interface TemplateForm {
  name: string;
  startTime: string;
  endTime: string;
}

export function validateTemplateForm(v: TemplateForm): Partial<Record<keyof TemplateForm, string>> {
  const e: Partial<Record<keyof TemplateForm, string>> = {};
  const name = v.name.trim();
  if (!name) e.name = "Vui lòng nhập tên ca.";
  else if (name.length > 100) e.name = "Tên ca tối đa 100 ký tự.";
  if (!isTime(v.startTime)) e.startTime = "Chọn giờ bắt đầu (HH:mm).";
  if (!isTime(v.endTime)) e.endTime = "Chọn giờ kết thúc (HH:mm).";
  if (!e.startTime && !e.endTime && v.startTime === v.endTime) e.endTime = "Giờ kết thúc phải khác giờ bắt đầu.";
  return e;
}

export interface ShiftForm {
  userId: string;
  workDate: string;
  /** "" = nhập giờ riêng. */
  templateId: string;
  shiftName: string;
  startTime: string;
  endTime: string;
  dutyRole: DutyRole | "";
  note: string;
}

export function validateShiftForm(v: ShiftForm): Partial<Record<keyof ShiftForm, string>> {
  const e: Partial<Record<keyof ShiftForm, string>> = {};
  if (!v.userId) e.userId = "Chọn nhân viên.";
  if (!isYmd(v.workDate)) e.workDate = "Chọn ngày làm việc.";
  if (!v.templateId) {
    const name = v.shiftName.trim();
    if (!name) e.shiftName = "Nhập tên ca hoặc chọn mẫu ca.";
    else if (name.length > 100) e.shiftName = "Tên ca tối đa 100 ký tự.";
    if (!isTime(v.startTime)) e.startTime = "Chọn giờ bắt đầu.";
    if (!isTime(v.endTime)) e.endTime = "Chọn giờ kết thúc.";
    if (!e.startTime && !e.endTime && v.startTime === v.endTime) e.endTime = "Giờ kết thúc phải khác giờ bắt đầu.";
  }
  if (v.note.trim().length > 500) e.note = "Ghi chú tối đa 500 ký tự.";
  return e;
}

/** Thân request tạo/sửa ca: dùng mẫu ca HOẶC giờ riêng, không gửi cả hai (backend từ chối). */
export function shiftPayload(v: ShiftForm) {
  const base = {
    userId: Number(v.userId),
    workDate: v.workDate,
    dutyRole: v.dutyRole || undefined,
    note: v.note.trim() || undefined,
  };
  return v.templateId
    ? { ...base, templateId: Number(v.templateId) }
    : { ...base, shiftName: v.shiftName.trim(), startTime: v.startTime, endTime: v.endTime };
}

export interface AdjustForm {
  checkIn: string;
  checkOut: string;
  openingCash: string;
  reason: string;
}

/**
 * `hadCheckIn`: ca đã có giờ vào (nếu chưa, bắt buộc nhập giờ vào).
 * `startAt`: giờ bắt đầu của ca; giờ vào ca không được sớm hơn cửa sổ mở ca (cùng quy tắc backend).
 */
export function validateAdjustForm(
  v: AdjustForm,
  hadCheckIn: boolean,
  now: number = Date.now(),
  startAt?: string,
  earlyMinutes: number = CHECKIN_EARLY_MINUTES,
): Partial<Record<keyof AdjustForm, string>> {
  const e: Partial<Record<keyof AdjustForm, string>> = {};
  const inIso = v.checkIn ? localInputToIso(v.checkIn) : null;
  const outIso = v.checkOut ? localInputToIso(v.checkOut) : null;
  if (v.checkIn && !inIso) e.checkIn = "Giờ vào ca không hợp lệ.";
  if (v.checkOut && !outIso) e.checkOut = "Giờ tan ca không hợp lệ.";
  if (!hadCheckIn && !v.checkIn) e.checkIn = "Cần nhập giờ vào ca.";
  if (inIso && Date.parse(inIso) > now) e.checkIn = "Giờ vào ca không được ở tương lai.";
  else if (inIso && startAt && Date.parse(inIso) < windowOpensAt({ startAt }, earlyMinutes)) {
    e.checkIn = `Giờ vào ca không được sớm hơn ${earlyMinutes} phút trước giờ bắt đầu ca.`;
  }
  if (outIso && Date.parse(outIso) > now) e.checkOut = "Giờ tan ca không được ở tương lai.";
  if (inIso && outIso && Date.parse(outIso) < Date.parse(inIso)) e.checkOut = "Giờ tan ca phải sau giờ vào ca.";
  if (v.openingCash.trim() && parseVnd(v.openingCash) === null) e.openingCash = "Nhập số tiền hợp lệ (VND).";
  const reason = v.reason.trim();
  if (!reason) e.reason = "Vui lòng nhập lý do chỉnh.";
  else if (reason.length > 500) e.reason = "Lý do tối đa 500 ký tự.";
  return e;
}

export function validateCopyWeek(source: string, target: string): string | null {
  if (!isMonday(source)) return "Tuần nguồn phải bắt đầu vào thứ Hai.";
  if (!isMonday(target)) return "Tuần đích phải bắt đầu vào thứ Hai.";
  if (source === target) return "Tuần đích phải khác tuần nguồn.";
  return null;
}

// ------------------------------------------------------------------------------------------------ Xếp hàng loạt

export interface BulkItem {
  userId: number;
  workDate: string;
  templateId: number;
}

/** Tích đủ: mỗi (nhân viên × ngày) một ca theo mẫu. Sắp theo nhân viên rồi ngày để `items[i]` lỗi dễ đọc. */
export function buildBulkItems(templateId: number, userIds: number[], dates: string[]): BulkItem[] {
  const out: BulkItem[] = [];
  for (const userId of userIds) for (const workDate of dates) out.push({ userId, workDate, templateId });
  return out;
}

/** Lỗi theo dòng của backend: `details[].field = "items[3]"` -> chỉ số 3. */
export function rowErrorIndex(field: string | undefined): number | null {
  const m = field ? /^items\[(\d+)\]/.exec(field) : null;
  return m ? Number(m[1]) : null;
}

// ------------------------------------------------------------------------------------------------ Lưới lịch

export function shiftKey(userId: number, workDate: string): string {
  return `${userId}|${workDate}`;
}

/** Gom ca theo (nhân viên, ngày); trong ô sắp theo giờ bắt đầu. Ca đã hủy vẫn được trả về để hiển thị mờ. */
export function groupShifts(shifts: StaffShift[]): Map<string, StaffShift[]> {
  const map = new Map<string, StaffShift[]>();
  for (const s of shifts) {
    const k = shiftKey(s.userId, s.workDate);
    map.set(k, [...(map.get(k) ?? []), s]);
  }
  for (const list of map.values()) list.sort((a, b) => Date.parse(a.startAt) - Date.parse(b.startAt) || a.id - b.id);
  return map;
}

// ------------------------------------------------------------------------------------------------ Duyệt phiếu chốt ca (Q11)

export type ReviewAction = "approve" | "flag";

/** Có thể thực hiện thao tác duyệt/đánh dấu trên phiếu ở trạng thái này không (APPROVED là cuối). */
export function canReview(h: Pick<ShiftHandover, "status">, action: ReviewAction): boolean {
  if (action === "approve") return h.status !== "APPROVED";
  return h.status === "PENDING_REVIEW";
}

/** Ghi chú bắt buộc: đánh dấu luôn cần; duyệt khi có chênh lệch hoặc phiếu đang bị đánh dấu. */
export function reviewNoteRequired(h: Pick<ShiftHandover, "status" | "variance">, action: ReviewAction): boolean {
  if (action === "flag") return true;
  return h.variance !== 0 || h.status === "FLAGGED";
}

// ------------------------------------------------------------------------------------------------ Mã QR chấm công

/** Số giây còn lại (làm tròn lên, tối thiểu 0) tính từ `validUntil`. */
export function secondsLeft(validUntilIso: string, now: number = Date.now()): number {
  const t = Date.parse(validUntilIso);
  if (Number.isNaN(t)) return 0;
  return Math.max(0, Math.ceil((t - now) / 1000));
}

/** "123456" -> "123 456" cho dễ đọc. */
export function groupCode(code: string): string {
  return code.length === 6 ? `${code.slice(0, 3)} ${code.slice(3)}` : code;
}
