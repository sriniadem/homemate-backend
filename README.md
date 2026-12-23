# homemate-backend

HomeMate API and worker: Java 21, Spring Boot 4, Maven, Spring Modulith modular monolith (package root `com.homemate`).
This repository also holds the approved project documentation, which is the source of truth for all HomeMate repositories.

## Contents

| Path | Contents |
|---|---|
| `.github/copilot-instructions.md` | Project standards for AI assistants (also loaded by `CLAUDE.md`) |
| `docs/01-product/` | Product requirements (PRD) |
| `docs/02-design/` | UI/UX, brand identity and design system |
| `docs/03-architecture/` | System architecture |
| `docs/04-database/` | Data dictionary, ERD, database notes, `sample/` demo seed |
| `docs/05-api/` | REST API contracts (Step 5, approved) |
| `docs/06-project-setup/` | Step 6 notes (contract code-generation spike) |
| `src/main/java/com/homemate/` | One package per module (user, property, … subscription, plus processing, audit, security, config, common) |
| `src/main/resources/db/migration/` | Flyway migrations V1–V29 (the only copy; Spring Boot loads `classpath:db/migration`) |
| `scripts/` | Local development helpers (Node, no dependencies) |
| `docker-compose.yml`, `.env.example`, `Dockerfile` | Local PostgreSQL 17 + pgvector, Flyway, and the API image |

Related repositories: `homemate-mobile` (React Native / Expo) and `homemate-infrastructure` (Terraform). Locally they sit next to this repo in the `HomeMate` workspace folder.

## Prerequisites

JDK 21 (Temurin), Docker Desktop, Node LTS (for the scripts only). Maven comes with the wrapper (`mvnw`).

## First-time setup

```powershell
node scripts/dev-setup.mjs     # creates .env from .env.example and adds development-only keys
# edit .env: change POSTGRES_PASSWORD
docker compose up -d db
```

`.env` is git-ignored. It holds the local token-signing key pair and the local encryption keys (`DEV_CRYPTO_KEK`). Losing the KEK makes local encrypted data unreadable: reset the local database.

## Run the API

```powershell
./mvnw spring-boot:run -D"spring-boot.run.profiles=local"    # http://localhost:8080, applies pending migrations
# or in a container:
docker compose --profile app up -d --build api
```

The `local` profile reads `.env`, enables Flyway, uses the development JWT issuer and the local crypto provider. The local crypto provider refuses to start under `prod` or `staging` profiles. AWS KMS and Cognito are wired in Step 10.

Call the API with a development access token (it imitates a Cognito access token):

```powershell
$token = node scripts/mint-dev-token.mjs --sub dev-user-1
curl.exe -H "Authorization: Bearer $token" http://localhost:8080/api/v1/...
curl.exe http://localhost:8080/actuator/health
```

## Tests

```powershell
./mvnw verify
```

Needs Docker: integration tests start `pgvector/pgvector:0.8.0-pg17` with Testcontainers, apply all migrations and start the full application with Hibernate `ddl-auto=validate`. Test signing and encryption keys are generated per run; none are committed. The suite covers:

- module boundaries (Spring Modulith) and architecture rules (ArchUnit: crypto APIs only in `security.crypto`, no field injection, controllers never use repositories or entities);
- the error-code enum against the approved contract;
- access-token validation (issuer, expiry, signature, `token_use=access`, app client);
- the response envelope and error mapping;
- field encryption (ADR-018): round trip, AAD binding, tampering, rotation, crypto-shredding, concurrent key creation, and rollback safety.

## Conventions in code

- REST controllers in `com.homemate.*` are served under `/api/v1` automatically.
- Errors: throw `ApiException(ErrorCode, message)`; `GlobalExceptionHandler` writes the envelope. Inaccessible resources are `ApiException.notFound()`.
- Sensitive fields: only `FieldEncryptionService` / `BlindIndexService` (`com.homemate.security.crypto`). Map ciphertext columns as `byte[]` with `@Column(columnDefinition = ColumnTypes.ENCRYPTED_VALUE)`.
- The first encrypted value of a new user or property creates its data key. Do that inside the transaction that inserts the row (V29 defers the owner foreign keys to commit).

## Local database tools

```powershell
docker compose run --rm flyway            # apply migrations without starting the API
docker compose run --rm flyway validate
```

Demo data (disposable development database only) and details: see [docs/04-database/README.md](docs/04-database/README.md).
