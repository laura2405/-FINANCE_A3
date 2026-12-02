# FinanceiroGio App (Android)

Aplicativo Android de controle financeiro pessoal que consome a **API REST do FinanceiroGio** (Spring Boot).

## Tema, problema e solução (Banco Central)

**Tema escolhido (FAQ do Banco Central):** Educação financeira.

**Problema identificado:** a falta de registro e visualização das finanças pessoais impede as pessoas de perceberem seus padrões de consumo e de economizar.

**Solução proposta:** este app permite registrar receitas e despesas em poucos toques, visualizar os gastos por categoria em um gráfico pizza e acompanhar saldo em tempo real — com dados sincronizados com o painel web pelo backend Spring Boot.

## Tecnologias

- Java 17
- Android SDK (Gradle)
- `HttpURLConnection` + `org.json` para consumir a API REST
- `SharedPreferences` para sessão local do usuário
- View customizada `PizzaView` (gráfico de despesas por categoria)

## Integrantes

- **Giovana Servelo** — RA 172317630

> FEITO POR GIOVANA

## Pré-requisitos

1. **Backend Spring Boot rodando** — projeto `FinanceiroGio` (pasta irmã), executado com:
   ```bash
   .\mvnw.cmd spring-boot:run
   ```
   A API fica disponível em `http://localhost:8080/api`

2. **Android Studio** (ou Gradle + Android SDK) para compilar o app.

## Como executar

1. Abra a pasta `FinanceiroGio App` no Android Studio e aguarde o Gradle sincronizar.
2. Rode o app em um **emulador Android** ou em um **celular físico**.

### URL do servidor

A URL base está em `ApiManager.java`:

```java
private static final String BASE_URL = "http://10.0.2.2:8080";
```

| Ambiente | URL |
|---|---|
| Emulador Android | `http://10.0.2.2:8080` (já configurado — `10.0.2.2` é o localhost do PC visto pelo emulador) |
| Celular físico | `http://IP_DO_SEU_PC:8080` — descubra o IP com `ipconfig` e use o IPv4 da sua rede Wi-Fi. O celular e o PC precisam estar na **mesma rede**. Libere a porta 8080 no firewall do Windows se necessário. |

## Funcionalidades

- Login simples por nome (cria o usuário na API se não existir)
- Dashboard com saldo, receitas, despesas e gráfico pizza por categoria
- **CRUD completo de transações**: criar, listar, editar e excluir (toque em um item da lista)
- Categorias de entrada e despesa (+ categorias personalizadas criadas no painel web)
- Feedback via `Toast` em todas as operações
- Dados sincronizados com o backend — alterações feitas no app aparecem no site e vice-versa

## Estrutura

```
app/src/main/java/com/example/financeirogio/
├── MainActivity.java    # telas, formulários e CRUD
├── ApiManager.java      # cliente HTTP da API REST
├── SessionManager.java  # sessão local (id + nome do usuário)
└── PizzaView.java       # gráfico de pizza customizado
```

## API utilizada

| Ação | Endpoint |
|---|---|
| Entrar/criar usuário | `POST /api/usuarios/entrar` |
| Listar transações | `GET /api/transacoes?usuarioId=` |
| Criar transação | `POST /api/transacoes` |
| Editar transação | `PUT /api/transacoes/{id}` |
| Excluir transação | `DELETE /api/transacoes/{id}` |
| Listar categorias | `GET /api/categorias?usuarioId=` |
