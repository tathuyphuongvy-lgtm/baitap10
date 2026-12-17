package vn.edu.hcmute.jwtdemo.model;

import vn.edu.hcmute.jwtdemo.entity.Token;
import java.time.Instant;

public record TokenResponse(String id, Instant createdAt, Instant accessExpiresAt,
                            Instant refreshExpiresAt, Instant revokedAt,
                            String revokeReason, String status, String accessStatus,
                            boolean current) {
    public static TokenResponse from(Token token, String currentId, Instant now) {
        boolean revoked = token.getRevokedAt() != null;
        return new TokenResponse(token.getId(), token.getCreatedAt(), token.getAccessExpiresAt(),
                token.getRefreshExpiresAt(), token.getRevokedAt(), token.getRevokeReason(),
                revoked ? "REVOKED" : token.getRefreshExpiresAt().isAfter(now) ? "ACTIVE" : "EXPIRED",
                revoked ? "REVOKED" : token.getAccessExpiresAt().isAfter(now) ? "ACTIVE" : "EXPIRED",
                token.getId().equals(currentId));
    }
}
