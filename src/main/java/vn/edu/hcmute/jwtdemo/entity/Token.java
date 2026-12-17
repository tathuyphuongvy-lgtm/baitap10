package vn.edu.hcmute.jwtdemo.entity;

import jakarta.persistence.*;
import java.time.Instant;

/** Một bản ghi quản lý một cặp access JWT + refresh token. Không lưu token thô. */
@Entity
@Table(name = "tokens", indexes = {
    @Index(name = "idx_tokens_user", columnList = "user_id"),
    @Index(name = "idx_tokens_refresh_expiry", columnList = "refresh_expires_at")
})
public class Token {
    @Id @Column(length = 36)
    private String id; // JWT jti
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;
    @Column(nullable = false)
    private Instant createdAt;
    @Column(nullable = false)
    private Instant accessExpiresAt;
    @Column(name = "refresh_expires_at", nullable = false)
    private Instant refreshExpiresAt;
    private Instant revokedAt;
    @Column(length = 30)
    private String revokeReason;

    protected Token() {}
    public Token(String id, User user, String refreshTokenHash, Instant createdAt,
                 Instant accessExpiresAt, Instant refreshExpiresAt) {
        this.id = id;
        this.user = user;
        this.refreshTokenHash = refreshTokenHash;
        this.createdAt = createdAt;
        this.accessExpiresAt = accessExpiresAt;
        this.refreshExpiresAt = refreshExpiresAt;
    }
    public void revoke(Instant now, String reason) {
        if (revokedAt == null) {
            revokedAt = now;
            revokeReason = reason;
        }
    }
    public String getId() { return id; }
    public User getUser() { return user; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAccessExpiresAt() { return accessExpiresAt; }
    public Instant getRefreshExpiresAt() { return refreshExpiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public String getRevokeReason() { return revokeReason; }
}
