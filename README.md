# Monearo

**Your Money. Your Control.**

Monearo is a proposed free, privacy-first, offline-first Android personal finance app. It is designed to help people record income and expenses, understand spending, and manage budgets without requiring an account or cloud service.

## Product status

**Stage:** Product foundation / pre-implementation  
**Platform:** Android  
**Target market:** Global  
**Initial language:** English (localization-ready)  
**Pricing intent:** Free; no ads or subscriptions in the initial release

## Core principles

- Core features work offline.
- Financial data stays on the device by default.
- No mandatory registration or bank connection.
- No paid AI API, cloud backend, advertising, or analytics dependency in the MVP.
- Exact financial calculations; never use floating-point numbers for money.
- Locale-aware currency, date, and number formatting.

## Planned MVP

- Income and expense transactions
- Categories
- Dashboard and transaction history
- Monthly and category budgets
- Spending reports
- CSV export and user-controlled backup/restore

The detailed scope is documented in docs/PRODUCT_REQUIREMENTS.md.

## Technical direction

- Kotlin
- Jetpack Compose / Material 3
- Room
- DataStore
- Coroutines and Flow
- ViewModel and repository pattern

See docs/ARCHITECTURE.md before implementation.

## Repository guide

- AGENTS.md — persistent instructions for Google Antigravity
- docs/PRODUCT_REQUIREMENTS.md
- docs/ARCHITECTURE.md
- docs/DECISIONS.md
- docs/ROADMAP.md
- docs/GIT_WORKFLOW.md — Git branching, commit, and Pull Request workflow

## Development

The Android project has not been scaffolded yet. The next step is to open this repository in Google Antigravity and ask the agent to read AGENTS.md and the documents in docs/, confirm the proposed decisions, then create the minimal Android project foundation.

Do not publish or change release-signing configuration without explicit approval.
