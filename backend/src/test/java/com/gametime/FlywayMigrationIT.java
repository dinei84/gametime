package com.gametime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prova que o Flyway executa todas as migrations contra um PostgreSQL 16 real e limpo,
 * produzindo o schema descrito em docs/DATABASE.md.
 */
@SpringBootTest(properties = "gametime.jwt.secret=segredo-de-teste-com-mais-de-32-caracteres-para-hs256")
@Testcontainers
@DisplayName("Flyway migration on a clean PostgreSQL 16 database")
class FlywayMigrationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("creates every table declared in the data model")
    void createsEveryTableOfTheDataModel() throws Exception {
        List<String> tables = queryColumn(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = 'public' ORDER BY table_name");

        assertThat(tables).contains(
                "balance_transaction",
                "daily_limit",
                "family",
                "game_session",
                "notification",
                "task",
                "task_assignment",
                "users");
    }

    @Test
    @DisplayName("records every migration as successful in flyway_schema_history")
    void recordsEveryMigrationAsSuccessful() throws Exception {
        List<String> versions = queryColumn(
                "SELECT version FROM flyway_schema_history WHERE success = true ORDER BY installed_rank");

        assertThat(versions).containsExactly("1", "2");
    }

    @Test
    @DisplayName("V2 leaves users with the role-dependent login credentials (ADR-006)")
    void appliesTheCredentialColumnsFromV2() throws Exception {
        List<String> username = queryColumn(
                "SELECT is_nullable FROM information_schema.columns "
                        + "WHERE table_name = 'users' AND column_name = 'username'");
        List<String> email = queryColumn(
                "SELECT is_nullable FROM information_schema.columns "
                        + "WHERE table_name = 'users' AND column_name = 'email'");

        // Nenhuma das duas é obrigatória na coluna: qual delas é exigida depende do
        // papel, e isso é garantido pela constraint, não pelo NOT NULL.
        assertThat(username).containsExactly("YES");
        assertThat(email).containsExactly("YES");

        List<String> constraints = queryColumn(
                "SELECT conname FROM pg_constraint "
                        + "WHERE conrelid = 'users'::regclass ORDER BY conname");

        assertThat(constraints)
                .contains("chk_user_credential_by_role", "chk_username_format");
    }

    @Test
    @DisplayName("enables pgcrypto so gen_random_uuid() is available for UUID primary keys")
    void enablesPgcryptoForUuidPrimaryKeys() throws Exception {
        List<String> generated = queryColumn("SELECT gen_random_uuid()::text");

        assertThat(generated).hasSize(1);
        assertThat(generated.getFirst()).hasSize(36);
    }

    private List<String> queryColumn(String sql) throws Exception {
        List<String> values = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                values.add(resultSet.getString(1));
            }
        }
        return values;
    }
}
