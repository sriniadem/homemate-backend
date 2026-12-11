# Physical relationships
```mermaid
erDiagram
    USERS ||--o{ USER_PREFERENCES : references
    USERS ||--o{ PROPERTY_MEMBERS : references
    PROPERTIES ||--o{ PROPERTY_MEMBERS : references
    PROPERTIES ||--o{ HOME_SYSTEMS : references
    PROPERTIES ||--o{ APPLIANCES : references
    HOME_SYSTEMS ||--o{ APPLIANCES : references
    USERS ||--o{ DOCUMENT_UPLOADS : references
    PROPERTIES ||--o{ DOCUMENT_UPLOADS : references
    USERS ||--o{ DOCUMENTS : references
    PROPERTIES ||--o{ DOCUMENTS : references
    DOCUMENTS ||--o{ DOCUMENT_VERSIONS : references
    PROPERTIES ||--o{ DOCUMENT_VERSIONS : references
    DOCUMENT_UPLOADS ||--o{ DOCUMENT_VERSIONS : references
    DOCUMENTS ||--o{ WARRANTIES : references
    PROPERTIES ||--o{ WARRANTIES : references
    APPLIANCES ||--o{ WARRANTIES : references
    HOME_SYSTEMS ||--o{ WARRANTIES : references
    USERS ||--o{ INSPECTION_ANALYSES : references
    PROPERTIES ||--o{ INSPECTION_ANALYSES : references
    DOCUMENT_VERSIONS ||--o{ INSPECTION_ANALYSES : references
    USERS ||--o{ INSPECTION_FINDINGS : references
    PROPERTIES ||--o{ INSPECTION_FINDINGS : references
    INSPECTION_ANALYSES ||--o{ INSPECTION_FINDINGS : references
    PROPERTIES ||--o{ MAINTENANCE_TASKS : references
    HOME_SYSTEMS ||--o{ MAINTENANCE_TASKS : references
    MAINTENANCE_TASKS ||--o{ MAINTENANCE_TASKS : references
    INSPECTION_FINDINGS ||--o{ MAINTENANCE_TASKS : references
    MAINTENANCE_TEMPLATES ||--o{ MAINTENANCE_TASKS : references
    APPLIANCES ||--o{ MAINTENANCE_TASKS : references
    USERS ||--o{ MAINTENANCE_HISTORY : references
    MAINTENANCE_TASKS ||--o{ MAINTENANCE_HISTORY : references
    PROPERTIES ||--o{ MAINTENANCE_HISTORY : references
    PROPERTIES ||--o{ DOCUMENT_CHUNKS : references
    DOCUMENT_VERSIONS ||--o{ DOCUMENT_CHUNKS : references
    USERS ||--o{ AI_CONVERSATIONS : references
    PROPERTIES ||--o{ AI_CONVERSATIONS : references
    AI_CONVERSATIONS ||--o{ AI_MESSAGES : references
    PROPERTIES ||--o{ AI_MESSAGES : references
    AI_MESSAGES ||--o{ AI_ACTIONS : references
    USERS ||--o{ AI_ACTIONS : references
    PROPERTIES ||--o{ AI_ACTIONS : references
    MAINTENANCE_TASKS ||--o{ EXPENSES : references
    PROPERTIES ||--o{ EXPENSES : references
    APPLIANCES ||--o{ EXPENSES : references
    DOCUMENTS ||--o{ EXPENSES : references
    USERS ||--o{ DEVICES : references
    USERS ||--o{ NOTIFICATION_PREFERENCES : references
    USERS ||--o{ NOTIFICATIONS : references
    PROPERTIES ||--o{ NOTIFICATIONS : references
    PLANS ||--o{ PLAN_ENTITLEMENTS : references
    USERS ||--o{ SUBSCRIPTIONS : references
    PLANS ||--o{ SUBSCRIPTIONS : references
    USERS ||--o{ SUBSCRIPTION_EVENTS : references
    USERS ||--o{ USAGE_COUNTERS : references
    USAGE_COUNTERS ||--o{ USAGE_RESERVATIONS : references
    PROPERTIES ||--o{ PROCESSING_JOBS : references
    USERS ||--o{ AUDIT_EVENTS : references
    PROPERTIES ||--o{ AUDIT_EVENTS : references
    USERS ||--o{ CONSENT_RECORDS : references
    USERS ||--o{ IDEMPOTENCY_KEYS : references
    APPLIANCES ||--o{ DOCUMENTS : "attached manuals/receipts"
    HOME_SYSTEMS ||--o{ DOCUMENTS : "attached manuals/receipts"
    USERS ||--o{ DATA_KEYS : "user-scope key"
    PROPERTIES ||--o{ DATA_KEYS : "property-scope key"
    PROPERTIES ||--o{ MAINTENANCE_SUGGESTION_DISMISSALS : references
    MAINTENANCE_TEMPLATES ||--o{ MAINTENANCE_SUGGESTION_DISMISSALS : references
    APPLIANCES ||--o{ MAINTENANCE_SUGGESTION_DISMISSALS : references
    HOME_SYSTEMS ||--o{ MAINTENANCE_SUGGESTION_DISMISSALS : references
    USERS ||--o{ MAINTENANCE_SUGGESTION_DISMISSALS : "dismissed by"
    AI_MESSAGES |o--o| AI_MESSAGES : "answer replies to question"
    MAINTENANCE_TASKS |o--o| AI_ACTIONS : "created by confirmed action"
    HOME_SYSTEMS ||--o{ EXPENSES : references
```
Cardinalities are simplified: nullable foreign keys are optional; unique foreign keys are at most one. SQL constraints are authoritative.
