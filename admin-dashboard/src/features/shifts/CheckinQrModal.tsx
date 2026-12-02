"use client";

import { useEffect, useState } from "react";
import QRCode from "qrcode";
import { Banner, ErrorState, Skeleton } from "@/components/ui/Feedback";
import { Modal } from "@/components/ui/Modal";
import { useCheckinQr } from "./api";
import { groupCode, secondsLeft } from "./shiftUtils";

/** Vẽ QR từ chuỗi nội dung (client-side, không gửi nội dung ra ngoài). Lỗi vẽ -> vẫn còn mã 6 số để nhập tay. */
function QrImage({ payload }: { payload: string }) {
  const [src, setSrc] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let alive = true;
    QRCode.toDataURL(payload, { width: 280, margin: 1, errorCorrectionLevel: "M" })
      .then((url) => {
        if (alive) {
          setSrc(url);
          setFailed(false);
        }
      })
      .catch(() => alive && setFailed(true));
    return () => {
      alive = false;
    };
  }, [payload]);

  if (failed) return <p className="text-[13px] text-danger">Không vẽ được mã QR. Hãy đọc mã 6 số bên dưới.</p>;
  if (!src) return <Skeleton className="h-[280px] w-[280px]" />;
  // eslint-disable-next-line @next/next/no-img-element -- data URL cục bộ, không cần tối ưu ảnh của Next
  return <img src={src} width={280} height={280} alt="Mã QR chấm công tại quầy" className="rounded-ctl border border-line" />;
}

/**
 * Mã chấm công tại quầy (TOTP 6 số, đổi mỗi 30 giây). Mở trên máy tính/màn hình đặt ở quầy.
 * Mã tự làm mới khi hết hạn; đóng hộp thoại là ngừng gọi API và xóa mã khỏi bộ nhớ đệm.
 */
export function CheckinQrModal({ onClose }: { onClose: () => void }) {
  const query = useCheckinQr(true);
  const data = query.data;
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), 500);
    return () => clearInterval(t);
  }, []);

  const left = data ? secondsLeft(data.validUntil, now) : 0;
  const pct = data ? Math.min(100, Math.max(0, (left / data.stepSeconds) * 100)) : 0;

  return (
    <Modal open title="Mã QR chấm công tại quầy" description="Nhân viên quét mã hoặc nhập 6 số này khi bấm Vào ca. Mã đổi mỗi 30 giây." onClose={onClose} size="md">
      <div className="flex flex-col items-center gap-4">
        {query.isPending && (
          <div role="status" aria-label="Đang tải mã chấm công" className="flex flex-col items-center gap-3">
            <Skeleton className="h-[280px] w-[280px]" />
            <Skeleton className="h-8 w-40" />
          </div>
        )}
        {query.isError && !data && <ErrorState compact error={query.error} onRetry={() => void query.refetch()} />}
        {data && (
          <>
            {!data.required && (
              <div className="w-full">
                <Banner tone="warn" title="Chưa bắt buộc mã chấm công">
                  Cấu hình “Yêu cầu mã chấm công khi Vào ca” đang tắt, nên nhân viên vẫn Vào ca được mà không cần mã. Bật ở Cấu hình (ADMIN).
                </Banner>
              </div>
            )}
            <QrImage payload={data.qrPayload} />
            <p className="font-mono text-4xl font-semibold tracking-[0.2em]" aria-label={`Mã chấm công ${data.code.split("").join(" ")}`}>
              {groupCode(data.code)}
            </p>
            <div className="w-full max-w-[280px]">
              <div className="h-1.5 overflow-hidden rounded-full bg-surface-2" role="progressbar" aria-valuemin={0} aria-valuemax={data.stepSeconds} aria-valuenow={left} aria-label="Thời gian còn lại của mã">
                <div className={left <= 5 ? "h-full bg-danger" : "h-full bg-accent"} style={{ width: `${pct}%`, transition: "width 0.5s linear" }} />
              </div>
              <p className="mt-1 text-center text-[13px] text-ink-2" aria-live="off">
                Còn {left} giây
              </p>
            </div>
            {query.isError && <p className="text-[13px] text-warn">Không làm mới được mã. Đang thử lại…</p>}
          </>
        )}
      </div>
    </Modal>
  );
}
