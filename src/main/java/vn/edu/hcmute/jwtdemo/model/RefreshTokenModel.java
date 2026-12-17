package vn.edu.hcmute.jwtdemo.model;

import jakarta.validation.constraints.*;

public record RefreshTokenModel(@NotBlank @Size(max = 128) String refreshToken) {}
