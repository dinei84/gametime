# Arquitetura do Sistema — GameTime

---

## Visão Geral

O GameTime adota o padrão **Monolito Modular** — uma única aplicação Spring Boot organizada internamente em módulos com fronteiras e responsabilidades bem definidas.

> Para a justificativa desta decisão, consulte [decisions/ADR-001.md](decisions/ADR-001.md).

---

## Diagrama de Arquitetura

```
┌─────────────────────────────────────────────────┐
│                   FRONTEND                       │
│                React + Vite                      │
│     Componentes │ Rotas │ Estado │ i18n           │
└────────────────────┬────────────────────────────┘
                     │ HTTP / REST (JSON)
                     │ JWT no header Authorization
┌────────────────────▼────────────────────────────┐
│                   BACKEND                        │
│               Spring Boot 3                      │
│                                                  │
│  ┌───────────┐ ┌───────────┐ ┌───────────────┐  │
│  │ mod-auth  │ │ mod-user  │ │   mod-task    │  │
│  └───────────┘ └───────────┘ └───────────────┘  │
│  ┌───────────┐ ┌───────────┐                    │
│  │ mod-game  │ │ mod-notif │                    │
│  └───────────┘ └───────────┘                    │
└────────────────────┬────────────────────────────┘
                     │ JPA / Hibernate
┌────────────────────▼────────────────────────────┐
│               BANCO DE DADOS                     │
│               PostgreSQL 16                      │
│     Migrations gerenciadas pelo Flyway           │
└─────────────────────────────────────────────────┘
```

---

## Módulos do Backend

### mod-auth
Responsável por tudo relacionado a autenticação e autorização.

- Registro e login de usuários
- Geração e validação de tokens JWT
- Controle de acesso por perfil (RBAC: `PARENT`, `GUARDIAN`, `CHILD`)
- Refresh token

### mod-user
Responsável pela gestão de usuários e famílias.

- Criação e gerenciamento de famílias
- Cadastro de perfis de filhos — `POST /children`, `GET /children` (OS-006)
- Convite de responsáveis externos
- Gerenciamento de perfil e preferências

> A família de um filho vem sempre do token de quem está autenticado, nunca do corpo da
> requisição, e toda consulta de filhos é escopada por `family_id` (RNF de isolamento).

### mod-task
Responsável pelo ciclo de vida completo das tarefas.

- Criação de tarefas (`PUBLIC`, `INDIVIDUAL`, `GROUP`)
- Listagem e filtragem de tarefas por filho
- Registro de conclusão pelo filho
- Aprovação e rejeição pelo pai/responsável
- Workflow de status: `AVAILABLE → IN_PROGRESS → PENDING_APPROVAL → APPROVED | REJECTED`

> Entregue na OS-007: criação e listagem (`POST /tasks`, `GET /tasks`), tipos `PUBLIC` e
> `INDIVIDUAL`. O momento em que o vínculo tarefa–filho nasce está no
> [ADR-007](decisions/ADR-007.md). O tipo `GROUP` é recusado pela API até a US05c decidir
> as regras de rateio.
>
> Entregue na OS-008: o lado do filho, em `/my-tasks` — ver, pegar e concluir.
>
> Entregue na OS-009: a revisão do responsável e o crédito de saldo. O ciclo da tarefa está
> fechado de ponta a ponta.

### mod-game
Responsável pelo controle de saldo e sessões de jogo.

- Timer de jogo em tempo real
- Desconto de saldo por sessão
- Controle de limite diário por filho
- Ajustes manuais de saldo (bônus e punição)
- Registro de todas as transações de saldo (ledger)

> Entregue na OS-009: o ledger e o `BalanceService`, o único caminho pelo qual o saldo se
> move. Timer, limite diário e ajustes manuais continuam pendentes.

### mod-notif
Responsável pelo disparo e controle de notificações.

- Notificação ao pai quando filho registra tarefa
- Notificação ao filho quando tarefa é aprovada ou rejeitada
- Marcação de notificações como lidas

---

## Camadas Internas de Cada Módulo

Todos os módulos seguem o mesmo padrão de camadas:

```
┌─────────────────────────────────────┐
│           Controller                │  ← Recebe requisições HTTP, valida entrada
├─────────────────────────────────────┤
│            Service                  │  ← Executa regras de negócio
├─────────────────────────────────────┤
│          Repository                 │  ← Acesso ao banco via JPA
├─────────────────────────────────────┤
│            Entity                   │  ← Representação da tabela (POO)
├─────────────────────────────────────┤
│             DTO                     │  ← Objeto de transferência para o front
└─────────────────────────────────────┘
```

**Regra:** camadas só se comunicam com a camada imediatamente abaixo. Controller nunca acessa Repository diretamente.

---

## Padrões Adotados

| Padrão | Onde é aplicado |
|---|---|
| **RBAC** | Controle de acesso por perfil em todos os endpoints |
| **JWT** | Autenticação stateless entre front e back |
| **Repository Pattern** | Abstração do banco via Spring Data JPA |
| **DTO Pattern** | Separação entre entidade de banco e contrato de API |
| **Ledger Pattern** | Rastreabilidade total do saldo em `balance_transaction` |
| **Soft Delete** | `is_active` em `users` e `task` ao invés de deleção física |
| **Workflow de Status** | Máquina de estados nas tarefas via `assignment_status` |

---

## Estrutura de Pastas do Backend

```
backend/
├── src/main/java/com/gametime/
│   ├── GameTimeApplication.java
│   ├── config/                    ← Configurações globais (Security, CORS, etc.)
│   ├── shared/                    ← Classes compartilhadas entre módulos
│   │   ├── exception/
│   │   └── response/
│   ├── modules/
│   │   ├── auth/
│   │   │   ├── controller/
│   │   │   ├── service/
│   │   │   ├── repository/
│   │   │   ├── entity/
│   │   │   └── dto/
│   │   ├── user/
│   │   ├── task/
│   │   ├── game/
│   │   └── notif/
│   └── infra/                     ← Integrações externas futuras
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/              ← Scripts Flyway (V1__, V2__, ...)
└── pom.xml
```

---

## Estrutura de Pastas do Frontend

```
frontend/
├── src/
│   ├── main.jsx
│   ├── App.jsx
│   ├── assets/
│   ├── components/                ← Componentes reutilizáveis
│   ├── pages/                     ← Páginas por rota
│   ├── hooks/                     ← Custom hooks
│   ├── services/                  ← Chamadas à API REST
│   ├── store/                     ← Estado global
│   ├── locales/                   ← Arquivos de i18n (pt-BR, en)
│   └── styles/
├── index.html
└── vite.config.js
```

---

## Fluxo de Autenticação

```
1. Usuário envia identificador + senha → POST /auth/login
   (pai e responsável: e-mail; filho: username — ver ADR-006)
2. Backend valida credenciais e retorna { accessToken, refreshToken }
3. Frontend armazena tokens
4. Cada requisição envia: Authorization: Bearer <accessToken>
5. Backend valida o token e extrai o perfil do usuário (PARENT | GUARDIAN | CHILD)
6. Spring Security bloqueia endpoints que o perfil não tem acesso
```

### Estado da implementação (OS-004)

O access token está implementado; o **refresh token ainda não**. A OS-004 entregou o
fluxo mínimo do Walking Skeleton: `POST /auth/register`, `POST /auth/login` e um
endpoint protegido `GET /auth/me`.

| Decisão | Valor |
|---|---|
| Algoritmo de assinatura | HS512 (HMAC-SHA), chave simétrica |
| `subject` do token | id do usuário (UUID), não o e-mail — o e-mail pode mudar |
| Claims adicionais | `role` e `familyId` |
| Expiração | configurável em `gametime.jwt.expiration-minutes`, default 120 |
| Hash de senha | BCrypt com força 12 |
| Autorização padrão | `anyRequest().authenticated()` — endpoint novo nasce protegido |
| Autorização por papel | `@PreAuthorize` na classe do controller (OS-006) |

O filtro JWT relê o usuário no banco a cada requisição em vez de confiar apenas nas claims.
Isso custa uma query, mas faz com que um perfil desativado (`is_active = false`) perca o
acesso imediatamente, sem esperar o token expirar.

> O refresh token segue pendente. As US02 e US03 foram entregues na OS-006.

### Autorização por papel (OS-006)

A partir da OS-006 a autorização por papel vive em `@PreAuthorize` nos controllers, e não
em mais regras de URL no `SecurityConfig`. O motivo: da Sprint 1 em diante pai e filho
acessam **os mesmos recursos** com permissões diferentes — uma tarefa é lida pelos dois,
mas só o pai aprova. Um padrão de URL não sabe distinguir isso; uma anotação no método sabe.

O `@PreAuthorize` fica na **classe**, não no método, para que um endpoint novo nasça
protegido pela mesma regra em vez de depender de alguém lembrar de anotá-lo.

Consequência que precisou de tratamento explícito: o `AccessDeniedException` do
`@PreAuthorize` é lançado de dentro do controller, então o `@RestControllerAdvice` o vê
antes do `ExceptionTranslationFilter` do Spring Security. Sem um handler dedicado, o
catch-all transformaria **403 em 500**. O handler existe e o `ChildManagementIT` o verifica.

### Disponibilidade por ausência (OS-007)

Uma tarefa `PUBLIC` não tem campo dizendo se está livre: ela está livre enquanto não houver
nenhuma linha de `task_assignment` apontando para ela. Essa escolha, registrada no
[ADR-007](decisions/ADR-007.md), evita um status novo no enum, evita apagar linhas de
histórico e evita duplicar o tipo da tarefa dentro do vínculo só para permitir um índice.

A corrida entre dois filhos pela mesma tarefa é resolvida com bloqueio pessimista da linha
da tarefa (`SELECT … FOR UPDATE`), entregue na OS-008. Como a regra vive na Service e não
numa constraint, ela exige um teste de concorrência de verdade: o `TaskClaimRaceIT` dispara
cinco requisições HTTP simultâneas contra um servidor real.

Esse teste foi verificado pelo avesso antes de ser aceito — com o travamento removido, os
cinco filhos recebem 200 e a tarefa fica com cinco donos. Um teste de concorrência que
passaria dos dois jeitos não garante nada.

### Movimentação de saldo (OS-009)

O saldo só se move pelo `BalanceService`, em `mod-game`. Ele faz as duas escritas que o
[ADR-004](decisions/ADR-004.md) exige — a soma em `users.balance_minutes` e a linha imutável
em `balance_transaction` — e exige uma transação já aberta (`Propagation.MANDATORY`), para
que um crédito não possa sobreviver à aprovação que o originou.

As duas escritas que decidem algo são **condicionais**, não lidas antes (ADR-008):

| Fato | Condição que o protege |
|---|---|
| a conclusão passou a revisada | `AND status = 'PENDING_APPROVAL'` |
| o saldo do filho mudou | `AND balance_minutes + :delta >= 0` |

A regra geral que fica para o resto do projeto: **se a decisão depende só da linha que você
vai escrever, condicione o `UPDATE`; se depende de outras linhas, trave** — que é o caso da
reivindicação no ADR-007.

Os dois testes de corrida do `TaskApprovalRaceIT` foram verificados pelo avesso, como o da
reivindicação. Sem a condição, cinco aprovações simultâneas creditam cinco vezes; com
leitura-soma-escrita no lugar da soma atômica, quatro tarefas aprovadas juntas rendem o
valor de uma. O `TaskApprovalIT` ainda reconcilia `SUM(balance_transaction)` com
`users.balance_minutes`, que é a promessa de recuperação do ADR-004 sob verificação.

### Identidade de login (OS-006)

O filho não tem e-mail. Ele entra com um `username` global, resolvido num ponto só —
o `GameTimeUserDetailsService`, que tenta e-mail e depois username. O `/auth/login` é um
só, para todos os papéis, e o campo da requisição chama-se `identifier`, não `email`.
A justificativa e as alternativas descartadas estão no [ADR-006](decisions/ADR-006.md).

---

## Walking Skeleton — Concluído

O Walking Skeleton é o conjunto mínimo que prova que todas as peças se conectam:

```
[x] 1. Repositório Git + Gitflow configurado          (OS-001)
[x] 2. Docker Compose com PostgreSQL rodando          (OS-002)
[x] 3. Spring Boot inicializa e conecta ao banco      (OS-003)
[x] 4. Flyway executa as migrations automaticamente   (OS-003)
[x] 5. Endpoint POST /auth/register funcionando       (OS-004)
[x] 6. Endpoint POST /auth/login retornando JWT       (OS-004)
[x] 7. React + Vite chamando esses endpoints          (OS-005)
```

✅ **Concluído.** Todas as camadas da arquitetura estão conectadas e provadas de ponta a
ponta. O projeto está pronto para a Sprint 1.
