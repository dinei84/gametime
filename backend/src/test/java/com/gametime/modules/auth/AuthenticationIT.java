package com.gametime.modules.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gametime.modules.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fluxo de autenticação ponta a ponta contra um PostgreSQL 16 real: cadastro, login,
 * acesso a endpoint protegido e as recusas esperadas.
 */
@SpringBootTest(properties = {
        "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
        "gametime.jwt.expiration-minutes=120"
})
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("Authentication flow")
class AuthenticationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("registers a family account and returns a usable token")
    void registersAFamilyAccountAndReturnsAUsableToken() throws Exception {
        String body = register("Família Silva", "Dinei", "parent@example.com", "senha-forte-123")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(7200))
                .andExpect(jsonPath("$.role").value("PARENT"))
                .andExpect(jsonPath("$.familyId").isNotEmpty())
                // A resposta nunca pode carregar a senha nem o hash.
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(body).get("accessToken").asText();

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("parent@example.com"))
                .andExpect(jsonPath("$.role").value("PARENT"))
                .andExpect(jsonPath("$.balanceMinutes").value(0));
    }

    @Test
    @DisplayName("stores the password as a BCrypt hash, never in plain text")
    void storesThePasswordAsABcryptHash() throws Exception {
        register("Família Costa", "Ana", "bcrypt@example.com", "senha-forte-123")
                .andExpect(status().isCreated());

        var stored = userRepository.findByEmail("bcrypt@example.com").orElseThrow();

        assertThat(stored.getPasswordHash())
                .isNotEqualTo("senha-forte-123")
                .startsWith("$2")
                .hasSizeGreaterThanOrEqualTo(59);
    }

    @Test
    @DisplayName("logs in with the right password and rejects the wrong one")
    void logsInWithTheRightPasswordAndRejectsTheWrongOne() throws Exception {
        register("Família Lima", "Bruno", "login@example.com", "senha-forte-123")
                .andExpect(status().isCreated());

        login("login@example.com", "senha-forte-123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        login("login@example.com", "senha-errada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Usuário ou senha inválidos"));
    }

    @Test
    @DisplayName("gives the same answer for an unknown e-mail and a wrong password")
    void doesNotRevealWhetherTheEmailExists() throws Exception {
        String unknownEmail = responseMessage(
                login("nao-existe@example.com", "qualquer-senha")
                        .andExpect(status().isUnauthorized()));

        register("Família Dias", "Carla", "existe@example.com", "senha-forte-123");
        String wrongPassword = responseMessage(
                login("existe@example.com", "senha-errada")
                        .andExpect(status().isUnauthorized()));

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    @DisplayName("rejects a duplicated e-mail with 409")
    void rejectsADuplicatedEmail() throws Exception {
        register("Família Alves", "Davi", "duplicado@example.com", "senha-forte-123")
                .andExpect(status().isCreated());

        register("Outra Família", "Outro", "duplicado@example.com", "senha-forte-123")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("E-mail já cadastrado"));
    }

    @Test
    @DisplayName("rejects an invalid payload with per-field messages")
    void rejectsAnInvalidPayload() throws Exception {
        register("", "Eva", "nao-e-email", "123")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.familyName").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.email").value("E-mail inválido"))
                .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty());
    }

    @Test
    @DisplayName("protects /auth/me: no token, garbage token and tampered token all get 401")
    void protectsTheAuthenticatedEndpoint() throws Exception {
        mockMvc.perform(get("/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer nao-e-um-jwt"))
                .andExpect(status().isUnauthorized());

        String body = register("Família Rocha", "Fábio", "tamper@example.com", "senha-forte-123")
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(body).get("accessToken").asText();

        // Altera o último caractere: a assinatura deixa de conferir.
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("never leaks a stack trace in an error response")
    void neverLeaksAStackTrace() throws Exception {
        String body = responseBody(login("nao-existe@example.com", "qualquer-senha"));

        assertThat(body)
                .doesNotContain("Exception")
                .doesNotContain("org.springframework")
                .doesNotContain("com.gametime")
                .doesNotContain("at java.");
    }

    private org.springframework.test.web.servlet.ResultActions register(
            String familyName, String name, String email, String password) throws Exception {

        return mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"familyName":"%s","name":"%s","email":"%s","password":"%s"}
                        """.formatted(familyName, name, email, password)));
    }

    private org.springframework.test.web.servlet.ResultActions login(String identifier, String password)
            throws Exception {

        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"identifier":"%s","password":"%s"}
                        """.formatted(identifier, password)));
    }

    private String responseBody(org.springframework.test.web.servlet.ResultActions actions)
            throws Exception {
        return actions.andReturn().getResponse().getContentAsString();
    }

    private String responseMessage(org.springframework.test.web.servlet.ResultActions actions)
            throws Exception {
        JsonNode json = objectMapper.readTree(responseBody(actions));
        return json.get("message").asText();
    }
}
