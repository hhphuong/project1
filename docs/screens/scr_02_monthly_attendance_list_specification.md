# Screen Specification: SCR-02 — 月次勤怠リスト画面（【画面2】）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot) và Frontend (Vue 3) để AI Agent triển khai đúng ngữ cảnh, đúng hợp đồng API, khớp 100% thiết kế giao diện `SCR-02` và không ảnh hưởng tới màn hình quản lý `SCR-05`.  
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-vue3.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã màn hình** | `SCR-02` (`【画面2】月次勤怠リスト画面`) |
| **Mục Sidebar** | `勤怠一覧` (Tab đầu tiên — hiển thị cho cả `STAFF` và `MANAGER`) |
| **Frontend Route** | `/attendance` (Route chấm công cá nhân, tách biệt hoàn toàn với `SCR-05` `/manager/attendance`) |
| **Vai trò được phép** | `STAFF`, `MANAGER` (xem và quản lý chấm công của **chính tài khoản đang đăng nhập**) |
| **API liên quan** | `API-04` (`GET /api/v1/daily-logs`), liên kết mở `POP-01` (tạo mới) và `SCR-03` (chỉnh sửa) |
| **Chế độ thao tác** | **Read & Write (Cá nhân)** — cho phép tạo mới (`+ 作成`) và chỉnh sửa (`修正`) khi tháng chưa khóa sổ (`!isLocked && canEdit`) |
| **Phạm vi ngoài task** | Không sửa logic tra cứu toàn công ty trên `SCR-05` (`/manager/attendance`), không sửa quy tắc `recordedOnly = true` của `SCR-05` |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Tách biệt hoàn toàn với `SCR-05`:**
   * `SCR-02` (`/attendance`, Tab `勤怠一覧`) là bảng công **cá nhân** của người đang đăng nhập (ô `アカウント：` chỉ đọc, có nút `+ 作成` và cột `操作` có nút `修正`).
   * `SCR-05` (`/manager/attendance`, Tab `社員勤怠情報`) là màn **tra cứu toàn công ty của Quản lý — thuần đọc 100%**.
2. **Chỉ hiển thị những ngày ĐÃ CÓ dữ liệu chấm công:**
   * Bảng trên `SCR-02` **chỉ hiển thị các bản ghi đã tồn tại** trong `daily_logs` (`deleted_at IS NULL`) của tài khoản hiện tại trong tháng đang xem, sắp xếp `work_date ASC`.
   * Không sinh các dòng trống cho những ngày chưa chấm công. Nếu tháng đó chưa có bản ghi nào, không hiển thị bảng mà hiển thị Empty State (`該当する勤怠データがありません`) kèm nút `+ 作成`.
3. **Quyền tạo mới & chỉnh sửa theo trạng thái khóa sổ (`isLocked` / `canEdit`):**
   * Người dùng (`STAFF` hoặc `MANAGER`) chỉ được thao tác trên dữ liệu của **chính mình** (`userId = currentUser.userId`).
   * **Nút `+ 作成`:** Luôn hiển thị ở góc trên bên phải phía trên bảng (kể cả khi tháng đang rỗng để tạo bản ghi đầu tiên). Nếu tháng đang chọn đã khóa sổ (`isLocked === true`), nút `+ 作成` chuyển sang trạng thái `disabled` (hoặc hiển thị thông báo khóa sổ khi bấm, tùy quy định `BR-14` của repo).
   * **Nút `修正` tại cột `操作`:** Chỉ hiển thị trên dòng đã có bản ghi (`dailyId != null`) **VÀ** `canEdit === true` (`!isLocked` và bản ghi thuộc tài khoản hiện tại). Nếu `canEdit === false` (tháng đã khóa sổ), ẩn hoàn toàn hoặc disable nút `修正`.
4. **Tuân thủ chuẩn chung của dự án:**
   * Prefix API theo cấu hình thực tế của repo (`/api/v1/...`), bọc JSON trong `ApiResponse<T>`.
   * Lọc Soft Delete: luôn có `deleted_at IS NULL` trên tất cả bảng (`users`, `departments`, `daily_logs`, `holidays`).
   * Chuẩn hóa `role.toUpperCase()` (`"MANAGER"` / `"STAFF"`). Không bao giờ trả `password` trong bất kỳ DTO nào.

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `SCR-02`)

### 3.1. Bố cục tổng thể
- **Layout chung:** Dùng `AppSidebar` + `AppHeader` của hệ thống (CSS Variables trong `src/assets/styles/main.css` + `<style scoped>`, không dùng Tailwind).
- **Sidebar trái (`#12284B`):** Active mục đầu tiên **`勤怠一覧`** (`#0055A0`).
- **Header trên:** Hiển thị Avatar + `userName` của người dùng đang đăng nhập (VD: `kazukishinobu`).
- **Khu vực bộ lọc (Filter Card):** Đặt trực tiếp ở sát vùng trên cùng của nội dung trang (không hiển thị khối tiêu đề thừa phía trên Filter Card). Nền `#FFFFFF`, viền `1px solid #D5E1ED`, `border-radius: 12px`, `padding: 20px`.
  - **Bên trái — Ô hiển thị tài khoản hiện tại (`アカウント：`):**
    - Label hiển thị: `アカウント：`
    - Input/Box **chỉ đọc (`readonly` / `disabled`)** hiển thị `currentUser.userName` (VD: `kazukishinobu`), nền nhạt/viền `#D5E1ED`, **không** cho phép tìm kiếm hay đổi sang nhân viên khác.
  - **Bên phải — Bộ chọn tháng (`MonthPickerPopover.vue`) & giới hạn phạm vi `[minMonth, maxMonth]`:**
    - Nút `< 前月`: Lùi 1 tháng, reset `page = 1`, gọi lại `API-04`; tự động **`disabled`** khi `selectedMonth <= minMonth`.
    - Nút kích hoạt **Month Picker Popover** (`MonthPickerPopover.vue`) hiển thị icon lịch + `YYYY年MM月` + icon chevron (VD: `2025年04月`, `tabular-nums`):
      - Khi bấm mở Popover (`width: 260px`, nền `#FFFFFF`, viền `1px solid #D5E1ED`, `border-radius: 12px`, `box-shadow: var(--shadow-lg)`):
        - **Header Popover:** Nút `<` (`aria-label="前年"`, `disabled` khi `viewYear <= minYear`) — Năm đang xem `YYYY年` — Nút `>` (`aria-label="翌年"`, `disabled` khi `viewYear >= maxYear`). Đổi năm chỉ cập nhật `viewYear` trong popover, chưa gọi API cho đến khi bấm chọn tháng.
        - **Lưới 3 cột × 4 dòng (`1月`~`3月`, `4月`~`6月`, `7月`~`9月`, `10月`~`12月`):** Tháng đang chọn tô nền `#0055A0` chữ trắng đậm; tháng hiện tại hệ thống có viền nhấn `1px solid #0055A0`; các tháng ngoài `[minMonth, maxMonth]` bị `disabled` (`color: var(--color-disabled)`, `cursor: not-allowed`).
        - Click chọn 1 tháng hợp lệ -> emit `update:modelValue`, đóng popover, reset `page = 1` và gọi lại `API-04`; hỗ trợ đóng khi click ra ngoài hoặc nhấn `Escape`; đồng bộ `viewYear` khi bấm `< 前月` / `次月 >`.
    - Nút `次月 >`: Tiến 1 tháng, reset `page = 1`, gọi lại `API-04`; tự động **`disabled`** khi `selectedMonth >= maxMonth`.
    - **Quy tắc giới hạn phạm vi tháng (5 năm gần nhất đến tháng hiện tại — Điều 109 Luật Tiêu chuẩn Lao động Nhật Bản):**
      - `minMonth = (currentYear - 5)-MM` (VD: hệ thống `2026-12` -> `minMonth = "2021-12"`). Các tháng `< minMonth` bị **disable**.
      - `maxMonth = currentYear-MM` (tháng hiện tại của hệ thống, VD: `"2026-12"`). **Tháng hiện tại luôn enable** kể cả khi chưa có bản ghi nào. Toàn bộ các tháng tương lai (`> maxMonth`) bị **disable** (đồng bộ `BR-14`).
- **Khu vực hành động phía trên bảng (Action Bar):**
  - Canh phải (`display: flex; justify-content: flex-end; margin: 16px 0;`), hiển thị nút chính **`+ 作成`** (`BaseButton` variant Primary, nền `#0055A0`, chữ trắng).
  - Bấm `+ 作成` → mở popup **`POP-01`** để đăng ký bản ghi chấm công ngày mới (truyền ngữ cảnh tháng đang xem nếu cần).

### 3.2. Bảng danh sách chấm công tháng (8 cột)
- Chỉ render bảng khi `days.length > 0`. Các cột số giờ bắt buộc dùng `font-variant-numeric: tabular-nums;`.

| STT | Tên cột (JP) | Field nguồn (`API-04`) | Định dạng hiển thị & Quy tắc UI |
| :-: | :--- | :--- | :--- |
| 1 | `日付` | `workDate` | Hiển thị `M/D` (VD: `4/1`, `4/10`), chữ đậm `#12284B`. |
| 2 | `曜日` | `dayOfWeek`, `dayType` | Map tiếng Nhật: `MON`→`月`, `TUE`→`火`, `WED`→`水`, `THU`→`木`, `FRI`→`金`, `SAT`→`土`, `SUN`→`日`. Tô nền nhạt nếu `WEEKEND` (`#FFFBEB`) hoặc `HOLIDAY` (`#FEF2F2`, kèm tooltip `holidayName`). |
| 3 | `出勤` | `checkInTime` | `HH:mm` (VD: `08:00`). |
| 4 | `退勤` | `checkOutTime` | `HH:mm` (VD: `17:00`, hỗ trợ ca đêm qua ngày). |
| 5 | `休憩` | `breakMinutes` | Quy đổi số nguyên phút → `HH:mm` (VD: `60` → `01:00`, `0` → `00:00`). |
| 6 | `時間内` | `regularMinutes` | Quy đổi số nguyên phút → `HH:mm` (VD: `480` → `08:00`, `500` → `08:20` theo dữ liệu API trả về). |
| 7 | `残業時間` | `overtimeMinutes` | Quy đổi số nguyên phút → `HH:mm` (VD: `80` → `01:20`). In đậm khi `> 0`. |
| 8 | `操作` | `dailyId`, `canEdit` | Hiển thị nút **`修正`** (variant Outline/Ghost viền xanh nhạt `#B8D4F0`, chữ `#0055A0`) **chỉ khi `dailyId != null && canEdit === true`**. Nếu `canEdit === false`, không hiển thị nút. |

### 3.3. Tương tác, Trạng thái & Phân trang
- **Luồng tạo mới & chỉnh sửa:**
  - Bấm `+ 作成` → mở popup **`POP-01`**. Sau khi tạo thành công → đóng popup, gọi lại `API-04` cho tháng hiện tại và hiển thị Toast qua `useNotification().notifySuccess(...)`.
  - Bấm `修正` tại dòng có `canEdit === true` → điều hướng sang màn hình **`SCR-03`** (hoặc mở form chỉnh sửa theo route dự án, truyền `workDate` / `dailyId`). Sau khi lưu thành công quay lại `SCR-02`, tải lại dữ liệu tháng đang xem và hiển thị `notifySuccess`.
- **Phân trang (Server-side Pagination):**
  - Dùng `BasePagination` ở giữa phía dưới bảng (`<` `1` `2` `...` `>`).
  - `page` bắt đầu từ `1`, `size` mặc định **`10`** bản ghi/trang.
  - Chỉ hiển thị cụm phân trang khi có dữ liệu (hoặc khi `totalElements > 10` tùy cấu hình `BasePagination` dùng chung với `SCR-05`; trên mockup đang hiển thị `< 1 >` cố định dưới vùng bảng).
  - Đổi tháng → luôn reset `page = 1`.
- **Trạng thái UI bắt buộc:**
  - `Loading`: Skeleton hoặc spinner khi đang gọi `API-04` (đổi tháng, chuyển trang, tải lại sau khi lưu).
  - `Empty State`: Khi `days.length === 0` → **không render bảng/dòng ngày trống**, hiển thị khung thông báo rỗng `該当する勤怠データがありません` và vẫn giữ nút `+ 作成` ở phía trên để tạo bản ghi đầu tiên.
  - `Error State`: Hiển thị Toast lỗi qua `useNotification().notifyError(...)`; giữ nguyên tháng/trang đang chọn. Nếu `401` Interceptor đá về `/login`.

---

## 4. Đặc tả API Contract (Backend <-> Frontend)

> **Lưu ý đồng bộ Base URL & Wrapper:** Kiểm tra `frontend/src/api/axiosClient.ts` và `backend/.../common/response/ApiResponse.java` thực tế trong repo. Endpoint dưới đây sử dụng prefix `/api/v1` và bọc trong `ApiResponse<T>`.

### 4.1. `API-04` — Lấy danh sách chấm công tháng của tài khoản đang đăng nhập
- **Endpoint:** `GET /api/v1/daily-logs`
- **Role:** `STAFF`, `MANAGER`
- **Query Params:**
  - `month`: `YYYY-MM` (bắt buộc/mặc định tháng hiện tại theo `YearMonth.now()`).
  - `userId`: `Long` (ở `SCR-02` **không truyền** hoặc truyền `currentUser.userId`; BE tự lấy `currentUser.userId` từ SecurityContext. Nếu `STAFF` cố tình truyền `userId != currentUser.userId` → trả `403 FORBIDDEN`).
  - `recordedOnly`: `Boolean` (tùy chọn — **`SCR-02` truyền `recordedOnly=true`** để chỉ lấy các ngày đã có bản ghi chấm công và phân trang đúng 10 bản ghi/trang; giữ mặc định `false` ở BE nếu màn khác cần đủ 31 ngày).
  - `page`: `Integer` (mặc định `1`, bắt buộc `>= 1`).
  - `size`: `Integer` (ở `SCR-02` truyền **`size=10`**, bắt buộc `>= 1`).
- **Response `200 OK`:**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "yearMonth": "2025-04",
      "isLocked": false,
      "lockDeadline": "2025-05-01T23:59:59",
      "summary": {
        "workingDays": 6,
        "totalRegularMinutes": 2960,
        "totalOvertimeMinutes": 170,
        "totalActualMinutes": 3130
      },
      "days": [
        {
          "workDate": "2025-04-01",
          "dayOfWeek": "TUE",
          "dayType": "WORKDAY",
          "holidayName": null,
          "dailyId": 101,
          "checkInTime": "08:00",
          "checkOutTime": "17:00",
          "breakMinutes": 60,
          "regularMinutes": 480,
          "overtimeMinutes": 0,
          "actualMinutes": 480,
          "canEdit": true
        },
        {
          "workDate": "2025-04-02",
          "dayOfWeek": "WED",
          "dayType": "WORKDAY",
          "holidayName": null,
          "dailyId": 102,
          "checkInTime": "08:10",
          "checkOutTime": "18:30",
          "breakMinutes": 60,
          "regularMinutes": 500,
          "overtimeMinutes": 80,
          "actualMinutes": 580,
          "canEdit": true
        }
      ],
      "pagination": {
        "page": 1,
        "size": 10,
        "totalElements": 6,
        "totalPages": 1
      }
    }
  }
  ```
- **Lưu ý tính toán & quyền sửa ở BE (`BR-02 ~ BR-05`, `BR-14`):**
  - Chỉ query `daily_logs` có `user_id = :currentUserId` và `deleted_at IS NULL`, sắp xếp `work_date ASC`.
  - `summary`: Luôn tính tổng trên **toàn bộ bản ghi của tháng đó** (không chỉ tính riêng trang `page` đang hiển thị).
  - `canEdit`: Bằng `true` khi và chỉ khi `dailyId != null` **VÀ** `!isLocked` **VÀ** bản ghi thuộc về `currentUser`. Khi tháng đã khóa sổ (`isLocked = true`), BE trả `canEdit = false` cho tất cả các dòng.
  - `dayType`: Nếu `work_date` nằm trong `holidays` (`deleted_at IS NULL`) → `"HOLIDAY"` (kèm `holidayName`); else nếu T7/CN → `"WEEKEND"`; else → `"WORKDAY"`.

---

## 5. Bảng Dữ liệu Database liên quan (`attendance_db`)

| Bảng | Cột sử dụng | Lưu ý truy vấn bắt buộc |
| :--- | :--- | :--- |
| `users` | `user_id`, `user_name`, `fullname`, `role`, `deleted_at` | Lọc `deleted_at IS NULL`. Xác định `currentUserId` từ phiên đăng nhập. Không trả `password`. |
| `daily_logs` | `daily_id`, `user_id`, `work_date`, `check_in_time`, `check_out_time`, `break_minutes`, `deleted_at` | Lọc `deleted_at IS NULL`, `user_id = :currentUserId`, `work_date BETWEEN :firstDay AND :lastDay`, `ORDER BY work_date ASC`. |
| `holidays` | `holiday_date`, `holiday_name`, `deleted_at` | Lọc `deleted_at IS NULL` trong khoảng tháng để xác định `dayType = "HOLIDAY"`. |

---

## 6. Xử lý Lỗi (Error Handling)

| HTTP Status | `errorCode` | Điều kiện phát sinh | Cách xử lý ở FE (`SCR-02`) |
| :-: | :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | `month` sai định dạng `YYYY-MM`, hoặc `page < 1` / `size < 1` | Thông báo Toast lỗi tham số; giữ nguyên tháng và trang hiện tại. |
| `401` | `UNAUTHORIZED` | Thiếu/hết hạn JWT Token | Axios interceptor xóa token và chuyển về `/login` (`SCR-01`). |
| `403` | `FORBIDDEN_ACCESS` / `FORBIDDEN` | Cố tình truyền `userId` của người khác | Thông báo Toast không đủ quyền; giữ nguyên dữ liệu hiện tại. |
| `409` / `422` | `MONTH_LOCKED` | Tháng vừa bị khóa sổ trong lúc người dùng thao tác | Thông báo Toast tháng đã khóa sổ và gọi lại `API-04` để cập nhật `isLocked` / `canEdit`. |
| `500` | `INTERNAL_SERVER_ERROR` | Lỗi máy chủ/CSDL | Hiển thị Toast lỗi hệ thống chung, giữ nguyên bộ lọc tháng đang chọn. |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

> **Lưu ý cho AI:** Tái sử dụng tối đa component `MonthPickerPopover.vue` và `BasePagination.vue` cùng chuẩn với `SCR-05` để đồng nhất giao diện và hành vi chọn tháng. Không làm hỏng luồng tra cứu toàn công ty của `SCR-05`.

### Backend (`backend/src/main/java/com/project/app/`)
- `controller/DailyLogController.java`: Endpoint `GET /api/v1/daily-logs` (`API-04`).
- `service/DailyLogService.java` & `service/impl/DailyLogServiceImpl.java`: Xử lý lấy danh sách tháng cá nhân, tính `summary` toàn tháng, cờ `isLocked` & `canEdit`, phân trang `size=10`.
- `repository/DailyLogRepository.java`, `HolidayRepository.java`.
- `dto/response/DailyLogListResponse.java`, `DailyLogItemResponse.java`, `DailyLogSummaryResponse.java`.

### Frontend (`frontend/src/`)
- `types/attendance.ts`: Interface `DailyLogListResponse`, `DailyLogItem`, `DailyLogSummary`.
- `api/attendanceApi.ts`: Hàm `getMonthlyDailyLogs({ month, recordedOnly: true, page, size: 10 })`.
- `components/attendance/MonthPickerPopover.vue`: Dùng chung với `SCR-05` (Popover chọn tháng lưới 3×4 `< YYYY年 >`, `1月`~`12月`, giới hạn 5 năm `[minMonth, maxMonth]`).
- `views/AttendanceListView.vue` (hoặc `DailyLogListView.vue`): Màn `SCR-02` — ô `アカウント：` chỉ đọc, bộ chọn tháng `< 前月` / `MonthPickerPopover` / `次月 >`, nút `+ 作成` mở `POP-01`, bảng 8 cột có nút `修正` mở `SCR-03`, phân trang `size=10`.
- `router/index.ts`: Đăng ký route `/attendance` với `meta: { requiresAuth: true, roles: ['STAFF', 'MANAGER'] }`.

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito)
1. **Dữ liệu cá nhân `API-04`:** Chỉ trả các bản ghi `daily_logs` thuộc `currentUserId` với `deleted_at IS NULL`, sắp xếp `workDate ASC`; không lẫn dữ liệu nhân viên khác.
2. **Chặn xem trộm của `STAFF`:** `STAFF` truyền `userId` của người khác → ném `403 FORBIDDEN`.
3. **Phân trang `size=10` & `summary` toàn tháng:** Tháng có 15 ngày chấm công → trang 1 trả 10 dòng, trang 2 trả 5 dòng, `pagination.totalElements == 15`, `summary` luôn phản ánh tổng của cả 15 ngày trên cả 2 trang.
4. **Cờ khóa sổ `isLocked` & `canEdit`:** Khi tháng mở khóa → `canEdit = true`; khi tháng đã khóa sổ (`isLocked = true`) → `canEdit = false` trên toàn bộ các dòng.
5. **Validation `month`/`page`/`size`:** `month="2025/04"` hoặc `page=0` → trả `400 VALIDATION_ERROR`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Đăng nhập bằng `STAFF` hoặc `MANAGER`: Sidebar active mục `勤怠一覧`; ô `アカウント：` hiển thị đúng `userName` đang đăng nhập ở trạng thái **chỉ đọc** (không gõ tìm hay đổi sang người khác được).
- [ ] Bộ chọn tháng `< 前月`, `2025年04月 v` (`MonthPickerPopover`), `次月 >` hoạt động đúng, giới hạn biên 5 năm `[minMonth, maxMonth]` và reset `page = 1` khi đổi tháng.
- [ ] Nút `+ 作成` hiển thị góc phải phía trên bảng; bấm vào mở `POP-01`; tạo thành công thì reload lại bảng và hiện Toast `notifySuccess`.
- [ ] Khi tháng chưa có dữ liệu (`days.length === 0`): không render bảng/dòng trống, hiển thị thông báo rỗng và vẫn giữ nút `+ 作成`.
- [ ] Khi tháng có dữ liệu: bảng chỉ hiển thị các ngày đã chấm công (tối đa 10 dòng/trang), đủ 8 cột (`日付`, `曜日`, `出勤`, `退勤`, `休憩`, `時間内`, `残業時間`, `操作`).
- [ ] Khi tháng chưa khóa (`canEdit = true`): cột `操作` hiển thị nút `修正`, bấm vào mở `SCR-03` đúng ngày tương ứng; lưu xong quay lại `SCR-02` tự cập nhật dữ liệu mới.
- [ ] Khi tháng đã khóa (`canEdit = false`): ẩn nút `修正` trên các dòng.
- [ ] Chạy `mvn test` (Backend) và `npm run type-check` (Frontend) đều pass 0 lỗi.