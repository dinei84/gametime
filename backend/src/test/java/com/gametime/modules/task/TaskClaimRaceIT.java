package com.gametime.modules.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A corrida pela mesma tarefa pública (US05a, US07a).
 *
 * <p>Este teste existe porque a exclusividade de uma tarefa pública vive na Service, e não
 * numa constraint do banco (ADR-007). Quando a garantia é código, chamar o método duas vezes
 * em sequência não prova nada: as duas chamadas passariam igual mesmo com o travamento
 * removido. Por isso aqui são requisições HTTP de verdade, em threads diferentes, soltas no
 * mesmo instante contra um servidor real.</p>
 *
 * <p>Se alguém remover o {@code findForUpdate} da {@code ChildTaskService}, é este teste que
 * deve ficar vermelho.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256",
                "gametime.jwt.expiration-minutes=120"
        })
@Testcontainers
@DisplayName("Public task claim race")
class TaskClaimRaceIT {

    private static final int CHILDREN = 5;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("five children claiming at the same instant: one wins, four get 409, one row exists")
    void onlyOneChildWinsTheRace() throws Exception {
        String parent = registerParent();
        List<String> childTokens = new ArrayList<>();
        for (int i = 1; i <= CHILDREN; i++) {
            createChild("Filho " + i, "filho%d.race".formatted(i), parent);
            childTokens.add(loginAs("filho%d.race".formatted(i)));
        }

        String taskId = createPublicTask(parent);

        // Todas as threads ficam presas na mesma trava e são soltas de uma vez. Sem isso,
        // a primeira requisição terminaria antes de a última começar e não haveria corrida.
        CountDownLatch startLine = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(CHILDREN);
        List<Future<HttpStatus>> results = new ArrayList<>();

        try {
            for (String childToken : childTokens) {
                results.add(pool.submit(() -> {
                    startLine.await();
                    return HttpStatus.valueOf(claim(childToken, taskId).getStatusCode().value());
                }));
            }

            startLine.countDown();

            List<HttpStatus> statuses = new ArrayList<>();
            for (Future<HttpStatus> result : results) {
                statuses.add(result.get(30, TimeUnit.SECONDS));
            }

            assertThat(statuses).filteredOn(HttpStatus.OK::equals).hasSize(1);
            assertThat(statuses).filteredOn(HttpStatus.CONFLICT::equals).hasSize(CHILDREN - 1);
        } finally {
            pool.shutdownNow();
        }

        // A prova final não é o código HTTP, é o banco: a tarefa tem um dono só.
        JsonNode tasks = objectMapper.readTree(listTasks(parent).getBody());
        JsonNode assignee = tasks.get("content").get(0).get("assignee");

        assertThat(assignee.isNull()).isFalse();
        assertThat(assignee.get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(assignee.get("name").asText()).startsWith("Filho ");
    }

    // ---------------------------------------------------------------- helpers

    private ResponseEntity<String> claim(String childToken, String taskId) {
        return rest.exchange(url("/my-tasks/" + taskId + "/claim"), HttpMethod.POST,
                new HttpEntity<>(authHeaders(childToken)), String.class);
    }

    private ResponseEntity<String> listTasks(String parentToken) {
        return rest.exchange(url("/tasks"), HttpMethod.GET,
                new HttpEntity<>(authHeaders(parentToken)), String.class);
    }

    private String registerParent() throws Exception {
        ResponseEntity<String> response = rest.exchange(url("/auth/register"), HttpMethod.POST,
                jsonEntity("""
                        {"familyName":"Família da Corrida","name":"Responsável",
                         "email":"corrida@example.com","password":"senha-forte-123"}
                        """, null), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        return token(response.getBody());
    }

    private void createChild(String name, String username, String parentToken) {
        ResponseEntity<String> response = rest.exchange(url("/children"), HttpMethod.POST,
                jsonEntity("""
                        {"name":"%s","username":"%s","password":"senha-do-filho",
                         "birthDate":"2016-05-10"}
                        """.formatted(name, username), parentToken), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(201);
    }

    private String createPublicTask(String parentToken) throws Exception {
        ResponseEntity<String> response = rest.exchange(url("/tasks"), HttpMethod.POST,
                jsonEntity("""
                        {"title":"A tarefa disputada","category":"CHORES",
                         "type":"PUBLIC","rewardMinutes":30}
                        """, parentToken), String.class);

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
