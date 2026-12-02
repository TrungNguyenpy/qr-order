import { describe, expect, it } from "vitest";
import type { StaffShift } from "@/lib/api/types";
import {
  addDays,
  adjustDefaults,
  adjustTimesLocked,
  buildBulkItems,
  canAdjustShift,
  canEditShift,
  canMarkAbsent,
  canReview,
  dayHeader,
  formatVariance,
  groupCode,
  groupShifts,
  isMonday,
  isoToLocalInput,
  localInputToIso,
  mondayOf,
  parseVnd,
  reviewNoteRequired,
  rowErrorIndex,
  secondsLeft,
  shiftKey,
  shiftPayload,
  timeRange,
  validateAdjustForm,
  validateCopyWeek,
  validateShiftForm,
  validateTemplateForm,
  varianceTone,
  weekDates,
  windowOpensAt,
  type ShiftForm,
} from "./shiftUtils";

describe("ngày và tuần", () => {
  it("thứ Hai của tuần chứa một ngày (kể cả Chủ nhật thuộc tuần trước)", () => {
    expect(mondayOf("2026-12-02")).toBe("2026-11-30"); // Thứ Tư
    expect(mondayOf("2026-11-30")).toBe("2026-11-30"); // đúng thứ Hai
    expect(mondayOf("2026-12-06")).toBe("2026-11-30"); // Chủ nhật
    expect(mondayOf("2026-12-07")).toBe("2026-12-07");
  });

  it("cộng ngày qua ranh giới tháng và năm", () => {
    expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
    expect(addDays("2026-03-01", -1)).toBe("2026-02-28");
    expect(addDays("2028-02-28", 1)).toBe("2028-02-29");
  });

  it("weekDates trả đủ 7 ngày liên tiếp bắt đầu từ thứ Hai", () => {
    const w = weekDates("2026-11-30");
    expect(w).toHaveLength(7);
    expect(w[0]).toBe("2026-11-30");
    expect(w[6]).toBe("2026-12-06");
  });

  it("isMonday từ chối ngày sai hoặc không phải thứ Hai", () => {
    expect(isMonday("2026-11-30")).toBe(true);
    expect(isMonday("2026-12-01")).toBe(false);
    expect(isMonday("2026-02-30")).toBe(false);
    expect(isMonday("30/11/2026")).toBe(false);
  });

  it("dayHeader", () => {
    expect(dayHeader("2026-11-30")).toBe("T2 30/11");
    expect(dayHeader("2026-12-06")).toBe("CN 06/12");
  });
});

describe("giờ, tiền, chênh lệch", () => {
  it("timeRange đánh dấu ca qua đêm", () => {
    expect(timeRange("08:00", "12:00", false)).toBe("08:00 - 12:00");
    expect(timeRange("22:00", "02:00", true)).toBe("22:00 - 02:00 (+1)");
  });

  it("parseVnd chấp nhận dấu phân cách, từ chối âm/thập phân/chữ", () => {
    expect(parseVnd("1.500.000")).toBe(1_500_000);
    expect(parseVnd("1,500,000")).toBe(1_500_000);
    expect(parseVnd(" 200 000 ")).toBe(200_000);
    expect(parseVnd("0")).toBe(0);
    expect(parseVnd("-5")).toBeNull();
    expect(parseVnd("12a")).toBeNull();
    expect(parseVnd("")).toBeNull();
    expect(parseVnd("99999999999999999999")).toBeNull();
  });

  it("formatVariance và tông màu: dương là thừa, âm là thiếu", () => {
    expect(formatVariance(0)).toBe("Khớp");
    expect(formatVariance(1000)).toBe("+1.000đ");
    expect(formatVariance(-2500)).toBe("-2.500đ");
    expect(varianceTone(0)).toBe("ok");
    expect(varianceTone(1)).toBe("warn");
    expect(varianceTone(-1)).toBe("danger");
  });
});

describe("datetime-local <-> ISO (giờ Việt Nam)", () => {
  it("chuyển hai chiều không lệch", () => {
    const iso = localInputToIso("2026-12-01T08:30");
    expect(iso).toBe("2026-12-01T01:30:00.000Z");
    expect(isoToLocalInput(iso)).toBe("2026-12-01T08:30");
  });

  it("giờ 00:00 và qua ngày theo múi giờ Việt Nam", () => {
    expect(isoToLocalInput("2026-12-01T17:00:00Z")).toBe("2026-12-02T00:00");
    expect(localInputToIso("2026-12-02T00:00")).toBe("2026-12-01T17:00:00.000Z");
  });

  it("đầu vào sai định dạng", () => {
    expect(localInputToIso("")).toBeNull();
    expect(localInputToIso("2026-12-01 08:30")).toBeNull();
    expect(isoToLocalInput(null)).toBe("");
    expect(isoToLocalInput("không phải ngày")).toBe("");
  });
});

const NOW = Date.parse("2026-12-01T05:00:00Z");
function shift(over: Partial<StaffShift> = {}): StaffShift {
  return {
    id: 1,
    userId: 7,
    userFullName: "An",
    userRole: "STAFF",
    workDate: "2026-12-01",
    templateId: null,
    shiftName: "Ca sáng",
    startTime: "08:00",
    endTime: "12:00",
    overnight: false,
    startAt: "2026-12-01T01:00:00Z",
    endAt: "2026-12-01T05:00:00Z",
    dutyRole: null,
    note: null,
    status: "SCHEDULED",
    checkInAt: null,
    checkOutAt: null,
    lateMinutes: null,
    openingCash: null,
    autoCheckedOut: false,
    cancelReason: null,
    cancelledAt: null,
    handover: null,
    version: 0,
    ...over,
  };
}

describe("quyền thao tác trên một ca", () => {
  it("sửa/hủy: chỉ ca SCHEDULED chưa kết thúc", () => {
    expect(canEditShift(shift({ endAt: "2026-12-01T05:00:01Z" }), NOW)).toBe(true);
    expect(canEditShift(shift({ endAt: "2026-12-01T05:00:00Z" }), NOW)).toBe(false); // vừa kết thúc
    expect(canEditShift(shift({ status: "CHECKED_IN", endAt: "2026-12-02T05:00:00Z" }), NOW)).toBe(false);
    expect(canEditShift(shift({ status: "CANCELLED", endAt: "2026-12-02T05:00:00Z" }), NOW)).toBe(false);
  });

  it("đánh vắng: chỉ ca SCHEDULED đã bắt đầu", () => {
    expect(canMarkAbsent(shift({ startAt: "2026-12-01T05:00:00Z" }), NOW)).toBe(true);
    expect(canMarkAbsent(shift({ startAt: "2026-12-01T05:00:01Z" }), NOW)).toBe(false); // chưa bắt đầu
    expect(canMarkAbsent(shift({ status: "COMPLETED" }), NOW)).toBe(false);
  });

  it("chỉnh chấm công: chỉ ca đã tới cửa sổ mở ca và chưa hủy", () => {
    // shift() bắt đầu 01:00Z; NOW = 05:00Z nên đã qua giờ bắt đầu.
    expect(canAdjustShift(shift({ status: "ABSENT" }), NOW)).toBe(true);
    expect(canAdjustShift(shift({ status: "COMPLETED" }), NOW)).toBe(true);
    expect(canAdjustShift(shift({ status: "CHECKED_IN" }), NOW)).toBe(true);
    expect(canAdjustShift(shift({ status: "CANCELLED" }), NOW)).toBe(false);
  });

  it("ca tương lai (chưa tới cửa sổ mở ca 30 phút) không có nút chỉnh chấm công", () => {
    const start = "2026-12-02T01:00:00Z"; // ngày mai so với NOW
    expect(canAdjustShift(shift({ startAt: start }), NOW)).toBe(false);
    // Đúng ranh giới: 30 phút trước giờ bắt đầu thì mở; 31 phút trước thì chưa.
    const startMs = Date.parse("2026-12-01T05:30:00Z");
    expect(canAdjustShift(shift({ startAt: new Date(startMs).toISOString() }), NOW)).toBe(true); // NOW = start - 30'
    expect(canAdjustShift(shift({ startAt: new Date(startMs + 60_000).toISOString() }), NOW)).toBe(false); // start - 31'
  });

  it("khóa giờ vào/ra khi ca đã có phiếu chốt ca", () => {
    expect(adjustTimesLocked(shift())).toBe(false);
    expect(adjustTimesLocked(shift({ handover: { id: 1, status: "APPROVED", closingCash: 0, variance: 0, submittedAt: null } }))).toBe(true);
  });

  it("windowOpensAt trừ cửa sổ vào ca sớm khỏi giờ bắt đầu", () => {
    expect(windowOpensAt({ startAt: "2026-12-01T01:00:00Z" })).toBe(Date.parse("2026-12-01T00:30:00Z"));
    expect(windowOpensAt({ startAt: "2026-12-01T01:00:00Z" }, 0)).toBe(Date.parse("2026-12-01T01:00:00Z"));
  });

  it("giá trị mặc định của form chỉnh chấm công theo ngày/giờ của CA, không phải hôm nay", () => {
    // Ca 03/12 07:15 (giờ VN) chưa có chấm công: giờ vào mặc định là giờ bắt đầu của ca, giờ tan để trống.
    const d = adjustDefaults({ startAt: "2026-12-03T00:15:00Z", checkInAt: null, checkOutAt: null });
    expect(d).toEqual({ checkIn: "2026-12-03T07:15", checkOut: "" });
    // Đã có chấm công: giữ nguyên giá trị đã có.
    const e = adjustDefaults({ startAt: "2026-12-03T00:15:00Z", checkInAt: "2026-12-03T00:20:00Z", checkOutAt: "2026-12-03T05:00:00Z" });
    expect(e).toEqual({ checkIn: "2026-12-03T07:20", checkOut: "2026-12-03T12:00" });
  });
});

describe("kiểm tra form mẫu ca", () => {
  it("hợp lệ, kể cả ca qua đêm", () => {
    expect(validateTemplateForm({ name: "Ca đêm", startTime: "22:00", endTime: "02:00" })).toEqual({});
  });
  it("thiếu tên, giờ trùng nhau, tên quá dài", () => {
    expect(validateTemplateForm({ name: "  ", startTime: "08:00", endTime: "12:00" }).name).toBeDefined();
    expect(validateTemplateForm({ name: "A", startTime: "08:00", endTime: "08:00" }).endTime).toBeDefined();
    expect(validateTemplateForm({ name: "x".repeat(101), startTime: "08:00", endTime: "12:00" }).name).toBeDefined();
    expect(validateTemplateForm({ name: "A", startTime: "", endTime: "12:00" }).startTime).toBeDefined();
  });
});

const FORM: ShiftForm = { userId: "7", workDate: "2026-12-02", templateId: "3", shiftName: "", startTime: "08:00", endTime: "12:00", dutyRole: "", note: "" };

describe("kiểm tra form xếp ca", () => {
  it("dùng mẫu ca: không cần tên và giờ riêng", () => {
    expect(validateShiftForm(FORM)).toEqual({});
  });
  it("giờ riêng: cần tên và giờ khác nhau", () => {
    expect(validateShiftForm({ ...FORM, templateId: "" }).shiftName).toBeDefined();
    expect(validateShiftForm({ ...FORM, templateId: "", shiftName: "Ca lẻ", endTime: "08:00" }).endTime).toBeDefined();
    expect(validateShiftForm({ ...FORM, templateId: "", shiftName: "Ca lẻ" })).toEqual({});
  });
  it("thiếu nhân viên/ngày, ghi chú quá dài", () => {
    const e = validateShiftForm({ ...FORM, userId: "", workDate: "", note: "x".repeat(501) });
    expect(e.userId).toBeDefined();
    expect(e.workDate).toBeDefined();
    expect(e.note).toBeDefined();
  });
  it("payload chỉ gửi mẫu ca HOẶC giờ riêng, không gửi cả hai", () => {
    expect(shiftPayload(FORM)).toEqual({ userId: 7, workDate: "2026-12-02", dutyRole: undefined, note: undefined, templateId: 3 });
    const custom = shiftPayload({ ...FORM, templateId: "", shiftName: " Ca lẻ ", dutyRole: "CASHIER", note: " ghi chú " });
    expect(custom).toEqual({ userId: 7, workDate: "2026-12-02", dutyRole: "CASHIER", note: "ghi chú", shiftName: "Ca lẻ", startTime: "08:00", endTime: "12:00" });
    expect("templateId" in custom).toBe(false);
  });
});

describe("kiểm tra form chỉnh chấm công", () => {
  const base = { checkIn: "2026-12-01T08:00", checkOut: "2026-12-01T12:00", openingCash: "", reason: "Quên bấm vào ca" };
  const now = Date.parse("2026-12-01T09:00:00Z"); // 16:00 giờ Việt Nam

  it("hợp lệ", () => {
    expect(validateAdjustForm(base, true, now)).toEqual({});
  });
  it("bắt buộc lý do", () => {
    expect(validateAdjustForm({ ...base, reason: "  " }, true, now).reason).toBeDefined();
  });
  it("ca chưa có giờ vào thì bắt buộc nhập giờ vào", () => {
    expect(validateAdjustForm({ ...base, checkIn: "" }, false, now).checkIn).toBeDefined();
    expect(validateAdjustForm({ ...base, checkIn: "" }, true, now).checkIn).toBeUndefined();
  });
  it("giờ tan ca phải sau giờ vào ca", () => {
    expect(validateAdjustForm({ ...base, checkOut: "2026-12-01T07:00" }, true, now).checkOut).toBeDefined();
  });
  it("không cho giờ ở tương lai", () => {
    expect(validateAdjustForm({ ...base, checkIn: "2026-12-01T20:00", checkOut: "" }, true, now).checkIn).toBeDefined();
    expect(validateAdjustForm({ ...base, checkOut: "2026-12-01T20:00" }, true, now).checkOut).toBeDefined();
  });
  it("giờ vào ca không được sớm hơn cửa sổ mở ca (ví dụ giờ của ngày hôm trước)", () => {
    const startAt = "2026-12-01T01:00:00Z"; // 08:00 giờ VN
    const ok = { ...base, checkIn: "2026-12-01T07:35", checkOut: "" }; // sớm 25 phút: trong cửa sổ
    const early = { ...base, checkIn: "2026-12-01T07:20", checkOut: "" }; // sớm 40 phút: ngoài cửa sổ
    const yesterday = { ...base, checkIn: "2026-11-30T08:00", checkOut: "" };
    expect(validateAdjustForm(ok, true, now, startAt).checkIn).toBeUndefined();
    expect(validateAdjustForm(early, true, now, startAt).checkIn).toMatch(/sớm hơn 30 phút/);
    expect(validateAdjustForm(yesterday, true, now, startAt).checkIn).toBeDefined();
    // Không truyền startAt thì không kiểm tra cửa sổ (tương thích ngược).
    expect(validateAdjustForm(yesterday, true, now).checkIn).toBeUndefined();
  });
  it("tiền đầu ca sai định dạng", () => {
    expect(validateAdjustForm({ ...base, openingCash: "abc" }, true, now).openingCash).toBeDefined();
    expect(validateAdjustForm({ ...base, openingCash: "500.000" }, true, now).openingCash).toBeUndefined();
  });
});

describe("sao chép tuần và xếp hàng loạt", () => {
  it("cả hai ngày phải là thứ Hai và khác nhau", () => {
    expect(validateCopyWeek("2026-11-30", "2026-12-07")).toBeNull();
    expect(validateCopyWeek("2026-12-01", "2026-12-07")).toMatch(/nguồn/);
    expect(validateCopyWeek("2026-11-30", "2026-12-08")).toMatch(/đích/);
    expect(validateCopyWeek("2026-11-30", "2026-11-30")).toMatch(/khác/);
  });
  it("buildBulkItems nhân đủ nhân viên × ngày theo thứ tự nhân viên rồi ngày", () => {
    const items = buildBulkItems(5, [1, 2], ["2026-12-01", "2026-12-02"]);
    expect(items).toHaveLength(4);
    expect(items[0]).toEqual({ userId: 1, workDate: "2026-12-01", templateId: 5 });
    expect(items[3]).toEqual({ userId: 2, workDate: "2026-12-02", templateId: 5 });
  });
  it("rowErrorIndex đọc chỉ số dòng lỗi của backend", () => {
    expect(rowErrorIndex("items[3]")).toBe(3);
    expect(rowErrorIndex("items[12].userId")).toBe(12);
    expect(rowErrorIndex("note")).toBeNull();
    expect(rowErrorIndex(undefined)).toBeNull();
  });
});

describe("lưới lịch", () => {
  it("gom theo (nhân viên, ngày) và sắp theo giờ bắt đầu", () => {
    const a = shift({ id: 1, startAt: "2026-12-01T10:00:00Z" });
    const b = shift({ id: 2, startAt: "2026-12-01T01:00:00Z" });
    const c = shift({ id: 3, userId: 8 });
    const g = groupShifts([a, b, c]);
    expect(g.get(shiftKey(7, "2026-12-01"))?.map((s) => s.id)).toEqual([2, 1]);
    expect(g.get(shiftKey(8, "2026-12-01"))?.map((s) => s.id)).toEqual([3]);
    expect(g.get(shiftKey(9, "2026-12-01"))).toBeUndefined();
  });
});

describe("duyệt phiếu chốt ca (Q11)", () => {
  it("APPROVED là trạng thái cuối", () => {
    expect(canReview({ status: "APPROVED" }, "approve")).toBe(false);
    expect(canReview({ status: "APPROVED" }, "flag")).toBe(false);
  });
  it("đánh dấu chỉ từ PENDING_REVIEW; FLAGGED chỉ chuyển sang APPROVED", () => {
    expect(canReview({ status: "PENDING_REVIEW" }, "flag")).toBe(true);
    expect(canReview({ status: "FLAGGED" }, "flag")).toBe(false);
    expect(canReview({ status: "FLAGGED" }, "approve")).toBe(true);
    expect(canReview({ status: "PENDING_REVIEW" }, "approve")).toBe(true);
  });
  it("ghi chú bắt buộc: đánh dấu luôn cần; duyệt khi có chênh lệch hoặc đang FLAGGED", () => {
    expect(reviewNoteRequired({ status: "PENDING_REVIEW", variance: 0 }, "flag")).toBe(true);
    expect(reviewNoteRequired({ status: "PENDING_REVIEW", variance: 0 }, "approve")).toBe(false);
    expect(reviewNoteRequired({ status: "PENDING_REVIEW", variance: -1000 }, "approve")).toBe(true);
    expect(reviewNoteRequired({ status: "PENDING_REVIEW", variance: 500 }, "approve")).toBe(true);
    expect(reviewNoteRequired({ status: "FLAGGED", variance: 0 }, "approve")).toBe(true);
  });
});

describe("mã QR chấm công", () => {
  it("secondsLeft làm tròn lên và không âm", () => {
    const now = Date.parse("2026-12-01T08:00:00Z");
    expect(secondsLeft("2026-12-01T08:00:12.300Z", now)).toBe(13);
    expect(secondsLeft("2026-12-01T08:00:30Z", now)).toBe(30);
    expect(secondsLeft("2026-12-01T07:59:59Z", now)).toBe(0);
    expect(secondsLeft("không phải ngày", now)).toBe(0);
  });
  it("groupCode chia nhóm 3 số", () => {
    expect(groupCode("123456")).toBe("123 456");
    expect(groupCode("12345")).toBe("12345");
  });
});
