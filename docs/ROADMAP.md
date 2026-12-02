# Monearo — Development Roadmap

This roadmap is incremental. Each phase must be reviewed and tested before the next one starts.

## Phase 0 — Product and repository foundation
- [x] Create GitHub repository
- [x] Define the initial product brief
- [x] Add persistent Antigravity workspace rules
- [ ] Confirm proposed MVP decisions
- [ ] Confirm Android application ID/package name

**Exit criteria:** Product scope and core engineering constraints are approved.

## Phase 1 — Android project foundation
- Create a native Kotlin + Jetpack Compose project.
- Configure Gradle using compatible stable versions.
- Add Room, DataStore, lifecycle/ViewModel, navigation, and test dependencies only when needed.
- Set up app theme, app icon placeholder, navigation shell, and a first-run screen.
- Add basic CI build/test workflow if feasible.
- Confirm the app builds and launches on an Android emulator.

**Exit criteria:** Clean build, app launches, lint/tests run, no unnecessary network permission.

## Phase 2 — Financial data foundation
- Define currency and money value types.
- Implement exact amount input/parsing.
- Create Room entities, DAOs, database, and repositories.
- Add migration and repository tests.
- Implement transaction categories and CRUD.

**Exit criteria:** Transactions persist correctly after process/app restart; financial arithmetic tests pass.

## Phase 3 — Core user experience
- First-run currency selection.
- Dashboard summary.
- Fast add-income/add-expense flow.
- Transaction list, filters, and edit/delete.
- Empty, validation, and error states.

**Exit criteria:** A user can track income and expenses without internet or registration.

## Phase 4 — Budgeting and reports
- Monthly overall budget.
- Optional category budgets.
- Spending progress and threshold warnings.
- Category and period reports.
- Date-boundary and calculation tests.

**Exit criteria:** Budget and report calculations reconcile exactly with stored transactions.

## Phase 5 — Data portability and product quality
- CSV export.
- Versioned structured backup and restore.
- Restore validation and confirmation UX.
- Accessibility, dark theme, locale formatting, and responsive layouts.
- Manual QA on physical devices and emulator.

**Exit criteria:** User can export and restore data safely; critical flows pass regression tests.

## Phase 6 — Release readiness (not publishing yet)
- App identity, package name, icon, and screenshots.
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
