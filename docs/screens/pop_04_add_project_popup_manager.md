# POP-04. Popup Thêm mới / Sửa Dự án – プロジェクト追加・編集ポップアップ

> **Lưu ý đồng bộ:** Tài liệu bám sát `TEMPLATE-screen_3.md`, thiết kế `POP-04` (`image_ceefe9.jpg`), bảng chức năng mục 8 (`image_cee4fd.png`), sơ đồ ER (`projects`, `project_members`), và hợp đồng `API-14` (tạo dự án / kiểm tra trùng `projectCode`). POP-04 **không** dùng `API-15`, `API-16` (đó là API thêm thành viên của `POP-03`). Hãy rà lại đường dẫn endpoint chính xác trong `docs/01-api-contract-and-errors.md` và component UI trong `docs/02-design-system.md` khi đối chiếu code thực tế.

## 1. Thông tin chung

- **Mã màn hình / Popup:** `POP-04`
- **Loại:** Modal (Parent: `SCR-04` – Màn hình Danh sách Dự án / `プロジェクト一覧画面`)
- **Role được phép:** Chỉ `MANAGER` (`上司`)
- **Route (nếu là Main Screen):** Không áp dụng (Modal mở đè trên `SCR-04`)
- **Mục đích:** Cho phép `MANAGER` nhập thông tin tạo dự án mới (`projectName`, `projectCode`) từ màn hình danh sách dự án `SCR-04`, kiểm tra trùng `projectCode` và cập nhật lại danh sách dự án sau khi lưu thành công. Người tạo tự động trở thành manager của dự án (`project_members.is_manager = true`).

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này |
| :--- | :--- | :--- |
| `API-14` | `POST /api/v1/projects` | Tạo mới dự án, body `{ projectName, projectCode }` (POP-04 không gửi `memberIds`); `201 Created`, unwrap `ApiResponse<T>.data` (`projectId`, `projectCode`, `projectName`, `isActive`) |
| `API-12` | `GET /api/v1/projects` | Gọi lại trên màn cha `SCR-04` sau khi đóng `POP-04` để tải lại danh sách dự án mới nhất |
| `API-18` | `PUT /api/v1/projects/{projectId}` | **Chế độ sửa** (xem mục 5): lưu `{ projectName, projectCode }` của dự án đang mở trên `POP-02` |

## 3. Thành phần giao diện & Luồng thao tác

- **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, `ApiResponse<T>`, class `.card` / `.form-input` / `.badge` trong `main.css`.
- **Khu vực Filter / Header:**
  - Icon thêm thư mục/dự án ở bên trái, tiêu đề modal: **`プロジェクトを追加`** (đồng bộ cách đặt tên với `POP-03` `メンバーを追加`).
  - Nút đóng **`×`** ở góc trên bên phải modal.
- **Khu vực chính (Form / Table / Cards):**
  - **Trường 1 – Tên dự án (`projectName`):** Nhãn **`プロジェクト名`** kèm dấu **`*`** màu đỏ (trường bắt buộc), ô nhập liệu (`.form-input`), placeholder ví dụ: `例：勤怠管理システム開発`.
  - **Trường 2 – Mã dự án (`projectCode`):** Nhãn **`プロジェクトコード`** kèm dấu **`*`** màu đỏ (trường bắt buộc), ô nhập liệu (`.form-input`), placeholder ví dụ: `例：BBC123`.
  - **Khu vực nút bấm ở cuối form:**
    - Nút hủy: **`キャンセル`** (`BaseButton` kiểu secondary).
    - Nút xác nhận lưu: **`+ 追加`** (`BaseButton` kiểu primary màu xanh đậm — chỉ hiển thị cho `MANAGER`, bị disable khi đang gửi request).
- **Luồng điều hướng:**
  - Từ màn hình cha `SCR-04` (`プロジェクト一覧画面`), `MANAGER` bấm nút **`+ 新規プロジェクト`** -> mở `POP-04` với form trống.
  - Bấm **`+ 追加`** -> validate phía client -> gọi API tạo dự án -> nếu thành công: tự động đóng `POP-04`, reload danh sách dự án trên `SCR-04` (`API-12`) và hiển thị thông báo thành công qua `notifySuccess`.
  - Bấm **`キャンセル`**, bấm icon **`×`**, hoặc nhấn `Esc` -> không lưu dữ liệu, đóng `POP-04` và giữ nguyên trạng thái của `SCR-04`.

## 4. Validation & Trạng thái UI

- **Validation phía Client (đồng bộ BE):**
  - `projectName`: Bắt buộc (`必須`), trim khoảng trắng đầu/cuối, không để trống, tối đa **`75`** ký tự (khớp `projects.project_name VARCHAR(75)`). **Không** kiểm tra trùng tên (cho phép 2 dự án trùng tên, khác mã).
  - `projectCode`: Bắt buộc (`必須`), trim khoảng trắng đầu/cuối, không để trống, tối đa **`20`** ký tự (khớp `projects.project_code VARCHAR(20)`).
- **Quy tắc phía BE (`API-14`):**
  - Chỉ `MANAGER` được tạo; `STAFF` -> `403 FORBIDDEN_ACCESS`.
  - **Kiểm tra trùng (`重複チェック`):** chỉ theo `projectCode`, so trên **toàn bảng `projects` kể cả bản ghi đã xóa mềm** (`deleted_at IS NOT NULL`), vì DB đặt `UNIQUE(project_code)` cho toàn bảng; so sánh không phân biệt hoa/thường (collation `utf8mb4_unicode_ci`). Trùng -> `409 DUPLICATE_PROJECT_CODE`.
  - **Khôi phục xóa mềm (`論理削除復元`):** **không áp dụng** cho dự án — trùng mã với dự án đã xóa mềm vẫn trả `409`, không khôi phục bản ghi cũ. (Khôi phục xóa mềm chỉ áp dụng cho `project_members` tại `API-16` / `POP-03`.)
  - **Đăng ký mới (`新規登録`):** trong cùng 1 `@Transactional`, lưu `projects` với `is_active = true` và thêm người tạo vào `project_members` với `is_manager = true`.
- **Xử lý Error Code từ BE:**
  - `VALIDATION_ERROR` / `400 Bad Request`: Hiển thị lỗi tương ứng ngay dưới trường `projectName` hoặc `projectCode` và giữ nguyên dữ liệu người dùng đã nhập.
  - `DUPLICATE_PROJECT_CODE` / `409 Conflict`: Khi `projectCode` đã tồn tại (kể cả dự án đã xóa mềm) -> hiển thị lỗi `このプロジェクトコードは既に使用されています。` ngay dưới ô `プロジェクトコード` và giữ nguyên dữ liệu đã nhập.
  - `FORBIDDEN_ACCESS` / `403 Forbidden`: Khi tài khoản không phải `MANAGER` -> hiển thị thông báo lỗi qua `useNotification` và đóng modal.
  - `UNAUTHORIZED` / `401 Unauthorized`: Phiên hết hạn -> xóa state auth và điều hướng về `/login`.
  - Lỗi mạng / `5xx`: Hiển thị thông báo qua `useNotification`, giữ nguyên dữ liệu đã nhập trong form.
- **Trạng thái màn hình:** Default (form mở sẵn với `projectName` và `projectCode` rỗng), Loading (đang submit API, disable nút `+ 追加` và `キャンセル`), Validation Error (hiển thị lỗi bắt buộc/định dạng ngay trên trường tương ứng, giữ nguyên giá trị nhập), Error (hiển thị lỗi từ BE/mạng mà vẫn giữ nguyên giá trị đã nhập).

## 5. Chế độ sửa (`API-18`)

- **Mở từ:** nút **`編集`** trên `POP-02`, chỉ hiện khi `canManageProject = true` (`MANAGER` và là manager active của dự án) và dự án đang hoạt động (`isActive = true`). Modal mở đè lên `POP-02`.
- **Khác biệt so với chế độ thêm:**
  - Tiêu đề: **`プロジェクトを編集`**; nút xác nhận: **`保存`** (`BaseButton` primary, loading `保存中...`).
  - Form điền sẵn `projectName`, `projectCode` hiện tại (lấy từ `API-13`).
  - Ô `projectCode`:
    - `canEditProjectCode = true` (dự án chưa có giờ công): sửa được, validate giống chế độ thêm.
    - `canEditProjectCode = false` (đã có giờ công): `readonly`, kèm chú thích `工数登録済みのためコードは変更できません。` ngay dưới ô.
  - Validation phía client giống chế độ thêm (bắt buộc, trim, 75 / 20 ký tự).
- **Luồng:** bấm **`保存`** -> gọi `API-18` -> thành công: đóng `POP-04`, `notifySuccess` (`プロジェクトを更新しました。`), gọi lại `API-13` trên `POP-02` và cập nhật card trên `SCR-04`. Bấm `キャンセル` / `×` / `Esc` -> chỉ đóng `POP-04`, giữ nguyên `POP-02`.
- **Xử lý Error Code từ BE:**
  - `DUPLICATE_PROJECT_CODE` / `409`: lỗi `このプロジェクトコードは既に使用されています。` dưới ô `プロジェクトコード`, giữ dữ liệu.
  - `VALIDATION_ERROR` / `400`: lỗi theo field (`data.projectName` / `data.projectCode`, VD đổi mã khi đã có giờ công) dưới ô tương ứng; nếu dự án đã bị kết thúc ở nơi khác (không có field) -> `notifyError` với message từ BE, đóng `POP-04` và gọi lại `API-13`.
  - `FORBIDDEN_ACCESS` / `403`: `notifyError('プロジェクトを編集する権限がありません。')`, đóng `POP-04`.
  - `RESOURCE_NOT_FOUND` / `404`: `notifyError('プロジェクトが見つかりませんでした。')`, đóng `POP-04` và `POP-02`.
  - Lỗi mạng / `5xx`: `notifyError`, giữ dữ liệu đã nhập.