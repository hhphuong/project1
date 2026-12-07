# Technical Specification: SCR-06 Man-Hours Statistics (`工数集計`)

## 1. Overview & Scope

* **Screen ID:** `SCR-06` (`工数集計` – Thống kê công sức / Man-hours)
* **Frontend Route:** `/reports/man-hours` (`ManHoursReportView.vue`, khớp mục menu `工数集計` trên `AppSidebar.vue`).
* **Target Role:** **`MANAGER` only** (Người dùng role `STAFF` không có quyền truy cập; chặn cả trên Router FE lẫn kiểm tra quyền ở BE trả `403 FORBIDDEN_ACCESS`).
* **Ngôn ngữ hiển thị:** Toàn bộ nhãn UI, dropdown, trạng thái trống và mọi thông báo lỗi hiển thị **100% bằng tiếng Nhật**.
* **Functional Requirements Covered (Items 11.1 – 11.10):**
  * `11.1`: Lựa chọn kỳ thống kê (`対象年月` – Tháng/Năm, tái sử dụng `MonthPickerPopover.vue`, giới hạn **5 năm 1 tháng**).
  * `11.2`: Lọc theo phòng ban (`部署` – mặc định `全社` / Toàn công ty).
  * `11.3`: Tìm kiếm/lọc theo tài khoản nhân viên (`アカウント` – mặc định `すべて`) có ràng buộc phụ thuộc hai chiều với Phòng ban.
  * `11.4`: Tự động truy vấn và hiển thị kết quả thống kê ngay khi mở màn hình và mỗi khi thay đổi điều kiện lọc (không sử dụng nút `表示`).
  * `11.5`: Chế độ **Tổng hợp 1** (`プロジェクト・作業` – Dự án - Công việc).
  * `11.6`: Chế độ **Tổng hợp 2** (`部門・作業` – Phòng ban - Công việc).
  * `11.7`: Chế độ **Tổng hợp 3** (`部門・プロジェクト` – Phòng ban - Dự án).
  * `11.8`: Chuyển đổi giữa 3 chế độ tổng hợp trên cùng một màn hình.
  * `11.9`: Phân trang kết quả thống kê (`20` bản ghi/trang).
  * `11.10`: **Chỉ hiển thị nút UI `CSV出力` (Xuất CSV)** — hiển thị toast tiếng Nhật `CSV出力機能は現在準備中です。` (logic tải file `API-11` / `POP-06` do thành viên khác phụ trách).

---

## 2. UI/UX & Business Rules (`SCR-06`)

### 2.1. Filter Bar & Two-Way Dependent Selection (`11.1`, `11.2`, `11.3`, `11.4`)

* **Layout:** Một hàng ngang trên cùng thẻ nội dung trắng, gồm 3 bộ lọc (không có nút `表示` và không có nút `< 前月` / `次月 >`):
  1. **`対象年月` (Kỳ thống kê):**
     * Tái sử dụng trực tiếp component **`MonthPickerPopover.vue`** (popover lưới 3 cột × 4 dòng `1月`~`12月` kèm nút chuyển năm `< YYYY年 >`, đồng bộ giao diện với `SCR-05`, hiển thị `YYYY年MM月`, giá trị API `YYYY-MM`).
     * *Default:* Tháng/năm hiện tại của hệ thống (`maxMonth`).
     * **Giới hạn phạm vi 5 năm 1 tháng (61 tháng):** `minMonth = (currentYear - 5)-MM` đến `maxMonth = currentYear-MM` (ví dụ hệ thống đang là `2026-12` thì cho phép chọn từ `2021-12` đến `2026-12`; các tháng nhỏ hơn `minMonth` hoặc lớn hơn `maxMonth` đều bị `disabled`).
  2. **`部署` (Phòng ban):**
     * Custom Popover Select (`ReportFilterSelect.vue`) có dấu tick `✓` tại mục đang chọn.
     * Gồm tùy chọn đầu tiên **`全社`** (`value: null` – Toàn công ty) và danh sách phòng ban đang hoạt động (`departmentName`).
     * *Default:* `全社`.
  3. **`アカウント` (Tài khoản nhân viên):**
     * Custom Searchable Popover Select (`ReportFilterSelect.vue` với `searchable = true`, placeholder tìm kiếm `アカウント・氏名で検索`), có dấu tick `✓` tại mục đang chọn.
     * Hiển thị `userName` kèm dòng phụ `fullname`, luôn có tùy chọn đầu tiên trên cùng là **`すべて`** (`value: null`).
     * *Default:* `すべて` (`null` – tất cả nhân viên).

* **Quy tắc đồng bộ hai chiều giữa `部署` (Phòng ban) và `アカウント` (Nhân viên) (`11.3`):**
  * **Cả 2 dropdown luôn ở trạng thái mở (enabled):** Tuyệt đối không disable dropdown `部署` sau khi người dùng đã chọn `アカウント`.
  * **Khi người dùng chủ động thay đổi `部署`:**
    * Cập nhật danh sách option của `アカウント` chỉ gồm nhân viên thuộc phòng ban vừa chọn (hoặc toàn bộ nhân viên công ty nếu chọn `全社`).
    * Reset giá trị `アカウント` về `null` (`すべて`).
    * Tự động reset `page = 1` và gọi `API-10` với `departmentId` mới và `userId = null`.
  * **Khi người dùng chủ động thay đổi `アカウント`:**
    * Nếu chọn `userId != null`: Tự động đồng bộ ngầm `部署` sang `departmentId` tương ứng của nhân viên đó (**không** kích hoạt reset ngược lại `アカウント`), thu hẹp danh sách option `アカウント` theo phòng ban đó, reset `page = 1` và gọi `API-10`.
    * Nếu chọn lại `すべて` (`userId = null`): Giữ nguyên `部署` đang chọn hiện tại, reset `page = 1` và gọi `API-10` với `userId = null`.

* **Auto-Refresh Behavior (`11.4`):**
  * Khi mở màn hình lần đầu: tự động gọi `API-09` lấy danh sách filter và `API-10` lấy dữ liệu mặc định (`month = currentMonth`, `departmentId = null`, `userId = null`, `mode = PROJECT_TASK`, `page = 1`, `size = 20`).
  * Mỗi khi đổi `対象年月`, `部署`, `アカウント` hoặc chuyển tab tổng hợp: tự động reset `page = 1` và gọi lại `API-10` ngay lập tức.

### 2.2. Toolbar, Tổng thời gian (`合計時間`) & Bảng Thống kê (`11.5` ~ `11.8`)

* **Thanh công cụ phía trên bảng (`toolbar-row`):**
  * **Bên trái:** 3 nút tab chuyển đổi chế độ tổng hợp (`プロジェクト・作業`, `部門・作業`, `部門・プロジェクト`). Tab đang chọn tô nền xanh `#0055A0` chữ trắng.
  * **Bên phải:**
    1. **Thẻ tổng cộng `合計時間` (`summary-total-pill`):** Tách riêng khỏi bảng (đặt ngay bên trái nút `CSV出力`, nền xanh nhạt `#EEF5FC`, viền `#B8D8F2`, số giờ in đậm màu `#0055A0`) để người dùng nhận biết rõ đây là **tổng thời gian của toàn bộ kết quả khớp bộ lọc** (không phụ thuộc phân trang) và không bị nhầm là một cột/hàng của bảng.
    2. **Nút `CSV出力`** (`11.10` – UI only): Nút viền sáng kèm icon download; khi bấm hiển thị toast `CSV出力機能は現在準備中です。`.

* **Giao diện bảng & Cấu trúc 5 cột đồng bộ:**
  * Hàng tiêu đề cột (`<thead>`) dùng nền xanh **`#8CC1E9`** (`var(--color-table-header)`), chữ đậm đồng bộ với bảng ở màn `SCR-02` và `SCR-05`.
  * Toàn bộ tiêu đề cột áp dụng `white-space: nowrap` để **không bị xuống dòng**, với tỷ lệ độ rộng cân đối: Cột 1 (`17%`), Cột 2 (`26%`), Cột 3 (`17%`), Cột 4 (`26%`), Cột 5 (`14%`, căn phải).

| Tab Label (JP) | Mode Key | Cột 1 (`17%`) | Cột 2 (`26%`) | Cột 3 (`17%`) | Cột 4 (`26%`) | Cột 5 (`14%`, Căn phải) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`プロジェクト・作業`** (Tổng hợp 1) | `PROJECT_TASK` | `プロジェクトコード` (`projectCode`) | `プロジェクト名` (`projectName`) | `作業コード` (`taskCode`) | `作業名` (`taskName`) | `合計時間` (`HH:mm`) |
| **`部門・作業`** (Tổng hợp 2) | `DEPARTMENT_TASK` | `部門コード` (`departmentCode`) | `部門名` (`departmentName`) | `作業コード` (`taskCode`) | `作業名` (`taskName`) | `合計時間` (`HH:mm`) |
| **`部門・プロジェクト`** (Tổng hợp 3) | `DEPARTMENT_PROJECT` | `部門コード` (`departmentCode`) | `部門名` (`departmentName`) | `プロジェクトコード` (`projectCode`) | `プロジェクト名` (`projectName`) | `合計時間` (`HH:mm`) |

* **Quy tắc tính toán & định dạng thời gian:**
  * Nguồn dữ liệu: tổng hợp `SUM(dld.effort_minutes)` từ `daily_log_details` nối với `daily_logs`, `users`, `departments`, `projects`, `tasks` (bắt buộc `deleted_at IS NULL` trên tất cả 6 bảng liên quan).
  * Định dạng hiển thị cột `合計時間` và thẻ `合計時間`: **`HH:mm`** hỗ trợ vượt quá `24:00` (ví dụ `120:00`, `260:00` — tính bằng `String.format("%02d:%02d", totalMinutes / 60, totalMinutes % 60)`).
  * **Sắp xếp mặc định:** Tăng dần theo mã cột 1 (`primaryCode ASC`), sau đó tăng dần theo mã cột 3 (`secondaryCode ASC`).

### 2.3. Pagination & Empty/Error States (`11.9`)

* **Page Size:** Mặc định **`20` bản ghi/trang** (`size = 20`).
* **UI Controls:** Sử dụng `BasePagination.vue` ở giữa phía dưới bảng. Nếu `totalElements == 0` thì ẩn thanh phân trang và hiển thị dòng trạng thái trống **`データがありません`**.
* **Xử lý lỗi tiếng Nhật:**
  * `403 FORBIDDEN_ACCESS`: `この画面にアクセスする権限がありません。`
  * `400 VALIDATION_ERROR`: `検索条件が正しくありません。条件を確認してください。`
  * `401 UNAUTHORIZED`: `ログインの有効期限が切れました。再度ログインしてください。`
  * Lỗi khác / mạng: `工数集計データの取得に失敗しました。時間をおいて再度お試しください。`

---

## 3. Backend API Specification (Spring Boot)

### 3.1. Filter Metadata API (`API-09`)

* **Endpoint:** `GET /api/v1/reports/filters`
* **Authorization:** `MANAGER` only (`403 FORBIDDEN_ACCESS` nếu là `STAFF`).
* **Response Data:** Trả về danh sách phòng ban active (`departments: [{ departmentId, departmentCode, departmentName }]`) và toàn bộ nhân viên active kèm `departmentId` (`users: [{ userId, userName, fullname, departmentId }]`) để Frontend lọc phụ thuộc hai chiều ngay trên client.

### 3.2. Man-Hours Aggregation API (`API-10`)

* **Endpoint:** `GET /api/v1/reports/man-hours`
* **Authorization:** `MANAGER` only (`403 FORBIDDEN_ACCESS` nếu không phải `MANAGER`).
* **Query Parameters:**
  * `month` (optional, `String`, format `YYYY-MM`): Mặc định tháng hiện tại theo `Asia/Ho_Chi_Minh`. Validate regex `^\d{4}-(0[1-9]|1[0-2])$` (`400 VALIDATION_ERROR` nếu sai).
  * `departmentId` (optional, `Integer`): `null` = Toàn công ty (`全社`).
  * `userId` (optional, `Long`): `null` = Tất cả nhân viên (`すべて`).
  * `mode` (optional, `String`, default `PROJECT_TASK`): `PROJECT_TASK` | `DEPARTMENT_TASK` | `DEPARTMENT_PROJECT` (`400 VALIDATION_ERROR` nếu ngoài danh sách).
  * `page` (optional, `Integer`, default `1`): `>= 1`.
  * `size` (optional, `Integer`, default `20`): `1 <= size <= 100`.

* **Response Payload (`200 OK` bọc trong `ApiResponse<ManHoursSummaryResponse>`):**

```json
{
  "success": true,
  "message": "Success",
  "data": {
    "yearMonth": "2026-12",
    "mode": "PROJECT_TASK",
    "totalMinutes": 15600,
    "totalFormatted": "260:00",
    "items": [
      {
        "primaryCode": "P001",
        "primaryName": "Project A",
        "secondaryCode": "10",
        "secondaryName": "要件確認・設計",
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
