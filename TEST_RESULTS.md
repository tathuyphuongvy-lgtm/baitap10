# Kết quả kiểm thử

Môi trường kiểm thử: OpenJDK 21.0.13.1, Maven 3.9.11, Spring Boot 3.5.7, H2 in-memory.

Lệnh chạy: `mvn clean test` (tương đương `mvnw.cmd clean test` trên Windows).

Kết quả Maven Surefire trên bản gốc, ngày 14/12/2026:

```text
Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

| Test | Kết quả |
|---|---|
| signupLoginProfileRotationAndRevoke | PASS |
| anotherUserCannotRevokeYourTokenAndManualRevocationWorks | PASS |
| malformedTamperedExpiredAndUnknownJwtAreRejected | PASS |
| expiredAccessInDatabaseCanRefreshButExpiredRefreshCannot | PASS |
| ajaxViewsRenderWithoutAuthentication | PASS |
| concurrentRefreshAllowsExactlyOneRotation | PASS |
| wrongPasswordAndDuplicateEmailReturnCorrectErrors | PASS |

Hai view Thymeleaf và các tài nguyên tĩnh đã được kiểm tra bằng MockMvc; JavaScript đã qua kiểm tra cú pháp `node --check`. MySQL đã có profile và script tạo database, chưa chạy kiểm thử trực tiếp trên MySQL server trong môi trường này.

Bản tông tím chỉ sửa giao diện, tài liệu và dữ liệu mẫu. Đã kiểm tra cú pháp JavaScript, định dạng Postman và tính toàn vẹn của ZIP. Chưa chạy lại bộ test Maven do môi trường thiếu dependency.
