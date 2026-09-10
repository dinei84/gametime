# Requisitos do Sistema — GameTime

> Documento gerado a partir do levantamento de requisitos por entrevista estruturada (elicitação).

---

## Requisitos Funcionais

### RF01 — Gestão de Usuários
- O sistema suporta os perfis: `PARENT` (pai/mãe), `GUARDIAN` (responsável) e `CHILD` (filho)
- Cada usuário possui login individual com e-mail e senha
- Uma família pode ter múltiplos filhos cadastrados
- Um responsável convidado pode aprovar tarefas mas não pode alterar regras da família

### RF02 — Gestão de Tarefas
- O pai/responsável pode cadastrar tarefas nas categorias: `CHORES`, `READING`, `PHYSICAL`, `SCHOOL`
- As tarefas possuem 3 tipos: `PUBLIC`, `INDIVIDUAL` e `GROUP`
- **Pública:** qualquer filho pode reivindicar e completar. Ao ser reivindicada, desaparece para os demais
- **Individual:** direcionada a um filho específico, visível e executável somente por ele
- **Em Grupo:** todos os filhos são responsáveis. O pai define o valor individual por filho. Na aprovação, o pai seleciona quais filhos participaram
- O filho registra a conclusão de uma tarefa
- O pai/responsável aprova ou rejeita a conclusão, com comentário opcional na rejeição

### RF03 — Saldo de Horas
- O saldo acumula indefinidamente até ser consumido
- O saldo só é creditado após aprovação do pai/responsável
- O pai pode adicionar horas bônus manualmente com descrição
- O pai pode deduzir horas como punição manualmente com descrição
- O saldo nunca vai abaixo de zero

### RF04 — Controle de Jogo
- O sistema possui timer em tempo real que desconta o saldo durante o uso
- O pai define um limite máximo de horas por dia por filho
- O sistema bloqueia o jogo quando o saldo chegar a zero OU o limite diário for atingido
- O filho recebe alertas visuais e sonoros quando restar 10 e 5 minutos de saldo

### RF05 — Histórico
- Pai e filho visualizam histórico completo de tarefas (aprovadas, rejeitadas, pendentes)
- Pai e filho visualizam histórico de sessões de jogo com data, duração e saldo consumido
- O pai pode filtrar o histórico por período e por tipo

### RF06 — Notificações
- O sistema notifica o pai quando o filho registra uma tarefa concluída
- O sistema notifica o filho quando uma tarefa é aprovada ou rejeitada
- Notificações de rejeição incluem o comentário do pai quando preenchido

### RF07 — Internacionalização
- O sistema suporta Português (PT-BR) e Inglês (EN)
- A preferência de idioma é salva por usuário

---

## Requisitos Não Funcionais

| ID | Requisito |
|---|---|
| RNF01 | Interface responsiva — mobile, tablet e desktop |
| RNF02 | Controle de acesso baseado em perfis (RBAC) |
| RNF03 | O timer de jogo deve ser preciso e resistente a recarregamentos de página |
| RNF04 | Suporte a múltiplos filhos por família sem degradação de usabilidade |
| RNF05 | Senhas armazenadas com hash seguro (BCrypt) |
| RNF06 | Autenticação via JWT com expiração configurável |

---

## User Stories com Critérios de Aceitação

---

### Épico 1 — Autenticação e Usuários

**US01 — Criar conta familiar**
- **Dado** que o usuário acessa a tela de cadastro
- **Quando** preenche nome, e-mail e senha válidos e confirma
- **Então** a conta é criada e ele é redirecionado ao painel do administrador
- **E** um e-mail de confirmação é enviado

**US02 — Cadastrar perfil de filho**
- **Dado** que o pai está autenticado
- **Quando** acessa "Gerenciar filhos" e preenche nome, data de nascimento e cria uma senha para o filho
- **Então** o perfil do filho é criado e vinculado à família
- **E** o filho aparece na lista de filhos da conta

**US03 — Login do filho**
- **Dado** que o filho possui um perfil cadastrado
- **Quando** acessa o app e insere seu usuário e senha
- **Então** é autenticado e vê apenas seu painel pessoal (saldo, tarefas, histórico)
- **E** não tem acesso a configurações administrativas

**US04 — Convidar responsável**
- **Dado** que o pai está autenticado
- **Quando** insere o e-mail de outro responsável e envia o convite
- **Então** o convidado recebe um e-mail com link de acesso
- **E** após aceitar, pode aprovar tarefas mas não pode alterar regras da família

---

### Épico 2 — Gestão de Tarefas

**US05a — Criar tarefa pública**
- **Dado** que o pai está autenticado
- **Quando** cria uma tarefa do tipo `PUBLIC` com nome, categoria e valor em minutos
- **Então** a tarefa aparece disponível para todos os filhos da família
- **E** assim que um filho a reivindicar, ela some da lista dos demais imediatamente

**US05b — Criar tarefa individual**
- **Dado** que o pai está autenticado
- **Quando** cria uma tarefa do tipo `INDIVIDUAL` e seleciona um filho específico
- **Então** a tarefa aparece somente para o filho selecionado
- **E** os demais filhos não visualizam essa tarefa

**US05c — Criar tarefa em grupo**
- **Dado** que o pai está autenticado
- **Quando** cria uma tarefa do tipo `GROUP` e define um valor de minutos por filho
- **Então** a tarefa aparece para todos os filhos da família
- **E** cada filho pode ver sua recompensa individual na tarefa
- **E** a tarefa permanece visível para todos até ser aprovada pelo pai

**US06 — Listar tarefas disponíveis**
- **Dado** que o filho está autenticado
- **Quando** acessa a tela de tarefas
- **Então** vê apenas as tarefas disponíveis e ainda não concluídas
- **E** cada tarefa exibe nome, categoria e quantos minutos vale

**US07 — Marcar tarefa como concluída**
- **Dado** que o filho visualiza uma tarefa disponível
- **Quando** clica em "Concluir" e confirma a ação
- **Então** a tarefa muda para o status `PENDING_APPROVAL`
- **E** o filho não pode concluir a mesma tarefa duas vezes enquanto ela estiver pendente

**US07a — Reivindicar tarefa pública**
- **Dado** que o filho visualiza uma tarefa pública disponível
- **Quando** clica em "Pegar tarefa"
- **Então** a tarefa muda para status `IN_PROGRESS` vinculada a esse filho
- **E** desaparece da lista dos outros filhos instantaneamente
- **E** o filho pode então marcá-la como concluída normalmente

**US08 — Aprovar ou rejeitar tarefa**
- **Dado** que existe uma tarefa com status `PENDING_APPROVAL`
- **Quando** o pai acessa a tarefa e clica em "Aprovar"
- **Então** o saldo do filho é creditado com o valor da tarefa imediatamente
- **E** a tarefa muda para o status `APPROVED`
- **Quando** o pai clica em "Rejeitar"
- **Então** nenhum saldo é creditado
- **E** a tarefa muda para o status `REJECTED`

**US08a — Aprovar tarefa em grupo**
- **Dado** que uma tarefa em grupo está com status `PENDING_APPROVAL`
- **Quando** o pai acessa a tarefa e seleciona quais filhos participaram
- **Então** somente os filhos marcados recebem o crédito de horas correspondente
- **E** filhos não marcados não recebem crédito mas a tarefa aparece no histórico deles como `Não participou`

**US09 — Comentário na rejeição**
- **Dado** que o pai está rejeitando uma tarefa
- **Quando** o campo de comentário está disponível na tela de rejeição
- **Então** o comentário é opcional mas exibido ao filho no histórico
- **E** se preenchido, o filho é notificado com o motivo

---

### Épico 3 — Saldo de Horas

**US10 — Visualizar saldo**
- **Dado** que o filho está autenticado
- **Quando** acessa o painel principal
- **Então** o saldo atual é exibido em horas e minutos de forma destacada
- **E** o saldo reflete em tempo real aprovações recentes

**US11 — Adicionar horas bônus**
- **Dado** que o pai está autenticado
- **Quando** acessa o perfil de um filho e adiciona um valor bônus com descrição
- **Então** o saldo do filho é acrescido imediatamente
- **E** o ajuste aparece no histórico com a descrição e o tipo `BONUS`

**US12 — Deduzir horas**
- **Dado** que o pai está autenticado
- **Quando** acessa o perfil de um filho e deduz um valor com descrição
- **Então** o saldo é reduzido mas nunca vai abaixo de zero
- **E** o ajuste aparece no histórico com o tipo `PENALTY`

**US13 — Definir limite diário**
- **Dado** que o pai está autenticado
- **Quando** acessa as configurações do filho e define um limite de horas por dia
- **Então** o sistema passa a respeitar esse limite independente do saldo disponível
- **E** o limite pode ser alterado a qualquer momento pelo pai

---

### Épico 4 — Timer de Jogo

**US14 — Iniciar timer**
- **Dado** que o filho possui saldo maior que zero e não atingiu o limite diário
- **Quando** clica em "Jogar"
- **Então** o timer inicia e o saldo começa a ser descontado em tempo real
- **E** o botão muda para "Pausar / Parar"

**US15 — Pausar e retomar timer**
- **Dado** que o timer está ativo
- **Quando** o filho clica em "Pausar"
- **Então** o desconto do saldo é interrompido
- **E** ao clicar em "Retomar" o desconto continua de onde parou
- **E** o tempo pausado não é descontado do saldo

**US16 — Alerta de saldo baixo**
- **Dado** que o timer está ativo
- **Quando** o saldo restante atingir 10 minutos
- **Então** o sistema exibe um alerta visual e sonoro para o filho
- **E** o alerta é exibido novamente quando restar 5 minutos

**US17 — Bloqueio automático do timer**
- **Dado** que o timer está ativo
- **Quando** o saldo chega a zero **ou** o limite diário é atingido
- **Então** o timer é encerrado automaticamente
- **E** o filho vê uma mensagem informando o motivo do bloqueio
- **E** o botão "Jogar" fica desabilitado até o dia seguinte (limite diário) ou até ganhar mais saldo (saldo zerado)

---

### Épico 5 — Histórico

**US18 — Histórico do pai**
- **Dado** que o pai está autenticado
- **Quando** acessa o histórico de um filho
- **Então** vê todas as tarefas com status, data e valor em minutos
- **E** vê todas as sessões de jogo com data, duração e saldo consumido
- **E** pode filtrar por período e por tipo

**US19 — Histórico do filho**
- **Dado** que o filho está autenticado
- **Quando** acessa seu histórico
- **Então** vê suas tarefas (aprovadas, rejeitadas e pendentes) e suas sessões de jogo
- **E** não visualiza dados de outros filhos da família

---

### Épico 6 — Notificações

**US20 — Notificação para o pai**
- **Dado** que um filho registrou uma tarefa como concluída
- **Quando** a ação é confirmada
- **Então** o pai recebe uma notificação com o nome do filho e o nome da tarefa
- **E** a notificação leva diretamente à tela de aprovação

**US21 — Notificação para o filho**
- **Dado** que o pai aprovou ou rejeitou uma tarefa
- **Quando** a ação é confirmada
- **Então** o filho recebe uma notificação com o resultado
- **E** se rejeitada com comentário, o comentário aparece na notificação

---

### Épico 7 — Internacionalização

**US22 — Troca de idioma**
- **Dado** que o usuário está em qualquer tela do app
- **Quando** acessa as configurações e seleciona o idioma desejado
- **Então** toda a interface é atualizada imediatamente para o idioma escolhido
- **E** a preferência é salva para os próximos acessos
