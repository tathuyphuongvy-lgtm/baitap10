-- Bước 1: Chạy trước khi khởi động ứng dụng với profile mysql.
CREATE DATABASE IF NOT EXISTS jwt_springboot3
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Bước 2: Khởi động Spring Boot để Hibernate tạo bảng users và tokens.
-- Sau đó chạy riêng từng câu SELECT trong phần dưới để kiểm tra.
-- USE jwt_springboot3;
-- SELECT id, full_name, email, created_at FROM users;
-- SELECT id, user_id, access_expires_at, refresh_expires_at, revoked_at, revoke_reason
-- FROM tokens ORDER BY created_at DESC;
