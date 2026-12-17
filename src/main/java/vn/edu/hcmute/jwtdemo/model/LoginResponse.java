package vn.edu.hcmute.jwtdemo.model;

/** expiresIn và refreshExpiresIn tính bằng millisecond để tương thích bài giảng. */
public record LoginResponse(String token, String refreshToken, long expiresIn,
                            long refreshExpiresIn, String tokenType, String tokenId) {}
