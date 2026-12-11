# homemate-backend

HomeMate API and worker: Java 21, Spring Boot, Maven modular monolith (package root `com.homemate`).
This repository also holds the approved project documentation, which is the source of truth for all HomeMate repositories.

## Contents

| Path | Contents |
|---|---|
| `.github/copilot-instructions.md` | Project standards for AI assistants (also loaded by `CLAUDE.md`) |
| `docs/01-product/` | Product requirements (PRD) |
| `docs/02-design/` | UI/UX, brand identity and design system |
| `docs/03-architecture/` | System architecture |
| `docs/04-database/` | Data dictionary, ERD, database notes, `sample/` demo seed |
| `docs/05-api/` | REST API contracts (Step 5, in progress) |
| `src/main/resources/db/migration/` | Flyway migrations V1–V17 (the only copy; Spring Boot loads `classpath:db/migration`) |
| `docker-compose.yml`, `.env.example` | Local PostgreSQL 17 + pgvector and Flyway |

Related repositories: `homemate-mobile` (React Native / Expo) and `homemate-infrastructure` (Terraform). Locally they sit next to this repo in the `HomeMate` workspace folder.

## Local database

```powershell
Copy-Item .env.example .env   # then change the password
docker compose up -d db
docker compose run --rm flyway            # apply migrations
docker compose run --rm flyway validate
```

Demo data (disposable development database only) and details: see [docs/04-database/README.md](docs/04-database/README.md).

Application code is Step 6 (project setup, pending).
