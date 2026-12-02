# POP-01. Popup chấm công ngày và log các task – 日別勤怠登録ポップアップ／Log Work

## 1. Thông tin chung

- **Mã màn hình / Popup:** `SCR-03` (Popup đăng ký/chỉnh sửa: `POP-01`)
- **Loại:** Popup và Main Screen
- **Role được phép:** Cả `STAFF` và `MANAGER` sau khi xác thực
- **Route (đề xuất kiến trúc cho Vue Router):**
  - **Phân tích:** Theo luồng điều hướng ở mục 3, từ màn danh sách/lịch chấm công `SCR-02` ấn `+ 作成` sẽ mở popup `POP-01` để nhập dữ liệu; sau khi đăng ký thành công thì chuyển sang màn xem/chi tiết chấm công theo ngày `SCR-03` (nơi gọi `API-05` `GET /api/v1/daily-log/{workDate}` để hiển thị thông tin vừa đăng ký và cho phép chỉnh sửa lại qua `POP-01`).
  - **Đề xuất:**
    - **Main Screen (`SCR-03`):** Có route riêng gắn tham số ngày làm việc để hỗ trợ reload trang, bookmark và điều hướng trực tiếp sau khi lưu thành công:
      - Route đề xuất: `/daily-logs/:workDate` (ví dụ: `/daily-logs/2026-11-30`, với `workDate` định dạng `YYYY-MM-DD`).
    - **Popup (`POP-01`):** Triển khai dưới dạng Modal Component tái sử dụng (`DailyLogModal.vue` / `LogWorkModal.vue`) nhúng trên `SCR-02` (chế độ tạo mới) và `SCR-03` (chế độ chỉnh sửa), không cần tách route độc lập (hoặc dùng query param tùy chọn như `?modal=edit` nếu cần giữ trạng thái mở modal).
- **Mục đích:** Cho phép người dùng (`STAFF` và `MANAGER`) ở trạng thái đang đăng nhập được chọn ngày để đăng ký chấm công, chọn giờ check-in, check-out, thời gian nghỉ và điền danh sách các task thực hiện trong ngày hôm đó.

---

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này |
| :--- | :--- | :--- |
| `API-07` | `POST /api/v1/daily-logs` | Gửi thông tin đăng ký/cập nhật ngày làm việc, gồm: `workDate`, `checkInTime`, `checkOutTime`, `breakMinutes` và danh sách công việc (tối thiểu 1 công việc, tối đa 20 công việc), gồm: `projectId`, `taskId`, `effortMinutes`. |
| `API-06` | `GET /api/v1/master/task` | Lấy danh sách các task thuộc phòng ban mà user hiện tại trực thuộc. *(Lưu ý: cần kết hợp thêm API lấy danh sách project active mà user là member hoặc manager cho dropdown Project).* |
| `API-05` | `GET /api/v1/daily-log/{workDate}` | Lấy thông tin chấm công và chi tiết task mà người dùng đã đăng ký thành công cho ngày `workDate` để hiển thị ra màn hình `SCR-03` (và nạp dữ liệu ban đầu khi mở `POP-01` ở chế độ chỉnh sửa). |

---

## 3. Thành phần giao diện & Luồng thao tác

- **Nguyên tắc chung:** Tái sử dụng các UI components dùng chung trong dự án nếu có (Modal, DatePicker, TimeDropdown, Select, FormError, Button...).
- **Phạm vi dữ liệu:** Cho phép người dùng đăng ký và chỉnh sửa thông tin chấm công của ngày được chọn, bao gồm:
  - Ngày đối tượng (`workDate`)
  - Giờ đến (`checkInTime`)
  - Giờ về (`checkOutTime`)
  - Thời gian nghỉ giải lao (`breakMinutes`)
  - Chi tiết thời gian thực hiện công việc theo từng dự án / đầu việc (tối thiểu 1 dòng, tối đa 20 dòng Task).

### Quy tắc nhập giờ & lựa chọn dữ liệu
- Giờ đến và giờ về là trường bắt buộc (`NOT NULL`).
- Dropdown giờ của giờ đến / giờ về chỉ cho phép chọn giờ từ `00` đến `23`.
- Dropdown phút của giờ đến / giờ về chỉ cho phép chọn: `00`, `10`, `20`, `30`, `40`, `50`.
- Giờ về có thể được ghi nhận trong cùng ngày hoặc ngày hôm sau (tương ứng với giờ về được cộng thêm $24$ giờ so với mốc thời gian của ngày bắt đầu ca làm việc).
- Trường hợp giờ về nhỏ hơn giờ đến, hệ thống hiểu giờ về thuộc ngày hôm sau và tự động cộng thêm $24$ giờ khi tính thời gian làm việc:
  - *Ví dụ:* Giờ đến `22:00`, giờ về `02:00` ngày hôm sau được tính là $4$ tiếng ($26:00 - 22:00$) trước khi trừ thời gian nghỉ.
- Thời gian nghỉ phải nằm trong khoảng thời gian của ca làm việc.
- Ngày ghi nhận chấm công được xác định theo **ngày bắt đầu ca làm việc**. Trường hợp ca làm việc kéo dài qua ngày hôm sau, toàn bộ thời gian làm việc vẫn được ghi nhận vào ngày bắt đầu ca.
- Khi log task:
  - **Trường Project:** Dropdown chỉ hiển thị những project mà user hiện tại tham gia (với vai trò `member` hoặc `manager`) **VÀ** dự án đó phải đang `active`.
  - **Trường Công việc (Task):** Dropdown chỉ hiển thị những công việc thuộc phòng ban mà user đó trực thuộc (từ `API-06`).

### Luồng điều hướng
1. Tại màn `SCR-02`, người dùng nhấn nút **`+ 作成`** $\rightarrow$ hiển thị popup `POP-01`.
2. Trên `POP-01`, người dùng chọn/tích vào ô **Ngày đối tượng** $\rightarrow$ hiển thị DatePicker để chọn ngày làm việc.
3. Sau khi điền đầy đủ thông tin hợp lệ và nhấn nút **Đăng ký (登録)**:
   - Gọi `API-07` (`POST /api/v1/daily-logs`).
   - Nếu đăng ký thành công $\rightarrow$ đóng `POP-01`, điều hướng sang màn `SCR-03` (`/daily-logs/{workDate}`) và gọi `API-05` để hiển thị dữ liệu vừa đăng ký.
4. Nếu nhấn nút **Cancel (キャンセル)** $\rightarrow$ đóng `POP-01` (không lưu thay đổi) và quay về màn hình trước đó (`SCR-02` hoặc `SCR-03`).

---

## 4. Validation & Trạng thái UI

### 4.1. Quy tắc tính toán thời gian (Business Rules)

Hệ thống tự động tính toán real-time trên UI và kiểm tra lại ở Backend: **Thời gian làm việc thực tế ($T$)**, **Thời gian định mức**, và **Thời gian tăng ca ($OT$)** dựa trên giờ đến, giờ về, thời gian nghỉ và tổng thời gian công việc:

- **BR-01 (Định dạng nhập giờ đến/giờ về):**
  - Giờ đến và giờ về được nhập bằng Dropdown: giờ `00` đến `23`, phút `00`, `10`, `20`, `30`, `40`, `50`.
  - Cả hai đều là trường bắt buộc.
- **BR-02 (Thời gian làm việc thực tế $T$ & Thời gian nghỉ):**
  $$T = \text{Giờ về} - \text{Giờ đến} - \text{Thời gian nghỉ}$$
  - Giờ về được xác định theo thời điểm thực tế kết thúc ca làm việc. Nếu ca làm việc kéo dài qua ngày hôm sau (giờ về $<$ giờ đến), hệ thống cộng thêm $24$ giờ vào giờ về khi tính toán.
  - **Quy tắc xác định thời gian nghỉ:**
    - Nếu giờ kết thúc làm việc trước `12:00` **và** giờ bắt đầu làm việc sau `13:00` thì thời gian nghỉ được tự động tính bằng $0$.
    - Các trường hợp còn lại, thời gian nghỉ được xác định theo dữ liệu nhập của người dùng (nếu không nhập thì tính bằng $0$).
- **BR-03 (Thời gian định mức – 所定内勤務時間):**
  $$\text{Thời gian định mức} = \min(T, 8\text{ giờ})$$
  - Thời gian định mức được xác định theo thời gian làm việc thực tế, tối đa $8$ giờ/ngày ($480$ phút). Nếu $T < 8$ giờ thì thời gian định mức bằng $T$.
- **BR-04 (Thời gian tăng ca – 残業時間 / OT):**
  $$\text{OT} = \max(T - 8\text{ giờ}, 0)$$
  - OT là phần thời gian làm việc thực tế vượt quá $8$ giờ/ngày.
- **BR-05 (Tổng thời gian làm việc thực tế – 実労働時間):**
  $$\text{実労働時間} = \text{所定内勤務時間} + \text{残業時間} = T$$
- **BR-06 (Định dạng thời lượng từng Task):**
  - Thời gian của từng Task được nhập bằng Dropdown giờ `00` đến `30` và phút `00`, `10`, `20`, `30`, `40`, `50`.
  - Đây là **thời lượng tích lũy** của từng Task (không phải giờ đồng hồ), nên các giá trị như `24:00`, `25:00`, `26:00`... được chấp nhận để biểu diễn thời lượng Task.
- **BR-07 (Đối chiếu tổng thời gian công việc / Gokei – 作業時間合計):**
  $$\sum \text{Thời gian các Task trong ngày} = \text{所定内勤務時間} + \text{残業時間} = T$$
  - Tổng thời gian công việc (`作業時間合計` / Gokei) của tất cả Task trong ngày phải bằng chính xác thời gian làm việc thực tế $T$. Nếu hai giá trị không khớp, dữ liệu không hợp lệ, hệ thống hiển thị thông báo lỗi và chặn không cho lưu.
- **BR-08 (Tổng thời gian theo từng dự án):**
  - `作業時間合計` của từng dự án được tính bằng tổng thời gian Gokei của các Task thuộc dự án đó trong ngày.
  - OT được phân loại ở cấp nhân viên/ngày theo quy tắc `BR-04`. Tổng Gokei của tất cả Task trong ngày được dùng để đối chiếu với tổng thời gian định mức + OT theo `BR-07`.

### 4.2. Quy tắc kiểm tra dữ liệu đầu vào (Validation Rules)

Chỉ cho phép lưu dữ liệu vào CSDL (tạo mới hoặc cập nhật) sau khi vượt qua toàn bộ các điều kiện kiểm tra sau:

1. **Ngày trong tương lai:** Không cho phép nhập/đăng ký kết quả làm việc thực tế cho ngày trong tương lai (`workDate > currentDate`).
   - *Ví dụ:* Nếu ngày hiện tại là `14/10/2024` thì không thể nhập cho ngày `15/10/2024` trở đi.
2. **Ngày làm việc hợp lệ:** Hỗ trợ đăng ký chấm công vào tất cả các ngày: ngày làm việc bình thường, Thứ Bảy, Chủ Nhật và ngày lễ (`holidays`).
3. **Khóa sổ tháng (Deadline chỉnh sửa):**
   - Người dùng chỉ được phép đăng ký/chỉnh sửa dữ liệu trong thời hạn cho phép.
   - Sau **`23:59` ngày đầu tiên (`01`) của tháng tiếp theo**, toàn bộ dữ liệu chấm công của tháng trước bị khóa và không được phép tạo mới hay chỉnh sửa.
4. **Bắt buộc & Bước nhảy 10 phút:**
   - Giờ đến và giờ về là bắt buộc.
   - Giờ đến, giờ về (`00` đến `23` giờ), thời gian nghỉ và thời gian từng Task (`00` đến `30` giờ) đều phải tuân thủ đơn vị phút là bội số của $10$ (`00`, `10`, `20`, `30`, `40`, `50`).
5. **Ca làm việc qua đêm:**
   - Khi giờ về nhỏ hơn giờ đến, tự động cộng thêm $24$ giờ vào giờ về khi tính toán (ví dụ: đến `22:00`, về `02:00` ngày hôm sau được hiểu là `26:00`, tổng ca $4$ giờ).
6. **Ràng buộc thời gian nghỉ:**
   - Thời gian nghỉ phải $\ge 0$ và nằm trong khoảng thời gian của ca làm việc ($\text{Thời gian nghỉ} < \text{Giờ về} - \text{Giờ đến}$).
7. **Số lượng dòng Task:**
   - Phải có ít nhất $1$ bản ghi công việc và **không vượt quá $20$ bản ghi công việc** trong một ngày ($1 \le N_{\text{task}} \le 20$).
   - Mỗi dòng Task bắt buộc chọn `projectId`, `taskId` và `effortMinutes > 0`.
8. **Khớp tổng thời gian (Gokei Check):**
   - Kiểm tra $\sum \text{effortMinutes} = T$. Nếu không khớp, hiển thị thông báo lỗi rõ ràng trên UI và disable/chặn hành động lưu.