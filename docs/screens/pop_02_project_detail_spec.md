# POP-02. Popup Chi tiết Dự án – プロジェクト詳細ポップアップ

> **Lưu ý đồng bộ:** Tài liệu bám sát `docs/screens/TEMPLATE-screen.md`, thiết kế giao diện `POP-02`, sơ đồ ER (`projects`, `project_members`, `users`, `departments`) và phạm vi `API-13`. Hãy rà lại đường dẫn endpoint chính xác trong `docs/01-api-contract-and-errors.md` và component UI trong `docs/02-design-system.md` khi đối chiếu code thực tế.

## 1. Thông tin chung

- **Mã màn hình / Popup:** `POP-02`
- **Loại:** Modal (Parent: `SCR-04` – Màn hình Danh sách Dự án / `プロジェクト一覧画面`)
- **Role được phép:** `STAFF`, `MANAGER`. `STAFF`: Read-only, chỉ xem dự án mình đang tham gia (`project_members` active). `MANAGER`: xem mọi dự án; dự án mình không quản lý thì **chỉ xem**. `MANAGER` **đồng thời là manager của dự án** (`canManageProject = canAddMember = true`): thấy nút `+ メンバー追加` (mở `POP-03`), nút gỡ thành viên (`API-17`), nút `編集` (mở `POP-04` chế độ sửa, `API-18`) và nút chuyển trạng thái `プロジェクトを終了` / `再開` (`API-19`).
- **Route (nếu là Main Screen):** Không áp dụng (Modal mở đè trên màn hình cha `SCR-04`)
- **Mục đích:** Hiển thị thông tin cơ bản của dự án (`projectName`, `projectCode`) và danh sách thành viên tham gia dự án ở chế độ chỉ đọc; riêng manager của dự án có thêm lối vào `POP-03` để thêm thành viên và có thể gỡ thành viên (không phải manager, không phải chính mình) khỏi dự án.

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này |
| :--- | :--- | :--- |
| `API-13` | `GET /api/v1/projects/{projectId}` | Tải thông tin chi tiết dự án (`projectId`, `projectCode`, `projectName`, `isActive`, `canAddMember`, `canManageProject`, `canEditProjectCode`) và danh sách thành viên (`members`: `userId`, `userName`, `fullname`, `departmentName`, `isManager`) khi mở `POP-02` (unwrap `ApiResponse<T>.data`) |
| `API-17` | `DELETE /api/v1/projects/{projectId}/members/{userId}` | Manager của dự án gỡ (xóa mềm) một thành viên khỏi dự án sau khi xác nhận; thành công thì gọi lại `API-13` (unwrap `ApiResponse<T>.data`) |
| `API-19` | `PATCH /api/v1/projects/{projectId}/status` | Manager của dự án kết thúc (`{ "isActive": false }`) hoặc mở lại (`{ "isActive": true }`) dự án sau khi xác nhận; thành công thì gọi lại `API-13` và cập nhật card trên `SCR-04` |
| `API-18` | `PUT /api/v1/projects/{projectId}` | Gọi từ `POP-04` chế độ sửa (mở từ nút `編集` trên `POP-02`); thành công thì gọi lại `API-13` và cập nhật card trên `SCR-04` |

## 3. Thành phần giao diện & Luồng thao tác

- **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, `ApiResponse<T>`, class `.card` / `.badge` trong `main.css`.
- **Khu vực Filter / Header:**
  - Icon thư mục ở bên trái, tiêu đề hiển thị tên dự án (`projectName`, VD: **`プロジェクトA`**).
  - Badge trạng thái đặt ngay sau tên dự án (cùng hàng): `isActive = true` -> **`稼働中`** (`.badge-success`), `false` -> **`終了`** (`.badge-muted`), giống badge trên card `SCR-04`.
  - Góc trên bên phải: nút **`編集`** (icon bút chì + chữ, kiểu xám trung tính: viền `#D5E1ED`, chữ `#12284B`, nền trắng; chỉ khi `canManageProject = true` và dự án đang hoạt động), căn giữa theo chiều dọc với icon thư mục / tên dự án.
  - Badge mã dự án ngay bên dưới tên dự án: **`プロジェクトコード : {projectCode}`** (VD: `プロジェクトコード : 1234567`).
  - **Không có nút `×`** (quyết định riêng của `POP-02`, khác mẫu Modal chuẩn trong `docs/02-design-system.md`): đóng popup bằng nút **`閉じる`** ở footer, phím `Esc` hoặc click nền mờ.
- **Khu vực chính (Form / Table / Cards):**
  - **Tiêu đề danh sách:** **`メンバーリスト`** kèm badge tổng số thành viên **`{members.length}名`** (FE tự đếm, VD: `3名`). Nút `+ メンバー追加` **chỉ hiển thị khi `canAddMember = true`** (manager của dự án); với `STAFF` và `MANAGER` không quản lý dự án thì ẩn hoàn toàn. Nếu dự án đã kết thúc (`isActive = false`) thì nút bị disable kèm `title`: `終了したプロジェクトにはメンバーを追加できません。`
  - **Danh sách thành viên (`members`):** Hiển thị dạng danh sách từng dòng, mỗi dòng gồm:
    - Avatar tròn: icon người (SVG outline), không hiển thị chữ; màu nền/màu icon chọn theo `userId` từ bảng 6 tông nhạt (xanh dương, xanh lá, vàng, hồng, tím, xám) để cùng một người luôn cùng màu.
    - Tên tài khoản thành viên (`userName`, VD: `sato kenji`); rê chuột hiển thị họ tên (`fullname`) qua `title`.
    - Badge vai trò ở bên phải theo `isManager`: `true` -> **`マネージャー`**, `false` -> **`メンバー`**.
    - **Nút gỡ thành viên (`API-17`):** Icon-only hình thùng rác (`aria-label` / `title`: `{userName}をプロジェクトから外す`) ở cuối dòng. Chỉ hiển thị khi `canAddMember = true`, thành viên đó **không** phải `isManager` và **không** phải chính người đang đăng nhập.
  - **Hộp xác nhận gỡ thành viên:** Tiêu đề **`メンバーを外す`**, nội dung **`{userName}さんをプロジェクトから外しますか？`**, chú thích `外したメンバーは「＋ メンバー追加」から再度追加できます。`, 2 nút **`キャンセル`** (secondary) và **`外す`** (danger, disable khi đang gửi request).
  - **Khu vực thao tác dự án (chỉ khi `canManageProject = true`):**
    - Dự án đang hoạt động (`isActive = true`): nút **`編集`** ở góc trên bên phải header (mở `POP-04` chế độ sửa, đè lên `POP-02`) và nút **`プロジェクトを終了`** (kiểu danger) ở bên trái footer.
    - Dự án đã kết thúc (`isActive = false`): ẩn `編集` (phải mở lại trước khi sửa); footer chỉ hiện nút **`再開`**.
    - Nhãn nút và tiêu đề không có đuôi `する`, đồng bộ cách đặt tên với `POP-03` (`メンバーを追加`) / `POP-04` (`プロジェクトを追加`).
    - `STAFF` và `MANAGER` không phải manager của dự án: ẩn hoàn toàn khu vực này.
  - **Hộp xác nhận chuyển trạng thái (dùng chung khung với hộp gỡ thành viên):**
    - Kết thúc: tiêu đề **`プロジェクトを終了`**, nội dung **`このプロジェクトを終了しますか？`**, chú thích `終了後はメンバー追加・工数登録ができなくなります。「再開」で元に戻せます。`, nút **`キャンセル`** / **`終了`** (danger).
    - Mở lại: tiêu đề **`プロジェクトを再開`**, nội dung **`このプロジェクトを再開しますか？`**, nút **`キャンセル`** / **`再開`** (primary).
  - **Khu vực Footer:** Nút **`閉じる`** (`BaseButton` kiểu secondary) căn phải để đóng popup.
- **Luồng điều hướng:**
  - Từ màn hình cha `SCR-04` (`プロジェクト一覧画面`), `STAFF` / `MANAGER` bấm vào một thẻ/dòng dự án -> mở `POP-02` và gọi `API-13` theo `projectId`.
  - Manager của dự án bấm `+ メンバー追加` -> mở `POP-03`; thêm thành công thì gọi lại `API-13` và hiện `notifySuccess`.
  - Manager của dự án bấm nút gỡ trên một dòng thành viên -> mở hộp xác nhận -> bấm **`外す`** -> gọi `API-17` -> thành công: `notifySuccess` (`{userName}さんをプロジェクトから外しました。`), gọi lại `API-13` và cập nhật card tương ứng trên `SCR-04`. Bấm `キャンセル`, nhấn `Esc` hoặc click nền mờ -> chỉ đóng hộp xác nhận, giữ nguyên `POP-02`.
  - Manager dự án bấm **`編集`** -> mở `POP-04` chế độ sửa; lưu thành công -> đóng `POP-04`, `notifySuccess` (`プロジェクトを更新しました。`), gọi lại `API-13` và cập nhật card trên `SCR-04`.
  - Manager dự án bấm **`プロジェクトを終了`** / **`再開`** -> hộp xác nhận -> gọi `API-19` -> thành công: `notifySuccess` (`プロジェクトを終了しました。` / `プロジェクトを再開しました。`), gọi lại `API-13` và cập nhật card (badge `稼働中` / `終了`) trên `SCR-04`. Bấm `キャンセル`, `Esc` hoặc nền mờ -> chỉ đóng hộp xác nhận.
  - Bấm nút **`閉じる`**, nhấn `Esc`, hoặc click vùng nền mờ bên ngoài -> đóng `POP-02` và quay lại trạng thái hiển thị của `SCR-04` (không làm thay đổi dữ liệu).

## 4. Validation & Trạng thái UI

- **Validation phía Client (đồng bộ BE):**
  - Không có trường nhập liệu trên `POP-02` (chế độ chỉ đọc).
  - Gỡ thành viên (`API-17`): BE kiểm tra role `MANAGER`, dự án tồn tại, currentUser là manager active của dự án (sai -> `403`), người bị gỡ đang là thành viên active, không phải chính mình và không có `is_manager = true` (dự án luôn còn ít nhất 1 manager); hợp lệ thì `UPDATE project_members SET deleted_at = NOW()`. Cho phép gỡ cả khi dự án đã kết thúc.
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
  - Khi chuyển trạng thái (`API-19`):
    - `VALIDATION_ERROR` / `400`: Trạng thái đã được đổi ở nơi khác -> đóng hộp xác nhận, thông báo message từ BE và gọi lại `API-13`.
    - `FORBIDDEN_ACCESS` / `403`: Thông báo `プロジェクトの状態を変更する権限がありません。`, gọi lại `API-13` (để ẩn nút).
    - `RESOURCE_NOT_FOUND` / `404`: Thông báo `プロジェクトが見つかりませんでした。` và đóng `POP-02`.
    - Lỗi mạng / `5xx`: Thông báo `プロジェクトの状態を変更できませんでした。`, giữ nguyên trạng thái hiển thị.
- **Trạng thái màn hình:** Default (hiển thị đầy đủ tên dự án, mã dự án và danh sách thành viên), Loading (hiển thị trạng thái đang tải khi gọi `API-13`), Empty State (nếu `members` rỗng thì hiển thị `0名` và thông báo chưa có thành viên), Error (hiển thị thông báo lỗi khi gọi `API-13` thất bại, vẫn cho phép bấm `閉じる` / `Esc`). Danh sách nhiều thành viên: khung `members` tự cuộn bên trong (tiêu đề `メンバーリスト` và nút `+ メンバー追加` cố định phía trên).