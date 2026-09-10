-- =============================================================
-- GameTime — Script de Criação do Banco de Dados
-- Banco: PostgreSQL
-- Autor: GameTime Project
-- Descrição: Criação de tabelas, constraints e índices
-- =============================================================

-- Habilita extensão para geração de UUIDs
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Habilita operator classes B-tree dentro de índices GiST.
-- Necessária para a constraint chk_one_active_session em game_session,
-- que combina "user_id WITH =" (uuid) e "tsrange WITH &&" no mesmo índice GiST.
CREATE EXTENSION IF NOT EXISTS "btree_gist";

-- =============================================================
-- ENUMS
-- =============================================================

CREATE TYPE user_role AS ENUM ('PARENT', 'CHILD', 'GUARDIAN');

CREATE TYPE preferred_language AS ENUM ('PT_BR', 'EN');

CREATE TYPE task_category AS ENUM ('CHORES', 'READING', 'PHYSICAL', 'SCHOOL');

CREATE TYPE task_type AS ENUM ('PUBLIC', 'INDIVIDUAL', 'GROUP');

CREATE TYPE assignment_status AS ENUM (
    'AVAILABLE',
    'IN_PROGRESS',
    'PENDING_APPROVAL',
    'APPROVED',
    'REJECTED'
);

CREATE TYPE transaction_type AS ENUM (
    'TASK_REWARD',
    'BONUS',
    'PENALTY',
    'GAME_SESSION'
);

CREATE TYPE session_end_reason AS ENUM (
    'MANUAL',
    'BALANCE_EMPTY',
    'DAILY_LIMIT'
);

CREATE TYPE notification_type AS ENUM (
    'TASK_COMPLETED',
    'TASK_APPROVED',
    'TASK_REJECTED'
);

-- =============================================================
-- TABELA: family
-- Representa o núcleo familiar que agrupa todos os usuários
-- =============================================================

CREATE TABLE family (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100) NOT NULL,
    created_at  TIMESTAMP   NOT NULL DEFAULT NOW()
);

-- =============================================================
-- TABELA: users
-- Representa qualquer usuário: pai, filho ou responsável
-- Nota: "user" é palavra reservada no PostgreSQL, usamos "users"
-- =============================================================

CREATE TABLE users (
    id                  UUID                PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id           UUID                NOT NULL,
    name                VARCHAR(100)        NOT NULL,
    email               VARCHAR(150)        NOT NULL UNIQUE,
    password_hash       VARCHAR(255)        NOT NULL,
    role                user_role           NOT NULL,
    birth_date          DATE,
    balance_minutes     INTEGER             NOT NULL DEFAULT 0,
    preferred_language  preferred_language  NOT NULL DEFAULT 'PT_BR',
    created_at          TIMESTAMP           NOT NULL DEFAULT NOW(),
    is_active           BOOLEAN             NOT NULL DEFAULT TRUE,

    CONSTRAINT fk_user_family
        FOREIGN KEY (family_id) REFERENCES family(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_balance_non_negative
        CHECK (balance_minutes >= 0)
);

-- =============================================================
-- TABELA: task
-- Tarefas criadas pelo pai — pública, individual ou em grupo
-- =============================================================

CREATE TABLE task (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    family_id       UUID            NOT NULL,
    created_by      UUID            NOT NULL,
    title           VARCHAR(150)    NOT NULL,
    description     TEXT,
    category        task_category   NOT NULL,
    type            task_type       NOT NULL,
    reward_minutes  INTEGER         NOT NULL,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_task_family
        FOREIGN KEY (family_id) REFERENCES family(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_task_created_by
        FOREIGN KEY (created_by) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_reward_positive
        CHECK (reward_minutes > 0)
);

-- =============================================================
-- TABELA: task_assignment
-- Vínculo entre tarefa e filho com status individual
-- Relacionamento N:N com atributos entre Task e User
-- =============================================================

CREATE TABLE task_assignment (
    id                  UUID                PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id             UUID                NOT NULL,
    user_id             UUID                NOT NULL,
    reward_minutes      INTEGER             NOT NULL,
    status              assignment_status   NOT NULL DEFAULT 'AVAILABLE',
    completed_at        TIMESTAMP,
    reviewed_at         TIMESTAMP,
    reviewed_by         UUID,
    rejection_comment   TEXT,

    CONSTRAINT fk_assignment_task
        FOREIGN KEY (task_id) REFERENCES task(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_assignment_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_assignment_reviewed_by
        FOREIGN KEY (reviewed_by) REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_assignment_reward_positive
        CHECK (reward_minutes > 0),

    -- Impede que o mesmo filho tenha dois vínculos ativos com a mesma tarefa
    CONSTRAINT uq_task_user UNIQUE (task_id, user_id)
);

-- =============================================================
-- TABELA: balance_transaction
-- Registro imutável de toda movimentação de saldo (ledger)
-- Nunca atualizar ou deletar registros dessa tabela
-- =============================================================

CREATE TABLE balance_transaction (
    id              UUID                PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID                NOT NULL,
    type            transaction_type    NOT NULL,
    amount_minutes  INTEGER             NOT NULL,
    description     VARCHAR(255),
    reference_id    UUID,
    created_by      UUID                NOT NULL,
    created_at      TIMESTAMP           NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_transaction_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_transaction_created_by
        FOREIGN KEY (created_by) REFERENCES users(id)
        ON DELETE RESTRICT
    -- amount_minutes pode ser negativo (débito) — sem constraint de positivo aqui
);

-- =============================================================
-- TABELA: game_session
-- Cada sessão de jogo iniciada pelo filho com timer
-- =============================================================

CREATE TABLE game_session (
    id              UUID                PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID                NOT NULL,
    started_at      TIMESTAMP           NOT NULL DEFAULT NOW(),
    ended_at        TIMESTAMP,
    duration_minutes INTEGER,
    end_reason      session_end_reason,

    CONSTRAINT fk_session_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE RESTRICT,

    -- Apenas uma sessão ativa por filho por vez
    CONSTRAINT chk_one_active_session
        EXCLUDE USING gist (
            user_id WITH =,
            tsrange(started_at, ended_at) WITH &&
        )
);

-- =============================================================
-- TABELA: daily_limit
-- Limite diário de jogo por filho definido pelo pai
-- =============================================================

CREATE TABLE daily_limit (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL UNIQUE,
    limit_minutes   INTEGER     NOT NULL,
    updated_by      UUID        NOT NULL,
    updated_at      TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_limit_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_limit_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_limit_positive
        CHECK (limit_minutes > 0)
);

-- =============================================================
-- TABELA: notification
-- Notificações geradas pelo sistema para pai e filho
-- =============================================================

CREATE TABLE notification (
    id              UUID                PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID                NOT NULL,
    type            notification_type   NOT NULL,
    title           VARCHAR(150)        NOT NULL,
    body            TEXT                NOT NULL,
    reference_id    UUID,
    is_read         BOOLEAN             NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP           NOT NULL DEFAULT NOW(),

    CONSTRAINT fk_notification_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE
);

-- =============================================================
-- ÍNDICES
-- Criados nas colunas mais usadas em filtros e JOINs
-- =============================================================

-- users
CREATE INDEX idx_users_family_id     ON users(family_id);
CREATE INDEX idx_users_email         ON users(email);
CREATE INDEX idx_users_role          ON users(role);

-- task
CREATE INDEX idx_task_family_id      ON task(family_id);
CREATE INDEX idx_task_type           ON task(type);
CREATE INDEX idx_task_is_active      ON task(is_active);

-- task_assignment
CREATE INDEX idx_assignment_task_id  ON task_assignment(task_id);
CREATE INDEX idx_assignment_user_id  ON task_assignment(user_id);
CREATE INDEX idx_assignment_status   ON task_assignment(status);

-- balance_transaction
CREATE INDEX idx_transaction_user_id ON balance_transaction(user_id);
CREATE INDEX idx_transaction_type    ON balance_transaction(type);
CREATE INDEX idx_transaction_created ON balance_transaction(created_at DESC);

-- game_session
CREATE INDEX idx_session_user_id     ON game_session(user_id);
CREATE INDEX idx_session_started_at  ON game_session(started_at DESC);

-- notification
CREATE INDEX idx_notification_user_id   ON notification(user_id);
CREATE INDEX idx_notification_is_read   ON notification(is_read);

-- =============================================================
-- FIM DO SCRIPT
-- =============================================================
