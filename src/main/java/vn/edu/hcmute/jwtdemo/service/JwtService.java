package vn.edu.hcmute.jwtdemo.service;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import com.nimbusds.jwt.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.text.ParseException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

/** Thay toàn bộ tác vụ JJWT của slide bằng Nimbus JOSE + JWT. */
@Service
public class JwtService {
    private final byte[] secret;
    private final String issuer;
    private final String audience;
    private final long expirationTime;

    public JwtService(@Value("${security.jwt.secret-key}") String key,
                      @Value("${security.jwt.issuer}") String issuer,
                      @Value("${security.jwt.audience}") String audience,
                      @Value("${security.jwt.expiration-time}") long expirationTime) {
        this.issuer = issuer;
        this.audience = audience;
        this.expirationTime = expirationTime;
        if (expirationTime <= 0) throw new IllegalArgumentException("JWT expiration must be positive");
        if (key.isBlank()) {
            // Phục vụ demo local: secret ngẫu nhiên mỗi lần khởi động.
            this.secret = new byte[32];
            new SecureRandom().nextBytes(this.secret);
        } else {
            this.secret = Base64.getDecoder().decode(key);
            if (this.secret.length < 32) throw new IllegalArgumentException("JWT_SECRET cần ít nhất 32 byte (Base64)");
        }
    }
    public String generateToken(String email, String jti, Instant now, Instant expiresAt) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer).audience(audience).subject(email)
                .jwtID(jti).issueTime(Date.from(now)).expirationTime(Date.from(expiresAt))
                .claim("token_type", "access").build();
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256)
                .type(JOSEObjectType.JWT).build(), claims);
        try {
            token.sign(new MACSigner(secret));
            return token.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Không thể ký JWT", e);
        }
    }
    public JWTClaimsSet verifyToken(String serialized) throws ParseException, JOSEException {
        SignedJWT token = SignedJWT.parse(serialized);
        if (!JWSAlgorithm.HS256.equals(token.getHeader().getAlgorithm())
                || !JOSEObjectType.JWT.equals(token.getHeader().getType())
                || !token.verify(new MACVerifier(secret))) {
            throw new JOSEException("Chữ ký JWT không hợp lệ");
        }
        JWTClaimsSet claims = token.getJWTClaimsSet();
        Instant now = Instant.now();
        if (!issuer.equals(claims.getIssuer()) || !claims.getAudience().contains(audience)
                || !"access".equals(claims.getStringClaim("token_type"))
                || claims.getSubject() == null || claims.getSubject().isBlank()
                || claims.getJWTID() == null || claims.getJWTID().isBlank()
                || claims.getIssueTime() == null || claims.getIssueTime().toInstant().isAfter(now)
                || claims.getExpirationTime() == null || !claims.getExpirationTime().toInstant().isAfter(now)) {
            throw new JOSEException("Claims JWT không hợp lệ hoặc đã hết hạn");
        }
        return claims;
    }
    public long getExpirationTime() { return expirationTime; }
}
