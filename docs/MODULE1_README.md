# Module 1 - Authentication & User Management

Nhánh: `module1-tduc` · Phụ trách: Member 1

Tài liệu này ghi lại những gì Module 1 **đã làm** trên nhánh này, cách chạy, cách kiểm tra
và những gì **chưa làm**.

## 1. Phạm vi đã làm

| Yêu cầu (tài liệu phân công) | Trạng thái |
|---|---|
| Đăng nhập, đăng xuất, làm mới phiên (JWT + Refresh Token) | Xong |
| Đăng ký tài khoản | Cố ý tắt (xem mục 6) |
| Phân quyền Super Admin / Faculty / Student | Xong |
| Kiểm soát đăng nhập đồng thời (một phiên hoạt động mỗi tài khoản) | Xong |
| Quản lý người dùng: tạo, sửa, xóa, khóa/mở khóa, nhập hàng loạt | Xong |
| Quản lý hồ sơ cá nhân, đổi mật khẩu | Xong |
| Quyền tự sửa hồ sơ (Head Admin bật/tắt cho từng người) | Xong |
| Cấu hình hệ thống (`SystemSetting`) | Xong (API + giao diện) |
| Nhật ký kiểm toán (`AuditLog`) | Xong (API + giao diện) |
| Gửi email tài khoản mới | Xong ở backend, mặc định tắt |

## 2. Backend

Đường dẫn gốc: `backend/src/main/java/com/testnexus/`

**Controller**
- `AuthController` - `/api/auth`
- `UserController` - `/api/users`
- `AuditLogController` - `/api/audit-logs`
- `SystemSettingController` - `/api/settings`

**Service**
- `AuthService` - đăng nhập, làm mới token, đăng xuất, quản lý phiên
- `UserService` - toàn bộ nghiệp vụ người dùng
- `AuditLogService` - ghi và đọc nhật ký
- `SystemSettingService` - đọc và cập nhật cấu hình
- `EmailService` - gửi thông tin tài khoản mới (không làm hỏng luồng chính khi gửi lỗi)

**Có sẵn từ skeleton, Module 1 dùng lại:** `SecurityConfig`, `JwtAuthFilter`, `JwtUtil`,
`UserDetailsServiceImpl`, `GlobalExceptionHandler`, `DataSeeder`, các entity `User`,
`RefreshToken`, `UserSession`, `AuditLog`, `SystemSetting`.

**Đã sửa trong `SecurityConfig`**
- Thêm phân quyền cho `/api/audit-logs/**`, `/api/settings/**` (chỉ Super Admin).
- `/api/users/faculty` chỉ Super Admin, `/api/users/students` chỉ Faculty và Super Admin.
- `/api/auth/validate` yêu cầu đã đăng nhập.
- Trả **403** (không phải 401) khi đã đăng nhập nhưng thiếu quyền. Frontend coi 401 là
  "hết phiên" và sẽ đăng xuất, nên trả sai mã sẽ đăng xuất người dùng oan.

### Danh sách API

| Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|
| POST | `/api/auth/login` | Công khai | Email + mật khẩu, trả JWT, refresh token, hồ sơ. Thay thế phiên cũ. |
| POST | `/api/auth/register` | Công khai | Luôn trả 403 |
| GET | `/api/auth/validate` | Đã đăng nhập | Kiểm tra token còn hiệu lực |
| POST | `/api/auth/refresh-token` | Công khai | Đổi refresh token lấy access token mới |
| POST | `/api/auth/logout`, `/logout-all` | Đã đăng nhập | Kết thúc phiên, thu hồi refresh token |
| GET | `/api/users/profile` | Đã đăng nhập | Hồ sơ của mình |
| PUT | `/api/users/profile` | Đã đăng nhập (cần `canEditProfile`) | Sửa hồ sơ của mình |
| POST | `/api/users/change-password` | Đã đăng nhập | Đổi mật khẩu |
| GET | `/api/users/students?search=` | Faculty, Super Admin | Danh sách sinh viên |
| GET | `/api/users/faculty?search=` | Super Admin | Danh sách giảng viên |
| POST | `/api/users/create` | Super Admin | Tạo một tài khoản faculty/student |
| POST | `/api/users/bulk-upload` | Super Admin | Tạo hàng loạt, báo từng dòng lỗi |
| PUT | `/api/users/{id}` | Super Admin | Sửa thông tin người dùng |
| PATCH | `/api/users/{id}/status` | Super Admin | `ACTIVE` / `INACTIVE` |
| PATCH | `/api/users/{id}/edit-permission` | Super Admin | Bật/tắt quyền tự sửa hồ sơ |
| DELETE | `/api/users/{id}` | Super Admin | Xóa người dùng |
| GET | `/api/audit-logs?page=&size=` | Super Admin | Nhật ký, mới nhất trước |
| GET | `/api/settings`, `/api/settings/{key}` | Super Admin | Đọc cấu hình |
| PUT | `/api/settings/{key}` | Super Admin | Tạo hoặc cập nhật cấu hình |

### Quy tắc nghiệp vụ

- **Một phiên mỗi tài khoản:** đăng nhập mới xóa phiên và refresh token cũ, token cũ bị từ chối.
- **Tài khoản do admin tạo** có `mustChangePassword = true`, mật khẩu mặc định `TestNexus@123`
  nếu không nhập. Người dùng bị ép đổi mật khẩu ở lần đăng nhập đầu.
- **Khóa tài khoản** đăng xuất người đó ngay lập tức.
- **Không thể** tự khóa, tự xóa, sửa hoặc xóa tài khoản Head Admin.
- **Xóa người dùng** bị chặn nếu họ có lượt thi hoặc kết quả (nên khóa thay vì xóa).
- **Email** được chuẩn hóa chữ thường, kiểm tra trùng và định dạng. Mật khẩu tối thiểu 6 ký tự.
- **Nhập hàng loạt** xử lý từng dòng độc lập: dòng lỗi bị bỏ qua và báo lại, không hủy cả lô.
- **Audit log** ghi: `LOGIN`, `LOGOUT`, `CREATE_USER`, `BULK_CREATE_USERS`, `UPDATE_USER`,
  `UPDATE_PROFILE`, `CHANGE_PASSWORD`, `ACTIVATE_USER`, `DEACTIVATE_USER`, `EDIT_PERMISSION`,
  `DELETE_USER`, `UPDATE_SETTING`.

## 3. Frontend

Đường dẫn gốc: `frontend/src/`

**Service**
- `services/authService.ts` - đăng nhập, đăng xuất, khôi phục phiên, kiểm tra phiên
- `services/userService.ts` - toàn bộ lời gọi `/api/users`
- `services/auditService.ts` - audit log và cấu hình hệ thống
- `services/bulkUsers.ts` - đọc file Excel/CSV, tải file mẫu

**Giao diện**

| File | Chức năng |
|---|---|
| `features/auth/Login` | Đăng nhập |
| `features/auth/Register` | Trang thông báo đăng ký đã đóng |
| `features/shared/ChangePw` | Đổi mật khẩu, bắt buộc ở lần đăng nhập đầu |
| `features/shared/Profile` | Xem và sửa hồ sơ (nếu được cấp quyền) |
| `features/admin-dashboard/UserManagement` | Quản lý giảng viên/sinh viên: tìm kiếm, thêm, sửa, khóa, xóa, nhập Excel |
| `features/admin-dashboard/SuperAdminDashboard` | Thống kê người dùng, audit log có phân trang |
| `features/admin-dashboard/SystemSettings` | Xem, sửa, thêm cấu hình hệ thống |
| `features/faculty-dashboard/AdminDashboard` | Trang chủ giảng viên |
| `features/faculty-dashboard/StudentList` | Danh sách sinh viên (chỉ đọc) |

**Đã sửa:** `context/AuthContext.tsx` - phiên khôi phục sau khi tải lại trang mà còn phải đổi
mật khẩu thì quay lại trang đổi mật khẩu.

## 4. Chạy thử

Yêu cầu: Java 21, MySQL 8, Maven, Node.

1. MySQL: tạo database `online_exam_db`. Chỉnh `spring.datasource.*` trong
   `backend/src/main/resources/application.properties` cho khớp máy (mặc định `root` / `root123`).
2. Backend: `cd backend && mvn spring-boot:run` (cổng 8080). Lần đầu chạy, Hibernate tự tạo bảng
   và `DataSeeder` tạo 3 tài khoản demo, mật khẩu chung `TestNexus@123`:
   - Head Admin: `headadmin@testnexus.com`
   - Faculty: `faculty@testnexus.com`
   - Student: `student@testnexus.com`
3. Frontend: `cd frontend && npm install && npm run dev`.
   Các trang của module khác (ngân hàng câu hỏi, đề thi, kết quả...) chưa có, và
   `AuthContext`/`AppRoutes` import `examService`, `resultService`, `utils/antiCheat` của module
   khác. Cần các file này để frontend build đầy đủ.

## 5. Đã kiểm tra

Backend chạy thật trên MySQL 8.4, các API đã gọi bằng `curl` và cho kết quả đúng: đăng nhập
đúng/sai, refresh token, đăng xuất, đăng ký bị chặn, tạo user, chặn email trùng, tạo hàng loạt,
khóa/mở khóa (tài khoản bị khóa không đăng nhập được), bật/tắt quyền tự sửa, sửa, xóa, đổi mật
khẩu, token cũ mất hiệu lực khi đăng nhập lại, phân quyền theo vai trò (403), audit log, settings.

Frontend: `tsc` không báo lỗi ở các file Module 1.

## 6. Chưa làm / lưu ý

- **Đăng ký công khai:** tắt có chủ đích theo docs dự án (`POST /api/auth/register` luôn 403).
  Tài khoản do Head Admin cấp.
- **Faculty tạo sinh viên:** `docs/DOCUMENTATION.md` có ghi, nhưng `SecurityConfig` chỉ cho Head
  Admin. Đang giữ theo `SecurityConfig`.
- **`emailService.ts` (frontend):** chưa làm, vì email do backend gửi và không có API nào để
  frontend gọi. Gửi mail mặc định tắt (`app.mail.enabled=false`); bật và cấu hình `spring.mail.*`
  để dùng.
- **Chưa có test tự động** (unit/integration).
- Giao diện chưa được kiểm tra đầy đủ trên trình duyệt.
- `tsconfig.json` đặt `ignoreDeprecations: "6.0"` nhưng `package.json` dùng TypeScript `^5.9.3`,
  nên `npm run typecheck` báo lỗi cấu hình. Lỗi có sẵn, không thuộc Module 1.
- `docs/database/01_schema.sql` và `02_seed.sql` thuộc thiết kế khác (cột `organization_name`,
  role `ROLE_ORG_ADMIN`), không khớp entity hiện tại. Module 1 dùng `ddl-auto=update` và
  `DataSeeder`, không dùng hai file này.
