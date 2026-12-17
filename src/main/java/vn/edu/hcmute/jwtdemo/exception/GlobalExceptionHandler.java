package vn.edu.hcmute.jwtdemo.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> api(ApiException e) {
        return error(e.getStatus(), e.getMessage());
    }
    @ExceptionHandler(AccountStatusException.class)
    public ResponseEntity<Map<String, Object>> locked() {
        return error(HttpStatus.FORBIDDEN, "Tài khoản không khả dụng.");
    }
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> badLogin() {
        return error(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không hợp lệ.");
    }
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> denied() {
        return error(HttpStatus.FORBIDDEN, "Không có quyền truy cập.");
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException e) {
        String field = e.getBindingResult().getFieldErrors().isEmpty() ? "Dữ liệu" :
                e.getBindingResult().getFieldErrors().getFirst().getField();
        return error(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ: " + field);
    }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> malformed() {
        return error(HttpStatus.BAD_REQUEST, "JSON không hợp lệ.");
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> conflict() {
        return error(HttpStatus.CONFLICT, "Dữ liệu đã tồn tại hoặc vi phạm ràng buộc.");
    }
    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
    }
}
