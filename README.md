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

> ⚠️ Esta seção será preenchida durante o Walking Skeleton.

```bash
# 1. Clonar o repositório
git clone https://github.com/seu-usuario/gametime.git

# 2. Subir o banco de dados
docker-compose up -d

# 3. Iniciar o backend
cd backend
./mvnw spring-boot:run

# 4. Iniciar o frontend
cd frontend
npm install
npm run dev
```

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

---

## Status do Projeto

| Fase | Status |
|---|---|
| Levantamento de Requisitos | ✅ Concluído |
| User Stories + Critérios de Aceitação | ✅ Concluído |
| Priorização e Story Points | ✅ Concluído |
| Definição de Arquitetura | ✅ Concluído |
| Modelagem do Banco de Dados | ✅ Concluído |
| Walking Skeleton | 🔲 Próximo |
| Sprint 1 | 🔲 Pendente |
| Sprint 2 | 🔲 Pendente |
| Sprint 3 | 🔲 Pendente |
| Sprint 4 | 🔲 Pendente |
| Sprint 5 | 🔲 Pendente |

---

*Projeto acadêmico — Estácio de Sá | Engenharia de Software*
*Disciplinas: Arquitetura de Sistemas, Banco de Dados, Métodos Ágeis, Gerência de Configuração, POO com Java e Spring Boot, React e Vite*
