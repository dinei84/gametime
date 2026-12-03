package com.gametime.modules.task;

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
 * Criação e listagem de tarefas ponta a ponta contra um PostgreSQL 16 real
 * (US05a, US05b).
 *
 * <p>Como no {@code ChildManagementIT}, o isolamento entre famílias é verificado com duas
 * famílias de verdade, e não com uma afirmação na documentação.</p>
 */
@SpringBootTest(properties = {
        "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
        "gametime.jwt.expiration-minutes=120"
})
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("Task creation and listing")
class TaskCreationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("a parent creates a public task and it is born with no child attached (US05a)")
    void createsAPublicTask() throws Exception {
        String parentToken = registerParent("Família Silva", "Dinei", "silva.task@example.com");

        createTask(parentToken, """
                {"title":"Lavar a louça","description":"Depois do jantar",
                 "category":"CHORES","type":"PUBLIC","rewardMinutes":30}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.title").value("Lavar a louça"))
                .andExpect(jsonPath("$.category").value("CHORES"))
                .andExpect(jsonPath("$.type").value("PUBLIC"))
                .andExpect(jsonPath("$.rewardMinutes").value(30))
                .andExpect(jsonPath("$.active").value(true))
                // Disponível para todos é exatamente isto: ninguém vinculado (ADR-007).
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    @DisplayName("a parent creates an individual task already attached to the chosen child (US05b)")
    void createsAnIndividualTask() throws Exception {
        String parentToken = registerParent("Família Costa", "Ana", "costa.task@example.com");
        String childId = createChildAndReturnId(parentToken, "Pedro", "pedro.costa");

        createTask(parentToken, """
                {"title":"Ler um capítulo","category":"READING",
                 "type":"INDIVIDUAL","rewardMinutes":45,"assigneeId":"%s"}
                """.formatted(childId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("INDIVIDUAL"))
                .andExpect(jsonPath("$.assignee.id").value(childId))
                .andExpect(jsonPath("$.assignee.name").value("Pedro"))
                .andExpect(jsonPath("$.assignee.status").value("AVAILABLE"));
    }

    @Test
    @DisplayName("refuses to point a task at a child of another family (US05b)")
    void refusesAChildOfAnotherFamily() throws Exception {
        String otherParent = registerParent("Família Vizinha", "Rui", "vizinha@example.com");
        String otherChildId = createChildAndReturnId(otherParent, "Alheio", "alheio.vizinha");

        String parentToken = registerParent("Família Lima", "Bruno", "lima.task@example.com");

        // 404, e não 403: responder algo diferente transformaria o endpoint num
        // verificador de existência de usuários de outras famílias.
        createTask(parentToken, """
                {"title":"Tarefa intrusa","category":"CHORES",
                 "type":"INDIVIDUAL","rewardMinutes":10,"assigneeId":"%s"}
                """.formatted(otherChildId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Filho não encontrado nesta família"));
    }

    @Test
    @DisplayName("the listing of one family never shows another family's tasks")
    void listingIsScopedByFamily() throws Exception {
        String silva = registerParent("Família Silva 2", "Dinei", "silva2.task@example.com");
        String souza = registerParent("Família Souza", "Kelly", "souza.task@example.com");

        createTask(silva, """
                {"title":"Tarefa da Silva","category":"CHORES","type":"PUBLIC","rewardMinutes":10}
                """).andExpect(status().isCreated());

        createTask(souza, """
                {"title":"Tarefa da Souza","category":"SCHOOL","type":"PUBLIC","rewardMinutes":20}
                """).andExpect(status().isCreated());

        listTasks(silva)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Tarefa da Silva"));

        listTasks(souza)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Tarefa da Souza"));
    }

    @Test
    @DisplayName("ignores a forged familyId in the body and keeps the task in the token's family")
    void ignoresAForgedFamilyId() throws Exception {
        String intruder = registerParent("Família Intrusa", "Vic", "intrusa@example.com");
        String victim = registerParent("Família Vítima", "Zez", "vitima@example.com");

        String victimFamilyId = familyIdOf(victim);

        createTask(intruder, """
                {"title":"Tarefa plantada","category":"CHORES","type":"PUBLIC",
                 "rewardMinutes":10,"familyId":"%s","active":false}
                """.formatted(victimFamilyId))
                .andExpect(status().isCreated())
                // Campos desconhecidos no corpo não viram dados: a tarefa nasce na família
                // do token e ativa, independentemente do que foi enviado.
                .andExpect(jsonPath("$.active").value(true));

        listTasks(victim)
                .andExpect(jsonPath("$.content.length()").value(0));

        listTasks(intruder)
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Tarefa plantada"));
    }

    @Test
    @DisplayName("a child can neither create nor list tasks")
    void aChildCannotTouchTheParentEndpoints() throws Exception {
        String parentToken = registerParent("Família Alves", "Davi", "alves.task@example.com");
        createChildAndReturnId(parentToken, "Mia", "mia.alves");
        String childToken = token(login("mia.alves", "senha-do-filho")
                .andReturn().getResponse().getContentAsString());

        createTask(childToken, """
                {"title":"Tarefa do filho","category":"CHORES","type":"PUBLIC","rewardMinutes":10}
                """)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        listTasks(childToken)
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("requires a token")
    void requiresAToken() throws Exception {
        mockMvc.perform(get("/tasks")).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Sem token","category":"CHORES","type":"PUBLIC","rewardMinutes":10}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("rejects an invalid payload with per-field messages")
    void rejectsAnInvalidPayload() throws Exception {
        String parentToken = registerParent("Família Dias", "Carla", "dias.task@example.com");

        createTask(parentToken, """
                {"title":"","category":"CHORES","type":"PUBLIC","rewardMinutes":0}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").value("Título é obrigatório"))
                .andExpect(jsonPath("$.fieldErrors.rewardMinutes")
                        .value("Recompensa deve ser de pelo menos 1 minuto"));
    }

    @Test
    @DisplayName("refuses a public task that carries a child, instead of silently dropping it")
    void refusesAPublicTaskWithAChild() throws Exception {
        String parentToken = registerParent("Família Rocha", "Fábio", "rocha.task@example.com");
        String childId = createChildAndReturnId(parentToken, "Léo", "leo.rocha");

        createTask(parentToken, """
                {"title":"Confusa","category":"CHORES","type":"PUBLIC",
                 "rewardMinutes":10,"assigneeId":"%s"}
                """.formatted(childId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Tarefa pública é de todos os filhos e não aceita um filho específico"));
    }

    @Test
    @DisplayName("refuses an individual task with no child chosen")
    void refusesAnIndividualTaskWithoutChild() throws Exception {
        String parentToken = registerParent("Família Nunes", "Gil", "nunes.task@example.com");

        createTask(parentToken, """
                {"title":"Sem dono","category":"CHORES","type":"INDIVIDUAL","rewardMinutes":10}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tarefa individual exige escolher um filho"));
    }

    @Test
    @DisplayName("refuses a GROUP task while its rules have not been decided")
    void refusesAGroupTask() throws Exception {
        String parentToken = registerParent("Família Pinto", "Hugo", "pinto.task@example.com");

        createTask(parentToken, """
                {"title":"Em grupo","category":"CHORES","type":"GROUP","rewardMinutes":10}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Tarefa em grupo ainda não está disponível"));
    }

    @Test
    @DisplayName("pages the listing and never lets the client ask for an unbounded page")
    void pagesTheListing() throws Exception {
        String parentToken = registerParent("Família Prado", "Ivo", "prado.task@example.com");

        for (int i = 1; i <= 3; i++) {
            createTask(parentToken, """
                    {"title":"Tarefa %d","category":"CHORES","type":"PUBLIC","rewardMinutes":%d}
                    """.formatted(i, i))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/tasks?page=0&size=2")
                        .header("Authorization", "Bearer " + parentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.last").value(false))
                // A mais recente vem primeiro.
                .andExpect(jsonPath("$.content[0].title").value("Tarefa 3"));

        // Um cliente pedindo uma página gigante recebe o teto configurado, não a tabela.
        mockMvc.perform(get("/tasks?page=0&size=100000")
                        .header("Authorization", "Bearer " + parentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    @DisplayName("never leaks a stack trace when access is denied")
    void neverLeaksAStackTrace() throws Exception {
        String parentToken = registerParent("Família Tavares 2", "Lis", "tavares2.task@example.com");
        createChildAndReturnId(parentToken, "Noa", "noa.tavares");
        String childToken = token(login("noa.tavares", "senha-do-filho")
                .andReturn().getResponse().getContentAsString());

        String body = listTasks(childToken)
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
        return token(mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"familyName":"%s","name":"%s","email":"%s","password":"senha-forte-123"}
                                """.formatted(familyName, name, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private String familyIdOf(String bearerToken) throws Exception {
        String body = mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("familyId").asText();
    }

    private String createChildAndReturnId(String bearerToken, String name, String username)
            throws Exception {

        String body = mockMvc.perform(post("/children")
                        .header("Authorization", "Bearer " + bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","username":"%s","password":"senha-do-filho",
                                 "birthDate":"2016-05-10"}
                                """.formatted(name, username)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("id").asText();
    }

    private ResultActions createTask(String bearerToken, String json) throws Exception {
        return mockMvc.perform(post("/tasks")
                .header("Authorization", "Bearer " + bearerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions listTasks(String bearerToken) throws Exception {
        return mockMvc.perform(get("/tasks")
                .header("Authorization", "Bearer " + bearerToken));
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
