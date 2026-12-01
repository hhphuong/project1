# POP-02. Popup Chi tiết Dự án – プロジェクト詳細ポップアップ

> **Lưu ý đồng bộ:** Tài liệu bám sát `docs/screens/TEMPLATE-screen.md`, thiết kế giao diện `POP-02`, sơ đồ ER (`projects`, `project_members`, `users`, `departments`) và phạm vi `API-13`. Hãy rà lại đường dẫn endpoint chính xác trong `docs/01-api-contract-and-errors.md` và component UI trong `docs/02-design-system.md` khi đối chiếu code thực tế.

## 1. Thông tin chung

- **Mã màn hình / Popup:** `POP-02`
- **Loại:** Modal (Parent: `SCR-04` – Màn hình Danh sách Dự án / `プロジェクト一覧画面`)
- **Role được phép:** `STAFF`, `MANAGER`. `STAFF`: Read-only, chỉ xem dự án mình đang tham gia (`project_members` active). `MANAGER`: xem mọi dự án, thấy thêm nút `+ メンバー追加` (mở `POP-03`) và nút gỡ thành viên (`API-17`).
- **Route (nếu là Main Screen):** Không áp dụng (Modal mở đè trên màn hình cha `SCR-04`)
- **Mục đích:** Hiển thị thông tin cơ bản của dự án (`projectName`, `projectCode`) và danh sách thành viên tham gia dự án ở chế độ chỉ đọc; riêng `MANAGER` có thêm lối vào `POP-03` để thêm thành viên và có thể gỡ thành viên (không phải manager, không phải chính mình) khỏi dự án.

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này |
| :--- | :--- | :--- |
| `API-13` | `GET /api/v1/projects/{projectId}` | Tải thông tin chi tiết dự án (`projectId`, `projectCode`, `projectName`, `isActive`, `canAddMember`) và danh sách thành viên (`members`: `userId`, `userName`, `fullname`, `departmentName`, `isManager`) khi mở `POP-02` (unwrap `ApiResponse<T>.data`) |
| `API-17` | `DELETE /api/v1/projects/{projectId}/members/{userId}` | `MANAGER` gỡ (xóa mềm) một thành viên khỏi dự án sau khi xác nhận; thành công thì gọi lại `API-13` (unwrap `ApiResponse<T>.data`) |

## 3. Thành phần giao diện & Luồng thao tác

- **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, `ApiResponse<T>`, class `.card` / `.badge` trong `main.css`.
- **Khu vực Filter / Header:**
  - Icon thư mục ở bên trái, tiêu đề hiển thị tên dự án (`projectName`, VD: **`プロジェクトA`**).
  - Badge mã dự án ngay bên dưới tên dự án: **`プロジェクトコード : {projectCode}`** (VD: `プロジェクトコード : 1234567`).
  - Nút đóng **`×`** ở góc trên bên phải của Modal.
- **Khu vực chính (Form / Table / Cards):**
  - **Tiêu đề danh sách:** **`メンバーリスト`** kèm badge tổng số thành viên **`{members.length}名`** (FE tự đếm, VD: `3名`). Nút `+ メンバー追加` **chỉ hiển thị khi `canAddMember = true`** (`MANAGER`); với `STAFF` ẩn hoàn toàn. Nếu dự án đã kết thúc (`isActive = false`) thì nút bị disable kèm `title`: `終了したプロジェクトにはメンバーを追加できません。`
  - **Danh sách thành viên (`members`):** Hiển thị dạng danh sách từng dòng, mỗi dòng gồm:
    - Avatar tròn: icon người (SVG outline), không hiển thị chữ; màu nền/màu icon chọn theo `userId` từ bảng 6 tông nhạt (xanh dương, xanh lá, vàng, hồng, tím, xám) để cùng một người luôn cùng màu.
    - Tên tài khoản thành viên (`userName`, VD: `sato kenji`); rê chuột hiển thị họ tên (`fullname`) qua `title`.
    - Badge vai trò ở bên phải theo `isManager`: `true` -> **`マネージャー`**, `false` -> **`メンバー`**.
    - **Nút gỡ thành viên (`API-17`):** Icon-only hình thùng rác (`aria-label` / `title`: `{userName}をプロジェクトから外す`) ở cuối dòng. Chỉ hiển thị khi `canAddMember = true`, thành viên đó **không** phải `isManager` và **không** phải chính người đang đăng nhập.
  - **Hộp xác nhận gỡ thành viên:** Tiêu đề **`メンバーを外す`**, nội dung **`{userName}さんをプロジェクトから外しますか？`**, chú thích `外したメンバーは「＋ メンバー追加」から再度追加できます。`, 2 nút **`キャンセル`** (secondary) và **`外す`** (danger, disable khi đang gửi request).
  - **Khu vực Footer:** Nút **`閉じる`** (`BaseButton` kiểu secondary) căn phải để đóng popup.
- **Luồng điều hướng:**
  - Từ màn hình cha `SCR-04` (`プロジェクト一覧画面`), `STAFF` / `MANAGER` bấm vào một thẻ/dòng dự án -> mở `POP-02` và gọi `API-13` theo `projectId`.
  - `MANAGER` bấm `+ メンバー追加` -> mở `POP-03`; thêm thành công thì gọi lại `API-13` và hiện `notifySuccess`.
  - `MANAGER` bấm nút gỡ trên một dòng thành viên -> mở hộp xác nhận -> bấm **`外す`** -> gọi `API-17` -> thành công: `notifySuccess` (`{userName}さんをプロジェクトから外しました。`), gọi lại `API-13` và cập nhật card tương ứng trên `SCR-04`. Bấm `キャンセル`, nhấn `Esc` hoặc click nền mờ -> chỉ đóng hộp xác nhận, giữ nguyên `POP-02`.
  - Bấm nút **`閉じる`**, bấm icon **`×`**, hoặc click vùng nền mờ bên ngoài -> đóng `POP-02` và quay lại trạng thái hiển thị của `SCR-04` (không làm thay đổi dữ liệu).

## 4. Validation & Trạng thái UI

- **Validation phía Client (đồng bộ BE):**
  - Không có trường nhập liệu trên `POP-02` (chế độ chỉ đọc).
  - Gỡ thành viên (`API-17`): BE kiểm tra role `MANAGER`, dự án tồn tại, người bị gỡ đang là thành viên active, không phải chính mình và không có `is_manager = true` (dự án luôn còn ít nhất 1 manager); hợp lệ thì `UPDATE project_members SET deleted_at = NOW()`. Cho phép gỡ cả khi dự án đã kết thúc.
  - Phía BE kiểm tra `projectId` hợp lệ, dự án chưa bị xóa mềm (`projects.deleted_at IS NULL`), nếu role là `STAFF` thì user hiện tại phải thuộc danh sách thành viên active (`project_members.user_id = currentUserId AND project_members.deleted_at IS NULL`); `MANAGER` được xem mọi dự án. Danh sách `members` chỉ gồm `project_members.deleted_at IS NULL` và `users.deleted_at IS NULL`.
- **Xử lý Error Code từ BE:**
  - `FORBIDDEN_ACCESS` / `403 Forbidden`: Khi `STAFF` cố truy cập chi tiết dự án mà mình không tham gia -> hiển thị thông báo lỗi qua `useNotification` và đóng popup.
  - `RESOURCE_NOT_FOUND` / `404 Not Found`: Khi dự án không tồn tại hoặc đã bị xóa -> hiển thị thông báo lỗi qua `useNotification` và đóng popup.
  - `UNAUTHORIZED` / `401 Unauthorized`: Phiên đăng nhập hết hạn -> do interceptor của `axiosClient.ts` tự xóa `accessToken` và chuyển về `/login`; modal không cần xử lý riêng.
  - Lỗi mạng / `5xx`: Hiển thị thông báo lỗi qua `useNotification` trên trạng thái Error của modal.
  - Khi gỡ thành viên (`API-17`):
    - `VALIDATION_ERROR` / `400`: Gỡ chính mình hoặc gỡ manager -> đóng hộp xác nhận, hiển thị message từ BE qua `useNotification`.
    - `RESOURCE_NOT_FOUND` / `404`: Thành viên đã bị gỡ trước đó -> thông báo `このメンバーは既にプロジェクトから外れています。` và gọi lại `API-13`.
    - `FORBIDDEN_ACCESS` / `403`: Thông báo `メンバーを外す権限がありません。`
    - Lỗi mạng / `5xx`: Thông báo `メンバーを外せませんでした。`, giữ nguyên danh sách.
- **Trạng thái màn hình:** Default (hiển thị đầy đủ tên dự án, mã dự án và danh sách thành viên), Loading (hiển thị trạng thái đang tải khi gọi `API-13`), Empty State (nếu `members` rỗng thì hiển thị `0名` và thông báo chưa có thành viên), Error (hiển thị thông báo lỗi khi gọi `API-13` thất bại, vẫn cho phép bấm `閉じる` / `×`).