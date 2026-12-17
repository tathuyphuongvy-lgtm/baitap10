package vn.edu.hcmute.jwtdemo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmute.jwtdemo.entity.*;
import vn.edu.hcmute.jwtdemo.exception.ApiException;
import vn.edu.hcmute.jwtdemo.model.*;
import vn.edu.hcmute.jwtdemo.repository.TokenRepository;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class TokenService {
    private final TokenRepository tokens;
    private final JwtService jwt;
    private final long refreshExpiration;
    private final SecureRandom random = new SecureRandom();

    public TokenService(TokenRepository tokens, JwtService jwt,
                        @Value("${security.jwt.refresh-expiration-time}") long refreshExpiration) {
        this.tokens = tokens;
        this.jwt = jwt;
        if (refreshExpiration <= jwt.getExpirationTime()) {
            throw new IllegalArgumentException("Refresh token cần có thời hạn dài hơn access token");
        }
        this.refreshExpiration = refreshExpiration;
    }
    @Transactional
    public LoginResponse issue(User user) {
        return createPair(user);
    }
    private LoginResponse createPair(User user) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        String jti = UUID.randomUUID().toString();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant accessExpiry = now.plusMillis(jwt.getExpirationTime());
        Instant refreshExpiry = now.plusMillis(refreshExpiration);
        String access = jwt.generateToken(user.getEmail(), jti, now, accessExpiry);
        tokens.save(new Token(jti, user, hash(refresh), now, accessExpiry, refreshExpiry));
        return new LoginResponse(access, refresh, jwt.getExpirationTime(),
                refreshExpiration, "Bearer", jti);
    }
    @Transactional
    public LoginResponse refresh(String refreshToken) {
        Token old = tokens.lockByRefreshHash(hash(refreshToken)).orElseThrow(TokenService::invalidRefresh);
        Instant now = Instant.now();
        if (old.getRevokedAt() != null || !old.getRefreshExpiresAt().isAfter(now)) {
            throw invalidRefresh();
        }
        if (!old.getUser().isEnabled() || !old.getUser().isAccountNonLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Tài khoản không khả dụng.");
        }
        // Rotation: khóa bản ghi cũ, hủy cả cặp cũ và phát cặp mới trong cùng transaction.
        old.revoke(now, "ROTATED");
        return createPair(old.getUser());
    }
    @Transactional
    public void revokeByRefreshToken(String refreshToken) {
        Token token = tokens.lockByRefreshHash(hash(refreshToken)).orElseThrow(TokenService::invalidRefresh);
        token.revoke(Instant.now(), "LOGOUT");
    }
    @Transactional
    public void revokeOwned(Long userId, String id) {
        Token token = tokens.lockOwnedToken(id, userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy token của bạn."));
        token.revoke(Instant.now(), "MANUAL");
    }
    @Transactional(readOnly = true)
    public List<TokenResponse> list(Long userId, String currentId) {
        Instant now = Instant.now();
        return tokens.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(token -> TokenResponse.from(token, currentId, now)).toList();
    }
    public boolean isAccessActive(String id, String email) {
        return tokens.existsByIdAndUserEmailAndRevokedAtIsNullAndAccessExpiresAtAfter(id, email, Instant.now());
    }
    private static ApiException invalidRefresh() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Refresh token không hợp lệ, đã hết hạn hoặc bị thu hồi.");
    }
    private static String hash(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
