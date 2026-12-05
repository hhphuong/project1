# Screen Specification: POP-08 — 勤怠詳細ポップアップ［個人用］（【画面8】）

> **Mục tiêu tài liệu:** Đặc tả kỹ thuật chi tiết cho Backend (Spring Boot 3.3.5) và Frontend (Vue 3 / TypeScript) để AI Agent triển khai đúng ngữ cảnh, đúng hợp đồng API, tương thích ngược 100% với `POP-01`/`SCR-03`/`POP-05`, và gắn trực tiếp vào màn hình chấm công cá nhân `SCR-02` (`AttendanceListView.vue`).
>
> **Tài liệu bắt buộc đọc kèm:** `AGENTS.md`, `.agents/rules/01-business-rules.md`, `.agents/rules/02-backend-springboot.md`, `.agents/rules/03-frontend-vue3.md`, `docs/01-api-contract-and-errors.md`, `docs/02-design-system.md`, `docs/03-db-reference.md`.

---

## 1. Thông tin Tổng quan (Metadata)

| Hạng mục | Giá trị |
| :--- | :--- |
| **Mã Popup** | `POP-08` (`【画面8】勤怠詳細ポップアップ［個人用］`) |
| **Màn hình gọi (Parent)** | `SCR-02` (`AttendanceListView.vue` — `/attendance`) |
| **Kích hoạt mở Popup** | Người dùng (`STAFF` hoặc `MANAGER`) bấm nút **`詳細`** tại cột `操作` trên bảng danh sách chấm công cá nhân `SCR-02` |
| **Vai trò được phép** | **`STAFF`**, **`MANAGER`** — chỉ xem được dữ liệu chấm công của **chính tài khoản đang đăng nhập** (`userId == currentUser.userId`). Nếu truyền `userId` của người khác khi role là `STAFF` → BE trả `403 FORBIDDEN_ACCESS`. |
| **API liên quan** | `API-05`: `GET /api/v1/daily-logs/{workDate}` (không truyền `userId`, BE tự lấy `currentUser.userId` từ JWT) |
| **Chế độ thao tác** | **Read-only 100%** (thuần xem chi tiết 1 ngày chấm công, mọi ô input/select đều `disabled`, không có nút Lưu/Sửa/Xóa; nếu muốn sửa người dùng thao tác ở nút `修正` $\rightarrow$ `SCR-03` trên `SCR-02`) |
| **Phạm vi ngoài task** | Không sửa logic tạo/sửa (`API-07`, `API-08`, `POP-01`, `SCR-03`), không sửa luồng tra cứu toàn công ty của `SCR-05` / `POP-05` |

---

## 2. Quy tắc Cốt lõi (Chống hiểu nhầm cho AI)

1. **Chế độ Read-only 100% dạng Form khóa (`disabled`):**
   - Giữ nguyên bố cục form 2 khối (`勤怠情報` và `作業詳細`) khớp thiết kế mockup, nhưng **tất cả các ô input/select đều ở trạng thái `disabled`** (nền xám nhạt, viền `#D5E1ED`, không cho nhập liệu hay mở dropdown).
   - **Không hiển thị** nút Lưu (`登録` / `保存`), không hiển thị nút Thêm dòng (`+ 行を追加`), và **bỏ hoàn toàn cột `操作` / nút `×` xóa dòng** trong bảng `作業詳細`.
   - Người dùng mở được `POP-08` trên **mọi ngày đã chấm công** kể cả khi tháng đã khóa sổ (`isLocked = true`).
2. **Đóng Modal:**
   - Có nút **`×`** ở góc trên bên phải header của modal (kèm `aria-label="閉じる"` và `title="閉じる"`).
   - Có nút **`キャンセル`** ở góc dưới bên phải footer của modal.
   - Hỗ trợ đóng khi bấm phím `Esc` hoặc click ra ngoài vùng backdrop.
3. **Bám tuyệt đối công thức `BR-02 ~ BR-05`:**
   - Code BE và FE bắt buộc tuân thủ tuyệt đối công thức tính giờ chuẩn của dự án (tái sử dụng `DailyLogMapper.java`):
     $$T = \text{Duration.between}(\text{checkInTime}, \text{checkOutTime}).\text{toMinutes}() - \text{breakMinutes}$$
     $$\text{regularMinutes} = \min(T, 480), \quad \text{overtimeMinutes} = \max(T - 480, 0), \quad \text{actualMinutes} = \text{regularMinutes} + \text{overtimeMinutes}$$
4. **Định dạng giờ hiển thị trên `POP-08`:**
   - 2 chỉ số lớn (**`所定内勤務時間`**, **`残業時間`**), cột **`合計`** của từng dòng task, và badge tổng **`合計時間`** cuối bảng `作業詳細`: hiển thị theo định dạng **`H:mm`** (không đệm số `0` ở hàng giờ khi `< 10` giờ, VD: `8:00`, `2:00`, `1:00`, `10:00`, `0:00`).
   - Các ô giờ/phút ở `出勤時間` / `退勤時間`: giữ 2 chữ số (`08` : `00`, `19` : `00`).
   - Ô `休憩時間`: hiển thị số nguyên phút (`60`) kèm đơn vị `分`.
   - Ô `時間` và `分` trong bảng `作業詳細`: tách từ `effortMinutes` (`hours = Math.floor(effortMinutes / 60)`, `minutes = effortMinutes % 60`, VD: `480` phút → `時間: 8`, `分: 0`, `合計: 8:00`).
5. **Tái sử dụng trực tiếp `API-05` (không tạo API mới):**
   - `POP-08` gọi trực tiếp `GET /api/v1/daily-logs/{workDate}` (`API-05`) đã được mở rộng cho `POP-05`.
   - Nếu ngày truy vấn chưa có log (`exists === false`), vẫn xử lý an toàn bằng Empty State (`該当する勤怠データがありません`).

---

## 3. Yêu cầu Giao diện & Thành phần UI (Khớp Design `POP-08`)

### 3.1. Cấu trúc Modal
- **Container:** Overlay tối mờ (`rgba(18, 40, 75, 0.45)`), hộp modal nền `#FFFFFF`, `border-radius: 16px`, `max-width: 820px`, `width: 92%`, `max-height: 90vh`, nội dung cuộn dọc khi nhiều dòng task (`overflow-y: auto`).
- **Styling:** Dùng CSS Variables trong `src/assets/styles/main.css` + `<style scoped>`, **không dùng Tailwind**. Các icon dùng **SVG inline** (`16px`–`20px`), không cài thêm thư viện ngoài.
- **Header Modal:**
  - Trái: Icon lịch (SVG inline, màu `#0055A0`) + Tiêu đề định dạng **`YYYY年MM月DD日 (曜) {fullname}`** (VD: `2026年12月02日 (水) 佐藤 健司`).
    - Nguồn `fullname`: Lấy từ response `API-05` (`data.fullname`), nếu rỗng/null thì fallback sang `currentUser.fullname` hoặc `currentUser.userName` trong Auth Store.
    - Map `dayOfWeek`: `MON`→`月`, `TUE`→`火`, `WED`→`水`, `THU`→`木`, `FRI`→`金`, `SAT`→`土`, `SUN`→`日`.
  - Phải: Nút **`×`** (icon-only, có `aria-label="閉じる"`, `title="閉じる"`).

### 3.2. Khu vực 1 — Card `勤怠情報` (Thông tin chấm công)
- Card viền `1px solid #D5E1ED`, `border-radius: 12px`, `padding: 20px`.
- Tiêu đề card: **`勤怠情報`** (chữ đậm `#12284B`).
- **Hàng 1 — Thời gian vào / ra / nghỉ (các ô `disabled`):**
  - `出勤時間`: Ô giờ (`08`) `:` Ô phút (`00`) — cả 2 `disabled`.
  - `退勤時間`: Ô giờ (`19`) `:` Ô phút (`00`) — cả 2 `disabled`.
  - `休憩時間`: Ô số phút (`60`) `disabled` + chữ `分`.
- Đường kẻ phân cách ngang mảnh (`1px solid #EDF2F7`).
- **Hàng 2 — 2 Chỉ số giờ tổng hợp (chữ lớn, đậm, `font-variant-numeric: tabular-nums`):**
  - **`所定内勤務時間`**: Hiển thị `H:mm` (VD: `8:00`), màu xanh lá (`#10B981` / `--color-success`).
  - **`残業時間`**: Hiển thị `H:mm` (VD: `2:00`), màu cam (`#F59E0B` / `--color-warning`).

### 3.3. Khu vực 2 — Card `作業詳細` (Chi tiết công việc)
- Card viền `1px solid #D5E1ED`, `border-radius: 12px`, `padding: 20px`.
- Tiêu đề card: **`作業詳細`** (chữ đậm `#12284B`).
- **Bảng 5 cột** (bỏ cột `操作` và bỏ nút thêm/xóa dòng):

| STT | Tên cột (JP) | Nguồn dữ liệu (`details[]`) | Cách hiển thị (Read-only `disabled`) |
| :-: | :--- | :--- | :--- |
| 1 | `プロジェクト` | `projectName` | Input/Box `disabled` hiển thị tên dự án (VD: `Project001`). |
| 2 | `作業` | `taskName` | Input/Box `disabled` hiển thị tên công việc (VD: `要件確認・設計`, `実装・単体テスト`, `朝礼`). |
| 3 | `時間` | `Math.floor(effortMinutes / 60)` | Input/Box `disabled` căn giữa hiển thị số giờ nguyên (VD: `8`, `1`). |
| 4 | `分` | `effortMinutes % 60` | Input/Box `disabled` căn giữa hiển thị số phút (VD: `0`, `30`). |
| 5 | `合計` | `effortMinutes` | Text đậm, căn phải, `tabular-nums`, định dạng **`H:mm`** (VD: `8:00`, `1:00`). |

- **Dòng tổng cuối bảng (`合計時間`):**
  - Nằm ngay dưới danh sách dòng task (căn phải thẳng hàng cột `合計`), nền badge xanh nhạt (`#EBF3FA`), `border-radius: 6px`, hiển thị **`合計時間 {H:mm}`** (tính từ `SUM(details[].effortMinutes)` / `actualMinutes`, VD: `合計時間 10:00`).
  - Nếu `details` rỗng: hiển thị dòng thông báo `作業詳細データがありません` và `合計時間 0:00`.

### 3.4. Footer Modal & Trạng thái UI
- **Footer:** Căn phải, nút **`キャンセル`** (variant `secondary` / outline viền `#D5E1ED`, nền trắng, chữ `#12284B`) để đóng modal.
- **Trạng thái bắt buộc:**
  - `Loading`: Hiển thị spinner/skeleton bên trong thân modal trong lúc gọi `API-05`.
  - `Empty`: Nếu `exists === false` → hiển thị `該当する勤怠データがありません`.
  - `Error`: Hiển thị thông báo lỗi qua `useNotification().notifyError(...)`; nếu `403` thì đóng modal và thông báo không đủ quyền.

---

## 4. Đặc tả API Contract — `API-05`

### `GET /api/v1/daily-logs/{workDate}`
- **Role:** `STAFF`, `MANAGER`
- **Path Param:**
  - `workDate`: `String` bắt buộc, định dạng `YYYY-MM-DD` (VD: `2026-12-02`). Sai định dạng → `400 VALIDATION_ERROR`.
- **Query Param:**
  - `userId`: `Long` (tùy chọn — ở `POP-08` mở từ `SCR-02` **không truyền**, BE mặc định lấy `currentUser.userId` từ JWT SecurityContext).
- **Response `200 OK` (khi đã có bản ghi — `exists: true`):**
  ```json
  {
    "success": true,
    "message": "OK",
    "data": {
      "userId": 1,
      "userName": "sato kenji",
      "fullname": "佐藤 健司",
      "workDate": "2026-12-02",
      "dayOfWeek": "WED",
      "isLocked": false,
      "exists": true,
      "dailyId": 102,
      "checkInTime": "08:00",
      "checkOutTime": "19:00",
      "breakMinutes": 60,
      "regularMinutes": 480,
      "overtimeMinutes": 120,
      "actualMinutes": 600,
      "details": [
        {
          "logDetailId": 501,
          "projectId": 1,
          "projectCode": "P001",
          "projectName": "Project001",
          "taskId": 1,
          "taskCode": "01",
          "taskName": "要件確認・設計",
          "effortMinutes": 480
        },
        {
          "logDetailId": 502,
          "projectId": 1,
          "projectCode": "P001",
          "projectName": "Project001",
          "taskId": 2,
          "taskCode": "02",
          "taskName": "実装・単体テスト",
          "effortMinutes": 60
        },
        {
          "logDetailId": 503,
          "projectId": 1,
          "projectCode": "P001",
          "projectName": "Project001",
          "taskId": 91,
          "taskCode": "91",
          "taskName": "朝礼",
          "effortMinutes": 60
        }
      ]
    },
    "timestamp": "2026-12-04T21:30:00"
  }
  ```
- **Quy tắc truy vấn BE:**
  - Chỉ lấy `daily_logs` có `user_id = :currentUserId AND work_date = :workDate AND deleted_at IS NULL`.
  - Chỉ lấy `daily_log_details` có `daily_id = :dailyId AND deleted_at IS NULL`, sắp xếp `log_detail_id ASC`.
  - Join/fetch `projects` và `tasks` (dùng `JOIN FETCH` tránh N+1 query; vẫn hiển thị tên project/task lịch sử nếu master bị soft-delete sau này).

---

## 5. Bảng Dữ liệu Database liên quan (`attendance_db`)

| Bảng | Khóa chính & Kiểu | Cột sử dụng | Lưu ý |
| :--- | :--- | :--- | :--- |
| `users` | `user_id` (`BIGINT` → `Long`) | `user_id`, `user_name`, `fullname`, `role`, `deleted_at` | Lọc `deleted_at IS NULL`. Không trả `password`. |
| `daily_logs` | `daily_id` (`BIGINT` → `Long`) | `daily_id`, `user_id`, `work_date`, `check_in_time`, `check_out_time`, `break_minutes`, `deleted_at` | Lọc `deleted_at IS NULL`. |
| `daily_log_details` | `log_detail_id` (`BIGINT` → `Long`) | `log_detail_id`, `daily_id`, `project_id`, `task_id`, `effort_minutes`, `deleted_at` | Lọc `deleted_at IS NULL`. |
| `projects` | `project_id` (`INT` → `Integer`) | `project_id`, `project_code`, `project_name`, `deleted_at` | Join lấy `projectName`. |
| `tasks` | `task_id` (`INT` → `Integer`) | `task_id`, `task_code`, `task_name`, `deleted_at` | Join lấy `taskName`. |

---

## 6. Xử lý Lỗi (Error Codes)

| HTTP Status | `errorCode` | Điều kiện phát sinh | Xử lý ở FE (`POP-08`) |
| :-: | :--- | :--- | :--- |
| `400` | `VALIDATION_ERROR` | `workDate` sai định dạng `YYYY-MM-DD` | Toast lỗi tham số, đóng modal hoặc hiện thông báo lỗi. |
| `401` | `UNAUTHORIZED` | Thiếu / hết hạn JWT Token | Axios interceptor tự chuyển về `/login`. |
| `403` | `FORBIDDEN_ACCESS` | `STAFF` truyền `userId` của người khác | Toast không đủ quyền và đóng modal. |
| `404` | `RESOURCE_NOT_FOUND` | Bản ghi ngày đã bị xóa hoặc không tồn tại | Toast không tìm thấy dữ liệu, đóng modal và tải lại `SCR-02`. |
| `500` | `INTERNAL_SERVER_ERROR` | Lỗi hệ thống / CSDL | Toast lỗi hệ thống chung, cho phép đóng modal bằng `×` hoặc `キャンセル`. |

---

## 7. Cấu trúc File dự kiến & Phạm vi Cô lập (Scope Control)

### Backend (`backend/src/main/java/com/project/app/`)
- **Tái sử dụng nguyên vẹn `API-05` (`GET /api/v1/daily-logs/{workDate}`)** từ `DailyLogController.java` & `DailyLogServiceImpl.java` (đã hỗ trợ lấy chi tiết theo `currentUser` khi không truyền `userId`). Không cần tạo thêm endpoint mới.

### Frontend (`frontend/src/`)
- **Tạo mới:**
  - `components/attendance/AttendanceDetailModal.vue` (`POP-08` hoàn chỉnh cho màn hình cá nhân `SCR-02`).
- **Chỉnh sửa (tối thiểu):**
  - `types/attendance.ts`: Tái sử dụng `DailyLogDetailItem`, `DailyLogDetailResponse`.
  - `api/attendanceApi.ts`: Tái sử dụng `getDailyLogDetail(workDate: string)` (không truyền `userId`).
  - `views/AttendanceListView.vue` (`SCR-02`): Gắn `<AttendanceDetailModal>` mở khi bấm nút **`詳細`** ở cột `操作` (truyền `open`, `workDate` và lắng nghe `@close`).

---

## 8. Tiêu chí Nghiệm thu & Test Cases (Checklist)

### 8.1. Backend Unit Tests (JUnit 5 + Mockito)
1. **Xem chi tiết ngày của chính mình (`API-05`):** `STAFF` và `MANAGER` gọi `GET /api/v1/daily-logs/{workDate}` (không truyền `userId`) → trả `200 OK` với `exists: true`, đầy đủ `fullname`, `dayOfWeek`, `regularMinutes` / `overtimeMinutes` đúng `BR-02 ~ BR-05`, và danh sách `details[]` sắp xếp `logDetailId ASC` (loại trừ `deleted_at IS NOT NULL`).
2. **Bảo mật dữ liệu cá nhân:** `STAFF` truyền `userId` của người khác → ném `403 FORBIDDEN_ACCESS`.
3. **Ngày chưa có log:** Trả `200 OK` với `exists: false`, `dailyId: null`, `details: []`.

### 8.2. Frontend / QA Manual Checklist
- [ ] Từ màn `SCR-02` (`勤怠一覧`), bấm nút **`詳細`** tại cột `操作` → mở `POP-08` với tiêu đề đúng định dạng `YYYY年MM月DD日 (曜) {fullname}` (VD: `2026年12月02日 (水) 佐藤 健司`).
- [ ] Mọi ô trong thẻ `勤怠情報` (`出勤時間`, `退勤時間`, `休憩時間`) và bảng `作業詳細` đều ở trạng thái khóa (`disabled`), không thể chỉnh sửa; không có nút Lưu/Thêm/Xóa dòng.
- [ ] `所定内勤務時間` (màu xanh lá, VD: `8:00`) và `残業時間` (màu cam, VD: `2:00`) hiển thị đúng công thức `BR-02 ~ BR-05` theo định dạng `H:mm`.
- [ ] Bảng `作業詳細` có đúng 5 cột (`プロジェクト`, `作業`, `時間`, `分`, `合計`), hiển thị tên `projectName` và `taskName`, tách đúng giờ/phút từ `effortMinutes`, và cuối bảng có badge `合計時間 {H:mm}` khớp tổng các dòng.
- [ ] Khi tháng đã khóa sổ (`isLocked = true`): nút `修正` trên `SCR-02` bị ẩn nhưng nút **`詳細`** vẫn hiển thị và mở xem được `POP-08` bình thường.
- [ ] Đóng modal hoạt động trơn tru bằng cả 4 cách: nút **`×`**, nút **`キャンセル`**, phím `Esc`, và click ngoài backdrop.
- [ ] `mvn test` (Backend) và `npm run type-check` (Frontend) pass 0 lỗi.