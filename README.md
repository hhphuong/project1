# Attendance Management System (AMS – 勤怠管理システム)

Hệ thống Quản lý Chấm công và Công số (Attendance & Man-hour Management System) được xây dựng theo kiến trúc tách biệt **Backend (`backend/`)** và **Frontend (`frontend/`)**.

> Xem chi tiết cấu trúc thư mục và quy ước viết code tại [PROJECT_STRUCTURE.md](./PROJECT_STRUCTURE.md), quy tắc dự án tại [AGENTS.md](./AGENTS.md) và đặc tả API/DB/UI trong thư mục [docs/](./docs).

---

## 1. Công nghệ sử dụng (Tech Stack)

| Thành phần | Công nghệ / Phiên bản | Ghi chú |
| :--- | :--- | :--- |
| **Backend (`backend/`)** | Java 21, Spring Boot 3.3.5, Maven | Spring Web, Spring Data JPA, Spring Security 6 (`BCrypt`), JJWT `0.12.6`, Validation, Lombok, Swagger (Springdoc OpenAPI `2.6.0`) |
| **Frontend (`frontend/`)** | Vue.js 3.5, TypeScript 5.6, Vite 5.4 | Composition API (`<script setup lang="ts">`), Pinia 2.2, Vue Router 4.4, Axios 1.7, CSS Variables + `<style scoped>` |
| **Database** | MySQL 8.x (`attendance_db`) | Múi giờ `Asia/Ho_Chi_Minh` (`+07:00`), mã hóa `utf8mb4` / `utf8mb4_unicode_ci`, vận hành trực tiếp không dùng Docker |

---

## 2. Chức năng chính & Màn hình

- **Xác thực (`SCR-01`):** Đăng nhập JWT (`/api/v1/auth/login`, `/logout`, `/me`), phân quyền theo 2 vai trò `STAFF` và `MANAGER`.
- **Chấm công cá nhân (`SCR-02`, `POP-01`, `SCR-03`):** Xem danh sách chấm công theo tháng, phân biệt ngày làm việc / cuối tuần / ngày lễ, đăng ký mới và chỉnh sửa chi tiết giờ công theo quy tắc bước nhảy 10 phút và đối chiếu tổng giờ làm việc (`BR-01 ~ BR-16`).
- **Chấm công nhân viên (`SCR-05`, `POP-05`):** Dành cho `MANAGER` xem danh sách và chi tiết chấm công của nhân viên ở chế độ chỉ đọc (Read-only).
- **Quản lý Dự án (`SCR-04`, `POP-02`, `POP-03`, `POP-04`):** Xem danh sách dự án; `MANAGER` có thể tạo dự án mới, quản lý thành viên, chỉnh sửa thông tin và chuyển trạng thái dự án.
- **Thống kê Man-hours & Xuất CSV (`SCR-06`, `POP-06`):** Thống kê công số theo 3 chế độ (`PROJECT_TASK`, `DEPT_TASK`, `DEPT_PROJECT`), lọc liên động phòng ban / nhân viên và xuất file CSV `manhours_YYYYMM.csv` mã hóa `Shift-JIS` (`MS932`).

---

## 3. Yêu cầu môi trường (Prerequisites)

| Công cụ | Phiên bản | Lệnh kiểm tra |
| :--- | :--- | :--- |
| **JDK** | Java 21 | `java -version` |
| **Maven** | 3.9+ | `mvn -version` |
| **Node.js** | 20.x | `node -v` |
| **npm** | 9+ | `npm -v` |
| **MySQL** | 8.x (Local hoặc Cloud) | `mysql --version` |

---

## 4. Hướng dẫn Setup & Chạy dự án

### Bước 1: Khởi tạo Database (`attendance_db`)

Chạy lần lượt các script SQL trong thư mục `backend/src/main/resources/db/` trên MySQL 8.x:

1. [Database_attendance.sql](./backend/src/main/resources/db/Database_attendance.sql) — Tạo database `attendance_db` và 8 bảng hệ thống.
2. [migration_01_add_holiday_type.sql](./backend/src/main/resources/db/migration_01_add_holiday_type.sql) — Bổ sung phân loại ngày lễ.
3. [Database_SampleTest.sql](./backend/src/main/resources/db/Database_SampleTest.sql) — Nạp dữ liệu mẫu phục vụ kiểm thử.

### Bước 2: Cấu hình môi trường Backend & Frontend

1. **Backend:** Tham khảo [backend/.env.example](./backend/.env.example) hoặc cấu hình trực tiếp trong `backend/src/main/resources/application.yml` / `application-dev.yml` (mặc định profile `dev`, database `attendance_db`).
2. **Frontend:** File `frontend/.env.development` đã cấu hình sẵn `VITE_API_BASE_URL` trỏ về `http://localhost:8080/api/v1`.

### Bước 3: Chạy Backend (Java 21 + Spring Boot)

```bash
cd backend
mvn spring-boot:run
```

- **Backend API Base URL:** `http://localhost:8080/api/v1`
- **Swagger UI (API Docs):** `http://localhost:8080/swagger-ui.html`
- **Chạy Unit Test Backend:**
  ```bash
  mvn test
  ```

### Bước 4: Chạy Frontend (Vue 3 + Vite)

Mở một terminal mới tại thư mục `frontend/`:

```bash
cd frontend
npm install
npm run dev
```

- **Frontend URL:** `http://localhost:5173`
- **Kiểm tra TypeScript & Build Production:**
  ```bash
  npm run type-check
  npm run build
  ```

---

## 5. Format API Response chuẩn

Tất cả REST API (trừ endpoint xuất CSV binary `GET /api/v1/reports/man-hours/export`) đều trả về wrapper `ApiResponse<T>`:

```json
{
  "success": true,
  "message": "Success",
  "data": {},
  "timestamp": "2026-11-28T14:30:00"
}
```
