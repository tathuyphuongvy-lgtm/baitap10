package vn.edu.hcmute.jwtdemo;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hcmute.jwtdemo.service.JwtService;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:jwt_test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class JwtFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    private final String password = "Demo@12345";

    private String account() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        mvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", password, "fullName", "Người dùng mẫu"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist());
        return email;
    }
    private JsonNode login(String email) throws Exception {
        return read(mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString());
    }
    private JsonNode read(String json) throws Exception { return mapper.readTree(json); }
    private String token(JsonNode node) { return node.get("token").asText(); }
    private String refresh(JsonNode node) { return node.get("refreshToken").asText(); }
    private String id(JsonNode node) { return node.get("tokenId").asText(); }
    private String refreshBody(JsonNode node) throws Exception {
        return mapper.writeValueAsString(Map.of("refreshToken", refresh(node)));
    }
    private String bearer(JsonNode node) { return "Bearer " + token(node); }

    @Test
    void signupLoginProfileRotationAndRevoke() throws Exception {
        String email = account();
        JsonNode first = login(email);
        String storedHash = jdbc.queryForObject("select refresh_token_hash from tokens where id = ?", String.class, id(first));
        assertThat(storedHash).hasSize(64).isNotEqualTo(refresh(first));
        String storedPassword = jdbc.queryForObject("select password from users where email = ?", String.class, email);
        assertThat(storedPassword).startsWith("$2").isNotEqualTo(password);
        assertThat(jwt.verifyToken(token(first)).getJWTID()).isEqualTo(id(first));
        mvc.perform(get("/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", bearer(first)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(get("/users/").header("Authorization", bearer(first))).andExpect(status().isOk());
        mvc.perform(get("/users").header("Authorization", bearer(first))).andExpect(status().isOk());

        JsonNode second = read(mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(first))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(id(second)).isNotEqualTo(id(first));
        assertThat(refresh(second)).isNotEqualTo(refresh(first));
        assertThat(jdbc.queryForObject("select revoke_reason from tokens where id = ?", String.class, id(first))).isEqualTo("ROTATED");
        mvc.perform(get("/users/me").header("Authorization", bearer(first))).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(first))).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", bearer(second))).andExpect(status().isOk());
        mvc.perform(get("/auth/tokens").header("Authorization", bearer(second)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.status == 'REVOKED')]").isNotEmpty());

        mvc.perform(post("/auth/revoke").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(second))).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select revoke_reason from tokens where id = ?", String.class, id(second))).isEqualTo("LOGOUT");
        mvc.perform(get("/users/me").header("Authorization", bearer(second))).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(second))).andExpect(status().isUnauthorized());
    }

    @Test
    void anotherUserCannotRevokeYourTokenAndManualRevocationWorks() throws Exception {
        String email = account();
        JsonNode first = login(email);
        JsonNode otherSession = login(email);
        JsonNode outsider = login(account());
        mvc.perform(delete("/auth/tokens/" + id(first)).header("Authorization", bearer(outsider)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/auth/tokens/" + id(first)).header("Authorization", bearer(otherSession)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/users/me").header("Authorization", bearer(first))).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", bearer(otherSession))).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select revoke_reason from tokens where id = ?", String.class, id(first))).isEqualTo("MANUAL");
    }

    @Test
    void malformedTamperedExpiredAndUnknownJwtAreRejected() throws Exception {
        String email = account();
        JsonNode pair = login(email);
        String[] parts = token(pair).split("\\.");
        String altered = parts[0] + "." + parts[1] + "." + (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        mvc.perform(get("/users/me").header("Authorization", "Bearer invalid")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + altered)).andExpect(status().isUnauthorized());
        String expired = jwt.generateToken(email, id(pair), Instant.now().minusSeconds(120), Instant.now().minusSeconds(1));
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + expired)).andExpect(status().isUnauthorized());
        String unknown = jwt.generateToken(email, UUID.randomUUID().toString(), Instant.now(), Instant.now().plusSeconds(60));
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + unknown)).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAccessInDatabaseCanRefreshButExpiredRefreshCannot() throws Exception {
        JsonNode pair = login(account());
        jdbc.update("update tokens set access_expires_at = CURRENT_TIMESTAMP - INTERVAL '1' SECOND where id = ?", id(pair));
        mvc.perform(get("/users/me").header("Authorization", bearer(pair))).andExpect(status().isUnauthorized());
        JsonNode second = read(mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(pair))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        jdbc.update("update tokens set refresh_expires_at = CURRENT_TIMESTAMP - INTERVAL '1' SECOND where id = ?", id(second));
        mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(second))).andExpect(status().isUnauthorized());
    }

    @Test
    void ajaxViewsRenderWithoutAuthentication() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(view().name("login"));
        mvc.perform(get("/user/profile")).andExpect(status().isOk()).andExpect(view().name("profile"));
        mvc.perform(get("/js/mainjs.js")).andExpect(status().isOk());
        mvc.perform(get("/css/style.css")).andExpect(status().isOk());
    }

    @Test
    void concurrentRefreshAllowsExactlyOneRotation() throws Exception {
        JsonNode pair = login(account());
        String json = refreshBody(pair);
        var barrier = new java.util.concurrent.CountDownLatch(1);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Integer> send = () -> {
                barrier.await();
                return mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(json)).andReturn().getResponse().getStatus();
            };
            var first = pool.submit(send);
            var second = pool.submit(send);
            barrier.countDown();
            assertThat(java.util.List.of(first.get(15, java.util.concurrent.TimeUnit.SECONDS),
                    second.get(15, java.util.concurrent.TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 401);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void wrongPasswordAndDuplicateEmailReturnCorrectErrors() throws Exception {
        String email = account();
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", "WrongPassword"))))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", password, "fullName", "Duplicate"))))
                .andExpect(status().isConflict());
        mvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
    }
}
