# HomeMate — Product Requirements Document
Version 1.0 | Approved product baseline | Homeowner MVP

## 1. Vision and scope
HomeMate is an all-in-one intelligent home management mobile application. Tagline: Your home. Your AI. Your peace of mind.
Target US homeowners, especially first-time homeowners, millennials and Gen Z, and owners of multiple residential properties. Launch on iOS and Android. Renters, leases, rent collection, contractor marketplace, bank integrations and smart-home integrations are excluded from MVP.

## 2. Goals and success metrics
Help owners organize property records, prevent missed maintenance, understand inspection reports and track costs. North star: monthly active managed properties (properties with meaningful actions). Track activation, first document upload, task completion, AI usage, D30 retention, paid conversion, churn and AI cost. Initial pilot goals: 100 beta users, 75 activated properties, 50 meaningful-action users, 10–25 paid users; goals, not forecasts.

## 3. Functional requirements and acceptance criteria
| ID | Module | Requirements | Acceptance criteria |
|---|---|---|---|
| FR-01 | User management | Registration, login, logout, profile, recovery, account deletion; managed identity | Valid sessions access own data; expired sessions refresh or reauthenticate; deletion workflow removes applicable data |
| FR-02 | Property management | Add/edit/archive multiple properties; address, type, timezone, year, area, purchase details; switch active property | Owner membership created atomically; plan limits enforced; switching never shows another property's records |
| FR-03 | Dashboard | Upcoming/overdue tasks, inventory, warranties, expenses, documents, AI suggestions, maintenance score | Aggregates match scoped source records; empty state supported; score describes tracked activity, not physical condition |
| FR-04 | Appliances and home systems | Appliances: name, category, brand, model, serial, purchase/install dates, price, manuals (vault documents attached to the appliance or home system), service history; retire equipment. Home systems (e.g. HVAC, roof, plumbing): name, category, install date, notes; create, edit, archive | CRUD validates ownership; retirement/archive preserves history and links to warranties and tasks; missing optional data accepted |
| FR-05 | Warranties | Provider, policy, coverage, dates, linked appliance/system and document; expiry alerts | Exactly one covered appliance/system; expiry cannot precede start; unknown expiry supported |
| FR-06 | Document vault | Upload PDF/JPEG/PNG, categorize, preview, download, version, delete | Private signed uploads, quarantine and scanning; only authorized clean documents downloadable; deletion includes derived content |
| FR-07 | AI inspection | Extract findings, severity, source page/excerpt and recommendations; asynchronous processing; accept/edit/reject | Status and retry visible; sources validated; no unconfirmed fact or task persisted as approved |
| FR-08 | Maintenance | Suggested and manual tasks, due dates, priorities, recurrence, calendar, completion and history | Deterministic recurrence; duplicate completion cannot create duplicate next task; overdue calculated in property timezone |
| FR-09 | AI assistant | Property-aware questions, cited answers, suggested actions, conversation history | Authorized retrieval only; uncertain answers labeled; dangerous repairs escalated; writes require explicit confirmation |
| FR-10 | Expenses | Manual expense entry, category, amount, currency, date, vendor, receipt, monthly/yearly summaries | Decimal arithmetic; currency-separated totals; scoped CRUD; no payment processing |
| FR-11 | Notifications | Maintenance and warranty reminders, inbox, read state, preferences, push devices | Deduplicated scheduling; opt-outs honored; sensitive details excluded from lock-screen messages |
| FR-12 | Subscriptions | Free, Premium, Property Pro; purchase, restore, entitlement checks and usage limits | Server verifies entitlements; duplicate webhooks safe; concurrent requests cannot exceed quota |

## 4. User journeys
1. Sign up → verify identity → create property → dashboard → add appliance or upload inspection.
2. Upload inspection → scan → process → review findings → approve tasks → reminders → complete maintenance.
3. Add appliance → add warranty → receive expiration reminder → view coverage document.
4. Ask AI → retrieve property facts and sources → answer → confirm proposed action → refresh tasks.
5. Record expense → attach receipt → view monthly/yearly totals.
6. Reach plan limit → compare plans → purchase/restore → server entitlement refresh.

## 5. Business rules and validation
- Property types: single-family, condo, townhouse, multifamily, other residential. Name and property timezone required; validate address and optional positive area, plausible construction year and nonnegative purchase price.
- UUIDs are not authorization; all property operations require active owner membership. Sharing and tenant roles are deferred.
- Appliance name/category required; optional model/serial and dates; preserve historical links on retirement.
- Document title/category required; proposed maximum 50 MB, validated content type and actual bytes; no public bucket. Upload, scanning, processing, failure and retry states.
- Home system name/category required; archiving preserves linked appliances, warranties and tasks.
- Maintenance title and due date required; priority low/medium/high/critical (critical for urgent or safety-related items, e.g. tasks from critical inspection findings); recurrence positive interval and supported unit; completion atomic and auditable.
- Expense amount positive, currency valid, date/category required; no floating-point arithmetic. Refund accounting deferred.
- AI findings preserve provenance and review state; documents are untrusted input; no arbitrary SQL or autonomous writes.
- Account deletion coordinates identity, database, storage, embeddings, devices and jobs; backup retention disclosed.

## 6. Subscription model (working commercial assumptions)
| Feature | Free | Premium | Property Pro |
|---|---:|---:|---:|
| Monthly price | $0 | $7.99 | $14.99 |
| Properties | 1 | 1 | 5 |
| Appliances | 5 | Unlimited | Unlimited |
| AI questions/month | 5 | 100 | 300 |
| Inspection analyses/month | 0 | 3 | 10 |
| Storage | 100 MB | 2 GB | 10 GB |
Storage is a running total of current clean document bytes (not reset monthly); AI questions and inspection analyses reset monthly. Pricing and quotas require validation before paid launch; preserve read access to existing data on downgrade and block new over-limit operations rather than deleting records (proposed policy).

## 7. Nonfunctional requirements
HTTPS, managed OAuth/OIDC, property authorization, encrypted private storage, audit logging, malware scanning, data minimization, rate limiting, accessible mobile UI, online-first operation, clear loading/empty/error states. Targets: read p95 <500 ms, write p95 <1 s, dashboard <1 s, AI initiation <5 s, typical inspection <5 min, availability 99.9%; validate by testing. AI outage must not block core property management.

## 8. Launch and delivery
Founder-led Java backend, selective mobile/design/security freelance support. Budget $5k–20k, illustrative $14k. Proposed 90-day MVP: architecture and setup, auth/property, documents/inspection, appliances/warranties, maintenance, AI, expenses/subscriptions, QA/beta and launch. Pilot through agents and inspectors in St. Louis/St. Charles area; validate retention and unit economics before expanding to renters.

## 9. Release gates and open decisions
All 12 modules tested on iOS/Android; cross-property access, uploads, AI citations, recurrence, quotas, webhook replay, recovery and deletion tested. Privacy policy, terms, store compliance, name/trademark availability, exact plan limits pending. Maintenance score window decided 2026-12-16: rolling 12 months (see docs/05-api/README.md section 20). This is a reconstructed baseline, not a verbatim transcript of the original PRD.
