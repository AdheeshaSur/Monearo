# Monearo — Technical Architecture

**Status:** Approved architecture for the initial Android MVP  
**Application ID / Namespace:** `io.github.adheeshasur.monearo`  
**Guiding principle:** Native Android, local-first data, small and maintainable architecture.

## 1. Technology direction

- **Build & SDK:** AGP `9.5.3` (built-in Kotlin), Gradle `9.6.0`, `minSdk 24` with Core Library Desugaring (`desugar_jdk_libs`), `compileSdk 37`, `targetSdk 37`
- **UI:** Jetpack Compose with Material 3 (Compose BOM `2026.09.00`)
- **State & Lifecycle:** AndroidX Lifecycle & `ViewModel` (`2.11.1`)
- **Persistence:** Room (`2.8.5` with KSP2) for relational financial data; DataStore Preferences (`1.3.0`) for lightweight preferences
- **Concurrency:** Kotlin Coroutines & Flow
- **Navigation:** Navigation Compose (`2.10.2`) with type-safe `@Serializable` routes (`kotlinx-serialization-json`)
- **Dependency Injection:** Manual constructor injection via `AppContainer` + `ViewModelProvider.Factory` (no Hilt in MVP)
- **Testing:** JUnit 4, Coroutines Test, Room Testing, AndroidX Test, and Compose UI Test

All dependency versions must be pinned in `gradle/libs.versions.toml` and verified from official documentation; never use dynamic `+` versions.

## 2. High-level architecture

Use a single `:app` Android application module initially. Keep package boundaries clear and extract modules only when there is a concrete need.

- **UI layer (`feature/`, `navigation/`, `core/design/`):** Compose screens, reusable components, Navigation Compose graph, `ViewModel`s, immutable UI state.
- **Domain logic (`domain/`):** Pure Kotlin models, exact `BigDecimal` parsing, currency/money arithmetic, budget/report calculations, and repository interfaces.
- **Data layer (`data/`):** Repository implementations, Room DAOs/entities/migrations, entity-domain mappers, DataStore preferences, CSV exporter, and JSON backup/restore validator.
- **Platform & DI layer (`core/formatting/`, `core/time/`, `di/`):** Locale-aware currency/number/date formatting, `java.time` boundary helpers (desugared on API 24–25), SAF file I/O, and `AppContainer`.

The UI must not access Room DAOs or entities directly. `ViewModel`s depend on repository interfaces and domain calculators; repositories expose observable local `Flow`s and own write operations.

## 3. Package layout

    app/src/main/java/io/github/adheeshasur/monearo/
      MonearoApplication.kt
      MainActivity.kt
      di/
        AppContainer.kt
      core/
        design/
        formatting/
        time/
      domain/
        model/
        money/
        calculation/
        repository/
      data/
        local/
          database/
          dao/
          entity/
          datastore/
        mapper/
        repository/
        backup/
      navigation/
      feature/
        onboarding/
        dashboard/
        transactions/
        categories/
        budgets/
        reports/
        settings/

Keep this structure pragmatic. Avoid empty speculative abstractions while maintaining strict package boundaries.

## 4. Persistence

### Room
Use Room for:
- `TransactionEntity` — stores `amountMinor: Long`, `type`, `currencyCode`, `currencyScale`, `transactionDate` (`LocalDate`), `categoryId`, optional `note`, and separate audit timestamps (`createdAtEpochMillis`, `updatedAtEpochMillis`).
- `CategoryEntity` — seeded with approved Expense (11) and Income (5) categories, supporting custom additions, renaming, archiving (`isArchived`) when linked to transactions, and safe hard deletion only when unreferenced. Never silently cascade-delete transactions.
- `BudgetEntity` — calendar-month repeating budget templates (`overall` or per-category, scoped to an explicit currency code, with no carry-over in MVP).

Define `ON DELETE RESTRICT` foreign keys and indexes on date/category/currency columns. Export Room JSON schemas under `app/schemas/`, provide versioned migrations, and never use `fallbackToDestructiveMigration()` in production. Start with a clean transaction database; never insert fake financial transactions.

### DataStore
Use DataStore Preferences for lightweight preferences:
- Preferred currency code (used as default for new entries)
- Theme preference (System / Light / Dark)
- First-run onboarding completion flag
- Selected reporting period

Do not store financial records in DataStore.

### Source of truth
Room is the canonical source of truth. UI observes repository `Flow`s backed by Room. The MVP has no network data source or synchronization engine.

## 5. Money and currency model

- Support multiple currencies per transaction; store each amount as strictly positive integer minor units (`Long`) with transaction type (`INCOME` / `EXPENSE`) stored separately.
- Store the ISO 4217 `currencyCode` and `currencyScale` (fraction digits) on every monetary record.
- Default new transactions and budgets to the user's preferred currency.
- Parse user input with exact `BigDecimal` arithmetic; reject invalid precision or non-positive amounts rather than silently rounding.
- Use locale-aware platform APIs (`android.icu.text.NumberFormat` / `java.text.NumberFormat` + `java.util.Currency`) for display.
- Never use `Float` or `Double` for persisted amounts or financial calculations.
- Never sum different currencies together. Queries and calculations for dashboards, reports, and budgets must group by or filter by `currencyCode`. Automatic FX conversion is out of scope for MVP.

## 6. Date and period handling

- Store the transaction date as `LocalDate` separately from audit timestamps (`createdAt`, `updatedAt`). No time-of-day selection in MVP.
- Disallow future-dated actual transactions (`transactionDate <= today` in user's local calendar).
- Use `java.time` APIs (enabled on `minSdk 24` via Core Library Desugaring).
- Calculate calendar-month boundaries using `YearMonth` in the user's local calendar.
- Test month transitions, leap days, and locale date formatting.

## 7. Backup and export

- Use Android's Storage Access Framework (`CreateDocument` / `OpenDocument`) for user-selected files.
- **CSV export (export-only):** Documented columns, UTF-8, RFC-4180 quoting, and spreadsheet formula-injection neutralization.
- **JSON backup & restore:** Versioned JSON schema covering categories, transactions, budgets, and metadata. Validate format version, currency codes, scales, positive amounts, dates, and referential integrity *before* mutating the database; prompt for confirmation; apply atomically inside a single Room database transaction.
- Keep backup/export local; no cloud storage integration in the MVP.

## 8. Privacy and permissions

- Do not add `INTERNET` permission or broad storage permissions.
- Set `android:allowBackup="false"` and configure restrictive `data_extraction_rules` / `full_backup_content` so OS cloud backups do not silently upload financial data.
- Do not add analytics, advertising, attribution, crash-reporting, or third-party SDKs that transmit user data.
- Do not request `POST_NOTIFICATIONS` permission in MVP (budget warnings at 80% and 100% are in-app only).
- Do not log transaction amounts, notes, or sensitive financial records.

## 9. Testing strategy

- **Unit tests (`src/test`):** money parsing, minor-unit conversion (`0`/`2`/`3`/`4` decimal currencies), large values, multi-currency grouping isolation, 80%/100% budget thresholds, repeating calendar-month templates, `LocalDate` boundaries, CSV escaping/injection prevention, and JSON backup validation.
- **Instrumented tests (`src/androidTest`):** Room CRUD, `ON DELETE RESTRICT` / category archive behavior, clean DB seeding, schema migrations, atomic JSON restore, and Compose UI tests for critical flows.
- **Build checks:** `./gradlew :app:assembleDebug`, `./gradlew :app:lintDebug`, `./gradlew :app:testDebugUnitTest`, and connected emulator tests where emulator is running.

## 10. Implementation guardrails

- Verify SDK, Gradle, Kotlin, Compose, and library compatibility before adding dependencies; keep all versions pinned.
- Do not add a backend, cloud sync, automatic FX conversion, recurring transactions, or system notifications to the MVP.
- Keep financial logic separate from composables.
- Support light/dark themes, edge-to-edge system bars, scalable text, RTL-ready layouts, and resizable `>= 600dp` screens (API 37 compliance).
