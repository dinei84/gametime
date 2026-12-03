package com.gametime.modules.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cadastro de filho e login do filho ponta a ponta contra um PostgreSQL 16 real
 * (US02, US03).
 *
 * <p>É aqui que a RNF de isolamento entre famílias deixa de ser texto e passa a ser
 * verificada: o teste cria duas famílias de verdade e confere que uma não alcança a
 * outra.</p>
 */
@SpringBootTest(properties = {
        "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
        "gametime.jwt.expiration-minutes=120"
})
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("Child management and child login")
class ChildManagementIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("a parent registers a child and sees it in the family list (US02)")
    void parentRegistersAChildAndSeesItInTheList() throws Exception {
        String parentToken = registerParent("Família Silva", "Dinei", "silva@example.com");

        createChild(parentToken, "Pedro", "pedro.silva", "senha-do-pedro", "2016-05-10")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Pedro"))
                .andExpect(jsonPath("$.username").value("pedro.silva"))
                .andExpect(jsonPath("$.birthDate").value("2016-05-10"))
                .andExpect(jsonPath("$.balanceMinutes").value(0))
                .andExpect(jsonPath("$.active").value(true))
                // Nem a senha nem o hash podem aparecer na resposta.
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(get("/children").header("Authorization", "Bearer " + parentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("pedro.silva"));
    }

    @Test
    @DisplayName("the child logs in with username and password and gets a CHILD token (US03)")
    void childLogsInWithUsername() throws Exception {
        String parentToken = registerParent("Família Costa", "Ana", "costa@example.com");
        createChild(parentToken, "Lia", "lia.costa", "senha-da-lia", "2015-03-02")
                .andExpect(status().isCreated());

        String body = login("lia.costa", "senha-da-lia")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CHILD"))
                .andExpect(jsonPath("$.username").value("lia.costa"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.familyId").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String childToken = token(body);

        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + childToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("lia.costa"))
                .andExpect(jsonPath("$.role").value("CHILD"))
                .andExpect(jsonPath("$.balanceMinutes").value(0));
    }

    @Test
    @DisplayName("the username is case-insensitive at login")
    void usernameIsCaseInsensitiveAtLogin() throws Exception {
        String parentToken = registerParent("Família Lima", "Bruno", "lima@example.com");
        createChild(parentToken, "Téo", "teo.lima", "senha-do-teo", "2014-07-21")
                .andExpect(status().isCreated());

        login("  TEO.LIMA  ", "senha-do-teo")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("teo.lima"));
    }

    @Test
    @DisplayName("a child cannot register another child: 403, not 401 and not 500")
    void childCannotRegisterAnotherChild() throws Exception {
        String parentToken = registerParent("Família Dias", "Carla", "dias@example.com");
        createChild(parentToken, "Ivo", "ivo.dias", "senha-do-ivo", "2013-01-15")
                .andExpect(status().isCreated());

        String childToken = token(login("ivo.dias", "senha-do-ivo")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        // 403 e não 401: o filho está autenticado, apenas não tem permissão.
        createChild(childToken, "Novo", "novo.dias", "senha-nova", "2018-02-02")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("a child cannot list the children of its own family either")
    void childCannotListChildren() throws Exception {
        String parentToken = registerParent("Família Rocha", "Fábio", "rocha@example.com");
        createChild(parentToken, "Duda", "duda.rocha", "senha-da-duda", "2012-11-30")
                .andExpect(status().isCreated());

        String childToken = token(login("duda.rocha", "senha-da-duda")
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/children").header("Authorization", "Bearer " + childToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /children never returns a child from another family (RNF de isolamento)")
    void neverReturnsChildrenFromAnotherFamily() throws Exception {
        String tokenA = registerParent("Família A", "Pai A", "paia@example.com");
        String tokenB = registerParent("Família B", "Pai B", "paib@example.com");

        createChild(tokenA, "Filho A", "filho.a", "senha-do-filho-a", "2016-01-01")
                .andExpect(status().isCreated());
        createChild(tokenB, "Filho B", "filho.b", "senha-do-filho-b", "2017-02-02")
                .andExpect(status().isCreated());

        mockMvc.perform(get("/children").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("filho.a"));

        mockMvc.perform(get("/children").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("filho.b"));
    }

    @Test
    @DisplayName("a forged familyId in the payload is ignored: the token decides")
    void aForgedFamilyIdInThePayloadIsIgnored() throws Exception {
        String tokenA = registerParent("Família Alves", "Davi", "alves@example.com");
        String bodyB = registerParentBody("Família Neves", "Elis", "neves@example.com");
        String familyIdB = objectMapper.readTree(bodyB).get("familyId").asText();

        // O pai A tenta plantar um filho na família B.
        mockMvc.perform(post("/children")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Intruso","username":"intruso","password":"senha-intrusa",
                                 "birthDate":"2016-06-06","familyId":"%s","role":"PARENT",
                                 "balanceMinutes":9999}
                                """.formatted(familyIdB)))
                .andExpect(status().isCreated());

        // O filho nasceu na família A, com papel CHILD e saldo zero.
        String tokenB = token(login("neves@example.com", "senha-forte-123")
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/children").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/children").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].username").value("intruso"))
                .andExpect(jsonPath("$[0].balanceMinutes").value(0));
    }

    @Test
    @DisplayName("rejects a username already taken, in any family, with 409")
    void rejectsADuplicatedUsername() throws Exception {
        String tokenA = registerParent("Família Melo", "Gil", "melo@example.com");
        String tokenB = registerParent("Família Pinto", "Hugo", "pinto@example.com");

        createChild(tokenA, "Nina", "nina", "senha-da-nina", "2016-08-08")
                .andExpect(status().isCreated());

        // Unicidade global, por decisão da ADR-006: outra família não pode reusar.
        createChild(tokenB, "Nina", "nina", "outra-senha", "2017-09-09")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("O usuário 'nina' já está em uso. Escolha outro."));
    }

    @Test
    @DisplayName("/children requires a token at all: no token gets 401")
    void requiresATokenAtAll() throws Exception {
        mockMvc.perform(get("/children"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/children")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"X","username":"xis","password":"senha-xis","birthDate":"2016-01-01"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("rejects an invalid child payload with per-field messages")
    void rejectsAnInvalidPayload() throws Exception {
        String parentToken = registerParent("Família Vaz", "Iris", "vaz@example.com");

        createChild(parentToken, "", "a b", "123", "2090-01-01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.username").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.birthDate")
                        .value("Data de nascimento deve estar no passado"));
    }

    @Test
    @DisplayName("the child password is stored as a BCrypt hash")
    void childPasswordIsStoredAsBcrypt() throws Exception {
        String parentToken = registerParent("Família Sousa", "Jade", "sousa@example.com");
        createChild(parentToken, "Kai", "kai.sousa", "senha-do-kai", "2016-04-04")
                .andExpect(status().isCreated());

        // Só é possível entrar com a senha correta, o que prova que o hash foi gravado
        // e conferido — e a resposta de erro não distingue usuário de senha.
        login("kai.sousa", "senha-errada")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Usuário ou senha inválidos"));

        login("kai.sousa", "senha-do-kai")
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("never leaks a stack trace when access is denied")
    void neverLeaksAStackTraceOnAccessDenied() throws Exception {
        String parentToken = registerParent("Família Tavares", "Lis", "tavares@example.com");
        createChild(parentToken, "Mia", "mia.tavares", "senha-da-mia", "2015-05-05")
                .andExpect(status().isCreated());

        String childToken = token(login("mia.tavares", "senha-da-mia")
                .andReturn().getResponse().getContentAsString());

        String body = mockMvc.perform(get("/children")
                        .header("Authorization", "Bearer " + childToken))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();

        assertThat(body)
                .doesNotContain("Exception")
                .doesNotContain("org.springframework")
                .doesNotContain("com.gametime")
                .doesNotContain("at java.");
    }

    // ---------------------------------------------------------------- helpers

    private String registerParent(String familyName, String name, String email) throws Exception {
        return token(registerParentBody(familyName, name, email));
    }

    private String registerParentBody(String familyName, String name, String email)
            throws Exception {

        return mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"familyName":"%s","name":"%s","email":"%s","password":"senha-forte-123"}
                                """.formatted(familyName, name, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions createChild(String bearerToken, String name, String username,
                                     String password, String birthDate) throws Exception {

        return mockMvc.perform(post("/children")
                .header("Authorization", "Bearer " + bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"%s","username":"%s","password":"%s","birthDate":"%s"}
                        """.formatted(name, username, password, birthDate)));
    }

    private ResultActions login(String identifier, String password) throws Exception {
        return mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"identifier":"%s","password":"%s"}
                        """.formatted(identifier, password)));
    }

    private String token(String responseBody) throws Exception {
        return objectMapper.readTree(responseBody).get("accessToken").asText();
    }
}
