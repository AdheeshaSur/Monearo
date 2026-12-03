# Monearo — Decision Log

Use this file to record product and technical decisions. Do not silently change an approved decision.

| ID | Topic | Decision / Proposal | Status |
|---|---|---|---|
| D-001 | Product | Monearo is a global personal finance / expense tracking Android app. | Accepted |
| D-002 | Pricing | Free product; no ads or subscriptions in the initial release. | Accepted |
| D-003 | Platform | Native Android using Kotlin and Jetpack Compose. | Accepted |
| D-004 | Connectivity | Core MVP is offline-first and does not require an account. | Accepted |
| D-005 | Data ownership | Financial data is local by default; user-controlled export/backup is planned. | Accepted |
| D-006 | AI dependency | No external AI API is required for the MVP. | Accepted |
| D-007 | Currency scope (initial proposal) | One preferred currency per installation for MVP; retain ISO currency code per record so multi-currency support can be added safely later. | Superseded by D-013 |
| D-008 | Backup scope | Include CSV export (export-only) and versioned JSON full backup/restore in the MVP; validate JSON before atomic database replacement. | Accepted |
| D-009 | Entry experience | Manual transaction entry with a fast-entry flow and sensible defaults. | Accepted |
| D-010 | Localization | English first; locale-aware formatting and resource-based strings from day one. | Accepted |
| D-011 | Cloud / sync | No cloud account or cross-device sync in the MVP. | Accepted |
| D-012 | Application ID | Use `io.github.adheeshasur.monearo` as the Android application ID and namespace. | Accepted |
| D-013 | Multi-currency scope | Support multiple currencies per transaction in MVP; store each transaction's ISO 4217 currency code and fraction-digit scale; preferred currency is the default for new transactions; never combine different currencies; no automatic FX conversion. | Accepted |
| D-014 | Budget notifications | In-app warnings at 80% and 100% of budget; no Android system notifications in the MVP. | Accepted |
| D-015 | Navigation | Use Navigation Compose `2.10.2` with type-safe `@Serializable` routes. | Accepted |
| D-016 | Android compatibility | Target `minSdk 24` with Core Library Desugaring, `compileSdk 37`, and `targetSdk 37`. | Accepted |
| D-017 | Categories lifecycle | Archive categories that contain transactions; never silently delete transaction history; allow hard deletion only when safe (no linked transactions or budgets). | Accepted |
| D-018 | Transaction dates | Store `LocalDate` and audit timestamps (`createdAt`, `updatedAt`) separately; no time selection in MVP; disallow future-dated actual transactions. | Accepted |
| D-019 | Budgets model | Calendar-month budgets; monthly budget templates repeat each month; no carry-over in MVP. | Accepted |
| D-020 | Initial database state | Start with a clean database; do not insert fake financial transactions. | Accepted |
| D-021 | Default categories | Seed Expense categories (`Food & Dining`, `Groceries`, `Transport`, `Housing & Utilities`, `Health`, `Shopping`, `Education`, `Entertainment`, `Personal Care`, `Travel`, `Other`) and Income categories (`Salary`, `Freelance`, `Business`, `Gifts`, `Other`). | Accepted |

## Changing a decision

When a proposed decision is confirmed, change its status to **Accepted**. When an accepted decision changes, add a new row explaining the reason rather than erasing the history.
