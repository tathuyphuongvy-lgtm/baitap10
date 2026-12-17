package vn.edu.hcmute.jwtdemo.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmute.jwtdemo.entity.User;
import vn.edu.hcmute.jwtdemo.exception.ApiException;
import vn.edu.hcmute.jwtdemo.model.*;
import vn.edu.hcmute.jwtdemo.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthenticationService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthenticationManager manager;
    private final TokenService tokens;

    public AuthenticationService(UserRepository users, PasswordEncoder encoder,
                                 AuthenticationManager manager, TokenService tokens) {
        this.users = users; this.encoder = encoder; this.manager = manager; this.tokens = tokens;
    }
    @Transactional
    public UserResponse signup(RegisterUserModel model) {
        String email = normalize(model.email());
        if (users.existsByEmail(email)) throw new ApiException(HttpStatus.CONFLICT, "Email đã được đăng ký.");
        if (model.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Mật khẩu tối đa 72 byte UTF-8.");
        User user = users.saveAndFlush(new User(model.fullName().strip(), email, encoder.encode(model.password())));
        return UserResponse.from(user);
    }
    public LoginResponse authenticate(LoginUserModel model) {
        if (model.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new BadCredentialsException("Invalid credentials");
        var authentication = manager.authenticate(
                new UsernamePasswordAuthenticationToken(normalize(model.email()), model.password()));
        return tokens.issue((User) authentication.getPrincipal());
    }
    private static String normalize(String email) { return email.strip().toLowerCase(Locale.ROOT); }
}
