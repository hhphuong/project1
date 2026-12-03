# POP-06. Popup Xác nhận Xuất CSV – CSVファイル出力ポップアップ

> **Lưu ý đồng bộ:** Tài liệu bám sát cấu trúc chuẩn của `POP-02` (`docs/screens/TEMPLATE-screen.md`), thiết kế giao diện `POP-06` mở đè trên màn hình cha `SCR-06` (`工数集計画面`), quy tắc nghiệp vụ `BR-15` (xuất CSV mã hóa `MS932` / Shift-JIS) và phạm vi `API-11`. Hãy đối chiếu đường dẫn endpoint trong `docs/01-api-contract-and-errors.md` và token giao diện trong `docs/02-design-system.md` khi triển khai.

## 1. Thông tin chung

- **Mã màn hình / Popup:** `POP-06`
- **Loại:** Modal Confirmation (Parent: `SCR-06` – Màn hình Thống kê Công sức / `工数集計画面`)
- **Role được phép:** Chỉ `MANAGER` (đồng bộ với quyền truy cập màn hình cha `SCR-06` và endpoint `API-11`). `STAFF` không có quyền truy cập `SCR-06` lẫn gọi `API-11` (nếu gọi trực tiếp BE trả `403 FORBIDDEN`).
- **Route (nếu là Main Screen):** Không áp dụng (Modal mở đè trên màn hình cha `SCR-06` khi bấm nút `CSV出力`).
- **Mục đích:** Hiển thị tóm tắt thông tin điều kiện xuất báo cáo hiện tại (`対象年月`, `出力対象`, `ファイル形式`, `ファイル名`) để Manager xác nhận trước khi tải xuống toàn bộ dữ liệu tổng hợp công sức (không giới hạn phân trang) dưới dạng file CSV mã hóa `MS932` (Shift-JIS).

## 2. API sử dụng (`/api/v1/...`)

| Mã API | Method & Endpoint | Mục đích gọi trên màn này |
| :--- | :--- | :--- |
| `API-11` | `GET /api/v1/reports/man-hours/export` | Xuất toàn bộ dữ liệu công sức phù hợp với bộ lọc đang áp dụng (`month`, `departmentId`, `userId`) và tab gom nhóm hiện tại (`type`) thành file CSV. Trả về **Binary stream** (`Content-Type: text/csv; charset=MS932`), **không** bọc trong `ApiResponse<T>`. |

> **Ghi chú dữ liệu đầu vào của `POP-06`:** `POP-06` không gọi thêm API lấy metadata khi mở mà nhận trực tiếp props từ trạng thái bộ lọc đang áp dụng (`appliedFilters`) và tab đang active (`activeType`) của màn hình cha `SCR-06`.

## 3. Thành phần giao diện & Luồng thao tác

- **Tái sử dụng từ Source Base:** `BaseButton`, `useNotification`, class `.card` / `.badge` và hệ thống CSS Variables trong `main.css`.
- **Khu vực Header Modal:**
  - Bên trái: Icon tải xuống (SVG download đặt trong ô vuông bo góc nền xanh nhạt `#EBF3FA`, icon `#0055A0`) + tiêu đề đậm **`CSVファイル出力`** (`#12284B`).
  - Bên phải: Nút đóng **`×`** (`aria-label="閉じる"`), bấm vào sẽ đóng popup (tương đương nút `キャンセル`).
- **Khu vực Nội dung chính (Body):**
  - **Dòng câu hỏi xác nhận:** **`CSVファイルを出力しますか？`** (chữ đậm `#12284B`).
  - **Dòng mô tả phụ:** `現在表示されている集計結果をCSVファイルとして出力します。` (chữ phụ `#64748B`).
  - **Khung thẻ tóm tắt thông tin xuất (`Summary Card`):** Nền nhạt `#F8FAFC`, viền `1px solid #E2E8F0`, `border-radius: 10px`, gồm 4 hàng phân cách bởi đường kẻ ngang mảnh:
    1. **`対象年月`:** Hiển thị tháng đang áp dụng của báo cáo theo định dạng `YYYY年MM月` (VD: `2026年11月`, `tabular-nums`, chữ đậm `#12284B`).
    2. **`出力対象`:** Hiển thị badge/pill nền trắng viền `#D5E1ED` (`border-radius: 6px`, chữ đậm `#12284B`) tương ứng với tab đang chọn trên `SCR-06`:
       - Tab `PROJECT_TASK` (`プロジェクト・作業`) $\rightarrow$ hiển thị nhãn tab tương ứng (hoặc `プロジェクト・作業` / `集計1` theo mapping quy ước trên `SCR-06`).
       - Tab `DEPT_TASK` (`部門・作業`) $\rightarrow$ hiển thị `部門・作業`.
       - Tab `DEPT_PROJECT` (`部門・プロジェクト`) $\rightarrow$ hiển thị `部門・プロジェクト`.
       *(Ghi chú: Đảm bảo label hiển thị khớp với tên tab hoặc mã phân loại thống nhất giữa `SCR-06` và `POP-06`; theo mockup mẫu hiển thị dạng badge `集計1` / tên tab).*
    3. **`ファイル形式`:** Giá trị cố định **`CSV（Shift-JIS）`** (chữ đậm `#12284B`).
    4. **`ファイル名`:** Hiển thị tên file sẽ tải về trong badge/pill chữ monospace hoặc nổi bật (`color: #0055A0`, nền `#FFFFFF`, viền `#D5E1ED`) theo quy tắc đặt tên:
       - Theo spec `SCR-06`: `manhours_{YYYYMM}.csv` (VD: `manhours_202611.csv`) — hoặc `work_summary_{YYYYMM}.csv` như trên ảnh mockup (`work_summary_202611.csv`). **Lưu ý:** Cần đồng bộ chính xác chuỗi `filename` này giữa header `Content-Disposition` của `API-11` ở Backend và giá trị hiển thị trên UI của `POP-06`.
  - **Hộp thông báo lưu ý (`Info Banner`):** Khung bo góc `8px`, nền nhạt `#F8FAFC`, viền `1px solid #E2E8F0`, bên trái có icon chữ `i` trong vòng tròn + dòng chữ: `CSVファイルを出力すると、ダウンロードが開始されます。`
- **Khu vực Footer:**
  - Bố cục 2 nút chia đều chiều ngang (`grid-template-columns: 1fr 1fr; gap: 12px;`):
    1. Bên trái: Nút **`キャンセル`** (`BaseButton` kiểu secondary — nền trắng, viền `#D5E1ED`, chữ `#12284B`).
    2. Bên phải: Nút **`CSV出力`** (`BaseButton` kiểu primary — nền `#0055A0`, chữ trắng đậm, kèm icon download SVG màu trắng bên trái).
- **Luồng điều hướng & Tương tác:**
  - Tại màn hình cha `SCR-06`, Manager bấm nút **`CSV出力`** $\rightarrow$ mở popup `POP-06` hiển thị thông tin tương ứng với `appliedFilters` (`month`, `departmentId`, `userId`) và `activeType`.
  - Manager bấm nút **`キャンセル`**, bấm nút **`×`**, nhấn phím **`Esc`**, hoặc click ra vùng nền mờ bên ngoài (khi không đang tải) $\rightarrow$ đóng `POP-06`, giữ nguyên trạng thái màn hình cha `SCR-06` và không gọi API.
  - Manager bấm nút **`CSV出力`** trong popup $\rightarrow$ chuyển nút sang trạng thái loading (disable cả 2 nút và chặn đóng popup giữa chừng) $\rightarrow$ gọi `API-11` (`responseType: 'blob'`) $\rightarrow$ trình duyệt tự động lưu file CSV về máy $\rightarrow$ đóng `POP-06` và hiển thị thông báo thành công qua `useNotification().notifySuccess(...)` (VD: `CSVファイルを出力しました。`).

## 4. Validation & Trạng thái UI

- **Validation phía Client & Server (`BR-15`):**
  - Không có ô nhập liệu tự do trên `POP-06`; dữ liệu tham số được lấy từ `appliedFilters` đã hợp lệ của `SCR-06`.
  - Phía BE kiểm tra:
    - Role hiện tại bắt buộc là `MANAGER` (nếu `STAFF` $\rightarrow$ `403 FORBIDDEN`).
    - `month` bắt buộc, đúng định dạng `YYYY-MM` (`^\d{4}-(0[1-9]|1[0-2])$`), nếu sai $\rightarrow$ `400 VALIDATION_ERROR`.
    - `type` bắt buộc thuộc `["PROJECT_TASK", "DEPT_TASK", "DEPT_PROJECT"]`, nếu sai $\rightarrow$ `400 VALIDATION_ERROR`.
    - Xuất toàn bộ dữ liệu khớp điều kiện lọc (không áp dụng phân trang `page`/`size`), mã hóa `MS932` (Shift-JIS), kết thúc dòng `CRLF` (`\r\n`), thay thế ký tự ngoài bảng mã `MS932` bằng `?`.
- **Xử lý Error Code từ BE (khi gọi `API-11` dạng Blob):**
  - *Lưu ý kỹ thuật FE:* Vì `API-11` gọi với `responseType: 'blob'`, khi BE trả về lỗi HTTP `4xx`/`5xx` kèm body JSON (`ApiResponse`), interceptor/catch block cần đọc `error.response.data.text()` và `JSON.parse(...)` để lấy `message` / `errorCode` chính xác.
  - `VALIDATION_ERROR` (`400`): Đóng `POP-06` (hoặc giữ nguyên) và hiển thị Toast lỗi tham số qua `useNotification().notifyError(...)`.
  - `UNAUTHORIZED` (`401`): Phiên đăng nhập hết hạn $\rightarrow$ interceptor của `axiosClient.ts` tự xóa `accessToken` và chuyển về `/login`.
  - `FORBIDDEN_ACCESS` / `FORBIDDEN` (`403`): Đóng `POP-06`, thông báo không đủ quyền truy cập và điều hướng ra khỏi route manager.
  - `INTERNAL_SERVER_ERROR` (`500`) hoặc lỗi mạng: Tắt trạng thái loading trên nút `CSV出力`, hiển thị Toast lỗi (`CSVファイルの出力に失敗しました。`) và giữ `POP-06` mở để người dùng có thể bấm thử lại.
- **Trạng thái màn hình:**
  - **Default:** Hiển thị đầy đủ 4 thông tin tóm tắt (`対象年月`, `出力対象`, `ファイル形式`, `ファイル名`), hộp lưu ý và 2 nút `キャンセル` / `CSV出力`.
  - **Loading (Đang xuất file):** Nút `CSV出力` hiển thị spinner/trạng thái đang tải và bị `disabled`; nút `キャンセル` và nút `×` cũng bị `disabled` để tránh người dùng gửi trùng request tải file nhiều lần.
  - **Empty Data Export:** Ngay cả khi bảng trên `SCR-06` đang có `0` dòng dữ liệu, Manager vẫn có thể mở `POP-06` và xuất file CSV (file tải về sẽ chỉ chứa dòng tiêu đề Header tiếng Nhật tương ứng với tab đang chọn).
  - **Error State:** Hiển thị Toast thông báo lỗi khi gọi `API-11` thất bại, khôi phục trạng thái nút bấm để thao tác lại.