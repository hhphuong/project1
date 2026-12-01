# POP-03. Popup Thêm thành viên vào Dự án – メンバー追加ポップアップ

## 1. Thông tin chung

* **Mã màn hình / Popup:** `POP-03`

* **Loại:** Modal (Parent: `POP-02` – Popup Chi tiết Dự án / `プロジェクト詳細`, mở từ `SCR-04`)

* **Role được phép:** Chỉ `MANAGER` (`上司`) **đồng thời là manager của dự án** (`project_members.is_manager = true`, đang active — luôn là người tạo dự án). `MANAGER` khác chỉ xem dự án trên `POP-02`, không thấy nút mở `POP-03`.

* **Route (nếu là Main Screen):** Không áp dụng (Modal mở đè trên `POP-02`)

* **Mục đích:** Cho phép `MANAGER` tìm kiếm/chọn nhân viên theo tài khoản (`account` / `社員`) để thêm vào dự án hiện tại, xử lý kiểm tra trùng hoặc khôi phục thành viên từng bị xóa mềm, và cập nhật lại danh sách thành viên trên `POP-02` cùng card dự án trên `SCR-04`.

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này | 
| ----- | ----- | ----- | 
| `API-15` | `GET /api/v1/users/selectable?excludeProjectId={projectId}` | Tải 1 lần khi mở popup danh sách nhân viên có thể thêm (đã loại thành viên **đang active** của dự án; người từng bị xóa mềm vẫn xuất hiện để khôi phục). FE lọc phía client theo `userName` / `fullname` khi gõ vào ô **`社員`** (unwrap `ApiResponse<T>.data.users`) | 
| `API-16` | `POST /api/v1/projects/{projectId}/members` | Thêm nhân viên được chọn vào dự án. Body: `{ "members": [{ "userId": <id>, "isManager": false }] }` (POP-03 luôn gửi 1 phần tử, `isManager = false`; unwrap `ApiResponse<T>.data`) | 
| `API-13` | `GET /api/v1/projects/{projectId}` | Gọi lại trên `POP-02` sau khi thêm thành viên thành công để cập nhật danh sách thành viên và badge `{members.length}名` | 
| `API-12` | `GET /api/v1/projects` | Gọi lại trên `SCR-04` sau khi thêm thành công để cập nhật `memberCount` / `memberPreviews` trên card | 

## 3. Thành phần giao diện & Luồng thao tác

* **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, `ApiResponse<T>`, class `.form-group` / `.form-input` / `.form-error` trong `main.css`. Ô chọn nhân viên dùng component riêng của module dự án `components/project/MemberSearchSelect.vue` (không dùng chung `AccountSearchSelect.vue` của `SCR-05`).

* **Khu vực Filter / Header:**

  * Icon thêm thành viên ở bên trái, tiêu đề modal: **`メンバーを追加`**.

  * Nút đóng **`×`** ở góc trên bên phải modal (`aria-label` / `title`: `閉じる`).

* **Khu vực chính (Form / Table / Cards):**

  * **Trường chọn nhân viên (`selectedUserId`):**

    * Nhãn **`社員`** kèm dấu **`*`** màu đỏ (trường bắt buộc).

    * Ô chọn / tìm kiếm (Searchable Dropdown, placeholder `社員を選択または検索...`): gõ tài khoản hoặc họ tên để lọc, chọn bằng chuột hoặc phím `↑` / `↓` + `Enter`. Mỗi dòng hiển thị `userName (fullname)` và `departmentName`. Danh sách rỗng hiển thị `追加できる社員がいません`; không khớp từ khóa hiển thị `該当する社員がいません`.

    * Dòng chữ mô tả nhỏ ngay bên dưới ô chọn: `プロジェクトに参加させる社員を選択してください。`

    * Không có ô chọn quyền: thành viên mới luôn được thêm với `isManager = false` (BE từ chối `isManager = true` bằng `400 VALIDATION_ERROR`).

  * **Khu vực nút bấm ở cuối form:**

    * Nút hủy: **`キャンセル`** (`BaseButton` kiểu secondary).

    * Nút xác nhận thêm: **`+ 追加`** (`BaseButton` kiểu primary màu `#0055A0` — bị disable khi đang tải danh sách hoặc đang gửi request, hiển thị `追加中...`).

* **Luồng điều hướng:**

  * Từ `POP-02` (`プロジェクト詳細`), manager của dự án bấm nút **`+ メンバー追加`** -> mở `POP-03` kèm `projectId` hiện tại. Nếu dự án đã kết thúc (`isActive = false`) thì nút này bị disable trên `POP-02` nên không mở được `POP-03`.

  * Chọn nhân viên ở ô **`社員`** rồi bấm **`+ 追加`** -> validate phía client -> gọi `API-16` -> nếu thành công: đóng `POP-03`, hiển thị `notifySuccess` (`メンバーを追加しました。`), reload chi tiết dự án trên `POP-02` (`API-13`) và cập nhật card dự án trên `SCR-04` (`API-12`).

  * Bấm **`キャンセル`**, bấm icon **`×`**, click nền mờ hoặc nhấn `Esc` -> hủy thao tác, không lưu thay đổi, đóng `POP-03` và giữ nguyên `POP-02`. Khi dropdown đang mở, `Esc` chỉ đóng dropdown. Trong lúc đang gửi request không cho đóng popup.

## 4. Validation & Trạng thái UI

* **Validation phía Client (đồng bộ BE):**

  * Trường **`社員`** (`selectedUserId`): Bắt buộc (`必須`). Chưa chọn mà bấm **`+ 追加`** -> hiển thị `社員を選択してください。` dưới ô.

  * Phía BE (`API-16`, `@Transactional`) kiểm tra theo thứ tự: role `MANAGER` -> `projectId` tồn tại và chưa bị xóa mềm -> dự án đang hoạt động (`is_active = true`) -> `userId` không trùng nhau trong request -> nhân viên tồn tại và chưa bị xóa mềm (`users.deleted_at IS NULL`) -> trạng thái trong `project_members`: nếu đang tham gia (`deleted_at IS NULL`) thì báo trùng (all-or-nothing, không thêm ai); nếu từng bị xóa mềm (`deleted_at IS NOT NULL`) thì khôi phục (`deleted_at = NULL`, cập nhật `is_manager`); nếu chưa từng có thì tạo bản ghi mới.

* **Xử lý Error Code từ BE (luôn giữ nguyên nhân viên đang chọn):**

  * `VALIDATION_ERROR` / `400 Bad Request`: Dự án đã kết thúc, `userId` trùng hoặc dữ liệu không hợp lệ -> hiển thị message của BE dưới ô **`社員`**.

  * `DUPLICATE_PROJECT_MEMBER` / `409 Conflict`: Nhân viên đã là thành viên đang hoạt động của dự án -> hiển thị `この社員は既にプロジェクトのメンバーです。` dưới ô **`社員`**.

  * `RESOURCE_NOT_FOUND` / `404 Not Found`: Không tìm thấy dự án hoặc nhân viên -> hiển thị thông báo qua `useNotification` (`プロジェクトまたは社員が見つかりませんでした。`). Nếu lỗi xảy ra khi tải danh sách (`API-15`) thì đóng modal.

  * `FORBIDDEN_ACCESS` / `403 Forbidden`: Tài khoản không phải `MANAGER`, hoặc không phải manager của dự án -> hiển thị thông báo lỗi qua `useNotification` và đóng modal.

  * `UNAUTHORIZED` / `401 Unauthorized`: Phiên hết hạn -> `axiosClient.ts` tự xóa `accessToken` và điều hướng về `/login`; modal không xử lý riêng.

  * Lỗi mạng / `5xx`: Hiển thị thông báo qua `useNotification` (`メンバーの追加に失敗しました。`). Nếu lỗi khi tải danh sách thì hiển thị nút `再読み込み` trong form.

* **Trạng thái màn hình:** Default (mở modal với ô `社員` chưa chọn), Loading (đang tải danh sách nhân viên — ô chọn hiển thị `読み込み中...`; hoặc đang gửi yêu cầu — nút hiển thị `追加中...`), Validation Error (chưa chọn `社員` hoặc BE trả `400`), Error (trùng thành viên, không tìm thấy hoặc lỗi hệ thống từ BE/mạng).
