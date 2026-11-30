# SCR-01. Màn hình Đăng nhập – ログイン画面

> **Lưu ý đồng bộ:** File spec này bám sát `TEMPLATE-screen.md`, thiết kế giao diện thực tế (`image_e38e67.png`), sơ đồ ER (`image_d7b521.png`), và các tài liệu dự án đã cung cấp. Một số chi tiết đường dẫn/payload (`API-01 ~ API-03`, `01-api-contract-and-errors.md`, `02-design-system.md`) được đối chiếu từ đặc tả API và quy ước trong `TEMPLATE-screen.md` — hãy rà lại khớp với repository code thực tế (`backend/` & `frontend/`) khi bắt đầu cài đặt.

## 1. Thông tin chung

- **Mã màn hình / Popup:** `SCR-01`

- **Loại:** Main Screen

- **Role được phép:** Public (Chưa đăng nhập; áp dụng cho cả `STAFF` và `MANAGER` sau khi xác thực)

- **Route (nếu là Main Screen):** `/login`

- **Mục đích:** Cho phép người dùng (`STAFF` và `MANAGER`) đăng nhập vào hệ thống bằng mã/tài khoản nhân viên (`アカウント` / `user_name`) và mật khẩu (`パスワード` / `password` đã mã hóa BCrypt), nhận token/phiên làm việc và điều hướng vào màn hình chính theo quyền.

## 2. API sử dụng (`/api/v1/...`)

| Mã API   | Method & Endpoint         | Mục đích gọi trên màn này                                                                                                                                                                                                                                                     |
| -------- | ------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `API-01` | `POST /api/v1/auth/login` | Gửi `userName` (tương ứng trường `アカウント` / `users.user_name`) và `password` (`パスワード` / `users.password`) để xác thực BCrypt, trả về `accessToken` / thông tin phiên và thông tin `user` ('userID', `role`, `departmentId`, `fullname`, `userName`) bọc trong `ApiResponse<T>` |
| `API-03` | `GET /api/v1/auth/me`     | Kiểm tra phiên/token hiện tại khi người dùng mở `/login` hoặc tải lại trang (`F5`); nếu đã đăng nhập hợp lệ thì tự động chuyển hướng tới màn hình chính                                                                                                                       |

## 3. Thành phần giao diện & Luồng thao tác

- **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, `ApiResponse<T>`, class `.card` / `.form-input` trong `main.css` (hoặc design system tương đương của frontend).

- **Khu vực Filter / Header:** Không có bộ lọc hay thanh điều hướng phức tạp; trang hiển thị dạng card căn giữa trên nền sáng chuyển sắc xanh nhạt phía trên. Bên trong card gồm biểu tượng đồng hồ ở đầu, tiêu đề **`勤怠管理システム`**, không có link quên mật khẩu trên thiết kế này.

- **Khu vực chính (Form / Table / Cards):**
  - **Nhãn & ô nhập tài khoản (`アカウント` — field `userName`):** placeholder **`アカウントを入力してください`**, ô input dạng text.

  - **Nhãn & ô nhập mật khẩu (`パスワード` — field `password`):** placeholder **`パスワードを入力してください`**, ô input dạng password (mặc định ẩn ký tự) kèm icon con mắt ở góc phải để bật/tắt hiển thị mật khẩu.

  - **Thông báo lỗi xác thực inline:** hiển thị ngay phía trên nút đăng nhập bằng chữ đỏ kèm icon cảnh báo khi sai thông tin, ví dụ: **`アカウントまたはパスワードが正しくありません`**.

  - **Nút đăng nhập (`ログイン`):** nút màu xanh đậm chiều rộng đầy card (`BaseButton`), gửi `POST /api/v1/auth/login` và khóa tạm thời trong lúc đang gửi (`Loading`) để tránh bấm đúp.

- **Luồng điều hướng:**
  - Mở `/login` khi đã có phiên/token hợp lệ (`API-03` thành công) -> tự động chuyển hướng sang màn hình chính (như danh sách chấm công tháng `/daily-logs`).

  - Bấm **`ログイン`** và `API-01` trả về thành công (`200 OK`) -> lưu `accessToken` / thông tin `user`, hiển thị thông báo thành công (`notifySuccess`), phân quyền theo `role` (`STAFF` / `MANAGER`) và điều hướng vào màn hình chính.

  - Đăng nhập thất bại -> giữ nguyên trên /login, giữ lại userName, xóa trống ô password, hiển thị dòng lỗi inline アカウントまたはパスワードが正しくありません.

## 4. Validation & Trạng thái UI

- **Validation phía Client (đồng bộ BE):**
  - Tài khoản (`userName` / `アカウント`): bắt buộc (`必須`), không để trống hoặc chỉ chứa khoảng trắng.

  - Mật khẩu (`password` / `パスワード`): bắt buộc (`必須`), không để trống; phía BE kiểm tra khớp hash BCrypt (`password_matches`) và tài khoản còn hiệu lực (`users.deleted_at IS NULL`).

- **Xử lý Error Code từ BE:**
  - `VALIDATION_ERROR` / `400 Bad Request`: Hiển thị thông báo đầu vào chưa hợp lệ / còn trống trường bắt buộc.

  - `UNAUTHORIZED` / `INVALID_CREDENTIALS` / `401 Unauthorized`: Hiển thị thông báo **`アカウントまたはパスワードが正しくありません`**.

  - Các lỗi khác ngoài danh sách trên: hiển thị thông báo lỗi chung qua useNotification.

  - Lỗi mạng / `5xx`: Hiển thị thông báo lỗi hệ thống qua `useNotification` và giữ nguyên dữ liệu đã nhập.

- **Trạng thái màn hình:** Default (card form sẵn sàng nhập), Loading (đang gọi `API-03` khi mở trang hoặc `API-01` khi bấm `ログイン`, disable nút submit), Validation Error (báo lỗi thiếu trường bắt buộc), Error (hiển thị lỗi xác thực inline `アカウントまたはパスワードが正しくありません` hoặc toast lỗi mạng/server, giữ username, xóa password).
