# SCR-04. Màn hình Danh sách Dự án – プロジェクト一覧画面

## 1. Thông tin chung

* **Mã màn hình / Popup:** `SCR-04`
* **Loại:** Main Screen
* **Role được phép:** `STAFF`, `MANAGER` (Phân quyền hiển thị dữ liệu, Sidebar và nút tạo mới theo từng role)
* **Route (nếu là Main Screen):** `/projects`
* **Mục đích:** Hiển thị danh sách dự án dưới dạng lưới thẻ card — `STAFF` chỉ thấy các dự án mình đang tham gia, `MANAGER` thấy **toàn bộ dự án chưa bị xóa mềm** — có tìm kiếm theo tên dự án, badge trạng thái hoạt động của từng dự án và phân trang; cho phép mở popup chi tiết dự án `POP-02` và (chỉ `MANAGER`) mở popup thêm mới dự án `POP-04`.

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này |
| :--- | :--- | :--- |
| `API-12` | `GET /api/v1/projects` | Tải danh sách dự án có phân trang và tìm kiếm. Query: `keyword` (tùy chọn, tìm theo `projectName`), `isActive` (theo bộ lọc **`状態`**: `true` khi `稼働中`, `false` khi `終了`; **không truyền** khi `すべて` để lấy cả dự án đang hoạt động và đã kết thúc), `memberOnly` (**SCR-04 không truyền** — `MANAGER` xem toàn bộ dự án; param này dành cho dropdown chấm công `BR-16`), `managedOnly` (`true` khi `MANAGER` chọn bộ lọc **`管理中`**; không truyền khi `すべて`), `sort = NEWEST` (luôn gửi — dự án mới thêm đứng trước), `page` (bắt đầu từ `1`), `size = 6`. Response (unwrap `ApiResponse<T>.data`): `canCreateProject`, `projects[]` (`projectId`, `projectCode`, `projectName`, `isActive`, `isManager`, `memberCount`, `memberPreviews` tối đa 3 người), `pagination`. |
| `API-13` | `GET /api/v1/projects/{projectId}` | Gọi khi người dùng bấm vào thẻ dự án hoặc liên kết `詳細を見る →` để mở `POP-02` (dùng chung cho cả `STAFF` và `MANAGER`). |

## 3. Thành phần giao diện & Luồng thao tác

* **Tái sử dụng từ Source Base:** `BaseButton`, `BasePagination`, `ProjectDetailModal` (`POP-02`), `ProjectSearchCombobox` (cùng kiểu với `AccountSearchSelect` của `SCR-05`), `useNotification`, `ApiResponse<T>`, class `.badge` / `.badge-success` / `.badge-muted` / `.form-input` trong `main.css` (kết hợp layout chung `AppSidebar` + `AppHeader`).

* **Khu vực Sidebar, Header & Filter:**
  * **Sidebar bên trái (`勤怠管理`):**
    * **Với `STAFF` (`image_98e368.png`):** `勤怠一覧`, `プロジェクト` (đang active); phía dưới cùng có nút `ログアウト`.
    * **Với `MANAGER` (`image_98e68f.png`):** `勤怠一覧`, `工数集計`, `プロジェクト` (đang active), `社員勤怠情報`; phía dưới cùng có nút `ログアウト`.
  * **Top Header bên phải (component dùng chung `AppHeader`, hiển thị trên mọi màn sau đăng nhập):** Một pill gồm avatar tròn viết tắt (ký tự đầu của `userName`, in hoa — VD: `K`) và `userName` của người đang đăng nhập (VD: `kazukishinobu`), lấy từ `authStore.user`. Không hiển thị vòng tròn avatar riêng thứ hai.
  * **Header nội dung màn hình:**
    * Tiêu đề trang bên trái: **`プロジェクト`**.
    * Bên phải: Nút **`+ 新規プロジェクト`** (`BaseButton` primary) — chỉ hiển thị khi `canCreateProject = true` (tức `MANAGER`), ẩn hoàn toàn với `STAFF`.
  * **Ô tìm kiếm dạng Combobox (`ProjectSearchCombobox`, hàng riêng ngay dưới tiêu đề `プロジェクト`):**
    * Label **`プロジェクト名`** + ô nhập (`.form-input`, `role="combobox"`, placeholder **`プロジェクト名で検索`**, tối đa 100 ký tự), nút xóa nhanh (`×`) khi có từ khóa và nút kính lúp (`検索`) — cả 2 nút icon-only có `aria-label`/`title`.
    * **Gõ đến đâu gợi ý đến đó:** sau khi ngừng gõ ~300ms, gọi `API-12` (`keyword`, `page = 1`, `size = 8`) và hiện dropdown tối đa 8 dự án khớp (theo đúng phạm vi quyền của user). Mỗi dòng: tên dự án (tô đậm phần khớp từ khóa), `projectCode`, badge `稼働中`/`終了`. Trạng thái dropdown: `検索中...`, `該当するプロジェクトがありません`, `候補の取得に失敗しました`.
    * **Chọn gợi ý** (click, hoặc `↑`/`↓` + `Enter`) -> ô nhập hiển thị tên dự án đã chọn, lưới chỉ còn **đúng 1 card** của dự án đó (dùng dữ liệu gợi ý, không gọi thêm API, phân trang = 1 trang). Muốn xem chi tiết -> bấm vào card / `詳細を見る →` để mở **`POP-02`**.
    * **`Enter` khi không chọn gợi ý nào, hoặc bấm kính lúp** -> đóng dropdown, lọc lưới card theo `keyword` đã trim và reset `page = 1`. Lưới **không** tự lọc trong lúc gõ.
    * `Esc` hoặc click ra ngoài -> đóng dropdown. Nút `×` hoặc xóa hết chữ -> bỏ lọc, lưới trở về toàn bộ danh sách.
  * **Bộ lọc phạm vi `すべて / 管理中` (chỉ `MANAGER`, cùng hàng, bên phải ô tìm kiếm):**
    * Nhãn **`表示`** (cùng kiểu với nhãn `プロジェクト名`) + nút chuyển 2 lựa chọn (segmented control, `role="radiogroup"` gắn `aria-labelledby` vào nhãn; lựa chọn đang bật nền xanh `#0055A0` chữ trắng): **`すべて`** (mặc định khi mở màn) = toàn bộ dự án; **`管理中`** = chỉ dự án currentUser là manager (`API-12` với `managedOnly=true`). `STAFF` không thấy bộ lọc này.
    * Đổi lựa chọn -> bỏ card đang chọn từ gợi ý (nếu có), giữ nguyên `keyword` đang áp dụng, đặt lại `page = 1` và gọi lại `API-12`.
    * Dropdown gợi ý của ô tìm kiếm cũng tuân theo bộ lọc đang chọn (`managedOnly` truyền kèm khi `管理中`).
    * Kết hợp **AND** với ô tìm kiếm và bộ lọc `状態`: kết quả = (tên chứa `keyword`) và (phạm vi đang chọn) và (trạng thái đang chọn). Xóa từ khóa giữ nguyên phạm vi; đổi phạm vi giữ nguyên từ khóa và trạng thái.
  * **Bộ lọc trạng thái `すべて / 稼働中 / 終了` (`STAFF` và `MANAGER`, cùng hàng, bên phải bộ lọc `表示` — với `STAFF` nằm ngay bên phải ô tìm kiếm):**
    * Nhãn **`状態`** + nút chuyển 3 lựa chọn, cùng kiểu segmented control với `表示` (`role="radiogroup"` gắn `aria-labelledby` vào nhãn): **`すべて`** (mặc định khi mở màn) = không lọc theo trạng thái (không truyền `isActive`); **`稼働中`** = `API-12` với `isActive=true`; **`終了`** = `API-12` với `isActive=false`.
    * Đổi lựa chọn -> bỏ card đang chọn từ gợi ý (nếu có), ô tìm kiếm quay về `keyword` đang áp dụng, giữ nguyên bộ lọc `表示`, đặt lại `page = 1` và gọi lại `API-12`. Trong lúc đang tải, các lựa chọn khác bị vô hiệu hóa.
    * Dropdown gợi ý của ô tìm kiếm cũng tuân theo trạng thái đang chọn (`isActive` truyền kèm khi `稼働中` / `終了`).
    * Kết hợp **AND** với ô tìm kiếm và `表示` (VD: `管理中` + `終了` = dự án mình quản lý đã kết thúc). Rời màn hình rồi quay lại -> về mặc định `すべて`.

* **Khu vực chính (Cards):**
  * **Lưới hiển thị:** 3 cột x 2 hàng = **6 thẻ dự án / trang (`size = 6`)** trên desktop; co về 2 cột trên tablet (`<= 1024px`) và 1 cột trên mobile (`<= 640px`).
  * **Cấu trúc từng thẻ dự án (Project Card):**
    * Viền trên màu xanh thương hiệu.
    * **Hàng trên:** bên trái là icon thư mục trong ô vuông nền xanh nhạt; bên phải là badge trạng thái **của chính dự án đó** theo `isActive`:
      * `isActive = true`: badge xanh lá nhạt **`稼働中`** (`.badge .badge-success`).
      * `isActive = false`: badge xám nhạt **`終了`** (`.badge .badge-muted`).
    * **Phần thân:** Tên dự án (`projectName`, VD: **`プロジェクトA`**) và pill mã dự án **`プロジェクトコード：{projectCode}`**.
    * **Footer (nền xám nhạt):**
      * Bên trái: icon nhóm + **`メンバー：{memberCount}名`**, chỉ hiển thị số lượng thành viên, **không** hiển thị avatar hay badge `+N` (FE không dùng `memberPreviews`).
      * Bên phải: liên kết **`詳細を見る →`**.
  * **Thanh phân trang (`BasePagination`):** Nút `<`, các số trang (trang hiện tại highlight xanh đậm), nút `>`.

* **Luồng điều hướng:**
  * Mở `/projects` -> gọi `API-12` với `page = 1`, `size = 6`, không có `keyword`, bộ lọc `表示 = すべて`, `状態 = すべて`.
  * Đổi bộ lọc `表示` / `状態` -> đặt lại `page = 1`, gọi `API-12` kèm `keyword` đang áp dụng, `managedOnly`, `isActive` tương ứng.
  * Gõ từ khóa -> hiện dropdown gợi ý (`API-12`, `size = 8`). Chọn gợi ý -> lưới chỉ hiện card của dự án đó. Nhấn `Enter` (không chọn gợi ý) hoặc kính lúp -> đặt lại `page = 1`, gọi `API-12` (`size = 6`) kèm `keyword` đã trim để lọc lưới.
  * Bấm số trang hoặc `<` / `>` -> gọi lại `API-12` với trang mới, giữ nguyên `keyword`.
  * Bấm vào card hoặc **`詳細を見る →`** -> mở **`POP-02`** (`API-13`). Nút `+ メンバー追加` trong popup chỉ hiện khi `canAddMember = true` (`MANAGER`).
  * (Chỉ `MANAGER`) Bấm **`+ 新規プロジェクト`** -> mở **`POP-04`**; tạo thành công -> đóng popup, gọi lại `API-12` và hiện Toast `notifySuccess`. *(Khi `POP-04` chưa được triển khai: tạm hiện thông báo `準備中`.)*
  * Bấm **`ログアウト`** ở đáy Sidebar -> luồng đăng xuất (`API-02`) và quay về `/login`.

## 4. Validation & Trạng thái UI

* **Validation phía Client (đồng bộ BE):**
  * `keyword`: không bắt buộc; trim khoảng trắng đầu/cuối trước khi gửi (chuỗi rỗng = không lọc); tối đa 100 ký tự; tìm kiếm không phân biệt hoa/thường (`LIKE %keyword%`). BE escape ký tự `%` và `_` trong `keyword` để tìm đúng ký tự gốc.
  * Tham số phân trang: `page >= 1`, `size = 6`.
  * BE lọc dự án chưa bị xóa mềm (`projects.deleted_at IS NULL`): `STAFF` chỉ nhận các dự án có `project_members` (`deleted_at IS NULL`) của chính mình; `MANAGER` nhận toàn bộ, hoặc chỉ dự án mình là manager khi `managedOnly=true` (`is_manager = true AND deleted_at IS NULL`). Khi có `isActive` thì lọc thêm `projects.is_active = isActive` (AND). Sắp xếp **dự án mới thêm đứng trước** (`sort=NEWEST`: `created_at DESC, project_id DESC`) — áp dụng cho cả lưới card và gợi ý tìm kiếm; dự án vừa tạo ở `POP-04` hiện đầu trang 1.
* **Xử lý Error Code từ BE:**
  * `VALIDATION_ERROR` / `400`: tham số tìm kiếm hoặc phân trang không hợp lệ -> thông báo lỗi qua `useNotification`.
  * `UNAUTHORIZED` / `401`: phiên hết hạn -> `axiosClient` xóa state auth và điều hướng về `/login`.
  * Lỗi mạng / `5xx`: thông báo lỗi qua `useNotification`, giữ nguyên từ khóa và trang hiện tại.
  * *(Khi mở `POP-02`)* `FORBIDDEN_ACCESS` / `403` và `RESOURCE_NOT_FOUND` / `404` từ `API-13` -> thông báo lỗi và đóng popup.
* **Trạng thái màn hình:**
  * **Default:** ô tìm kiếm + lưới tối đa 6 card kèm badge `稼働中` / `終了` + phân trang.
  * **Loading:** spinner khi đang gọi `API-12`.
  * **Empty:** hiện **`該当するプロジェクトがありません`**; nếu đang có từ khóa thì kèm nút **`検索条件をクリア`** (chỉ xóa từ khóa, giữ nguyên bộ lọc `表示` và `状態`).
  * **Error:** hiện thông báo lỗi + nút **`再読み込み`**, giữ nguyên giá trị ô tìm kiếm.
