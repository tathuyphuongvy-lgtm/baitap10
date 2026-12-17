package vn.edu.hcmute.jwtdemo.controller;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmute.jwtdemo.entity.User;
import vn.edu.hcmute.jwtdemo.model.*;
import vn.edu.hcmute.jwtdemo.service.*;
import java.util.List;

@RestController
@RequestMapping("/auth")
public class AuthenticationController {
    private final AuthenticationService authentication;
    private final TokenService tokens;
    public AuthenticationController(AuthenticationService authentication, TokenService tokens) {
        this.authentication = authentication; this.tokens = tokens;
    }
    @PostMapping("/signup")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterUserModel model) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authentication.signup(model));
    }
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginUserModel model) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authentication.authenticate(model));
    }
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(@Valid @RequestBody RefreshTokenModel model) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens.refresh(model.refreshToken()));
    }
    @PostMapping({"/revoke", "/logout"})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@Valid @RequestBody RefreshTokenModel model) {
        tokens.revokeByRefreshToken(model.refreshToken());
    }
    @GetMapping("/tokens")
    public List<TokenResponse> sessions(@AuthenticationPrincipal User user, Authentication authentication) {
        return tokens.list(user.getId(), (String) authentication.getDetails());
    }
    @DeleteMapping("/tokens/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeSession(@AuthenticationPrincipal User user, @PathVariable String id) {
        tokens.revokeOwned(user.getId(), id);
    }
}
