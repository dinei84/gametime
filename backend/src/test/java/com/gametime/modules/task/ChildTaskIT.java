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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O filho vendo, pegando e concluindo tarefas, ponta a ponta (US06, US07, US07a).
 *
 * <p>A corrida entre dois filhos pela mesma tarefa pública não está aqui: ela exige
 * requisições realmente simultâneas e vive no {@code TaskClaimRaceIT}.</p>
 */
@SpringBootTest(properties = {
        "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
        "gametime.jwt.expiration-minutes=120"
})
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("Child task flow")
class ChildTaskIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("a child sees the family's unclaimed public tasks and their own individual one (US06)")
    void childSeesWhatTheyCanDo() throws Exception {
        String parent = registerParent("Família Silva", "silva.ct@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.ct");
        createChild(parent, "Joana", "joana.ct");

        createPublicTask(parent, "Lavar a louça", 30);
        createIndividualTask(parent, "Ler um capítulo", 45, pedroId);

        String pedro = loginAs("pedro.ct");

        listMyTasks(pedro)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                // A individual dele já vem com status, porque o vínculo nasceu com a tarefa.
                .andExpect(jsonPath("$.content[?(@.title=='Ler um capítulo')].status")
                        .value("AVAILABLE"))
                .andExpect(jsonPath("$.content[?(@.title=='Lavar a louça')]").exists());
    }

    @Test
    @DisplayName("a child never sees a sibling's individual task (US06)")
    void childNeverSeesASiblingsIndividualTask() throws Exception {
        String parent = registerParent("Família Costa", "costa.ct@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.costa.ct");
        createChild(parent, "Joana", "joana.costa.ct");

        createIndividualTask(parent, "Tarefa do Pedro", 20, pedroId);

        listMyTasks(loginAs("joana.costa.ct"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    @DisplayName("a child never sees another family's tasks")
    void childNeverSeesAnotherFamilysTasks() throws Exception {
        String neighbour = registerParent("Família Vizinha", "vizinha.ct@example.com");
        createPublicTask(neighbour, "Tarefa da vizinha", 30);

        String parent = registerParent("Família Lima", "lima.ct@example.com");
        createChild(parent, "Bia", "bia.ct");

        listMyTasks(loginAs("bia.ct"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    @DisplayName("claiming a public task takes it off the other children's list (US05a, US07a)")
    void claimingHidesTheTaskFromSiblings() throws Exception {
        String parent = registerParent("Família Alves", "alves.ct@example.com");
        createChild(parent, "Pedro", "pedro.alves.ct");
        createChild(parent, "Joana", "joana.alves.ct");

        String taskId = createPublicTask(parent, "Lavar a louça", 30);

        String pedro = loginAs("pedro.alves.ct");
        String joana = loginAs("joana.alves.ct");

        // Antes de alguém pegar, a pública aparece para os dois e sem status: não há vínculo.
        listMyTasks(joana)
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].status").doesNotExist());

        claim(pedro, taskId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // É este o critério que faltava para fechar a US05a.
        listMyTasks(joana).andExpect(jsonPath("$.content.length()").value(0));
        listMyTasks(pedro)
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("the parent sees who took the task")
    void theParentSeesWhoTookIt() throws Exception {
        String parent = registerParent("Família Dias", "dias.ct@example.com");
        createChild(parent, "Pedro", "pedro.dias.ct");
        String taskId = createPublicTask(parent, "Lavar a louça", 30);

        claim(loginAs("pedro.dias.ct"), taskId).andExpect(status().isOk());

        mockMvc.perform(get("/tasks").header("Authorization", "Bearer " + parent))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].assignee.name").value("Pedro"))
                .andExpect(jsonPath("$.content[0].assignee.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("a second child claiming an already taken task gets 409")
    void secondClaimGets409() throws Exception {
        String parent = registerParent("Família Rocha", "rocha.ct@example.com");
        createChild(parent, "Pedro", "pedro.rocha.ct");
        createChild(parent, "Joana", "joana.rocha.ct");
        String taskId = createPublicTask(parent, "Lavar a louça", 30);

        claim(loginAs("pedro.rocha.ct"), taskId).andExpect(status().isOk());

        claim(loginAs("joana.rocha.ct"), taskId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Outro filho pegou esta tarefa primeiro"));
    }

    @Test
    @DisplayName("claiming an individual task is refused — it already has an owner")
    void claimingAnIndividualTaskIsRefused() throws Exception {
        String parent = registerParent("Família Nunes", "nunes.ct@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.nunes.ct");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, pedroId);

        claim(loginAs("pedro.nunes.ct"), taskId)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Só tarefa pública precisa ser pega; a sua já é sua"));
    }

    @Test
    @DisplayName("claiming another family's task answers 'not found'")
    void claimingAnotherFamilysTaskIsNotFound() throws Exception {
        String neighbour = registerParent("Família Pinto", "pinto.ct@example.com");
        String foreignTask = createPublicTask(neighbour, "Tarefa alheia", 30);

        String parent = registerParent("Família Prado", "prado.ct@example.com");
        createChild(parent, "Ivo", "ivo.ct");

        claim(loginAs("ivo.ct"), foreignTask)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tarefa não encontrada"));
    }

    @Test
    @DisplayName("completing an individual task sends it to approval (US07)")
    void completingSendsToApproval() throws Exception {
        String parent = registerParent("Família Melo", "melo.ct@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.melo.ct");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, pedroId);

        complete(loginAs("pedro.melo.ct"), taskId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        // Sai da lista do filho: não é mais algo que ele possa fazer.
        listMyTasks(loginAs("pedro.melo.ct"))
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/tasks").header("Authorization", "Bearer " + parent))
                .andExpect(jsonPath("$.content[0].assignee.status").value("PENDING_APPROVAL"));
    }

    @Test
    @DisplayName("completing the same task twice is refused (US07)")
    void completingTwiceIsRefused() throws Exception {
        String parent = registerParent("Família Sousa", "sousa.ct@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.sousa.ct");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, pedroId);
        String pedro = loginAs("pedro.sousa.ct");

        complete(pedro, taskId).andExpect(status().isOk());

        complete(pedro, taskId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Esta tarefa já foi enviada para aprovação"));
    }

    @Test
    @DisplayName("a public task must be claimed before it can be completed")
    void publicTaskMustBeClaimedFirst() throws Exception {
        String parent = registerParent("Família Tavares", "tavares.ct@example.com");
        createChild(parent, "Pedro", "pedro.tavares.ct");
        String taskId = createPublicTask(parent, "Lavar a louça", 30);

        complete(loginAs("pedro.tavares.ct"), taskId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Pegue a tarefa antes de concluí-la"));
    }

    @Test
    @DisplayName("a child cannot complete a sibling's individual task")
    void cannotCompleteASiblingsTask() throws Exception {
        String parent = registerParent("Família Braga", "braga.ct@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.braga.ct");
        createChild(parent, "Joana", "joana.braga.ct");
        String taskId = createIndividualTask(parent, "Tarefa do Pedro", 20, pedroId);

        complete(loginAs("joana.braga.ct"), taskId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tarefa não encontrada"));
    }

    @Test
    @DisplayName("a parent cannot use the child endpoints, and a child needs a token")
    void rolesAreEnforced() throws Exception {
        String parent = registerParent("Família Gomes", "gomes.ct@example.com");
        String taskId = createPublicTask(parent, "Lavar a louça", 30);

        listMyTasks(parent).andExpect(status().isForbidden());
        claim(parent, taskId).andExpect(status().isForbidden());
        complete(parent, taskId).andExpect(status().isForbidden());

        mockMvc.perform(get("/my-tasks")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- helpers

    private String registerParent(String familyName, String email) throws Exception {
        return token(mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"familyName":"%s","name":"Responsável","email":"%s",
                                 "password":"senha-forte-123"}
                                """.formatted(familyName, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private String createChild(String parentToken, String name, String username) throws Exception {
        String body = mockMvc.perform(post("/children")
                        .header("Authorization", "Bearer " + parentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","username":"%s","password":"senha-do-filho",
                                 "birthDate":"2016-05-10"}
                                """.formatted(name, username)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    private String createPublicTask(String parentToken, String title, int reward) throws Exception {
        return taskId(mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + parentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","category":"CHORES","type":"PUBLIC","rewardMinutes":%d}
                                """.formatted(title, reward)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private String createIndividualTask(String parentToken, String title, int reward, String childId)
            throws Exception {

        return taskId(mockMvc.perform(post("/tasks")
                        .header("Authorization", "Bearer " + parentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","category":"READING","type":"INDIVIDUAL",
                                 "rewardMinutes":%d,"assigneeId":"%s"}
                                """.formatted(title, reward, childId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private ResultActions listMyTasks(String bearerToken) throws Exception {
        return mockMvc.perform(get("/my-tasks").header("Authorization", "Bearer " + bearerToken));
    }

    private ResultActions claim(String bearerToken, String taskId) throws Exception {
        return mockMvc.perform(post("/my-tasks/{id}/claim", taskId)
                .header("Authorization", "Bearer " + bearerToken));
    }

    private ResultActions complete(String bearerToken, String taskId) throws Exception {
        return mockMvc.perform(post("/my-tasks/{id}/complete", taskId)
                .header("Authorization", "Bearer " + bearerToken));
    }

    private String loginAs(String username) throws Exception {
        return token(mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"identifier":"%s","password":"senha-do-filho"}
                                """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private String token(String responseBody) throws Exception {
        return objectMapper.readTree(responseBody).get("accessToken").asText();
    }

    private String taskId(String responseBody) throws Exception {
        return objectMapper.readTree(responseBody).get("id").asText();
    }
}
