# SCR-03 & POP-01 (kèm POP-01A). Đăng ký & Chỉnh sửa chấm công ngày – 日別勤怠登録・詳細修正

## 1. Thông tin chung

- **Mã màn hình / Popup:**
  - **`POP-01`** (`DailyLogModal.vue`): Modal đăng ký mới chấm công ngày (`日別勤怠登録`), mở từ nút `+ 作成` trên `SCR-02`.
  - **`POP-01A`** (`DatePickerPopup.vue`): Calendar Popover chọn ngày đối tượng (`対象日`) bên trong `POP-01`.
  - **`SCR-03`** (`DailyLogEditView.vue`): Màn hình chi tiết & chỉnh sửa chấm công ngày (`日別勤怠詳細・修正`).
- **Role được phép:** Cả `STAFF` và `MANAGER` sau khi xác thực (chỉ thao tác với dữ liệu chấm công của **chính mình**).
- **Route & Kiến trúc điều hướng:**
  - **Main Screen (`SCR-03`):** Route `/daily-logs/:workDate` (`workDate` định dạng `YYYY-MM-DD`, ví dụ `/daily-logs/2026-12-03`). **KHÔNG có phân trang**.
  - **2 cách mở `SCR-03`:**
    1. **Cách 1:** Từ màn `SCR-02` (`/daily-logs`), người dùng nhấn nút **`修正`** tại dòng ngày đã đăng ký.
    2. **Cách 2:** Ngay sau khi nhấn nút **`登録`** và tạo mới thành công trên `POP-01`, hệ thống tự động đóng `POP-01` và chuyển hướng sang `/daily-logs/:workDate` (`SCR-03`).
- **Ngôn ngữ hiển thị & Quy ước trường bắt buộc:**
  - Toàn bộ nhãn giao diện, placeholder, popup xác nhận và **tất cả thông báo lỗi** (kể cả lỗi trả về từ Backend) bắt buộc hiển thị **100% bằng tiếng Nhật**.
  - Mọi trường bắt buộc hiển thị dấu **`*` màu đỏ** cạnh nhãn (thay cho badge `必須`), gồm: `対象日*` (`POP-01`), `出勤時間*`, `退勤時間*`, `休憩時間*`, và các cột bảng công việc: `プロジェクト*`, `作業*`, `時間*`, `分*`.

---

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích sử dụng |
| :--- | :--- | :--- |
| `API-04` | `GET /api/v1/daily-logs?month=YYYY-MM&recordedOnly=false&size=31` | Lấy danh sách ngày trong tháng kèm `dailyId` (kiểm tra ngày đã đăng ký), `dayType`, `holidayName`, `holidayType` (`NATIONAL` \| `COMPANY`) cho `POP-01A` và xác định ngày mặc định khi mở `POP-01`. |
| `API-05` | `GET /api/v1/daily-logs/{workDate}` | Lấy thông tin chấm công và danh sách chi tiết công việc của ngày `workDate` để hiển thị/nạp dữ liệu trên `SCR-03`. |
| `API-06` | `GET /api/v1/master/tasks` | Lấy danh sách công việc thuộc phòng ban của user hiện tại + công việc chung toàn công ty (`department_id IS NULL`). |
| `API-07` | `POST /api/v1/daily-logs` | Tạo mới bản ghi chấm công ngày từ `POP-01` (`201 Created`). |
| `API-08` | `PUT /api/v1/daily-logs/{dailyId}` | Cập nhật bản ghi chấm công ngày từ `SCR-03` (`200 OK`). |
| `API-12` | `GET /api/v1/projects?memberOnly=true&isActive=true&page=1&size=100` | Lấy danh sách dự án đang hoạt động (`isActive = true`) mà user hiện tại đang là thành viên active (`BR-16`, áp dụng cho cả `STAFF` lẫn `MANAGER`). |

---

## 3. Thành phần giao diện & Quy tắc thao tác UI/UX

### 3.1. Ô chọn Ngày đối tượng (`対象日*`) & Lịch `POP-01A` (`DatePickerPopup.vue`)
- **Giá trị mặc định khi mở `POP-01`:**
  - Hệ thống kiểm tra trạng thái ngày hôm nay qua `API-04`:
    - Nếu hôm nay **chưa đăng ký** (`dailyId == null`) và chưa khóa sổ -> tự động điền sẵn **ngày hôm nay**.
    - Nếu hôm nay **đã đăng ký thành công** (`dailyId != null`) hoặc không hợp lệ -> **để trống** và hiển thị placeholder màu xám **`日付を選択してください`** để người dùng chủ động mở lịch chọn ngày khác.
- **Điều kiện chọn ngày trên `POP-01A`:**
  - **Được phép chọn (active):** Các ngày trong quá khứ hoặc hôm nay **chưa từng đăng ký** (`dailyId == null`) **VÀ** vẫn còn trong hạn khóa sổ tháng (`BR-14`).
  - **Không được chọn (inactive / mờ `opacity: 0.48`, không gạch ngang):**
    - Ngày tương lai (`workDate > today`).
    - Ngày thuộc tháng đã khóa sổ (sau `23:59:59` ngày `01` tháng kế tiếp).
    - Ngày đã có bản ghi chấm công (`dailyId != null` — chỉnh sửa qua nút `修正` trên `SCR-02`).
- **Hệ màu phân biệt các loại ngày trên `POP-01A` (kể cả khi active hay inactive):**
  - **Ngày thường:** Chữ mặc định trên nền trắng.
  - **Thứ Bảy (`土曜`):** Chữ xanh dương (`#0284c7`) trên nền trắng thoáng.
  - **Chủ Nhật (`日曜`):** Chữ đỏ (`#dc2626`) trên nền trắng thoáng.
  - **Ngày lễ Nhật Bản (`祝日` — `holidays.holiday_type = 'NATIONAL'`):** Khoanh tròn nền hồng đỏ (`#ffe4e6`), viền đỏ đậm (`1.5px solid #e11d48`), chữ đỏ sẫm (`#be123c`) kèm chấm đỏ bên dưới số ngày.
  - **Ngày nghỉ công ty (`会社休日` — `holidays.holiday_type = 'COMPANY'`):** Khoanh tròn nền vàng kem (`#fef3c7`), viền cam (`1.5px solid #f59e0b`), chữ nâu cam (`#b45309`) kèm chấm cam bên dưới số ngày.
  - **Ngày đang chọn (`selected`):** Nền xanh đậm (`#0055a0`), chữ trắng.
- **Tooltip & Footer trên `POP-01A`:**
  - Khi hover vào **ngày lễ Nhật** hoặc **ngày nghỉ công ty**: chỉ hiển thị tooltip chứa đúng tên `holiday_name` trong DB (ví dụ: `昭和の日`, `年末年始休暇`). Ngày thường, Thứ Bảy, Chủ Nhật không hiện tooltip giải thích.
  - Chú thích cuối lịch (Legend) chỉ hiển thị 2 mục: **`祝日`** và **`会社休日`**, bên phải là nút **`今日`**:
    - Nếu hôm nay **chưa đăng ký**: bấm `今日` sẽ nhảy về tháng hiện tại, chọn luôn ngày hôm nay và đóng lịch.
    - Nếu hôm nay **đã đăng ký rồi**: khi đang xem tháng khác thì nút `今日` sáng để bấm nhảy nhanh về tháng hiện tại; khi đang ở sẵn tháng hiện tại thì nút `今日` tự động mờ (`disabled`) đồng bộ với ô ngày hôm nay.

### 3.2. Khu vực Thông tin chấm công (`勤怠情報`)
- **`出勤時間*` (Giờ đến) & `退勤時間*` (Giờ về):**
  - Trường bắt buộc; chọn qua 2 dropdown: Giờ (`00` ~ `23`) và Phút (`00`, `10`, `20`, `30`, `40`, `50`). Mặc định khi tạo mới: `08:00` – `17:00`.
  - Viền và mũi tên dropdown hiển thị màu đen sắc nét.
- **`休憩時間*` (Thời gian nghỉ giải lao):**
  - **Trường bắt buộc (`NOT NULL`)**, đơn vị phút (`分`), mặc định khi mở `POP-01` là **`60`**.
  - **Không** tự động ép về `0` theo khung giờ trưa `12:00–13:00`; người dùng được tự chọn/nhập bất kỳ số nguyên **`>= 0`**, **chia hết cho `10`**, tối đa **`1430`** phút và phải **nhỏ hơn tổng thời lượng ca làm việc** (`breakMinutes < shiftMinutes`).
  - Nút mũi tên tăng/giảm (spin button) trong ô `休憩時間` luôn hiển thị rõ màu đen trên nền trắng (không cần hover mới hiện).
- **Hiển thị tính toán tự động (Real-time):**
  - `所定内勤務時間` (màu xanh lá đậm `#10b981`) và `残業時間` (màu cam đậm `#f59e0b`) tự động cập nhật ngay khi đổi giờ đến, giờ về hoặc thời gian nghỉ.

### 3.3. Khu vực Chi tiết công việc (`作業詳細`)
- Cạnh tiêu đề `作業詳細` luôn hiển thị dòng chú thích rõ ràng: **`※ 1件以上・最大20件まで入力してください`**.
- **Trạng thái mặc định của dòng Task mới** (khi vừa mở `POP-01` hoặc khi bấm `+ 行を追加` trên `POP-01` / `SCR-03`):
  - `プロジェクト*`: để trống, hiển thị placeholder **`選択してください`** màu xám.
  - `作業*`: mặc định bị khóa (**`disabled`**) và hiển thị placeholder **`プロジェクトを先に選択`** cho đến khi người dùng chọn `プロジェクト*` trước.
  - `時間*`: chọn từ `0` đến `24` (mặc định `0` hiển thị màu xám placeholder; `> 0` hiển thị chữ đậm).
  - `分*`: chọn `{0, 10, 20, 30, 40, 50}` (mặc định `0` hiển thị màu xám placeholder; `> 0` hiển thị chữ đậm).
  - Viền và mũi tên của tất cả ô `<select>` luôn hiển thị rõ nét.
- **Quy tắc liên động `プロジェクト*` → `作業*` (Dự án chung `COMMON` ↔ Công việc chung):**
  - Khi chọn dự án chung (`projectCode = 'COMMON'`, VD: `社内共通`) -> dropdown `作業*` mở khóa và **chỉ hiển thị** các công việc chung toàn công ty (`department_id IS NULL` / `isCommon = true`, VD: `91 朝礼`, `92 社内連絡`, `93 清掃`).
  - Khi chọn dự án thường (`projectCode != 'COMMON'`) -> dropdown `作業*` mở khóa và **chỉ hiển thị** các công việc thuộc phòng ban user trực thuộc (`isCommon = false`).
  - Khi đổi `プロジェクト*` trên cùng 1 dòng -> nếu `作業*` đang chọn không còn khớp nhóm mới thì tự động reset `作業*` về trống.
- **Quy tắc giữ dự án đã rời / đã kết thúc trên `SCR-03` (`BR-16`):**
  - Trên `SCR-03`, với các dòng công việc đã tồn tại từ trước trong ngày mà user đã bị gỡ khỏi dự án (`離脱`) hoặc dự án đã kết thúc (`is_active = false`), dropdown `プロジェクト*` của **riêng dòng cũ đó** vẫn hiển thị **nguyên tên dự án** (lấy từ `API-05`) để user có thể giữ nguyên khi cập nhật ngày cũ.
  - Các dòng khác và dòng mới thêm (`+ 行を追加`) chỉ hiển thị danh sách dự án đang tham gia và đang hoạt động (`API-12`).
- **Thao tác dòng:**
  - Nút `+ 行を追加` bị disable khi đã đạt tối đa **20 dòng**.
  - Nút xóa dòng (`×`) bị disable khi chỉ còn duy nhất **1 dòng**.
- **Badge `合計時間`:** Đặt ở góc dưới bên phải bảng Task, đổi sang nền đỏ cảnh báo nếu tổng thời lượng các dòng Task chưa khớp với thời gian làm việc thực tế $T$.

### 3.4. Hiển thị lỗi, Nút lưu & Popup xác nhận hủy thay đổi (`isDirty`)
- **Nút hành động ở footer:**
  - Trên `POP-01` (tạo mới): cụm nút **`キャンセル`** / **`登録`**.
  - Trên `SCR-03` (chỉnh sửa — áp dụng cho cả 2 đường đi vào màn hình): cụm nút **`キャンセル`** / **`更新`**.
- **Vị trí hiển thị lỗi:**
  - **Lỗi kiểm tra nhập liệu / nghiệp vụ** (thiếu trường, lệch tổng giờ Gokei, trùng ngày `409`, tháng khóa sổ `422`...): hiển thị tại **thanh báo lỗi cố định ngay phía trên cụm nút `キャンセル` / `登録` (hoặc `更新`)** (nằm ngoài vùng cuộn của modal để người dùng luôn nhìn thấy ngay lập tức mà không cần cuộn lên đầu).
  - **Lỗi hệ thống / phân quyền / hết phiên** (`401`, `403`, `404`, `500`): hiển thị bằng Toast `notifyError(...)` góc dưới bên phải đồng nhất toàn hệ thống.
  - **Tự động ẩn lỗi:** Ngay khi người dùng thay đổi bất kỳ dữ liệu nào trên form, thanh thông báo lỗi tự động biến mất.
- **Xác nhận hủy khi có thay đổi dữ liệu (`isDirty`):**
  - Áp dụng trên cả `POP-01` (nút `キャンセル`, nút `×`, click nền ngoài) và `SCR-03` (nút `キャンセル`, nút quay lại `←`):
    - Nếu **chưa thay đổi dữ liệu** so với lúc mở form (`isDirty == false`): đóng modal / quay về `/daily-logs` ngay lập tức.
    - Nếu **đã thay đổi dữ liệu** (`isDirty == true`): hiển thị popup xác nhận **`入力内容の破棄`** với 2 lựa chọn **`入力を続ける`** (ở lại) và **`破棄して閉じる`** (hủy thay đổi & đóng).

---

## 4. Quy tắc tính toán & Validation (Đồng bộ FE & BE)

### 4.1. Công thức tính thời gian (`BR-01 ~ BR-07`)
- **Ca qua đêm & Ca tối đa 24 giờ (`BR-02`):**
  - Ngày ghi nhận chấm công (`workDate`) luôn tính theo **ngày bắt đầu ca**.
  - Nếu **`checkOutTime <= checkInTime`**: hệ thống hiểu giờ về thuộc ngày hôm sau và cộng thêm **24 giờ (`+1440` phút)** vào `checkOutMinutes` khi tính toán.
    - *Ví dụ 1:* Vào `22:00`, về `02:00` -> ca dài `4:00` (`240` phút).
    - *Ví dụ 2:* Vào `08:00`, về `08:00` -> ca dài tối đa **`24:00` (`1440` phút)**.
- **Thời gian làm việc thực tế ($T$):**
  $$\text{shiftMinutes} = \text{adjustedCheckOutMinutes} - \text{checkInMinutes}$$
  $$T = \text{shiftMinutes} - \text{breakMinutes}$$
  *(Bắt buộc $\text{breakMinutes} \ge 0$, chia hết cho $10$, và $\text{breakMinutes} < \text{shiftMinutes}$ để $T \ge 10$ phút).*
- **Thời gian định mức (`BR-03` – `所定内勤務時間`):** $\text{regularMinutes} = \min(T, 480)$.
- **Thời gian tăng ca (`BR-04` – `残業時間`):** $\text{overtimeMinutes} = \max(T - 480, 0)$ *(áp dụng giống nhau cho ngày thường, cuối tuần, ngày lễ và ngày nghỉ công ty)*.
- **Tổng thời gian thực tế (`BR-05`):** $\text{actualMinutes} = \text{regularMinutes} + \text{overtimeMinutes} = T$.

### 4.2. Danh sách kiểm tra hợp lệ khi nhấn `登録` (`POP-01`) / `更新` (`SCR-03`)
1. **`対象日` bắt buộc (`POP-01`):** Chưa chọn ngày -> `対象日を選択してください。`.
2. **Cấm ngày tương lai (`BR-14`):** `workDate > today` -> `422 FUTURE_DATE_NOT_ALLOWED` (`未来の日付は登録できません。`).
3. **Khóa sổ tháng (`BR-14`):** Quá `23:59:59` ngày `01` của tháng kế tiếp -> `422 MONTH_LOCKED` (`この月は締め切り済みのため登録できません。` / `修正できません。`). Trên `SCR-03`, nếu `isLocked == true` thì toàn bộ ô nhập và nút `更新` bị khóa kèm cảnh báo chỉ xem.
4. **Trùng ngày khi tạo mới (`API-07`):** Đã tồn tại bản ghi active của `(userId, workDate)` -> `409 DUPLICATE_WORK_DATE` (`この日付は既に登録済みです。勤怠一覧の「修正」から編集してください。`).
5. **Ràng buộc `休憩時間` (`BR-01, BR-02`):**
   - Để trống -> `休憩時間を入力してください。`
   - `< 0` hoặc `% 10 != 0` -> `休憩時間は0以上かつ10分単位で入力してください。`
   - `>= shiftMinutes` -> `休憩時間は勤務時間より短く入力してください。`
6. **Ràng buộc danh sách công việc (`BR-06, BR-12, BR-13, BR-16`):**
   - Số dòng: `1 <= details.size() <= 20`. Nếu tất cả các dòng đều đang để trống hoàn toàn -> báo `作業詳細を1件以上入力してください。`.
   - Từng dòng phải chọn đủ `projectId` và `taskId` -> thiếu báo `N行目のプロジェクトと作業を選択してください。`.
   - **Kiểm tra thành viên & trạng thái dự án (`BR-16`):**
     - Khi tạo mới (`API-07`): chỉ chấp nhận `projectId` đang hoạt động (`is_active = true`) mà user đang là thành viên active.
     - Khi chỉnh sửa (`API-08`): chấp nhận `(dự án đang tham gia & đang hoạt động) ∪ (các projectId đã có sẵn trong bản ghi dailyId trước khi sửa)`. Gắn mới dự án đã rời / đã kết thúc -> `400 VALIDATION_ERROR`.
   - **Kiểm tra cặp Dự án chung `COMMON` ↔ Công việc chung:**
     - Nếu `projectCode == 'COMMON'` thì bắt buộc `task.departmentId == null` (`isCommon = true`), sai -> FE báo `N行目の共通プロジェクトには共通作業を選択してください。`, BE trả `400 VALIDATION_ERROR`.
     - Nếu `projectCode != 'COMMON'` thì bắt buộc `task.departmentId == currentUser.departmentId` (`isCommon = false`), sai -> FE báo `N行目の通常プロジェクトには部門作業を選択してください。`, BE trả `400 VALIDATION_ERROR`.
   - Thời lượng mỗi dòng Task: **`10 <= effortMinutes <= 1440`** (`0:10` đến tối đa **`24:00`**) và chia hết cho `10` -> sai báo `N行目の作業時間は0:10〜24:00（10分単位）で入力してください。`.
7. **Đối chiếu tổng thời gian công việc (`BR-07` – Gokei Check):**
   - Bắt buộc $\sum \text{details[].effortMinutes} == T$. Nếu lệch -> BE trả `400 EFFORT_MISMATCH`, FE hiển thị rõ `作業時間合計（X:XX）が実労働時間（Y:YY）と一致しません。` và chặn lưu.
