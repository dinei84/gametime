# Modelagem do Banco de Dados — GameTime

---

## Banco de Dados

**PostgreSQL 16** — relacional, robusto e gratuito.
> Para a justificativa desta decisão, consulte [decisions/ADR-002.md](decisions/ADR-002.md).

Migrations versionadas com **Flyway** — cada alteração no schema é um arquivo `V{n}__descricao.sql` commitado no repositório.

## Extensões Necessárias

O schema depende de duas extensões do PostgreSQL, habilitadas no topo do `V1__create_tables.sql`:

| Extensão | Por quê |
|---|---|
| `pgcrypto` | Fornece `gen_random_uuid()`, usada como default de toda chave primária (ver [ADR-003](decisions/ADR-003.md)) |
| `btree_gist` | Permite operator classes B-tree dentro de índices GiST. Sem ela, a constraint `chk_one_active_session` de `game_session` não pode combinar `user_id WITH =` (uuid) e `tsrange WITH &&` no mesmo índice (ver [ADR-005](decisions/ADR-005.md)) |

---

---

## Entidades e Atributos

### family
Representa o núcleo familiar que agrupa todos os usuários.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| name | VARCHAR(100) | NOT NULL | Ex: "Família Silva" |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Data de criação |

---

### users
Representa qualquer usuário do sistema.

> ⚠️ Nome `users` (não `user`) — palavra reservada no PostgreSQL.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| family_id | UUID | FK → family, NOT NULL | Família à qual pertence |
| name | VARCHAR(100) | NOT NULL | Nome do usuário |
| email | VARCHAR(150) | UNIQUE | Login de `PARENT` e `GUARDIAN`. Opcional para `CHILD` (ver [ADR-006](decisions/ADR-006.md)) |
| username | VARCHAR(50) | UNIQUE | Login de `CHILD`. Sempre minúsculas. `NULL` para `PARENT` e `GUARDIAN` |
| password_hash | VARCHAR(255) | NOT NULL | Senha com BCrypt |
| role | ENUM | NOT NULL | `PARENT`, `CHILD`, `GUARDIAN` |
| birth_date | DATE | — | Data de nascimento |
| balance_minutes | INTEGER | NOT NULL, DEFAULT 0, ≥ 0 | Saldo atual em minutos |
| preferred_language | ENUM | NOT NULL, DEFAULT PT_BR | `PT_BR`, `EN` |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Data de criação |
| is_active | BOOLEAN | NOT NULL, DEFAULT TRUE | Soft delete |

> 🔐 A credencial de login depende do papel e é garantida pela constraint `chk_user_credential_by_role`: `CHILD` exige `username`, `PARENT` e `GUARDIAN` exigem `email` e não podem ter `username`. O formato do `username` (minúsculas, sem espaços, 3 a 50 caracteres) é garantido por `chk_username_format`. Adicionado pela migration `V2` — ver [ADR-006](decisions/ADR-006.md).

> 💡 `balance_minutes` em `users` serve para leitura rápida. Toda movimentação é registrada em `balance_transaction` (padrão Ledger). Ver [ADR-004.md](decisions/ADR-004.md).

---

### task
Tarefas criadas pelo pai/responsável.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| family_id | UUID | FK → family, NOT NULL | Família da tarefa |
| created_by | UUID | FK → users, NOT NULL | Pai que criou |
| title | VARCHAR(150) | NOT NULL | Nome da tarefa |
| description | TEXT | — | Descrição opcional |
| category | ENUM | NOT NULL | `CHORES`, `READING`, `PHYSICAL`, `SCHOOL` |
| type | ENUM | NOT NULL | `PUBLIC`, `INDIVIDUAL`, `GROUP` |
| reward_minutes | INTEGER | NOT NULL, > 0 | Valor base em minutos |
| is_active | BOOLEAN | NOT NULL, DEFAULT TRUE | Soft delete |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Data de criação |

---

### task_assignment
Vínculo entre tarefa e filho — N:N com atributos.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| task_id | UUID | FK → task, NOT NULL | Tarefa relacionada |
| user_id | UUID | FK → users, NOT NULL | Filho relacionado |
| reward_minutes | INTEGER | NOT NULL, > 0 | Recompensa individual (pode diferir do valor base no tipo GROUP) |
| status | ENUM | NOT NULL, DEFAULT AVAILABLE | `AVAILABLE`, `IN_PROGRESS`, `PENDING_APPROVAL`, `APPROVED`, `REJECTED` |
| completed_at | TIMESTAMP | — | Quando o filho marcou como feito |
| reviewed_at | TIMESTAMP | — | Quando o pai aprovou/rejeitou |
| reviewed_by | UUID | FK → users | Pai/responsável que revisou |
| rejection_comment | TEXT | — | Comentário opcional na rejeição |
| **UNIQUE** | (task_id, user_id) | | Impede vínculo duplicado |

---

### balance_transaction
Registro imutável de toda movimentação de saldo.

> ⚠️ Esta tabela **nunca deve ser atualizada ou deletada**. É um ledger de auditoria.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| user_id | UUID | FK → users, NOT NULL | Filho dono do saldo |
| type | ENUM | NOT NULL | `TASK_REWARD`, `BONUS`, `PENALTY`, `GAME_SESSION` |
| amount_minutes | INTEGER | NOT NULL | Positivo = crédito, Negativo = débito |
| description | VARCHAR(255) | — | Motivo do ajuste manual |
| reference_id | UUID | — | ID da tarefa ou sessão relacionada |
| created_by | UUID | FK → users, NOT NULL | Quem gerou a transação |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Data da transação |

---

### game_session
Cada sessão de jogo iniciada pelo filho.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| user_id | UUID | FK → users, NOT NULL | Filho que jogou |
| started_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Início da sessão |
| ended_at | TIMESTAMP | — | Fim da sessão (NULL = sessão ativa) |
| duration_minutes | INTEGER | — | Calculado ao encerrar |
| end_reason | ENUM | — | `MANUAL`, `BALANCE_EMPTY`, `DAILY_LIMIT` |

---

### daily_limit
Limite diário de jogo por filho — relação 1:1 com `users`.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| user_id | UUID | FK → users, NOT NULL, UNIQUE | Filho (1:1) |
| limit_minutes | INTEGER | NOT NULL, > 0 | Máximo de minutos por dia |
| updated_by | UUID | FK → users, NOT NULL | Pai que definiu |
| updated_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Última alteração |

---

### notification
Notificações geradas pelo sistema.

| Campo | Tipo | Restrições | Descrição |
|---|---|---|---|
| id | UUID | PK | Gerado automaticamente |
| user_id | UUID | FK → users, NOT NULL | Destinatário |
| type | ENUM | NOT NULL | `TASK_COMPLETED`, `TASK_APPROVED`, `TASK_REJECTED` |
| title | VARCHAR(150) | NOT NULL | Título da notificação |
| body | TEXT | NOT NULL | Mensagem |
| reference_id | UUID | — | ID do objeto relacionado |
| is_read | BOOLEAN | NOT NULL, DEFAULT FALSE | Lida ou não |
| created_at | TIMESTAMP | NOT NULL, DEFAULT NOW() | Data de criação |

---

## Diagrama de Relacionamentos

```
family ──────────────< users
  │                      │
  │                      ├──────────< task_assignment >───────── task
  │                      │                                         │
  │                      ├──────────< balance_transaction          │
  │                      │                                         │
  │                      ├──────────< game_session                 │
  │                      │                                         │
  │                      ├────────── daily_limit (1:1)             │
  │                      │                                         │
  │                      └──────────< notification                 │
  │                                                                │
  └────────────────────────────────────────────────────────────────┘
```

| Relacionamento | Cardinalidade |
|---|---|
| family → users | 1:N |
| family → task | 1:N |
| users → task_assignment | 1:N |
| task → task_assignment | 1:N |
| users → balance_transaction | 1:N |
| users → game_session | 1:N |
| users → daily_limit | 1:1 |
| users → notification | 1:N |

---

## Índices

| Tabela | Coluna(s) | Justificativa |
|---|---|---|
| users | family_id | JOIN frequente |
| users | email | Login (busca única) |
| users | role | Filtros por perfil |
| task | family_id | Listagem por família |
| task | type, is_active | Filtros combinados |
| task_assignment | task_id | JOIN frequente |
| task_assignment | user_id | Listagem por filho |
| task_assignment | status | Filtros por status |
| balance_transaction | user_id | Histórico por filho |
| balance_transaction | created_at DESC | Ordenação temporal |
| game_session | user_id | Histórico por filho |
| notification | user_id, is_read | Notificações não lidas |

---

## Script SQL

O script completo de criação do banco está em:
`backend/src/main/resources/db/migration/V1__create_tables.sql`

---

## Estratégia de Migrations com Flyway

| Arquivo | Conteúdo |
|---|---|
| `V1__create_tables.sql` | Criação de todas as tabelas e índices |
| `V2__seed_data.sql` | Dados iniciais para desenvolvimento |
| `V{n}__descricao.sql` | Futuras alterações de schema |

> **Regra:** nunca alterar um arquivo de migration já commitado. Correções sempre em um novo arquivo `V{n+1}`.
