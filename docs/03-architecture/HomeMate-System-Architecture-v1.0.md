# HomeMate — System Architecture
Version 1.0 | Approved architecture baseline

## 1. Architecture decisions
Java 21, Spring Boot, Maven, modular monolith; React Native + Expo + TypeScript; PostgreSQL + pgvector, Flyway; Cognito; private S3; SQS; EventBridge Scheduler; OpenAI API; PDFBox and Textract; Expo Notifications; RevenueCat; ECS Fargate, ECR, Terraform, GitHub Actions, CloudWatch/Micrometer, Route 53, ACM, WAF, Secrets Manager and KMS. Proposed AWS region us-east-2. Separate API and worker deployments share codebase and database. No microservices or Redis until measured need.

## 2. System topology
```mermaid
flowchart TD
 M[React Native iOS / Android] --> A[Route 53 / WAF / ALB]
 M --> C[Cognito OAuth PKCE]
 A --> B[Spring Boot API ECS]
 B --> D[(RDS PostgreSQL + pgvector)]
 B --> S[Private S3]
 M -->|Signed upload| S
 B --> O[Transactional outbox]
 O --> Q[SQS + DLQ]
 Q --> W[ECS worker]
 W --> D
 W --> S
 W --> T[Textract / PDFBox]
 W --> L[OpenAI]
 B --> L
 W --> N[Expo push]
 E[EventBridge] --> Q
 R[RevenueCat] --> B
```

## 3. Backend architecture
Repositories: homemate-backend, homemate-mobile, homemate-infrastructure. Package root com.homemate. Modules: user, property, dashboard, appliance, warranty, document, inspection, maintenance, ai, expense, notification, subscription, processing, audit, security, config, common. Each module owns controller, service, repository, entity, DTO, mapper, events and validation. Controllers do not access repositories directly. Application services enforce permissions and transaction boundaries; domain logic owns invariants.
Dependencies: Spring Web, Security, OAuth2 resource server, Data JPA, Validation, Actuator, Cache, PostgreSQL JDBC, Flyway, Spring Modulith, Springdoc, AWS SDK v2, OpenAI Java SDK, PDFBox, MapStruct, Caffeine, Resilience4j, Micrometer, Testcontainers, ArchUnit, WireMock. Select compatible supported versions at setup.
Patterns: repository, DTO, service, strategy/factory for document processors, adapter for external providers, facade for dashboard, domain events, transactional outbox, state machine, specification, builder, circuit breaker, idempotent consumer, optimistic locking. Use @Version and return HTTP 409 on conflicting updates.

## 4. Database
PostgreSQL per environment; UUID IDs, NUMERIC(12,2) money, DATE due dates, TIMESTAMPTZ UTC events, JSONB flexible data. Property membership and property-scoped queries; composite foreign keys for same-property relationships. Index property/date/status, paginate, avoid N+1, use projections and bounded Hikari pools. Flyway owns DDL; Hibernate validates. Step 4 database package is the physical schema authority; PostgreSQL 17 and 1536-dimensional embeddings selected there, runtime validation pending.

## 5. API contracts
Base /api/v1. Resource routes: /users/me, /properties, /properties/{id}/dashboard, /appliances, /home-systems, /warranties, /documents, /inspection-analyses, /maintenance/tasks, /expenses, /ai/conversations (property nested), /notifications, /subscriptions. JSON envelope success/data/error/timestamp; errors include code/message/traceId. HTTP 200/201/202/204/400/401/403/404/409/413/429/500; 204 has no body. Separate event stream for AI. Bean Validation, centralized exception handling, OpenAPI, pagination, correlation IDs, idempotency keys and resource authorization. Detailed contracts deferred to Step 5.

## 6. Mobile architecture
Expo Router auth/onboarding/tabs and feature routes. src/api, components, features, hooks, store, theme, validation, types, utils. Zustand for active property/preferences, TanStack Query for server state, React Hook Form + Zod, secure storage for session credentials. Query keys include property ID; clear sensitive cache on logout/switch as appropriate. Online-first; no full offline sync. EAS builds, TestFlight/Play testing, compatible OTA updates only.

## 7. Security and identity
Cognito authorization code + PKCE, no mobile client secrets. Validate issuer, expiry, token_use, client/audience binding and scopes. Server verifies active membership and operation-specific role; OWNER only for customer MVP, platform ADMIN separate. Subscription entitlements independent. Private subnets, security groups, TLS, WAF, least-privilege IAM, KMS encryption, Secrets Manager, redacted logs. Parameterized SQL, outbound allowlists against SSRF, upload quarantine and malware scanning, rate limits, dependency scanning. No arbitrary model SQL or tool access. Treat uploaded text as untrusted. Account deletion coordinates Cognito, DB, S3 versions, embeddings, conversations, queues, devices and backup retention. Verify provider privacy terms before launch.

### 7.1 Field-level encryption (ADR-018, approved 2026-12-11, scope and mechanism revised 2026-12-11)
All sensitive data is encrypted by the application before storage, on top of RDS/S3 storage encryption. Uploaded files remain protected by S3 SSE-KMS.
- **Scope (V19).** Encrypted: user email and display name; property name, address lines 1–2, ZIP code, purchase price; appliance serial number and notes; home system notes; warranty policy number; document title; inspection finding title, description, source excerpt, recommendation, confirmed data; maintenance task description and history notes; document chunk text; AI conversation title, message content and sources, action payload; expense vendor and description; notification body; device push token; subscription webhook payloads; stored idempotency responses. Plaintext by design: identifiers, enums, dates, amounts used in totals, city and state (climate rules), names/titles/brands/models of items and tasks, and embedding vectors. Job, outbox and audit payloads carry IDs only, never sensitive values. Database column convention: `<name>_encrypted` of domain `encrypted_value`.
- **Single component.** `com.homemate.security.crypto.FieldEncryptionService` (`encrypt(plaintext, context)` / `decrypt(ciphertext, context)`) is the only code that encrypts or decrypts. Entities use it through JPA `AttributeConverter`s or explicit service calls; an ArchUnit rule forbids `javax.crypto`, KMS and key-material APIs anywhere else.
- **Envelope encryption with scoped data keys.** Each user (USER scope) and each property (PROPERTY scope) has its own 256-bit data key, generated by KMS and stored only in wrapped form in `data_keys`. The key encryption key is a customer-managed KMS key (`alias/homemate-field-encryption`, automatic rotation); wrap/unwrap uses KMS encryption context `{scope_type, scope_id, key_version}`. Property-scoped tables use the property key; users, devices, notifications, subscription events and idempotency records use the user key.
- **Format and binding.** Value = `0x01` (format version) ‖ data key id (16 bytes) ‖ random 96-bit nonce ‖ AES-256-GCM ciphertext and 128-bit tag, stored as `bytea`. AAD = header ‖ table ‖ column ‖ row id, so a value copied to another row or column fails to decrypt. Row IDs are generated in the application before insert. The database domain rejects values not in this format (guards against accidental plaintext).
- **Key cache.** Unwrapped data keys are cached in memory per API/worker task for at most 5 minutes with a bounded size, so a page of records costs at most one KMS call per scope. Keys are never logged or serialized.
- **Rotation.** A new key version becomes ACTIVE for writes; older versions are RETIRED (decrypt only) and a background job re-encrypts their values. Rotate a scope's key before 2^32 encryptions (far above expected per-property volume).
- **Crypto-shredding.** Account deletion destroys the user's key and the keys of properties the user solely owns (status DESTROYED, wrapped key removed). Encrypted values become unreadable immediately in the live database, replicas and exports; database backups taken before deletion still contain the wrapped key, so those values become unrecoverable when the backups expire (14-day retention). Plaintext columns and S3 objects are deleted by the deletion workflow as before.
- **Blind index.** Where uniqueness or exact lookup is required on an encrypted value (device push token), store HMAC-SHA-256 computed with a separate KMS HMAC key (`alias/homemate-blind-index`) through the same service.
- **When to decrypt.** Only to return values to their owner, or when the system must use them: sending a notification, assembling context for a consented AI feature, or an authorized download. Personal identifiers (email, names, address lines, ZIP, serial and policy numbers) are never sent to AI providers; document, finding and conversation content is sent to OpenAI only for AI features the user consented to. Plaintext is never logged or placed in shared caches, events, outbox or audit payloads. A decryption failure returns `500 INTERNAL_ERROR`, raises an alert and never returns ciphertext.
- **Search and sorting.** Encrypted fields are not indexed, searched or sorted in SQL. Sorting by property name and searching document titles happen in the application after decryption (bounded per user/property). Support lookup by email goes through Cognito (email → `sub`).
- **Access.** Runtime role: `kms:GenerateDataKey`, `kms:Decrypt` on the field key and `kms:GenerateMac`, `kms:VerifyMac` on the blind-index key; the migration role has none. KMS use is audited in CloudTrail.
- **Local and test.** A local-only key encryption key and HMAC key from `.env`; never deployed. Demo data is created by the application's development seeder so that it is real ciphertext.
- **Email source.** A Cognito pre-token-generation trigger adds the verified `email` claim to the access token; the API encrypts and stores it at registration and refreshes it when the claim changes. Cognito remains the identity system of record for email.

## 8. Document pipeline
Authorize upload and reserve allowance → unique short-lived signed request → private quarantine S3 → verify bytes/type/key → scan → register clean version → optional consented AI job. Keys use property/document UUIDs, not names or addresses. Authorized signed download only. Lifecycle cleanup and audit; delete derived content with source. Malware scanning implementation pending.

## 9. AI architecture
Inspection: PDFBox text or Textract OCR → page-preserving normalization → structured extraction → schema and citation validation → pending findings → homeowner accept/edit/reject → approved facts/tasks. Persist model/prompt versions and source page/excerpt. Never invent missing details.
Assistant: authorize active property → route intent → structured SQL facts, authorized document retrieval and curated maintenance guidance → bounded context → OpenAI → validate sources/safety/actions → answer. Structured facts take precedence. Embeddings: 500–800 token chunks, 75–100 overlap, 5–10 retrieved chunks; tune with evaluation. Chunk text is encrypted (ADR-018), so retrieval is vector search filtered by property, model and current clean version, followed by in-application decryption of the top candidates (about 30) and keyword re-ranking to the final 5–10. Embedding vectors stay plaintext and may reveal some semantic content (accepted residual risk). Index current clean document versions only. Suggested actions use allowlisted types, expiring action IDs and explicit confirmation; recheck permission and quota before executing. Escalate gas/electrical/fire/structural hazards. Limit tokens, history, duplicate analyses, per-user/global spend; atomic usage reservations. Provider adapter permits model changes.

## 10. Async processing and maintenance
Queues: document scan, processing, inspection analysis, embedding, notification, deletion; DLQs. Persist job and outbox event in same transaction; publisher sends to SQS; worker checks idempotency, saves result, acknowledges. At-least-once delivery, retry with backoff/jitter, visibility extensions, stale-job recovery, checkpoints and cancellation. No critical in-memory @Async jobs. Job states QUEUED/PROCESSING/COMPLETED/FAILED/CANCELLED; a retry is a QUEUED job with attempts > 0 and a future next_attempt_at (no separate RETRY status). Inspection analyses add VALIDATING between PROCESSING and COMPLETED for schema and citation validation.
Maintenance rules use property age/type, equipment, climate, manufacturer guidance and findings. User approves suggestions; recurrence computed in Java. EventBridge evaluates reminders every 15 min, warranties and recurrence daily, stale jobs every 15 min, cleanup and subscription reconciliation daily. Deduplication keys prevent duplicate notification records.

## 11. Billing and caching
RevenueCat integrates Apple/Google purchases; authenticated webhook, verify current entitlement, idempotent processing, reconcile daily. Backend enforces limits and reserves usage atomically; release failed/expired reservations. Storage quota uses usage_type STORAGE_BYTES on a fixed non-resetting period: reserve at upload authorization, commit when the version is clean, decrement on deletion; AI and inspection quotas use monthly periods. Caffeine for bounded reference data (24h), plan definitions (15m), dashboard (30s); scope by property and invalidate after writes. Avoid shared sensitive content caches and long-lived authorization caching. Redis deferred.

## 12. AWS infrastructure and sizing
VPC across two AZs, public ALB with ACM/WAF, private ECS API/worker subnets with controlled outbound connectivity, isolated RDS subnets. S3, SQS, EventBridge, Cognito, Textract, SES, ECR, CloudWatch, KMS, Secrets Manager, IAM, Route 53. Separate production account; local Docker, development, staging, production. Initial API 2 tasks × 0.5 vCPU/1 GB, worker 1 × 1 vCPU/2 GB, small RDS 20 GB autoscaling; API scale 2–6, worker 1–5. Lean beta may use single-AZ RDS; broader production Multi-AZ. Benchmark JVM and DB before launch. Hikari initial max 10/min 2, 5s timeout; total connections across tasks bounded. Benchmark Java 21 virtual threads; external concurrency limits still required.

## 13. Reliability and observability
Targets: API read p95 <500ms, write/dashboard <1s, AI initiation <5s, typical completion <20s, inspection <5min, 100 concurrent active users, 99.9% monthly availability. Targets not verified. Structured logs with trace ID, operation, duration, status; no secrets or document text. Alerts: 5xx >2%/5min, p95 >1s/5min, DB CPU >80%/10min, storage <20%, oldest queue >5min, any DLQ, AI failures >5% meaningful sample, restarts and spending thresholds. Core app survives AI outage. RPO 24h or better, RTO 4h, 14-day backups, PITR, controlled S3 versioning, restore drills and runbooks.

## 14. Testing and deployment
JUnit 5, Mockito, Testcontainers, MockMvc/REST Assured, WireMock, ArchUnit/Modulith, LocalStack where suitable, Jest/RNTL, Maestro, k6, OWASP ZAP and AI evaluation dataset. Test isolation, duplicate jobs, locking, recurrence, malicious files, injection, quotas, expired entitlements, webhook replay, interrupted uploads and restore. Proposed 80% business logic coverage plus critical scenario tests.
Protected main, short-lived branches, PR review. GitHub Actions: build/test/scan → immutable image SHA → ECR → dev smoke → staging E2E/migration validation → manual prod gate → controlled Flyway migration → ECS rolling deploy → smoke/monitor/rollback. OIDC AWS federation. Separate migration/runtime DB roles; expand-contract schema changes; previous image rollback. Terraform manages infrastructure. Mobile EAS internal builds → TestFlight/Play testing → store release.

## 15. Costs and future growth
Illustrative lean beta $100–250/month, HA $250–600+/month, excluding AI/OCR, separate environments and fees. Example $280 infrastructure: ECS 65, RDS 85, ALB/WAF 35, networking 45, S3 10, monitoring 20, auth/messaging 10, miscellaneous 10. Not live quotations. Scale API and worker independently; add distributed cache, DB upgrades/read replicas or extract AI service only when measured demand warrants. Future household sharing, landlord/renter roles, marketplace, smart-home and bank adapters are not MVP implementation.

## 16. Architecture decision register
ADR-001 modular monolith; 002 Java 21; 003 PostgreSQL/pgvector; 004 Cognito; 005 private S3; 006 SQS; 007 outbox; 008 React Native/Expo; 009 property-aware RAG; 010 confirmed AI actions; 011 RevenueCat; 012 ECS; 013 Terraform; 014 GitHub Actions; 015 defer Redis; 016 property isolation; 017 online-first; 018 centralized application-level field encryption with per-user/per-property data keys (section 7.1).

## 17. Open decisions and implementation status
Exact dependency versions, model selection, live AWS pricing, malware scanning, retention, egress design, capacity and security testing pending. Architecture approved as design, not deployed or production-certified. This is a consolidated Markdown reconstruction of the approved architecture, with Step 4 schema decisions referenced explicitly.
