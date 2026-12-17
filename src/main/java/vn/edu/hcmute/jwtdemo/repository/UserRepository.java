package vn.edu.hcmute.jwtdemo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.hcmute.jwtdemo.entity.User;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
