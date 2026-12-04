# Screen Specification: POP-05 — 社員勤怠詳細ポップアップ［上司用］（【画面10】）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot 3.3.5) và Frontend (Vue 3 / TypeScript) để AI Agent triển khai đúng ngữ cảnh, đúng hợp đồng API, tương thích ngược 100% với `POP-01`/`SCR-03`, và gắn trực tiếp vào màn `SCR-05` (`ManagerAttendanceView.vue`).
>
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-vue3.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã Popup** | `POP-05` (`【画面10】社員勤怠詳細ポップアップ［上司用］`) |
| **Màn hình gọi (Parent)** | `SCR-05` (`ManagerAttendanceView.vue` — `/manager/attendance`) |
| **Kích hoạt mở Popup** | Manager bấm nút **`詳細`** (hoặc click vào dòng ngày đã chấm công) trên bảng `SCR-05` |
| **Vai trò được phép** | **`MANAGER`** xem được mọi nhân viên (`userId` bất kỳ); **`STAFF`** chỉ xem được chính mình (`userId == currentUser.userId`), truyền `userId` khác → `403 FORBIDDEN_ACCESS` |
| **API liên quan** | `API-05` mở rộng: `GET /api/v1/daily-logs/{workDate}?userId={selectedUserId}` |
| **Chế độ thao tác** | **Read-only 100%** (thuần xem, mọi ô dùng `<input type="text" disabled>` không có mũi tên dropdown, không có nút Lưu/Xóa) |
| **Phạm vi ngoài task** | Không triển khai tạo/sửa (`API-07`, `API-08`, `POP-01`, `SCR-03`), không sửa logic phân trang hay bộ lọc của `SCR-05` |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Chế độ Read-only 100% dạng Form khóa (`disabled`):**
   - Giữ nguyên bố cục form giống thiết kế (`出勤時間`, `退勤時間`, `休憩時間`, bảng `作業詳細`), nhưng **tất cả các ô đều hiển thị bằng `<input type="text" disabled>`** (không dùng `<select>`, không hiển thị mũi tên dropdown `▼` để phản ánh đúng chế độ chỉ xem, không cho chỉnh sửa).
   - **Không hiển thị** nút Lưu (`登録` / `保存`), không hiển thị nút Thêm dòng (`+ 行を追加`), và **bỏ hoàn toàn cột `操作` / nút `×` xóa dòng** trong bảng `作業詳細` (cũng bỏ cột rỗng thừa bên phải).
2. **Đóng Modal:**
   - Có nút **`×`** ở góc trên bên phải header của modal (kèm `aria-label="閉じる"` và `title="閉じる"`).
   - Có nút **`キャンセル`** ở góc dưới bên phải footer của modal.
   - Hỗ trợ đóng khi bấm phím `Esc` hoặc click ra ngoài vùng backdrop.
3. **Bám tuyệt đối công thức `BR-02 ~ BR-05`:**
   - Dữ liệu mẫu trên ảnh Figma có số minh họa lệch (`8:20`), nhưng **code BE và FE bắt buộc tuân thủ tuyệt đối `BR-02 ~ BR-05`** (tái sử dụng logic trong `DailyLogMapper.java`):
     - `T = Duration.between(checkInTime, checkOutTime).toMinutes() - breakMinutes`
     - `regularMinutes = Math.min(T, 480)` (tối đa `8:00`)
     - `overtimeMinutes = Math.max(T - 480, 0)`
     - `actualMinutes = regularMinutes + overtimeMinutes`
4. **Định dạng giờ hiển thị trên `POP-05`:**
   - 2 chỉ số lớn (**`所定内勤務時間`**, **`残業時間`**), cột **`合計`** của từng dòng task, và tổng **`合計時間`** cuối bảng `作業詳細`: hiển thị theo định dạng **`H:mm`** (không đệm số `0` ở hàng giờ, VD: `8:00`, `1:20`, `5:00`, `0:00`).
   - Các ô giờ/phút ở `出勤時間` / `退勤時間`: hiển thị bằng `<input type="text" disabled>` giữ 2 chữ số (`08` : `10`, `18` : `30`), không có mũi tên dropdown.
   - Ô `休憩時間`: hiển thị số nguyên phút (`60`) kèm đơn vị `分`.
   - Ô `時間` và `分` trong bảng `作業詳細`: tách từ `effortMinutes` (`hours = Math.floor(effortMinutes / 60)`, `minutes = effortMinutes % 60`, VD: `300` phút → `時間: 5`, `分: 0`, `合計: 5:00`).
5. **Tương thích ngược `API-05` cho `POP-01` & `SCR-03`:**
   - Mở rộng `API-05` trả thêm `userId`, `userName`, `fullname`, `dayOfWeek` (**Phương án 3A**), đồng thời giữ nguyên 100% các trường gốc (`workDate`, `isLocked`, `exists`, `dailyId`, `checkInTime`, `checkOutTime`, `breakMinutes`, `regularMinutes`, `overtimeMinutes`, `actualMinutes`, `details[]`).
   - Nếu ngày truy vấn chưa có log (`daily_logs`), BE vẫn trả `200 OK` với `exists: false`, `dailyId: null`, `details: []` (để `POP-01` dùng chung được). Trên `POP-05` (dù `SCR-05` chỉ cho bấm các ngày đã có log), vẫn xử lý an toàn trường hợp `exists === false` bằng Empty State (`該当する勤怠データがありません`).

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `POP-05`)

### 3.1. Cấu trúc Modal
- **Container:** Overlay tối mờ (`rgba(18, 40, 75, 0.45)`), hộp modal nền `#FFFFFF`, `border-radius: 16px`, `max-width: 820px`, `width: 92%`, `max-height: 90vh`, nội dung cuộn dọc khi nhiều dòng task (`overflow-y: auto`).
- **Styling:** Dùng CSS Variables trong `src/assets/styles/main.css` + `<style scoped>`, **không dùng Tailwind**. Các icon dùng **SVG inline** (`16px`–`20px`), không `npm install` thư viện mới.
- **Header Modal:**
  - Trái: Icon lịch (SVG inline, màu `#0055A0`) + Tiêu đề định dạng **`YYYY年MM月DD日 (曜) {fullname}`** (VD: `2025年04月02日 (水) 山田 太郎`).
    - Nếu `fullname` rỗng/null thì fallback sang `userName`.
    - Map `dayOfWeek`: `MON`→`月`, `TUE`→`火`, `WED`→`水`, `THU`→`木`, `FRI`→`金`, `SAT`→`土`, `SUN`→`日`.
  - Phải: Nút **`×`** (icon-only, có `aria-label="閉じる"`, `title="閉じる"`).

### 3.2. Khu vực 1 — Card `勤怠情報` (Thông tin chấm công)
- Card viền `1px solid #D5E1ED`, `border-radius: 12px`, `padding: 20px`.
- Tiêu đề card: **`勤怠情報`** (chữ đậm `#12284B`).
- **Hàng 1 — Thời gian vào / ra / nghỉ (các ô `<input type="text" disabled>` không mũi tên dropdown):**
  - `出勤時間`: Input giờ (`08`) `:` Input phút (`10`) — cả 2 `disabled`, không mũi tên.
  - `退勤時間`: Input giờ (`18`) `:` Input phút (`30`) — cả 2 `disabled`, không mũi tên.
  - `休憩時間`: Input số phút (`60`) `disabled`, căn giữa trong ô (`text-align: center`), kèm chữ `分`.
- Đường kẻ phân cách ngang mảnh (`1px solid #EDF2F7`).
- **Hàng 2 — 2 Chỉ số giờ tổng hợp (chữ lớn, đậm, `font-variant-numeric: tabular-nums`):**
  - **`所定内勤務時間`**: Hiển thị `H:mm` (VD: `8:00`), màu xanh lá (`#10B981` / `--color-success`).
  - **`残業時間`**: Hiển thị `H:mm` (VD: `1:20`), màu cam (`#F59E0B` / `--color-warning`).

### 3.3. Khu vực 2 — Card `作業詳細` (Chi tiết công việc)
- Card viền `1px solid #D5E1ED`, `border-radius: 12px`, `padding: 20px`.
- Tiêu đề card: **`作業詳細`** (chữ đậm `#12284B`).
- **Bảng 5 cột** (đã sửa `作案` → **`作業`**, bỏ cột `操作` và bỏ cột rỗng thừa bên phải):

| STT | Tên cột (JP) | Nguồn dữ liệu (`details[]`) | Cách hiển thị (Read-only `disabled`) |
| :-: | :--- | :--- | :--- |
| 1 | `プロジェクト` | `projectName` | `<input type="text" disabled>` chỉ hiển thị `projectName` (VD: `Project A`), không mũi tên dropdown. |
| 2 | `作業` | `taskName` | `<input type="text" disabled>` chỉ hiển thị `taskName` (VD: `Coding`), không mũi tên dropdown. |
| 3 | `時間` | `Math.floor(effortMinutes / 60)` | `<input type="text" disabled>` hiển thị số giờ nguyên (VD: `5`), không mũi tên dropdown. |
| 4 | `分` | `effortMinutes % 60` | `<input type="text" disabled>` hiển thị số phút (VD: `0`, `30`), không mũi tên dropdown. |
| 5 | `合計` | `effortMinutes` | Text đậm, `tabular-nums`, định dạng **`H:mm`** (VD: `5:00`, `3:00`). |

- **Dòng tổng cuối bảng (`合計時間`):**
  - Nằm ngay dưới danh sách dòng task (căn phải thẳng hàng cột `合計`), nền badge xanh nhạt (`#EBF3FA`), `border-radius: 6px`, hiển thị **`合計時間 {H:mm}`** (tính từ `SUM(details[].effortMinutes)`, VD: `合計時間 8:00`).
  - Nếu `details` rỗng: hiển thị dòng thông báo `作業詳細データがありません` và `合計時間 0:00`.

### 3.4. Footer Modal & Trạng thái UI
- **Footer:** Căn phải, nút **`キャンセル`** (variant `secondary` / outline) để đóng modal.
- **Trạng thái bắt buộc:**
  - `Loading`: Hiển thị spinner/skeleton bên trong thân modal trong lúc gọi `API-05`.
  - `Empty`: Nếu `exists === false` → hiển thị `該当する勤怠データがありません`.
  - `Error`: Hiển thị thông báo lỗi qua `useNotification().notifyError(...)` (hoặc khung lỗi kèm nút thử lại trong modal); nếu `403` thì đóng modal và thông báo không đủ quyền.

---

## 4. Đặc tả API Contract — `API-05` Mở rộng

### `GET /api/v1/daily-logs/{workDate}`
- **Role:** `MANAGER`, `STAFF`
- **Path Param:**
  - `workDate`: `String` bắt buộc, định dạng `YYYY-MM-DD` (VD: `2025-04-02`). Sai định dạng → `400 VALIDATION_ERROR`.
- **Query Param:**
  - `userId`: `Long` (tùy chọn, mặc định `currentUser.userId`).
    - Nếu `currentUser.role` (sau `.toUpperCase()`) là `STAFF` và `userId != null && !userId.equals(currentUser.userId)` → **`403 FORBIDDEN_ACCESS`**.
    - Nếu `currentUser.role` là `MANAGER` và `userId != null` → kiểm tra user tồn tại với `deleted_at IS NULL`; nếu không tồn tại → **`404 RESOURCE_NOT_FOUND`**.
- **Response `200 OK` (khi đã có bản ghi — `exists: true`):**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "userId": 2,
      "userName": "yamada.taro",
      "fullname": "山田 太郎",
      "workDate": "2025-04-02",
      "dayOfWeek": "WED",
      "isLocked": true,
      "exists": true,
      "dailyId": 102,
      "checkInTime": "08:10",
      "checkOutTime": "18:30",
      "breakMinutes": 60,
      "regularMinutes": 480,
      "overtimeMinutes": 80,
      "actualMinutes": 560,
      "details": [
        {
          "logDetailId": 501,
          "projectId": 1,
          "projectCode": "PRJ-001",
          "projectName": "Project A",
          "taskId": 1,
          "taskCode": "01",
          "taskName": "Coding",
          "effortMinutes": 300
        },
        {
          "logDetailId": 502,
          "projectId": 1,
          "projectCode": "PRJ-001",
          "projectName": "Project A",
          "taskId": 2,
          "taskCode": "02",
          "taskName": "Testing",
          "effortMinutes": 180
        }
      ]
    },
    "timestamp": "2026-11-30T11:00:00"
  }
  ```
- **Response `200 OK` (khi ngày đó chưa có bản ghi — `exists: false`):**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "userId": 2,
      "userName": "yamada.taro",
      "fullname": "山田 太郎",
      "workDate": "2025-04-03",
      "dayOfWeek": "THU",
      "isLocked": true,
      "exists": false,
      "dailyId": null,
      "checkInTime": null,
      "checkOutTime": null,
      "breakMinutes": null,
      "regularMinutes": null,
      "overtimeMinutes": null,
      "actualMinutes": null,
      "details": []
    },
    "timestamp": "2026-11-30T11:00:00"
  }
  ```
- **Quy tắc truy vấn BE:**
  - Chỉ lấy `daily_logs` có `user_id = :targetUserId AND work_date = :workDate AND deleted_at IS NULL`.
  - Chỉ lấy `daily_log_details` có `daily_id = :dailyId AND deleted_at IS NULL`, sắp xếp `log_detail_id ASC`.
  - Join/fetch `projects` và `tasks` (lưu ý: nếu project/task cũ đã từng bị soft-delete sau khi nhân viên đã log trong quá khứ, vẫn ưu tiên hiển thị tên đã gắn thay vì lỗi 500; dùng `JOIN FETCH` để tránh N+1 query).
  - `dayOfWeek`: trả mã 3 chữ cái viết hoa (`MON`, `TUE`, `WED`, `THU`, `FRI`, `SAT`, `SUN`) đồng bộ với `API-04`.
  - `isLocked`: tính theo `BR-14` (`now > 23:59:59 ngày 01 tháng tiếp theo` theo múi giờ `Asia/Ho_Chi_Minh`).

---

## 5. Bảng Dữ liệu Database liên quan (`attendance_db`)

| Bảng | Khóa chính & Kiểu (khớp `Database_attendance.sql`) | Cột sử dụng | Lưu ý |
| :--- | :--- | :--- | :--- |
| `users` | `user_id` (`BIGINT` → `Long`) | `user_id`, `user_name`, `fullname`, `role`, `deleted_at` | Lọc `deleted_at IS NULL`. Không trả `password`. |
| `daily_logs` | `daily_id` (`BIGINT` → `Long`) | `daily_id`, `user_id`, `work_date`, `check_in_time`, `check_out_time`, `break_minutes`, `deleted_at` | Lọc `deleted_at IS NULL`. |
| `daily_log_details` | `log_detail_id` (`BIGINT` → `Long`) | `log_detail_id`, `daily_id`, `project_id`, `task_id`, `effort_minutes`, `deleted_at` | Tạo Entity mới kế thừa `BaseEntity`. Lọc `deleted_at IS NULL`. |
| `projects` | `project_id` (`INT` → `Integer`) | `project_id`, `project_code`, `project_name`, `is_active`, `deleted_at` | Tạo Entity mới kế thừa `BaseEntity`. |
| `tasks` | `task_id` (`INT` → `Integer`) | `task_id`, `task_code`, `task_name`, `department_id`, `deleted_at` | Tạo Entity mới kế thừa `BaseEntity`. |

> **Chú ý kiểu dữ liệu PK:** Kiểm tra trực tiếp `backend/src/main/resources/db/Database_attendance.sql` trước khi khai báo `@Id` cho `Project`, `Task`, `DailyLogDetail` để khớp tuyệt đối `INT` (`Integer`) hay `BIGINT` (`Long`).

---

## 6. Xử lý Lỗi (Error Codes)

| HTTP Status | `errorCode` | Điều kiện phát sinh | Xử lý ở FE (`POP-05`) |
| :-: | :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | `workDate` sai định dạng `YYYY-MM-DD` | Toast lỗi tham số, đóng modal hoặc hiện thông báo lỗi. |
| `401` | `UNAUTHORIZED` | Thiếu / hết hạn JWT Token | Axios interceptor tự chuyển về `/login`. |
| `403` | `FORBIDDEN_ACCESS` | `STAFF` truyền `userId` của người khác | Toast không đủ quyền và đóng modal. |
| `404` | `RESOURCE_NOT_FOUND` | `userId` không tồn tại hoặc đã bị soft-delete | Toast không tìm thấy nhân viên và đóng modal. |
| `500` | `INTERNAL_SERVER_ERROR` | Lỗi hệ thống / CSDL | Toast lỗi hệ thống chung, cho phép đóng modal bằng `×` hoặc `キャンセル`. |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

### Backend (`backend/src/main/java/com/project/app/`)
- **Tạo mới:**
  - `entity/Project.java`, `entity/Task.java`, `entity/DailyLogDetail.java` (kế thừa `BaseEntity`).
  - `repository/ProjectRepository.java`, `repository/TaskRepository.java`, `repository/DailyLogDetailRepository.java`.
  - `dto/response/DailyLogDetailItemResponse.java`, `dto/response/DailyLogDetailResponse.java`.
- **Chỉnh sửa (chỉ bổ sung, không phá vỡ code hiện có):**
  - `repository/DailyLogRepository.java`: Thêm `findByUserIdAndWorkDateAndDeletedAtIsNull(Long userId, LocalDate workDate)`.
  - `mapper/DailyLogMapper.java`: Thêm hàm map `DailyLog` + `List<DailyLogDetail>` → `DailyLogDetailResponse` (tái sử dụng logic tính giờ `BR-02 ~ BR-05`).
  - `service/DailyLogService.java` & `service/impl/DailyLogServiceImpl.java`: Thêm `getDailyLogDetail(String workDate, Long userId)`.
  - `controller/DailyLogController.java`: Thêm `@GetMapping("/{workDate}")` cho `API-05`.
  - `src/test/java/com/project/app/service/DailyLogServiceImplTest.java`: Bổ sung Unit Test cho `API-05`.

### Frontend (`frontend/src/`)
- **Tạo mới:**
  - `components/attendance/EmployeeAttendanceDetailModal.vue` (`POP-05` hoàn chỉnh).
- **Chỉnh sửa (tối thiểu):**
  - `types/attendance.ts`: Bổ sung `DailyLogDetailItem`, `DailyLogDetailResponse`.
  - `api/attendanceApi.ts`: Bổ sung `getDailyLogDetail(workDate: string, userId?: number)`.
  - `views/ManagerAttendanceView.vue`: Thay thế modal placeholder hiện tại bằng `<EmployeeAttendanceDetailModal>` (truyền `open`, `workDate`, `userId` và lắng nghe `@close`).

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito + AssertJ)
1. **Manager xem chi tiết nhân viên khác:** Trả `200 OK` với `exists: true`, đầy đủ `userId`, `userName`, `fullname`, `dayOfWeek`, `regularMinutes` / `overtimeMinutes` đúng `BR-02 ~ BR-05` (kể cả ca qua đêm), và danh sách `details[]` sắp xếp `logDetailId ASC` (không gồm bản ghi `deleted_at IS NOT NULL`).
2. **Ngày chưa có log:** Trả `200 OK` với `exists: false`, `dailyId: null`, `details: []`, vẫn có `userId`, `userName`, `fullname`, `workDate`, `dayOfWeek`, `isLocked`.
3. **Phân quyền `STAFF`:** `STAFF` xem ngày của chính mình → `200 OK`; `STAFF` truyền `userId` người khác → ném `403 FORBIDDEN_ACCESS`.
4. **Nhân viên không tồn tại:** `MANAGER` truyền `userId` không tồn tại hoặc đã soft-delete → ném `404 RESOURCE_NOT_FOUND`.
5. **Sai định dạng ngày:** `workDate = "2025/04/02"` hoặc `"invalid"` → ném `400 VALIDATION_ERROR`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Từ màn `SCR-05`, bấm **`詳細`** (hoặc click dòng ngày) → mở `POP-05` với tiêu đề đúng định dạng `YYYY年MM月DD日 (曜) {fullname}`.
- [ ] Mọi ô trong `勤怠情報` và bảng `作業詳細` đều hiển thị dạng `<input type="text" disabled>` không có mũi tên dropdown (`▼`), không thể sửa; không có nút Lưu/Thêm/Xóa dòng.
- [ ] `所定内勤務時間` (xanh lá) và `残業時間` (cam) hiển thị đúng công thức `BR-02 ~ BR-05` theo định dạng `H:mm`.
- [ ] Bảng `作業詳細` có đúng 5 cột (`プロジェクト`, `作業`, `時間`, `分`, `合計`), chỉ hiện tên `projectName` và `taskName`, cuối bảng có badge `合計時間 {H:mm}` khớp tổng các dòng.
- [ ] Đóng modal hoạt động trơn tru bằng cả 4 cách: nút **`×`**, nút **`キャンセル`**, phím `Esc`, và click ngoài backdrop.
- [ ] `mvn test` (Backend) và `npm run type-check` (Frontend) pass 0 lỗi.