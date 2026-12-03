# Backlog e Planejamento de Sprints — GameTime

---

## Configuração do Time

| Parâmetro | Valor |
|---|---|
| Tamanho do time | 1 desenvolvedor |
| Duração da sprint | 2 semanas |
| Velocidade estimada | 30 Story Points por sprint |
| Escala de estimativa | Fibonacci: 1, 2, 3, 5, 8, 13, 21 |

---

## Critérios de Prioridade

| Prioridade | Critério |
|---|---|
| 🔴 Alta | Sem isso o sistema não funciona |
| 🟡 Média | Importante mas não bloqueia o core |
| 🟢 Baixa | Agrega valor mas pode esperar |

---

## Product Backlog Completo

| ID | User Story | Épico | Prioridade | Story Points |
|---|---|---|---|---|
| US01 | Criar conta familiar | Autenticação | 🔴 Alta | 3 |
| US02 | Cadastrar perfil de filho | Autenticação | 🔴 Alta | 3 |
| US03 | Login do filho | Autenticação | 🔴 Alta | 3 |
| US04 | Convidar responsável | Autenticação | 🟢 Baixa | 5 |
| US05a | Criar tarefa pública | Tarefas | 🔴 Alta | 5 |
| US05b | Criar tarefa individual | Tarefas | 🔴 Alta | 3 |
| US05c | Criar tarefa em grupo | Tarefas | 🟡 Média | 8 |
| US06 | Listar tarefas disponíveis | Tarefas | 🔴 Alta | 2 |
| US07 | Marcar tarefa como concluída | Tarefas | 🔴 Alta | 3 |
| US07a | Reivindicar tarefa pública | Tarefas | 🔴 Alta | 3 |
| US08 | Aprovar ou rejeitar tarefa | Tarefas | 🔴 Alta | 3 |
| US08a | Aprovar tarefa em grupo | Tarefas | 🟡 Média | 5 |
| US09 | Comentário na rejeição | Tarefas | 🟡 Média | 2 |
| US10 | Visualizar saldo | Saldo | 🔴 Alta | 2 |
| US11 | Adicionar horas bônus | Saldo | 🟡 Média | 2 |
| US12 | Deduzir horas | Saldo | 🟡 Média | 2 |
| US13 | Definir limite diário | Saldo | 🔴 Alta | 3 |
| US14 | Iniciar timer | Timer | 🔴 Alta | 8 |
| US15 | Pausar e retomar timer | Timer | 🟡 Média | 5 |
| US16 | Alerta de saldo baixo | Timer | 🟡 Média | 3 |
| US17 | Bloqueio automático do timer | Timer | 🔴 Alta | 5 |
| US18 | Histórico do pai | Histórico | 🟡 Média | 5 |
| US19 | Histórico do filho | Histórico | 🟡 Média | 3 |
| US20 | Notificação para o pai | Notificações | 🟢 Baixa | 5 |
| US21 | Notificação para o filho | Notificações | 🟢 Baixa | 5 |
| US22 | Troca de idioma | i18n | 🟢 Baixa | 8 |
| | **TOTAL** | | | **112 pts** |

---

## Sprint 0 — Walking Skeleton

> **Objetivo:** Provar que todas as peças da arquitetura se conectam antes de construir qualquer funcionalidade real.

**Não possui Story Points** — é trabalho de infraestrutura.

| Tarefa | Status |
|---|---|
| Repositório Git criado com Gitflow configurado | ✅ |
| .gitignore para Java e Node | ✅ |
| Docker Compose com PostgreSQL rodando localmente | ✅ |
| Projeto Spring Boot criado com dependências corretas | ✅ |
| Flyway rodando as migrations automaticamente | ✅ |
| Endpoint POST /auth/register funcionando | ✅ |
| Endpoint POST /auth/login retornando JWT | ✅ |
| Projeto React + Vite criado com roteamento base | ✅ |
| React chamando os endpoints com sucesso | ✅ |

---

## Sprint 1 — Fluxo Principal

> **Objetivo:** Pai cria conta, cadastra filho, cria tarefas e aprova conclusões que creditam saldo.
> **Meta:** Sistema funcional de ponta a ponta no fluxo core.

| ID | User Story | Points | Status | Entregue em |
|---|---|---|---|---|
| US01 | Criar conta familiar | 3 | ⚠️ Parcial | OS-004 / OS-005 |
| US02 | Cadastrar perfil de filho | 3 | ✅ Concluída | OS-006 |
| US03 | Login do filho | 3 | ✅ Concluída | OS-006 |
| US05a | Criar tarefa pública | 5 | ✅ Concluída | OS-007 + OS-008 |
| US05b | Criar tarefa individual | 3 | ✅ Concluída | OS-007 |
| US06 | Listar tarefas disponíveis | 2 | ✅ Concluída | OS-008 |
| US07 | Marcar tarefa como concluída | 3 | ✅ Concluída | OS-008 |
| US07a | Reivindicar tarefa pública | 2 | ✅ Concluída | OS-008 |
| US08 | Aprovar ou rejeitar tarefa | 3 | ✅ Concluída | OS-009 |
| US10 | Visualizar saldo | 2 | ✅ Concluída | OS-009 |
| **Total** | | **29 pts** | **23 pts entregues** | |

### Dívidas abertas na Sprint 1

| Item | Onde nasceu | Situação |
|---|---|---|
| **US01 — e-mail de confirmação** | Critério de aceitação da US01 | Não entregue. Não existe infraestrutura de e-mail no projeto. Enquanto isso, a US01 está **parcialmente** satisfeita: a conta é criada e já autentica, mas ninguém confirma o endereço. Precisa de decisão antes do fechamento da sprint — entregar, adiar formalmente ou retirar o critério. |
| **Refresh token** | OS-004 | O token expira e o usuário é deslogado sem aviso. Aceito conscientemente no Walking Skeleton. |
| **`GUARDIAN` não aprova tarefas** | OS-009, RF01 | O RF01 diz que o responsável convidado aprova tarefas. Não existe fluxo de convite (US04), então nenhum guardião pode ser criado e a permissão ficaria sem teste. A revisão está em `TaskReviewController`, separada de criar e listar, justamente para que essa linha mude sozinha quando a US04 entrar. |
| ~~US05a — "some da lista dos demais"~~ | Critério de aceitação da US05a | **Resolvida.** A US07a foi puxada para a Sprint 1 por decisão do PO e entregue na OS-008, somando 2 pontos à sprint (27 → 29). A exclusividade está sob teste de concorrência real. |

---

## Sprint 2 — Timer e Controle de Jogo

> **Objetivo:** Filho consegue jogar usando o saldo, com bloqueio automático e limite diário.

| ID | User Story | Points |
|---|---|---|
| US13 | Definir limite diário | 3 |
| US14 | Iniciar timer | 8 |
| US15 | Pausar e retomar timer | 5 |
| US16 | Alerta de saldo baixo | 3 |
| US17 | Bloqueio automático do timer | 5 |
| US11 | Adicionar horas bônus | 2 |
| US12 | Deduzir horas | 2 |
| **Total** | | **28 pts** |

---

## Sprint 3 — Tarefas Avançadas e Histórico

> **Objetivo:** Tarefas em grupo, reivindicação pública e histórico completo para pai e filho.

| ID | User Story | Points |
|---|---|---|
| US07a | Reivindicar tarefa pública | 3 |
| US05c | Criar tarefa em grupo | 8 |
| US08a | Aprovar tarefa em grupo | 5 |
| US09 | Comentário na rejeição | 2 |
| US18 | Histórico do pai | 5 |
| US19 | Histórico do filho | 3 |
| **Total** | | **26 pts** |

---

## Sprint 4 — Notificações e Responsável

> **Objetivo:** Sistema de notificações funcional e convite de responsável externo.

| ID | User Story | Points |
|---|---|---|
| US20 | Notificação para o pai | 5 |
| US21 | Notificação para o filho | 5 |
| US04 | Convidar responsável | 5 |
| **Total** | | **15 pts** |

---

## Sprint 5 — Internacionalização e Qualidade

> **Objetivo:** i18n PT-BR/EN, testes, ajustes de UX e estabilização geral.

| ID | User Story | Points |
|---|---|---|
| US22 | Troca de idioma | 8 |
| Testes e ajustes | Cobertura e estabilização | — |
| **Total** | | **~8 pts** |

---

## Resumo de Sprints

| Sprint | Foco | Points | Status |
|---|---|---|---|
| Sprint 0 | Walking Skeleton | — | ✅ Concluído (tag `v0.1.0`) |
| Sprint 1 | Fluxo principal | 29 | 🚧 Em andamento — 23/29 pts; falta apenas a dívida da US01 |
| Sprint 2 | Timer e controle de jogo | 28 | 🔲 Pendente |
| Sprint 3 | Tarefas avançadas e histórico | 26 | 🔲 Pendente |
| Sprint 4 | Notificações e responsável | 15 | 🔲 Pendente |
| Sprint 5 | i18n e qualidade | ~8 | 🔲 Pendente |
| **Total** | | **~104 pts** | |

---

## Definition of Done (DoD)

Uma User Story só é considerada **concluída** quando:

- [ ] Código implementado e funcionando localmente
- [ ] Critérios de aceitação validados manualmente
- [ ] Sem erros no console do browser ou nos logs do backend
- [ ] Código commitado na branch da feature
- [ ] Pull Request aberto para a branch `develop`
- [ ] Branch mergeada após revisão
