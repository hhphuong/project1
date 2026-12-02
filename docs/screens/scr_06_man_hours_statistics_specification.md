# Technical Specification: SCR-06 Man-Hours Statistics (`工数集計`)

## 1. Overview & Scope

* **Screen ID:** `SCR-06` (`工数集計` – Thống kê công sức / Man-hours)
* **Target Role:** `MANAGER` only (Người dùng role `STAFF` không có quyền truy cập; chặn cả trên Router FE lẫn `@PreAuthorize` / kiểm tra quyền ở BE).
* **Functional Requirements Covered (Items 11.1 – 11.10):**
  * `11.1`: Lựa chọn kỳ thống kê (`対象年月` – Tháng/Năm).
  * `11.2`: Lọc theo phòng ban (`部署` – mặc định `全社` / Toàn công ty).
  * `11.3`: Tìm kiếm/lọc theo tài khoản nhân viên (`アカウント`) có ràng buộc phụ thuộc hai chiều với Phòng ban.
  * `11.4`: Tự động truy vấn và hiển thị kết quả thống kê ngay khi mở màn hình và mỗi khi thay đổi điều kiện lọc (không sử dụng nút `表示`).
  * `11.5`: Chế độ **Tổng hợp 1** (`プロジェクト・作業` – Dự án - Công việc).
  * `11.6`: Chế độ **Tổng hợp 2** (`部門・作業` – Phòng ban - Công việc).
  * `11.7`: Chế độ **Tổng hợp 3** (`部門・プロジェクト` – Phòng ban - Dự án).
  * `11.8`: Chuyển đổi giữa 3 chế độ tổng hợp trên cùng một màn hình.
  * `11.9`: Phân trang kết quả thống kê (`20` bản ghi/trang).
  * `11.10`: **Chỉ hiển thị nút UI `CSV出力` (Xuất CSV)** — chưa xử lý logic tải file (được giao cho thành viên khác phụ trách).

## 2. UI/UX & Business Rules (`SCR-06`)

### 2.1. Filter Bar & Two-Way Dependent Selection (`11.1`, `11.2`, `11.3`, `11.4`)

* **Layout:** Một hàng ngang trên cùng thẻ nội dung trắng, gồm 3 bộ lọc (bỏ nút `表示` bên phải so với bản wireframe gốc):
  1. **`対象年月` (Kỳ thống kê):** Dropdown/Month-picker định dạng `YYYY年MM月` (giá trị API: `YYYY-MM`).
     * *Default:* Tháng/năm hiện tại theo múi giờ hệ thống (`Asia/Ho_Chi_Minh`).
  2. **`部署` (Phòng ban):** Dropdown gồm tùy chọn đầu tiên `全社` (value: `null` / empty – Toàn công ty) và danh sách các phòng ban đang hoạt động (`departmentCode` / `departmentName`).
     * *Default:* `全社` (Tất cả phòng ban).
  3. **`アカウント` (Tài khoản nhân viên):** Dropdown có thể tìm kiếm (searchable select) hiển thị `userName` (hoặc `userName - fullname`), luôn có tùy chọn đầu tiên là **`すべて`** (Tất cả / giá trị `null`).
     * *Default:* `すべて` (`null` – tất cả nhân viên).

* **Quy tắc đồng bộ hai chiều giữa `部署` (Phòng ban) và `アカウント` (Nhân viên) (`11.3`):**
  * **Cả 2 dropdown luôn ở trạng thái mở (enabled):** Tuyệt đối không disable dropdown `部署` sau khi người dùng đã chọn `アカウント`, để Manager có thể bắt đầu đợt tìm kiếm mới bất cứ lúc nào.
  * **Dropdown `アカウント` luôn có tùy chọn mặc định trên cùng là `すべて` (giá trị `null`):** Cho phép người dùng xóa lựa chọn nhân viên hiện tại để xem tổng hợp của cả phòng ban hoặc toàn công ty.
  * **Khi người dùng chủ động thay đổi `部署` (Phòng ban):**
    * Cập nhật danh sách option của `アカウント` chỉ gồm nhân viên thuộc phòng ban vừa chọn (hoặc hiển thị lại toàn bộ nhân viên công ty nếu chọn `全社`).
    * Reset giá trị đang chọn của `アカウント` về `null` (`すべて`) để bắt đầu đợt lọc mới.
    * Tự động reset `page = 1` và gọi API tải lại bảng với `departmentId` mới và `userId = null`.
  * **Khi người dùng chủ động thay đổi `アカウント` (Nhân viên):**
    * Nếu chọn `userId != null`: Tự động cập nhật `部署` sang `departmentId` tương ứng của nhân viên đó (cập nhật ngầm state, **không** kích hoạt lại sự kiện reset `アカウント`), đồng thời thu hẹp danh sách option của `アカウント` theo phòng ban đó, rồi gọi API tải lại bảng với `departmentId` và `userId` (`page = 1`).
    * Nếu chọn lại `すべて` (`userId = null`): Giữ nguyên `部署` đang chọn hiện tại, và gọi API tải lại bảng theo `departmentId` hiện tại với `userId = null` (`page = 1`).

* **Auto-Refresh Behavior (`11.4`):**
  * Khi mở màn hình lần đầu: tự động gọi API lấy dữ liệu mặc định (`month = currentMonth`, `departmentId = null`, `userId = null`, `mode = PROJECT_TASK`, `page = 1`, `size = 20`).
  * Mỗi khi người dùng thay đổi `対象年月`, `部署`, `アカウント` hoặc chuyển tab tổng hợp: tự động reset `page = 1` và gọi lại API cập nhật bảng ngay lập tức.

### 2.2. Aggregation Modes & Table Columns (`11.5`, `11.6`, `11.7`, `11.8`)

Thanh chuyển đổi gồm 3 nút pill/tab bên trái và nút `CSV出力` bên phải:

| Tab Label (JP) | Mode Key | Cột 1 | Cột 2 | Cột 3 | Cột 4 | Cột 5 (Căn phải) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`プロジェクト・作業`** (Tổng hợp 1) | `PROJECT_TASK` | `プロジェクト` (`projectCode`) | `プロジェクト名` (`projectName`) | `作業` (`taskCode`) | `作業名` (`taskName`) | `合計時間` (`HH:mm`) |
| **`部門・作業`** (Tổng hợp 2) | `DEPARTMENT_TASK` | `部門` (`departmentCode`) | `部門名` (`departmentName`) | `作業` (`taskCode`) | `作業名` (`taskName`) | `合計時間` (`HH:mm`) |
| **`部門・プロジェクト`** (Tổng hợp 3) | `DEPARTMENT_PROJECT` | `部門` (`departmentCode`) | `部門名` (`departmentName`) | `プロジェクト` (`projectCode`) | `プロジェクト名` (`projectName`) | `合計時間` (`HH:mm`) |

* **Quy tắc tính toán & định dạng thời gian:**
  * Nguồn dữ liệu: tổng hợp `effort_minutes` từ bảng `daily_log_details` nối với `daily_logs` (chỉ tính bản ghi có `deleted_at IS NULL` ở cả `daily_logs`, `daily_log_details`, `users`, `departments`, `projects`, `tasks`).
  * Mỗi record trong `daily_log_details` đều lưu theo bội số **10 phút**, do đó tổng hợp luôn đảm bảo đơn vị 10 phút.
  * Định dạng hiển thị cột `合計時間` và hàng `合計`: **`HH:mm`** (ví dụ `120:00`, `260:00` — lưu ý tổng giờ có thể vượt quá `24:00`, tuyệt đối không dùng `LocalTime` để format vì sẽ bị tràn về 0 sau 24h; tính bằng `String.format("%02d:%02d", totalMinutes / 60, totalMinutes % 60)`).
  * **Dòng tổng cộng (`合計`):**
    * Hiển thị tổng thời gian của **toàn bộ kết quả khớp bộ lọc** (không chỉ tổng của 20 dòng trên trang hiện tại).
    * Nền xanh nhạt (`#EEF5FC`), chữ đậm, đặt cố định ở **hàng đầu ngay trên header cột** để Manager nhìn thấy ngay con số tổng kể cả khi bảng dài 20 dòng.
  * **Sắp xếp mặc định:** Tăng dần theo mã cột 1 (`primaryCode ASC`), sau đó tăng dần theo mã cột 3 (`secondaryCode ASC`).

### 2.3. Pagination (`11.9`)

* **Page Size:** **`20` records / page** (cố định mặc định `size = 20`, có thể hỗ trợ thêm selector `10 / 20 / 50` ở góc dưới nếu muốn).
* **UI Controls:** Hiển thị ở giữa phía dưới bảng gồm nút trang trước (`<`), các số trang (`1`, `2`, `3`...) với trang hiện tại tô nền xanh đậm (`#0055A0`), và nút trang sau (`>`). Nếu `totalElements == 0` thì ẩn thanh phân trang và hiển thị trạng thái trống (`データがありません`).

### 2.4. CSV Export Button (`11.10` – UI Only)

* Hiển thị nút **`CSV出力`** có icon download ở góc phải cùng hàng với thanh chuyển tab chế độ tổng hợp.
* **Phạm vi hiện tại:** Chỉ dựng giao diện button chuẩn style (`variant="secondary"` / outline), khi click có thể hiển thị thông báo toast nhẹ (ví dụ: `"CSV出力機能は現在準備中です"`) hoặc để handler trống `@click="handleExportCsv"` kèm comment `// TODO: Assigned to another team member` để đồng đội dễ gắn API/logic Shift-JIS vào sau.

## 3. Backend API Specification (Spring Boot)

### 3.1. Filter Metadata API (For Dependent Dropdowns)

Kiểm tra `ReportFilterController` / `ReportFilterServiceImpl` hiện có trong dự án:

* **Endpoint:** `GET /api/v1/reports/filters`
* **Authorization:** `MANAGER` only.
* **Response Data:** Trả về danh sách phòng ban active (`departments: [{ departmentId, departmentCode, departmentName }]`) và danh sách nhân viên active kèm `departmentId` (`users: [{ userId, userName, fullname, departmentId }]`) để Frontend thực hiện lọc phụ thuộc hai chiều ngay trên client mà không tốn thêm round-trip API.

### 3.2. Man-Hours Aggregation API

* **Endpoint:** `GET /api/v1/reports/man-hours`
* **Authorization:** `MANAGER` only (`403 FORBIDDEN_ACCESS` nếu user không phải Manager).
* **Query Parameters:**
  * `month` (optional, `String`, format `YYYY-MM`): Mặc định là tháng hiện tại theo `Asia/Ho_Chi_Minh`. Validate định dạng `^\d{4}-(0[1-9]|1[0-2])$` (`400 VALIDATION_ERROR` nếu sai).
  * `departmentId` (optional, `Long`): `null` = Toàn công ty (`全社`).
  * `userId` (optional, `Long`): `null` = Tất cả nhân viên.
  * `mode` (optional, `String`, default `PROJECT_TASK`): Enum `PROJECT_TASK` | `DEPARTMENT_TASK` | `DEPARTMENT_PROJECT` (`400 VALIDATION_ERROR` nếu giá trị ngoài danh sách).
  * `page` (optional, `Integer`, default `1`): Trang hiện tại (`>= 1`).
  * `size` (optional, `Integer`, default `20`): Số bản ghi mỗi trang (`1 <= size <= 100`).

* **Response Payload (`200 OK`):**

```json
{
  "success": true,
  "data": {
    "yearMonth": "2025-04",
    "mode": "PROJECT_TASK",
    "totalMinutes": 15600,
    "totalFormatted": "260:00",
    "items": [
      {
        "primaryCode": "P001",
        "primaryName": "Project A",
        "secondaryCode": "C001",
        "secondaryName": "Coding",
        "totalMinutes": 7200,
        "totalFormatted": "120:00"
      }
    ],
    "pagination": {
      "page": 1,
      "size": 20,
      "totalElements": 3,
      "totalPages": 1
    }
  }
}
```

* **Query Logic theo `mode`:**
  * `PROJECT_TASK`: Group by `p.projectId, p.projectCode, p.projectName, t.taskId, t.taskCode, t.taskName`, Order by `p.projectCode ASC, t.taskCode ASC`.
  * `DEPARTMENT_TASK`: Group by `d.departmentId, d.departmentCode, d.departmentName, t.taskId, t.taskCode, t.taskName` (join `User u` từ `DailyLog.userId` và `Department d` từ `u.departmentId`), Order by `d.departmentCode ASC, t.taskCode ASC`.
  * `DEPARTMENT_PROJECT`: Group by `d.departmentId, d.departmentCode, d.departmentName, p.projectId, p.projectCode, p.projectName`, Order by `d.departmentCode ASC, p.projectCode ASC`.
  * Filter chung cho cả 3 query: `dl.workDate BETWEEN :firstDayOfMonth AND :lastDayOfMonth`, `(:departmentId IS NULL OR u.departmentId = :departmentId)`, `(:userId IS NULL OR dl.userId = :userId)`, và `deletedAt IS NULL` trên tất cả các bảng liên quan.

## 4. Implementation Checklist for Antigravity IDE

1. **Backend (`backend/src/main/java/com/project/app/...`):**
   * Kiểm tra `ReportFilterController` / `ReportFilterServiceImpl` xem đã có sẵn endpoint lấy danh sách `departments` & `users` chưa; nếu chưa có hoặc thiếu field `departmentId` trong user item thì bổ sung.
   * Tạo DTOs (`ManHoursSummaryResponse`, `ManHoursItemResponse`), Repository query (JPQL projection hoặc native/criteria query), `ReportService` / `ReportServiceImpl`, và endpoint `GET /api/v1/reports/man-hours` trong `ReportController`.
   * Viết unit test kiểm tra cả 3 mode tổng hợp, lọc theo `departmentId` / `userId`, phân trang `size = 20`, và định dạng giờ `>= 24:00`.

2. **Frontend (`frontend/src/...`):**
   * Khai báo TypeScript interfaces trong `frontend/src/types/report.ts` và API service trong `frontend/src/api/reportApi.ts`.
   * Xây dựng trang `ManHoursReportView.vue` (route `/reports/man-hours` hoặc `/man-hours` khớp item menu `工数集計` trên `AppSidebar.vue`, có route guard chỉ cho `MANAGER`).
   * Implement logic lọc hai chiều giữa `部署` và `アカウント` (đảm bảo cả 2 dropdown luôn ở trạng thái mở và `アカウント` có tùy chọn `すべて`), tự động fetch khi đổi điều kiện, chuyển đổi 3 tab bảng động, hiển thị hàng tổng `合計`, phân trang 20 dòng/trang và nút UI `CSV出力` (placeholder handler).
   * Chạy `npm run build` (`vue-tsc --noEmit && vite build`) để đảm bảo 0 lỗi TypeScript.