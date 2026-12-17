package vn.edu.hcmute.jwtdemo.service;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmute.jwtdemo.model.UserResponse;
import vn.edu.hcmute.jwtdemo.repository.UserRepository;
import java.util.List;

@Service
public class UserService {
    private final UserRepository users;
    public UserService(UserRepository users) { this.users = users; }
    @Transactional(readOnly = true)
    public List<UserResponse> allUsers() {
        return users.findAll(Sort.by("id")).stream().map(UserResponse::from).toList();
    }
}
