# Finanças em Casa

Aplicação full-stack para organização financeira doméstica, construída como projeto de portfólio com **Spring Boot**, **Angular** e **PostgreSQL**. O sistema possui perfis básico e administrador, autenticação JWT, contas recorrentes e parceladas, receitas, aprovações de contas compartilhadas e relatórios de caixa.

## Funcionalidades

### Usuário básico
- Cadastro e login com senha protegida por BCrypt.
- Dashboard com total pendente geral e do mês, valores em atraso e pagamentos do mês.
- Cadastro e edição de contas por categoria, valor, vencimento e recorrência, com edição em modal centralizado.
- Ordenação das parcelas por número, vencimento, valor ou status.
- Filtros combináveis por nome, descrição, categoria, recorrência, status e intervalo de vencimento.
- Parcelamento fixo de até 120 parcelas.
- Recorrência semanal, mensal ou anual, com ou sem limite de parcelas.
- Baixa e estorno auditado de parcelas pagas, com lista dos próximos vencimentos e ordenação por qualquer coluna.
- Edição auditada de parcelas pagas, preservando a confirmação e a data do pagamento.
- Arquivamento e desarquivamento de contas, com filtros para ativas, arquivadas ou todas.
- Links para portais de pagamento, abertos em nova aba com proteção `noopener noreferrer`.
- Contas atribuídas ou transferidas a outro usuário mediante aprovação do destinatário.
- Receitas pontuais ou mensais, incluindo salário e outras entradas, com edição de um mês ou de toda a série.
- Edição, exclusão e estorno auditados de receitas recebidas, filtro por período e ordenação pelos cabeçalhos.
- Histórico de alterações com autor, data, resumo e comparação dos valores anteriores e posteriores.
- Consulta aos registros excluídos e reabertura de toda a auditoria preservada de contas e receitas.
- Relatório mensal com contas previstas, gastos pagos e saldos previsto e realizado, com tabela ordenável.
- Gráfico de gastos por período, posicionados pela data efetiva do pagamento.
- Acesso restrito aos próprios dados, validado também no backend.

### Administrador
- Criado e sincronizado a partir de variáveis de ambiente, sem cadastro público.
- Visão consolidada de usuários, débitos pendentes, atrasos e pagamentos do mês.
- Busca de usuários e detalhamento individual de todas as contas e parcelas.
- Acesso também às próprias contas, receitas, aprovações e relatórios.

### Interface
- Tela principal com navegação fixa e conteúdo carregado por rotas.
- Tema claro em azul e branco; tema escuro em azul e cinza.
- Preferência de tema persistida no navegador.
- Layout responsivo, estados de carregamento, mensagens de erro e listas vazias.

## Stack

| Camada | Tecnologias |
| --- | --- |
| Frontend | Angular 22, TypeScript, SCSS, Reactive Forms, Signals e Vitest |
| Backend | Java 25, Spring Boot 4.2, Spring Security, Spring Data JPA e Maven |
| Autenticação | JWT HS256, OAuth2 Resource Server e BCrypt |
| Banco | PostgreSQL 17, Flyway; H2 apenas nos testes |
| Infraestrutura | Docker Compose, Nginx e GitHub Actions |

## Arquitetura

```text
financas-em-casa/
├── backend/                    # API REST
│   ├── src/main/java/dev/sanadev/financas/
│   │   ├── auth/               # Login, cadastro e emissão do JWT
│   │   ├── bill/               # Contas, edição e aprovações
│   │   ├── installment/        # Parcelas e pagamentos
│   │   ├── income/             # Receitas e recebimentos
│   │   ├── report/             # Totais e saldos mensais
│   │   ├── dashboard/          # Consolidações pessoais e administrativas
│   │   ├── audit/              # Trilha de alterações financeiras
│   │   ├── user/               # Usuários e perfis
│   │   └── config/             # Segurança, CORS e bootstrap do admin
│   └── src/main/resources/db/migration/ # Migrações versionadas do banco
├── frontend/
│   └── src/app/
│       ├── auth/               # Login e cadastro
│       ├── core/               # API, sessão, guards, interceptor e tema
│       ├── dashboard/          # Dashboard pessoal
│       ├── bills/              # Gestão de contas, parcelas e portais
│       ├── incomes/            # Receitas e recebimentos
│       ├── reports/            # Saldos, tabela mensal e gráfico
│       ├── approvals/          # Solicitações recebidas e enviadas
│       ├── admin/              # Overview e detalhe individual
│       └── layout/             # Shell, navegação e conteúdo
├── .github/workflows/ci.yml    # Testes e builds do backend e frontend
└── compose.yml                 # PostgreSQL + API + SPA/Nginx
```

## Executando com Docker

Pré-requisitos: Docker com Compose.

```bash
cp .env.example .env
# No Windows: copy .env.example .env

docker compose up --build -d
```

O perfil padrão é `dev`. O frontend só é iniciado depois que o banco e o health check do backend estiverem saudáveis.

Acesse `http://localhost:4200`. Com os valores de exemplo, o administrador local é:

- **E-mail:** `admin@financasemcasa.dev`
- **Senha:** `Admin123!`

Essas credenciais são apenas para desenvolvimento. Altere `APP_ADMIN_PASSWORD` e `JWT_SECRET` antes de qualquer publicação.

Se a porta PostgreSQL já estiver ocupada, ajuste `DB_PORT` no `.env` sem remover volumes ou apagar o banco existente. No Compose, a API não é publicada diretamente na porta 8080: o Nginx do frontend encaminha `/api` para o backend na rede interna.

## Executando em modo desenvolvimento

Pré-requisitos: Java 25, Node.js 24 e PostgreSQL 17.

### 1. Banco de dados

Se tiver Docker, suba apenas o PostgreSQL:

```bash
docker compose up db
```

Ou crie manualmente o banco `financas_em_casa` e ajuste as variáveis `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.

### 2. API

```bash
cd backend
./mvnw spring-boot:run
# Windows: mvnw.cmd spring-boot:run
```

O perfil `dev` é ativado por padrão. A API fica em `http://localhost:8080`; o health check está em `/actuator/health`.

### 3. Frontend

```bash
cd frontend
npm ci
npm run dev
```

O Angular usa `http://localhost:8080/api` em desenvolvimento. Em produção, o Nginx publica a SPA e faz proxy de `/api` para o backend.

## Variáveis de ambiente

| Variável | Descrição | Padrão local |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Perfil da aplicação: `dev` ou `prod` | `dev` |
| `APP_PORT` | Porta pública do frontend no Compose | `4200` |
| `DB_PORT` | Porta pública do PostgreSQL no Compose | `5432` |
| `POSTGRES_DB` | Banco criado pelo container | `financas_em_casa` |
| `POSTGRES_USER` | Usuário criado pelo container | `postgres` |
| `POSTGRES_PASSWORD` | Senha criada pelo container | `postgres` |
| `DB_URL` | URL JDBC usada pela API | `jdbc:postgresql://localhost:5432/financas_em_casa` |
| `DB_USERNAME` | Usuário do banco usado pela API | `postgres` |
| `DB_PASSWORD` | Senha do banco usada pela API | `postgres` |
| `JWT_SECRET` | Chave HMAC, com no mínimo 32 caracteres | Valor inseguro somente para desenvolvimento |
| `JWT_ISSUER` | Emissor registrado no token | `financas-em-casa-api` |
| `JWT_EXPIRATION_MINUTES` | Duração do token | `120` |
| `APP_TIME_ZONE` | Fuso dos cortes por dia e mês, em identificador IANA | `America/Sao_Paulo` |
| `APP_ADMIN_NAME` | Nome do administrador | `Administrador` |
| `APP_ADMIN_EMAIL` | E-mail do administrador | `admin@financasemcasa.dev` |
| `APP_ADMIN_PASSWORD` | Senha sincronizada na inicialização | `Admin123!` |
| `CORS_ALLOWED_ORIGINS` | Origens separadas por vírgula | `http://localhost:4200` |
| `SERVER_PORT` | Porta da API no modo desenvolvimento | `8080` |

No perfil `prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` e `CORS_ALLOWED_ORIGINS` são obrigatórios e não possuem valores padrão.

### Migrações de banco

- O Flyway aplica as migrações antes da validação do schema pelo Hibernate.
- A migração `V1` cria o schema em bancos vazios.
- Em um banco já criado pelo Hibernate, o baseline é registrado na versão `1`, sem recriar as tabelas existentes.
- A migração `V2` adiciona arquivamento e proprietário aos logs, amplia as ações auditáveis e cria os índices de integridade, sem apagar os registros existentes.
- Novas alterações estruturais devem usar scripts incrementais (`V2`, `V3`, etc.), sem editar migrações já aplicadas.
- A tabela `flyway_schema_history` faz parte do controle de versão do banco e não deve ser removida.
- O perfil `test` executa as mesmas migrações no H2 e valida as entidades com `ddl-auto: validate`; nos demais perfis, o Hibernate não altera o schema automaticamente.

O cadastro público sempre cria usuários `BASIC`; não existe campo de perfil no payload de registro.

## Regras financeiras

### Contas e recorrência
- O valor cadastrado representa **cada parcela**, não o total da conta.
- Conta não recorrente sem quantidade informada recebe uma parcela.
- Conta não recorrente com várias parcelas usa intervalo mensal.
- Conta recorrente com quantidade fixa gera todas as parcelas no cadastro.
- Conta recorrente sem limite começa com uma parcela. Ao marcá-la como paga, a próxima é gerada automaticamente.
- O total pendente considera somente parcelas já geradas. Assim, uma recorrência sem limite não produz um total infinito.
- A baixa de pagamento é idempotente: pagar novamente a mesma parcela não duplica valores nem recorrências.
- Ao estornar uma recorrência contínua, a próxima parcela pendente gerada pela baixa é removida. Um novo pagamento recria somente essa próxima ocorrência, sem violar a unicidade.

### Arquivamento, estornos e fuso horário
- Arquivar uma conta preserva todas as parcelas e a auditoria. Suas pendências saem dos dashboards e a conta não aceita edição, transferência, pagamento ou estorno até ser desarquivada.
- Pagamentos já realizados continuam nos totais e relatórios mesmo depois do arquivamento.
- Nos relatórios, pendências de contas arquivadas continuam nas **contas previstas** apenas nos meses anteriores ao mês do arquivamento; parcelas pagas são sempre preservadas.
- O estorno de pagamento limpa a confirmação e devolve a parcela às pendências. O estorno de recebimento faz o equivalente para a receita.
- Ambos os estornos são idempotentes e geram eventos específicos de auditoria.
- `APP_TIME_ZONE` define os cortes de dia e mês dos dashboards, relatórios e projeções. O padrão é `America/Sao_Paulo`; use identificadores IANA válidos.

### Edição e histórico
- Parcelas pagas podem ter valor e vencimento corrigidos; status e data efetiva de pagamento são preservados.
- Receitas já recebidas podem ser editadas ou excluídas sem perder a data de recebimento durante a edição.
- Atualizações, exclusões, pagamentos, recebimentos, estornos, arquivamentos e transferências geram registros de auditoria com autor, horário e valores anteriores e posteriores.
- O histórico pode ser consultado nas telas de contas e receitas. Os logs não possuem chave estrangeira para o registro auditado e sobrevivem à exclusão.
- A área **Registros excluídos** lista as exclusões do usuário e permite reabrir todos os eventos da conta ou receita. Terceiros não têm acesso a esse histórico.
- Não é possível reduzir o total abaixo da maior parcela já paga.
- A edição de uma série de receitas com escopo `SERIES` continua alterando somente ocorrências pendentes.

### Compartilhamento, transferência e aprovação
- Informar `targetUserEmail` no cadastro cria uma solicitação de compartilhamento para o destinatário.
- Antes da aprovação inicial, a conta não gera parcelas nem entra nos dashboards pessoais ou administrativos.
- Uma conta já cadastrada pode ser transferida pelo proprietário usando o e-mail de outro usuário cadastrado.
- A transferência possui estado próprio e não interfere no fluxo de compartilhamento inicial.
- Enquanto a transferência estiver pendente, o proprietário atual mantém a conta e pode registrar pagamentos.
- Na aprovação, o destinatário assume a conta, todas as parcelas e o histórico; na rejeição, o proprietário não muda.
- Somente o destinatário pode aprovar ou rejeitar. Solicitação, aprovação e rejeição são auditadas.
- O remetente acompanha o status na lista de solicitações enviadas.
- Contas criadas antes desses recursos são reconhecidas como aprovadas, sem exigir reset do banco.

### Receitas, totais e saldos
- Uma série mensal projeta automaticamente os próximos meses, sem depender da confirmação de recebimento.
- A data inicial define o dia da recorrência; meses sem esse dia usam o último dia válido.
- A edição com escopo `OCCURRENCE` altera somente o mês selecionado.
- A edição com escopo `SERIES` altera as ocorrências pendentes e preserva os recebimentos já confirmados.
- Excluir uma ocorrência mensal remove somente aquele mês, sem apagar a série nem recriar a ocorrência na próxima consulta.
- **Contas previstas:** parcelas com `dueDate` no mês, pagas ou pendentes, observada a regra de arquivamento.
- **Gasto realizado:** parcelas com `paidAt` no mês.
- **Receitas previstas:** entradas com `receiptDate` no mês.
- **Receitas recebidas:** entradas com `receivedAt` no mês.
- **Saldo previsto:** receitas previstas − contas previstas.
- **Saldo realizado:** receitas recebidas − gastos realizados.
- A consulta mensal aceita períodos de até 24 meses.

### Portais de pagamento
- Somente URLs absolutas com esquema `http` ou `https` e host válido são aceitas.
- O link é opcional e aparece nos detalhes da conta.

## API principal

| Método | Endpoint | Acesso |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Público |
| `POST` | `/api/auth/login` | Público |
| `GET` | `/api/auth/me` | Autenticado |
| `GET` | `/api/dashboard` | Autenticado |
| `GET`, `POST` | `/api/bills` | Autenticado; o GET aceita `visibility=ACTIVE|ARCHIVED|ALL` |
| `GET`, `PATCH`, `DELETE` | `/api/bills/{id}` | Proprietário ou criador da solicitação pendente |
| `GET` | `/api/bills/shared/incoming` | Destinatário de compartilhamento ou transferência |
| `GET` | `/api/bills/shared/outgoing` | Criador ou remetente |
| `PATCH` | `/api/bills/{id}/approve` | Destinatário do compartilhamento |
| `PATCH` | `/api/bills/{id}/reject` | Destinatário do compartilhamento |
| `PATCH` | `/api/bills/{id}/archive` | Proprietário |
| `PATCH` | `/api/bills/{id}/unarchive` | Proprietário |
| `POST` | `/api/bills/{id}/transfer` | Proprietário atual |
| `PATCH` | `/api/bills/{id}/transfer/approve` | Destinatário da transferência |
| `PATCH` | `/api/bills/{id}/transfer/reject` | Destinatário da transferência |
| `GET` | `/api/audit/{entityType}/{entityId}` | Usuário autorizado; `entityType` é `BILL` ou `INCOME` |
| `GET` | `/api/audit/deleted/{entityType}` | Proprietário dos registros excluídos |
| `PATCH` | `/api/installments/{id}/pay` | Proprietário após aprovação |
| `PATCH` | `/api/installments/{id}/reverse` | Proprietário de conta ativa |
| `GET`, `POST` | `/api/incomes` | Autenticado |
| `PATCH`, `DELETE` | `/api/incomes/{id}` | Proprietário; entradas previstas ou recebidas |
| `PATCH` | `/api/incomes/{id}/receive` | Proprietário |
| `PATCH` | `/api/incomes/{id}/reverse` | Proprietário |
| `GET` | `/api/reports/monthly?from=yyyy-MM&to=yyyy-MM` | Autenticado |
| `GET` | `/api/admin/dashboard` | Administrador |
| `GET` | `/api/admin/users/{id}/dashboard` | Administrador |
| `GET` | `/api/admin/users/{id}/bills` | Administrador |

Exemplo de criação de conta:

```json
{
  "name": "Internet",
  "description": "Plano residencial",
  "category": "UTILITIES",
  "amount": 99.90,
  "firstDueDate": "2026-12-05",
  "recurrence": "MONTHLY",
  "totalInstallments": null,
  "portalLink": "https://portal.exemplo.com",
  "targetUserEmail": null
}
```

Exemplo de receita mensal:

```json
{
  "description": "Salário",
  "type": "SALARY",
  "amount": 5000.00,
  "receiptDate": "2026-12-05",
  "recurrence": "MONTHLY"
}
```

Exemplo de alteração de toda a série de uma receita mensal:

```http
PATCH /api/incomes/{id}
Content-Type: application/json
```

```json
{
  "description": "Salário",
  "type": "SALARY",
  "amount": 5500.00,
  "receiptDate": "2026-12-05",
  "recurrence": "MONTHLY",
  "scope": "SERIES"
}
```

Use `scope: "OCCURRENCE"` para alterar somente a ocorrência identificada por `{id}`. A recorrência de uma receita existente não pode ser trocada.

## Validação

```bash
cd backend && ./mvnw test
cd frontend && npm test -- --watch=false
cd frontend && npm run build
```

Os testes de integração do backend usam H2 e cobrem as migrações Flyway com validação do schema, autenticação, perfis, recorrência fixa e contínua, edição de parcelas pagas, arquivamento e desarquivamento, estornos com nova baixa, histórico autorizado de registros excluídos, fuso configurável, transferências, séries de receitas e relatórios. Os testes do frontend cobrem filtros combináveis e por período, visibilidade de contas, arquivamento, estornos, histórico de excluídos, edição de receitas recebidas, ordenações, preservação cronológica do gráfico e abertura da edição em modal.

## Próximos passos

- Anexos de comprovantes de pagamento e recebimento.
- Paginação server-side e relatórios exportáveis.
- Refresh token rotativo e recuperação de senha.
- Documentação OpenAPI e testes end-to-end.
- Aplicativo Android após a estabilização do domínio e dos contratos da API.

## Licença

MIT. Consulte `LICENSE`.
