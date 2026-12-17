package vn.edu.hcmute.jwtdemo.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmute.jwtdemo.entity.User;
import vn.edu.hcmute.jwtdemo.model.UserResponse;
import vn.edu.hcmute.jwtdemo.service.UserService;
import java.util.List;

@RestController
@RequestMapping("/users")
public class UserController {
    private final UserService users;
    public UserController(UserService users) { this.users = users; }
    @GetMapping("/me")
    public UserResponse authenticatedUser(@AuthenticationPrincipal User user) {
        return UserResponse.from(user);
    }
    @GetMapping({"", "/"})
    public List<UserResponse> allUsers() { return users.allUsers(); }
}
