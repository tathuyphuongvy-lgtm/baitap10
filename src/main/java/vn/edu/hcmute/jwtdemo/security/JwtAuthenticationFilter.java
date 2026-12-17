package vn.edu.hcmute.jwtdemo.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.hcmute.jwtdemo.service.*;
import java.io.IOException;
import java.text.ParseException;

/** Mỗi request phải vượt qua cả xác minh Nimbus và kiểm tra token trong database. */
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final TokenService tokens;
    private final UserDetailsService users;

    public JwtAuthenticationFilter(JwtService jwt, TokenService tokens, UserDetailsService users) {
        this.jwt = jwt; this.tokens = tokens; this.users = users;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                JWTClaimsSet claims = jwt.verifyToken(header.substring(7));
                if (!tokens.isAccessActive(claims.getJWTID(), claims.getSubject())) {
                    unauthorized(response);
                    return;
                }
                UserDetails user = users.loadUserByUsername(claims.getSubject());
                if (!user.isEnabled() || !user.isAccountNonLocked() || !user.isAccountNonExpired()) {
                    response.setStatus(403);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"status\":403,\"message\":\"Tài khoản không khả dụng.\"}");
                    return;
                }
                var auth = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                auth.setDetails(claims.getJWTID());
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (ParseException | JOSEException | UsernameNotFoundException e) {
                SecurityContextHolder.clearContext();
                unauthorized(response);
                return;
            }
        }
        chain.doFilter(request, response);
    }
    private void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(401);
        response.setHeader("WWW-Authenticate", "Bearer");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"status\":401,\"message\":\"Access token không hợp lệ, hết hạn hoặc bị thu hồi.\"}");
    }
}
