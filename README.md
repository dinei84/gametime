# GameTime ⏱️🎮

> Sistema de controle de tempo de jogo para famílias — pais e filhos gerenciam juntos o saldo de horas através de tarefas e atividades positivas.

---

## Visão Geral

O GameTime é um webapp onde pais definem regras e filhos acumulam horas de jogo completando tarefas domésticas, leituras, atividades físicas e boas notas. O sistema possui timer em tempo real, workflow de aprovação e histórico completo para toda a família.

---

## Stack Tecnológica

| Camada | Tecnologia |
|---|---|
| Frontend | React + Vite |
| Backend | Java 21 + Spring Boot 3 |
| Banco de Dados | PostgreSQL 16 |
| ORM | Hibernate / JPA |
| Autenticação | JWT (JSON Web Token) |
| Migrations | Flyway |
| Build | Maven |
| Containerização | Docker + Docker Compose |
| Versionamento | Git + GitHub (Gitflow) |

---

## Arquitetura

O sistema segue o padrão **Monolito Modular** — uma única aplicação Spring Boot organizada internamente em módulos com responsabilidades bem definidas.

```
[ React + Vite ]
       ↓ HTTP/REST (JSON)
[ Spring Boot ]
  ├── mod-auth
  ├── mod-user
  ├── mod-task
  ├── mod-game
  └── mod-notif
       ↓ JPA/Hibernate
[ PostgreSQL ]
```

> Para detalhes da arquitetura, consulte [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Módulos do Backend

| Módulo | Responsabilidade |
|---|---|
| `mod-auth` | Autenticação, JWT, RBAC |
| `mod-user` | Famílias, perfis, convites |
| `mod-task` | Criação, listagem e aprovação de tarefas |
| `mod-game` | Timer, saldo, limite diário, sessões |
| `mod-notif` | Disparo e controle de notificações |

---

## Perfis de Usuário

| Perfil | Permissões |
|---|---|
| `PARENT` | Administrador total — cria tarefas, aprova, ajusta saldo, define limites |
| `GUARDIAN` | Pode aprovar tarefas, não pode alterar regras da família |
| `CHILD` | Visualiza tarefas, registra conclusões, controla o timer |

---

## Tipos de Tarefa

| Tipo | Quem pode fazer | Comportamento |
|---|---|---|
| `PUBLIC` | Qualquer filho | Some para os demais ao ser reivindicada |
| `INDIVIDUAL` | Um filho específico | Visível apenas para o filho designado |
| `GROUP` | Todos os filhos | Pai define valor individual por filho e aprova participantes |

---

## Como Iniciar o Projeto

> ⚠️ Esta seção é preenchida progressivamente durante o Walking Skeleton.
> Status atual: **Walking Skeleton concluído** — banco, backend com autenticação e frontend conectados ponta a ponta.

### Pré-requisitos

| Ferramenta | Versão mínima |
|---|---|
| Docker + Docker Compose | 24+ / v2 |
| Java (JDK) | 21 |
| Maven | 3.8 |
| Node.js | 20 |

### 1. Clonar o repositório

```bash
git clone https://github.com/dinei84/gametime.git
cd gametime
```

### 2. Configurar as variáveis de ambiente

```bash
cp .env.example .env
```

Edite o `.env` e defina:

- `POSTGRES_PASSWORD` — senha do banco local
- `JWT_SECRET` — segredo de assinatura dos tokens, **mínimo 32 caracteres**. Gere um com:

```bash
openssl rand -base64 48
```

O arquivo `.env` não é versionado. A aplicação se recusa a subir sem `JWT_SECRET` ou com um
segredo curto demais — não existe valor padrão embutido no código.

### 3. Subir o banco de dados

```bash
docker compose up -d
```

Aguarde o container ficar `healthy` — o backend depende disso para iniciar:

```bash
docker compose ps
```

O status esperado é `Up (healthy)`. Para acompanhar os logs: `docker compose logs -f db`.

Para conectar ao banco pelo terminal:

```bash
docker compose exec db psql -U gametime -d gametime
```

Para parar o banco preservando os dados: `docker compose down`.
Para apagar tudo, **inclusive os dados**: `docker compose down -v`.

### 4. Iniciar o backend

Carregue as variáveis do `.env` na sessão do terminal e suba a aplicação:

```bash
set -a && source .env && set +a
cd backend
./mvnw spring-boot:run
```

O Flyway aplica as migrations automaticamente no boot. A aplicação sobe em
`http://localhost:8080`.

Verifique se está no ar e conectada ao banco:

```bash
curl http://localhost:8080/actuator/health
```

Resposta esperada: `"status":"UP"` com o componente `db` também `UP`.

### Endpoints de autenticação

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| `POST` | `/auth/register` | público | Cria a conta familiar e o usuário `PARENT`, devolvendo o token (US01) |
| `POST` | `/auth/login` | público | Autentica e devolve o token (US01, US03) |
| `GET` | `/auth/me` | **token** | Identidade do usuário autenticado |

`/auth/login` recebe `identifier`, não `email`: o pai digita o e-mail e o filho digita o
usuário, no mesmo campo. A resolução acontece num ponto só, no `GameTimeUserDetailsService`
([ADR-006](docs/decisions/ADR-006.md)).

### Endpoints de filhos

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| `POST` | `/children` | **token `PARENT`** | Cadastra um filho na família de quem está autenticado (US02) |
| `GET` | `/children` | **token `PARENT`** | Lista os filhos da própria família (US02) |

A família vem sempre do token, nunca do corpo da requisição — um `familyId` enviado no JSON
é ignorado. Com um token de `CHILD`, as duas rotas respondem **403**.

### Endpoints de tarefas

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| `POST` | `/tasks` | **token `PARENT`** | Cria uma tarefa `PUBLIC` ou `INDIVIDUAL` (US05a, US05b) |
| `GET` | `/tasks` | **token `PARENT`** | Lista paginada das tarefas da própria família |

Uma tarefa `PUBLIC` nasce sem nenhum filho vinculado — é a ausência de vínculo que a mantém
disponível para todos ([ADR-007](docs/decisions/ADR-007.md)). Uma `INDIVIDUAL` nasce já
vinculada ao filho escolhido, que precisa ser da própria família.

A listagem é paginada por `?page=` e `?size=`. O tamanho máximo é imposto pelo servidor
(`spring.data.web.pageable.max-page-size`, 50): pedir uma página gigante devolve 50 itens,
nunca a tabela inteira.

### Endpoints de revisão

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| `POST` | `/tasks/{id}/approve` | **token `PARENT`** | Aprova e credita o saldo do filho (US08, US10) |
| `POST` | `/tasks/{id}/reject` | **token `PARENT`** | Rejeita sem creditar nada (US08) |

Aprovar faz três escritas na mesma transação: o status da conclusão, o saldo do filho e uma
linha imutável em `balance_transaction`. Aprovar duas vezes credita **uma vez só**, inclusive
com requisições simultâneas — ver [ADR-008](docs/decisions/ADR-008.md). Uma tarefa que não
esteja aguardando aprovação responde **409**.

### Endpoints do filho

| Método | Rota | Acesso | O que faz |
|---|---|---|---|
| `GET` | `/my-tasks` | **token `CHILD`** | O que este filho pode fazer agora (US06) |
| `POST` | `/my-tasks/{id}/claim` | **token `CHILD`** | Pega uma tarefa pública (US07a) |
| `POST` | `/my-tasks/{id}/complete` | **token `CHILD`** | Envia para aprovação (US07) |

Recurso separado de `/tasks` de propósito: o pai vê todas as tarefas da família com quem
está em cada uma, o filho vê só o que pode fazer. Pegar uma tarefa pública que outro filho
já pegou responde **409**; a tarefa individual de um irmão responde **404**, como qualquer
tarefa que não existe.

Qualquer outra rota é protegida por padrão.

Criar uma conta:

```bash
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"familyName":"Família Silva","name":"Dinei","email":"dinei@example.com","password":"senha-forte-123"}'
```

Usar o token devolvido:

```bash
curl http://localhost:8080/auth/me -H "Authorization: Bearer <accessToken>"
```

Cadastrar um filho (token de `PARENT`):

```bash
curl -X POST http://localhost:8080/children \
  -H "Authorization: Bearer <accessToken>" \
  -H "Content-Type: application/json" \
  -d '{"name":"Joana","username":"joana.silva","password":"jogo123","birthDate":"2015-04-22"}'
```

Criar uma tarefa pública:

```bash
curl -X POST http://localhost:8080/tasks \
  -H "Authorization: Bearer <accessToken>" \
  -H "Content-Type: application/json" \
  -d '{"title":"Lavar a louça","category":"CHORES","type":"PUBLIC","rewardMinutes":30}'
```

O filho entra com o usuário, no mesmo endpoint de login do pai:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"identifier":"joana.silva","password":"jogo123"}'
```

#### Testes

```bash
cd backend
./mvnw test      # unitários (*Test.java)
./mvnw verify    # unitários + integração (*IT.java, sobem um PostgreSQL via Testcontainers)
```

> Os testes de integração exigem Docker em execução — o Testcontainers cria o banco sozinho,
> independente do `docker compose`.

### 5. Iniciar o frontend

Em outro terminal, com o backend já rodando:

```bash
cd frontend
npm install
npm run dev
```

A aplicação sobe em `http://localhost:5173`. A porta é fixa de propósito: é a origem
liberada no CORS do backend (`gametime.cors.allowed-origins`).

Se o backend não estiver em `http://localhost:8080`, crie um `.env.local`:

```bash
cd frontend
cp .env.example .env.local
```

#### Rotas do frontend

| Rota | Acesso | Tela |
|---|---|---|
| `/register` | público | Criar conta familiar (US01) |
| `/login` | público | Entrar (US01, US03) |
| `/dashboard` | **token** | Painel com os dados de `GET /auth/me`; ramifica por papel (US03) |
| `/children` | **token `PARENT`** | Cadastrar e listar filhos (US02) |
| `/tasks` | **token `PARENT`** | Criar e listar tarefas (US05a, US05b) |
| `/my-tasks` | **token `CHILD`** | Pegar e concluir tarefas (US06, US07, US07a) |

Acessar `/dashboard` sem sessão redireciona para `/login`. O token fica no `localStorage`,
então recarregar a página não derruba a sessão — a identidade é sempre reconfirmada no
backend, nunca lida do conteúdo do token no navegador.

Um filho que digitar `/children` na barra de endereços vê uma tela de "sem permissão". Isso é
conveniência de interface: a recusa que vale é a do backend, com `@PreAuthorize`, e é ela que
os testes de integração verificam.

---

## Documentação do Projeto

| Documento | Conteúdo |
|---|---|
| [REQUIREMENTS.md](docs/REQUIREMENTS.md) | Requisitos funcionais, não funcionais e User Stories |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Arquitetura, camadas e padrões adotados |
| [DATABASE.md](docs/DATABASE.md) | Modelagem de dados, entidades e decisões de banco |
| [BACKLOG.md](docs/BACKLOG.md) | Backlog priorizado, Story Points e planejamento de sprints |
| [ADR-001](docs/decisions/ADR-001.md) | DT: Arquitetura Monolito Modular |
| [ADR-002](docs/decisions/ADR-002.md) | DT: PostgreSQL como banco de dados |
| [ADR-003](docs/decisions/ADR-003.md) | DT: UUID como chave primária |
| [ADR-004](docs/decisions/ADR-004.md) | DT: Padrão Ledger para saldo de horas |
| [ADR-005](docs/decisions/ADR-005.md) | DT: Correção da migration V1 antes da primeira aplicação |
| [ADR-006](docs/decisions/ADR-006.md) | DT: Identidade de login do filho — coluna `username` |
| [ADR-007](docs/decisions/ADR-007.md) | DT: Quando nasce uma linha de `task_assignment` |
| [ADR-008](docs/decisions/ADR-008.md) | DT: Atomicidade do crédito de saldo |

---

## Status do Projeto

| Fase | Status |
|---|---|
| Levantamento de Requisitos | ✅ Concluído |
| User Stories + Critérios de Aceitação | ✅ Concluído |
| Priorização e Story Points | ✅ Concluído |
| Definição de Arquitetura | ✅ Concluído |
| Modelagem do Banco de Dados | ✅ Concluído |
| Walking Skeleton | ✅ Concluído (v0.1.0) |
| Sprint 1 | 🚧 Em andamento |
| Sprint 2 | 🔲 Pendente |
| Sprint 3 | 🔲 Pendente |
| Sprint 4 | 🔲 Pendente |
| Sprint 5 | 🔲 Pendente |

---

*Projeto acadêmico — Estácio de Sá | Engenharia de Software*
*Disciplinas: Arquitetura de Sistemas, Banco de Dados, Métodos Ágeis, Gerência de Configuração, POO com Java e Spring Boot, React e Vite*
