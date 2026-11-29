# SCR-02. Luồng Đăng xuất – ログアウト処理

> **Lưu ý đồng bộ:** Hệ thống không có màn hình Logout riêng; đăng xuất là một luồng xử lý (action flow) kích hoạt từ nút/mục `ログアウト` trên Header hoặc menu người dùng của các màn hình đã đăng nhập và điều hướng trực tiếp về màn hình đăng nhập (`/login`). Hãy rà lại endpoint/error code (`API-02`, `01-api-contract-and-errors.md`, `02-design-system.md`) cho khớp với repository code thực tế (`backend/` & `frontend/`).

## 1. Thông tin chung

- Luồng thao tác Đăng xuất gắn trên Header / Menu người dùng của các màn hình đã đăng nhập

- **Loại:** Action Flow (Không có màn hình riêng; kích hoạt từ Header / User Menu trên Main Screen và chuyển thẳng về `SCR-01` `/login`)

- **Role được phép:** `STAFF`, `MANAGER` (Người dùng đang có phiên/token hợp lệ)

- **Route (nếu là Main Screen):** Không có route riêng; kích hoạt tại route hiện tại và điều hướng về `/login`

- **Mục đích:** Kết thúc phiên làm việc/token hiện tại, xóa dữ liệu phiên phía Client và đưa người dùng quay trở lại màn hình đăng nhập (`SCR-01` `/login`).

## 2. API sử dụng (`/api/v1/...`)

| Mã API   | Method & Endpoint          | Mục đích gọi trên màn này                                                                                                                                                     |
| -------- | -------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `API-02` | `POST /api/v1/auth/logout` | Gửi yêu cầu kết thúc/hủy phiên hoặc token hiện tại phía Backend (kèm `Authorization: Bearer <token>` hoặc cookie phiên theo chuẩn dự án), bọc phản hồi trong `ApiResponse<T>` |

## 3. Thành phần giao diện & Luồng thao tác

- **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, `ApiResponse<T>`, class `.badge` / `.card` trong `main.css` (hoặc component Header/Menu có sẵn của frontend).

- **Khu vực Filter / Header:** Không có bộ lọc; nút/mục **`ログアウト`** nằm trên Header chung hoặc menu thông tin người dùng của các màn hình đã đăng nhập (kèm thông tin nhận diện cơ bản như tên hiển thị / vai trò `STAFF` hoặc `MANAGER` nếu có).

- **Khu vực chính (Form / Table / Cards):** Không có form hay trang riêng cho Logout; chỉ có nút/hành động **`ログアウト`** kích hoạt luồng đăng xuất.

- **Luồng điều hướng:**
  - Người dùng đang ở màn hình đã đăng nhập và bấm **`ログアウト`** -> gọi `API-02` (`POST /api/v1/auth/logout`) và khóa nút tạm thời trong lúc xử lý (`Loading`) để tránh bấm nhiều lần.

  - Khi `API-02` xử lý xong (hoặc token/phiên phía BE đã hết hạn): xóa `accessToken` / thông tin `user` lưu ở Client (store/state/storage), hiển thị thông báo phù hợp qua `useNotification` (`notifySuccess`), và điều hướng trực tiếp về màn hình đăng nhập (`/login`).

  - Sau khi quay về `/login`, nếu người dùng bấm Back hoặc truy cập trực tiếp các route bảo vệ -> route guard chặn và giữ/đưa lại về `/login`.

## 4. Validation & Trạng thái UI

- **Validation phía Client (đồng bộ BE):**
  - Kiểm tra trạng thái đăng nhập hiện tại; nếu token/phiên đã rỗng hoặc hết hạn thì bỏ qua gọi lặp không cần thiết, xóa sạch state local và chuyển thẳng về `/login`.

  - Phía BE kiểm tra token/phiên hợp lệ (hoặc xử lý an toàn khi token đã hết hạn) và không để lộ dữ liệu nhạy cảm.

- **Xử lý Error Code từ BE:**
  - `UNAUTHORIZED` / `401 Unauthorized`: Phiên/token đã hết hạn hoặc không hợp lệ -> Client vẫn dọn dẹp state đăng nhập và chuyển về `/login`.

  - `FORBIDDEN_ACCESS` / `403 Forbidden`: Hiển thị thông báo lỗi qua `useNotification` nếu có quy định phân quyền đặc thù.

  - Lỗi mạng / `5xx`: Hiển thị thông báo lỗi qua `useNotification`; nếu ưu tiên đảm bảo an toàn phiên local thì dọn state và đưa về `/login` sau thông báo.

- **Trạng thái màn hình:** Default (nút `ログアウト` sẵn sàng trên Header/Menu), Loading (đang gọi `API-02`, disable nút `ログアウト` để tránh bấm trùng), Error (hiển thị thông báo qua `useNotification` khi gặp lỗi mạng/server bất thường).
