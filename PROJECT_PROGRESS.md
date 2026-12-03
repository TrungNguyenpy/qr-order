# PROJECT_PROGRESS.md - Hệ thống QR Order

> **Quy tắc sử dụng file này (áp dụng cho mọi phiên làm việc, mọi giai đoạn)**
> - Đây là file theo dõi tiến độ DUY NHẤT của dự án. Không tạo thêm file log tiến độ khác. Chi tiết kỹ thuật của các giai đoạn đã `COMPLETED` (B1-B12 cũ, E2-E7) nằm ở **`docs/PROGRESS_ARCHIVE.md`** (kho tra cứu, không theo dõi tiến độ).
> - File này chỉ gồm: A (tổng quan), C (công việc đang thực hiện), D (issues), E1 (quyết định đã chốt), F (công việc tiếp theo), G (nhật ký). Khi một giai đoạn được nghiệm thu, chuyển chi tiết của nó sang `docs/PROGRESS_ARCHIVE.md` và để lại ở đây một dòng tóm tắt.
> - Đọc file này đầu tiên mỗi phiên mới; đối chiếu với source code thực tế, nếu lệch thì tin source code và sửa lại file này.
> - Cập nhật: sau mỗi chức năng/module, sau mỗi giai đoạn hoặc lần sửa lỗi nghiêm trọng, khi đổi kiến trúc/database/quy tắc nghiệp vụ, và trước khi kết thúc phiên.
> - Nhãn trạng thái tiến độ chỉ có 4 loại: `NOT STARTED`, `IN PROGRESS`, `COMPLETED`, `BLOCKED`. Bảng Issues (mục D) dùng thêm nhãn vấn đề: `Đã giải quyết`, `Mở`, và `OPEN - WAITING_FOR_INFO (PENDING)` cho D7 theo xác nhận của người dùng.
> - Chỉ ghi nhận điều đã thực sự làm. Không đánh `COMPLETED` khi chưa xong và chưa kiểm tra. Không ghi nhận source code chưa tồn tại. Không ghi phần trăm tiến độ khi chưa có căn cứ đo.
> - Không xóa lịch sử cũ: chỉ cập nhật trạng thái hoặc bổ sung, và ghi vào mục G.

**Cập nhật lần cuối:** 27/11/2026
**Phiên:** **CHỐT SỔ DỰ ÁN (27/11/2026)** - người dùng báo kiểm thử thật các nhánh biên còn mở của Customer Web (PIN bàn, `cancel-requests` + Manager duyệt, `SESSION_CLOSED`, VietQR động quét bằng điện thoại thật qua LAN) và 3/3 workflow GitHub Actions xanh → Customer Web, VietQR và toàn dự án `COMPLETED`; viết lại `README.md` gốc làm trang giới thiệu. Các phiên cũ (giữ lịch sử): Customer Web (Next.js) chạy cùng backend thật (docker compose, cổng 8081): sửa 5 lỗi phát hiện khi chạy thật, người dùng báo kiểm thử E2E thủ công **3/3 luồng chính đạt** (realtime xác nhận đơn/bếp, hủy món và yêu cầu hủy, yêu cầu thanh toán + hóa đơn tạm tính) → Customer Web vẫn `IN PROGRESS` (chưa có test tự động/CI, chưa kiểm các nhánh lỗi: PIN, hết hạn JWT, `SESSION_CLOSED`, 429; mục C0). Trước đó cùng ngày: Nghiệm thu Giai đoạn 6 - Report & Analytics + FR-ORD-05: build thật 476/476 PASS (người dùng, 22/11/2026) → `COMPLETED`; người dùng xác nhận BE-34 - BE-38, ghi nhận BE-39, BE-40. **Toàn bộ 12 module backend đã có API và `COMPLETED`**. Chi tiết GĐ6: `docs/PROGRESS_ARCHIVE.md` B16, E11

**Phiên (23/11/2026) - Admin Dashboard Đợt 1:** AI viết mã `admin-dashboard/` (đăng nhập + làm mới token tuần tự, nhân sự/permission, cấu hình nhà hàng, menu, bàn/QR). Trên bản sao sạch `npm ci`: `typecheck`, `lint`, `test` (32/32), `build` đều pass; `next start` trả 200 cho mọi route. **Chưa chạy cùng backend thật, chưa mở bằng trình duyệt** nên Admin Dashboard giữ `IN PROGRESS` (mục C1, AD-01..AD-06). AI không commit/push.

---

## A. Tổng quan tiến độ

| Mục | Nội dung |
| :--- | :--- |
| Tên dự án | QR Order - hệ thống đặt món tại bàn cho nhà hàng qua mã QR |
| Mô tả | Khách quét QR tại bàn, xem menu, đặt món theo phiên bàn (Table Session). Nhân viên/bếp nhận và cập nhật trạng thái order real-time. Admin quản lý menu, bàn, QR, nhân sự, doanh thu, báo cáo |
| Giai đoạn hiện tại | **Backend: tất cả giai đoạn GĐ0 - GĐ6 `COMPLETED`.** Giai đoạn 6 - Report & Analytics + FR-ORD-05: `COMPLETED` (22/11/2026, build thật 476/476 PASS). **Frontend: Customer Web `IN PROGRESS`** (đã chạy với backend thật; E2E thủ công 3 luồng chính đạt theo người dùng; còn test tự động, CI và các nhánh lỗi - mục C). Admin Dashboard, Staff App, hardening GĐ8: `NOT STARTED`; người dùng chọn thứ tự 1 → 2 → 4 → 3 (đẩy GitHub/CI → Customer Web → Admin → Staff) |
| Trạng thái chung | `IN PROGRESS` (dự án). PROMPT 01, PROMPT 02, PROMPT 03 (GĐ0), PROMPT 04 (GĐ1), GĐ2 (Menu), GĐ3 (Table, QR, Session), PROMPT 07 (GĐ4 Order & Kitchen), GĐ5a (Billing, Payment, ServiceCall), GĐ5b (Void, Refund, Bill thay thế), GĐ6 (Report + FR-ORD-05) - backend `COMPLETED`. Customer Web `IN PROGRESS`. Chưa làm: Admin Dashboard, Staff App, hardening (GĐ8) |
| Hiện trạng thực tế | Repository cục bộ `qr-order/`: `qr-order-backend/` (143 file Kotlin main; 78 file test; 476/476 test GĐ0-GĐ6 PASS theo build thật của người dùng ngày 22/11/2026 (377 test GĐ0-GĐ5b PASS từ 21/11/2026); GĐ6 thêm 99 `@Test` mới (46 unit + 53 integration); build thật 22/11/2026: 476/476 PASS; migration V1/V2/V3 không đổi, không có V4), `docker-compose.yml`, `.env.example`, `.gitignore`, CI GitHub Actions, `docs/PROGRESS_ARCHIVE.md`, file này. **Người dùng báo (22/11/2026) đã đẩy repository lên GitHub để kích hoạt CI `backend-ci.yml` - AI chưa thấy kết quả CI, chưa xác nhận.** **`customer-web/`** (mới, 22/11/2026; cùng cấp `qr-order-backend/`): Next.js 16 App Router, React 19, TypeScript, Tailwind v4, Axios, TanStack Query v5, Zustand v5, `@stomp/stompjs`, `sockjs-client`; đã chạy cùng backend thật qua docker compose (người dùng); chi tiết ở mục C. Chưa có Admin Dashboard, Staff App |
| Admin Dashboard | **`IN PROGRESS`** (23/11/2026, thay cho nhãn `NOT STARTED` ở các dòng trên). `admin-dashboard/` cùng cấp `qr-order-backend/` và `customer-web/`: Next.js 16, React 19, TypeScript strict, Tailwind v4, Axios, TanStack Query v5, Zustand v5, `@stomp/stompjs`, Vitest. **Đợt 1 đã có mã**: đăng nhập, nhân sự + permission, cấu hình, menu, bàn + QR. Đợt 2 (giám sát phiên/đơn, duyệt hủy món, báo cáo) chưa làm. Chi tiết mục C1 |
| Admin Dashboard Đợt 2 | **`IN PROGRESS`** (23/11/2026). Đã có mã: `/reports` (KPI, biểu đồ doanh thu, top món, thời gian phục vụ, CSV), `/sessions` (danh sách phiên, chi tiết, force-close, mở lại), `/operations` (duyệt/từ chối hủy món, hóa đơn cần xử lý: Void, rút Void, hoàn tiền, Bill thay thế). **Chưa chạy với backend thật.** Đợt 1: người dùng báo đã kiểm thử đủ nhóm A-E với backend thật (23/11/2026), khớp hợp đồng API. Chi tiết mục C2 |
| Admin Dashboard (Đợt 1 + Đợt 2) | **`COMPLETED`** (23/11/2026, thay thế nhãn `IN PROGRESS` ở các dòng Admin Dashboard phía trên). Người dùng đã kiểm thử trên trình duyệt với backend thật: toàn bộ Đợt 1 (nhóm A-E) và Đợt 2 (`/reports`, `/sessions`, `/operations`), mọi luồng chạy đúng, khớp hợp đồng API, không còn lỗi. Chi tiết mục C3 |
| **Trạng thái chung toàn dự án (27/11/2026)** | **`COMPLETED`** (thay thế các nhãn `IN PROGRESS` ở các dòng phía trên). Backend GĐ0 - GĐ6, Admin Dashboard, Customer Web (C0), Staff App (Đợt 1 - 4) và VietQR đều `COMPLETED`. **Căn cứ (người dùng báo bằng chữ, AI chưa tự quan sát được giao diện/thiết bị):** (1) kiểm thử thật Customer Web: nhập PIN bàn, yêu cầu hủy món đang chế biến (`cancel-requests`) + Manager duyệt, phiên tự khóa/đóng `SESSION_CLOSED`, VietQR động quét thử trên điện thoại thật qua LAN; (2) cả 3 workflow `backend-ci`, `admin-dashboard-ci`, `customer-web-ci` xanh trên GitHub. Chi tiết: C0, khối VietQR, mục G (dòng 27/11/2026) |
| % hoàn thành | Chưa tính (chưa có căn cứ đo) |

### Công nghệ (stack đã thống nhất)

| Thành phần | Công nghệ |
| :--- | :--- |
| Customer Web | Next.js, TypeScript, Tailwind CSS, Axios, TanStack Query, Zustand (+ `@stomp/stompjs`, `sockjs-client` cho realtime) |
| Admin Dashboard | Next.js, TypeScript, Tailwind CSS, Axios, TanStack Query, Zustand |
| Staff App (gồm chế độ giao diện Bếp) | Flutter, Dart, Dio, BLoC hoặc Provider |
| Backend API | Kotlin 1.9.25, Spring Boot 3.5.16, Java 21, Gradle 8.14.3 (Kotlin DSL), Spring Security, Spring Data JPA (Hibernate 6.6), JWT (jjwt 0.12.6), WebSocket STOMP/SockJS (Simple Broker một instance), Bean Validation, SpringDoc OpenAPI 2.8.14; GĐ3: ZXing 3.5.4 (`core`, `javase`), OpenPDF 3.0.5 (`com.github.librepdf:openpdf`). GĐ4, GĐ5a, GĐ5b, GĐ6 không thêm thư viện |
| Database | PostgreSQL 16 (dev: Docker image `postgres:16-alpine`) |
| Migration | Flyway (Spring Boot quản lý phiên bản) + `flyway-database-postgresql`; Hibernate chỉ `validate` |
| Dịch vụ/DevOps | Cloudinary (GĐ2: Upload API REST có ký, không thêm SDK), Docker (Dockerfile nhiều tầng + docker-compose), GitHub (CI GitHub Actions) |
| Kiểm thử/hợp đồng | JUnit 5 + kotlin.test, Testcontainers (integration test), MockMvc, MockRestServiceServer, OpenAPI (API contract) |

### 12 module nghiệp vụ

Authentication & Authorization, User, Category, Product, Table, QR Code, Table Session, Order, Kitchen, Notification, Payment, Report & Analytics. Thêm module hỗ trợ `settings` (restaurant_settings).
Trạng thái triển khai (service/API): Authentication & Authorization, User Management, `settings`, AuditService - backend `COMPLETED` (GĐ1); Category Management, Product Management (option, ảnh Cloudinary, menu công khai) - backend `COMPLETED` (GĐ2); Table Management, QR Code Management, Table Session Management - backend `COMPLETED` (GĐ3); Order Management và Kitchen Management - backend `COMPLETED` (GĐ4, 21/11/2026; Staff App chưa làm); Notification - có kênh `/topic/menu`, `/topic/tables`, `/topic/session/{id}`, `/topic/staff/orders` (GĐ2-GĐ3) và GĐ4 thêm kênh order (`/topic/kitchen/orders`, `/topic/staff/orders`, `/topic/staff/ready`, `/topic/session/{id}` loại `ORDER_CHANGED`); GĐ5a (`COMPLETED` 21/11/2026): ServiceCall (`SERVICE_CALL_CHANGED`), Payment phần tính tiền/giảm giá/thanh toán/phiếu nội bộ/đóng phiên/mở lại phiên/force-close có Bill (`BILL_CHANGED`); GĐ5b (`COMPLETED` 21/11/2026): Payment phần Void/Refund/rút Void/Bill thay thế/Manager mở lại phiên sau Void/danh sách Cần xử lý/phiếu hoàn tiền; Report & Analytics - backend `COMPLETED` (GĐ6, 22/11/2026, 476/476 PASS); FR-ORD-05 (nhân viên đặt/sửa/hủy món hộ) - backend `COMPLETED` (GĐ6). Customer Web: `IN PROGRESS` (22/11/2026, mục C0). Admin Dashboard, Staff App chưa làm.

### Các giai đoạn PROMPT 01 - 10

| PROMPT | Tên giai đoạn | Trạng thái | Ghi chú |
| :--- | :--- | :--- | :--- |
| 01 | Business Analysis | `COMPLETED` | Người dùng nghiệm thu SRS v0.3 ngày 19/11/2026 |
| 02 | Database Design | `COMPLETED` | 181/181 test schema PASS; nghiệm thu 19/11/2026 |
| 03 | Giai đoạn 0 - Khung Backend & Flyway thật | `COMPLETED` | Build thật 20/11/2026: 67/67 PASS |
| 04 | Giai đoạn 1: Authentication, User, RBAC & Settings | `COMPLETED` | Build thật 20/11/2026: 133/133 PASS |
| 07 | Giai đoạn 4: Order & Kitchen Management (tên do người dùng đặt) | `COMPLETED` | Build thật 21/11/2026: 313/313 PASS (theo người dùng) |
| 05, 06, 08 - 10 | Chưa có tên chính thức | `NOT STARTED` | Không tự đặt tên (D7). GĐ2, GĐ3, GĐ5a, GĐ5b, GĐ6, Customer Web không ghi số PROMPT |

### Giai đoạn theo SRS §13

| GĐ | Nội dung | Trạng thái |
| :--- | :--- | :--- |
| 0 | Nền tảng: GitHub, Docker Compose, env, khung Spring Boot, Flyway, quy ước API/lỗi, OpenAPI, CI | Backend: `COMPLETED` (20/11/2026). Người dùng báo đã đẩy repository lên GitHub (22/11/2026; kết quả CI chưa được AI xác nhận). Chưa làm: skeleton Admin/Staff gọi health-check |
| 1 | Auth + User + Permission + Restaurant Settings + AuditService | Backend: `COMPLETED` (20/11/2026). Chưa làm: giao diện Admin/Staff App |
| 2 | Menu: Category, Product, OptionGroup/OptionItem, Cloudinary | Backend: `COMPLETED` (20/11/2026, 192/192 PASS). Chưa làm: Admin UI menu. Customer Web xem menu công khai: đã chạy với backend thật (xem C0) |
| 3 | Table, QR Code & Table Session | Backend: `COMPLETED` (21/11/2026, 241/241 PASS). Chưa làm: Admin UI bàn/QR, sơ đồ bàn Staff App. Customer Web quét QR/join phiên: đã chạy với backend thật (xem C0) |
| 4 | Order & Kitchen Management (PROMPT 07; SRS §13 đặt Order ở GĐ4 và phần Kitchen ở GĐ5 - backend Kitchen đã làm sớm ở đây) | Backend: `COMPLETED` (21/11/2026, 313/313 PASS). Chưa làm: Staff App duyệt đợt/KDS; FR-ORD-05 chuyển sang GĐ6. Customer Web đặt món/theo dõi: E2E thủ công đạt theo người dùng (xem C0) |
| 5 | Billing & Payment + ServiceCall (BE-28, người dùng chốt 21/11/2026: gộp ServiceCall, tách 5a/5b; SRS §13 đặt Payment ở GĐ6) | **5a** (Tính tiền, giảm giá, thanh toán, phiếu nội bộ, đóng phiên, Staff mở lại phiên, force-close có Bill, ServiceCall): backend `COMPLETED` (21/11/2026, 362/362 PASS). **5b** (Void có hoàn tiền, Refund, rút Void, Bill thay thế, Manager mở lại phiên sau Void, Cần xử lý, phiếu hoàn tiền): backend `COMPLETED` (21/11/2026, 377/377 PASS) |
| 6 | Report & Analytics (FR-RPT-01..03) + FR-ORD-05 nhân viên đặt/sửa/hủy món hộ khách - giai đoạn backend cuối trước Frontend (người dùng yêu cầu 21/11/2026; SRS §13 đặt Report ở giai đoạn sau Payment) Backend: `COMPLETED` (22/11/2026, 476/476 PASS; người dùng chốt BE-34 - BE-38). Chưa làm: Admin UI báo cáo, Staff App đặt món hộ |
| 7 - 8 | Theo SRS §13 (Frontend, Hardening...; đánh số lại khi người dùng yêu cầu) | `NOT STARTED` (Customer Web là phần Frontend đầu tiên, đang `IN PROGRESS`, xem C) |

---

## C. Công việc đang thực hiện

### C0. Customer Web (Frontend) - `COMPLETED` (27/11/2026; trước đó `IN PROGRESS` từ 22/11/2026)

**Vị trí:** `customer-web/` (cùng cấp `qr-order-backend/`). Môi trường làm việc của AI không clone được repo GitHub (chưa liên kết tài khoản GitHub) nên mã được viết ở bản cục bộ và giao cho người dùng qua file zip; **AI không commit/push** (người dùng giải nén và commit).

**Phần đã xong (đã có mã):**

| Hạng mục | Nội dung | File chính |
| :--- | :--- | :--- |
| Cấu hình | Next.js 16, React 19, TS strict, Tailwind v4, ESLint, `.env.example` (`NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_WS_URL`, `NEXT_PUBLIC_MAX_ITEM_QUANTITY`), README | `package.json`, `tsconfig.json`, `next.config.ts`, `postcss.config.mjs`, `eslint.config.mjs`, `.env.example`, `.gitignore`, `README.md`, `src/app/globals.css` |
| Lớp API | Axios (`/api/v1`), bóc `ApiResponse`, `ApiError` (code, status, `Retry-After`), gia hạn Guest JWT tuần tự một luồng (BE-06), 401 → gia hạn rồi thử lại 1 lần, thất bại → re-join bằng `qrToken` + `deviceId`, `401 SESSION_CLOSED` → đánh dấu phiên đóng | `src/lib/api/client.ts`, `endpoints.ts`, `types.ts` (DTO + normalizer), `src/lib/errors.ts` |
| Store | Zustand `session` (persist; token, sessionId, tableName, pinRequired, canOrder, phase; trạng thái nạp qua `persist.hasHydrated` + `useSyncExternalStore`), `cart` (persist; gộp dòng theo sản phẩm + option + ghi chú; `clientRequestId` giữ khi retry lỗi mạng) | `src/stores/session.ts`, `cart.ts` |
| Realtime | STOMP: `ws(s)://` = WebSocket thuần (khuyến nghị `ws://host/ws/websocket`), `http(s)://` = SockJS (nạp động, chỉ khi dùng); subscribe `/topic/menu`, `/topic/session/{sessionId}`; sự kiện chỉ là tín hiệu làm mới (invalidate query), kết nối lại → tải lại bằng REST; tự gia hạn JWT trước hạn 60 giây | `src/lib/realtime/stomp.ts`, `src/hooks/useSessionRuntime.ts` |
| Màn hình | `/` (hướng dẫn quét QR); `/t/[token]` (join, PIN 4 số, phiên đóng, 404/409/422/429); `/menu` (lọc danh mục, tìm kiếm không dấu, món hết mờ + không thêm được, modal option SINGLE/MULTIPLE, required, min/max, ghi chú); `/cart` (Zustand, gửi đợt có `clientRequestId`); `/orders` (đợt + trạng thái từng món, hủy PENDING/CONFIRMED, yêu cầu hủy PREPARING/READY, chặn khi Order LOCKED); `/service` (CALL_STAFF, REQUEST_PAYMENT có xác nhận, hóa đơn tạm tính, 404 = chưa có bill). Mọi màn dữ liệu có Loading (skeleton) / Empty / Error (nút Thử lại) / Success | `src/app/**`, `src/components/ui/*` |

**Kết quả kiểm tra:**

| Kiểm tra | Kết quả | Nguồn |
| :--- | :--- | :--- |
| `npm run typecheck` (`tsc --noEmit`, strict + `noUncheckedIndexedAccess`) | PASS, 0 lỗi (sau mỗi lần sửa) | AI chạy |
| `npm run lint` (ESLint `eslint-config-next`) | PASS, 0 lỗi (đã sửa 1 lỗi `react-hooks/purity` ở `service/page.tsx`) | AI chạy |
| `next build` (production) | PASS (7 route; chạy lần đầu, các lần sửa sau chỉ chạy typecheck + lint) | AI chạy |
| Chạy cùng backend thật (docker compose; backend cổng 8081, Postgres 5433) | Join `dev-qr-T01` → menu → header "Bàn 1" + chấm "Trực tuyến" (realtime kết nối) | Người dùng, có ảnh chụp màn hình |
| Đặt món có option bắt buộc + ghi chú (món "Phở bò tái": Lớn, Thêm thịt, Thêm trứng, Thêm rau; "Ít cay") | Đợt 1 hiện đúng món, option, ghi chú, trạng thái "Chờ xác nhận", tổng 103.000đ; gọi nhân viên (`CALL_STAFF`) thành công; bill chưa có → màn trống đúng (404 xử lý như trạng thái trống) | Người dùng, có ảnh chụp màn hình |
| E2E thủ công luồng 1: MANAGER (Swagger) claim + confirm đợt → bếp PREPARING → READY; web tự cập nhật realtime không tải lại | Đạt (người dùng báo) | Người dùng, **AI chỉ có báo cáo bằng chữ** |
| E2E thủ công luồng 2: hủy món CONFIRMED thành công; món PREPARING/READY đổi thành nút "Yêu cầu hủy"; đợt 2 tự CONFIRMED sau khi phiên đã xác minh | Đạt (người dùng báo); **việc gửi yêu cầu hủy món đang nấu và Manager duyệt chưa được báo cáo rõ** | Người dùng, AI chỉ có báo cáo bằng chữ |
| E2E thủ công luồng 3: khách yêu cầu thanh toán; MANAGER `POST /orders/{id}/bill` (giảm giá 10%) → 201; web hiện banner "Bàn đang chờ thanh toán", khóa nút gọi món/thanh toán, hiển thị hóa đơn tạm tính | Đạt (người dùng báo); có ảnh: giảm giá -10.300đ, VAT 6.867đ, tổng 92.700đ; lỗi "Tạm tính 0đ" đã phát hiện và sửa (CW-06) | Người dùng, có ảnh chụp màn hình (sau sửa lỗi) |
| Test tự động (Vitest + jsdom) | **66/66 PASS** (người dùng chạy 27/11/2026; 61/61 trước khi thêm test VietQR). Chi tiết bản 61/61: (3 file: `client.test.ts` gia hạn JWT tuần tự/re-join/SESSION_CLOSED/chuẩn hóa lỗi; `types.test.ts` normalizer DTO join/menu/đơn/bill/service-call; `cart.test.ts` gộp dòng, giới hạn số lượng, `clientRequestId`). Chạy lại 26/11/2026 trên bản sao sạch (`npm ci`) | AI chạy |
| CI cho `customer-web` (`.github/workflows/customer-web-ci.yml`: `npm ci`, lint, typecheck, test, build; lọc theo `customer-web/**`) | Các bước tương ứng đã chạy PASS cục bộ (lint 0 lỗi, typecheck 0 lỗi, test 61/61, `next build` 7 route). **Chưa quan sát lượt chạy trên GitHub Actions** | AI chạy cục bộ; cần người dùng xác nhận trên GitHub |

**Nghiệm thu C0 (27/11/2026, người dùng báo):** kiểm thử thật các nhánh biên (mục 1, 3, 5, 7 bên dưới) đều đạt; CI `customer-web-ci` xanh. Mục 2 và 4 người dùng **không báo riêng từng nhánh**: ghi nhận là chỉ được phủ bởi test tự động (`client.test.ts`, `cart.test.ts`, `types.test.ts`), chưa có xác nhận thủ công riêng với backend thật; không chặn `COMPLETED` vì luồng chính và các nhánh biên quan trọng đã đạt. Danh sách dưới đây giữ nguyên làm lịch sử (nhãn "Chưa kiểm chứng" là tại thời điểm 22/11/2026):

**Chưa kiểm chứng với backend thật (tại 22/11/2026; cập nhật kết quả ở cuối mỗi mục):**

1. Nhánh PIN bàn (`require_table_pin`): màn nhập PIN, `verify-pin`, `TABLE_PIN_INVALID`, `TABLE_PIN_REQUIRED`. **→ Đạt (người dùng báo 27/11/2026).**
2. Hết hạn Guest JWT: gia hạn chủ động (`POST /guest/session/token`) và re-join khi hết hạn hẳn (BE-06, tuần tự một luồng).
3. `401 SESSION_CLOSED` (phiên đóng) → màn kết thúc phiên; sự kiện `SESSION_CHANGED` CLOSED/REOPENED; `429` + `Retry-After`; mất mạng rồi kết nối lại (reconnect + resync). **→ Phần `SESSION_CLOSED`/đóng phiên: đạt (người dùng báo 27/11/2026). `429` và reconnect không được báo riêng: chỉ có test tự động.**
4. Gửi lặp cùng `clientRequestId` (replay 200), `MAX_PENDING_BATCHES_REACHED`, `PRODUCT_NOT_AVAILABLE` (món vừa hết sau khi đã vào giỏ), `/topic/menu` (đổi SOLD_OUT tức thời).
5. Gửi yêu cầu hủy món đang nấu (`cancel-requests`) và phản ứng khi Manager duyệt/từ chối; hủy khi Order LOCKED. **→ `cancel-requests` + Manager duyệt: đạt (người dùng báo 27/11/2026).**
6. ~~Test tự động và CI~~ — đã có (xem bảng kết quả); CI trên GitHub đã xanh (người dùng báo 27/11/2026). Chưa có component test (Testing Library) cho màn hình; test gia hạn token chạy ở mức `client.ts` với mock HTTP, chưa phải backend thật.
7. Kiểm tra trên điện thoại thật qua mạng LAN (cần thêm origin `http://<IP-máy>:3000` vào `CORS_ALLOWED_ORIGINS` và `WS_ALLOWED_ORIGINS`). **→ Đạt, kèm quét VietQR động bằng điện thoại thật (người dùng báo 27/11/2026).**

---

Không có giai đoạn backend nào đang viết mã. **Giai đoạn 6 - Report & Analytics + FR-ORD-05 (Backend): `COMPLETED`** (22/11/2026). Build thật của người dùng: `BUILD SUCCESSFUL`, **476/476 PASS** (377 cũ + 99 mới). Lịch sử build: lần 1 không biên dịch được test (`StaffOrderIT` gọi `cancelItem` bị trùng tên với hàm cùng tên của lớp base `TableIntegrationTestBase` → đổi thành `staffCancelItem`); lần 2: 473 test, 2 FAIL do mã test (`order_confirmation_mode = 'ALWAYS'` không hợp lệ, phải là `ALL`; `adminWithReportView()` tạo trùng user `admin_report` trong vòng lặp); lần 3: 476/476 PASS. Không sửa mã main. Người dùng xác nhận BE-34 - BE-38, ghi nhận BE-39, BE-40. Chi tiết: `docs/PROGRESS_ARCHIVE.md` **B16**, **E11**; README mục "API Giai đoạn 6".

**Giai đoạn 5b - Void có hoàn tiền, Refund, rút Void, Bill thay thế (Backend): `COMPLETED`** (21/11/2026). Build thật lần 1: `BUILD SUCCESSFUL`, 377/377 PASS (362 cũ + 15 mới), không cần sửa mã. Người dùng xác nhận BE-32, ghi nhận BE-33. Chi tiết: `docs/PROGRESS_ARCHIVE.md` **B15**, **E10**.

**Giai đoạn 5a - Billing, Payment, đóng phiên, ServiceCall (Backend): `COMPLETED`** (21/11/2026). Build thật lần 2: `BUILD SUCCESSFUL`, 362/362 PASS (313 cũ + 49 mới); lần 1 đỏ 31 test do helper test (đã sửa, không đổi mã main). Người dùng xác nhận BE-29, BE-31. Chi tiết: `docs/PROGRESS_ARCHIVE.md` **B14**, **E9**.

**Giai đoạn 4 - Order & Kitchen Management (Backend): `COMPLETED`** (21/11/2026). Chi tiết: `docs/PROGRESS_ARCHIVE.md` **B13**, **E8**.

**Lịch sử các giai đoạn đã nghiệm thu:** GĐ0 (20/11, 67/67), GĐ1 (20/11, 133/133), GĐ2 (20/11, 192/192), GĐ3 (21/11, 241/241), GĐ4 (21/11, 313/313), GĐ5a (21/11, 362/362), GĐ5b (21/11, 377/377), GĐ6 (22/11, 476/476) đều `COMPLETED` sau build thật của người dùng; chi tiết triển khai, bảng file/API/test và kết quả kiểm chứng của từng giai đoạn ở **`docs/PROGRESS_ARCHIVE.md` mục B9-B16**. PROMPT 02 `COMPLETED` (19/11), PROMPT 01 `COMPLETED` (19/11): B1-B8 ở cùng file. Ngoài phạm vi các giai đoạn đã giao (chưa làm): Admin UI (GĐ1-GĐ5), Staff App, skeleton Admin/Staff, thử upload Cloudinary thật (BE-17).

### C1. Admin Dashboard Đợt 1 (Frontend) - `IN PROGRESS` (23/11/2026)

**Vị trí:** `admin-dashboard/` (cổng dev 3001); workflow `.github/workflows/admin-dashboard-ci.yml`. AI không commit/push; mã giao bằng file zip như Customer Web (CW-05).

**Đã có mã (Đợt 1):**

| Nhóm | Nội dung | File chính |
| :--- | :--- | :--- |
| Nền tảng | Axios `/api/v1`, bóc `ApiResponse`, `ApiError`; làm mới token **tuần tự một luồng** (BE-06) + khóa liên tab (Web Locks) + đọc lại `localStorage` trước khi refresh; 401 → refresh rồi thử lại 1 lần; lỗi mạng/5xx khi refresh không đăng xuất; `403 REAUTHENTICATION_FAILED` không đăng xuất; tải PNG/PDF kèm Authorization; Zustand `auth` (persist) + `toast`; `QueryClient` có xử lý chung `409 CONCURRENT_MODIFICATION`; UI dùng chung (Modal, DataTable + phân trang, ReasonDialog, RowMenu, Tabs, QueryBoundary 4 trạng thái) | `src/lib/api/{client,types,auth,query}.ts`, `src/lib/errors.ts`, `src/lib/access.ts`, `src/stores/*`, `src/components/ui/*`, `src/app/providers.tsx` |
| Đăng nhập, khung | `/login` (chỉ ADMIN/MANAGER; `next` an toàn; hiện lý do bị đăng xuất), `/auth/me` đồng bộ, sidebar theo role, đổi mật khẩu, đăng xuất, `AccessGuard` theo role/permission (ADMIN không kế thừa quyền MANAGER) | `src/app/login/page.tsx`, `src/components/layout/*`, `src/features/auth/ChangePasswordModal.tsx` |
| Nhân sự + permission (ADMIN) | Danh sách lọc/phân trang; tạo (tạo role ADMIN cần xác thực lại); sửa họ tên; khóa/mở khóa/ngừng; đổi role (mật khẩu + lý do); cấp/thu hồi permission (tự cấp/thu cần mật khẩu); đặt lại mật khẩu | `src/features/users/*`, `src/app/(admin)/employees/page.tsx` |
| Cấu hình (ADMIN) | `GET/PUT /settings` kèm `version`; đổi % ↔ tỷ lệ; BR-P04 (phí phục vụ > 0 phải chốt chịu VAT) | `src/features/settings/*`, `src/app/(admin)/settings/page.tsx` |
| Menu (ADMIN, MANAGER) | Danh mục: tìm kiếm, ẩn/hiện, thêm/sửa, sắp xếp thứ tự. Món: lọc theo danh mục/trạng thái, thêm/sửa/giá, đổi trạng thái AVAILABLE/SOLD_OUT/HIDDEN, ảnh (JPEG/PNG/WebP ≤ 5MB, kiểm tra phía client), gán nhóm option. Nhóm option + lựa chọn: CRUD, bật/tắt, kiểm tra BR-O03 phía client | `src/features/menu/*`, `src/app/(admin)/menu/*` |
| Bàn & QR | Sơ đồ bàn theo khu vực + lọc trạng thái, danh sách có lọc; thêm/sửa/ngừng dùng bàn (ADMIN); xác nhận dọn CLEANING → AVAILABLE (MANAGER); QR: xem (cảnh báo `reproducible: false`), sinh, xoay, thu hồi (có lý do), lịch sử, xem trước và tải PNG, PDF một bàn, PDF hàng loạt (ADMIN). Realtime: MANAGER STOMP `/topic/tables`, `/topic/staff/orders`; ADMIN làm mới 30 giây (AD-02) | `src/features/tables/*`, `src/lib/realtime/stomp.ts`, `src/app/(admin)/tables/page.tsx` |
| Kiểm thử tự động | Vitest + jsdom, 32 test / 7 file: làm mới token (N request 401 đồng thời → đúng 1 request refresh; refresh 401 → đăng xuất kèm lý do; 503 không đăng xuất; `INVALID_CREDENTIALS` không refresh; 403 không đăng xuất; chỉ thử lại một lần), quy tắc truy cập, BR-O03, kiểm tra form cấu hình, form bàn, quy đổi %, chuẩn hóa URL WebSocket | `src/**/*.test.ts` |
| CI | `admin-dashboard-ci`: `npm ci` → lint → typecheck → test → build (chỉ chạy khi có thay đổi trong `admin-dashboard/**`) | `.github/workflows/admin-dashboard-ci.yml` |

**Kết quả kiểm tra (AI chạy, 23/11/2026, trên bản sao sạch dùng `npm ci`):**

| Kiểm tra | Kết quả |
| :--- | :--- |
| `npm run typecheck` | exit 0, 0 lỗi |
| `npm run lint` | exit 0, 0 lỗi |
| `npm test` | 32/32 PASS (7 file) |
| `npm run build` | PASS, 9 route |
| `next start` + `curl` các route `/login`, `/tables`, `/menu/products`, `/employees`, `/settings` | HTTP 200; `/` chuyển hướng 307 |

**Chưa kiểm chứng (còn thiếu trước khi đánh `COMPLETED`):**

1. Chạy cùng backend thật (docker compose): đăng nhập ADMIN và MANAGER, từng luồng ở bảng trên. AI chưa mở trình duyệt nên chưa quan sát giao diện thực tế.
2. Upload ảnh món lên Cloudinary thật (BE-17); tải PNG/PDF QR và PDF hàng loạt; đổi role/permission/mật khẩu của chính mình (buộc đăng nhập lại, AD-03).
3. STOMP của MANAGER: kết nối, sự kiện, kết nối lại sau mất mạng.
4. Các nhánh lỗi: `409 CONCURRENT_MODIFICATION` trên từng form, `TABLE_IN_USE`, `TABLE_CODE_TAKEN`, `LAST_ACTIVE_ADMIN`, 403 sai mật khẩu xác thực lại.
5. Thêm origin `http://localhost:3001` vào `CORS_ALLOWED_ORIGINS` và `WS_ALLOWED_ORIGINS` của backend (AD-05).
6. Chưa có test component; chưa đo trên điện thoại/màn hình hẹp.

**Việc Đợt 2 (chưa làm, chờ người dùng yêu cầu):** giám sát phiên và đơn, duyệt yêu cầu hủy món (`ITEM_CANCEL_APPROVE`), danh sách "Cần xử lý" của thanh toán, báo cáo + biểu đồ (`REPORT_VIEW`, thêm `recharts`) + CSV.

### C2. Admin Dashboard Đợt 2 (Frontend) - `IN PROGRESS` (23/11/2026)

**Ghi nhận Đợt 1:** người dùng báo đã kiểm thử toàn bộ Đợt 1 (nhóm A-E) với backend thật, mọi luồng chạy đúng và khớp hợp đồng API; người dùng tự sửa `src/components/ui/Field.tsx` (không truyền prop `invalid` xuống thẻ HTML thuần, hết cảnh báo React ở `/settings`), AI đã đồng bộ vào mã nguồn. Theo xác nhận đó, phần Đợt 1 coi như đã được kiểm chứng (nhãn `IN PROGRESS` ở C1 giữ nguyên vì không sửa dòng cũ; trạng thái hiện hành của Đợt 1 là kết quả này).

**Đã có mã (Đợt 2):**

| Nhóm | Nội dung | File chính |
| :--- | :--- | :--- |
| Báo cáo `/reports` (cũng là trang chủ, `/` chuyển hướng) | KPI từ `/reports/summary` (doanh thu ròng, phiên, đợt order, tỷ lệ hủy/từ chối, lãng phí, thất thu, hoàn tiền, cần xử lý); biểu đồ Recharts từ `/reports/revenue` (từ/đến, nhóm DAY/WEEK/MONTH/SHIFT) + bảng theo phương thức thanh toán; top món (sắp xếp, top N); thời gian phục vụ trung bình/trung vị; xuất CSV (`revenue.csv`, `top-products.csv`, UTF-8 BOM) kèm Authorization; khoảng ngày kiểm tra phía client (≤ 366 ngày); thiếu `REPORT_VIEW` thì hiện hướng dẫn tự cấp ở mục Nhân sự thay cho 403 chung | `src/features/reports/*`, `src/components/ui/NeedPermission.tsx`, `src/app/(admin)/reports/page.tsx` |
| Phiên & Đơn hàng `/sessions` | Danh sách phân trang, lọc trạng thái (mặc định OPEN + BILLING) và "cần xử lý"; chi tiết: thông tin bàn, số thiết bị, đơn theo đợt, món + dòng thời gian, Bill hiện tại; force-close (`SESSION_FORCE_CLOSE`, lý do bắt buộc, gửi `version`); mở lại phiên (`PAYMENT_PROCESS` hoặc `SESSION_REOPEN`) | `src/features/sessions/*`, `src/features/billing/api.ts`, `src/app/(admin)/sessions/page.tsx` |
| Vận hành `/operations` | Tab Yêu cầu hủy món: duyệt (ghi chú tùy chọn) / từ chối (lý do bắt buộc), cần `ITEM_CANCEL_APPROVE`. Tab Hóa đơn cần xử lý: Bill `VOID_PENDING` (xem Bill, Void, rút Void, ghi nhận hoàn tiền kèm `remaining_refundable`, xác nhận hoàn tiền đang chờ) và đơn chờ Bill thay thế (tạo Bill thay thế); mọi nút theo permission hiệu lực | `src/features/operations/OperationsPage.tsx`, `src/features/billing/BillPanel.tsx`, `src/app/(admin)/operations/page.tsx` |
| Dùng chung | Types Đợt 2 khớp DTO backend; nhãn/tone trạng thái; dòng thời gian món; kiểm tra số tiền hoàn; `saveBlob`; STOMP làm mới thêm các khóa `sessions`, `session-order`, `bill`, `cancel-requests`, `billing-attention` | `src/lib/api/types.ts`, `src/features/orders/*`, `src/lib/api/files.ts`, `src/lib/realtime/stomp.ts`, `src/lib/access.ts` |
| Kiểm thử tự động | Thêm 14 test (tổng 46/10 file): khoảng ngày báo cáo, định dạng tỷ lệ/thời lượng/tiền rút gọn, dữ liệu biểu đồ, dòng thời gian món, kiểm tra số tiền hoàn | `src/features/reports/reportUtils.test.ts`, `src/features/orders/itemTimeline.test.ts`, `src/features/billing/billingUtils.test.ts` |

**Kết quả kiểm tra (AI chạy, 23/11/2026):**

| Kiểm tra | Kết quả |
| :--- | :--- |
| `npm run typecheck` | exit 0, 0 lỗi |
| `npm run lint` | exit 0, 0 lỗi |
| `npm test` | 46/46 PASS (10 file) |
| `npm run build` | PASS, 12 route |
| `next start` + `curl` `/reports`, `/sessions`, `/operations`, `/login` | HTTP 200; `/` chuyển hướng 307 |

**Chưa kiểm chứng (cần backend thật, AI chưa mở trình duyệt):** toàn bộ luồng gọi API của `/reports`, `/sessions`, `/operations`; CSV tải được và mở đúng tiếng Việt trong Excel; Void → hoàn tiền → Bill thay thế trọn vòng; force-close và mở lại phiên; duyệt/từ chối hủy món; hiển thị trên màn hình hẹp; chưa có test component.

### C3. Admin Dashboard (Đợt 1 + Đợt 2) - `COMPLETED` (23/11/2026)

**Căn cứ đánh dấu:** (1) mã đã viết và AI kiểm tra tĩnh: `typecheck`, `lint` 0 lỗi, `npm test` 46/46, `build` 12 route, `next start` + `curl` HTTP 200; (2) **người dùng kiểm thử trên trình duyệt với backend thật** và xác nhận: Đợt 1 nhóm A-E (đăng nhập + làm mới token BE-06, nhân sự + permission + xác thực lại mật khẩu, cấu hình, danh mục/món/option, sơ đồ bàn + QR PNG/PDF, phân quyền MANAGER + realtime `/topic/tables`) và Đợt 2 (phân quyền `REPORT_VIEW` cho ADMIN/MANAGER, báo cáo Recharts + xuất CSV, giám sát phiên + force-close/reopen, duyệt/từ chối hủy món, Void Bill, hoàn tiền, tạo Bill thay thế) hoạt động chính xác, không phát sinh lỗi. AI không tự quan sát được trình duyệt; kết quả thực tế này là báo cáo của người dùng.

**Các mục trước đó được coi là đã giải quyết nhờ lần kiểm thử này:** mục "Chưa kiểm chứng" của C1 và C2; AD-01 (field/đường dẫn khớp backend thật), AD-03 (đổi quyền của chính mình buộc đăng nhập lại), AD-06 và AD-10 (quy ước do người soạn đặt đã dùng thử, không có phản hồi sửa). **AD-02, AD-04, AD-08, AD-09 vẫn là giới hạn có chủ đích của backend/quy tắc nghiệp vụ** (ADMIN không có STOMP và không đọc Bill/đơn, không có API lịch sử món/danh sách thiết bị), không phải lỗi tồn đọng. AD-05 (CORS/WS origin `http://localhost:3001`) là cấu hình môi trường của người dùng, đã dùng được khi kiểm thử.

**Còn lại (ngoài phạm vi COMPLETED, không chặn):** chưa có test component (React Testing Library) và chưa đo trên điện thoại/màn hình hẹp; CI `admin-dashboard-ci` mới chạy trên GitHub sau khi người dùng đẩy mã; nếu muốn ADMIN xem Bill/đơn hoặc có realtime thì cần đổi backend (cần người dùng duyệt).

---

## D. Lỗi và vấn đề (Issues)

| ID | Mô tả | Giải quyết / hướng xử lý | Trạng thái |
| :--- | :--- | :--- | :--- |
| D1 - D4 | Hủy món PREPARING; mở lại phiên; đồng bộ trạng thái và quan hệ Order-Bill; EXPIRED | DEC-06 A, DEC-13 A, DEC-03 A, DEC-04 B, DEC-05 A; SRS §9, BR-P08 | Đã giải quyết |
| D5 | Chỉ tiêu NFR và ước lượng thời gian | NFR đã xác nhận làm mục tiêu ban đầu; ước lượng thời gian còn lại là P-6 | Một phần: P-6 còn Mở |
| D6 | Sai ngày trong tài liệu | Sửa thành 13/11/2026 | Đã giải quyết |
| D7 | Chưa có tên PROMPT 05 - 10 (PROMPT 03, PROMPT 04 đã có tên trong yêu cầu ngày 19-20/11/2026; yêu cầu GĐ2 ngày 20/11/2026 không ghi số PROMPT; yêu cầu GĐ4 ngày 21/11/2026 đặt tên PROMPT 07; yêu cầu GĐ5a ngày 21/11/2026 không ghi số PROMPT; PROMPT 05, 06, 08-10 vẫn chưa có tên) | Không tự đặt tên | OPEN - WAITING_FOR_INFO (PENDING) |
| D8 | Mục 15 SRS trùng file này | Đã thay bằng liên kết | Đã giải quyết |
| D9 | Tên Claude Doc SRS trong danh sách vẫn ghi v0.1 (nội dung bên trong đã cập nhật) | Chưa đổi được tên; không ảnh hưởng nội dung | Mở (nhỏ) |
| O1 - O5 | Refund khi Void; mặc định kỹ thuật; quyền ADMIN/MANAGER; ai tạo Bill mới; BR-O11 và BR-O12 | Người dùng xác nhận 13/11/2026; áp dụng vào SRS | Đã giải quyết |
| P1 - P5 | Staff mở lại phiên; rút Void; force-close khi đã thu một phần; mã định danh; Admin tự cấp permission | Người dùng xác nhận 13/11/2026; áp dụng vào SRS | Đã giải quyết |
| P-1 | Force-close khi chưa có tiền thu | Người dùng chọn (a) 19/11/2026: ghi nhận thất thu khi có món tính tiền; VOIDED khi không có; áp dụng vào SRS | Đã giải quyết |
| P-2 | Điều chỉnh sau WRITTEN_OFF | (a): trạng thái cuối giai đoạn 1 | Đã giải quyết |
| P-3 | Order LOCKED sau Void chưa có Bill thay thế | (a): giữ LOCKED, needs_attention, danh sách Cần xử lý | Đã giải quyết |
| P-4 | Ai được đổi role ADMIN | (a): chỉ ADMIN hiện hữu, xác thực lại, lý do, audit; luôn còn >= 1 ADMIN | Đã giải quyết |
| R1 | Lỗi logic Refund tại BR-P13 (TRS bị trừ hai lần) | Sửa: remaining_refundable = TPS - TRS - TRP; đồng bộ toàn SRS; 7 test case biên | Đã giải quyết |
| R2 | FR-PAY-06 thiếu điều kiện "không có Payment PENDING" | Đã bổ sung | Đã giải quyết |
| P-5 | service_fee_taxable chưa chốt nghiệp vụ | Chờ nhà hàng/kế toán; khóa phí > 0 khi chưa chốt. Schema: cột NULL + CHECK `ck_restaurant_settings_service_fee_taxable`. GĐ5a: Bill chụp `service_fee_taxable` từ cấu hình; VAT tính trên Net (+ ServiceFee nếu true) đúng CHECK | Mở (không chặn) |
| R3 | Nội dung bảng §14.3 do người dùng chỉnh tay (rev 25) | Không ghi đè; bổ sung §14.4 thay vì sửa bảng | Ghi nhận |
| P-6 | Ước lượng thời gian GĐ 0 - 8 | Chưa xác nhận | Mở (không chặn) |
| DB-01 | FR-AUTH-02 (refresh token xoay vòng, thu hồi) cần bảng lưu refresh token; ERD §11.5 không có | Người dùng duyệt 19/11/2026; bảng `refresh_token` ở V3 | Đã giải quyết |
| DB-02 | BR-O09 yêu cầu lịch sử mọi lần chuyển trạng thái món; ERD không có bảng này | Người dùng duyệt 19/11/2026; bảng `order_item_status_history` + trigger ở V3 | Đã giải quyết |
| DB-03 | BR-O03 "giới hạn cấu hình" số lượng mỗi dòng chưa có giá trị trong SRS §0.2 | Người dùng duyệt giữ `max_item_quantity` mặc định 99 | Đã giải quyết |
| DB-04 | `payment_status` của Bill VOID_PENDING/VOIDED | Người dùng duyệt: theo BR-P11 cho mọi trạng thái, hoàn tiền xong thì UNPAID kèm Bill VOIDED | Đã giải quyết |
| DB-05 - DB-12 | Giả định thiết kế đã ghi nhận, không chặn: giới hạn NNNN 9.999/ngày; V1 chỉ chèn 1 dòng `restaurant_settings` mặc định (`vat_rate` NULL); version V2 dành cho seed dev nên migration production bắt đầu từ V3; máy trạng thái ở cả service và trigger; khu vực bàn là cột văn bản; thông tin in phiếu (FR-PAY-12) bổ sung sau; timezone/làm tròn khóa bằng CHECK; QR dev dùng token cố định | Chi tiết ở `DATABASE_DESIGN.md` §10. GĐ5a: thông tin nhà hàng trên phiếu (DB-10) đọc từ cấu hình `app.receipt.*` (`RECEIPT_*`), không V4 | Ghi nhận |
| DB-13 | Flyway CLI chưa chạy được trong môi trường làm việc (Maven Central bị chặn) | 20/11/2026: Flyway thật trong ứng dụng chạy V1 → V2 → V3 và V1 → V3 PASS (`DevMigrationAndSchemaIT`, `ProductionMigrationIT`) trên máy người dùng | Đã giải quyết |
| DB-14 | Lịch sử món đọc người thực hiện từ cột trên `order_item`; service quên đặt thì lịch sử ghi lại người của lần trước | Giải quyết ở tầng domain: `OrderItem.changeStatus(target, StatusActor, ...)` là cách duy nhất đổi trạng thái, luôn ghi đủ 3 cột; `OrderItemTest` và `OrderItemStatusHistoryIT` PASS 20/11/2026. GĐ4 (21/11/2026): mọi service Order, listener SOLD_OUT và force-close đều dùng hàm này (`OrderBatchProcessingIT`, `KitchenFlowIT`... kiểm tra người thực hiện trong lịch sử; build thật 21/11/2026 PASS) | Đã giải quyết |
| BE-01 | Spring Boot 3.x đã hết hỗ trợ OSS (3.5 hết hạn 30/06/2026, 3.5.16 là bản vá OSS cuối); bản mới nhất 4.1.0 | Người dùng quyết định 20/11/2026: giữ Spring Boot 3.5.16, Kotlin 1.9.25, Java 21 để ổn định thư viện và tập trung nghiệp vụ. Lưu ý còn lại: không có bản vá bảo mật OSS mới cho dòng 3.5 | Đã giải quyết |
| BE-02 | Môi trường làm việc của AI bị chặn Maven Central, Gradle Plugin Portal, Docker Hub (proxy 403) nên không build, không chạy Testcontainers | Người dùng chạy `gradlew.bat build` trên máy thật: GĐ0 67/67, GĐ1 133/133, GĐ2 192/192, GĐ3 241/241 PASS. GĐ3: GitHub truy cập được -> biên dịch bằng thư viện thật (lấy từ bootJar người dùng gửi) và chạy được ứng dụng + PostgreSQL cục bộ để E2E. GĐ4 (21/11/2026): môi trường không còn bộ thư viện Spring/Gradle nào, không biên dịch và không chạy được cả mã lẫn test; chỉ rà soát thủ công. GĐ5a (21/11/2026): vẫn bị chặn Maven/Gradle; dùng trình biên dịch Kotlin 2.3 (K2, gói PyPI `kotlin-jupyter-kernel`) với stub cho Spring/JPA/Jackson để biên dịch phần mã mới (0 lỗi) và chạy unit `BillCalculatorTest`; PostgreSQL 16.15 cục bộ cho kiểm chứng SQL. Dự án dùng Kotlin 1.9.25 (K1) nên vẫn có thể khác biệt nhỏ. Build thật GĐ5a lần 2: 362/362 PASS. **GĐ5b: cùng cách kiểm chứng; đã tránh smart-cast chỉ có ở K2.** GĐ5b build thật 377/377 PASS. **GĐ6 (22/11/2026): cùng cách: SQL trên PostgreSQL 16 (32/32), unit thuần bằng kotlinc (45/45); build thật 476/476 PASS** | Đã giải quyết cho GĐ0-GĐ6. Áp dụng tiếp: AI viết + kiểm chứng một phần, người dùng build thật |
| BE-03 | Một số CHECK so sánh cột do ứng dụng đặt với cột do DB đặt `now()` (`table_session.closed_at >= opened_at`, `user_permission.revoked_at >= granted_at`); lệch giờ máy ứng dụng và DB có thể vi phạm | Cột thời điểm tạo đã lấy từ DB (`@Generated`); khi viết service dùng `now()` của DB cho các cột so sánh. GĐ3: `DbClock` (`SELECT now()` trong transaction hiện tại). GĐ4: mọi mốc thời gian của đợt/món/yêu cầu hủy và `last_activity_at` dùng `DbClock`. GĐ5a: `paid_at`, `voided_at`, `written_off_at`, `confirmed_at`, `billing_started_at`, mốc ServiceCall dùng `DbClock`. GĐ6: đợt do nhân viên đặt dùng `DbClock` cho `submitted_at`, `decided_at`, `confirmed_at` | Ghi nhận |
| BE-04 | `OrderItem.quantity` còn setter công khai; đổi số lượng phải tính lại `line_total` (CHECK) | GĐ4 (21/11/2026): `quantity` là `protected set`, thêm `changeQuantity(newQuantity)` (>= 1, chỉ khi PENDING/CONFIRMED, tính lại `lineTotal`), 2 test `OrderItemTest`; build thật PASS. GĐ6: API đổi số lượng của nhân viên (`PATCH /orders/items/{id}/quantity`) dùng hàm này | Đã giải quyết (đóng 21/11/2026) |
| BE-05 | Guest JWT mới kiểm tra chữ ký/hạn; chưa kiểm tra phiên còn OPEN/BILLING (FR-AUTH-04, BR-S03) | GĐ3: `AuthPrincipalResolver` gọi `GuestSessionGate` cho mọi Guest JWT (REST + STOMP CONNECT). Build thật 21/11/2026 PASS 241/241 | Đã giải quyết (đóng 21/11/2026) |
| BE-06 | Theo chính sách reuse đã duyệt, hai lần refresh song song cùng token làm thu hồi cả family (đăng xuất người dùng hợp lệ) | Client (Next.js, Flutter) phải tuần tự hóa việc refresh (một request refresh tại một thời điểm); ghi vào hợp đồng API GĐ1. Customer Web (22/11/2026): `refreshGuestToken()` dùng một promise dùng chung (`client.ts`) cho gia hạn chủ động và 401; **chưa kiểm chứng với backend thật** (nhắc lại ở CW-04) | Ghi nhận |
| BE-07 | `refresh_token.token_hash`, `qr_code.token_hash` là CHAR(64); tham số JDBC kiểu varchar có thể khiến PostgreSQL so sánh theo text và không dùng index unique | GĐ3: truy vấn QR dùng `token_hash = CAST(:hash AS bpchar)` -> `Index Scan using uq_qr_code_token_hash`, có test EXPLAIN. Build thật 21/11/2026 PASS | Đã giải quyết (đóng 21/11/2026) |
| BE-09 | Ba lỗi phát hiện khi tự kiểm chứng GĐ1 trước khi giao: KDoc chứa `/auth/*` mở comment lồng; 6 tên test chứa `;`; fixture username 2 ký tự vi phạm `ck_users_username_format` | Sửa cả ba; build thật 20/11/2026 PASS 133/133 | Đã giải quyết (đóng 20/11/2026) |
| BE-10 | Đổi/reset mật khẩu thu hồi refresh token nhưng access token đã cấp còn dùng được tới hết hạn (mặc định 15 phút) | Chấp nhận ở GĐ1. Người dùng xếp vào Giai đoạn 8: thêm `password_changed_at` vào `UserAuthSnapshot` và so với `iat` | Ghi nhận (GĐ8) |
| BE-11 | Chưa giới hạn số lần đăng nhập sai / xác thực lại sai (chống dò mật khẩu, NFR-04) | Làm ở GĐ8 cùng rate limit chung. Người dùng xếp vào Giai đoạn 8 | Ghi nhận (GĐ8) |
| BE-12 | Spring đọc và kiểm tra body request trước `@PreAuthorize`: người không có quyền gửi body sai định dạng nhận 400 thay vì 403 | Không lộ dữ liệu; nếu cần thêm luật theo URL trong `SecurityConfig`. Người dùng xếp vào Giai đoạn 8. GĐ2, GĐ4, GĐ5a: API cùng hành vi | Ghi nhận (GĐ8) |
| BE-13 | Đổi role không tự thu hồi các permission đã cấp; SRS chưa quy định | Người dùng quyết định 20/11/2026: giữ nguyên các permission đã cấp khi đổi role | Đã giải quyết |
| BE-08 | Thứ tự giai đoạn: yêu cầu PROMPT 03 đề xuất "Giai đoạn 1 = Auth & RBAC + Table & QR Session", còn SRS §13 đặt Table/QR/Session ở GĐ3 | Người dùng quyết định 20/11/2026: giữ đúng SRS §13 | Đã giải quyết |
| BE-14 | Yêu cầu GĐ2 dùng tên `is_active`, `price_delta`, `is_available`; schema V1 thực tế là `category.is_visible`, `option_item.extra_price`, `option_item.is_active` và đã có `product.image_public_id` | Người dùng xác nhận 20/11/2026: API dùng `visible`, `extraPrice`, `active` theo schema; public_id lưu vào `product.image_public_id` | Đã giải quyết |
| BE-15 | Yêu cầu GĐ2 ghi "STAFF/KITCHEN chỉ xem", còn SRS cho Bếp/Staff đổi món sang SOLD_OUT | Người dùng xác nhận 20/11/2026: STAFF, KITCHEN được chuyển AVAILABLE ↔ SOLD_OUT; CRUD, HIDDEN, ảnh, option chỉ ADMIN/MANAGER | Đã giải quyết |
| BE-16 | File zip GĐ1 người dùng gửi không có bản sửa `RequestContextHolder.resetRequestAttributes()` trong `AuditServiceIT.kt` | 20/11/2026: dùng nguyên văn bản `AuditServiceIT.kt` của người dùng | Đã giải quyết |
| BE-17 | Cloudinary gọi bằng Upload API REST tự ký (không thêm SDK); chưa gọi Cloudinary thật | Người dùng xác nhận 20/11/2026 giữ cách gọi REST có ký SHA-1; còn lại: thử upload thật khi ghép frontend | Ghi nhận (thử thật khi ghép frontend) |
| BE-18 | Menu công khai ẩn nhóm option không còn lựa chọn active | GĐ4 (21/11/2026): `OptionSelectionValidator` + `OrderPlacementService.prepareLines` áp dụng cùng quy tắc (nhóm ẩn thì bỏ qua khi kiểm tra BR-O02/O03), có test `OrderPlacementIT`/`OrderPoliciesTest`; build thật 21/11/2026 PASS. GĐ6: logic chuyển sang `OrderLinePreparer` dùng chung | Đã giải quyết (đóng 21/11/2026) |
| BE-19 | Lỗi phát hiện khi tự kiểm chứng GĐ2 (KDoc `/**`, tên test chứa `;`, ...) | Sửa hết; build thật PASS 192/192. Đề xuất thêm bước quét tên test/KDoc vào CI ở GĐ8. GĐ5a, GĐ6: đã quét tên test và comment lồng trong mọi file mới/sửa (0 vi phạm) | Đã giải quyết (đóng 20/11/2026) |
| BE-20 | qrToken cần dựng lại được để in PNG/PDF nhưng DB chỉ lưu hash | Làm theo E7 (HMAC dẫn xuất từ `QR_TOKEN_SECRET` + id); người dùng xác nhận 21/11/2026 giữ cách này, không V4 | Đã giải quyết (đóng 21/11/2026) |
| BE-21 | Rate limit theo IP dùng `remoteAddr` sau `ForwardedHeaderFilter`: nếu backend nhận trực tiếp từ Internet, client tự đặt `X-Forwarded-For` để né | Triển khai: reverse proxy phía trước phải ghi đè `X-Forwarded-For`. GĐ8: cân nhắc `forward-headers-strategy: native` + proxy tin cậy | Ghi nhận (GĐ8) |
| BE-22 | Force-close GĐ3 chưa ghi nhận thất thu (cần Order/Bill/Payment) | GĐ3 chặn bằng `UnsettledOrderForceCloseGuard`. GĐ4 (21/11/2026): đã xóa guard, thêm `OrderForceCloseHandler` (PENDING -> REJECTED, WRITTEN_OFF với thất thu BR-P02/BR-P18, VOIDED, audit), build thật PASS. GĐ5a (21/11/2026): thêm `BillingForceCloseValidator` (Bill VOID_PENDING -> 409 `BILL_VOID_PENDING`, Payment PENDING -> 409 `PENDING_PAYMENT_EXISTS`) và `BillingForceCloseListener` (Bill ACTIVE chưa thu đủ -> Bill + Order WRITTEN_OFF, thất thu = Total − net_collected, audit), `BillingForceCloseIT` (6) PASS trong build thật 362/362 | Đã giải quyết (đóng 21/11/2026) |
| BE-23 | Chặn gửi order khi thiết bị chưa xác minh PIN | GĐ4 (21/11/2026): `OrderPlacementService` từ chối `TABLE_PIN_REQUIRED` (403) khi `require_table_pin` và phiên có PIN mà thiết bị chưa có `pin_verified_at` (`OrderPlacementIT`); build thật 21/11/2026 PASS | Đã giải quyết (đóng 21/11/2026) |
| BE-24 | SRS §9.5 không có chuyển CLEANING -> OCCUPIED khi quét QR; GĐ3 từ chối join khi bàn chưa có phiên mà không AVAILABLE | Người dùng xác nhận 21/11/2026: giữ quy tắc bàn CLEANING từ chối join (409 `TABLE_NOT_READY`) | Đã giải quyết (đóng 21/11/2026) |
| BE-25 | OpenPDF 3.0.5 khai báo `brotli4j` là dependency bắt buộc (native, chỉ nạp khi dùng nén Brotli - không dùng) | Không ảnh hưởng chức năng (build thật PASS); theo dõi khi build Docker image | Ghi nhận |
| BE-26 | **Tên chế độ duyệt đợt khác giữa yêu cầu GĐ4 và schema:** yêu cầu dùng `FIRST_BATCH_ONLY` / `EVERY_BATCH` / `AUTO_CONFIRM`; CHECK `ck_restaurant_settings_confirmation_mode` (V1) chỉ cho `FIRST_BATCH_ONLY` / `ALL` / `NONE` | Giữ tên trong DB (không V4, không sửa V1-V3): `ALL` = EVERY_BATCH, `NONE` = AUTO_CONFIRM, ghi ánh xạ ở KDoc `OrderConfirmationPolicy` và README. Người dùng xác nhận 21/11/2026: giữ giá trị DB, ánh xạ trên API/tài liệu, không V4 | Đã giải quyết (đóng 21/11/2026) |
| BE-27 | **Cách xác định "từ đợt 2 trở đi" ở FIRST_BATCH_ONLY:** yêu cầu viết "đợt 1 PENDING, từ đợt 2 của cùng Order tự CONFIRMED"; SRS BR-S04 quy định theo phiên: sau khi nhân viên xác nhận đợt đầu thì phiên được xác minh (`table_session.verified_at`) và các đợt sau tự xác nhận | GĐ4 làm theo SRS: đợt tự CONFIRMED khi `verified_at` đã có (đặt ở lần xác nhận đầu tiên). Khác biệt: nếu đợt 1 bị từ chối hết thì đợt kế vẫn là PENDING (phiên chưa xác minh), còn theo chữ của yêu cầu thì đợt 2 sẽ tự CONFIRMED dù đợt 1 bị từ chối. Người dùng xác nhận 21/11/2026: giữ logic theo `verified_at` (SRS BR-S04) | Đã giải quyết (đóng 21/11/2026) |
| BE-28 | **Đánh số giai đoạn lệch SRS §13:** người dùng gọi giai đoạn kế tiếp là "Giai đoạn 5 - Billing & Payment", còn SRS §13 đặt Payment ở GĐ6 và GĐ5 là Notification (ServiceCall) + Staff App + Kitchen. Backend Kitchen đã làm ở GĐ4; ServiceCall (`service_call`, có từ V1) chưa làm nhưng REQUEST_PAYMENT gắn với Bill (DEC-08 B: tự RESOLVED khi nhân viên Tính tiền) | Người dùng chốt 21/11/2026: GĐ5 = Billing & Payment, gộp ServiceCall; tách GĐ5a (Tính tiền, giảm giá, thanh toán, đóng phiên, Staff mở lại phiên, force-close, phiếu nội bộ, ServiceCall) và GĐ5b (Void có hoàn tiền, rút Void, Bill thay thế). Số GĐ6-GĐ8 giữ nguyên tới khi người dùng đánh lại | Đã giải quyết (đóng 21/11/2026) |
| BE-29 | **"Cập nhật giảm giá" trên Bill đã tạo không sửa tại chỗ được:** BR-P06/BR-P07 + trigger `fn_bill_guard` (`BILL_SNAPSHOT_IMMUTABLE`) cấm sửa cột tiền của Bill; SRS chỉ cho nhập giảm giá khi tạo Bill | GĐ5a (người soạn đặt, đã báo người dùng trong phiên): giảm giá nhập khi tạo Bill (`discount` trong `POST /orders/{id}/bill`, cần `BILL_DISCOUNT`); `PUT /api/v1/bills/{billId}/discount` (`BILL_DISCOUNT`) = phát hành lại trong 1 transaction: Bill cũ VOIDED (`void_type = MANAGER_VOID`, lý do "Điều chỉnh giảm giá: ...") + Bill mới `replaces_bill_id`, mã mới; chỉ khi chưa có Payment PENDING/SUCCESS. Phương án khác: bỏ API phát hành lại, chỉ cho giảm giá lúc tạo Bill (muốn đổi thì Staff mở lại phiên rồi tính tiền lại). Người dùng xác nhận 21/11/2026: giữ cơ chế phát hành lại Bill | Đã giải quyết (đóng 21/11/2026) |
| BE-30 | Yêu cầu hủy món (`item_cancel_request`) còn PENDING khi nhân viên Tính tiền không bị chặn; Order LOCKED nên Manager không duyệt được (BR-O12) cho tới khi mở lại phiên; món vẫn tính tiền | SRS không quy định (O5 chỉ chặn đợt PENDING). GĐ5a giữ nguyên, ghi nhận để Staff App nhắc nhân viên xử lý yêu cầu hủy trước khi tính tiền | Ghi nhận |
| BE-31 | **Hai điểm ServiceCall khác chữ của yêu cầu:** (a) khách gửi lại khi đã có yêu cầu cùng loại đang mở → trả yêu cầu đó (200, `replayed: true`) thay vì 409 `SERVICE_CALL_ALREADY_OPEN` (index unique vẫn là hàng rào cuối); (b) MANAGER_SUPPORT chỉ đẩy `/topic/staff/orders`, không đẩy `/topic/session/{id}` vì kênh phiên có khách nghe | GĐ5a làm theo (a), (b); có test `ServiceCallIT`. Người dùng xác nhận 21/11/2026: đồng ý cả (a) và (b) | Đã giải quyết (đóng 21/11/2026) |
| BE-32 | **Phạm vi GĐ5b thêm hai mục ngoài 3 cụm người dùng nêu:** (a) Manager mở lại phiên sau Void (BR-P08 b, FR-PAY-06, `SESSION_REOPEN`) - một trong ba lối ra của Order chờ Bill thay thế theo BR-P17; (b) danh sách Cần xử lý `GET /api/v1/billing/attention` (FR-PAY-13) và dữ liệu phiếu hoàn tiền RF- (FR-PAY-12). Endpoint `POST /sessions/{id}/reopen` đổi phân quyền thành `PAYMENT_PROCESS` hoặc `SESSION_REOPEN` (service kiểm tra đúng quyền từng luồng) | GĐ5b đã làm cả (a), (b) kèm test (`ReplacementBillIT`, `VoidRefundIT`). Người dùng xác nhận 21/11/2026: giữ cả hai trong GĐ5b, quyền reopen `PAYMENT_PROCESS` hoặc `SESSION_REOPEN` | Đã giải quyết (đóng 21/11/2026) |
| BE-33 | Void khi phiên còn BILLING và Order đã PAID (món còn nấu): Order về LOCKED nên phiên không tự đóng khi món cuối SERVED; phiên chỉ đóng sau khi Bill thay thế được thu đủ và món xong (hoặc rút Void đưa Order về PAID). Đúng SRS §6.14 | GĐ5b có test `ReplacementBillIT` (phiên BILLING đóng sau khi thu Bill thay thế và phục vụ món cuối). Người dùng ghi nhận 21/11/2026. Staff App cần hiển thị lý do phiên chưa đóng | Ghi nhận |
| BE-34 | **"Ca" trong FR-RPT-01 chưa có định nghĩa:** schema không có bảng ca làm việc, SRS không quy định giờ ca | Người dùng xác nhận 22/11/2026: cấu hình `app.report.shifts` trong `application.yml` (hỗ trợ ca qua nửa đêm, gắn vào ngày bắt đầu ca) + `from`/`to` tùy chọn trên API, không V4. Đã làm: `ShiftCatalog`, `ReportRange`, `ReportWindows` (46 unit test, logic thuần chạy kotlinc 45/45) | Đã giải quyết (đóng 22/11/2026; build thật 476/476 PASS) |
| BE-35 | **Mốc thời gian tính doanh thu ròng:** Payment và Refund có thể rơi vào hai ngày khác nhau (Void sau khi phiên đã CLOSED) | Người dùng xác nhận 22/11/2026: theo dòng tiền thực - Payment SUCCESS theo `confirmed_at`, Refund SUCCESS trừ theo `confirmed_at` của Refund; thất thu theo `orders.written_off_at`, chỉ hiển thị riêng (BR-P15). Đã làm trong `ReportRepository` (SQL kiểm chứng PG16 PASS) | Đã giải quyết (đóng 22/11/2026; build thật 476/476 PASS) |
| BE-36 | **Phạm vi "món bán chạy":** tính trên món nào và theo mốc nào | Người dùng xác nhận 22/11/2026: món tính tiền (CONFIRMED/PREPARING/READY/SERVED) của Order `PAID`, mốc `orders.paid_at`, doanh số = `line_total` (trước giảm giá cấp Bill). Order WRITTEN_OFF/VOIDED không tính | Đã giải quyết (đóng 22/11/2026; build thật 476/476 PASS) |
| BE-37 | **Phạm vi FR-ORD-05 "thêm/sửa/hủy món thay khách"** | Người dùng xác nhận 22/11/2026: đợt do nhân viên tạo tự `CONFIRMED` (không rate limit, không PIN khách, không đặt `verified_at`); đổi số lượng món PENDING/CONFIRMED; nhân viên hủy trực tiếp PENDING/CONFIRMED kèm lý do; PREPARING/READY vẫn qua Manager duyệt (BR-O06). Đã làm: `StaffOrderService`, `OrderItemService.staffChangeQuantity/staffCancel`, `StaffOrderIT` | Đã giải quyết (đóng 22/11/2026; build thật 476/476 PASS) |
| BE-38 | **FR-RPT-03 xuất CSV/Excel (ưu tiên C):** stack đã chốt không có thư viện Excel | Người dùng xác nhận 22/11/2026: CSV UTF-8 có BOM, không thêm Apache POI. Đã làm: `CsvWriter`, `ReportExportService`; xlsx để sau nếu cần (phải đổi stack, cần duyệt) | Đã giải quyết (đóng 22/11/2026; build thật 476/476 PASS) |
| BE-39 | **Nhân viên chưa tạo được yêu cầu hủy món hộ khách cho món PREPARING/READY:** `POST /orders/items/{id}/cancel` của nhân viên chỉ cho PENDING/CONFIRMED (BE-37); luồng `ItemCancelRequest` hiện chỉ dành cho khách | Ghi nhận ở GĐ6, ngoài phạm vi BE-37; người dùng đồng ý ghi nhận 22/11/2026. Muốn làm: thêm API nhân viên tạo `ItemCancelRequest` hộ khách (cần người dùng yêu cầu) | Ghi nhận (ngoài phạm vi) |
| BE-40 | **Truy vấn báo cáo chưa có index riêng cho `orders.paid_at` và `order_item.served_at`:** top-products (lọc theo `paid_at`) và service-time (lọc theo `served_at`) dựa vào quét theo khoảng; không thêm V4 ở GĐ6. Các giả định test (Jackson xuất null, backdate bằng `session_replication_role = replica`, tên mã 403...) đã được build thật xác nhận | Người dùng đồng ý ghi nhận 22/11/2026: giữ schema V1-V3; cân nhắc index ở migration V4 trong GĐ8 nếu báo cáo chậm khi dữ liệu lớn | Ghi nhận (GĐ8) |
| CW-01 | **Tên field JSON của menu, đơn, bill, join/verify-pin/refresh và sự kiện STOMP không được ghi đầy đủ trong `README.md`/archive** nên `src/lib/api/types.ts` dùng normalizer chấp nhận một số tên thay thế. Đã đối chiếu bằng chạy thật (22/11/2026): **join** (`data.accessToken`, `data.session.{sessionId,status,canOrder,pinRequired,pinVerified,table.{id,code,displayName,area}}`, `expiresAt`, `newSession`) - đã sửa mapping (CW-06); **menu** (khớp README: `selectionType`, `extraPrice`, `active`, `available`) - hiển thị đúng; **đơn của phiên** (`GET /guest/orders`) - hiển thị đúng món, option, ghi chú, trạng thái, tổng; **bill** (`subtotalAmount`, `discountAmount`, `vatAmount`, `totalAmount`) - đã sửa `subtotalAmount` | Còn chưa đối chiếu bằng phản hồi thật: `verify-pin`, `POST /guest/session/token` (refresh), `POST /guest/service-calls` (chỉ biết gọi thành công), `POST /guest/orders` (chỉ biết thành công), payload sự kiện STOMP (UI đã cập nhật đúng nên `type`/`change` hiện khớp ở mức quan sát), `cancel-requests`. Vẫn nên thu hẹp normalizer về đúng hợp đồng khi có OpenAPI đầy đủ | Một phần (còn Mở cho các endpoint chưa kiểm) |
| CW-02 | **Khác biệt đường dẫn giữa yêu cầu của người dùng và README backend:** đặt món người dùng ghi `POST /guest/orders/batches`, README ghi `POST /guest/orders`; yêu cầu hủy món người dùng ghi `/cancel-request`, README ghi `/cancel-requests` | Customer Web làm theo README. Đặt món `POST /guest/orders` đã chạy thật (đợt được tạo). Yêu cầu hủy `.../cancel-requests` theo README (README ghi 201), **chưa có báo cáo kiểm chứng gửi yêu cầu hủy thật** | Một phần (đặt món đã giải quyết; `cancel-requests` chờ kiểm) |
| CW-03 | Customer Web giả định `GET /guest/orders` trả đơn của phiên theo đợt và `GET /guest/bill` trả 404 khi chưa có bill | Đã kiểm bằng chạy thật: `GET /guest/orders` trả đủ dữ liệu cho màn Đơn; `GET /guest/bill` trả **404 khi chưa có Bill** (màn "Chưa có hóa đơn tạm tính") và trả dữ liệu khi MANAGER đã tạo Bill | Đã giải quyết (22/11/2026) |
| CW-04 | Customer Web chưa kiểm chứng với backend thật các nhánh: gia hạn JWT (`POST /guest/session/token`, BE-06), re-join khi JWT hết hạn hẳn, PIN bàn, `401 SESSION_CLOSED`, `429` + `Retry-After`, reconnect STOMP sau mất mạng; chưa có test tự động | Đã kiểm: kết nối STOMP (WebSocket thuần `ws://.../ws/websocket`) + cập nhật realtime theo `ORDER_CHANGED`/`SESSION_CHANGED`/`BILL_CHANGED` (người dùng báo). Còn lại: các nhánh ở mục C0 "Chưa kiểm chứng"; bổ sung test tự động và CI cho `customer-web` | Mở (một phần đã kiểm) |
| CW-05 | Không clone/đẩy được repository từ môi trường làm việc (chưa liên kết tài khoản GitHub); `customer-web/` giao dưới dạng file zip, chưa có commit từ AI | Người dùng giải nén vào gốc repository và commit theo tính năng. Ghi chú: file này tham chiếu `docs/PROGRESS_ARCHIVE.md`, còn trong Project tài liệu có đường dẫn `claude/PROGRESS_ARCHIVE.md` (khác nơi lưu, không ảnh hưởng nội dung) | Ghi nhận |
| CW-06 | **Lỗi phát hiện khi chạy Customer Web với backend thật (22/11/2026), đã sửa:** (a) cờ `hydrated` tự quản không bao giờ `true` → trang `/menu` trắng (nay dùng `persist.hasHydrated` + `useSyncExternalStore`); (b) phản hồi `join` lồng `session{}` nhưng mapper đọc ở cấp ngoài → `sessionId`/tên bàn rỗng, realtime không khởi động (nay đọc `data.session`); (c) payload đặt món gửi `optionIds` nhưng backend yêu cầu `optionItemIds` → 422 `INVALID_OPTION_SELECTION` (nay `optionItemIds`); (d) hóa đơn đọc `subtotal` nhưng backend trả `subtotalAmount` → "Tạm tính 0đ" (nay đọc `subtotalAmount`); (e) tên bàn hiển thị "Bàn Bàn 1" vì `displayName` đã chứa chữ "Bàn" (nay hiển thị nguyên `displayName`); thêm bảo vệ: phiên lưu cũ thiếu `sessionId` → màn "Cần vào lại bàn". Nguyên nhân gốc: các lỗi (b), (c), (d) do giả định tên field chưa kiểm chứng (CW-01), (a) do thiếu kiểm thử trên trình duyệt (build tĩnh không phát hiện) | Đã sửa từng lỗi và người dùng xác nhận chạy được các luồng chính. Bài học: bổ sung test tự động cho mapper bằng JSON mẫu thật của backend | Đã giải quyết |
| CW-07 | **Lỗi môi trường cục bộ gặp khi chạy thử (không do mã), ghi nhận để lần sau không lặp lại:** (a) `./gradlew bootRun` không đặt profile/biến môi trường, kết nối nhầm PostgreSQL cài sẵn trên máy (cổng 5432) → `role "qr_order" does not exist`; dùng `docker compose up -d --build` (backend `localhost:8081`, Postgres `localhost:5433`, database `qr_order_db`) thay cho `bootRun`; (b) `.env` thiếu `CORS_ALLOWED_ORIGINS` và `WS_ALLOWED_ORIGINS` → backend chặn origin `http://localhost:3000` (CORS preflight không có `Access-Control-Allow-Origin`), web báo "Không thể kết nối tới máy chủ"; (c) `customer-web/.env.local` phải trỏ đúng cổng (`NEXT_PUBLIC_API_URL=http://localhost:8081`, `NEXT_PUBLIC_WS_URL=ws://localhost:8081/ws/websocket`) và phải chạy lại `npm run dev` sau khi đổi; (d) cảnh báo trình duyệt `unload is not allowed` do SockJS (nay chỉ nạp SockJS khi dùng URL `http(s)://`). Gợi ý cải thiện tài liệu: README backend nên ghi rõ bước thêm `CORS_ALLOWED_ORIGINS`/`WS_ALLOWED_ORIGINS` vào `.env` và cổng 8081 khi chạy docker compose | Đã giải quyết; chưa cập nhật README backend (cần người dùng đồng ý sửa tài liệu) | Đã giải quyết (tài liệu còn việc nhỏ) |
| AD-01 | **Tên field/đường dẫn của Admin Dashboard lấy từ mã nguồn backend** (clone repo công khai) chứ không từ backend đang chạy hay OpenAPI; bài học CW-06 | Đối chiếu bằng cách đọc DTO/controller; chưa có phản hồi thật nào được kiểm. Khi chạy với backend thật, lỗi 400/422 hoặc ô trống là dấu hiệu lệch field | Mở (chưa kiểm với backend thật) |
| AD-02 | **ADMIN không subscribe được `/topic/tables`, `/topic/staff/orders`** (backend chỉ cho STAFF/MANAGER) | MANAGER dùng STOMP; ADMIN làm mới sơ đồ bàn mỗi 30 giây (và khi mất kết nối). Muốn realtime cho ADMIN cần đổi backend (cần người dùng duyệt) | Ghi nhận |
| AD-03 | **Backend thu hồi refresh token khi đổi role, permission, trạng thái hoặc mật khẩu**; nếu người dùng tự đổi cho chính mình thì phiên hiện tại mất hiệu lực | Giao diện đăng xuất cục bộ kèm thông báo lý do thay vì để lỗi 401 khó hiểu; chưa thử với backend thật | Ghi nhận (chưa kiểm) |
| AD-04 | Nút xác nhận dọn bàn chỉ cho MANAGER (backend: STAFF, MANAGER; ADMIN không kế thừa, O3) | ADMIN chỉ xem và quản lý bàn/QR | Ghi nhận |
| AD-05 | Origin của Admin (`http://localhost:3001`) phải có trong `CORS_ALLOWED_ORIGINS` và `WS_ALLOWED_ORIGINS` của backend (CW-07) | Đã ghi trong `admin-dashboard/README.md`; người dùng cập nhật `.env` backend | Mở (việc của người dùng) |
| AD-06 | Phạm vi và quy ước người soạn đặt, cần người dùng xác nhận khi dùng thử: sắp xếp danh mục gán lại thứ tự 1..n qua `PUT /categories/display-order` (tải tối đa 100 danh mục); đổi trạng thái món có ô lý do tùy chọn; kiểm tra BR-O03 phía client chỉ là hỗ trợ, backend vẫn quyết định | Chưa có phản hồi của người dùng | Mở |
| AD-07 | Yêu cầu của người dùng ghi "từ chối" (reject) hủy món, nhưng **backend dùng `POST /orders/cancel-requests/{id}/deny`** (`reject` là của đợt order/món bếp) | Giao diện dùng `deny`, nhãn "Từ chối"; theo hợp đồng backend | Ghi nhận |
| AD-08 | **ADMIN không đọc được chi tiết đơn, Bill, danh sách Cần xử lý** (backend `FLOOR` = MANAGER/STAFF) và không kế thừa quyền MANAGER (BR-A06/O3); danh sách phiên cần MANAGER/STAFF hoặc `REPORT_VIEW` | Giao diện hiện thông báo thiếu quyền theo từng khối thay vì 403; ADMIN xem được báo cáo và danh sách phiên sau khi tự cấp `REPORT_VIEW` (phải đăng nhập lại, AD-03). Muốn ADMIN xem Bill/đơn cần đổi backend (cần người dùng duyệt) | Ghi nhận |
| AD-09 | Backend **chưa có API lịch sử trạng thái món** và `StaffSessionDto` chỉ có `deviceCount` (không có danh sách thiết bị) | Dòng thời gian món dựng từ các mốc thời gian trên món (tạo, xác nhận, chế biến, sẵn sàng, phục vụ, hủy); chi tiết phiên ghi rõ giới hạn. Muốn lịch sử đầy đủ/thiết bị cần thêm endpoint backend | Ghi nhận |
| AD-10 | Quy ước người soạn đặt, cần người dùng xác nhận khi dùng thử: `requestId` hoàn tiền là UUID sinh một lần mỗi lần mở hộp thoại (thử lại dùng cùng giá trị, idempotent); Bill thay thế tạo không kèm giảm giá (cấp lại ở màn thu ngân); đăng nhập xong vào `/reports` thay cho `/tables`; xác nhận hoàn tiền PENDING có thêm nút Thất bại kèm lý do | Chưa có phản hồi của người dùng | Mở |

---

## E. Quyết định kỹ thuật và nghiệp vụ

### E1. Đã chốt (người dùng cung cấp hoặc xác nhận)

Từ yêu cầu ban đầu: stack công nghệ, 12 module, actors (Customer, Staff, Kitchen Staff, Manager, Admin), kiến trúc phân lớp, không hardcode, 4 trạng thái UI, quy trình cập nhật file này.

| Mã | Quyết định |
| :--- | :--- |
| DEC-01 A | Một nhà hàng, không branch_id; cấu hình trong restaurant_settings |
| DEC-02 A | Session 1-1 Order 1-N OrderBatch 1-N OrderItem |
| DEC-03 A | Order 1-N Bill, tối đa một Bill hiện hành |
| DEC-04 B | Bàn 4 trạng thái (AVAILABLE, OCCUPIED, PAYMENT_PENDING, CLEANING), ngừng dùng bằng is_active |
| DEC-05 A | Phiên chỉ EXPIRED khi không còn đơn chưa thanh toán, ngược lại needs_attention |
| DEC-06 A | Bếp từ chối món PREPARING; khách hủy sau khi nấu cần Manager duyệt |
| DEC-07 A | order_confirmation_mode (mặc định FIRST_BATCH_ONLY), PIN bàn tùy chọn |
| DEC-08 B | Khách chỉ tạo ServiceCall REQUEST_PAYMENT; nhân viên Tính tiền mới khóa order |
| DEC-09 A | Không quản lý tồn kho, chỉ SOLD_OUT thủ công |
| DEC-10 A | VAT toàn cục, giá menu đã gồm VAT, mức VAT chưa xác định; không cộng VAT thêm |
| DEC-11 C | Thanh toán thủ công (CASH, BANK_TRANSFER, CARD_POS, OTHER), chừa provider; hóa đơn điện tử ngoài phạm vi; vẫn có phiếu nội bộ |
| DEC-12 B | Option lưu bảng order_item_option |
| DEC-13 A | Role enum (ADMIN, MANAGER, STAFF, KITCHEN) + user_permission |
| DEC-14 | Một nhà hàng; khách không đăng nhập; gọi món trước thanh toán sau; không đặt bàn, gộp/tách bàn, gộp/tách hóa đơn; tiền BIGINT VND |
| DEC-15 | Simple Broker một instance; Flyway; giữ chỉ tiêu NFR; xóa mục 15 trùng trong SRS |
| A1, A2 | Phí phục vụ 0% giai đoạn 1, service_fee_taxable chưa chốt; chặn tạo Bill khi chưa có VAT, dev có seed |
| B | Void Bill sau CLOSED do Manager (chi tiết hóa bởi O1) |
| C | Idle timeout 3 giờ; Guest JWT 15 phút; claim TTL 60 giây; tối đa 3 đợt PENDING; rate limit join 10/phút/IP, order 5/phút/phiên |
| D | Modular monolith, in-process Domain Events, idempotency, claim OrderBatch, qrToken lưu hash xoay được, Kitchen dùng Staff App, OpenAPI, Testcontainers; không microservices |
| E, F | D7 nhãn OPEN - WAITING_FOR_INFO (PENDING); PostgreSQL 16 `postgres:16-alpine`; Flyway; không ddl-auto ở production |
| O1 | Hoàn tiền bằng RefundTransaction: chỉ Manager phê duyệt và ghi; SUCCESS chỉ khi tiền thực tế đã hoàn; chỉ hoàn số đã thu; Void không đồng nghĩa Refund; phải hoàn tất Refund trước khi hoàn tất Void và tạo Bill thay thế; Bill cũ VOIDED giữ lịch sử; không tự chuyển tiền sang Bill mới; Payment và Refund có lịch sử riêng |
| O2 | HALF_UP; Asia/Ho_Chi_Minh; mã phiếu cấp riêng cho mỗi giao dịch thanh toán SUCCESS; mã Bill và mã phiếu là hai định danh |
| O3 | ADMIN không kế thừa quyền MANAGER; nghiệp vụ tài chính chỉ qua user_permission |
| O4 | Manager Void và tạo Bill thay thế; Staff chỉ gửi yêu cầu hỗ trợ |
| O5 | Không tạo Bill khi còn OrderBatch PENDING; Order LOCKED không trực tiếp hủy/từ chối món |
| P1 | Staff (PAYMENT_PROCESS) mở lại phiên và tạo Bill mới khi Bill chưa có Payment SUCCESS; O4 chỉ áp dụng cho luồng Manager Void |
| P2 | Rút Void khi không có Refund PENDING hoặc SUCCESS; Refund FAILED không tính là đã hoàn |
| P3 | Force-close khi đã thu một phần: giữ Bill và Payment SUCCESS, không Refund, không VOIDED, ghi nhận thất thu, lý do bắt buộc, audit |
| P4 | Bill `BILL-YYYYMMDD-NNNN`, phiếu thanh toán `YYYYMMDD-NNNN`, phiếu hoàn tiền `RF-YYYYMMDD-NNNN`; dãy riêng, đánh lại hằng ngày theo Asia/Ho_Chi_Minh; chỉ cấp phiếu khi SUCCESS |
| P5 | ADMIN tự cấp permission có kiểm soát (xác thực lại, lý do, audit); không đổi role ADMIN bằng cơ chế permission |
| P-1 | Force-close mà còn món tính tiền chưa thu đủ: Order WRITTEN_OFF, Bill (nếu có) WRITTEN_OFF, Session FORCE_CLOSED, ghi nhận thất thu, không Refund, không tính doanh thu; không có món tính tiền thì VOIDED; lý do bắt buộc, audit |
| P-2 | WRITTEN_OFF là trạng thái cuối: không sửa Bill, không thu thêm, không Refund, không chuyển trạng thái |
| P-3 | Order LOCKED sau Void chưa có Bill thay thế: giữ LOCKED, needs_attention, không tự OPEN hay đóng phiên, vào danh sách Cần xử lý và báo cáo |
| P-4 | Chỉ ADMIN hiện hữu đổi role ADMIN: xác thực lại, lý do, audit đầy đủ; không qua user_permission; STAFF/MANAGER không tự cấp; luôn còn ít nhất một ADMIN; không super-admin |
| DB-01..DB-04 (19/11/2026) | Thêm `refresh_token` và `order_item_status_history` (+ trigger tự ghi) ở V3; giữ `max_item_quantity = 99`; `payment_status` theo BR-P11 cho mọi trạng thái Bill |
| PROMPT 02 (yêu cầu) | Schema theo đúng tên bảng §11.5; tiền BIGINT, thời gian TIMESTAMPTZ; version cho 8 bảng có tranh chấp; partial unique index bằng SQL; V1 không có dữ liệu mẫu VAT hay tài khoản mặc định; seed dev tách riêng V2 |
| PROMPT 03 (yêu cầu, 19-20/11/2026) | Spring Boot 3.x, Gradle Kotlin DSL, `flyway-database-postgresql`; package `common, auth, table, menu, order, billing, notification, report`; dev chạy `db/migration` + `db/seed-dev`, prod chỉ `db/migration` với `ddl-auto: validate`; giữ nguyên V1-V3, migration mới từ V4; rotation 3 bước trong 1 `@Transactional`, 0 dòng = reuse, thu hồi cả family; đổi trạng thái món phải ghi đủ 3 cột người thao tác; Testcontainers `postgres:16-alpine`; triển khai theo SRS §13 |
| PROMPT 04 (20/11/2026) | Chính sách mật khẩu GĐ1: tối thiểu 8 ký tự, ít nhất 1 chữ hoa, 1 chữ thường, 1 chữ số. ADMIN đầu tiên (tạo bằng `ApplicationRunner` từ biến môi trường khi `users` trống) không bắt buộc đổi mật khẩu lần đầu; giữ nguyên schema V1-V3, không V4. Phạm vi GĐ1: AuditService; login/refresh/logout/me; User Management FR-USER-01..04; Permission FR-USER-03; Settings FR-CFG-01; test Testcontainers COMMIT thật gồm SRS §12.4 #1-#7; giữ GĐ1 `IN PROGRESS` chờ build thật |
| Nghiệm thu PROMPT 04 (20/11/2026) | (1) Mọi lần đổi role bắt buộc xác thực lại mật khẩu + lý do; tạo user role ADMIN được coi là cấp role ADMIN. (2) BE-13: giữ nguyên permission khi đổi role. (3) Xác thực lại sai trả HTTP 403 `REAUTHENTICATION_FAILED`. (4) BE-10, BE-11, BE-12 xử lý ở Giai đoạn 8 |
| BE-01, BE-08, khởi tạo ADMIN (20/11/2026) | Giữ Spring Boot 3.5.16 / Kotlin 1.9.25 / Java 21; giữ thứ tự SRS §13; ADMIN đầu tiên tạo bằng `ApplicationRunner` đọc `INITIAL_ADMIN_USERNAME`, `INITIAL_ADMIN_PASSWORD`, `INITIAL_ADMIN_FULL_NAME`, chỉ chạy khi bảng `users` chưa có bản ghi nào, không hardcode mật khẩu |
| Giai đoạn 2 (yêu cầu 20/11/2026) | (1) BR-O13: khi món sang `SOLD_OUT`, `ProductService` phát `ProductSoldOutEvent(productId, changedByUserId)` sau khi lưu DB; module `order` (GĐ4) lắng nghe để từ chối `order_item` PENDING, không sửa lại `menu`. (2) Cloudinary: upload multipart `POST /api/v1/products/{id}/image`, chỉ JPEG/PNG/WebP, tối đa 5MB; không V4; xóa ảnh cũ best-effort; interface `ImageStorageService` để mock. (3) `/topic/menu` phát sau commit (`@TransactionalEventListener(AFTER_COMMIT)`). Phân quyền ADMIN/MANAGER quản lý, STAFF/KITCHEN chỉ xem (ngoại lệ SOLD_OUT theo SRS - BE-15) |
| Nghiệm thu Giai đoạn 2 (20/11/2026) | (1) BE-14: tên trường theo schema, `image_public_id`. (2) BE-15: STAFF, KITCHEN đổi AVAILABLE ↔ SOLD_OUT; còn lại ADMIN/MANAGER. (3) BE-17: giữ Cloudinary REST có ký SHA-1 qua `ImageStorageService` |
| Giai đoạn 3 (yêu cầu 20/11/2026) | (1) ZXing + OpenPDF, API thông tin QR trả URL đầy đủ (`app.qr.base-url`). (2) Rate limit join 10 lượt/phút/IP trong bộ nhớ qua `JoinRateLimiter`, vượt -> 429 `RATE_LIMIT_EXCEEDED`. (3) Scheduler mỗi 1 phút, DEC-05 A. (4) Force-close hoàn chỉnh + điểm mở rộng `SessionForceCloseValidator`, `SessionForceCloseListener` cho GĐ4-GĐ6 (BR-P15, BR-P18). Không V4 |
| Nghiệm thu Giai đoạn 3 (21/11/2026) | (1) BE-20: giữ `qrToken = HMAC-SHA256(QR_TOKEN_SECRET, "qr-token:v1:" + qr_code.id)`; DB chỉ lưu SHA-256, không V4. (2) BE-24: bàn `CLEANING` từ chối khách quét QR (409 `TABLE_NOT_READY`) đến khi nhân viên xác nhận dọn xong. GĐ3 backend `COMPLETED` sau build thật 241/241 PASS |
| Giai đoạn 4 (yêu cầu 21/11/2026, "PROMPT 07") | (1) Chế độ duyệt đợt theo `restaurant_settings.order_confirmation_mode` (DEC-07 A): `FIRST_BATCH_ONLY` mặc định (đợt 1 PENDING, từ đợt 2 tự CONFIRMED), `EVERY_BATCH` (mọi đợt PENDING), `AUTO_CONFIRM` (mọi đợt CONFIRMED). (2) Đặt món (BE-04, BE-18, BE-23, DEC C): phiên OPEN, PIN qua `pin_verified_at` khi `require_table_pin`, rate limit 5/phút/phiên qua `JoinRateLimiter` key `order:{sessionId}` -> 429 `RATE_LIMIT_EXCEEDED`, món AVAILABLE, option theo BR-O02/O03 có ẩn nhóm rỗng như `PublicMenuService`, snapshot tên/giá/phụ thu và `line_total` chính xác, idempotency `clientRequestId`, cập nhật `last_activity_at`. (3) Xử lý/bếp/hủy (DEC-06 A, DB-14): claim đợt TTL 60 giây, xác nhận đợt/món, từ chối món kèm reasonCode, KDS, CONFIRMED→PREPARING→READY→SERVED, bếp từ chối PREPARING (wasted), khách hủy PENDING/CONFIRMED khi Order OPEN, món PREPARING khách tạo `ItemCancelRequest` và Manager có `ITEM_CANCEL_APPROVE` duyệt/từ chối; mọi đổi trạng thái món qua `OrderItem.changeStatus(target, StatusActor, ...)`. (4) Listener đồng bộ `ProductSoldOutEvent` tự REJECT (OUT_OF_STOCK, SYSTEM) món PENDING/CONFIRMED của Order OPEN, bỏ qua Order LOCKED (BR-O13); adapter force-close: PENDING -> REJECTED (SESSION_FORCE_CLOSED), Order WRITTEN_OFF (thất thu BR-P02/P18, giảm giá 0 khi chưa có Bill) hoặc VOIDED; kiểm tra Bill/Payment để GĐ5-GĐ6 (BE-22). (5) WebSocket sau commit tới `/topic/session/{sessionId}`, `/topic/kitchen/orders`, `/topic/staff/orders`. (6) Test Unit + Integration (Testcontainers, COMMIT thật), không V4 nếu không cần; cập nhật `README.md`; tách B1-B12 sang `docs/PROGRESS_ARCHIVE.md`, file này chỉ còn A, C, D, E1, F, G; **giữ GĐ4 `IN PROGRESS` đến khi người dùng chạy `.\gradlew.bat build`** |
| Quyết định kỹ thuật GĐ4 do người soạn đặt (chi tiết E8 trong archive) | (a) Không V4: claim lưu bằng cột `claimed_by`/`claimed_at` của `order_batch`, trạng thái đợt vẫn `PENDING` (DB không có CLAIMED). (b) Thứ tự khóa: dòng bàn → phiên → đợt/món (`SessionOrderLocker`), thống nhất với GĐ3 để không deadlock. (c) Claim bằng UPDATE có điều kiện (TTL tính theo `now()` DB); Manager giành quyền được. (d) Thất thu force-close = tổng món tính tiền (CONFIRMED/PREPARING/READY/SERVED) + phí phục vụ HALF_UP, không cộng VAT (giá đã gồm VAT, DEC-10 A); `VOIDED` khi không có món tính tiền có `line_total > 0`. (e) `/topic/staff/ready` thêm cho món READY/SERVED (không thuộc 3 kênh yêu cầu, có thể bỏ). (f) Nhân viên đặt món hộ (FR-ORD-05) hoãn. (g) Rate limit đếm mọi lần gọi đặt món, kể cả lần lỗi (giống join) |
| Nghiệm thu Giai đoạn 4 (21/11/2026) | (1) BE-26: giữ giá trị enum DB `FIRST_BATCH_ONLY`, `ALL`, `NONE`, ánh xạ trên API/tài liệu, giữ schema V1-V3. (2) BE-27: `FIRST_BATCH_ONLY` dựa trên `table_session.verified_at` theo SRS BR-S04 (đợt 1 bị từ chối hết thì đợt kế vẫn `PENDING`). (3) Giữ kênh `/topic/staff/ready` tách khỏi `/topic/staff/orders`. (4) FR-ORD-05 (nhân viên đặt món hộ) và kiểm tra Bill/Payment khi force-close hoàn thiện ở GĐ5-GĐ6. GĐ4 backend `COMPLETED` sau build thật 313/313 PASS |
| Giai đoạn 5 (yêu cầu 21/11/2026, chốt BE-28) | (1) Gộp ServiceCall vào GĐ5 để REQUEST_PAYMENT tự đóng khi Tính tiền (DEC-08 B); tách GĐ5a (phiên này: Tính tiền, Giảm giá, Thanh toán, Đóng phiên, Staff mở lại phiên P1, hoàn thiện force-close BE-22, dữ liệu in phiếu FR-PAY-12, ServiceCall) và GĐ5b (Void có hoàn tiền VOID_PENDING/VOIDED, rút Void P2, Bill thay thế O4/P-3). (2) Giảm giá BR-P07: cả PERCENT và FIXED_AMOUNT, tính trên tổng món tính tiền (CONFIRMED, PREPARING, READY, SERVED) trước phí phục vụ, HALF_UP (BR-P02), đúng CHECK tiền của `bill`. (3) Thanh toán DEC-11 C: CASH, CARD_POS, BANK_TRANSFER, OTHER; tạo PENDING (chờ quẹt thẻ/đối soát) hoặc SUCCESS, xác nhận PENDING -> SUCCESS/FAILED, `provider_txn_id` tùy chọn; mã phiếu `YYYYMMDD-NNNN` chỉ khi SUCCESS (BR-P12). (4) Phiên tự CLOSED khi Bill PAID và không còn món CONFIRMED/PREPARING/READY; bàn CLEANING (AVAILABLE nếu `cleaning_auto_release`); Bill PAID mà còn món chưa xong thì giữ BILLING tới món cuối SERVED (hoặc bị từ chối/hủy). Kèm: không V4; quy tắc KDoc (không `/*`, `/**` bên trong) và tên `@Test` (không `; . / [ ] < > :`); test Unit + Integration COMMIT thật (thu đồng thời, chia tiền, tự đóng phiên, mở lại phiên P1, force-close WRITTEN_OFF SRS §12.2); cập nhật README, `docs/PROGRESS_ARCHIVE.md`, file này; **giữ GĐ5a `IN PROGRESS` chờ `.\gradlew.bat build`** |
| Quyết định kỹ thuật GĐ5a do người soạn đặt (chi tiết E9 trong archive; người dùng xác nhận BE-29, BE-31 ngày 21/11/2026) | (a) Đổi giảm giá = phát hành lại Bill (BE-29). (b) Khóa bàn → phiên cho mọi thao tác ghi của billing/ServiceCall; idempotency `requestId` kiểm tra trước và sau khóa; trigger khóa dòng Bill là hàng rào cuối. (c) Bill Total 0 → PAID ngay; Order OPEN → LOCKED → PAID (trigger không cho nhảy). (d) Điểm mở rộng mới `OrderItemProgressListener` (order định nghĩa, billing cài đặt) để món cuối SERVED tự đóng phiên. (e) Validator/listener force-close của billing `@Order(10)` chạy trước handler GĐ4. (f) `provider` mặc định = tên phương thức khi có `providerTxnId`. (g) Phiếu in: JSON từ backend, thông tin nhà hàng từ `app.receipt.*`. (h) ServiceCall gửi lại trả yêu cầu đang mở; MANAGER_SUPPORT không lên kênh phiên (BE-31) |
| Nghiệm thu Giai đoạn 5a (21/11/2026) | (1) BE-29: giữ cơ chế phát hành lại Bill khi đổi giảm giá (`PUT /api/v1/bills/{id}/discount`: Bill cũ VOIDED, Bill mới thay thế với mã mới, chỉ khi chưa có Payment PENDING/SUCCESS) để tuân thủ BR-P06 và giữ schema V1-V3. (2) BE-31: ServiceCall gửi lại cùng loại đang mở trả 200 kèm yêu cầu hiện tại; không đẩy MANAGER_SUPPORT lên `/topic/session/{id}`. (3) Đóng BE-22. GĐ5a backend `COMPLETED` sau build thật 362/362 PASS |
| Giai đoạn 5b (yêu cầu 21/11/2026) | Triển khai Void có hoàn tiền, rút Void và Bill thay thế theo O1, O4, P2, P-3 và công thức `remaining_refundable = TPS - TRS - TRP` (BR-P13) |
| Quyết định kỹ thuật GĐ5b do người soạn đặt (chi tiết E10 trong archive; người dùng xác nhận BE-32 ngày 21/11/2026) | (a) Void khi thu ròng 0 → VOIDED ngay, Order chờ Bill thay thế; > 0 → VOID_PENDING. (b) Refund kiểm tra `remaining_refundable` ở service sau khi khóa bàn → phiên, trigger khóa dòng Bill là hàng rào cuối; idempotent `requestId`. (c) Hoàn đủ → payment_status UNPAID (DB-04), Bill VOIDED, Order LOCKED + `needs_attention`, xóa `status_before_void`. (d) Rút Void về `status_before_void`; về PAID thì thử đóng phiên như GĐ5a. (e) Bill thay thế cho phép giảm giá (BR-P07 "kể cả Bill thay thế", cần BILL_DISCOUNT). (f) Thêm BR-P08 b và danh sách Cần xử lý, phiếu RF- (BE-32) |
| Nghiệm thu Giai đoạn 5b (21/11/2026) | (1) BE-32: giữ trong GĐ5b luồng Manager mở lại phiên sau Void (BR-P08 b) dùng chung `POST /api/v1/sessions/{id}/reopen` với quyền `PAYMENT_PROCESS` hoặc `SESSION_REOPEN`; giữ `GET /api/v1/billing/attention` (AWAITING_REPLACEMENT_BILL, P-3) và dữ liệu phiếu hoàn tiền `GET /api/v1/refunds/{id}/receipt`. (2) Ghi nhận BE-33. GĐ5b backend `COMPLETED` sau build thật 377/377 PASS |
| Giai đoạn 6 (yêu cầu 21/11/2026) | Giai đoạn backend cuối trước khi làm Frontend: Report & Analytics (FR-RPT-01..03) kèm bổ sung FR-ORD-05 (nhân viên đặt món hộ khách). Lập kế hoạch trước (F1) rồi chờ người dùng chốt BE-34 - BE-38 |
| Chốt BE-34 - BE-38 (22/11/2026) | (1) BE-34: ca trong `application.yml` (`app.report.shifts`, hỗ trợ qua nửa đêm) + `from`/`to` tùy chọn, giữ schema V1-V3. (2) BE-35: doanh thu ròng theo dòng tiền thực (Payment `confirmed_at`, Refund trừ theo `confirmed_at` của Refund). (3) BE-36: món bán chạy từ món tính tiền của Order `PAID` theo `paid_at`, doanh số theo `line_total`. (4) BE-37: đợt của nhân viên tự `CONFIRMED` (không rate limit, không PIN); đổi số lượng PENDING/CONFIRMED; hủy trực tiếp PENDING/CONFIRMED kèm lý do; PREPARING/READY qua Manager (BR-O06). (5) BE-38: CSV UTF-8 có BOM, không thêm Apache POI. Giữ GĐ6 `IN PROGRESS` chờ `.\gradlew.bat build` (đã nghiệm thu 22/11/2026, xem dòng kế) |
| Nghiệm thu Giai đoạn 6 (22/11/2026) | (1) BE-34 - BE-38 đóng (xác nhận lại sau build thật). (2) BE-39: nhân viên chưa tạo yêu cầu hủy hộ khách cho món PREPARING/READY, ghi nhận, ngoài phạm vi. (3) BE-40: giữ V1-V3, không V4 ở GĐ6; cân nhắc index `orders.paid_at`, `order_item.served_at` ở GĐ8. GĐ6 backend `COMPLETED` sau build thật 476/476 PASS |
| Quyết định kỹ thuật GĐ6 do người soạn đặt (chi tiết E11 trong archive) | (a) Module `report` chỉ đọc, `NamedParameterJdbcTemplate`, cửa sổ kỳ truyền JSON `jsonb_to_recordset`; ORDER BY top-products theo danh sách trắng. (b) Khoảng ngày `to` bao gồm, khoảng ngày giờ `to` loại trừ; tối đa `app.report.max-range-days` (366) → 400 `INVALID_REPORT_RANGE`; ca chưa cấu hình → 422 `REPORT_SHIFT_NOT_CONFIGURED`. (c) CSV: BOM, CRLF, RFC 4180, chống formula injection. (d) FR-ORD-05: `OrderLinePreparer` dùng chung với đặt món khách; đợt STAFF khóa bàn → phiên; replay cùng `clientRequestId` → 200, trùng đợt không phải STAFF → 409 `DUPLICATE_CLIENT_REQUEST`; món CONFIRMED mang `created_by_user_id` để lịch sử ghi actor STAFF. (e) Audit mới: `REPORT_EXPORTED`, `ORDER_ITEM_ADDED_BY_STAFF`, `ORDER_ITEM_QUANTITY_CHANGED`, `ORDER_ITEM_CANCELLED_BY_STAFF`; STOMP `ORDER_CHANGED` thêm `ITEM_QUANTITY_CHANGED`. (f) Không V4 (BE-40 ghi nhận thiếu index `paid_at`/`served_at`) |
| Customer Web (yêu cầu 22/11/2026) | Lộ trình 1 → 2 → 4 → 3 (GitHub/CI → Customer Web → Admin → Staff). Customer Web đặt tại `customer-web/` cùng cấp `qr-order-backend/`; Next.js, TypeScript, Tailwind CSS, Axios, TanStack Query, Zustand; UI tối giản, phẳng (Notion/Stripe/Linear), mobile-first, không gradient nặng/glassmorphism/bóng dày; mọi màn dữ liệu có đủ 4 trạng thái Loading (skeleton) / Empty / Error (có Thử lại) / Success; luồng: `/t/[token]` join + PIN + gia hạn JWT + xử lý `SESSION_CLOSED`/429, menu công khai (lọc danh mục, tìm kiếm, món hết mờ, option SINGLE/MULTIPLE, ghi chú), giỏ Zustand + `clientRequestId` UUID, theo dõi đơn + hủy/yêu cầu hủy, realtime STOMP `/ws` (`/topic/menu`, `/topic/session/{sessionId}`), ServiceCall `CALL_STAFF`/`REQUEST_PAYMENT` + bill tạm tính; `.env.example` với `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_WS_URL` |
| Quyết định kỹ thuật Customer Web do người soạn đặt (chi tiết ở mục C0 và `customer-web/README.md`) | (a) Hợp đồng API theo `qr-order-backend/README.md` khi khác lời yêu cầu (CW-02); đã xác nhận bằng chạy thật: đặt món `POST /guest/orders` với body `items[].optionItemIds`. (b) Thêm thư viện `@stomp/stompjs` + `sockjs-client` (cần cho yêu cầu STOMP; không thay thế thư viện cốt lõi nào của stack). (c) Một biến tùy chọn `NEXT_PUBLIC_MAX_ITEM_QUANTITY` (mặc định 99, khớp `max_item_quantity`; server vẫn là nguồn quyết định). (d) `NEXT_PUBLIC_WS_URL`: `ws(s)://` → WebSocket thuần (khuyến nghị dev: `ws://localhost:8081/ws/websocket`), `http(s)://` → SockJS (nạp động, chỉ khi dùng). (e) `clientRequestId` giữ nguyên khi retry lỗi mạng/5xx, đổi khi giỏ thay đổi hoặc gặp lỗi 4xx. (f) Sự kiện STOMP chỉ là tín hiệu làm mới; mọi dữ liệu lấy lại bằng REST kể cả sau reconnect. (g) Gia hạn JWT tuần tự một luồng (BE-06): chủ động trước hạn 60 giây; 401 → gia hạn rồi thử lại 1 lần; thất bại → re-join bằng `qrToken` + `deviceId` (chưa kiểm chứng thật, CW-04). (h) `deviceId` UUID lưu `localStorage` (8-64 ký tự `[A-Za-z0-9_-]`). (i) Tên field JSON do normalizer chấp nhận, đã đối chiếu join/menu/đơn/bill bằng chạy thật (CW-01, CW-06). (j) Tiền VND nguyên, hiển thị `Intl.NumberFormat('vi-VN')`; VAT chỉ hiển thị "trong đó" theo bill do backend trả. (k) Không có thay đổi database. (l) Tên bàn hiển thị nguyên `table.displayName` do backend trả |
| Admin Dashboard Đợt 1 (yêu cầu 23/11/2026) | Next.js App Router, TS strict, Tailwind, Axios, TanStack Query, Zustand + `@stomp/stompjs`; `recharts` để Đợt 2. UI tối giản phẳng, mọi màn dữ liệu có Loading/Empty/Error/Success. Hợp đồng: không xóa cứng (BR-A03), khóa lạc quan `version` + `409 CONCURRENT_MODIFICATION`, làm mới token tuần tự một luồng (BE-06), `403 REAUTHENTICATION_FAILED` không đăng xuất, ADMIN không kế thừa quyền MANAGER (BR-A06). Phạm vi: đăng nhập, nhân sự + permission, cấu hình, menu, bàn + QR. Đợt 2 ngoài phạm vi |
| Quyết định kỹ thuật Admin Dashboard do người soạn đặt (chi tiết ở C1 và `admin-dashboard/README.md`) | (a) Cổng dev 3001; biến `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_WS_URL` (http(s) tự chuẩn hóa sang ws(s)://host/ws/websocket), `NEXT_PUBLIC_MAX_IMAGE_SIZE_MB`. (b) Làm mới token dùng một promise dùng chung + Web Locks liên tab + `persist.rehydrate()` trước khi refresh. (c) Chỉ ADMIN/MANAGER vào dashboard; STAFF/KITCHEN bị đăng xuất khỏi phiên vừa tạo. (d) Realtime: MANAGER STOMP, ADMIN polling 30 giây (AD-02). (e) Ảnh QR là dữ liệu nhạy cảm: tải bằng Authorization thành blob, không giữ trong cache truy vấn. (f) Sửa đồng thời: biểu mẫu dựng lại theo `version` mới sau khi tải lại. (g) Không có thay đổi database, không V4 |

---

## F. Công việc tiếp theo

### F1. Bước tiếp theo

**Cập nhật 27/11/2026 - dự án đã chốt `COMPLETED`.** Các đoạn bên dưới là lịch sử các bước đã làm. Việc tiếp theo (tùy chọn, không chặn): hardening (GĐ8: rate limit phân tán, giám sát, sao lưu), xem trước QR ở Admin, đối soát chuyển khoản tự động, cập nhật `staff_app/README.md`, component test (Testing Library) cho Customer Web/Admin.

**Admin Dashboard (Đợt 1 + Đợt 2): `COMPLETED` (23/11/2026, mục C3).** Việc còn lại của người dùng: `git add` + `commit` + `push` thư mục `admin-dashboard/`, `.github/workflows/admin-dashboard-ci.yml` và các script trong `docs/` (có thể xóa 3 script `docs/apply_admin_dashboard_*.py` sau khi đã áp dụng), rồi xem `admin-dashboard-ci` xanh trên GitHub. Bước lớn tiếp theo của dự án: Staff App (Flutter) hoặc phần còn lại chưa làm trong mục F.

**Admin Dashboard Đợt 2 (23/11/2026): `IN PROGRESS`, đã có mã, chờ kiểm thử cùng backend thật (mục C2).** Việc người dùng cần làm: giải nén zip, `npm ci && npm run dev`, thử `/reports` (đủ cả ADMIN chưa có `REPORT_VIEW` và MANAGER), `/sessions`, `/operations` theo các luồng ở C2, báo lỗi/ảnh chụp màn hình; chạy `python docs/apply_admin_dashboard_progress_dot2.py` nếu `PROJECT_PROGRESS.md` trong repo chưa có mục C2; commit/push. Khi đạt thì AI cập nhật `COMPLETED`.

**Admin Dashboard Đợt 1 (23/11/2026): `IN PROGRESS`, đã có mã, chờ kiểm thử cùng backend thật (mục C1).** Việc người dùng cần làm: (1) giải nén zip vào gốc repository, thêm `http://localhost:3001` vào `CORS_ALLOWED_ORIGINS` và `WS_ALLOWED_ORIGINS` của backend; (2) `cd admin-dashboard && npm ci && npm run dev`, thử lần lượt các luồng ở C1 với tài khoản ADMIN và MANAGER, báo lỗi/ảnh chụp màn hình; (3) commit và đẩy lên GitHub, xem `admin-dashboard-ci`. Khi đạt thì AI cập nhật `COMPLETED` cho Đợt 1; sau đó mới làm Đợt 2 (giám sát phiên/đơn, duyệt hủy món, báo cáo + biểu đồ + CSV).

Backend 12 module đã có API đầy đủ (GĐ0 - GĐ6, 476/476 test PASS). Người dùng đã chọn lộ trình **1 → 2 → 4 → 3**; hướng 2 (Customer Web) đã chạy được với backend thật, E2E thủ công 3 luồng chính đạt theo người dùng (mục C0). Chưa tính phần trăm hoàn thành toàn dự án (chưa có căn cứ đo).

**Để đóng Customer Web (`COMPLETED`):**

1. Kiểm các nhánh chưa kiểm ở mục C0: PIN, hết hạn JWT/gia hạn, `SESSION_CLOSED`, 429, gửi lặp cùng `clientRequestId`, yêu cầu hủy món đang nấu và Manager duyệt, `/topic/menu` (đổi SOLD_OUT), mất mạng rồi kết nối lại.
2. Thêm test tự động (đề xuất Vitest + Testing Library): mapper `types.ts` với JSON mẫu thật của backend (join, menu, đơn, bill), store giỏ hàng, hook gia hạn token.
3. Thêm workflow CI `customer-web` (lint, typecheck, build, test).
4. Người dùng commit theo tính năng (khung dự án; lớp API + store; join/PIN; menu + giỏ; đơn + realtime; ServiceCall + bill) vì AI không đẩy được repo.
5. (Tùy chọn) Bổ sung vào README backend bước thêm `CORS_ALLOWED_ORIGINS`/`WS_ALLOWED_ORIGINS` vào `.env` và cổng 8081 khi chạy docker compose (CW-07) - cần người dùng đồng ý sửa tài liệu.

**Hướng tiếp theo theo lộ trình:** Admin Dashboard (Next.js) - `NOT STARTED`. Trước khi viết mã cần chốt phạm vi và thứ tự màn hình (đề xuất ở mục C khi người dùng yêu cầu).

**Các hướng còn lại:**

| Hướng | Nội dung gợi ý | Trạng thái / ghi chú |
| :--- | :--- | :--- |
| A. Đẩy repository lên GitHub + CI | Tạo repo, đẩy `qr-order/`, chạy CI GitHub Actions (`./gradlew build` có Testcontainers); xem lại `.gitignore`, secrets | Người dùng báo đã đẩy (22/11/2026); **kết quả CI `backend-ci.yml` AI chưa thấy** - cần người dùng báo kết quả |
| B. Customer Web (Next.js) | Xem C0 | `IN PROGRESS` |
| C. Admin Dashboard (Next.js) | Đăng nhập, user/permission, settings, menu, bàn/QR, báo cáo doanh thu (GĐ6), xuất CSV | `NOT STARTED`; theo lộ trình là bước thứ 3 (sau Customer Web). Báo cáo cần `REPORT_VIEW` |
| D. Staff App (Flutter) | Sơ đồ bàn, duyệt đợt, KDS bếp, thu ngân, ServiceCall, đặt món hộ (FR-ORD-05) | `NOT STARTED`; bước cuối của lộ trình. Dio + BLoC/Provider; cần refresh token tuần tự (BE-06) |
| E. Giai đoạn 8 - hardening | BE-10, BE-11, BE-12, BE-19 (quét tên test/KDoc trong CI), BE-21, cân nhắc BE-40 (index) | Có thể làm sau Frontend |
| F. Việc nhỏ còn mở | Thử upload Cloudinary thật (BE-17), P-5 (`service_fee_taxable`), BE-39 nếu cần | Không chặn |

Khi người dùng chọn hướng, bước đầu của AI: đọc file này, đọc `README.md` mục API tương ứng, lập kế hoạch cụ thể (đặt câu hỏi nếu mơ hồ) rồi mới viết mã. Migration mới nếu cần đánh số từ V4.

**File đã tạo/sửa ở GĐ6:** xem `docs/PROGRESS_ARCHIVE.md` B16.

**File đã tạo ở Customer Web (22/11/2026):** `customer-web/` gồm `package.json`, `package-lock.json`, `tsconfig.json`, `next.config.ts`, `postcss.config.mjs`, `eslint.config.mjs`, `.env.example`, `.gitignore`, `README.md`; `src/app/{layout,providers,page}.tsx`, `src/app/globals.css`, `src/app/t/[token]/page.tsx`, `src/app/(app)/{layout.tsx,menu/{page,OptionSheet}.tsx,cart/page.tsx,orders/page.tsx,service/page.tsx}`; `src/components/ui/{primitives,BottomSheet,Stepper}.tsx`; `src/hooks/useSessionRuntime.ts`; `src/lib/{env,format,storage,errors}.ts`, `src/lib/api/{client,endpoints,types}.ts`, `src/lib/realtime/stomp.ts`; `src/stores/{session,cart}.ts`. Các file đã sửa sau khi chạy với backend thật (CW-06): `src/stores/session.ts`, `src/app/(app)/layout.tsx`, `src/lib/realtime/stomp.ts`, `src/lib/api/types.ts`, `src/lib/api/endpoints.ts`, `src/app/(app)/cart/page.tsx`. Không có thay đổi ở `qr-order-backend/`.

<details>
<summary>Kế hoạch GĐ6 gốc (lập 21/11/2026, trước khi người dùng chốt BE-34 - BE-38; đã triển khai - giữ để tra cứu)</summary>

Điều kiện tiên quyết: GĐ5b `COMPLETED`; schema hiện có đủ (index báo cáo từ V1: `ix_payment_transaction_revenue`, `ix_refund_transaction_report`, `ix_orders_written_off_report`, `ix_order_item_product_report`, `ix_order_item_wasted_report`, `ix_oish_report`, `ix_orders_needs_attention`), không V4. Kiến trúc: `ReportController` → `ReportService` → `ReportRepository` (`NamedParameterJdbcTemplate`, chỉ đọc) → DTO. Phân quyền `@perm.has('REPORT_VIEW')` (MANAGER mặc định; ADMIN chỉ khi được cấp - O3, BR-A06).

| # | Hạng mục | Nội dung dự kiến | Quy tắc |
| :--- | :--- | :--- | :--- |
| 1 | Doanh thu (FR-RPT-01, M) | `GET /api/v1/reports/revenue?from&to&groupBy=DAY\|WEEK\|MONTH\|SHIFT`: Payment SUCCESS, Refund SUCCESS, doanh thu ròng = Payment − Refund, số Bill, theo phương thức; thất thu cột riêng | BR-P13, BR-P15, BE-34, BE-35 |
| 2 | Tổng quan vận hành (FR-RPT-02, S) | `GET /api/v1/reports/summary?from&to`: thất thu, Refund, tỷ lệ hủy/từ chối món, wasted, Order chờ Bill thay thế + Bill VOID_PENDING, số phiên, số đợt | BR-O06, BR-P17 |
| 3 | Món bán chạy (FR-RPT-02) | `GET /api/v1/reports/top-products?from&to&limit=10&categoryId?` | BE-36 |
| 4 | Thời gian phục vụ (FR-RPT-02) | `GET /api/v1/reports/service-time?from&to`: trung bình và trung vị các đoạn xác nhận, chờ bếp, nấu, mang món, tổng (chỉ món SERVED) | NFR |
| 5 | Xuất CSV (FR-RPT-03, C) | `revenue.csv`, `top-products.csv`: UTF-8 có BOM, attachment, audit `REPORT_EXPORTED` | BE-38 |
| 6 | FR-ORD-05 (S) | `POST /orders/sessions/{sessionId}/batches`, `PATCH /orders/items/{id}/quantity`, `POST /orders/items/{id}/cancel`; audit 3 hành động | BR-O01..O05, O12, DB-14, BE-04, BE-37 |
| 7 | Kiểm thử | Unit (kỳ, ca qua nửa đêm, CSV), IT COMMIT thật đối chiếu tính tay, ranh giới ngày giờ Việt Nam, phân quyền, EXPLAIN dùng index | §12 |
| 8 | Tài liệu | README "API Giai đoạn 6", archive B16/E11, file này | |

</details>

<details>
<summary>F1 cũ - Nghiệm thu Giai đoạn 5b (đã hoàn tất 21/11/2026)</summary>

1. Chạy `.\gradlew.bat build` - đã chạy: 377/377 PASS.
2. Xác nhận BE-32 - đã xác nhận.

</details>

<details>
<summary>F1 cũ - Nghiệm thu Giai đoạn 5a (đã hoàn tất 21/11/2026)</summary>

1. Chạy `.\gradlew.bat build` - đã chạy: lần 1 đỏ 31 test (helper test), lần 2 362/362 PASS.
2. Xác nhận BE-29, BE-31 - đã xác nhận.

</details>

### F2. Kế hoạch Giai đoạn 5b - Void có hoàn tiền, rút Void, Bill thay thế (đã triển khai 21/11/2026 - xem C; giữ để tra cứu)

Điều kiện tiên quyết: GĐ5a `COMPLETED`. Schema đã đủ từ V1 (`refund_transaction`, trigger hoàn tiền, `void_*` của `bill`, `status_before_void`/`needs_attention` của `orders`) - dự kiến không V4.

| # | Hạng mục | Nội dung chính | Quy tắc SRS |
| :--- | :--- | :--- | :--- |
| 1 | Yêu cầu Void | Manager `BILL_VOID`, lý do bắt buộc: thu ròng 0 → VOIDED ngay (Order giữ LOCKED + needs_attention); > 0 → VOID_PENDING (Order PAID → LOCKED, lưu `status_before_void`); chặn khi còn Payment PENDING; áp dụng cả khi phiên CLOSED | BR-P09, FR-PAY-07, §6.12 |
| 2 | Refund | `REFUND_RECORD`: RefundTransaction PENDING/SUCCESS/FAILED, `RF-YYYYMMDD-NNNN` khi SUCCESS, ≤ remaining_refundable; hoàn đủ (TRS = TPS, không Refund PENDING) → Bill VOIDED, Order needs_attention | BR-P13, FR-PAY-08 |
| 3 | Rút Void | Khi không có Refund PENDING/SUCCESS: Bill → ACTIVE, Order về trạng thái trước Void, lý do + audit | BR-P14, P2, FR-PAY-09, §6.13 |
| 4 | Bill thay thế | Manager `BILL_VOID` tạo Bill mới sau khi Bill gần nhất VOIDED, Order LOCKED, không đợt PENDING, VAT hợp lệ; xóa needs_attention; không chuyển tiền từ Bill cũ | BR-P16, BR-P17, O4, P-3, FR-PAY-10 |
| 5 | Manager mở lại phiên sau Void | `SESSION_REOPEN` khi Bill đã VOIDED qua Refund | BR-P08 b |
| 6 | Phiếu hoàn tiền, danh sách Cần xử lý | Dữ liệu in phiếu RF-..., danh sách Order chờ Bill thay thế / Bill VOID_PENDING | FR-PAY-12, FR-PAY-13 |
| 7 | Test | SRS §12.1 (Refund #1-#7), §12.3 (Void/rút Void/mở lại phiên), Void sau CLOSED, đồng thời | §12.1, §12.3 |

**File dự kiến tác động:** mới `billing/service/VoidService.kt`, `RefundService.kt`, `ReplacementBillService.kt`, DTO/API tương ứng; sửa `billing/session/BillingForceCloseHooks.kt` (Order LOCKED chờ Bill thay thế), `BillingTopicNotifier` (change mới), `ErrorCode`; test `billing/*IT.kt`.

<details>
<summary>Kế hoạch GĐ5 ban đầu (đề xuất 21/11/2026, trước khi người dùng chốt - giữ để tra cứu)</summary>

Điều kiện tiên quyết đã đạt: GĐ4 `COMPLETED`. Schema đã có đủ từ V1 (`bill`, `payment_transaction`, `refund_transaction`, `transaction_status_history`, `daily_sequence`, `service_call`, các trigger tiền/trạng thái và CHECK công thức BR-P02) - **dự kiến không cần V4**. Kiến trúc: module `billing` (Controller → Service → Repository), gọi module `order`/`table` qua service + điểm mở rộng đã có, đồng hồ `DbClock`, audit `AuditService`, real-time AFTER_COMMIT.

| # | Hạng mục | Nội dung chính | Quy tắc SRS |
| :--- | :--- | :--- | :--- |
| 1 | Tính tiền (tạo Bill) | Staff có `PAYMENT_PROCESS` (hoặc Manager) "Tính tiền": khóa bàn → phiên → Order; chặn khi còn đợt PENDING (O5, `BATCH_PENDING` 409), chưa cấu hình VAT (`VAT_NOT_CONFIGURED` 422), không có món tính tiền; Order OPEN → LOCKED, phiên OPEN → BILLING, bàn → PAYMENT_PENDING; Bill ACTIVE với snapshot Net, ServiceFee, Total, VAT trích ngược HALF_UP; mã `BILL-YYYYMMDD-NNNN` do trigger cấp; ServiceCall REQUEST_PAYMENT tự RESOLVED (DEC-08 B) | BR-P01..P04, P12, O5, DEC-08 B, DEC-10 A |
| 2 | Giảm giá | `BILL_DISCOUNT`: theo % hoặc số tiền, giới hạn BR-P07, lý do + audit; tính lại tổng, optimistic lock `version` | BR-P07 |
| 3 | Thanh toán | `PAYMENT_PROCESS`: Payment CASH/BANK_TRANSFER/CARD_POS/OTHER, PENDING → SUCCESS/FAILED, không vượt số còn lại (BR-P10, trigger khóa dòng Bill), mã phiếu `YYYYMMDD-NNNN` chỉ khi SUCCESS; đủ tiền → Bill PAID, Order PAID; idempotency để tránh thu trùng | BR-P05, P10, P11, P12 |
| 4 | Đóng phiên, dọn bàn | Bill PAID và mọi món đã xong → phiên CLOSED, bàn CLEANING (hoặc AVAILABLE nếu `cleaning_auto_release`); phiên BILLING còn món chưa xong giữ đến khi xong | §9.7, BR-S06 |
| 5 | Staff mở lại phiên (P1) | Bill ACTIVE chưa có Payment SUCCESS: Bill VOIDED, Order LOCKED → OPEN, phiên BILLING → OPEN, bàn → OCCUPIED (`PAYMENT_PROCESS` hoặc `SESSION_REOPEN` - cần đối chiếu §10) | BR-P08, §6.16 |
| 6 | Void có hoàn tiền, rút Void, Bill thay thế | Manager `BILL_VOID`, `REFUND_RECORD`: ACTIVE → VOID_PENDING → VOIDED khi TRS = TPS; Refund `RF-YYYYMMDD-NNNN`, giới hạn TRS + TRP ≤ TPS; rút Void khi chưa có Refund PENDING/SUCCESS; Bill thay thế; Order LOCKED chờ Bill thay thế + needs_attention (P-3) | BR-P09, P13, P14, P16, P17, §6.12-6.14 |
| 7 | Hoàn thiện force-close (BE-22) | Validator: từ chối khi còn Payment PENDING hoặc Bill VOID_PENDING; listener: Bill ACTIVE → WRITTEN_OFF, thất thu = Total − net_collected (BR-P15, P-1, P3) | BR-P15, BR-P18 |
| 8 | ServiceCall (nếu gộp vào GĐ5 - BE-28) | Khách CALL_STAFF / REQUEST_PAYMENT, Staff MANAGER_SUPPORT; 1 yêu cầu mở/(phiên, loại); acknowledge/resolve; `/topic/staff/orders` | FR-NOT-03, §9.8 |
| 9 | Phiếu / hóa đơn nội bộ | API xem Bill + phiếu (dữ liệu in, FR-PAY-12); không hóa đơn điện tử (DEC-11) | FR-PAY-12 |
| 10 | Realtime + test | `/topic/session/{id}` (BILL_CREATED, PAID, CLOSED), `/topic/staff/orders`; Integration test COMMIT thật cho SRS §12.1 (Refund #1-#7), §12.2 (force-close), §12.3 (Void/rút Void/mở lại phiên), thu đồng thời, bất biến lúc COMMIT | §12.1-12.3 |

Câu hỏi đã được người dùng chốt 21/11/2026 (E1 "Giai đoạn 5"): phạm vi GĐ5 và tách 5a/5b; giảm giá % và số tiền trên tổng món trước phí phục vụ; thanh toán có PENDING chờ xác nhận; đóng phiên tự động. P-5 (`service_fee_taxable`) vẫn mở: giữ phí phục vụ 0% ở production cho tới khi chốt.

</details>

### F3. Việc khác

1. Ngoài phạm vi đã giao, khi người dùng yêu cầu: skeleton Admin/Staff; Admin Dashboard (GĐ1-GĐ3); Staff App (sơ đồ bàn, duyệt đợt, KDS, thu ngân, ServiceCall); thử upload Cloudinary thật (BE-17). FR-ORD-05 đã nằm trong GĐ6 (F1).
2. Migration mới đánh số từ V4; không sửa V1-V3.
3. Sau mỗi giai đoạn: cập nhật file này (A, C, D, E1, F, G) và bổ sung chi tiết giai đoạn vào `docs/PROGRESS_ARCHIVE.md`.
4. Giai đoạn 8 (hardening): BE-10, BE-11, BE-12, BE-19 (quét tên test/KDoc trong CI), BE-21 (proxy tin cậy cho X-Forwarded-For), cân nhắc BE-40 (index `orders.paid_at`, `order_item.served_at`).

---

## G. Nhật ký cập nhật

| Ngày | Phiên | Nội dung |
| :--- | :--- | :--- |
| 13/11/2026 | Khởi tạo | Tạo file từ trạng thái thực tế: chưa có repo, source code hay tài liệu trước PROMPT 01. Rà soát SRS v0.1, ghi nhận 8 vấn đề (D1 - D8). PROMPT 01 `IN PROGRESS`. PROMPT 02 - 10 `NOT STARTED` |
| 13/11/2026 | Hoàn thiện PROMPT 01 (lượt 1) | Người dùng xác nhận DEC-01..15 và A-F. SRS cập nhật (thuật ngữ chuẩn, cấu hình mặc định, công thức tính tiền, sơ đồ, ERD, kiểm tra chéo). Đóng D1 - D4, D6, D8; D5 một phần; D7 giữ OPEN - WAITING_FOR_INFO (PENDING). Phát sinh O1 - O6 và D9 |
| 13/11/2026 | Hoàn thiện PROMPT 01 (lượt 2) | Người dùng xác nhận O1 - O5 và P1 - P5. SRS cập nhật: VOID_PENDING và WRITTEN_OFF, RefundTransaction, mã định danh, phân quyền ADMIN/MANAGER, sơ đồ 6.12 - 6.16, ERD, §9.9, kiểm tra chéo 12 hạng mục (sửa một mâu thuẫn Order PAID/LOCKED). Đóng O1 - O5, P1 - P5. Phát sinh P-1 đến P-4 (chặn COMPLETED), P-5, P-6. PROMPT 01 vẫn `IN PROGRESS`, PROMPT 02 `NOT STARTED` |
| 19/11/2026 | Hoàn thiện PROMPT 01 (lượt 3) | Người dùng xác nhận P-1 đến P-4 (đều chọn a). SRS lên v0.3: sửa lỗi công thức Refund (BR-P13), ghi nhận thất thu cả khi chưa có Bill, trạng thái Order chờ Bill thay thế, quy tắc đổi role ADMIN, §9.10, §12.1-12.4, §14.4, UC44-UC46, FR-USER-04, FR-PAY-13/14, BR-P17/P18/A09. Đóng P-1..P-4, R1, R2. Còn P-5, P-6, D7. Kiểm tra chéo chỉ đọc thủ công. PROMPT 01 vẫn `IN PROGRESS` (đề xuất COMPLETED sau khi người dùng rà soát), PROMPT 02 `NOT STARTED` |
| 19/11/2026 | Nghiệm thu PROMPT 01 | Người dùng nghiệm thu PROMPT 01 với SRS v0.3: chuyển `COMPLETED`. PROMPT 02 chuyển `IN PROGRESS` theo yêu cầu của người dùng |
| 19/11/2026 | PROMPT 02 - Database Design | Tạo `DATABASE_DESIGN.md` (ERD Mermaid, đặc tả 24 bảng, constraint/index/trigger gắn BR/NFR), `V1__init_schema.sql`, `V2__seed_dev.sql`, `tests/test_schema.py`. Chạy trên PostgreSQL 16.15: 140/140 PASS (3 lần). Flyway CLI chưa chạy được (DB-13). Phát sinh DB-01..DB-13 (DB-01..DB-04 cần xác nhận). PROMPT 02 giữ `IN PROGRESS` chờ người dùng nghiệm thu và xác nhận DB-01..DB-04 |
| 19/11/2026 | PROMPT 02 - lượt 2, nghiệm thu | Người dùng chốt DB-01..DB-04. Tạo `V3__add_refresh_token_and_item_history.sql` (refresh_token, order_item_status_history, 4 trigger, 2 cột order_item, backfill); sửa thiết kế rotation trước khi test; bổ sung 41 case vào `tests/test_schema.py`, thêm `tests/run_all.sh`; 181/181 PASS, backfill PASS, production V1→V3 sạch (3 lần). `DATABASE_DESIGN.md` v1.1 (26 bảng). Đóng DB-01..DB-04, thêm DB-14. PROMPT 02 chuyển `COMPLETED` |
| 19-20/11/2026 | PROMPT 03 - Giai đoạn 0 (backend) | Tạo repository cục bộ `qr-order/`: `qr-order-backend` (Gradle KTS, Spring Boot 3.5.16, Kotlin 1.9.25), 3 profile, core (ApiResponse, ErrorCode 66 mã gồm 33 mã trigger, DatabaseErrorTranslator, GlobalExceptionHandler, CorrelationId), Security (JWT stateless, role hierarchy, permission động), RefreshTokenService (rotation 3 bước), STOMP `/ws`, OpenAPI, 26 entity, 6 lớp IT Testcontainers (41 test) + 5 lớp unit (26 test), Docker, CI. Không đổi schema. Kiểm chứng tại chỗ: 181/181 schema PASS trên bản chép, đối chiếu 338/338 cột PASS, 21/21 unit test thuần PASS, không lỗi cú pháp. Không build/chạy IT được do mạng bị chặn (BE-02). Phát sinh BE-01..BE-08; DB-14 giải quyết một phần. PROMPT 03 `IN PROGRESS` |
| 20/11/2026 | PROMPT 03 - nghiệm thu Giai đoạn 0 (backend) | Người dùng chạy `gradlew.bat build` trên máy thật (Docker Desktop): BUILD SUCCESSFUL in 44s, 67/67 test PASS (26 unit + 41 integration Testcontainers). Đồng bộ bản sửa kiểu so sánh ở `PaymentAndRefundTriggerIT.kt` dòng 151-152 do người dùng phát hiện. Người dùng chốt: giữ Spring Boot 3.5.16 (BE-01), giữ thứ tự SRS §13 (BE-08), khởi tạo ADMIN đầu tiên bằng `ApplicationRunner`. Đóng BE-01, BE-02, BE-08, DB-13, DB-14. PROMPT 03 (Giai đoạn 0 - Backend) chuyển `COMPLETED`; Giai đoạn 1 `NOT STARTED` |
| 20/11/2026 | PROMPT 04 - Giai đoạn 1 (Auth, User, Permission, Settings, AuditService) | Người dùng chốt chính sách mật khẩu và ADMIN đầu tiên không bắt buộc đổi mật khẩu, không V4. Tạo 16 file main, sửa 4; 11 file test mới (6 IT 52 test, 4 unit 14 test, ApiTestClient), DbCleaner đặt lại settings; cấu hình INITIAL_ADMIN_*; README thêm bảng API. Không đổi schema. Kiểm chứng tại chỗ: schema 181/181, SQL GĐ1 26/26, đồng thời 20/20, biên dịch Kotlin 0 lỗi (với stub), unit 14/14; phát hiện và sửa 3 lỗi trước khi giao (BE-09). Không build Gradle được (BE-02). Thêm BE-09..BE-13, E5. PROMPT 04 / Giai đoạn 1 `IN PROGRESS` chờ người dùng build |
| 20/11/2026 | PROMPT 04 - nghiệm thu Giai đoạn 1 (backend) | Người dùng chạy `gradlew.bat build`: BUILD SUCCESSFUL, 133/133 test PASS (67 cũ + 66 mới). Người dùng xác nhận: mọi lần đổi role cần xác thực lại + lý do; BE-13 giữ nguyên permission khi đổi role; 403 `REAUTHENTICATION_FAILED`; BE-10..BE-12 xử lý ở GĐ8. Đóng BE-09, BE-13. Không sửa mã nguồn. PROMPT 04 (Giai đoạn 1 - Backend) chuyển `COMPLETED`; Giai đoạn 2 `NOT STARTED` |
| 20/11/2026 | Giai đoạn 2 - Menu (backend) | Người dùng chốt 3 điểm thiết kế (BR-O13 qua `ProductSoldOutEvent`, Cloudinary multipart + `ImageStorageService`, `/topic/menu` AFTER_COMMIT). Tạo 14 file main, sửa 2; 12 file test mới (6 IT 44 test, 5 lớp unit 15 test, hạ tầng test menu), sửa 4; cấu hình `CLOUDINARY_*`, `MENU_IMAGE_MAX_SIZE`; README thêm API GĐ2. Không đổi schema. Kiểm chứng tại chỗ: SQL 12/12, biên dịch 0 lỗi (với stub), unit thuần 11/11; sửa lỗi trước khi giao (BE-19). Thêm BE-14..BE-19, E6. Giai đoạn 2 `IN PROGRESS` chờ người dùng build |
| 20/11/2026 | Giai đoạn 2 - đồng bộ `AuditServiceIT` | Người dùng gửi bản `AuditServiceIT.kt` trên máy (có `resetRequestAttributes()`); thay vào repository nguyên văn, đóng BE-16 |
| 20/11/2026 | Nghiệm thu Giai đoạn 2 (backend) | Người dùng chạy `.\gradlew.bat build`: BUILD SUCCESSFUL, 192/192 test PASS (133 cũ + 59 mới). Người dùng xác nhận BE-14, BE-15, BE-17. Đóng BE-14, BE-15, BE-19. Không sửa mã nguồn. Giai đoạn 2 chuyển `COMPLETED`; Giai đoạn 3 `NOT STARTED` |
| 20/11/2026 | Giai đoạn 3 - Table, QR Code & Table Session (backend) | Người dùng chốt 4 điểm thiết kế. Tạo 20 file main, sửa 4; 11 file test mới (6 IT 39 test, 3 lớp unit 10 test), sửa 5; cấu hình `QR_*`, `SESSION_EXPIRY_CHECK_INTERVAL_MS`, `SCHEDULING_ENABLED`; README thêm API GĐ3; công cụ `phase3_e2e.py`, `phase3_stomp.py`. Không đổi schema. Kiểm chứng tại chỗ (lần đầu chạy được ứng dụng thật): biên dịch 97 file main với thư viện thật 0 lỗi; E2E 100/100 REST + 9/9 STOMP; unit 10/10 mới + 47/47 cũ. Thêm BE-20..BE-25, E7; BE-05, BE-07 đã xử lý (chờ build). Giai đoạn 3 `IN PROGRESS` chờ người dùng build |
| 21/11/2026 | Nghiệm thu Giai đoạn 3 (backend) | Người dùng chạy `.\gradlew.bat build`: BUILD SUCCESSFUL, 241/241 test PASS (192 cũ + 49 mới). Người dùng xác nhận BE-20 và BE-24. Đóng BE-05, BE-07, BE-20, BE-24. Không sửa mã nguồn. Giai đoạn 3 chuyển `COMPLETED`; Giai đoạn 4 `NOT STARTED` |
| 21/11/2026 | Giai đoạn 4 - Order & Kitchen Management (backend) + tách archive | (a) Chuyển chi tiết B1-B12 và E2-E7 sang `docs/PROGRESS_ARCHIVE.md` (nguyên văn; không chép lại 4 khối `<details>` kế hoạch cũ ở F vì nội dung đã thực hiện nằm ở B10-B12); file này còn A, C, D, E1, F, G. (b) Viết mã GĐ4: 12 file main mới, sửa 4 (`ErrorCode` +10 mã, `OrderItem.changeQuantity`, `OrderSessionAdapters` thay guard bằng `OrderForceCloseHandler`, `StompTopicAuthorizer`), 9 file test mới (6 IT + 2 unit + base) và sửa 4 file test (`OrderItemTest`, `StompTopicAuthorizerTest`, `MenuEventsIT` dùng listener thật, `SessionLifecycleIT`). Không đổi schema, không V4. **Không biên dịch và không chạy test được trong môi trường làm việc (không có thư viện Spring/Gradle); chỉ rà soát thủ công** - không có số liệu PASS cho GĐ4. Thêm BE-26, BE-27; BE-04, BE-18, BE-23 đã làm, BE-22 một phần, chờ build. GĐ4 `IN PROGRESS` đến khi người dùng chạy `.\gradlew.bat build` |
| 21/11/2026 | Giai đoạn 4 - build thật lần 1 | Người dùng chạy `.\gradlew.bat build`: biên dịch OK, 310 test, 302 PASS, 8 FAIL (241 test cũ PASS). Nguyên nhân 8 test đỏ nằm trong mã test: mong đợi `ACCESS_DENIED` thay vì `PERMISSION_DENIED` khi `@PreAuthorize` từ chối; helper `placeAndConfirm` confirm lại đợt đã tự CONFIRMED (409 `BATCH_NOT_PENDING`). Sửa `order/*IT.kt` (10 chỗ) và `support/OrderIntegrationTestBase.kt`. Không sửa mã main. GĐ4 vẫn `IN PROGRESS` chờ build lần 2 |
| 21/11/2026 | Giai đoạn 4 - build thật lần 2 | 310 test, 308 PASS, 2 FAIL, đều do mã test: `OrderSoldOutIT` đặt món có option bắt buộc mà không chọn option (422 đúng BR-O03) → đổi sang "Chả giò"; `OrderBatchProcessingIT` mong 2 món trong thông báo bếp, thực tế gửi cả 3 (kèm món REJECTED, đúng thiết kế) → sửa assert. Không sửa mã main. GĐ4 vẫn `IN PROGRESS` chờ build lần 3 |
| 21/11/2026 | Nghiệm thu Giai đoạn 4 (backend) | Người dùng chạy `.\gradlew.bat build` lần 3: BUILD SUCCESSFUL, báo 313/313 test PASS (241 cũ + 72 mới; log Gradle lần 1-2 ghi tổng 310). Người dùng xác nhận BE-26 (giữ enum DB), BE-27 (FIRST_BATCH_ONLY theo `verified_at`), giữ `/topic/staff/ready`, hoãn FR-ORD-05 và kiểm tra Bill/Payment khi force-close sang GĐ5-GĐ6. Đóng BE-04, BE-18, BE-23, BE-26, BE-27; BE-22 còn phần Bill/Payment. Chuyển chi tiết GĐ4 sang `docs/PROGRESS_ARCHIVE.md` (B13, E8). Thêm BE-28 (đánh số giai đoạn lệch SRS §13). GĐ4 chuyển `COMPLETED`; GĐ5 (Billing & Payment) `NOT STARTED`, kế hoạch ở F1. Không sửa mã nguồn |
| 21/11/2026 | Giai đoạn 5a - Billing, Payment, đóng phiên, ServiceCall (backend) | Người dùng chốt 4 điểm thiết kế GĐ5 (đóng BE-28: gộp ServiceCall, tách 5a/5b; giảm giá %/số tiền; thanh toán PENDING/SUCCESS/FAILED; tự đóng phiên). Viết mã: 18 file main mới (`billing/*`, `notification/servicecall/*`, `notification/billing/BillingTopicNotifier.kt`, `order/service/OrderItemProgressListener.kt`), sửa 4 (`ErrorCode` +9 mã, `DatabaseErrorTranslator`, `OrderItemService`, `TableEvents`) + `application.yml`, `.env.example`; 8 file test mới (49 `@Test`) + `application-test.yml`; `tools/verify/phase5a_flows.py`; README mục API GĐ5a (và đánh dấu GĐ4 đã nghiệm thu); `docs/PROGRESS_ARCHIVE.md` B14, E9. Không đổi schema, không V4. Phát hiện BE-29 (giảm giá là snapshot - phát hành lại Bill, đã báo người dùng), thêm BE-30, BE-31. Kiểm chứng tại chỗ: biên dịch Kotlin 2.3 với stub 0 lỗi (main mới + test mới), `BillCalculatorTest` 10/10, 20.000/20.000 bộ số liệu qua CHECK `bill`, `phase5a_flows.py` 33/33 trên PostgreSQL 16.15. BE-22 phần Bill/Payment đã làm. **GĐ5a `IN PROGRESS` chờ người dùng chạy `.\gradlew.bat build`** |
| 21/11/2026 | Giai đoạn 5a - build thật lần 1 | 359 test, 31 FAIL, đều do helper test đặt "Cà phê sữa đá" thiếu option bắt buộc (422 `INVALID_OPTION_SELECTION`, đúng BR-O03). Thêm `coffeeSmall()` trong `support/BillingIntegrationTestBase.kt`, thay ở `billing/BillingFlowIT.kt`, `billing/SessionReopenIT.kt`. Không sửa mã main. GĐ5a vẫn `IN PROGRESS` chờ build lần 2 |
| 21/11/2026 | Nghiệm thu Giai đoạn 5a (backend) | Người dùng chạy `.\gradlew.bat build` lần 2: BUILD SUCCESSFUL, 362/362 test PASS (313 cũ + 49 mới). Người dùng xác nhận BE-29 (phát hành lại Bill khi đổi giảm giá), BE-31 (ServiceCall gửi lại trả 200; MANAGER_SUPPORT không lên kênh phiên). Đóng BE-22, BE-29, BE-31. GĐ5a chuyển `COMPLETED`; bổ sung kết quả vào `docs/PROGRESS_ARCHIVE.md` B14, E9. Không sửa mã nguồn |
| 21/11/2026 | Giai đoạn 5b - Void có hoàn tiền, Refund, rút Void, Bill thay thế (backend) | Viết mã: 2 file main mới (`billing/service/VoidService.kt`, `billing/service/RefundService.kt`), sửa 9 (`BillService` + `createReplacement`, `SessionReopenService` + BR-P08 b, `BillingControllers` + `VoidController`/`RefundController`, `BillingDtos`, `BillingSupport`, `BillingRepositories`, `BillingEvents`, `ErrorCode` +3 mã, `OrderRepositories`); 3 file test mới (15 `@Test`) + sửa `BillingIntegrationTestBase`; `tools/verify/phase5b_flows.py`; README mục API GĐ5b; archive B15, E10. Không đổi schema, không V4. Thêm BE-32 (cần xác nhận), BE-33. Kiểm chứng tại chỗ: biên dịch K2 với stub 0 lỗi, `MoneySummaryTest` 2/2, `phase5b_flows.py` 23/23. **GĐ5b `IN PROGRESS` chờ người dùng chạy `.\gradlew.bat build`** |
| 21/11/2026 | Nghiệm thu Giai đoạn 5b (backend) + kế hoạch Giai đoạn 6 | Người dùng chạy `.\gradlew.bat build`: BUILD SUCCESSFUL, 377/377 test PASS (362 cũ + 15 mới), không cần sửa mã. Người dùng xác nhận BE-32 (giữ BR-P08 b, `/billing/attention`, phiếu RF-), ghi nhận BE-33. Đóng BE-32. GĐ5b chuyển `COMPLETED`; bổ sung kết quả vào `docs/PROGRESS_ARCHIVE.md` B15, E10. Lập kế hoạch Giai đoạn 6 - Report & Analytics + FR-ORD-05 (giai đoạn backend cuối trước Frontend, F1): `NOT STARTED`, thêm BE-34 - BE-38 cần người dùng chốt. Không sửa mã nguồn |
| 22/11/2026 | Giai đoạn 6 - Report & Analytics + FR-ORD-05 (backend) | Người dùng chốt BE-34 - BE-38. Viết mã: module `report` (domain: `ReportProperties`, `ReportGroupBy`, `Shift`, `ShiftCatalog`, `ReportRange`, `ReportWindow`; `dto/ReportDtos`; `repository/ReportRepository`; `service/ReportService`, `ReportExportService`; `csv/CsvWriter`; `api/ReportController`), FR-ORD-05 (`OrderLinePreparer` tách từ `OrderPlacementService`, `StaffOrderService`, `OrderItemService.staffChangeQuantity/staffCancel`, `StaffOrderController`, DTO + sự kiện `ITEM_QUANTITY_CHANGED`), `ErrorCode` +2 mã, `application.yml`/`.env.example`/`application-test.yml`, `SecurityConfig` (expose `Content-Disposition`). Test mới: 4 lớp unit (46) + `ReportRevenueIT` (15), `ReportOperationsIT` (13), `StaffOrderIT` (25) + `ReportIntegrationTestBase`, `TableTestSupport.StompTopicRecorder.clear()`. `tools/verify/phase6_report_queries.py`; README mục API GĐ6; archive B16, E11 (và sửa nhãn B15/E10 thành đã nghiệm thu). Không đổi schema, không V4. Kiểm chứng tại chỗ: SQL báo cáo trên PostgreSQL 16 32/32 PASS (gồm EXPLAIN dùng index); unit thuần bằng kotlinc 45/45 PASS; sửa 7 lỗi mã test/script trước khi giao. **Chưa chạy được Gradle và 3 lớp IT (BE-02)**. Đóng nghiệp vụ BE-34..BE-38; thêm BE-39, BE-40. **GĐ6 `IN PROGRESS` chờ người dùng chạy `.\gradlew.bat build`** |
| 22/11/2026 | Nghiệm thu Giai đoạn 6 (backend) | Người dùng chạy `.\gradlew.bat build`: lần 1 lỗi biên dịch test (`StaffOrderIT`: `cancelItem` trùng hàm của `TableIntegrationTestBase`, đổi thành `staffCancelItem`); lần 2: 473 test, 2 FAIL do mã test (`order_confirmation_mode 'ALWAYS'` → `'ALL'`; `adminWithReportView()` gọi lặp tạo trùng user → tạo một lần); lần 3: **BUILD SUCCESSFUL, 476/476 PASS** (377 cũ + 99 mới). Không sửa mã main. Người dùng xác nhận BE-34 - BE-38, ghi nhận BE-39, BE-40. GĐ6 chuyển `COMPLETED`; backend 12 module hoàn tất. Cập nhật archive B16/E11, README. Giai đoạn kế tiếp `NOT STARTED`, chờ người dùng chọn (F1) |
| 22/11/2026 | Customer Web (Frontend) - viết mã, kiểm tra tĩnh | Người dùng chốt lộ trình 1 → 2 → 4 → 3, báo đã đẩy repository lên GitHub (kết quả CI chưa được AI xác nhận), yêu cầu Customer Web. AI không clone/đẩy được repo (chưa liên kết GitHub) nên viết ở bản cục bộ `customer-web/` và giao bằng zip; **không commit**. Đã đọc `PROJECT_PROGRESS.md`, `README.md` (hợp đồng API/WebSocket), SRS v0.3, archive. Viết mã: cấu hình Next.js 16/React 19/TS strict/Tailwind v4/ESLint; lớp API (Axios, unwrap `ApiResponse`, `ApiError`, gia hạn JWT một luồng + re-join), normalizer DTO; store `session`/`cart` (Zustand persist); STOMP + hook vòng đời phiên; UI primitives (skeleton/empty/error/badge/banner/BottomSheet/Stepper); màn `/`, `/t/[token]` (join + PIN), `/menu` (+ option sheet), `/cart`, `/orders`, `/service`. Kiểm tra: `tsc --noEmit` PASS; ESLint PASS (sửa 1 lỗi `react-hooks/purity` ở `service/page.tsx`); `next build` PASS (7 route). **Chưa chạy cùng backend thật, chưa có test tự động, chưa có CI cho `customer-web`.** Thêm CW-01..CW-05 (giả định field JSON, khác biệt đường dẫn so với README, giả định endpoint đọc đơn/bill, chưa kiểm chứng realtime/refresh, không commit được). Không thay đổi `qr-order-backend/`, không đổi schema. Customer Web `IN PROGRESS` |
| 22/11/2026 | Customer Web - chạy cùng backend thật, sửa lỗi, E2E thủ công | Người dùng chạy backend bằng `docker compose` (cổng 8081, Postgres 5433, DB `qr_order_db`) và `npm run dev`. Gặp và xử lý: lỗi môi trường CW-07 (`bootRun` nhầm PostgreSQL cục bộ; `.env` thiếu `CORS_ALLOWED_ORIGINS`/`WS_ALLOWED_ORIGINS`; cổng/`.env.local`); 5 lỗi mã CW-06 (hydration trắng trang; mapping `join` lồng `session`; `optionItemIds`; `subtotalAmount`; "Bàn Bàn 1") + bảo vệ phiên cũ + nạp SockJS động. Mỗi lần sửa chạy lại `tsc --noEmit` và ESLint (PASS), đóng gói lại zip gửi người dùng; **không chạy lại `next build` sau các lần sửa này**. Người dùng báo E2E thủ công 3/3 luồng chính đạt (xem C0; kết quả chi tiết do người dùng cung cấp bằng chữ và ảnh chụp màn hình, AI không tự quan sát được backend). Cập nhật CW-01 (một phần), CW-02 (một phần), CW-03 (đã giải quyết), CW-04 (một phần), thêm CW-06, CW-07. Customer Web giữ `IN PROGRESS` vì chưa có test tự động/CI và chưa kiểm các nhánh lỗi/PIN/hết hạn JWT. Không thay đổi `qr-order-backend/`, không đổi schema |
| 23/11/2026 | Admin Dashboard Đợt 1 (frontend) - viết mã, kiểm tra tĩnh | Đã đọc `PROJECT_PROGRESS.md`, README backend, SRS và **đọc mã nguồn backend (clone repo công khai) để lấy đúng DTO/endpoint** (tránh lặp CW-06). Viết `admin-dashboard/` (67 file nguồn): nền tảng API/auth (làm mới token tuần tự, Web Locks, xử lý 409 và 403 xác thực lại), UI dùng chung, đăng nhập + khung, nhân sự + permission, cấu hình, menu (danh mục, món + ảnh, nhóm option), bàn + QR + sơ đồ bàn realtime. Thêm 32 test Vitest và `.github/workflows/admin-dashboard-ci.yml`. Kiểm tra trên bản sao sạch (`npm ci`): `typecheck`, `lint`, `test` 32/32, `build` đều pass; `next start` + `curl` HTTP 200. Gặp và sửa trong lúc làm: lint `react-hooks/refs` (Modal), `set-state-in-effect` (AppShell, STOMP), kiểu trong file test. **Chưa chạy cùng backend thật và chưa mở bằng trình duyệt.** Thêm AD-01..AD-06. Admin Dashboard `IN PROGRESS`. Không đổi `qr-order-backend/`, không đổi schema. AI không commit/push |
| 23/11/2026 | Admin Dashboard Đợt 2 (frontend) - viết mã, kiểm tra tĩnh | Đồng bộ sửa `Field.tsx` của người dùng. Đọc controller/DTO backend để lấy đúng endpoint và quyền (`deny` thay cho `reject`, ADMIN không đọc Bill/đơn). Viết `/reports` (Recharts, CSV, thông báo thiếu `REPORT_VIEW`), `/sessions` (chi tiết, force-close, mở lại), `/operations` (hủy món, Void/hoàn tiền/Bill thay thế), thêm 14 test. `typecheck`, `lint`, `test` 46/46, `build` đều pass; `next start` + `curl` 200. **Chưa chạy cùng backend thật.** Thêm AD-07..AD-10. Không đổi backend, không đổi schema. AI không commit/push |
| 23/11/2026 | Admin Dashboard - đóng gói cuối, đánh dấu `COMPLETED` | Người dùng báo đã kiểm thử Đợt 1 + Đợt 2 trên trình duyệt với backend thật, không còn lỗi. AI: xác nhận workflow `admin-dashboard-ci.yml` giống `customer-web-ci.yml` (chỉ khác tên thư mục; `npm ci`, lint, typecheck, test, build; lọc theo `admin-dashboard/**`), rà danh sách file sẽ commit (không có `.env.local`, `node_modules`, `.next`), thêm script `docs/apply_admin_dashboard_completed.py` ghi mục C3. Không đổi mã nguồn ứng dụng, backend hay schema. AI không commit/push |
| 25/11/2026 | Staff App Đợt 4 - Biên lai hoàn tiền, đóng cưỡng bức phiên, hiển thị WRITTEN_OFF (viết mã, chưa chạy) | Đã đọc `PROJECT_PROGRESS.md` + mã nguồn thực tế (repo đồng bộ vào Project). Viết mã Staff App và test theo mục "Staff App Đợt 4" bên dưới; sửa nhỏ backend theo hướng bổ sung field tùy chọn trong `StaffOrderResponse` (`shortfallAmount`, `writeoffReason`, `writtenOffAt`). **Chưa chạy `flutter analyze`/`flutter test`/Gradle** (sandbox không có Flutter SDK, proxy chặn tải). Đợt 4 `IN PROGRESS` chờ người dùng chạy kiểm tra. Không đổi schema |
| 26/11/2026 | Customer Web - test tự động và CI (đối chiếu hiện trạng) | Đọc mã: `customer-web/` đã có Vitest, 3 file test và `customer-web-ci.yml` (đã commit) nhưng mục C0 còn ghi "CHƯA CÓ". Chạy trên bản sao sạch: `npm ci`, `lint`, `typecheck` 0 lỗi, `test` 61/61, `build` PASS. Cập nhật C0. Không đổi mã nguồn, backend hay schema. Customer Web vẫn `IN PROGRESS` (còn các mục 1-5, 7 chưa kiểm với backend thật). Chưa xác nhận CI trên GitHub |
| 26/11/2026 | VietQR - chuyển khoản, thu ngân xác nhận tay (Backend V4 + Admin + Customer Web + Staff App) | Người dùng chốt: tài khoản nhận tiền lưu ở `restaurant_settings` (V4, Admin cập nhật có `version` + audit); QR hiển thị ở Customer Web (hóa đơn tạm tính) và Staff App (hộp thoại Thu tiền, chọn Chuyển khoản). Viết mã theo mục "VietQR" bên dưới. **Đã chạy được:** V4 trên PostgreSQL 16 (bộ schema 191/191, 10 case V4 mới); Admin: lint/typecheck/52 test/build; Customer Web: lint/typecheck/66 test/build. **Chưa chạy được:** biên dịch Kotlin, Gradle (unit + IT), `flutter analyze`/`flutter test` (sandbox chặn tải Gradle/Maven và không có Flutter SDK). Trạng thái `IN PROGRESS` chờ người dùng chạy. Không sửa V1-V3 |

| 27/11/2026 | **Nghiệm thu cuối - chốt sổ dự án** | Người dùng báo (AI chỉ có báo cáo bằng chữ): kiểm thử thật thành công các nhánh biên còn mở của Customer Web (nhập PIN bàn; `cancel-requests` món đang chế biến + Manager duyệt; tự khóa/đóng phiên `SESSION_CLOSED`; hiển thị và quét VietQR động bằng điện thoại thật qua mạng LAN) và cả 3 workflow GitHub Actions (`backend-ci`, `admin-dashboard-ci`, `customer-web-ci`) xanh. Kết quả: Customer Web (C0), VietQR và toàn dự án chuyển `COMPLETED`. Chưa báo riêng và chỉ phủ bởi test tự động: hết hạn/gia hạn JWT, replay `clientRequestId`, `MAX_PENDING_BATCHES_REACHED`, `PRODUCT_NOT_AVAILABLE`, `/topic/menu`, `429`, reconnect. Viết lại `README.md` gốc làm trang giới thiệu (bản README backend chi tiết vẫn ở `qr-order-backend/README.md`). Không đổi mã nguồn. Còn lại ngoài phạm vi: hardening GĐ8, xem trước QR ở Admin, đối soát chuyển khoản tự động, README `staff_app/` cần cập nhật (còn ghi Đợt 1 `IN PROGRESS`) |
| 01/12/2026 | Ca làm việc & chốt ca tiền mặt - Đợt 1 (Backend) | Người dùng chốt Q1-Q11 + QR chấm công động TOTP. AI viết `V5__add_staff_shifts_and_handover.sql` (shift_templates, staff_shifts, shift_handovers, cột `restaurant_settings.require_shift_checkin_qr`), package `shift/` (template, lịch ca, chấm công, chốt ca, tự tan ca, mã TOTP), `/topic/shifts`, ErrorCode mới, test. Đã chạy trên PostgreSQL 16: `tools/schema-test/run_all.sh` 216/216 PASS (29 bảng). **Chưa biên dịch Kotlin, chưa chạy `.\gradlew.bat build`** (Maven Central bị chặn trong môi trường AI). Người dùng build thật 567/567 PASS sau khi sửa 1 lỗi test `ShiftScheduleIT` (fixture lazy) -> Đợt 1 `COMPLETED` |
| 02/12/2026 | Ca làm việc & chốt ca - Đợt 2 (Admin Dashboard) | Người dùng báo Đợt 1 đã commit lên GitHub (build xanh). AI viết `admin-dashboard/src/features/shifts/` (Mẫu ca `/shifts/templates`, Lịch ca `/shifts` có lưới tuần, xếp ca, xếp hàng loạt, sao chép tuần, hủy/đánh vắng/chỉnh chấm công, ca quá hạn, hộp thoại Mã QR chấm công đếm ngược 30 giây; Phiếu chốt ca `/shifts/handovers` có duyệt/đánh dấu cho Manager), công tắc `requireShiftCheckinQr` ở Cấu hình, thêm thư viện `qrcode` (+`@types/qrcode`). Trên bản sao sạch `npm ci`: `tsc --noEmit`, `eslint`, `vitest` 90/90, `next build` đều PASS. **Chưa chạy với backend thật, chưa mở bằng trình duyệt** -> Đợt 2 `IN PROGRESS` |
| 02/12/2026 | Ca làm việc - vá lỗi `/adjust` (người dùng phát hiện khi test thật Đợt 2) | Lỗi: ca ngày mai vẫn hiện nút Chỉnh chấm công, form mặc định ngày hôm nay, backend cho lưu và chuyển ca tương lai sang `CHECKED_IN`. Vá: backend chặn khi `now < start_at - check-in-early-minutes` (422 `SHIFT_NOT_STARTED_YET`), chặn giờ vào ca sớm hơn cửa sổ mở ca (400 `VALIDATION_FAILED`, trường `checkInAt`), kiểm tra phiếu chốt ca trước các ràng buộc giờ; Admin ẩn nút với ca chưa tới giờ mở ca, form mặc định theo giờ của ca, kiểm tra cửa sổ phía client. Thêm 2 IT `ShiftScheduleIT` và 5 case Vitest. Chưa chạy lại build thật -> chờ người dùng xác nhận |
| 02/12/2026 | Ca làm việc & chốt ca - chốt Đợt 2, bắt đầu Đợt 3 | Người dùng báo bản vá `/adjust` build xanh Backend và Admin Dashboard (95/95), kiểm tra giao diện OK, đã push. Đợt 2 chuyển `COMPLETED`. Bắt đầu Đợt 3 (Staff App Flutter): chưa có mã -> `IN PROGRESS` |
| 02/12/2026 | Ca làm việc & chốt ca - Đợt 3 Staff App (mã đã viết, lịch sử) | Viết feature `shifts` (model, quy tắc, repository, provider, màn Ca của tôi, hộp thoại Vào ca, màn Chốt ca), tab `/shifts`, kênh `/topic/shifts`, test Flutter. AI không có Flutter SDK nên chưa biên dịch/phân tích/chạy: `IN PROGRESS`, chờ người dùng báo kết quả |
| 03/12/2026 | Ca làm việc & chốt ca - nghiệm thu Đợt 3, chốt toàn bộ tính năng | Người dùng báo `flutter analyze` sạch và `flutter test` PASS (sau khi sửa 1 import thừa và 5 test chốt ca lỗi do viewport 800x600), kiểm thử thật trên tablet Android với backend thật đạt, đã push GitHub; chốt không thêm `mobile_scanner`. Đợt 3 và toàn bộ tính năng Ca làm việc & chốt ca: `COMPLETED` |

<!-- STAFF_APP_DOT1:START -->

## Staff App (Flutter) — Đợt 1: nền tảng, xác thực, sơ đồ bàn

**Trạng thái: `COMPLETED`** — (ghi chú 27/11/2026: dòng "CHƯA được xác nhận" dưới đây là nội dung lịch sử; các đợt tiếp theo trên cùng mã nguồn Staff App đã được người dùng chạy `flutter analyze`/`flutter test`/tablet thật và báo đạt ở Đợt 4, nên bao hàm Đợt 1) mã nguồn và test đã viết; `flutter analyze` / `flutter test` / chạy thử trên thiết bị CHƯA được xác nhận (xem mục D) tại thời điểm viết.

### A. Tổng quan
- Thư mục: `staff_app/` (Flutter ≥ 3.24, Dart ≥ 3.5, Riverpod + GoRouter + Dio + stomp_dart_client + flutter_secure_storage).
- Đợt 1: scaffold, lớp mạng + hàng đợi refresh BE-06, STOMP, đăng nhập/khôi phục phiên/đổi mật khẩu/đăng xuất, hiển thị quyền, sơ đồ bàn realtime, chi tiết bàn, xác nhận dọn xong.
- Đợt 2 (`NOT STARTED`): nhận/xác nhận/từ chối đơn, duyệt hủy món, KDS bếp, thu ngân/thanh toán. Các tab tương ứng đang là màn hình giữ chỗ.

### B. Đã triển khai (`COMPLETED` cho tới khi có kết quả analyze/test)
- Mạng: `ApiClient` (2 Dio: có/không interceptor), `AuthInterceptor`, `TokenRefreshCoordinator` + `SingleFlight` (N request 401 đồng thời → đúng 1 `POST /api/v1/auth/refresh`; request đến muộn dùng lại token mới; refresh 401 → đăng xuất; lỗi mạng/5xx → giữ phiên; `ACCOUNT_DISABLED` → đăng xuất ngay).
- Phân tích phong bì `ApiResponse`/`ApiError` → `ApiException` (code, details theo trường, correlationId, Retry-After).
- Lưu trữ: token trong `flutter_secure_storage`; địa chỉ máy chủ trong `shared_preferences`; `API_BASE_URL` mặc định `http://10.0.2.2:8080` qua `--dart-define`, đổi được ở màn đăng nhập (kèm "Kiểm tra kết nối").
- STOMP: kết nối `/ws/websocket`, header `Authorization: Bearer`, làm mới token trước khi nối, tự nối lại có backoff, chỉ subscribe kênh theo vai trò; sự kiện chỉ là tín hiệu làm mới, nối lại thì tải lại bằng REST; STOMP mất kết nối → thăm dò 30 giây.
- UI: đăng nhập, khôi phục phiên, sơ đồ bàn (nhóm khu vực, lọc, tìm không dấu, realtime), chi tiết bàn (PIN, món đã gọi), xác nhận dọn xong (xử lý 409 `CONCURRENT_MODIFICATION`), tài khoản + quyền, đổi mật khẩu; điều hướng theo vai trò; phẳng, tối giản, đủ Loading/Empty/Error/Success.
- API đã tích hợp: `POST /auth/login|refresh|logout`, `GET /auth/me`, `POST /auth/change-password`, `GET /tables/floor-plan`, `PATCH /tables/{id}/status`, `GET /sessions/{id}`, `GET /orders/sessions/{id}`, STOMP `/topic/tables`.
- Database: không thay đổi.

### D. Vấn đề / chưa xác nhận
- Môi trường AI không có Flutter SDK: `flutter analyze`, `flutter test`, build và chạy thiết bị CHƯA chạy. Chỉ đã kiểm tra: `dart format` toàn bộ, `dart analyze` phần Dart thuần, và 43 test Dart thuần (qua bộ chạy thay thế) đều pass. Test Flutter (interceptor Dio, session controller, widget) viết nhưng chưa chạy.
- Chưa thử với backend thật (đăng nhập, STOMP, 401 refresh).

### E. Quyết định kỹ thuật / khác biệt so với mô tả ban đầu (theo mã nguồn backend)
- Xác nhận dọn bàn: `PATCH /api/v1/tables/{id}/status` `{status:"AVAILABLE", version}` (không có endpoint `cleaning-complete`).
- Không có permission `PIN_VIEW`; `tablePin` nằm trong `GET /sessions/{id}` cho STAFF/MANAGER.
- Từ chối yêu cầu hủy món là `/deny` (dùng ở Đợt 2).
- ADMIN không có quyền vận hành → bị từ chối ở Staff App (dùng Admin Dashboard). KITCHEN không truy cập `/tables`.
- Android: cần `INTERNET` và cleartext khi dev (`tools/patch_android.py`).

### F. Việc tiếp theo
1. Chạy `flutter pub get`, `dart fix --apply`, `flutter analyze`, `flutter test`; sửa lỗi nếu có; thử trên emulator với backend thật.
2. Khi đã pass và thử thật: đổi trạng thái Đợt 1 thành `COMPLETED`.
3. Đợt 2: nhận/xác nhận/từ chối đơn, duyệt hủy món, KDS, thu ngân.
<!-- STAFF_APP_DOT1:END -->

<!-- STAFF_APP_DOT2:START -->
## Staff App (Flutter) — Đợt 2: đơn hàng, bếp (KDS), thu ngân

**Trạng thái: `COMPLETED`** — mã nguồn và test đã viết; `flutter analyze` / `flutter test` / chạy thiết bị với backend thật CHƯA được xác nhận (xem mục D). Đổi thành `COMPLETED` bằng tay sau khi đã pass.

### B. Đã triển khai
- Đơn hàng: danh sách đợt chờ xác nhận (`GET /orders/batches/pending`), claim/release/confirm/reject (`POST /orders/batches/{id}/...`, TTL claim ~60s, 409 `BATCH_CLAIMED_BY_OTHER`), từ chối từng món khi xác nhận; món sẵn sàng + `POST /orders/items/{id}/serve`; yêu cầu hủy món `GET /orders/cancel-requests`, `approve`, `deny` (lý do bắt buộc).
- Bếp: `GET /kitchen/items`, `POST /kitchen/items/{id}/status` (PREPARING|READY), `POST /kitchen/items/{id}/reject`.
- Thu ngân: `POST/GET /orders/{orderId}/bill` (giảm giá tùy chọn), `POST /bills/{id}/payments` (idempotent bằng `requestId` UUID), `POST /payments/{id}/confirm`, `GET /payments/{id}/receipt`.
- Hạ tầng: `LiveListController` + `RealtimeReloader` (STOMP + nối lại + thăm dò 30s); `User.has(Permission)` (MANAGER có đủ quyền); router thay 3 màn giữ chỗ.
- Chi tiết bàn: luôn có dòng Mã PIN bàn ("Chưa có PIN").
- Database: không thay đổi.

### D. Vấn đề / chưa xác nhận
- Môi trường AI không có Flutter SDK: `flutter analyze`, `flutter test`, build, chạy thiết bị CHƯA chạy. Chỉ đã kiểm tra: `dart format`, và 51 test Dart thuần (bộ chạy thay thế) pass. Test widget/provider Đợt 2 CHƯA có.
- Chưa thử với backend thật các luồng Đợt 2.

### E. Quyết định kỹ thuật
- Mở đợt = tự claim; đóng mà chưa quyết = release.
- Cổng quyền: sàn = MANAGER/STAFF; bếp = MANAGER/KITCHEN; duyệt hủy = `ITEM_CANCEL_APPROVE`; thu tiền = `PAYMENT_PROCESS`; giảm giá = `BILL_DISCOUNT`.
- Cố ý chưa làm: void/hoàn tiền/mở lại/hóa đơn thay thế (Manager), khách gọi nhân viên, nhân viên gọi món hộ, sửa số lượng, nhân viên hủy trực tiếp.

### F. Việc tiếp theo
1. `flutter pub get`, `dart fix --apply`, `flutter analyze`, `flutter test`; sửa lỗi; thử thật với backend.
2. Viết test widget Đợt 2 nếu cần; sau đó đổi Đợt 2 thành `COMPLETED`.
<!-- STAFF_APP_DOT2:END -->

<!-- STAFF_APP_DOT3:START -->
## Staff App (Flutter) — Đợt 3: hỗ trợ, gọi món hộ, sửa món, hóa đơn Manager

**Trạng thái: `COMPLETED`** — mã nguồn và test đã viết; `flutter analyze` / `flutter test` / chạy thiết bị với backend thật CHƯA được xác nhận (xem mục D). Đổi thành `COMPLETED` bằng tay sau khi đã pass.

### B. Đã triển khai
- Yêu cầu hỗ trợ: `GET /service-calls`, `POST /service-calls/{id}/acknowledge|resolve`, `POST /service-calls` (STAFF gửi `MANAGER_SUPPORT`); tab Hỗ trợ, MANAGER_SUPPORT chỉ Manager thao tác.
- Gọi món hộ: `GET /categories`, `GET /products` (AVAILABLE, phân trang), `GET /products/{id}`, `GET /option-groups/{id}`, `POST /orders/sessions/{id}/batches` (`clientRequestId` idempotent).
- Sửa/hủy món: `PATCH /orders/items/{id}/quantity` (kèm `version`), `POST /orders/items/{id}/cancel` (lý do bắt buộc).
- Hóa đơn Manager: `POST /bills/{id}/void`, `.../void/withdraw`, `POST /orders/{id}/replacement-bill`, `GET /billing/attention`, `POST /bills/{id}/refunds`, `POST /refunds/{id}/confirm`, `GET /bills/{id}/refunds`, `POST /sessions/{id}/reopen`.
- Test: `dot3_domain_test.dart` (Dart thuần), `dot23_screens_test.dart` (widget Đợt 2/3) và các fake mới trong `test/support/fakes.dart`.
- Database: không thay đổi.

### D. Vấn đề / chưa xác nhận
- Môi trường AI không có Flutter SDK: `flutter analyze`, `flutter test`, build, chạy thiết bị CHƯA chạy. Chỉ đã kiểm tra: `dart format`, `dart analyze` phần Dart thuần, và 75 test Dart thuần (bộ chạy thay thế) pass. Test widget (`dot23_screens_test.dart`) viết nhưng chưa chạy.
- Chưa thử với backend thật các luồng Đợt 3.
- Yêu cầu từ người dùng còn mở: hiển thị dòng "Phí dịch vụ"/"VAT" trong Hóa đơn tạm tính của Customer Web (mã Customer Web không có trong phiên làm việc này).

### E. Quyết định kỹ thuật
- Cổng quyền theo backend: Void = `BILL_VOID`; hoàn tiền = `REFUND_RECORD`; mở lại phiên = `PAYMENT_PROCESS` hoặc `SESSION_REOPEN`; hóa đơn thay thế = `BILL_VOID`; MANAGER có đủ quyền mặc định.
- Hóa đơn VOIDED + order OPEN (sau mở lại phiên) → cho tính tiền mới; VOIDED + order LOCKED → chờ hóa đơn thay thế.
- Cố ý chưa làm: phiếu hoàn tiền, đóng cưỡng bức phiên, ghi nhận thất thu, báo cáo.

### F. Việc tiếp theo
1. `flutter pub get`, `dart fix --apply`, `flutter analyze`, `flutter test`; sửa lỗi; thử thật với backend.
2. Khi đã pass và thử thật: đổi Đợt 3 thành `COMPLETED`.
3. Việc còn lại của Staff App: phiếu hoàn tiền, đóng cưỡng bức phiên, ghi nhận thất thu; sửa Customer Web (phí dịch vụ).
<!-- STAFF_APP_DOT3:END -->

<!-- STAFF_APP_DOT4:START -->
## Staff App (Flutter) — Đợt 4: biên lai hoàn tiền, đóng cưỡng bức phiên, thất thu

**Trạng thái: `COMPLETED`** (26/11/2026) — người dùng báo: Gradle build PASS, `flutter analyze` 0 issue, `flutter test` PASS, và đã thử trên tablet Android với backend thật đủ 5 kịch bản (kết quả do người dùng báo bằng chữ). Lỗi analyze lần đầu: field `receipt` của `FakeBillingRepository` trùng tên phương thức `receipt` (đã đổi thành `refundReceiptResult`).

### B. Đã triển khai
- Biên lai hoàn tiền: `GET /api/v1/refunds/{id}/receipt` (`RF-YYYYMMDD-NNNN`, chỉ hoàn SUCCESS; 409 `RECEIPT_NOT_AVAILABLE` hiển thị thông báo, không có Thử lại). Hộp thoại `refund_receipt_dialog.dart`; mục lịch sử hoàn tiền `refund_history_section.dart` (nút "Xem biên lai" chỉ với giao dịch SUCCESS có biên lai) gắn trong Thu ngân.
- Đóng cưỡng bức phiên: `POST /api/v1/sessions/{id}/force-close {reason, version?}`, quyền `SESSION_FORCE_CLOSE` (MANAGER mặc định). Lý do bắt buộc (cắt khoảng trắng, tối đa 1000 ký tự) + lý do gợi ý. Lỗi: `BILL_VOID_PENDING` và `PENDING_PAYMENT_EXISTS` giữ hộp thoại mở, giữ lý do, có "Mở màn Thu ngân" và "Thử lại"; phiên đã đổi/kết thúc và 403 chỉ cho đóng hộp thoại.
- Thất thu: `WriteOffCard` hiển thị trạng thái `WRITTEN_OFF` và số tiền thất thu trên Thu ngân (có và không có Bill), chi tiết bàn đang dọn (`EndedSessionSection`, lấy phiên vừa kết thúc qua `GET /sessions?tableId&status=CLOSED,FORCE_CLOSED&size=1`). Thất thu = `totalAmount - paidAmount` của Bill; ưu tiên số liệu máy chủ nếu có.
- Backend (bổ sung, tương thích ngược): `StaffOrderResponse` thêm `shortfallAmount`, `writeoffReason`, `writtenOffAt` (`OrderDtos.kt`, `OrderQueryService.kt`).
- File Staff App mới: `billing/domain/write_off.dart`, `billing/presentation/{refund_receipt_dialog,refund_history_section,write_off_card}.dart`, `tables/domain/force_close_policy.dart`, `tables/presentation/{force_close_dialog,ended_session_section}.dart`. File sửa: `api_paths.dart`, `api_exception.dart`, `order_models.dart`, `billing_models.dart`, `billing_repository.dart`, `billing_providers.dart`, `cashier_sheet.dart`, `table_models.dart`, `tables_repository.dart`, `floor_plan_controller.dart`, `table_detail_sheet.dart`.
- Test: `test/features/dot4_domain_test.dart` (Dart thuần), `test/features/dot4_screens_test.dart` (widget: hộp thoại đóng cưỡng bức, biên lai, lịch sử hoàn tiền, thẻ thất thu, kết quả phiên vừa đóng, Thu ngân WRITTEN_OFF, chi tiết bàn); fake mới trong `test/support/fakes.dart`.
- Database: không thay đổi. Báo cáo doanh thu giữ nguyên trên Admin Dashboard.

### D. Vấn đề / chưa xác nhận
- Sandbox AI không có Flutter/Dart SDK: chưa biên dịch, chưa chạy test (chỉ rà soát tay tên hàm, chuỗi UI và chữ ký giữa test và mã).
- Thay đổi backend `StaffOrderResponse` chưa chạy Gradle/IT; cần `.\gradlew.bat build`.
- Chưa thử với backend thật: đóng cưỡng bức khi còn Bill VOID_PENDING/Payment PENDING, hiển thị thất thu.

### E. Quyết định kỹ thuật
- Sau đóng cưỡng bức, sơ đồ bàn mất `activeSession`; lấy phiên vừa kết thúc qua danh sách phiên theo bàn.
- Số tiền thất thu ưu tiên giá trị máy chủ (`shortfallAmount`), dự phòng suy ra từ Bill; không có số liệu thì hiển thị "Chưa có số liệu", không hiển thị 0 đ.
- `WRITTEN_OFF` là trạng thái cuối, không thu thêm/hoàn/sửa, không tính doanh thu.

### F. Việc tiếp theo
1. `flutter pub get`, `dart fix --apply`, `flutter analyze`, `flutter test`; `.\gradlew.bat build`; sửa lỗi nếu có.
2. Thử thật với backend các kịch bản trong mục D, rồi đổi Đợt 4 thành `COMPLETED`.
3. Phần 2: Vitest + `.github/workflows/customer-web-ci.yml` cho `customer-web/`; sau đó VietQR.
<!-- STAFF_APP_DOT4:END -->

<!-- VIETQR:START -->
## VietQR - chuyển khoản, thu ngân xác nhận tay

**Trạng thái: `COMPLETED`** (26/11/2026 người dùng nghiệm thu từng phần; chốt 27/11/2026) — người dùng báo: Gradle build PASS, `flutter analyze` sạch, `flutter test` PASS, Admin/Customer lint-typecheck-test-build xanh, thử thật bằng Docker Compose, quét QR bằng app ngân hàng đúng số tiền/nội dung, và quét VietQR động trên điện thoại thật qua LAN (27/11/2026); 3/3 CI xanh. AI chỉ có báo cáo bằng chữ.

### B. Đã triển khai
- **Database:** `V4__add_bank_transfer_settings.sql`: `restaurant_settings` thêm `bank_bin` (6 chữ số), `bank_account_no` (6-19 chữ số), `bank_account_name` (≤100). CHECK: đủ cả ba hoặc cùng NULL. Không sửa V1-V3.
- **Backend:** `RestaurantSettings` (+3 trường), `SettingsDtos`/`RestaurantSettingsService` (`bankBin`, `bankAccountNo`, `bankAccountName`, `bankConfigured`; validate đủ ba hoặc trống cả ba, chuỗi rỗng = null; audit `SETTINGS_CHANGED`), mới `billing/service/BankTransferQr.kt` (`VietQrProperties`, `BankTransferInfo`, `VietQrLinks`, `BankTransferFactory`), `BillResponse` và `GuestBillResponse` thêm `bankTransfer` (chỉ khi Bill `ACTIVE`, còn tiền phải thu, đã cấu hình ngân hàng), `application.yml` (`app.vietqr.*`, env `VIETQR_IMAGE_BASE_URL`, `VIETQR_TEMPLATE`), `.env.example`, README.
- **Admin Dashboard:** mục "Tài khoản nhận tiền (VietQR)" ở `/settings` (BIN, số tài khoản, tên; bỏ khoảng trắng; đủ ba hoặc trống cả ba).
- **Customer Web:** `BankTransferCard` trong `/service` (ảnh QR, số tiền, chủ tài khoản, số tài khoản, nội dung; nút Chép; ảnh lỗi vẫn còn thông tin chuyển khoản thủ công); `toBankTransfer` chỉ nhận URL http(s).
- **Staff App:** `BankTransferInfo` (+ `imageUrlFor(amount)` chỉ thay tham số `amount`), `BankTransferQr`, hộp thoại Thu tiền hiện QR khi chọn Chuyển khoản; QR đổi theo số tiền đang nhập (thu một phần); chưa cấu hình thì có thông báo, vẫn ghi nhận thủ công. Thu ngân vẫn bấm xác nhận nhận tiền như cũ.
- **Test:** Backend `BankTransferQrTest` (unit), `RestaurantSettingsRulesTest` (+3), `RestaurantSettingsIT` (+3), `BillingFlowIT` (+1), cập nhật `ProductionMigrationIT`/`DevMigrationAndSchemaIT` (V4), `DbCleaner`; schema `test_schema.py` (+10 case V4) và `run_all.sh`. Admin `validateSettings.test.ts` (+6). Customer `types.test.ts` (+5). Staff `test/features/vietqr_test.dart`.

### D. Vấn đề / chưa xác nhận
- **Cập nhật 27/11/2026 (người dùng báo):** mục "Chưa chạy" và "Chưa kiểm chứng QR quét được" bên dưới đã được giải quyết (Gradle, Flutter, backend thật, app ngân hàng thật, điện thoại thật qua LAN). Giữ nguyên bên dưới làm lịch sử.
- **Đã chạy (AI, 26/11/2026):** V4 trên PostgreSQL 16 (production V1→V3→V4 và dev V1→V2→V3→V4): `tools/schema-test/run_all.sh` 191/191 PASS. Admin: lint, typecheck, 52/52 test, build PASS. Customer Web: lint, typecheck, 66/66 test, build PASS.
- **Chưa chạy:** biên dịch Kotlin, `.\gradlew.bat build` (unit + IT mới), `flutter analyze`, `flutter test`; chưa thử với backend thật và ảnh `img.vietqr.io` thật.
- Số tài khoản nhận tiền được ghi trong `audit_log` khi đổi cấu hình (giá trị cũ/mới); cân nhắc nếu coi là nhạy cảm.
- Ảnh QR tải từ `img.vietqr.io` (dịch vụ ngoài): khách/thu ngân cần có Internet; ảnh lỗi vẫn có thông tin chuyển khoản thủ công. Chưa kiểm chứng QR quét được bằng app ngân hàng thật.
- Admin chưa có xem trước QR. PUT `/settings` thay thế toàn bộ: client cũ không gửi 3 trường ngân hàng sẽ xóa cấu hình ngân hàng.

### E. Quyết định kỹ thuật
- Tài khoản nhận tiền lưu DB (Admin cập nhật), không biến môi trường. Backend dựng sẵn `qrImageUrl` (một nơi duy nhất); Staff App chỉ thay `amount` khi thu một phần.
- Nội dung chuyển khoản = số hóa đơn (`BILL-...`). QR chỉ cho Bill `ACTIVE`; không đối soát tự động.
- Không thêm thư viện mới (ảnh qua `<img>` / `Image.network`).

### F. Việc tiếp theo
**Đã xong (27/11/2026):** các bước dưới đây đã được người dùng thực hiện và báo kết quả đạt. Việc còn lại (không chặn): xem trước QR ở Admin (người dùng báo chưa cần); đối soát chuyển khoản tự động (ngoài phạm vi).

1. ~~Chạy `.\gradlew.bat build`, `cd staff_app && flutter analyze && flutter test`; sửa lỗi nếu có.~~ Đã xong.
2. ~~Thử thật~~ (đã xong): cấu hình ngân hàng ở Admin; Customer Web hiện QR khi có Bill; Staff chọn Chuyển khoản, thu một phần, thu đủ (QR biến mất); chưa cấu hình thì không có QR; quét thử bằng app ngân hàng.
<!-- VIETQR:END -->

<!-- SHIFT:START -->
## Ca làm việc & chốt ca tiền mặt (Shift Scheduling & Cash Handover)

**Trạng thái tổng: `COMPLETED`** (03/12/2026; trước đó `IN PROGRESS` từ 01/12/2026). **Đợt 1 (Database + Backend + test): `COMPLETED`** - người dùng báo (01/12/2026) `.\gradlew.bat build` xanh, 567/567 test PASS (lần chạy đầu 401 lỗi do quên bật Docker Desktop; sau đó còn 1 lỗi test `ShiftScheduleIT` do fixture `lazy`, đã sửa và chạy lại ổn). AI chỉ có báo cáo bằng chữ. **Đợt 2 (Admin Dashboard + Vitest): `COMPLETED`** (02/12/2026) - người dùng báo đã test trên giao diện với backend thật, Backend `.\gradlew.bat build` xanh, Admin Dashboard 95/95 test PASS, đã push GitHub (AI chỉ có báo cáo bằng chữ). **Đợt 3 (Staff App Flutter + Flutter test): `COMPLETED`** (03/12/2026) - người dùng báo `flutter analyze` sạch, `flutter test` PASS toàn bộ, đã kiểm thử thật trên tablet Android với backend thật (vào ca có/không mã QR động 30 giây; thu ngân vào ca, thu tiền, chốt ca tính đúng doanh thu và chênh lệch; ra ca thường; realtime `/topic/shifts`; Manager duyệt phiếu trên Admin Dashboard), đã push GitHub (AI chỉ có báo cáo bằng chữ).

### B. Đã triển khai (Đợt 1)
- **Database:** `V5__add_staff_shifts_and_handover.sql` (không sửa V1-V4): `shift_templates`, `staff_shifts` (EXCLUDE gist chống chồng ca, CHECK trạng thái/mốc vào-ra/hủy), `shift_handovers` (CHECK công thức `expected_cash`, `variance`; trigger `fn_shift_handover_guard` chặn sửa số liệu, APPROVED là cuối, FLAGGED -> APPROVED một lần), trigger chặn xóa cứng, `restaurant_settings.require_shift_checkin_qr`. Cần extension `btree_gist`.
- **Backend:** package `shift/` (`config`, `domain`, `dto`, `event`, `repository`, `service`, `api`), `notification/shift/ShiftTopicNotifier`, `StompTopicAuthorizer` (+`/topic/shifts`), `DatabaseErrorTranslator` (SQLSTATE 23P01), `ErrorCode` mới, `RestaurantSettings` (+cờ), `application.yml` (`app.shift.*`, env `SHIFT_*`), `.env.example`.
- **API:** `/api/v1/shift-templates` (GET, POST, PUT `/{id}`, POST `/{id}/active`); `/api/v1/shifts` (GET, `/assignable-staff`, `/overdue`, `/checkin-qr`, POST, `/bulk`, `/copy-week`, PUT `/{id}`, `/{id}/cancel|mark-absent|adjust`, `/my`, `/{id}/check-in|check-out`); `/api/v1/shifts/{id}/handover-preview`, `/shifts/{id}/handover`; `/api/v1/shift-handovers` (+`/{id}`, `/{id}/approve|flag`).
- **Test:** unit `ShiftCheckinCodeTest` (vector RFC 6238), `ShiftTimesTest`; IT `ShiftTemplateIT`, `ShiftScheduleIT`, `ShiftAttendanceIT`, `ShiftHandoverIT`, `ShiftAutoCloseIT`; cập nhật `ProductionMigrationIT`, `DevMigrationAndSchemaIT` (V5, 29 bảng, 48 trigger), `DbCleaner`, `ErrorCodeCoverageTest`, `StompTopicAuthorizerTest`, `DatabaseErrorTranslatorTest`, `RestaurantSettingsIT`; schema `test_schema.py` (+25 case V5) và `run_all.sh`.

### C. Đợt 2 - Admin Dashboard (`COMPLETED`, 02/12/2026; trước đó `IN PROGRESS`)
- **Đã có mã:** `features/shifts/` (`shiftUtils.ts`, `api.ts`, `TemplatesPage`, `SchedulePage`, `ShiftModals`, `CheckinQrModal`, `HandoversPage`); route `/shifts`, `/shifts/templates`, `/shifts/handovers` (ADMIN, MANAGER); mục điều hướng mới; `SettingsPage` thêm công tắc "Yêu cầu mã chấm công tại quầy khi Vào ca"; `types.ts` (+ kiểu ca/phiếu, `requireShiftCheckinQr`); `access.ts` (`ACCESS.shifts`, `canReviewHandover`: chỉ MANAGER duyệt); `AppShell` (đánh dấu mục điều hướng khớp dài nhất).
- **Thư viện mới:** `qrcode` (+ `@types/qrcode`) để vẽ QR chấm công phía client (nội dung `QRORDER-CHECKIN:<6 số>`). Không đổi thư viện cốt lõi khác.
- **Đã chạy (AI, bản sao sạch `npm ci`):** `tsc --noEmit` PASS, `eslint` sạch, `vitest` 90/90 PASS (thêm `shiftUtils.test.ts`, case cờ trong `validateSettings.test.ts`, case ca/duyệt trong `access.test.ts`), `next build` PASS (15 route). **Chưa chạy:** với backend thật, trên trình duyệt.
- **Lỗi phát hiện khi test thật (người dùng, 02/12/2026) - đã vá và được người dùng xác nhận (build xanh, kiểm tra giao diện OK, 02/12/2026):** `/adjust` cho phép chỉnh chấm công ca tương lai (ca ngày mai thành `CHECKED_IN`). Nguyên nhân gốc: `adjust` chỉ kiểm tra giờ vào không ở tương lai chứ không kiểm tra ca đã tới cửa sổ mở ca; UI không ẩn nút và mặc định ô giờ theo hôm nay. Quy tắc mới: `/adjust` chỉ khi `now >= start_at - app.shift.check-in-early-minutes` (422 `SHIFT_NOT_STARTED_YET`), `check_in_at` không sớm hơn cửa sổ mở ca; ca tương lai đổi giờ bằng `PUT /shifts/{id}`. Dữ liệu dev bị ảnh hưởng (ca tương lai đã bị chuyển `CHECKED_IN`) cần sửa tay bằng SQL, xem báo cáo.
- **Chưa có:** test component (dự án chưa dùng Testing Library); realtime `/topic/shifts` ở Admin (dùng polling 30 giây, giống ADMIN ở các trang khác).

### C2. Đợt 3 - Staff App Flutter (`COMPLETED`, 03/12/2026; trước đó `IN PROGRESS`)
- **Đã có mã:** feature `lib/features/shifts/` - `domain/{shift_models,shift_rules}.dart`, `data/shifts_repository.dart`, `application/shift_providers.dart` (`MyShiftsController` tự làm mới theo `/topic/shifts`, đo lệch đồng hồ theo `serverTime`), `presentation/{my_shifts_screen,check_in_dialog,handover_screen}.dart`. Tab mới `AppTab.shifts` (`/shifts`, "Ca làm") cho STAFF, KITCHEN, MANAGER (thứ tự nhánh router vẫn khớp `AppTab.values`). Sửa: `api_paths.dart` (+5 đường dẫn ca), `realtime_message.dart` (+`StompTopics.shifts`, mọi vai trò vận hành nghe), `app_config.dart` (+`shiftCheckInEarlyMinutes` chỉ để gợi ý UI, `shiftClockTick`), `core_providers.dart` (+`shiftsRepositoryProvider`), `nav_access.dart`, `shell_scaffold.dart`, `router.dart`.
- **Luồng:** "Ca của tôi" (hôm qua -> +7 ngày); Vào ca (thu ngân nhập `openingCash`, gợi ý `suggestedOpeningCash`; khi `requireCheckinCode` nhập mã 6 số hoặc dán `QRORDER-CHECKIN:<mã>`); Ra ca thường (không thu ngân); thu ngân chỉ có "Chốt ca & ra ca": xem số liệu tạm tính, nhập tiền đếm được, thấy thừa/thiếu ngay, `requestId` sinh một lần cho màn hình (nộp lại sau lỗi mạng không trùng); chặn nộp khi còn giao dịch PENDING. Đủ 4 trạng thái Loading/Empty/Error/Success.
- **Test:** `test/features/shifts_domain_test.dart` (parse JSON, `ShiftRules`, đường dẫn API), `test/features/shifts_screens_test.dart` (màn Ca của tôi, hộp thoại Vào ca, màn Chốt ca, realtime); cập nhật `auth_models_test` (tab), `tables_domain_test` (kênh STOMP), `router_redirect_test` (`/shifts`); `support/fakes.dart` (+`FakeShiftsRepository`, fixture ca).
- **Kết quả kiểm chứng (người dùng báo 03/12/2026):** `flutter analyze` sạch (đã bỏ 1 import thừa ở `handover_screen.dart`); `flutter test` ban đầu 235 PASS / 5 FAIL do test chốt ca chạy trên màn 800x600 mặc định (nút Nộp nằm ngoài vùng dựng của `ListView`) - sửa test bằng cách đặt màn 800x1800, sau đó PASS toàn bộ. Thử thật trên tablet Android với backend thật: đạt.
- **Quyết định (người dùng chốt 03/12/2026):** KHÔNG thêm `mobile_scanner`; giữ cách nhập mã 6 số hoặc dán payload `QRORDER-CHECKIN:<mã>` để tránh quyền Camera và giữ app gọn. Không còn việc tồn đọng cho tính năng này.

### D. Vấn đề / chưa xác nhận
- **Cập nhật 01/12/2026 (người dùng báo):** build thật 567/567 PASS; mục "Chưa chạy" ban đầu (biên dịch Kotlin, `.\gradlew.bat build`) đã được giải quyết. Giữ làm lịch sử.
- **Chưa chạy (AI, ban đầu):** biên dịch Kotlin, `.\gradlew.bat build` (484 test cũ + test mới). Mã Spring/JPA và IT viết tay, chưa kiểm chứng.
- **Đã chạy (AI, 01/12/2026):** V5 trên PostgreSQL 16 (production V1->V3->V4->V5 và dev V1->V5): `tools/schema-test/run_all.sh` 216/216 PASS.
- Race: giao dịch thanh toán bắt đầu trước giao dịch chốt ca nhưng commit sau có thể không thuộc ca nào.
- MANAGER đang trong ca cũng phải nộp phiếu chốt ca (coi như có PAYMENT_PROCESS ngầm).
- `btree_gist` có thể không bật được trên một số dịch vụ PostgreSQL quản lý (Supabase/Neon): kiểm tra trước khi triển khai.
- `adjust` bị chặn khi ca đã có phiếu chốt ca mà đổi giờ vào/ra. Mốc `to` của cửa sổ chốt ca là thời điểm bắt đầu giao dịch (`DbClock.now()`).

### E. Quyết định kỹ thuật
- Q1-Q11 (người dùng chốt 01/12/2026): ADMIN/MANAGER quản lý lịch; chỉ MANAGER duyệt/đánh dấu phiếu, không tự duyệt; vào ca từ 30 phút trước giờ bắt đầu tới hết ca; tự tan ca 120 phút sau giờ kết thúc (trừ thu ngân), không tự đánh vắng; doanh thu phiếu = payment SUCCESS do thu ngân xác nhận trong [check_in, lúc nộp] trừ hoàn tiền mặt; thu ngân phải nộp phiếu để ra ca; nhiều ca/ngày không chồng giờ; thao tác lô all-or-nothing; APPROVED là cuối.
- QR chấm công động: TOTP RFC 6238 (HMAC-SHA256, 30 giây, 6 số), khóa suy ra từ `QR_TOKEN_SECRET`, bật bằng `require_shift_checkin_qr`; chống đoán mã bằng `JoinRateLimiter`.

### F. Việc tiếp theo
1. ~~Chạy `.\gradlew.bat build`~~ Đã xong (567/567 PASS, người dùng báo 01/12/2026).
2. Đợt 2: người dùng chạy `cd admin-dashboard && npm ci && npm run typecheck && npm run lint && npm test && npm run build`, rồi thử thật với backend (mẫu ca, xếp ca, xếp hàng loạt, sao chép tuần, hủy/đánh vắng/chỉnh chấm công, QR chấm công, duyệt phiếu) và báo kết quả.
3. ~~Đợt 3~~ Đã xong (03/12/2026): `flutter analyze` và `flutter test` đạt, thử thật trên tablet Android đạt, đã push. Việc còn lại của tính năng: không có (chỉ các lưu ý triển khai ở mục D: `btree_gist` trên Postgres quản lý, race giao dịch/chốt ca).
<!-- SHIFT:END -->
