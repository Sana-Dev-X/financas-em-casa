# Finanças em Casa

Aplicação full-stack para organização financeira doméstica, construída como projeto de portfólio com **Spring Boot**, **Angular** e **PostgreSQL**. O sistema possui perfis básico e administrador, autenticação JWT, controle de contas recorrentes e parceladas, além de dashboards individuais e consolidados.

## Funcionalidades

### Usuário básico
- Cadastro e login com senha protegida por BCrypt.
- Dashboard com total pendente, valores em atraso e pagamentos do mês.
- Cadastro de contas por categoria, valor, vencimento e recorrência.
- Parcelamento fixo de até 120 parcelas.
- Recorrência semanal, mensal ou anual, com ou sem limite de parcelas.
- Baixa de parcelas pagas e lista dos próximos vencimentos.
- Acesso restrito às próprias contas, validado também no backend.

### Administrador
- Criado e sincronizado a partir de variáveis de ambiente, sem cadastro público.
- Visão consolidada de usuários, débitos pendentes, atrasos e pagamentos do mês.
- Busca de usuários e detalhamento individual de todas as contas e parcelas.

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
| Banco | PostgreSQL 17; H2 apenas nos testes |
| Infraestrutura | Docker Compose, Nginx e GitHub Actions |

## Arquitetura

```text
financas-em-casa/
├── backend/                    # API REST
│   └── src/main/java/dev/sanadev/financas/
│       ├── auth/               # Login, cadastro e emissão do JWT
│       ├── bill/               # Contas e regras de parcelamento
│       ├── installment/        # Parcelas e pagamentos
│       ├── dashboard/          # Consolidações pessoais e administrativas
│       ├── user/               # Usuários e perfis
│       └── config/             # Segurança, CORS e bootstrap do admin
├── frontend/
│   └── src/app/
│       ├── auth/               # Login e cadastro
│       ├── core/               # API, sessão, guards, interceptor e tema
│       ├── dashboard/          # Dashboard pessoal
│       ├── bills/              # Gestão de contas e parcelas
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

docker compose up --build
```

Acesse `http://localhost:4200`. Com os valores de exemplo, o administrador local é:

- **E-mail:** `admin@financasemcasa.dev`
- **Senha:** `Admin123!`

Essas credenciais são apenas para desenvolvimento. Altere `APP_ADMIN_PASSWORD` e `JWT_SECRET` antes de qualquer publicação.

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

A API fica em `http://localhost:8080`; o health check está em `/actuator/health`.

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
| `DB_URL` | URL JDBC do PostgreSQL | `jdbc:postgresql://localhost:5432/financas_em_casa` |
| `DB_USERNAME` | Usuário do banco | `postgres` |
| `DB_PASSWORD` | Senha do banco | `postgres` |
| `JWT_SECRET` | Chave HMAC, com no mínimo 32 caracteres | Valor inseguro somente para desenvolvimento |
| `JWT_EXPIRATION_MINUTES` | Duração do token | `120` |
| `APP_ADMIN_NAME` | Nome do administrador | `Administrador` |
| `APP_ADMIN_EMAIL` | E-mail do administrador | `admin@financasemcasa.dev` |
| `APP_ADMIN_PASSWORD` | Senha sincronizada na inicialização | `Admin123!` |
| `CORS_ALLOWED_ORIGINS` | Origens separadas por vírgula | `http://localhost:4200` |
| `JPA_DDL_AUTO` | Estratégia de schema do Hibernate | `update` |

O cadastro público sempre cria usuários `BASIC`; não existe campo de perfil no payload de registro.

## Regras de recorrência

- O valor cadastrado representa **cada parcela**, não o total da conta.
- Conta não recorrente sem quantidade informada recebe uma parcela.
- Conta não recorrente com várias parcelas usa intervalo mensal.
- Conta recorrente com quantidade fixa gera todas as parcelas no cadastro.
- Conta recorrente sem limite começa com uma parcela. Ao marcá-la como paga, a próxima é gerada automaticamente.
- O total pendente considera somente parcelas já geradas. Assim, uma recorrência sem limite não produz um total infinito.
- A baixa de pagamento é idempotente: pagar novamente a mesma parcela não duplica valores nem recorrências.

## API principal

| Método | Endpoint | Acesso |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Público |
| `POST` | `/api/auth/login` | Público |
| `GET` | `/api/auth/me` | Autenticado |
| `GET` | `/api/dashboard` | Autenticado |
| `GET`, `POST` | `/api/bills` | Dono da conta |
| `GET`, `DELETE` | `/api/bills/{id}` | Dono da conta |
| `PATCH` | `/api/installments/{id}/pay` | Dono da conta |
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
  "totalInstallments": null
}
```

## Validação

```bash
cd backend && ./mvnw test
cd frontend && npm test -- --watch=false
cd frontend && npm run build
```

Os testes de integração do backend usam H2 e cobrem cadastro com perfil básico, login, geração de parcelas fixas, continuação de recorrência, totais, proteção de propriedade e visão administrativa.

## Próximos passos

- Migrações versionadas com Flyway e perfis separados por ambiente.
- Edição e arquivamento de contas, estorno de pagamento e anexos de comprovantes.
- Paginação, filtros por período/categoria e relatórios exportáveis.
- Refresh token rotativo e recuperação de senha.
- Documentação OpenAPI e testes end-to-end.
- Aplicativo Android após a estabilização do domínio e dos contratos da API.

## Licença

MIT. Consulte `LICENSE`.
