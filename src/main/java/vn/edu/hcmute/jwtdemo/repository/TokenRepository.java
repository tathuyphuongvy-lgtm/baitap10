package vn.edu.hcmute.jwtdemo.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import vn.edu.hcmute.jwtdemo.entity.Token;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TokenRepository extends JpaRepository<Token, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Token t join fetch t.user where t.refreshTokenHash = :hash")
    Optional<Token> lockByRefreshHash(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Token t where t.id = :id and t.user.id = :userId")
    Optional<Token> lockOwnedToken(@Param("id") String id, @Param("userId") Long userId);

    boolean existsByIdAndUserEmailAndRevokedAtIsNullAndAccessExpiresAtAfter(
            String id, String email, Instant now);
    List<Token> findByUserIdOrderByCreatedAtDesc(Long userId);
}
