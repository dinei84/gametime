-- =============================================================
-- GameTime — V2
-- Objetivo: permitir que o filho faça login com usuário, não e-mail.
-- Decisão registrada em docs/decisions/ADR-006.md
-- =============================================================

-- -------------------------------------------------------------
-- 1. Credencial do filho
-- -------------------------------------------------------------
-- Única globalmente, pela mesma razão que o e-mail do pai é: recebendo
-- apenas usuário e senha no login, o sistema não tem como descobrir a
-- família antes de identificar o usuário. Ver ADR-006.
ALTER TABLE users
    ADD COLUMN username VARCHAR(50) UNIQUE;

-- -------------------------------------------------------------
-- 2. E-mail passa a ser opcional
-- -------------------------------------------------------------
-- A constraint UNIQUE de email NÃO é recriada: em PostgreSQL, UNIQUE
-- admite múltiplos NULL, portanto a unicidade global do e-mail continua
-- valendo para todo usuário que tiver um.
ALTER TABLE users
    ALTER COLUMN email DROP NOT NULL;

-- -------------------------------------------------------------
-- 3. Formato do username garantido pelo banco
-- -------------------------------------------------------------
-- Minúsculas, sem espaços, mínimo de 3 caracteres. Sem esta constraint,
-- "Pedro" e "pedro" seriam dois usuários distintos e o UNIQUE do item 1
-- não protegeria nada.
ALTER TABLE users
    ADD CONSTRAINT chk_username_format
    CHECK (username IS NULL OR username ~ '^[a-z0-9._-]{3,50}$');

-- -------------------------------------------------------------
-- 4. Cada papel tem a credencial que lhe cabe
-- -------------------------------------------------------------
-- A regra vive no banco, não apenas na camada de Service: script de
-- carga, correção manual ou endpoint futuro não conseguem gravar um
-- usuário sem credencial de login.
--   CHILD              -> exige username; e-mail é opcional
--   PARENT / GUARDIAN  -> exige e-mail; username é proibido
ALTER TABLE users
    ADD CONSTRAINT chk_user_credential_by_role
    CHECK (
        (role = 'CHILD'  AND username IS NOT NULL)
        OR
        (role <> 'CHILD' AND email IS NOT NULL AND username IS NULL)
    );

-- -------------------------------------------------------------
-- 5. Comentários de documentação no próprio esquema
-- -------------------------------------------------------------
COMMENT ON COLUMN users.username IS
    'Credencial de login do filho (CHILD). Única globalmente. Sempre em minúsculas. NULL para PARENT e GUARDIAN.';

COMMENT ON COLUMN users.email IS
    'Credencial de login de PARENT e GUARDIAN. Única globalmente quando presente. Opcional para CHILD.';
