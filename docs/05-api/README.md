# HomeMate REST API contracts — Step 5

Status: **Slice 1 approved (2026-12-11).** Machine-readable contract: [openapi.yaml](openapi.yaml) (OpenAPI 3.1).

| Slice | Module | Status |
|---|---|---|
| 1 | FR-01 User management, FR-02 Property management | Approved 2026-12-11 |
| 2+ | FR-03 … FR-12 | Pending |

The conventions below apply to every module. Later slices add paths to `openapi.yaml` and reuse its shared components.

## 1. Basics

- Base path `/api/v1`. JSON only (`application/json`, UTF-8). Field names are camelCase; enum values are UPPER_SNAKE_CASE, matching the database.
- IDs are UUIDs. Timestamps are ISO-8601 UTC with `Z` (`2026-12-11T15:04:05Z`). Property-local dates (due dates, purchase dates) are `YYYY-MM-DD` with no time zone.
- **Money is a decimal string**, never a JSON number (`"325000.00"`), with a separate ISO 4217 `currency` field. MVP accepts `USD` only. The backend uses `BigDecimal`.
- Unknown request fields are rejected (`400 VALIDATION_FAILED`) so client typos surface early.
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
| 409 | `VERSION_CONFLICT`, `IDEMPOTENCY_KEY_REUSED`, `IDEMPOTENCY_REQUEST_IN_PROGRESS`, `PROPERTY_ARCHIVED` | State conflict |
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
