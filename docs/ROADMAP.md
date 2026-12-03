# Monearo — Development Roadmap

This roadmap is incremental. Each phase must be reviewed and tested before the next one starts.

## Phase 0 — Product and repository foundation
- [x] Create GitHub repository
- [x] Define the initial product brief
- [x] Add persistent Antigravity workspace rules
- [x] Confirm proposed MVP decisions (recorded in `docs/DECISIONS.md`)
- [x] Confirm Android application ID/package name (`io.github.adheeshasur.monearo`)

**Exit criteria:** Product scope and core engineering constraints are approved.

## Phase 1 — Android project foundation
- Create a native Kotlin + Jetpack Compose project (`io.github.adheeshasur.monearo`, `minSdk 24` with Core Library Desugaring, `compileSdk 37`, `targetSdk 37`).
- Configure Gradle (`9.6.0`) and AGP (`9.5.3`, built-in Kotlin) using pinned stable versions in `gradle/libs.versions.toml`.
- Add Compose Material 3 (BOM `2026.09.00`), Lifecycle/ViewModel (`2.11.1`), Navigation Compose (`2.10.2` with type-safe routes), Core KTX, Activity Compose, and test dependencies.
- Set up Material 3 light/dark themes, localizable string resources, app icon placeholder, privacy-hardened `AndroidManifest.xml` (`allowBackup="false"`, no `INTERNET` permission), adaptive navigation shell, and initial app screen.
- Confirm debug assembly, lint, and unit tests pass (`assembleDebug`, `lintDebug`, `testDebugUnitTest`).

**Exit criteria:** Clean build, lint/tests pass, app launches cleanly, no unnecessary permissions.

## Phase 2 — Financial data foundation
- Add Room (`2.8.5` + KSP2) and DataStore Preferences (`1.3.0`).
- Define currency (`java.util.Currency` registry) and `Money` value types (`Long` minor units, ISO 4217 code, scale).
- Implement exact `BigDecimal` amount input/parsing and `LocalDate` + audit-timestamp boundary helpers.
- Create Room entities (`CategoryEntity`, `TransactionEntity`, `BudgetEntity`), DAOs, database (`MonearoDatabase` with exported schemas and no destructive fallback), and repositories.
- Implement deterministic seeding of the approved 11 Expense and 5 Income categories on a clean transaction database (zero fake transactions), plus category add/rename/archive/safe-delete.
- Add financial arithmetic, date-boundary, migration, and repository tests.

**Exit criteria:** Transactions and categories persist correctly after process/app restart; financial arithmetic and Room tests pass.

## Phase 3 — Core user experience
- First-run onboarding and preferred currency selection (used as default for new entries).
- Dashboard summary grouped safely per currency (never combining currencies).
- Fast add/edit transaction flow (multi-currency selector defaulting to preferred currency, `LocalDate` picker disallowing future dates, numeric exact amount input, category picker, optional note).
- Transaction history list, search, filters (date/category/currency), and edit/delete with confirmation.
- Category management screen (add, rename, archive if in use, delete only when safe).
- Empty, validation, and error states.

**Exit criteria:** A user can track multi-currency income and expenses offline without registration.

## Phase 4 — Budgeting and reports
- Calendar-month overall budget and optional per-category budgets using repeating monthly templates (no carry-over in MVP).
- Exact spent/remaining/progress calculations per currency with in-app warnings at 80% and 100% (no system notifications in MVP).
- Category and period reports grouped per currency, plus month-to-month comparisons.
- Date-boundary, repeating-template, and threshold calculation tests.

**Exit criteria:** Budget and report calculations reconcile exactly with stored transactions and never mix currencies.

## Phase 5 — Data portability and product quality
- CSV export (export-only) via Storage Access Framework with RFC-4180 quoting and formula-injection protection.
- Versioned JSON full backup and restore via Storage Access Framework with full validation before atomic database replacement.
- Restore validation and confirmation UX.
- Accessibility, dark theme, locale formatting, font scaling, RTL checks, and responsive layout QA on phone/tablet emulators.

**Exit criteria:** User can export CSV and backup/restore JSON safely; critical flows pass regression tests.

## Phase 6 — Release readiness (not publishing yet)
- App identity, icon, and screenshots.
- Privacy/data-safety review.
- Performance and security review.
- Release build and signing process documentation.
- Store listing preparation.

Publishing is a separate, explicitly approved step. Do not upload a release without the product owner's approval.

## Working agreement

For each task:
1. Inspect the repository and existing Git changes.
2. Present a plan and acceptance criteria.
3. Implement only the agreed scope.
4. Run tests/build/lint relevant to the change.
5. Summarize changed files, results, and remaining risks.
