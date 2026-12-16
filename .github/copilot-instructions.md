# HomeMate — Claude Instructions

## Project overview

HomeMate is an AI-powered residential property management application designed for homeowners in the United States.

The MVP exclusively targets homeowners and property owners. Do not implement tenant management, rental management or landlord-specific functionality.

## Source of truth

Before implementing any feature, consult the relevant documents:

- `docs/01-product/` — Product requirements
- `docs/02-design/` — UI/UX and brand identity
- `docs/03-architecture/` — System architecture
- `docs/04-database/` — Database schema documentation
- `src/main/resources/db/migration/` — Flyway migrations (authoritative SQL)
- `docs/05-api/` — REST API contracts, once available

These documents live in the `homemate-backend` repository and are the source of truth for `homemate-mobile` and `homemate-infrastructure` as well.

Do not modify approved requirements or architectural decisions without explicit approval.

If documents contain conflicting requirements, identify the conflict and request clarification.

## Approved MVP modules

1. User management
2. Property management
3. Home dashboard
4. Appliance management
5. Warranty management
6. Document vault
7. AI inspection analysis
8. Maintenance management
9. HomeMate AI assistant
10. Expense management
11. Notifications
12. Subscriptions

## Backend technology

- Java 21
- Spring Boot
- Maven
- Spring Security
- Spring Data JPA
- Spring Modulith
- PostgreSQL 17
- pgvector
- Flyway
- MapStruct
- JUnit 5
- Mockito
- Testcontainers

## Frontend technology

- React Native
- Expo
- TypeScript
- Expo Router
- TanStack Query
- Zustand
- React Hook Form
- Zod

## Infrastructure

- AWS ECS Fargate
- Amazon RDS
- Amazon S3
- AWS Cognito
- Amazon SQS
- Amazon EventBridge
- Amazon Textract
- AWS Secrets Manager
- Amazon CloudWatch
- Terraform
- Docker
- GitHub Actions

## External integrations

- OpenAI API
- RevenueCat
- Expo Notifications

## Architecture standards

- Follow modular monolith architecture.
- Organize backend packages by business domain.
- Maintain strict module boundaries.
- Use constructor-based dependency injection.
- Separate controllers, services, repositories, entities and DTOs.
- Use transactional outbox for reliable asynchronous processing.
- Use optimistic locking for mutable business records.
- Use adapters for external integrations.
- Use Flyway for all database schema changes.
- Never automatically modify the production database using Hibernate.
- Use REST APIs under `/api/v1`.

## Security standards

- Validate authentication using Cognito JWT access tokens.
- Enforce property-level authorization for every property-specific operation.
- Prevent cross-property data leakage.
- Never expose JPA entities directly through REST APIs.
- Never hardcode credentials.
- Never log access tokens or sensitive customer documents.
- Validate all incoming requests.
- Protect against SSRF, SQL injection and prompt injection.
- Enforce subscription limits on the backend.
- Require explicit user confirmation before executing AI-suggested actions.
- Encrypt all sensitive data listed in architecture section 7.1 (ADR-018) only through the central FieldEncryptionService, using per-user and per-property data keys; never use crypto or KMS APIs elsewhere. Decrypt only to return values to their owner or when the system must use them; never log or cache plaintext or put it in events. Never send personal identifiers to AI providers; send document and conversation content only for AI features the user consented to.

## Database standards

- Use UUID primary keys.
- Use snake_case database naming.
- Use BigDecimal for monetary values.
- Store system timestamps in UTC.
- Use LocalDate for property-local maintenance dates.
- Use composite foreign keys for property-scoped relationships.
- Use pagination for collection endpoints.
- Avoid N+1 queries.
- Use bounded database connection pools.

## Code quality

- Generate maintainable, production-oriented code.
- Avoid unnecessary complexity.
- Avoid deprecated APIs.
- Include exception handling and structured logging.
- Include unit and integration tests.
- Document important architectural decisions.
- Do not claim tests passed unless they were actually executed.

## Development workflow

Before implementing a feature:

1. Read the applicable approved documentation.
2. Identify relevant business requirements.
3. Identify affected modules and database tables.
4. Propose an implementation plan.
5. Identify security and validation requirements.
6. Implement the approved changes.
7. Create and execute applicable tests.
8. Update relevant documentation.

## Current project status

- Step 1: Product requirements — Approved
- Step 2: UI/UX and brand identity — Approved
- Step 3: System architecture — Approved
- Step 4: Database design — Created and validated locally (PostgreSQL 17 + pgvector: migrate, validate, demo seed, constraint checks); load and concurrency testing pending
- Step 5: REST API contracts — In progress (slices 1–9 approved: users, properties, appliances, home systems, warranties, document vault, AI inspection analysis, maintenance, AI assistant, expenses, notifications, subscriptions)
- Step 6: Project setup — Pending
- Step 7: Backend implementation — Pending
- Step 8: Mobile implementation — Pending
- Step 9: AI integration — Pending
- Step 10: AWS infrastructure — Pending
- Step 11: Testing and beta — Pending
- Step 12: Production launch — Pending

Do not proceed to an unapproved implementation milestone automatically.
