# Wallet System

Spring Boot wallet service supporting user management, wallet funding, withdrawals, transfers, and full transaction history.

## Project name

- `spring.application.name=wallet-system`
- Maven artifact: `wallet-system`
- Base package: `com.threeline.walletsystem`

## Architecture

The service layer is split into three focused components:

| Class | Responsibility |
|-------|---------------|
| `UserService` / `UserServiceImpl` | User CRUD — create a user, look up a user by ID, email uniqueness enforcement |
| `AccountService` / `AccountServiceImpl` | Account lifecycle — create account, fund, withdraw, transfer, balance queries, transaction recording and history |
| `WalletService` / `WalletServiceImpl` | Facade — orchestrates `UserService` and `AccountService` for composite operations; this is the only service the controller depends on |

The controller depends solely on `WalletService`. `WalletService` delegates single-domain operations to the appropriate service and coordinates the two for cross-domain operations (`createUserAndAccount`, `getUserById`).

## Assumptions

- Each user owns exactly one wallet account.
- Email addresses are unique per user. Emails are normalised (trimmed and lower-cased) before persistence.
- Account numbers are generated as unique 10-digit numeric strings.
- Transfers are only allowed when the source account has enough balance.
- Withdrawals are only allowed when the account has enough balance.
- Amounts must be greater than zero.
- Transaction history is paginated (max 100 per page, default 20).
- Every fund, withdrawal, and transfer operation produces an immutable transaction record.
- Transfers produce two transaction records: a `DEBIT` on the source account and a `CREDIT` on the destination account, each carrying the counterparty account number.

## Setup

1. Ensure Java 17+ and Maven are available.
2. From the project root, run:

```bash
mvn spring-boot:run
```

The app starts on `http://localhost:9090`.

## Run tests

```bash
mvn test
```

61 unit tests across three test classes:

| Test class | Tests | What it covers |
|-----------|-------|---------------|
| `UserServiceImplTest` | 12 | User creation (happy path, duplicate email, blank/null inputs, email normalisation), `getUserById` (found, not found, null ID) |
| `AccountServiceImplTest` | 40 | `createAccount`, `fundAccount`, `withdraw`, `transfer`, `getAccount`, `getAccountByUserId`, `getTransactionHistory` (including pagination clamping), `getTransactionByReference` — covering happy paths, all error conditions, and transaction recording |
| `WalletServiceImplTest` | 9 | Facade delegation — verifies `WalletServiceImpl` correctly composes `UserService` and `AccountService` for every endpoint |

## API

### Create user and wallet account

`POST /api/wallets/users`

```json
{
  "name": "Ada Lovelace",
  "email": "ada@example.com"
}
```

Response `201 Created`:

```json
{
  "userId": 1,
  "name": "Ada Lovelace",
  "email": "ada@example.com",
  "accountNumber": "1000000001",
  "balance": 0.00
}
```

---

### Get user by ID

`GET /api/wallets/users/{userId}`

Response `200 OK` — returns the user's account details (same shape as create response).

---

### Get account by account number

`GET /api/wallets/account/{accountNumber}`

Response `200 OK` — returns current balance and account details.

---

### Fund account

`POST /api/wallets/fund`

```json
{
  "accountNumber": "1000000001",
  "amount": 250.00
}
```

Response `200 OK` — returns updated account details. A `CREDIT` transaction is recorded.

---

### Withdraw funds

`POST /api/wallets/withdraw`

```json
{
  "accountNumber": "1000000001",
  "amount": 50.00
}
```

Response `200 OK` — returns updated account details. A `DEBIT` transaction is recorded.
Returns `400 Bad Request` if the account has insufficient balance.

---

### Transfer funds

`POST /api/wallets/transfer`

```json
{
  "fromAccount": "1000000001",
  "toAccount": "1000000002",
  "amount": 50.00
}
```

Response `200 OK` — returns the source account details. A `DEBIT` transaction is recorded on the source account and a `CREDIT` transaction on the destination account, each referencing the counterparty.

---

### Get transaction history

`GET /api/wallets/account/{accountNumber}/transactions?page=0&size=20`

| Query param | Default | Max |
|-------------|---------|-----|
| `page`      | `0`     | —   |
| `size`      | `20`    | `100` |

Response `200 OK`:

```json
[
  {
    "reference": "TXN3F9A1C2D4E5B",
    "type": "DEBIT",
    "amount": 50.00,
    "balanceBefore": 250.00,
    "balanceAfter": 200.00,
    "accountNumber": "1000000001",
    "counterpartyAccount": "1000000002",
    "description": "Transfer to 1000000002",
    "createdAt": "2025-01-15T14:30:00"
  }
]
```

Results are ordered by `createdAt` descending (newest first).

---

### Get transaction by reference

`GET /api/wallets/transactions/{reference}`

Response `200 OK` — returns the single transaction matching the reference.
Returns `404 Not Found` if the reference does not exist.

---

## Error responses

All errors return JSON:

```json
{ "message": "Description of the error" }
```

| HTTP status | When |
|-------------|------|
| `400 Bad Request` | Invalid input or insufficient balance |
| `404 Not Found` | Account, user, or transaction not found |
| `409 Conflict` | Duplicate email on user creation |

## Notes

- H2 in-memory database is used for simplicity. Data is lost on restart.
- The H2 console is available at `/h2-console`.
- Transaction references are unique 15-character strings prefixed with `TXN`.
- The repository does not include a complete Maven wrapper directory, so the commands above use the installed `mvn` executable.
