# Cấu trúc Dự án & Quy ước Code (Project Structure & Conventions)

Tài liệu này mô tả cấu trúc thư mục, trách nhiệm từng tầng (layer) và quy ước kỹ thuật của hệ thống **Attendance Management System (AMS – 勤怠管理システム)**.

---

## 1. Cấu trúc tổng thể (Directory Tree)

```text
project1/
├── .gitignore
├── AGENTS.md                         # Quy tắc chung & phạm vi dự án
├── CLAUDE.md                         # Ngữ cảnh dự án cho Claude Code
├── README.md                         # Hướng dẫn setup và chạy dự án
├── PROJECT_STRUCTURE.md              # Tài liệu cấu trúc & quy ước (file này)
├── docs/                             # Đặc tả API, Design System, DB và màn hình SCR-01 ~ POP-06
│
├── backend/                          # Mã nguồn Java 21 + Spring Boot 3.3.5
│   ├── .env.example
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/project/app/
│       │   │   ├── Application.java
│       │   │   ├── common/
│       │   │   │   ├── exception/    # BusinessException, ErrorCode, GlobalExceptionHandler, ResourceNotFoundException
│       │   │   │   └── response/     # ApiResponse, PageMeta
│       │   │   ├── config/           # CorsConfig, JpaAuditingConfig, SecurityConfig
│       │   │   ├── controller/       # AuthController, DailyLogController, MasterTaskController, ProjectController, ReportController, UserController
│       │   │   ├── dto/
│       │   │   │   ├── request/      # CreateDailyLogRequest, UpdateDailyLogRequest, CreateProjectRequest, ...
│       │   │   │   └── response/     # LoginResponse, DailyLogListResponse, ProjectDetailResponse, ManHoursItemResponse, ...
│       │   │   ├── entity/           # BaseEntity, DailyLog, DailyLogDetail, Department, Holiday, Project, ProjectMember, ProjectMemberId, Task, User
│       │   │   ├── mapper/           # AuthMapper, DailyLogMapper, ProjectMapper, ReportFilterMapper, UserMapper
│       │   │   ├── repository/       # JpaRepository + repository/projection/ (ManHoursAggregationProjection)
│       │   │   ├── security/         # CurrentUser, CurrentUserProvider, JwtAuthenticationFilter, JwtTokenProvider, Role, UserPrincipal, ...
│       │   │   └── service/          # AuthService, DailyLogService, ManHoursReportService, MasterTaskService, ProjectService, ReportFilterService, UserService + impl/
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-dev.yml
│       │       └── db/
│       │           ├── Database_attendance.sql
│       │           ├── Database_SampleTest.sql
│       │           └── migration_01_add_holiday_type.sql
│       └── test/
│           └── java/com/project/app/
│               ├── security/         # JwtTokenProviderTest
│               └── service/          # AuthServiceImplTest, DailyLogCreateUpdateServiceTest, DailyLogServiceImplTest, ManHoursReportServiceImplTest, ProjectServiceImplTest, ReportFilterServiceImplTest, UserServiceImplTest
│
└── frontend/                         # Mã nguồn Vue 3.5 + Vite 5.4 + TypeScript 5.6
    ├── .env.development
    ├── .env.example
    ├── .prettierrc
    ├── env.d.ts
    ├── index.html
    ├── package.json
    ├── tsconfig.json
    ├── tsconfig.app.json
    ├── tsconfig.node.json
    ├── vite.config.ts
    └── src/
        ├── App.vue
        ├── main.ts
        ├── api/                      # axiosClient.ts, attendanceApi.ts, authApi.ts, projectApi.ts, reportApi.ts
        ├── assets/styles/main.css    # Design tokens (CSS Variables) và utility styles dùng chung
        ├── components/
        │   ├── attendance/           # AccountSearchSelect, AttendanceDetailModal, DailyLogModal, DatePickerPopup, EmployeeAttendanceDetailModal, MonthPickerPopover
        │   ├── common/               # AppHeader, AppSidebar, BaseButton, BasePagination
        │   ├── project/              # AddMemberModal, MemberSearchSelect, ProjectCard, ProjectDetailModal, ProjectFormModal, ProjectSearchCombobox
        │   └── report/               # CsvExportConfirmModal, ReportFilterSelect
        ├── composables/              # useCurrentUser.ts, useNotification.ts
        ├── router/index.ts           # Định nghĩa route + navigation guard (auth & role)
        ├── stores/                   # authStore.ts, managerAttendanceStore.ts, projectStore.ts
        ├── types/                    # api.ts, attendance.ts, auth.ts, project.ts, report.ts
        ├── utils/                    # attendanceTime.ts
        └── views/                    # LoginView, AttendanceListView, DailyLogEditView, ProjectListView, ManagerAttendanceView, ManHoursReportView
```

---

## 2. Kiến trúc Backend (`backend/`)

Backend áp dụng mô hình **Layered Architecture** (Phân tầng theo trách nhiệm).

### Luồng xử lý Request
```text
Client (Vue 3)
  │
  ▼
Security Filter (JwtAuthenticationFilter)
  │
  ▼
Controller  ──(nhận Request DTO, validate @Valid, trả về ApiResponse<T>)
  │
  ▼
Service     ──(xử lý business logic BR-01 ~ BR-16, quản lý @Transactional)
  │
  ▼
Mapper      ──(chuyển đổi giữa Request DTO <-> Entity <-> Response DTO)
  │
  ▼
Repository  ──(giao tiếp Database qua Spring Data JPA, lọc deleted_at IS NULL)
  │
  ▼
MySQL Database (attendance_db)
```

### Vai trò từng package trong `com.project.app`

| Package | Trách nhiệm | Quy tắc |
| :--- | :--- | :--- |
| `controller` | Tiếp nhận HTTP Request, định nghĩa REST endpoints (`/api/v1/...`), validate đầu vào (`@Valid`) và trả về `ResponseEntity<ApiResponse<T>>`. | **Không** viết logic nghiệp vụ hoặc gọi trực tiếp `Repository` trong Controller. |
| `service` & `service.impl` | Khai báo interface nghiệp vụ (`DailyLogService`, `ProjectService`, ...) và cài đặt logic, kiểm tra `BR-xx`, phân quyền và transaction (`@Transactional`). | Đặt `@Transactional(readOnly = true)` ở thao tác đọc và `@Transactional` cho các method ghi dữ liệu. |
| `repository` | Giao tiếp DB bằng `JpaRepository` và Projection (`ManHoursAggregationProjection`). | Mọi truy vấn dữ liệu bảng có soft delete đều phải lọc `deleted_at IS NULL`. |
| `entity` | Ánh xạ 8 bảng trong MySQL `attendance_db` (`@Entity`). Kế thừa `BaseEntity` (`createdAt`, `updatedAt`, `deletedAt`). | **Không** trả trực tiếp `Entity` ra API response. |
| `dto.request` / `dto.response` | Tách biệt dữ liệu đầu vào (Validation) và dữ liệu đầu ra. | Luôn dùng DTO để giao tiếp với Controller. |
| `mapper` | Chuyển đổi dữ liệu giữa `DTO` và `Entity`. | Tập trung mapping tại đây để Service gọn gàng. |
| `security` | Xử lý JWT (`JwtTokenProvider`, `JwtAuthenticationFilter`), thông tin user hiện tại (`CurrentUserProvider`, `UserPrincipal`), chuẩn hóa role `STAFF` / `MANAGER`. | Mọi role trả về API & JWT phải viết hoa (`STAFF` / `MANAGER`). |
| `common.response` | Chứa `ApiResponse<T>` và `PageMeta` chuẩn hóa JSON trả về cho toàn bộ hệ thống. | Mọi endpoint JSON đều bọc dữ liệu trong `ApiResponse`. |
| `common.exception` | Chứa `BusinessException`, `ErrorCode`, `ResourceNotFoundException` và `GlobalExceptionHandler`. | Ném exception chuẩn `ErrorCode`, không `try/catch` tràn lan ở Controller. |
| `config` | Cấu hình chung: `CorsConfig`, `JpaAuditingConfig`, `SecurityConfig`. | Giữ tách biệt khỏi logic nghiệp vụ. |

---

## 3. Kiến trúc Frontend (`frontend/`)

Frontend sử dụng **Vue 3 Composition API** (`<script setup lang="ts">`) kết hợp **TypeScript**, **Pinia**, **Vue Router** và **Axios**.

### Luồng dữ liệu (Data Flow)
```text
View (VD: AttendanceListView.vue, ProjectListView.vue)
  ├── render UI bằng Components dùng chung & theo module (BaseButton, BasePagination, Modal...)
  ├── đọc/ghi state qua Store hoặc API Module (authStore, projectStore, attendanceApi...)
  │      │
  │      ▼
  │   API Module (attendanceApi.ts, projectApi.ts...) ──► axiosClient.ts ──► Backend REST API
  │
  └── hiển thị thông báo qua Composable (useNotification)
```

### Vai trò từng thư mục trong `src/`

| Thư mục | Trách nhiệm | Quy ước |
| :--- | :--- | :--- |
| `views/` | Các màn hình chính gắn với route trong Vue Router (`LoginView.vue`, `AttendanceListView.vue`, `DailyLogEditView.vue`, `ProjectListView.vue`, `ManagerAttendanceView.vue`, `ManHoursReportView.vue`). | Điều phối dữ liệu từ Store/API xuống các Component con. |
| `components/common/` | UI component dùng chung toàn dự án (`AppHeader.vue`, `AppSidebar.vue`, `BaseButton.vue`, `BasePagination.vue`). | Tái sử dụng tối đa giữa các màn hình. |
| `components/<feature>/` | Component chuyên biệt theo nghiệp vụ: `attendance/`, `project/`, `report/`. | Tổ chức theo feature để dễ bảo trì. |
| `stores/` | Quản lý state tập trung bằng Pinia (`authStore.ts`, `projectStore.ts`, `managerAttendanceStore.ts`). | Dùng Setup Store syntax (`defineStore('name', () => { ... })`). |
| `api/` | Chứa `axiosClient.ts` (base URL, JWT interceptor, chuẩn hóa `ApiClientError`) và các module API (`authApi.ts`, `attendanceApi.ts`, `projectApi.ts`, `reportApi.ts`). | Component/View **không** gọi `axios` trực tiếp, luôn đi qua `api/`. |
| `composables/` | Logic dùng chung (`useNotification.ts`, `useCurrentUser.ts`). | Đặt tên bắt đầu bằng `use...`. |
| `types/` | Khai báo TypeScript interface/type dùng chung (`api.ts`, `auth.ts`, `attendance.ts`, `project.ts`, `report.ts`). | Đồng bộ kiểu dữ liệu với DTO của Backend. |
| `utils/` | Hàm tiện ích thuần (`attendanceTime.ts`). | Dùng cho tính toán/định dạng giờ, không chứa side-effect UI. |
| `router/` | Cấu hình route, meta role (`STAFF`, `MANAGER`), navigation guard kiểm tra phiên đăng nhập. | Dùng lazy loading `() => import('@/views/...')`. |
| `assets/styles/` | Design System tập trung trong `main.css` (CSS Variables `--color-*`, `--radius-*`, class `.card`, `.data-table`, `.badge`, `.form-input`). | Không dùng Tailwind CSS; dùng CSS Variables kết hợp `<style scoped>`. |

---

## 4. Quy ước Code (Coding Conventions)

### Backend (Java 21)
1. **Đặt tên REST API:** Dùng danh từ số nhiều, kebab-case, có version `/api/v1/...` (VD: `/api/v1/daily-logs`, `/api/v1/projects`, `/api/v1/reports/man-hours`).
2. **Format Response chuẩn (`ApiResponse<T>`):**
   - Thành công: `{ "success": true, "message": "...", "data": ..., "timestamp": "..." }`
   - Thất bại: `{ "success": false, "errorCode": "...", "message": "...", "data": ..., "timestamp": "..." }`
3. **Constructor Injection:** Dùng `@RequiredArgsConstructor` của Lombok kết hợp field `private final`.
4. **Java 21:** Tận dụng `record`, pattern matching và `var` hợp lý cho biến cục bộ.

### Frontend (Vue 3 + TypeScript)
1. **Single File Component:** Luôn dùng `<script setup lang="ts">` theo thứ tự `<script>` → `<template>` → `<style scoped>`.
2. **Đặt tên file:**
   - Component & View: `PascalCase` (VD: `DailyLogModal.vue`, `AttendanceListView.vue`).
   - API, Store, Type, Utility: `camelCase` (VD: `attendanceApi.ts`, `projectStore.ts`, `attendanceTime.ts`).
   - Composable: `use` + `PascalCase` (VD: `useNotification.ts`).
3. **TypeScript nghiêm ngặt:** Khai báo kiểu rõ ràng cho `props`, `emits` và dữ liệu API (`ApiResponse<T>`), tránh dùng `any`.
