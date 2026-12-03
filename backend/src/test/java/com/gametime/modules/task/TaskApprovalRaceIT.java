package com.gametime.modules.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gametime.modules.game.repository.BalanceTransactionRepository;
import com.gametime.modules.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * As duas corridas que podem corromper saldo (ADR-008).
 *
 * <p>Elas têm a mesma aparência e causas diferentes, e é por isso que estão as duas aqui:</p>
 *
 * <ul>
 *   <li><b>A mesma aprovação, várias vezes.</b> O pai clica duas vezes. Se as duas
 *       requisições creditarem, o filho ganha o dobro por um trabalho só.</li>
 *   <li><b>Aprovações diferentes, ao mesmo tempo.</b> Duas tarefas do mesmo filho. Se cada
 *       requisição carregar o saldo, somar em memória e gravar, uma sobrescreve a outra —
 *       e aí o ledger e o saldo discordam, que é o pior estrago possível neste sistema.</li>
 * </ul>
 *
 * <p>Como no {@code TaskClaimRaceIT}, são requisições HTTP de verdade contra um servidor
 * real, soltas no mesmo instante. Um teste de concorrência só vale se tiver sido visto
 * falhar sem a proteção.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
                "gametime.jwt.expiration-minutes=120"
        })
@Testcontainers
@DisplayName("Approval races")
class TaskApprovalRaceIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BalanceTransactionRepository transactionRepository;

    @Test
    @DisplayName("five simultaneous approvals of the same task credit the child exactly once")
    void sameTaskApprovedFiveTimesCreditsOnce() throws Exception {
        String parent = registerParent("Família do Clique Duplo", "clique@example.com");
        String childId = createChild(parent, "Pedro", "pedro.clique");
        String child = loginAs("pedro.clique");

        String taskId = createIndividualTask(parent, "Ler um capítulo", 45, childId);
        complete(child, taskId);

        List<HttpStatus> statuses = fireTogether(5, () -> approve(parent, taskId));

        assertThat(statuses).filteredOn(HttpStatus.OK::equals).hasSize(1);
        assertThat(statuses).filteredOn(HttpStatus.CONFLICT::equals).hasSize(4);

        UUID childUuid = UUID.fromString(childId);
        assertThat(userRepository.findById(childUuid).orElseThrow().getBalanceMinutes())
                .isEqualTo(45);
        assertThat(transactionRepository.sumBalanceOf(childUuid)).isEqualTo(45);
    }

    @Test
    @DisplayName("four different tasks approved at once credit all four, losing no update")
    void differentTasksApprovedAtOnceCreditAll() throws Exception {
        String parent = registerParent("Família da Soma", "soma@example.com");
        String childId = createChild(parent, "Pedro", "pedro.soma");
        String child = loginAs("pedro.soma");

        int[] rewards = {10, 20, 30, 40};
        List<String> taskIds = new ArrayList<>();
        for (int i = 0; i < rewards.length; i++) {
            String taskId = createIndividualTask(parent, "Tarefa " + i, rewards[i], childId);
            complete(child, taskId);
            taskIds.add(taskId);
        }

        CountDownLatch startLine = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(taskIds.size());
        List<Future<HttpStatus>> results = new ArrayList<>();

        try {
            for (String taskId : taskIds) {
                results.add(pool.submit(() -> {
                    startLine.await();
                    return HttpStatus.valueOf(approve(parent, taskId).getStatusCode().value());
                }));
            }
            startLine.countDown();

            for (Future<HttpStatus> result : results) {
                assertThat(result.get(30, TimeUnit.SECONDS)).isEqualTo(HttpStatus.OK);
            }
        } finally {
            pool.shutdownNow();
        }

        UUID childUuid = UUID.fromString(childId);
        int stored = userRepository.findById(childUuid).orElseThrow().getBalanceMinutes();

        // 100, e não 40: se a última gravação vencesse, o saldo seria o da maior tarefa.
        assertThat(stored).isEqualTo(100);
        assertThat(transactionRepository.sumBalanceOf(childUuid)).isEqualTo(stored);
    }

    // ---------------------------------------------------------------- helpers

    private List<HttpStatus> fireTogether(int times, java.util.function.Supplier<ResponseEntity<String>> call)
            throws Exception {

        CountDownLatch startLine = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(times);
        List<Future<HttpStatus>> results = new ArrayList<>();

        try {
            for (int i = 0; i < times; i++) {
                results.add(pool.submit(() -> {
                    startLine.await();
                    return HttpStatus.valueOf(call.get().getStatusCode().value());
                }));
            }
            startLine.countDown();

            List<HttpStatus> statuses = new ArrayList<>();
            for (Future<HttpStatus> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    private ResponseEntity<String> approve(String parentToken, String taskId) {
        return rest.exchange(url("/tasks/" + taskId + "/approve"), HttpMethod.POST,
                new HttpEntity<>(authHeaders(parentToken)), String.class);
    }

    private void complete(String childToken, String taskId) {
        ResponseEntity<String> response = rest.exchange(
                url("/my-tasks/" + taskId + "/complete"), HttpMethod.POST,
                new HttpEntity<>(authHeaders(childToken)), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
    }

    private String registerParent(String familyName, String email) throws Exception {
        ResponseEntity<String> response = rest.exchange(url("/auth/register"), HttpMethod.POST,
                jsonEntity("""
                        {"familyName":"%s","name":"Responsável","email":"%s",
                         "password":"senha-forte-123"}
                        """.formatted(familyName, email), null), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(201);
        return token(response.getBody());
    }

    private String createChild(String parentToken, String name, String username) throws Exception {
        ResponseEntity<String> response = rest.exchange(url("/children"), HttpMethod.POST,
                jsonEntity("""
                        {"name":"%s","username":"%s","password":"senha-do-filho",
                         "birthDate":"2016-05-10"}
                        """.formatted(name, username), parentToken), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(201);
        return objectMapper.readTree(response.getBody()).get("id").asText();
    }

    private String createIndividualTask(String parentToken, String title, int reward, String childId)
            throws Exception {

        ResponseEntity<String> response = rest.exchange(url("/tasks"), HttpMethod.POST,
                jsonEntity("""
                        {"title":"%s","category":"READING","type":"INDIVIDUAL",
                         "rewardMinutes":%d,"assigneeId":"%s"}
                        """.formatted(title, reward, childId), parentToken), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(201);
        return objectMapper.readTree(response.getBody()).get("id").asText();
    }

    private String loginAs(String username) throws Exception {
        ResponseEntity<String> response = rest.exchange(url("/auth/login"), HttpMethod.POST,
                jsonEntity("""
                        {"identifier":"%s","password":"senha-do-filho"}
                        """.formatted(username), null), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        return token(response.getBody());
    }

    private HttpEntity<String> jsonEntity(String body, String bearerToken) {
        HttpHeaders headers = authHeaders(bearerToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private HttpHeaders authHeaders(String bearerToken) {
        HttpHeaders headers = new HttpHeaders();
        if (bearerToken != null) {
            headers.setBearerAuth(bearerToken);
        }
        return headers;
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private String token(String responseBody) throws Exception {
        return objectMapper.readTree(responseBody).get("accessToken").asText();
    }
}
