# Bài tập JWT – Nimbus JOSE + JWT

**Môn:** Lập trình Web (WEBPR330479)  
**Bài giảng:** 04_JWT.pdf – Demo JWT với Spring Boot 3 / Spring Security 6

## 1. Nội dung thực hiện

- Đăng ký, đăng nhập, BCrypt password encoder, Spring Security stateless.
- Nimbus JOSE + JWT (`com.nimbusds:nimbus-jose-jwt`) thay cho các dependency JJWT trong slide; sử dụng `SignedJWT`, `MACSigner`, `MACVerifier`, HS256.
- Kiểm tra chữ ký, thuật toán, issuer, audience, subject, jti, iat, exp và quyền sử dụng access token trong database.
- REST API `/auth/signup`, `/auth/login`, `/users/me`, `/users` (kể cả trailing slash).
- Thymeleaf: `login.html`, `profile.html`, `mainjs.js` gọi AJAX bằng Fetch API, hiển thị hồ sơ và danh sách người dùng.
- Refresh token ngẫu nhiên 256-bit; lưu hash SHA-256, không lưu JWT hoặc refresh token nguyên bản trong DB.
- Refresh rotation: hủy cặp cũ, tạo cặp mới trong cùng transaction; khóa pessimistic để tránh refresh đồng thời cùng một token.
- Revoke theo refresh token (logout) hoặc theo ID của phiên thuộc tài khoản đang xác thực.
- Quản lý các bản ghi token và lý do bị thu hồi trên giao diện; xử lý lỗi 400, 401, 403, 404, 409.
- DTO chỉ trả thông tin công khai, không trả mật khẩu hoặc hash token.
- H2 file mặc định để chạy thử nhanh; hỗ trợ MySQL theo bài giảng.

## 2. Yêu cầu môi trường

JDK 21, VS Code hoặc IntelliJ, trình duyệt, kết nối mạng để Maven tải dependency lần đầu. Maven Wrapper được tích hợp; không cần cài Maven riêng.

### Chạy nhanh (H2)

Mở PowerShell trong thư mục có `pom.xml`:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS: `./mvnw spring-boot:run`.

Mở **http://localhost:8005/login**. Tạo tài khoản bằng giao diện (email tùy chọn, mật khẩu ít nhất 8 ký tự), sau đó đăng nhập. H2 ghi dữ liệu vào `.data/jwt_nimbus.mv.db`. Dữ liệu tài khoản và token được giữ lại sau khi tắt ứng dụng.

### Chạy MySQL như bài giảng (khuyến nghị khi nộp/demo DB)

Trước hết mở MySQL Workbench hoặc MySQL CLI và thực thi (hoặc mở file `database/mysql_setup.sql`):

```sql
CREATE DATABASE IF NOT EXISTS jwt_springboot3 CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Mở PowerShell trong thư mục project:

```powershell
$env:DB_USER = "root"
$env:DB_PASSWORD = "MAT_KHAU_MYSQL_CUA_BAN"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

Nếu MySQL dùng cổng khác, đặt thêm biến `DB_URL`. Hibernate tự tạo bảng `users`, `tokens`; không cần import dữ liệu. Không commit mật khẩu MySQL.

### Secret JWT

Nếu không có `JWT_SECRET`, ứng dụng tạo secret ngẫu nhiên trong RAM mỗi lần khởi động. Các JWT access cũ bị vô hiệu hóa sau restart nhưng refresh token vẫn truy xuất được từ database và có thể cấp cặp mới. Để JWT vẫn xác minh được qua restart, thiết lập một khóa Base64 32 byte (giữ an toàn, không đưa lên GitHub):

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
```

Giữ cùng secret giữa các lần chạy nếu cần duy trì hiệu lực JWT. Các thời hạn sửa trong `application.properties`: access 3.600.000 ms (1h), refresh 604.800.000 ms (7 ngày).

## 3. Đối chiếu các bước trong PDF

| Bước | Triển khai |
|---|---|
| 1 | pom.xml – Spring Boot 3, Security 6, Nimbus JOSE + JWT |
| 2 | entity/User.java, entity/Token.java |
| 3 | RegisterUserModel, LoginUserModel, LoginResponse, DTO refresh |
| 4 | UserRepository, TokenRepository, AuthenticationService, JwtService, TokenService, UserService |
| 5 | ApplicationConfiguration |
| 6 | JwtAuthenticationFilter |
| 7 | SecurityConfig |
| 8 | AuthenticationController, UserController |
| 9 | Postman collection và test tích hợp |
| 10 | GlobalExceptionHandler; login.html, profile.html, mainjs.js, AuthController |

## 4. API

| Method | Endpoint | Nội dung và yêu cầu |
|---|---|---|
| POST | /auth/signup | JSON email, password, fullName; 201 |
| POST | /auth/login | JSON email, password; 200 trả token, refreshToken, expiresIn (ms), refreshExpiresIn (ms), tokenType, tokenId |
| GET | /users/me | Authorization: Bearer ACCESS_TOKEN; 200 |
| GET | /users hoặc /users/ | Bearer; 200 danh sách người dùng (theo demo trong slide) |
| POST | /auth/refresh | JSON refreshToken, không cần access JWT; 200 cặp token mới |
| POST | /auth/revoke hoặc /auth/logout | JSON refreshToken; 204, cả cặp token mất hiệu lực |
| GET | /auth/tokens | Bearer; danh sách token của tài khoản hiện tại |
| DELETE | /auth/tokens/{id} | Bearer; 204 khi thu hồi token thuộc tài khoản hiện tại |
| GET | /login, /user/profile | View Thymeleaf; profile lấy dữ liệu qua API có Bearer |

Ví dụ đăng ký:

```json
{"email":"demo@example.com","password":"Demo@12345","fullName":"Người dùng mẫu"}
```

Ví dụ đăng nhập:

```json
{"email":"demo@example.com","password":"Demo@12345"}
```

Ví dụ refresh/revoke:

```json
{"refreshToken":"<refreshToken từ kết quả login/refresh>"}
```

## 5. Database và vòng đời

```mermaid
flowchart TD
    A[Login: email + password] --> B[BCrypt xác thực]
    B --> C[Nimbus ký JWT HS256]
    B --> D[Tạo refresh token ngẫu nhiên]
    C --> E[(tokens: jti, hash, expiry)]
    D --> E
    E --> F[Bearer JWT: kiểm tra chữ ký + DB]
    E --> G[Refresh: revoke cũ + cấp cặp mới]
    E --> H[Revoke: cập nhật revoked_at]
    H --> I[Từ chối access và refresh cũ]
```

**users:** id, full_name, email, images, password (BCrypt), created_at, updated_at.

**tokens:** id (JWT jti), user_id (FK), refresh_token_hash, created_at, access_expires_at, refresh_expires_at, revoked_at, revoke_reason. Một bản ghi đại diện một cặp token. Trạng thái tính từ thời hạn và revoked_at, không xóa bản ghi để có lịch sử demo.

```sql
SELECT id, full_name, email, created_at FROM users;
SELECT id, user_id, created_at, access_expires_at, refresh_expires_at,
       revoked_at, revoke_reason,
       CASE
          WHEN revoked_at IS NOT NULL THEN 'REVOKED'
          WHEN refresh_expires_at <= CURRENT_TIMESTAMP THEN 'EXPIRED'
          ELSE 'ACTIVE'
       END AS status
FROM tokens
ORDER BY created_at DESC;
```

## 6. Kiểm thử / demo

### Giao diện

1. Vào http://localhost:8005/login, đăng ký tài khoản mới, đăng nhập.
2. Kiểm tra hồ sơ, danh sách user, bảng quản lý token (ACTIVE).
3. Chọn **Refresh token**: xuất hiện cặp mới; cặp cũ ghi REVOKED, lý do ROTATED.
4. Đăng nhập một phiên khác với cùng tài khoản; quay lại phiên trước để tải lại danh sách và chọn Thu hồi bản ghi khác.
5. Đăng xuất → LOGOUT và trở lại trang đăng nhập. Access token và refresh token cũ đều không còn hợp lệ.
6. Với MySQL Workbench, chạy truy vấn mục 5 để chứng minh dữ liệu đã cập nhật.

### Postman

Import `postman/JWT_Nimbus.postman_collection.json`. Chạy lần lượt các request từ trên xuống. Request signup sinh email mới, login/refresh tự cập nhật biến token của collection. Test access và refresh cũ đều phải trả 401, test cuối kiểm tra token sau revoke cũng bị từ chối.

### Kiểm thử tự động

```powershell
.\mvnw.cmd clean test
```

Các test dùng H2 in-memory riêng; không ghi vào DB demo. Bao gồm signup/login, JWT hợp lệ, token lỗi chữ ký, hết hạn, jti không có trong DB, refresh rotation, reuse, revoke/logout, revoke của người khác, sai mật khẩu, email trùng và validation.

## 7. Lưu ý

Đây là bài tập chạy local, không phải hệ thống xác thực production. Giao diện dùng sessionStorage để chuyển giữa các view theo yêu cầu AJAX của bài giảng; token vẫn có thể bị lấy bởi mã JavaScript độc hại nếu ứng dụng bị XSS. Không sử dụng token demo trong môi trường công khai. Khi triển khai thật cần HTTPS, chiến lược lưu token an toàn, giới hạn tần suất đăng nhập, phân quyền chi tiết (đặc biệt API danh sách user), quản lý secret, vòng đời phiên, chính sách dọn dữ liệu và audit. Không chia sẻ token trong ảnh chụp công khai.

## 8. GitHub

Tên repository đề xuất: `BT_JWT_Nimbus`.

Tạo repository trống trên GitHub (không thêm README, .gitignore hay license từ GitHub), rồi mở PowerShell tại thư mục project. Thay `YOUR-USERNAME` bằng tên tài khoản GitHub của bạn.

```powershell
git init
git add .
git commit -m "Complete JWT exercise with Nimbus and token management"
git branch -M main
git remote add origin https://github.com/YOUR-USERNAME/BT_JWT_Nimbus.git
git push -u origin main
```

Các lần cập nhật tiếp theo:

```powershell
git add .
git commit -m "Update JWT assignment"
git push
```

Kết quả thực tế: xem [TEST_RESULTS.md](TEST_RESULTS.md).
