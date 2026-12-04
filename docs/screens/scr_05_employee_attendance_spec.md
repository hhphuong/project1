# Screen Specification: SCR-05 — 社員勤怠一覧画面［上司用］（【画面9】）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot) và Frontend (Vue 3) để AI Agent triển khai đúng ngữ cảnh, đúng hợp đồng API, không sửa lấn sang `SCR-02` và không sai lệch quy tắc nghiệp vụ.  
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-vue3.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã màn hình** | `SCR-05` (`【画面9】社員勤怠一覧画面［上司用］` — Mục `9.1` ~ `9.6`) |
| **Mục Sidebar** | `社員勤怠情報` (Tab thứ 4 — chỉ hiển thị với `MANAGER`) |
| **Frontend Route** | `/manager/attendance` (Route riêng, tách biệt hoàn toàn với `SCR-02` `/attendance`) |
| **Vai trò được phép** | **Chỉ `MANAGER`** (`STAFF` bị chặn ở cả FE Route Guard lẫn BE `@PreAuthorize("hasRole('MANAGER')")` -> trả `403 FORBIDDEN`) |
| **API liên quan** | `API-09` (`GET /api/v1/reports/filters`), `API-04` mở rộng (`GET /api/v1/daily-logs`), liên kết mở `POP-05` qua `API-05` (`GET /api/v1/daily-logs/{workDate}?userId=...`) |
| **Chế độ thao tác** | **Read-only 100% (Phương án 1A)** — thuần tra cứu, không có nút `+ 作成`, ẩn hoàn toàn nút `修正` |
| **Phạm vi ngoài task** | Không sửa logic tạo/sửa chấm công (`POP-01`, `SCR-03`), không làm hỏng hành vi mặc định của `SCR-02` |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Tách biệt hoàn toàn với `SCR-02`:**
   * `SCR-02` (`/attendance`, Tab `勤怠一覧`) là bảng công **cá nhân** (có nút `+ 作成` và `修正`).
   * `SCR-05` (`/manager/attendance`, Tab `社員勤怠情報`) là màn **tra cứu toàn công ty của Quản lý — THUẦN XEM (Read-only 100%)**.
2. **Quy tắc 1A — Không cho phép tạo mới / chỉnh sửa trên `SCR-05`:**
   * **Không hiển thị** nút `+ 作成`.
   * **Không cho phép sửa** và **không hiển thị tài khoản của chính Manager đang đăng nhập** trong ô tìm kiếm `アカウント：` của `SCR-05` (Manager chỉ được tìm kiếm và xem chấm công của **các nhân viên khác**; khi muốn xem hoặc sửa chấm công của chính mình thì thao tác ở màn `SCR-02` `/attendance`).
   * Tại cột `操作`: **ẩn hoàn toàn nút `修正`**, chỉ hiển thị nút **`詳細`** ở chế độ chỉ đọc để mở Popup `POP-05` (tuyệt đối không điều hướng sang `SCR-03`).
3. **Chỉ hiển thị những ngày ĐÃ CÓ dữ liệu chấm công:**
   * Bảng trên `SCR-05` **chỉ hiển thị các bản ghi đã tồn tại** trong `daily_logs` (`deleted_at IS NULL`) của nhân viên được chọn trong tháng đang xem, sắp xếp `work_date ASC`.
   * Không sinh các dòng trống cho những ngày chưa chấm công. Nếu tháng đó chưa có bản ghi nào, hiển thị trạng thái rỗng (`該当する勤怠データがありません`).
4. **Mở Popup chi tiết ngày (`POP-05` / `【画面10】`):**
   * Khi Manager bấm nút **`詳細`** ở cột `操作` (hoặc click vào dòng ngày), mở Popup `POP-05` ở chế độ chỉ đọc, truyền `workDate` và `selectedUserId` để gọi `API-05`.
5. **Tuân thủ chuẩn chung của dự án:**
   * Prefix API theo cấu hình thực tế của repo (`/api/v1/...`), bọc JSON trong `ApiResponse<T>`.
   * Lọc Soft Delete: luôn có `deleted_at IS NULL` trên tất cả bảng (`users`, `departments`, `daily_logs`, `holidays`).
   * Chuẩn hóa `role.toUpperCase()` (`"MANAGER"` / `"STAFF"`). Không bao giờ trả `password` trong bất kỳ DTO nào.

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `SCR-05`)

### 3.1. Bố cục tổng thể
- **Layout chung:** Dùng `AppSidebar` + `AppHeader` của hệ thống (CSS Variables trong `src/assets/styles/main.css` + `<style scoped>`, không dùng Tailwind).
- **Sidebar trái (`#12284B`):** Active mục thứ 4 **`社員勤怠情報`** (`#0055A0`). Chỉ hiển thị mục này khi `user.role === 'MANAGER'`.
- **Header trên:** Hiển thị Avatar + `userName` của Manager đang đăng nhập.
- **Khu vực bộ lọc (Filter Card):** Đặt trực tiếp ở sát vùng trên cùng của nội dung trang (cách Table Card `16px`, **không hiển thị** khối tiêu đề thừa `社員勤怠情報` / `対象社員：...` phía trên Filter Card vì Sidebar đã highlight mục `社員勤怠情報` và ô `アカウント：` đã hiển thị nhân viên đang chọn). Nền `#FFFFFF`, viền `1px solid #D5E1ED`, `border-radius: 12px`, `padding: 20px`.
  - **Bên trái — Ô tìm kiếm nhân viên (`アカウント：`):**
    - Label hiển thị: `アカウント：`
    - Thành phần **Searchable Dropdown / Combobox** (`AccountSearchSelect.vue`) có icon kính lúp SVG inline (`16px`).
    - Cho phép gõ từ khóa lọc tức thì (không phân biệt hoa/thường) theo `userName` hoặc `fullname` trên danh sách nhân viên active (`deleted_at IS NULL`) lấy từ `API-09`, **loại bỏ chính Manager đang đăng nhập (`userId !== currentUser.userId`)** ở Frontend (`managerAttendanceStore.ts`) để không ảnh hưởng `API-09` dùng chung với `SCR-06`.
    - Hiển thị gợi ý dạng `userName (fullname)` để dễ phân biệt khi trùng tên.
    - **Giá trị mặc định khi mở màn hình:** Tự động chọn **nhân viên khác đầu tiên** trong danh sách đã loại trừ Manager (`employees[0]`) và tải ngay bảng công tháng hiện tại (`maxMonth`). Nếu công ty không có nhân viên nào khác ngoài Manager đang đăng nhập thì để trống (`selectedUserId = null`), vô hiệu hóa bộ chọn tháng và hiển thị Empty State (`該当する勤怠データがありません`).
    - Khi chọn nhân viên khác: reset `page = 1` và gọi lại `API-04` (giữ nguyên tháng đang xem nếu hợp lệ).
  - **Bên phải — Bộ chọn tháng (`MonthPickerPopover.vue`) & giới hạn phạm vi `[minMonth, maxMonth]`:**
    - Nút `< 前月`: Lùi 1 tháng, reset `page = 1`, gọi lại `API-04`; tự động **`disabled`** khi `selectedMonth <= minMonth` (không cho lùi vượt `minMonth`).
    - Nút kích hoạt **Month Picker Popover** (`MonthPickerPopover.vue`) hiển thị `YYYY年MM月` (VD: `2026年12月`, `tabular-nums`, kèm icon chevron SVG inline):
      - Khi bấm mở Popover (`width: 260px`, nền `#FFFFFF`, viền `1px solid #D5E1ED`, `border-radius: 12px`, `box-shadow: var(--shadow-lg)`):
        - **Header Popover:** Nút `<` (`aria-label="前年"`, `disabled` khi `viewYear <= minYear`) — Năm đang xem `YYYY年` — Nút `>` (`aria-label="翌年"`, `disabled` khi `viewYear >= maxYear`). Đổi năm chỉ cập nhật `viewYear` trong popover (không vượt quá `[minYear, maxYear]`), chưa gọi API cho đến khi bấm chọn tháng.
        - **Lưới 3 cột × 4 dòng (`1月`~`3月`, `4月`~`6月`, `7月`~`9月`, `10月`~`12月`):** Tháng đang chọn tô nền `#0055A0` chữ trắng đậm; tháng hiện tại hệ thống có viền nhấn `1px solid #0055A0` (nếu không bị disable); các tháng ngoài `[minMonth, maxMonth]` bị `disabled` (`color: var(--color-disabled)`, `cursor: not-allowed`, không hover, không emit).
        - Click chọn 1 tháng hợp lệ -> emit `update:modelValue`, đóng popover, reset `page = 1` và gọi lại `API-04`; hỗ trợ đóng khi click ra ngoài hoặc nhấn `Escape`; đồng bộ `viewYear` khi bấm `< 前月` / `次月 >`.
    - Nút `次月 >`: Tiến 1 tháng, reset `page = 1`, gọi lại `API-04`; tự động **`disabled`** khi `selectedMonth >= maxMonth` (không cho tiến vượt `maxMonth`).
    - **Quy tắc giới hạn phạm vi tháng (5 năm gần nhất đến tháng hiện tại — tham chiếu thời hạn lưu trữ hồ sơ chấm công 5 năm theo Điều 109 Luật Tiêu chuẩn Lao động Nhật Bản):**
      - `minMonth = (currentYear - 5)-MM` (đúng cùng tháng của 5 năm trước tính theo tháng hệ thống, VD: hệ thống `2026-11` -> `minMonth = "2021-11"`; hệ thống `2026-12` -> `minMonth = "2021-12"`). Mọi tháng cũ hơn (`< minMonth`) đều bị **disable**.
      - `maxMonth = currentYear-MM` (tháng hiện tại của hệ thống, VD: `"2026-12"`). **Tháng hiện tại luôn enable** kể cả khi nhân viên chưa có bản ghi chấm công nào trong tháng đó (bảng hiển thị Empty State `該当する勤怠データがありません`, không cần gọi thêm API thăm dò). Toàn bộ các tháng tương lai (`> maxMonth`) đều bị **disable** (đồng bộ `BR-14`).
- **Khu vực hành động phía trên bảng:** **KHÔNG hiển thị nút `+ 作成`**.

### 3.2. Bảng danh sách chấm công tháng (8 cột)
- Các cột số giờ bắt buộc dùng `font-variant-numeric: tabular-nums;`.

| STT | Tên cột (JP) | Field nguồn (`API-04`) | Định dạng hiển thị & Quy tắc UI |
| :-: | :--- | :--- | :--- |
| 1 | `日付` | `workDate` | Hiển thị `M/D` (VD: `4/1`, `4/10`), chữ đậm `#12284B`. |
| 2 | `曜日` | `dayOfWeek`, `dayType` | Map tiếng Nhật: `MON`→`月`, `TUE`→`火`, `WED`→`水`, `THU`→`木`, `FRI`→`金`, `SAT`→`土`, `SUN`→`日`. Tô nền nhạt nếu `WEEKEND` (`#FFFBEB`) hoặc `HOLIDAY` (`#FEF2F2`, kèm tooltip `holidayName`). |
| 3 | `出勤` | `checkInTime` | `HH:mm` (VD: `08:00`). |
| 4 | `退勤` | `checkOutTime` | `HH:mm` (VD: `17:00`, hỗ trợ ca đêm qua ngày theo chuẩn dự án). |
| 5 | `休憩` | `breakMinutes` | Quy đổi số nguyên phút → `HH:mm` (VD: `60` → `01:00`, `0` → `00:00`). |
| 6 | `時間内` | `regularMinutes` | Quy đổi số nguyên phút → `HH:mm` (VD: `480` → `08:00`, tối đa `08:00` theo `BR-03`). |
| 7 | `残業時間` | `overtimeMinutes` | Quy đổi số nguyên phút → `HH:mm` (VD: `80` → `01:20`). In đậm / nhấn màu `--color-warning` (`#F59E0B`) khi `> 0`. |
| 8 | `操作` | *(Read-only)* | Chỉ hiển thị nút **`詳細`** (variant Text/Outline). **Tuyệt đối KHÔNG hiển thị nút `修正`**. |

### 3.3. Tương tác, Trạng thái & Phân trang
- **Mở Popup chi tiết (`POP-05` / `【画面10】`):**
  - Bấm nút **`詳細`** hoặc click vào dòng ngày → mở Modal `POP-05` (`EmployeeAttendanceDetailModal`) ở chế độ chỉ đọc, truyền `workDate` và `selectedUserId` để gọi `API-05`.
  - Nếu `POP-05` chưa được tạo sẵn trong repo, tạo sẵn props/event (`selectedWorkDate`, `selectedUserId`, `isDetailModalOpen`) để sẵn sàng gắn hoặc triển khai component `POP-05`.
- **Phân trang (Server-side Pagination):**
  - Dùng `BasePagination` ở giữa phía dưới bảng (`<` `1` `2` `...` `>`).
  - `page` bắt đầu từ `1`, `size` mặc định `10` bản ghi/trang.
  - Đổi nhân viên hoặc đổi tháng → luôn reset `page = 1`.
- **Trạng thái UI bắt buộc:**
  - `Loading`: Skeleton hoặc spinner khi đang tải `API-09` / `API-04`.
  - `Empty State`: Khi `days.length === 0` → hiển thị `該当する勤怠データがありません`.
  - `Error State`: Hiển thị Toast lỗi qua `useNotification().notifyError(...)`; nếu `401` Interceptor đá về `/login`; nếu `403` thông báo không đủ quyền và chuyển về `/attendance` (`SCR-02`).

---

## 4. Đặc tả API Contract (Backend <-> Frontend)

> **Lưu ý đồng bộ Base URL & Wrapper:** Kiểm tra `frontend/src/api/axiosClient.ts` và `backend/.../common/response/ApiResponse.java` thực tế trong repo. Mọi endpoint dưới đây sử dụng prefix `/api/v1` và bọc trong `ApiResponse<T>` theo chuẩn dự án.

### 4.1. `API-09` — Lấy danh sách nhân viên toàn công ty cho ô tìm kiếm
- **Endpoint:** `GET /api/v1/reports/filters`
- **Role:** `MANAGER` only (`STAFF` → `403 FORBIDDEN`)
- **Query Params (tùy chọn):**
  - `departmentId`: `Long` (ở `SCR-05` bỏ trống để lấy **toàn bộ nhân viên công ty**).
  - `userId`: `Long` (tùy chọn).
  - `keyword`: `String` (tùy chọn mở rộng — lọc `LOWER(user_name) LIKE %keyword% OR LOWER(fullname) LIKE %keyword%`).
- **Response `200 OK`:**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "departments": [
        { "departmentId": 1, "departmentCode": "DEV", "departmentName": "開発部" }
      ],
      "users": [
        {
          "userId": 1,
          "userName": "kazukishinobu",
          "fullname": "Kazuki Shinobu",
          "departmentId": 1
        },
        {
          "userId": 2,
          "userName": "suzuki ichiro",
          "fullname": "鈴木 一郎",
          "departmentId": 1
        }
      ],
      "selectedDepartmentId": null
    }
  }
  ```
- **Quy tắc BE:**
  - Chỉ query `users` và `departments` có `deleted_at IS NULL`.
  - Sắp xếp `users` theo `user_name ASC`.
  - **Tuyệt đối không trả `password`** trong DTO.

### 4.2. `API-04` (Mở rộng) — Lấy danh sách chấm công tháng của nhân viên
- **Endpoint:** `GET /api/v1/daily-logs`
- **Role:** `MANAGER`, `STAFF`
- **Query Params:**
  - `month`: `YYYY-MM` (tùy chọn, mặc định tháng hiện tại theo `YearMonth.now()`).
  - `userId`: `Long` (tùy chọn, mặc định `currentUser.userId`).
    - Nếu `currentUser.role` là `STAFF` và `userId != null && !userId.equals(currentUser.userId)` → **trả `403 FORBIDDEN`**.
    - Nếu `currentUser.role` là `MANAGER` và `userId != null` → kiểm tra user đích tồn tại và `deleted_at IS NULL`; nếu không → **trả `404 RESOURCE_NOT_FOUND`**.
  - `recordedOnly`: `Boolean` (**mở rộng mới**, tùy chọn, **mặc định `false`** để giữ tương thích ngược 100% cho `SCR-02`).
    - Khi `recordedOnly = false`: trả đủ 28~31 ngày trong tháng (hành vi của `SCR-02`).
    - Khi `recordedOnly = true` (**`SCR-05` sử dụng**): **chỉ trả những ngày đã có bản ghi trong `daily_logs`** (`deleted_at IS NULL`), sắp xếp `work_date ASC`.
  - `page`: `Integer` (tùy chọn, mặc định `1`, bắt buộc `>= 1`).
  - `size`: `Integer` (tùy chọn, mặc định `31` khi `recordedOnly=false`; `SCR-05` truyền `size=10`, bắt buộc `>= 1`).
- **Response `200 OK`:**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "yearMonth": "2025-04",
      "isLocked": true,
      "lockDeadline": "2025-05-01T23:59:59",
      "summary": {
        "workingDays": 6,
        "totalRegularMinutes": 2940,
        "totalOvertimeMinutes": 180,
        "totalActualMinutes": 3120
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
          "canEdit": false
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
- **Lưu ý tính toán ở BE (`BR-02 ~ BR-05`, `BR-14`):**
  - `daily_logs.check_in_time` & `check_out_time` lưu `DATETIME` trong DB:
    - `totalShiftMinutes = Duration.between(checkInTime, checkOutTime).toMinutes()` (tự động đúng cả ca qua đêm khi `check_out_time` lưu ở ngày `work_date + 1`).
    - `T = totalShiftMinutes - breakMinutes`.
    - `regularMinutes = Math.min(T, 480)`.
    - `overtimeMinutes = Math.max(T - 480, 0)`.
    - `actualMinutes = regularMinutes + overtimeMinutes`.
  - `summary`: Luôn tính trên **toàn bộ bản ghi của tháng đó** (không chỉ tính riêng trang `page` đang hiển thị).
  - `dayType`: Nếu `work_date` nằm trong `holidays` (`deleted_at IS NULL`) → `"HOLIDAY"` (kèm `holidayName`); else nếu T7/CN → `"WEEKEND"`; else → `"WORKDAY"`.

### 4.3. `API-05` — Xem chi tiết chấm công 1 ngày (khi mở `POP-05` từ `SCR-05`)
- **Endpoint:** `GET /api/v1/daily-logs/{workDate}?userId={selectedUserId}`
- **Role:** `MANAGER` (được truyền `userId` bất kỳ), `STAFF` (truyền `userId != currentUser.userId` → `403 FORBIDDEN`).
- **Response `200 OK`:** Trả đầy đủ giờ vào/ra/nghỉ/định mức/OT và mảng `details[]` (dự án, task, `effortMinutes`) để `POP-05` hiển thị chế độ chỉ đọc.

---

## 5. Bảng Dữ liệu Database liên quan (`attendance_db`)

| Bảng | Cột sử dụng | Lưu ý truy vấn bắt buộc |
| :--- | :--- | :--- |
| `users` | `user_id`, `user_name`, `fullname`, `department_id`, `role`, `deleted_at` | Lọc `deleted_at IS NULL`. Chuẩn hóa `role.toUpperCase()`. Không trả `password`. |
| `departments` | `department_id`, `department_code`, `department_name`, `deleted_at` | Lọc `deleted_at IS NULL`. |
| `daily_logs` | `daily_id`, `user_id`, `work_date`, `check_in_time`, `check_out_time`, `break_minutes`, `deleted_at` | Lọc `deleted_at IS NULL`, `user_id = :targetUserId`, `work_date BETWEEN :firstDay AND :lastDay`. Tính động `regularMinutes`, `overtimeMinutes`. |
| `holidays` | `holiday_date`, `holiday_name`, `deleted_at` | Lọc `deleted_at IS NULL` trong khoảng tháng để xác định `dayType = "HOLIDAY"`. |

---

## 6. Xử lý Lỗi (Error Handling)

| HTTP Status | `errorCode` | Điều kiện phát sinh | Cách xử lý ở FE (`SCR-05`) |
| :-: | :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | `month` sai định dạng `YYYY-MM`, hoặc `page < 1` / `size < 1` | Thông báo Toast lỗi tham số; không crash bảng. |
| `401` | `UNAUTHORIZED` | Thiếu/hết hạn JWT Token | Axios interceptor xóa token và chuyển về `/login` (`SCR-01`). |
| `403` | `FORBIDDEN` | `STAFF` truy cập `/manager/attendance`, gọi `API-09` hoặc gọi `API-04` với `userId` người khác | FE Route Guard chặn và redirect về `/attendance` (`SCR-02`); nếu gọi API trực tiếp hiển thị Toast không đủ quyền. |
| `404` | `RESOURCE_NOT_FOUND` | `userId` không tồn tại hoặc đã bị xóa mềm (`deleted_at IS NOT NULL`) | Hiển thị Toast không tìm thấy nhân viên và tải lại danh sách `API-09`. |
| `500` | `INTERNAL_SERVER_ERROR` | Lỗi máy chủ/CSDL | Hiển thị Toast lỗi hệ thống chung, giữ nguyên bộ lọc đang chọn. |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

> **Lưu ý cho AI:** Chỉ sửa/tạo các file liên quan trực tiếp đến `SCR-05`. Không tự ý sửa logic tạo/sửa của `SCR-02`, `SCR-03`, `POP-01`.

### Backend (`backend/src/main/java/com/project/app/`)
- `controller/ReportController.java`: Endpoint `GET /api/v1/reports/filters` (`API-09`, chỉ `MANAGER`).
- `controller/DailyLogController.java`: Mở rộng `GET /api/v1/daily-logs` hỗ trợ `userId`, `recordedOnly`, `page`, `size` (giữ tương thích ngược cho `SCR-02`).
- `service/ReportFilterService.java` & `service/impl/ReportFilterServiceImpl.java` (hoặc trong `ReportService`).
- `service/DailyLogService.java` & `service/impl/DailyLogServiceImpl.java`.
- `repository/UserRepository.java`, `DepartmentRepository.java`, `DailyLogRepository.java`, `HolidayRepository.java`.
- `dto/response/ReportFilterResponse.java`, `DailyLogListResponse.java`, `DailyLogItemResponse.java`.
- `src/test/java/.../DailyLogServiceImplTest.java` & `ReportFilterServiceImplTest.java`.

### Frontend (`frontend/src/`)
- `types/attendance.ts`: Bổ sung interface cho `EmployeeOption`, `EmployeeAttendanceQuery`, `DailyLogListResponse` (nếu chưa có).
- `api/reportApi.ts` (`getReportFilters`), `api/attendanceApi.ts` (`getMonthlyDailyLogs` hỗ trợ `userId`, `recordedOnly`, `page`, `size`).
- `components/attendance/AccountSearchSelect.vue`: Searchable dropdown `アカウント：` có icon kính lúp SVG inline.
- `components/attendance/MonthPickerPopover.vue`: Popover chọn tháng lưới 3×4 (`< YYYY年 >`, `1月`~`12月`), hỗ trợ giới hạn `[minMonth, maxMonth]`.
- `views/ManagerAttendanceView.vue`: Màn `SCR-05` — chỉ đọc, không `+ 作成`, không `修正`, có nút `詳細` mở `POP-05`.
- `router/index.ts`: Đăng ký route `/manager/attendance` với `meta: { requiresAuth: true, roles: ['MANAGER'] }`.
- `components/layout/Sidebar.vue` (nếu chưa gắn link): Gắn link tab `社員勤怠情報` -> `/manager/attendance` (chỉ hiện với `MANAGER`).

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito)
1. **Phân quyền `API-09`:** `STAFF` gọi `getFilters()` → ném `403 FORBIDDEN`; `MANAGER` gọi → trả đủ `users` active (`deleted_at IS NULL`), không có user đã xóa mềm và không lộ `password`.
2. **Phân quyền `API-04`:** `STAFF` truyền `userId` của người khác → ném `403 FORBIDDEN`.
3. **Tra cứu nhân viên không tồn tại:** `MANAGER` truyền `userId` không có hoặc đã soft-delete → ném `404 RESOURCE_NOT_FOUND`.
4. **Chế độ `recordedOnly=true`:** Tháng có 30 ngày nhưng nhân viên chỉ chấm 6 ngày → `days` chỉ trả đúng 6 phần tử (hoặc theo `size`), `pagination.totalElements == 6`, sắp xếp `workDate ASC`.
5. **Tương thích ngược `recordedOnly=false`:** Gọi không truyền `recordedOnly` vẫn trả đủ 28~31 ngày cho `SCR-02`.
6. **Tính giờ & Ca qua đêm (`BR-02 ~ BR-05`):** Log `22:00` → `07:00` hôm sau, nghỉ `60`p → `T = 480`, `regularMinutes = 480`, `overtimeMinutes = 0`; log `08:10` → `18:30`, nghỉ `60`p → `T = 560`, `regularMinutes = 480`, `overtimeMinutes = 80`.
7. **Validation `month`/`page`/`size`:** `month="2025/04"` hoặc `page=0` → trả `400 VALIDATION_ERROR`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Đăng nhập bằng tài khoản `STAFF`: không thấy tab `社員勤怠情報` trên Sidebar; gõ trực tiếp URL `/manager/attendance` bị chặn và chuyển hướng về `/attendance`.
- [ ] Đăng nhập bằng tài khoản `MANAGER`: thấy tab `社員勤怠情報`, click vào hiển thị bảng công tháng hiện tại của nhân viên khác đầu tiên; **không** thấy tài khoản của chính Manager đang đăng nhập trong danh sách `アカウント：` (xem/sửa của chính mình ở màn `SCR-02`).
- [ ] Gõ một phần `userName` hoặc `fullname` vào ô `アカウント：` → danh sách lọc đúng ngay lập tức, chọn nhân viên khác → bảng tự reload dữ liệu nhân viên đó và reset về trang `1`.
- [ ] Không hiển thị khối tiêu đề thừa phía trên Filter Card; Filter Card nằm sát trên và cách Table Card `16px`.
- [ ] Chuyển tháng bằng `< 前月`, `次月 >` và Popover lưới 3×4 `MonthPickerPopover` (`YYYY年MM月`) → giữ nguyên nhân viên đang chọn, tải đúng dữ liệu tháng mới, reset về trang `1`; click ngoài hoặc nhấn `Esc` đóng Popover; đổi năm trong Popover không gọi API cho đến khi chọn tháng.
- [ ] Kiểm tra giới hạn biên 5 năm `[minMonth, maxMonth]`: các tháng tương lai (`> maxMonth`) và cũ hơn 5 năm (`< (currentYear - 5)-MM`) bị disable trong Popover; các nút `<` / `>` năm và `< 前月` / `次月 >` tự động disable đúng tại biên; tháng hiện tại luôn enable và hiển thị `該当する勤怠データがありません` nếu nhân viên chưa có bản ghi chấm công trong tháng đó.
- [ ] Bảng chỉ hiển thị các ngày đã chấm công; không có nút `+ 作成`; cột `操作` chỉ có nút `詳細`, **không có nút `修正`**.
- [ ] Bấm `詳細` trên một dòng → mở popup `POP-05` với đúng `workDate` và `selectedUserId` ở chế độ chỉ đọc.
- [ ] Chạy `mvn test` (Backend) và `npm run type-check` (Frontend) đều pass 0 lỗi.