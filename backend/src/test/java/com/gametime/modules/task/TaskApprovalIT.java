package com.gametime.modules.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gametime.modules.game.entity.TransactionType;
import com.gametime.modules.game.repository.BalanceTransactionRepository;
import com.gametime.modules.user.repository.UserRepository;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Aprovação, rejeição e crédito de saldo ponta a ponta (US08, US10).
 *
 * <p>A asserção mais importante daqui não é um código HTTP: é a reconciliação. Somar o
 * ledger de um filho tem de dar exatamente o {@code balance_minutes} dele, porque é essa
 * igualdade que o ADR-004 promete e é dela que depende a auditoria do saldo.</p>
 */
@SpringBootTest(properties = {
        "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
        "gametime.jwt.expiration-minutes=120"
})
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("Task approval and balance credit")
class TaskApprovalIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BalanceTransactionRepository transactionRepository;

    @Test
    @DisplayName("approving credits the child's balance immediately (US08, US10)")
    void approvingCreditsTheBalance() throws Exception {
        String parent = registerParent("Família Silva", "silva.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);

        String child = loginAs("pedro.ap");
        complete(child, taskId).andExpect(status().isOk());

        approve(parent, taskId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.creditedMinutes").value(45))
                .andExpect(jsonPath("$.balanceMinutes").value(45))
                .andExpect(jsonPath("$.childName").value("Pedro"));

        // O filho vê o saldo novo na própria identidade — é o "reflete em tempo real
        // aprovações recentes" da US10.
        mockMvc.perform(get("/auth/me").header("Authorization", "Bearer " + child))
                .andExpect(jsonPath("$.balanceMinutes").value(45));
    }

    @Test
    @DisplayName("the ledger sums exactly to the stored balance (ADR-004)")
    void theLedgerReconcilesWithTheBalance() throws Exception {
        String parent = registerParent("Família Costa", "costa.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.costa.ap");
        String child = loginAs("pedro.costa.ap");

        int[] rewards = {30, 45, 20};
        for (int i = 0; i < rewards.length; i++) {
            String taskId = createIndividualTask(parent, "Tarefa " + i, rewards[i], childId);
            complete(child, taskId).andExpect(status().isOk());
            approve(parent, taskId).andExpect(status().isOk());
        }

        UUID childUuid = UUID.fromString(childId);
        int stored = userRepository.findById(childUuid).orElseThrow().getBalanceMinutes();
        int recalculated = transactionRepository.sumBalanceOf(childUuid);

        assertThat(stored).isEqualTo(95);
        // Se estes dois números divergirem, a promessa de recuperação do ADR-004 é falsa.
        assertThat(recalculated).isEqualTo(stored);
    }

    @Test
    @DisplayName("each approval writes exactly one ledger row, of the right type")
    void eachApprovalWritesOneLedgerRow() throws Exception {
        String parent = registerParent("Família Lima", "lima.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.lima.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        String child = loginAs("pedro.lima.ap");

        complete(child, taskId).andExpect(status().isOk());
        approve(parent, taskId).andExpect(status().isOk());

        var rows = transactionRepository.findAll().stream()
                .filter(row -> row.getUser().getId().equals(UUID.fromString(childId)))
                .toList();

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getType()).isEqualTo(TransactionType.TASK_REWARD);
        assertThat(rows.get(0).getAmountMinutes()).isEqualTo(45);
        assertThat(rows.get(0).getDescription()).isEqualTo("Tarefa aprovada: Ler um capítulo");
        // A referência aponta para a conclusão, não para a tarefa.
        assertThat(rows.get(0).getReferenceId()).isNotEqualTo(UUID.fromString(taskId));
    }

    @Test
    @DisplayName("rejecting changes the status, credits nothing and writes no ledger row (US08)")
    void rejectingCreditsNothing() throws Exception {
        String parent = registerParent("Família Dias", "dias.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.dias.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        String child = loginAs("pedro.dias.ap");

        complete(child, taskId).andExpect(status().isOk());

        reject(parent, taskId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.creditedMinutes").value(0))
                .andExpect(jsonPath("$.balanceMinutes").value(0));

        UUID childUuid = UUID.fromString(childId);
        assertThat(userRepository.findById(childUuid).orElseThrow().getBalanceMinutes()).isZero();
        assertThat(transactionRepository.sumBalanceOf(childUuid)).isZero();
    }

    @Test
    @DisplayName("approving twice in sequence credits once and answers 409")
    void approvingTwiceCreditsOnce() throws Exception {
        String parent = registerParent("Família Alves", "alves.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.alves.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        String child = loginAs("pedro.alves.ap");

        complete(child, taskId).andExpect(status().isOk());
        approve(parent, taskId).andExpect(status().isOk());

        approve(parent, taskId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Esta tarefa não está aguardando aprovação"));

        assertThat(userRepository.findById(UUID.fromString(childId)).orElseThrow()
                .getBalanceMinutes()).isEqualTo(45);
    }

    @Test
    @DisplayName("a rejected task cannot then be approved")
    void aRejectedTaskCannotBeApproved() throws Exception {
        String parent = registerParent("Família Melo", "melo.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.melo.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        String child = loginAs("pedro.melo.ap");

        complete(child, taskId).andExpect(status().isOk());
        reject(parent, taskId).andExpect(status().isOk());

        approve(parent, taskId).andExpect(status().isConflict());

        assertThat(userRepository.findById(UUID.fromString(childId)).orElseThrow()
                .getBalanceMinutes()).isZero();
    }

    @Test
    @DisplayName("a task that was never completed cannot be approved")
    void aTaskNeverCompletedCannotBeApproved() throws Exception {
        String parent = registerParent("Família Nunes", "nunes.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.nunes.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);

        approve(parent, taskId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Esta tarefa não está aguardando aprovação"));

        assertThat(userRepository.findById(UUID.fromString(childId)).orElseThrow()
                .getBalanceMinutes()).isZero();
    }

    @Test
    @DisplayName("a parent of another family cannot approve, and sees 'not found'")
    void anotherFamilysParentCannotApprove() throws Exception {
        String parent = registerParent("Família Rocha", "rocha.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.rocha.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        complete(loginAs("pedro.rocha.ap"), taskId).andExpect(status().isOk());

        String intruder = registerParent("Família Intrusa", "intrusa.ap@example.com");

        approve(intruder, taskId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tarefa não encontrada"));

        assertThat(userRepository.findById(UUID.fromString(childId)).orElseThrow()
                .getBalanceMinutes()).isZero();
    }

    @Test
    @DisplayName("a child cannot approve their own task")
    void aChildCannotApproveTheirOwnTask() throws Exception {
        String parent = registerParent("Família Braga", "braga.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.braga.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        String child = loginAs("pedro.braga.ap");

        complete(child, taskId).andExpect(status().isOk());

        approve(child, taskId).andExpect(status().isForbidden());
        reject(child, taskId).andExpect(status().isForbidden());

        assertThat(userRepository.findById(UUID.fromString(childId)).orElseThrow()
                .getBalanceMinutes()).isZero();
    }

    @Test
    @DisplayName("approving a public task credits the child who claimed it")
    void approvingAPublicTaskCreditsTheClaimer() throws Exception {
        String parent = registerParent("Família Prado", "prado.ap@example.com");
        String pedroId = createChild(parent, "Pedro", "pedro.prado.ap");
        String joanaId = createChild(parent, "Joana", "joana.prado.ap");
        String taskId = createPublicTask(parent, "Lavar a louça", 30);

        String joana = loginAs("joana.prado.ap");
        claim(joana, taskId).andExpect(status().isOk());
        complete(joana, taskId).andExpect(status().isOk());

        approve(parent, taskId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.childName").value("Joana"))
                .andExpect(jsonPath("$.balanceMinutes").value(30));

        assertThat(userRepository.findById(UUID.fromString(pedroId)).orElseThrow()
                .getBalanceMinutes()).isZero();
        assertThat(userRepository.findById(UUID.fromString(joanaId)).orElseThrow()
                .getBalanceMinutes()).isEqualTo(30);
    }

    @Test
    @DisplayName("an approved task leaves the child's list and shows as approved to the parent")
    void anApprovedTaskLeavesTheChildList() throws Exception {
        String parent = registerParent("Família Sousa", "sousa.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.sousa.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        String child = loginAs("pedro.sousa.ap");

        complete(child, taskId).andExpect(status().isOk());
        approve(parent, taskId).andExpect(status().isOk());

        mockMvc.perform(get("/my-tasks").header("Authorization", "Bearer " + child))
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get("/tasks").header("Authorization", "Bearer " + parent))
                .andExpect(jsonPath("$.content[0].assignee.status").value("APPROVED"));
    }

    @Test
    @DisplayName("never leaks a stack trace when a review is refused")
    void neverLeaksAStackTrace() throws Exception {
        String parent = registerParent("Família Tavares", "tavares.ap@example.com");
        String childId = createChild(parent, "Pedro", "pedro.tavares.ap");
        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);

        String body = approve(parent, taskId)
                .andExpect(status().isConflict())
                .andReturn().getResponse().getContentAsString();

        assertThat(body)
                .doesNotContain("Exception")
                .doesNotContain("org.springframework")
                .doesNotContain("com.gametime")
                .doesNotContain("at java.");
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

    private ResultActions claim(String childToken, String taskId) throws Exception {
        return mockMvc.perform(post("/my-tasks/{id}/claim", taskId)
                .header("Authorization", "Bearer " + childToken));
    }

    private ResultActions complete(String childToken, String taskId) throws Exception {
        return mockMvc.perform(post("/my-tasks/{id}/complete", taskId)
                .header("Authorization", "Bearer " + childToken));
    }

    private ResultActions approve(String bearerToken, String taskId) throws Exception {
        return mockMvc.perform(post("/tasks/{id}/approve", taskId)
                .header("Authorization", "Bearer " + bearerToken));
    }

    private ResultActions reject(String bearerToken, String taskId) throws Exception {
        return mockMvc.perform(post("/tasks/{id}/reject", taskId)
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
