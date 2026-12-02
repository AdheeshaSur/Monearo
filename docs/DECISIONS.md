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
| D-007 | Currency scope | One preferred currency per installation for MVP; retain ISO currency code per record so multi-currency support can be added safely later. | Proposed |
| D-008 | Backup scope | CSV export plus versioned local backup/restore. | Proposed |
| D-009 | Entry experience | Manual transaction entry with a fast-entry flow and sensible defaults. | Proposed |
| D-010 | Localization | English first; locale-aware formatting and resource-based strings from day one. | Accepted |
| D-011 | Cloud / sync | No cloud account or cross-device sync in the MVP. | Accepted |

## Changing a decision

When a proposed decision is confirmed, change its status to **Accepted**. When an accepted decision changes, add a new row explaining the reason rather than erasing the history.
