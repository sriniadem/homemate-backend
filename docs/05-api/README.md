# HomeMate REST API contracts — Step 5

Status: **Step 5 approved (2026-12-16): slices 1–10 cover all 12 MVP modules.** Machine-readable contract: [openapi.yaml](openapi.yaml) (OpenAPI 3.1).

| Slice | Module | Status |
|---|---|---|
| 1 | FR-01 User management, FR-02 Property management | Approved 2026-12-11 |
| 2 | FR-04 Appliances and home systems, FR-05 Warranties | Approved 2026-12-11 — section 12 |
| 3 | FR-06 Document vault | Approved 2026-12-11 — section 13 |
| 4 | FR-07 AI inspection analysis | Approved 2026-12-11 — section 14 |
| 5 | FR-08 Maintenance | Approved 2026-12-11 — section 15 |
| 6 | FR-09 AI assistant | Approved 2026-12-11 — section 16 |
| 7 | FR-10 Expenses | Approved 2026-12-11 — section 17 |
| 8 | FR-11 Notifications | Approved 2026-12-16 — section 18 |
| 9 | FR-12 Subscriptions | Approved 2026-12-16 — section 19 |
| 10 | FR-03 Dashboard | Approved 2026-12-16 — section 20 |

The conventions below apply to every module. Later slices add paths to `openapi.yaml` and reuse its shared components.

## 1. Basics

- Base path `/api/v1`. JSON only (`application/json`, UTF-8). Field names are camelCase; enum values are UPPER_SNAKE_CASE, matching the database.
- IDs are UUIDs. Timestamps are ISO-8601 UTC with `Z` (`2026-12-11T15:04:05Z`). Property-local dates (due dates, purchase dates) are `YYYY-MM-DD` with no time zone.
- **Money is a decimal string**, never a JSON number (`"325000.00"`), with a separate ISO 4217 `currency` field. MVP accepts `USD` only. The backend uses `BigDecimal`.
- Unknown request fields are rejected (`400 VALIDATION_FAILED`) so client typos surface early.
- **Property-scoped resources are nested under their property**: `/properties/{propertyId}/<resource>[/{id}]`. The server checks active membership on `propertyId` and looks the child up by `(propertyId, id)`, so a child ID from another property is simply `404`. User-scoped resources stay under `/users/me`.
- References to other records in a request body (e.g. `homeSystemId`, `documentId`) must belong to the same property; otherwise `400 VALIDATION_FAILED` with field detail code `REFERENCE_NOT_FOUND`, never revealing whether the ID exists elsewhere.
- Writes to an archived property return `409 PROPERTY_ARCHIVED`; writes to a retired appliance or archived home system return `409 ITEM_RETIRED`.
- Sensitive fields (architecture section 7.1, ADR-018) are encrypted at rest and returned decrypted only to their owner. Contracts are unaffected, but list endpoints do not offer server-side filtering on encrypted fields; any sort or search on them (e.g. property name) is performed by the API after decryption within the caller's own bounded data.

## 2. Authentication and authorization

- `Authorization: Bearer <Cognito access token>`. The API validates signature (JWKS), issuer, expiry, `token_use=access`, `client_id` and scopes. ID tokens are rejected.
- Sign-up, sign-in, sign-out and password recovery happen directly with Cognito (hosted UI / PKCE), not through this API.
- A HomeMate user is identified by token `iss` + `sub`. After first sign-in the app calls `GET /users/me`; `404 USER_NOT_REGISTERED` routes to profile setup, which calls `POST /users/me`.
- Every property-scoped request rechecks an active OWNER membership. A property that does not exist **or** that the caller cannot access returns `404 NOT_FOUND`, so IDs reveal nothing.
- Users in `DELETING` or `DISABLED` status get `403 ACCOUNT_DELETING` / `403 ACCOUNT_DISABLED` on everything except `GET /users/me`.

## 3. Response envelope

Every response body except `204` uses one envelope:

```json
{ "success": true,  "data": { ... }, "error": null, "timestamp": "2026-12-11T15:04:05Z" }
{ "success": false, "data": null,    "error": { "code": "VALIDATION_FAILED", "message": "...", "traceId": "7f3c...", "details": [ ... ] }, "timestamp": "..." }
```

- `error.code` is stable and machine-readable; the app branches on it. `error.message` is safe to display and never contains stack traces, SQL or document text.
- `error.details` lists field errors (`field`, `code`, `message`); `field` is a JSON path such as `address.postalCode`.
- `error.planLimit` (`feature`, `planCode`, `limit`, `used`) accompanies `PLAN_LIMIT_REACHED` so the app can open the paywall.
- Every response carries `X-Trace-Id`. Clients may send `X-Request-Id`; it is logged with the trace.

## 4. Status codes and error codes

| HTTP | Codes | Meaning |
|---|---|---|
| 200 / 201 / 202 / 204 | — | OK / created (with `Location`) / accepted for async work / no body |
| 400 | `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `PRECONDITION_MISSING`, `CONSENT_REQUIRED`, `POLICY_VERSION_MISMATCH` | Invalid input; missing `If-Match` or `Idempotency-Key` is `PRECONDITION_MISSING` |
| 401 | `UNAUTHENTICATED` | Missing, expired or invalid token; app refreshes the session or signs in again |
| 403 | `ACCOUNT_DELETING`, `ACCOUNT_DISABLED`, `REAUTHENTICATION_REQUIRED`, `PLAN_LIMIT_REACHED` | Authenticated but not allowed |
| 404 | `NOT_FOUND`, `USER_NOT_REGISTERED` | Missing or not accessible |
| 409 | `VERSION_CONFLICT`, `IDEMPOTENCY_KEY_REUSED`, `IDEMPOTENCY_REQUEST_IN_PROGRESS`, `PROPERTY_ARCHIVED`, `ITEM_RETIRED` | State conflict |
| 413 | `PAYLOAD_TOO_LARGE` | Body over limit (default 1 MB for JSON) |
| 429 | `RATE_LIMITED` | With `Retry-After` |
| 500 | `INTERNAL_ERROR` | Unexpected; quote `traceId` to support |

The approved status set has no 402/412/428; plan limits use 403 and version conflicts use 409, as the architecture specifies.

## 5. Optimistic concurrency

- Mutable resources return `version` in the body and the same value as `ETag` (`"3"`).
- `PATCH`, archive/restore and other state changes **require** `If-Match: "<version>"`. Missing → `400 PRECONDITION_MISSING`; stale → `409 VERSION_CONFLICT` (the app re-reads, shows the latest data and lets the user retry).

## 6. Partial updates

`PATCH` uses JSON merge-patch semantics with `application/json`: omitted fields are unchanged, `null` clears an optional field, and required fields may not be set to `null`. At least one field must be present.

## 7. Idempotency

- `POST` endpoints that create resources require `Idempotency-Key: <uuid>`, generated once per user action and reused on retries.
- Stored per user + operation for 24 hours with a hash of the request (table `idempotency_keys`). Same key + same body → original status and body replayed. Same key + different body → `409 IDEMPOTENCY_KEY_REUSED`. Original still running → `409 IDEMPOTENCY_REQUEST_IN_PROGRESS`.
- Naturally idempotent actions (registration per identity, archive, restore, account deletion) do not need the header.

## 8. Pagination

- Collections take `page` (zero-based, default 0) and `size` (1–100, default 20) and return `data.items` plus `data.page` (`number`, `size`, `totalElements`, `totalPages`).
- Each endpoint documents its fixed sort order. Feeds that grow quickly (notifications, AI messages) may use cursor pagination in later slices; that will be stated per endpoint.

## 9. Rate limiting and size limits

Per-user and per-IP limits are enforced at WAF and in the API; the exact numbers are configuration, not contract. JSON bodies are capped at 1 MB; file uploads go directly to S3 through signed URLs (FR-06) and never through JSON.

## 10. Slice 1 endpoints

| Method | Path | Purpose | Notes |
|---|---|---|---|
| GET | `/users/me` | Current profile | 404 `USER_NOT_REGISTERED` before registration |
| POST | `/users/me` | Register | Creates user, preferences, notification preferences, FREE subscription, consents in one transaction; idempotent per identity |
| PATCH | `/users/me` | Update display name | `If-Match` |
| GET / PATCH | `/users/me/preferences` | Locale, timezone, theme | `If-Match` on PATCH |
| GET / POST | `/users/me/consents` | Latest consent per purpose / grant or withdraw | Append-only history |
| POST | `/users/me/deletion` | Request account deletion | `202`; needs sign-in within 5 minutes |
| GET / POST | `/properties` | List owned properties / create | Create needs `Idempotency-Key`; plan limit checked |
| GET / PATCH | `/properties/{propertyId}` | Read / update | `If-Match` on PATCH; archived is read-only |
| POST | `/properties/{propertyId}/archive` | Archive | `If-Match` |
| POST | `/properties/{propertyId}/restore` | Restore | `If-Match`; plan limit re-checked |

Active-property switching is client state (Zustand) and needs no endpoint. Notification preferences and push devices are in the FR-11 slice; dashboard is FR-03.

### Validation rules (FR-02)

| Field | Rule |
|---|---|
| `name` | Required, trimmed, 1–80 characters |
| `propertyType` | `SINGLE_FAMILY`, `CONDO`, `TOWNHOUSE`, `MULTIFAMILY`, `OTHER` |
| `timezone` | Required, valid IANA zone |
| `address` | Optional; if any field is given, `line1`, `city`, `region` (USPS code) and `postalCode` (ZIP or ZIP+4) are required; `country` = `US` |
| `yearBuilt` | 1600 to current year + 2 |
| `squareFeet` | 1–100,000 |
| `purchaseDate` | Not in the future |
| `purchasePrice` | Money string, ≥ 0 |

## 11. Decisions (approved 2026-12-11)

1. **Archived properties and the plan limit.** Only non-archived properties count toward `PROPERTIES`; archived properties are read-only; restore re-checks the limit.
2. **User email.** A Cognito pre-token-generation trigger adds the verified `email` claim to the access token. The API stores it **encrypted** through the central FieldEncryptionService (ADR-018, architecture section 7.1) and decrypts it only to return it to its owner. Email is never logged, cached, put in events or sent to AI providers.
3. **US-only addresses, USD-only money and en-US-only locale** for the MVP. They are enum values, so widening later is non-breaking for clients that treat them as open.
4. **Plan limits** return `403 PLAN_LIMIT_REACHED` within the approved status set.
5. **Registration replay** returns `200` with the existing user and ignores the body.

## 12. Slice 2 — FR-04 appliances and home systems, FR-05 warranties (approved 2026-12-11)

| Method | Path | Purpose | Notes |
|---|---|---|---|
| GET / POST | `/properties/{propertyId}/appliances` | List / add | Filters `includeRetired`, `category`, `homeSystemId`, `q` (name, brand, model); create needs `Idempotency-Key`; APPLIANCES plan limit |
| GET / PATCH | `/properties/{propertyId}/appliances/{applianceId}` | Read / update | Retired is read-only |
| POST | `.../appliances/{applianceId}/retire` · `/reinstate` | Retire / reinstate | `If-Match`; reinstate re-checks the plan limit |
| GET / POST | `/properties/{propertyId}/home-systems` | List / add | Filters `includeArchived`, `category`; no plan limit |
| GET / PATCH | `/properties/{propertyId}/home-systems/{homeSystemId}` | Read / update | Archived is read-only |
| POST | `.../home-systems/{homeSystemId}/archive` · `/restore` | Archive / restore | `If-Match`; links are kept |
| GET / POST | `/properties/{propertyId}/warranties` | List / add | Filters `status` (repeatable), `applianceId`, `homeSystemId`; sorted by expiry, unknown last |
| GET / PATCH / DELETE | `/properties/{propertyId}/warranties/{warrantyId}` | Read / update / delete | Delete cancels pending expiry reminders; linked document is kept |

Appliance "service history" is served by the maintenance module (FR-08) filtered by `applianceId`; it is not duplicated here.

### Validation rules

| Field | Rule |
|---|---|
| Appliance `name` / home system `name` | Required, 1–80 characters |
| `category` | Enum (`ApplianceCategory`, `HomeSystemCategory`); the database column stays free text so categories can be added without a migration |
| `brand`, `model`, `serialNumber` | Optional, 1–80 characters; serial number encrypted |
| `purchasedOn`, `installedOn` | Optional; not in the future (property time zone) |
| `purchasePrice` | Optional money string ≥ 0, in the property's currency |
| `notes` | Optional, 1–2000 characters; encrypted |
| `homeSystemId` (appliance) | Same property, not archived |
| Warranty `coveredItem` | Exactly one appliance or home system of the same property; not retired/archived when creating or moving |
| `provider` | Required, 1–120 characters |
| `policyNumber` | Optional, 1–80 characters; encrypted |
| `startsOn`, `expiresOn` | Optional; `expiresOn` ≥ `startsOn` (`DATE_ORDER`); unknown expiry allowed |
| `coverage` | Optional, 1–2000 characters |
| `documentId` | Same property, not deleted |

### Warranty status (computed, property time zone)

`UPCOMING` (starts after today) · `ACTIVE` · `EXPIRING_SOON` (expires within 30 days) · `EXPIRED` · `UNKNOWN` (no expiry date). The Warranties screen groups Active (`UPCOMING` + `ACTIVE`), Expiring, Expired and Unknown. `daysUntilExpiry` supports badges and sorting.

### Decisions (approved 2026-12-11)

1. **Manuals.** V20 adds optional `documents.appliance_id` / `home_system_id` (same-property composite foreign keys, at most one item per document). The FR-06 document API (slice 3) will accept and filter by them, so manuals and receipts can be attached to an item and listed on its detail screen.
2. **APPLIANCES plan limit** counts non-retired appliances across all properties the user owns.
3. **"Expiring soon" window** is 30 days; FR-11 warranty reminders use the same window.
4. **No delete** for appliances and home systems (retire/archive only); warranties can be deleted.
5. **Category lists** as defined in `ApplianceCategory` and `HomeSystemCategory`.
## 13. Slice 3 — FR-06 document vault (approved 2026-12-11)

### Upload flow

```mermaid
sequenceDiagram
    participant App
    participant API
    participant S3 as S3 (private quarantine)
    participant Worker
    App->>API: POST /documents {title, category, item link}
    API-->>App: 201 document (AWAITING_UPLOAD)
    App->>API: POST /documents/{id}/uploads {contentType, byteSize, sha256}
    Note over API: check membership, type, 50 MB, reserve STORAGE_BYTES
    API-->>App: 201 upload (PENDING) + signed PUT instructions (15 min)
    App->>S3: PUT file with returned headers (type, length, SHA-256 enforced)
    App->>API: POST /uploads/{uploadId}/complete
    Note over API: object exists, size and checksum match → UPLOADED → queue scan
    API-->>App: 202 upload (SCANNING)
    Worker->>S3: verify real file type, malware scan
    alt clean
        Worker->>API: register version n, commit reservation, move file out of quarantine
    else rejected
        Worker->>API: REJECTED + reason, destroy file, release reservation
    end
    App->>API: GET /uploads/{uploadId} (poll) or GET /documents/{id}
```

A new version of an existing document uses the same upload steps against that document. Uploads not sent within 15 minutes become `EXPIRED` and release their reservation; documents that never get a clean version are removed after 24 hours.

### Endpoints

| Method | Path (under `/properties/{propertyId}`) | Purpose | Notes |
|---|---|---|---|
| GET / POST | `/documents` | List / create metadata | Filters `category`, `applianceId`, `homeSystemId`, `status`, `q` (title); create needs `Idempotency-Key` |
| GET / PATCH / DELETE | `/documents/{documentId}` | Read / edit / delete | Delete returns `202` and purges everything derived from the document |
| POST | `/documents/{documentId}/uploads` | Request signed upload | `Idempotency-Key`; quota reserved; `413` over 50 MB |
| GET / DELETE | `/documents/{documentId}/uploads/{uploadId}` | Status / cancel | Cancel only while `PENDING` |
| POST | `/documents/{documentId}/uploads/{uploadId}/complete` | Start verification | `202`; idempotent |
| GET | `/documents/{documentId}/versions` | Clean versions | Newest first |
| POST | `/documents/{documentId}/versions/{versionId}/download-url` | 5-minute signed link | `INLINE` preview or `ATTACHMENT`; audited; `Cache-Control: no-store` |

"Analyze" on the document detail screen belongs to FR-07 (slice 4).

### Rules

| Topic | Rule |
|---|---|
| File types | PDF, JPEG, PNG; declared type is checked against the real bytes after upload (`TYPE_MISMATCH`). The app converts HEIC photos to JPEG |
| Size | 1 byte – 50 MB per file |
| Integrity | App sends SHA-256; storage rejects a different file; the worker re-verifies |
| Storage quota | Reserve declared size at upload request; commit on `CLEAN`; release on reject, expiry or cancel; decrement on document deletion |
| Storage location | Object keys use property, document and upload UUIDs only; files never touch a public bucket; quarantine and clean areas are separate |
| Download | Only clean versions of non-deleted documents, after a fresh membership check; links last 5 minutes |
| Title | 1–120 characters, encrypted; search by title happens after decryption within the property |
| Item link | Optional appliance or home system of the same property, at most one |
| Archived property | Downloads allowed; create, upload, edit and delete return `409 PROPERTY_ARCHIVED` |

### Decisions (approved 2026-12-11)

1. **Schema change V21** (applied): uploads get `document_id` (same-property foreign key), `expected_sha256` and `rejection_reason`, plus a `CANCELLED` status.
2. **Two-step create** (metadata first, then upload) instead of one call. It gives every upload a target document, lets the vault show "processing/failed" rows, and makes "new version" the same flow.
3. **Deletion semantics.** Draft: immediate hide, then asynchronous purge of all file versions, chunks, embeddings, analyses and findings; warranties and expenses are unlinked; tasks created from findings are kept but lose the link. Hard delete of the rows after purge.
4. **No per-version delete or "restore older version"** in the MVP; deleting removes the whole document.
5. **Previews through short-lived signed links** (5 minutes) rather than streaming files through the API.
6. **Malware scanner choice** remains open (architecture section 8); the contract does not depend on it.
## 14. Slice 4 — FR-07 AI inspection analysis (approved 2026-12-11)

### Flow

```mermaid
sequenceDiagram
    participant App
    participant API
    participant Worker
    participant AI as Textract + OpenAI
    App->>API: POST /inspection-analyses {documentId}
    Note over API: INSPECTION document, clean version, AI consent, no live analysis, reserve 1 monthly unit
    API-->>App: 202 analysis (QUEUED)
    Worker->>AI: extract text (≤150 pages), then structured findings (no personal identifiers sent)
    Note over Worker: PROCESSING → VALIDATING: schema check, every page/excerpt verified against the extracted text
    alt valid
        Worker->>API: store findings (encrypted), COMPLETED, charge the unit, push notification
    else failed or cancelled
        Worker->>API: FAILED + errorCode or CANCELLED, release the unit
    end
    App->>API: GET /inspection-analyses/{id} (poll) → GET /findings
    App->>API: POST /findings/{id}/review {ACCEPT + edits | REJECT}
    App->>API: POST /inspection-analyses/{id}/tasks {items}
```

### Endpoints

| Method | Path (under `/properties/{propertyId}`) | Purpose | Notes |
|---|---|---|---|
| GET / POST | `/inspection-analyses` | List / start | Filters `documentId`, `status`; start needs `Idempotency-Key`, returns `202` |
| GET | `/inspection-analyses/{analysisId}` | Status, attempt, failure, finding counts | Poll every 5–10 s while running |
| POST | `/inspection-analyses/{analysisId}/retry` | Retry a retryable failure | `If-Match`; at most 3 attempts |
| POST | `/inspection-analyses/{analysisId}/cancel` | Cancel while running | `If-Match`; idempotent |
| GET | `/inspection-analyses/{analysisId}/findings` | Review list | Filters `severity`, `reviewStatus`, `category`; most severe first |
| GET | `/inspection-analyses/{analysisId}/findings/{findingId}` | Finding detail | Original AI text, citation, confirmed edits |
| POST | `/inspection-analyses/{analysisId}/findings/{findingId}/review` | Accept (with edits) or reject | `If-Match` |
| POST | `/inspection-analyses/{analysisId}/tasks` | Create maintenance tasks from accepted findings | `Idempotency-Key`; all-or-nothing; `201` |

### Rules

| Topic | Rule |
|---|---|
| Eligible input | A non-deleted `INSPECTION` document of the property with a clean version; default is the current version |
| Consent | `AI_DOCUMENT_PROCESSING` required (`403 AI_CONSENT_REQUIRED`); withdrawing it cancels queued and running analyses |
| Quota | `INSPECTION_ANALYSES_MONTHLY`: one unit reserved at start, charged on `COMPLETED`, released on failure or cancel; month boundaries follow the user's time zone. Free plan has 0 (`403 PLAN_LIMIT_REACHED`) |
| One live analysis | One queued, running or completed analysis per document version (`409 ANALYSIS_EXISTS`); a new version can be analysed again |
| Limits | Up to 150 pages (`TOO_MANY_PAGES`); 3 attempts; retry only for `AI_PROVIDER_UNAVAILABLE`, `TIMEOUT`, `INTERNAL` |
| Provenance | Every stored finding has a source page and a verbatim excerpt found in the extracted text; findings that fail this check are dropped and counted in `findingsDiscarded` |
| Prompt injection | Report text is treated as data only; the AI output must match a fixed JSON schema; nothing in it triggers actions |
| Human review | Findings start `PENDING`; nothing becomes a task without the owner's accept and explicit "create tasks" call |
| Edits | AI originals are never overwritten; edits are stored encrypted as the confirmed version and become the effective values |
| Safety hazard | Effective category `GAS`, `ELECTRICAL`, `FIRE_SAFETY`, `STRUCTURAL` or severity `CRITICAL` → `safetyHazard: true`; app shows "contact a licensed professional" |
| Suggested task | Priority = severity (`UNKNOWN` → `MEDIUM`); due date = review date + 7 / 30 / 90 / 180 days for CRITICAL / HIGH / MEDIUM / LOW |
| Tasks | One task chain per finding (`409 FINDING_HAS_TASK`); only accepted findings (`409 FINDING_NOT_ACCEPTED`); a finding with a task cannot be rejected |
| Archived property | Reads allowed; start, retry, review and task creation return `409 PROPERTY_ARCHIVED` |
| Document deletion | Deletes its analyses and findings; tasks are kept without the link (section 13, decision 3) |

### Decisions (approved 2026-12-11)

1. **Schema change V22** (applied): `attempt` (1–3) and `findings_discarded` on analyses; closed `error_code` list, present exactly when `FAILED`; `completed_at` set exactly when `COMPLETED`; one live analysis per document version; closed finding category list; one seed task per finding.
2. **Drop unverifiable findings** instead of storing them as "unverified", so every finding shown has a checkable citation.
3. **Charge quota only on success**, so failures and cancellations never cost the user an analysis.
4. **Fixed severity and category lists** (above), and the safety-hazard rule.
5. **Suggested due dates** 7 / 30 / 90 / 180 days by severity.
6. **Accept/reject can be changed later**, except rejecting a finding that already created a task.
7. **Task creation lives in this slice** as a batch call; editing and completing tasks belong to FR-08 (slice 5), which reuses `MaintenancePriority` and `TaskInterval`.

## 15. Slice 5 — FR-08 maintenance (approved 2026-12-11)

### Recurrence

```mermaid
sequenceDiagram
    participant App
    participant API
    App->>API: POST /maintenance/tasks/{id}/complete {completedOn, notes} + If-Match
    Note over API: one transaction: task → COMPLETED (completedOn, completedAt), history COMPLETED
    alt recurring and linked item still active
        Note over API: next due = first (anchor + k × interval) after both dueDate and completedOn
        API->>API: insert next OPEN task (previousTaskId = id, same anchor), history CREATED
    end
    API-->>App: 200 {task, nextTask}
    App->>API: same request again (retry)
    API-->>App: 200 same result, nothing created
```

Example: anchor 2027-01-31, every 1 month → due 2027-01-31, 2027-02-28, 2027-03-31, 2027-04-30 … (computed from the anchor, so a short month never shifts later dates). Completing the January task late, on 2027-03-05, skips to 2027-03-31.

### Endpoints

| Method | Path (under `/properties/{propertyId}/maintenance`) | Purpose | Notes |
|---|---|---|---|
| GET / POST | `/tasks` | Lists and calendar / create | Filters `status` (default `OPEN`), `overdue`, `dueFrom`–`dueTo` (≤ 366 days), `priority`, `applianceId`, `homeSystemId`, `findingId`, `q` (title); create needs `Idempotency-Key` |
| GET / PATCH | `/tasks/{taskId}` | Read / edit | Only `OPEN` tasks can be edited (`409 TASK_NOT_OPEN`) |
| POST | `/tasks/{taskId}/complete` | Complete, schedule next | `If-Match`; atomic; idempotent |
| POST | `/tasks/{taskId}/cancel` | Cancel, end recurrence | `If-Match`; idempotent |
| GET | `/tasks/{taskId}/history` | Events of the whole recurrence chain | Newest first |
| GET | `/suggestions` | Suggestions from the template catalog | Accept = `POST /tasks` with `templateId` |
| POST / DELETE | `/suggestions/dismissals` | Dismiss one / show all again | `204` |

Tasks from inspection findings are created through `/inspection-analyses/{analysisId}/tasks` (slice 4).

### Rules

| Topic | Rule |
|---|---|
| Dates | `dueDate` and `completedOn` are property-local dates; "today" and "overdue" use the property time zone |
| Title, description | Title 1–200 characters (plaintext, searchable); description up to 4,000 characters and history notes up to 2,000, both encrypted |
| Priority | `LOW`, `MEDIUM` (default), `HIGH`, `CRITICAL` |
| Interval | `count` + `DAY`/`WEEK`/`MONTH`/`YEAR`, at most 365 days, 260 weeks, 120 months or 10 years |
| New due dates | Not before today on create; editing may keep an existing past due date |
| Recurrence anchor | Set to the due date on create; reset when `dueDate` or `interval` is edited; copied unchanged to each next occurrence |
| Completion | `completedOn` defaults to today, never in the future, may be back-dated; next occurrence copies title, description, priority, interval, item, template, finding and estimated cost |
| Duplicate completion | Repeat returns the original result; the database allows one next occurrence per task |
| Cancel | Ends the series; there is no "skip one occurrence" — move the due date instead |
| Item link | At most one appliance or home system of the same property, not retired or archived when set (`409 ITEM_RETIRED`). Retiring an item keeps its open tasks, but completing them creates no next occurrence |
| Delete | Tasks are never deleted (they anchor history and expenses); cancel instead |
| History | `CREATED`, `UPDATED`, `COMPLETED`, `CANCELLED`, with actor and time; the property-wide completion list is `GET /tasks?status=COMPLETED` |
| Suggestions | Active templates for the property (once) or for each active appliance or home system of the template's category; hidden when a non-cancelled task exists for the same template and item, or after dismissal; suggested due date = today + 14 days |
| Archived property | Reads allowed; all writes return `409 PROPERTY_ARCHIVED` |
| Plan limits | None for tasks in the MVP |
| Reminders | Due and overdue reminders are scheduled by the notifications module (FR-11, later slice) from `dueDate` |

### Decisions (approved 2026-12-11)

1. **Schema change V23** (applied): tasks get `recurrence_anchor_date`, `completed_on`, `cancelled_at`, a one-item check and a title-length check; closed history event types; templates get `applies_to`, `item_category`, `priority`; new table `maintenance_suggestion_dismissals` (37 tables).
2. **Anchor-based recurrence** that skips missed occurrences instead of creating a backlog of overdue copies.
3. **Back-dated completion** (`completedOn`) separate from when it was recorded.
4. **No delete, no skip, no reopen** in the MVP: cancel ends the series; edit the due date to postpone.
5. **No next occurrence for retired or archived items.**
6. **Calendar shows existing tasks only**; future occurrences beyond the next are not projected.
7. **Suggestion rules** as above, matched by item category only. Climate, property age and manufacturer rules (architecture section 10) come later, when the catalog supports them.
8. **Open item — template catalog content.** The curated templates (titles, intervals, guidance, sources) still need to be written and reviewed; they will be added as a separate reference-data migration. Until then, suggestions are empty.

## 16. Slice 6 — FR-09 AI assistant (approved 2026-12-11)

### Ask and stream

```mermaid
sequenceDiagram
    participant App
    participant API
    participant AI as OpenAI
    App->>API: POST /ai/conversations/{id}/messages {clientMessageId, content}
    Note over API: consent, quota (reserve 1), not archived, < 100 questions, no answer running
    API-->>App: 200 text/event-stream — start {userMessage, assistantMessageId}
    Note over API: authorize property → facts from records + document passages (vector search, decrypt, re-rank) + guidance
    API->>AI: bounded context, no personal identifiers, report text marked as data
    AI-->>API: tokens
    API-->>App: delta … delta (provisional text)
    Note over API: validate sources, safety and actions; save encrypted; commit quota
    API-->>App: done {message: content, sources, grounding, safetyNotice, actions}
    App->>API: POST /ai/actions/{actionId}/confirm (optional overrides) + If-Match
    API-->>App: 200 action EXECUTED + taskId
```

If the connection drops, the answer still finishes; the app reloads it with `GET .../messages/{messageId}`.

### Endpoints

| Method | Path (under `/properties/{propertyId}/ai`) | Purpose | Notes |
|---|---|---|---|
| GET / POST | `/conversations` | History list / start | Filter `archived`; most recent first; create needs `Idempotency-Key` |
| GET / PATCH / DELETE | `/conversations/{conversationId}` | Read / rename, archive, unarchive / delete permanently | `If-Match` on writes |
| GET / POST | `/conversations/{conversationId}/messages` | Messages newest first / ask (SSE stream) | Resending the same `clientMessageId` replays, never re-asks |
| GET | `/conversations/{conversationId}/messages/{messageId}` | One message | Recovery after a dropped stream |
| POST | `.../messages/{messageId}/cancel` | Stop a running answer | Idempotent |
| POST | `.../messages/{messageId}/retry` | Regenerate the latest failed or cancelled answer (SSE) | `If-Match`; new quota unit |
| GET | `/suggested-prompts` | Up to 6 starter questions | Rule-based from records; no AI call |
| POST | `/actions/{actionId}/confirm` · `/reject` | Execute or decline a suggested action | `If-Match`; confirm re-validates everything |

### Rules

| Topic | Rule |
|---|---|
| Scope | Answers use only this property's records and its clean, current document versions, plus the curated maintenance guidance; conversations belong to one user and one property |
| Consent | `AI_DOCUMENT_PROCESSING` covers the assistant (questions and document passages are sent to OpenAI); without it `403 AI_CONSENT_REQUIRED` |
| Personal data | Never sent to the AI: names, email, address lines, ZIP, serial and policy numbers. Email addresses and phone numbers typed in questions are masked first. Context uses city, state, property type and year, item names/brands/models, dates and statuses |
| Quota | `AI_QUESTIONS_MONTHLY` (working limits Free 5, Premium 100, Property Pro 300); one unit reserved per question, charged when the answer completes or is cancelled, released on failure; month follows the user's time zone |
| Limits | Question ≤ 2,000 characters; 100 questions per conversation (`409 CONVERSATION_FULL`); one running answer per conversation (`409 ANSWER_IN_PROGRESS`); the last 10 messages are sent as history; per-user rate limit and a global daily spend cap (`SPEND_LIMIT_REACHED`) |
| Streaming | Server-Sent Events; heartbeats every 15 s; provisional `delta` text is replaced by the validated `done` content; errors before streaming are normal JSON responses |
| Sources | Each `[n]` marker must match a source the server supplied for this question; others are removed. Document sources carry page numbers and open via the slice 3 download link |
| Uncertainty | `grounding` = `GROUNDED`, `GENERAL` or `UNCERTAIN`; the app labels general and uncertain answers. Structured records outrank document text when they disagree |
| Safety | Gas, electrical, fire and structural topics set `safetyNotice`: recommend a licensed professional, no do-it-yourself repair steps; emergencies (gas smell, fire, sparking) tell the user to leave and call 911 or the utility |
| Prompt injection | Document text and questions are data; the model has no tools, no SQL and no URLs to fetch; output must match a fixed schema |
| Actions | Allowlist: `CREATE_MAINTENANCE_TASK` only, at most 3 per answer, expire after 24 hours. Nothing changes until the owner confirms; confirm re-checks permission, archived/retired state and plan limits, and validates like `POST /maintenance/tasks` |
| Archive and delete | Archived conversations are read-only (`409 CONVERSATION_ARCHIVED`) until unarchived; delete removes messages and actions permanently but keeps tasks already created |
| Archived property | History readable; asking, retrying and confirming return `409 PROPERTY_ARCHIVED` |
| AI outage | The rest of the app keeps working; answers fail with a retryable `AI_PROVIDER_UNAVAILABLE` or `TIMEOUT` and no quota is charged |

### Decisions (approved 2026-12-11)

1. **Schema change V24** (applied): messages get `status`, `error_code`, `grounding`, `safety_notice`, `client_message_id`, `reply_to_message_id` (one answer per question, one running answer per conversation, safe resend); executed actions record `task_id` (same-property foreign key).
2. **Streaming over Server-Sent Events** in the POST response (works with Expo's streaming `fetch`), with recovery by GET; the answer continues server-side if the app disconnects.
3. **Existing `AI_DOCUMENT_PROCESSING` consent covers the assistant**, so its consent text must mention questions as well as documents (no new consent type).
4. **Quota is charged for completed and cancelled answers** (the provider was already paid), released for failures.
5. **Limits**: 2,000-character questions, 100 questions per conversation, last 10 messages as history, 3 actions per answer, 24-hour action expiry.
6. **Grounding labels and safety notice** as defined above.
7. **Permanent delete of conversations** by the user (privacy), alongside archive.
8. **Only one action type** (`CREATE_MAINTENANCE_TASK`) in the MVP; more types need a new allowlist entry and contract change.

## 17. Slice 7 — FR-10 expenses (approved 2026-12-11)

### Endpoints

| Method | Path (under `/properties/{propertyId}`) | Purpose | Notes |
|---|---|---|---|
| GET / POST | `/expenses` | List / record | Filters `from`–`to`, `category`, `applianceId`, `homeSystemId`, `taskId`, `documentId`; newest first; create needs `Idempotency-Key` |
| GET / PATCH / DELETE | `/expenses/{expenseId}` | Read / edit / delete | `If-Match` on writes; delete is permanent and keeps the receipt document |
| GET | `/expenses/summary?year=2027[&month=3]` | Yearly (with per-month breakdown) or monthly totals | Totals per currency, per category and per month |

Attaching a receipt: create a `RECEIPT` document and upload the file (slice 3), then set `documentId` on the expense, in either order.

### Rules

| Topic | Rule |
|---|---|
| Amount | Decimal string, greater than 0, at most 2 decimals and 10 integer digits; `BigDecimal` / `NUMERIC(12,2)` end to end; no floating point anywhere. Refunds and negative amounts are not supported in the MVP |
| Currency | `USD` only in the MVP (schema keeps a 3-letter code); totals are always grouped by currency, never converted or summed across currencies |
| Date | Property-local date from 1900-01-01 to today in the property time zone (no future-dated expenses) |
| Category | `MAINTENANCE`, `REPAIR`, `UTILITY`, `MORTGAGE`, `INSURANCE`, `TAX`, `IMPROVEMENT`, `OTHER` (required) |
| Payment method | Optional: `CASH`, `CHECK`, `CREDIT_CARD`, `DEBIT_CARD`, `BANK_TRANSFER`, `OTHER`; no card or account numbers are collected |
| Vendor, description | Optional; vendor up to 120 characters, description up to 1,000; both encrypted, so not searchable or sortable |
| Links | Optional appliance **or** home system, maintenance task and receipt document — all of the same property; retired or archived items may be linked (historical record); the document must not be deleted |
| Document deletion | Linked expenses keep their amounts but lose the receipt link (section 13, decision 3) |
| Summary | Calendar month or year in property-local dates; exact sums as strings with 2 decimals; only categories and months that have expenses are listed |
| Archived property | Reads and summaries allowed; create, edit and delete return `409 PROPERTY_ARCHIVED` |
| Plan limits | None for expenses in the MVP |
| Payments | Recording only; HomeMate never moves money |

### Decisions (approved 2026-12-11)

1. **Schema change V25** (applied): `expenses.home_system_id` (same-property foreign key, at most one of appliance or home system), closed payment-method list, 3-letter uppercase currency check, dates from 1900, indexes for item and category filters.
2. **No future-dated expenses** and **no refunds/negative amounts** in the MVP (PRD: refund accounting deferred).
3. **No text search** on vendor or description (encrypted); filters by date, category and linked records instead.
4. **Hard delete** of expenses (PRD: save/edit/delete), keeping the receipt in the vault.
5. **Retired or archived items can still be linked**, unlike tasks, because expenses record the past.
6. **Summary shape**: one call per month or year, with category and month breakdowns; yearly tax exports (CSV/PDF) are out of the MVP.

## 18. Slice 8 — FR-11 notifications (approved 2026-12-16)

### Delivery

```mermaid
sequenceDiagram
    participant Src as Task / warranty / job change
    participant DB as notifications
    participant Sch as Scheduler (EventBridge, every 15 min)
    participant Expo as Expo Push
    participant App
    Src->>DB: upsert PENDING reminder (dedup key = kind:target:date), cancel outdated ones
    Sch->>DB: due PENDING rows (scheduledAt ≤ now), re-check preferences and access
    Sch->>DB: SENT + sentAt (visible in inbox)
    Sch->>Expo: generic title, no details, data = {notificationId}
    Expo-->>App: push on lock screen
    App->>App: tap → GET /notifications → open target (access re-checked)
    Expo-->>Sch: receipt DeviceNotRegistered → disable device, delete token
```

### Endpoints

| Method | Path | Purpose | Notes |
|---|---|---|---|
| GET | `/notifications` | Inbox across the caller's properties | Filters `unreadOnly`, `propertyId`; newest first; **cursor pagination** (`cursor`, `size` → `nextCursor`) |
| GET | `/notifications/unread-count` | Badge count | |
| POST | `/notifications/{notificationId}/read` | Mark read | Idempotent |
| POST | `/notifications/read-all` | Mark all read | Optional `propertyId`, `upTo` |
| GET / PATCH | `/users/me/notification-preferences` | Reminder and push switches | `If-Match` on PATCH |
| GET / PUT | `/users/me/devices` | List / register or refresh push token | Upsert by token; max 10 active |
| DELETE | `/users/me/devices/{deviceId}` | Unregister on sign-out | Deletes the stored token; idempotent |

### Rules

| Topic | Rule |
|---|---|
| Kinds and timing | `MAINTENANCE_DUE_SOON` 3 days before the due date; `MAINTENANCE_OVERDUE` the day after; `WARRANTY_EXPIRING` 30 and 7 days before expiry (same 30-day window as slice 2); all at 9:00 in the property time zone. `INSPECTION_READY`, `INSPECTION_FAILED` and `DOCUMENT_REJECTED` are sent immediately |
| Not scheduled | Dates already passed when the task or warranty is created or changed; tasks created due within 3 days get no "due soon" reminder; completed or cancelled tasks, deleted warranties and archived properties have pending reminders cancelled |
| Deduplication | `dedup_key` = kind : target id : date (e.g. `MAINTENANCE_DUE_SOON:{taskId}:2027-03-01`), unique; changing a due or expiry date cancels the old reminder and schedules a new one |
| Preferences | `maintenanceEnabled`, `warrantyEnabled` turn reminder kinds off and cancel scheduled ones; `pushEnabled=false` keeps the inbox only. Inspection and document results cannot be turned off. Checked again at send time |
| Lock-screen privacy | Push title and text are generic ("Maintenance reminder", "A task is due soon") — no property name, address, task or item names, amounts or findings. Push data carries only the notification id; details are loaded in the app after sign-in |
| Inbox content | Title (generic, plaintext) and body (details, encrypted); `target` deep link; notifications of properties the caller can no longer access are hidden |
| Status | `PENDING` scheduled → `SENT` (in inbox, push sent or not needed) or `FAILED` (in inbox, push failed); `CANCELLED` never shown |
| Devices | Expo push token, validated format, stored encrypted with a keyed hash for lookup; never logged or returned. A token registered to another account moves to the caller. Disabled devices keep no token |
| Retention | Inbox items older than 180 days are deleted by the daily cleanup |
| Email | Not in the MVP; the `email_enabled` column stays unused and is not exposed |
| Account deletion | Removes devices, preferences and notifications (slice 1) |

### Decisions (approved 2026-12-16)

1. **Schema change V26** (applied): notifications get `target_type`/`target_id`, `sent_at`, closed kind and target lists, read-only-after-delivery and length checks, and inbox indexes for cursor paging; devices get `registered_at`, and disabled devices must not keep a token (token columns become nullable).
2. **Reminder timing**: maintenance 3 days before and the day after the due date; warranties 30 and 7 days before expiry; 9:00 property-local time.
3. **Generic lock-screen text** with all details only inside the app.
4. **Cursor pagination for the inbox** (the README section 8 exception for fast-growing feeds).
5. **Result notifications always on** (inspection ready/failed, document rejected); only reminder types can be turned off.
6. **No email channel, no per-property mute, no quiet hours** in the MVP (reminders are sent at 9:00 local).
7. **180-day inbox retention.**

## 19. Slice 9 — FR-12 subscriptions (approved 2026-12-16)

### Purchase and verification

```mermaid
sequenceDiagram
    participant App
    participant RC as RevenueCat SDK / API
    participant Store as App Store / Google Play
    participant API
    App->>API: GET /plans (limits) · GET /users/me/usage
    App->>RC: logIn(HomeMate user id), show offerings with store prices
    App->>RC: purchase or restore
    RC->>Store: transaction
    App->>API: POST /users/me/subscription/refresh
    API->>RC: GET subscriber (server API key)
    API-->>App: 200 subscription (plan, status, verification)
    RC->>API: POST /webhooks/revenuecat (shared secret)
    API->>API: store event once (by event id), queue re-verification
    API->>RC: GET subscriber → apply plan
```

### Endpoints

| Method | Path | Purpose | Notes |
|---|---|---|---|
| GET | `/plans` | Plan comparison | Limits only; prices come from the store via RevenueCat |
| GET | `/users/me/subscription` | Current plan and status | Includes `overLimitFeatures` |
| POST | `/users/me/subscription/refresh` | Re-verify after purchase or restore | Server reads RevenueCat; 6 per minute |
| GET | `/users/me/usage` | Limit, used and reserved per feature | Monthly features include `periodStart` and `resetsOn` |
| POST | `/webhooks/revenuecat` | RevenueCat events | Shared-secret auth, no Cognito; idempotent by event id |

### Rules

| Topic | Rule |
|---|---|
| Plans | `FREE`, `PREMIUM`, `PROPERTY_PRO` with PRD section 6 working limits; each paid plan maps to one RevenueCat entitlement (`premium`, `property_pro`) |
| Trust | The app's purchase result is never trusted; only the RevenueCat REST API decides the plan. Webhook payload values are stored, not trusted |
| Identity | RevenueCat app user id = HomeMate user id (UUID); no email or name is sent to RevenueCat |
| Status | `ACTIVE` and `GRACE` (store billing retry) get paid limits; `EXPIRED`, `REVOKED` and `FREE` get Free limits |
| Webhook | Constant-time secret check; event stored once (`provider_event_id` unique) with encrypted payload; `200` for duplicates and unknown types; processing re-reads the subscriber, so order of events does not matter |
| Reconciliation | Daily job re-verifies paid and pending subscriptions; `verification: PENDING` until RevenueCat answers |
| Quota enforcement | Atomic reservations (lock counter, check used + reserved + amount ≤ limit) so concurrent requests cannot exceed a limit; `403 PLAN_LIMIT_REACHED` with `planLimit` details opens the paywall |
| Downgrade — data | Nothing is deleted; everything stays readable and downloadable |
| Downgrade — counts | Over the `PROPERTIES` limit: only the oldest non-archived properties up to the limit stay writable; writes to the others return `403 PLAN_LIMIT_REACHED` (archive some to choose which stay active). Over `APPLIANCES` or `STORAGE_BYTES`: existing records stay editable; new appliances, reinstatements and uploads are blocked |
| Downgrade — monthly | New monthly limits apply at once; usage already counted this month is kept |
| Restore and transfer | A restore moves the purchase to the account that restored it (RevenueCat transfer); both accounts are re-verified |
| Account deletion | Store subscriptions are not cancelled by HomeMate; the app tells the user to cancel in the store first |

### Decisions (approved 2026-12-16)

1. **Schema change V27** (applied): `plans.store_entitlement_id` and `sort_order`; closed feature and usage-type lists; subscriptions get `store`, `will_renew`, `last_verified_at`, `verification_pending`, and Free rows carry no store data. The demo seed is updated to match.
2. **Server-side verification only** (refresh endpoint and webhook both re-read RevenueCat).
3. **Downgrade policy** above (PRD section 6 proposed policy made concrete): oldest properties up to the limit stay writable; nothing deleted.
4. **Grace period keeps paid limits.**
5. **Restores transfer purchases** to the restoring account (RevenueCat "transfer" setting).
6. **Open item — production plan data.** Plans and limits currently exist only in the development seed. Before paid launch, the final prices and limits must be approved and shipped as a reference-data migration.

## 20. Slice 10 — FR-03 home dashboard (approved 2026-12-16)

### Endpoint

| Method | Path | Purpose | Notes |
|---|---|---|---|
| GET | `/properties/{propertyId}/dashboard` | Everything on the Home tab in one call | Read-only; no AI call; server cache ≤ 30 s per property, invalidated by writes; `Cache-Control: no-store` |

Sections: getting-started checklist, maintenance (score, open and overdue counts, next 5 tasks, suggestion count), inventory (active appliances and home systems), warranties (active, expiring within 30 days, unknown expiry, next 3 expiring), documents (total, 3 most recent), inspections (pending findings, latest analysis), expenses (this month and year to date per currency) and up to 3 suggested AI questions.

### Maintenance score

| Topic | Rule |
|---|---|
| Meaning | How consistently **tracked** maintenance was done. It is not a rating of the home's condition or safety, and the app says so next to the score |
| Window | The 365 days before today (property time zone), rolling |
| Counted | Tasks due in the window, except cancelled ones |
| On time / late / missed | Completed no later than 7 days after the due date / completed later / still open |
| Value | `round(100 × onTime ÷ due)`; `null` with band `NOT_ENOUGH_HISTORY` when fewer than 3 tasks were due |
| Bands | 80–100 `ON_TRACK`, 50–79 `NEEDS_ATTENTION`, 0–49 `FALLING_BEHIND` |
| Example | 4 due, 2 on time, 1 late, 1 missed → 50, `NEEDS_ATTENTION` |

### Rules

| Topic | Rule |
|---|---|
| Consistency | Every count uses the same definitions as the module APIs (e.g. "expiring soon" = 30 days, overdue = before today in the property time zone), so the dashboard always matches the lists it links to |
| Isolation | One property per call; views filter by `property_id` only after the owner check; nothing from other properties is ever included |
| Empty state | All counts 0, lists empty, score `NOT_ENOUGH_HISTORY`, `gettingStarted` shows add appliance / upload inspection report / create task |
| Archived property | Dashboard readable with `archived: true` |
| AI | Suggested questions are rule-based (slice 6) and omitted without AI consent; no quota used |
| Performance | One request; target p95 under 1 s (architecture performance targets) |

### Decisions (approved 2026-12-16)

1. **Schema change V28** (applied): `dashboard_counts` now includes archived properties and adds active home systems and warranties expiring within 30 days; new view `dashboard_maintenance_activity` computes the score inputs in SQL.
2. **Maintenance score definition** above, including the 12-month rolling window (the PRD's pending "maintenance score window"), the 7-day on-time allowance, the 3-task minimum and the bands.
3. **Single dashboard call** with fixed list sizes (5 tasks, 3 warranties, 3 documents, 3 prompts) instead of several calls.
4. **No personalised AI suggestions on the dashboard** in the MVP; only rule-based prompts and the maintenance suggestion count.
