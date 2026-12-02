# Monearo — Technical Architecture

**Status:** Proposed architecture for the initial Android MVP  
**Guiding principle:** Native Android, local-first data, small and maintainable architecture.

## 1. Technology direction

- Kotlin
- Jetpack Compose with Material 3
- AndroidX lifecycle and ViewModel
- Room for relational financial data
- DataStore for small preferences
- Kotlin Coroutines and Flow
- Navigation Compose (or the current stable Android navigation option)
- Hilt only if dependency injection complexity justifies it
- JUnit and AndroidX test libraries for automated tests

Before implementation, verify compatible stable versions from official Android documentation and release notes. Pin versions in the version catalog; never use dynamic plus versions.

## 2. High-level architecture

Use a single Android application module initially. Keep package boundaries clear and extract modules only when there is a concrete need.

- **UI layer:** Compose screens, reusable components, navigation, ViewModels, immutable UI state.
- **Domain logic:** Pure Kotlin calculations and use cases where they improve testability.
- **Data layer:** Repository interfaces/implementations, Room DAOs/entities, mapping, DataStore preferences.
- **Platform layer:** Locale/currency formatting, date/time handling, notifications, import/export via Storage Access Framework.

The UI must not access Room DAOs directly. ViewModels call repositories. Repositories expose observable local data and own write operations.

## 3. Suggested package layout

    app/src/main/java/<package>/
      core/
        common/
        design/
        formatting/
        model/
      data/
        local/
          database/
          dao/
          entity/
        repository/
        backup/
      domain/
        model/
        usecase/
      feature/
        onboarding/
        dashboard/
        transactions/
        budgets/
        reports/
        settings/
      navigation/

Keep this structure pragmatic. Avoid empty packages and speculative abstractions.

## 4. Persistence

### Room
Use Room for:
- Transactions
- Categories
- Budgets
- Any other structured user-created finance records

Define foreign keys and indexes where appropriate. Store timestamps in a consistent, documented representation. Provide explicit schema export and versioned migrations.

### DataStore
Use DataStore for lightweight preferences:
- Preferred currency code
- Theme preference
- First-run completion
- Selected reporting period
- Notification preferences

Do not store transaction history in DataStore.

### Source of truth
Room is the canonical source of truth. UI observes repository Flows backed by Room. The MVP does not need a network data source or synchronization engine.

## 5. Money and currency model

- Store each amount as integer minor units (Long), with transaction type represented separately.
- Store ISO 4217 currency code on every monetary record, even if MVP onboarding selects one primary currency.
- Store or derive the currency fraction-digit scale consistently; do not assume all currencies have two decimal places.
- Parse user input with exact decimal arithmetic (BigDecimal); reject invalid precision rather than silently rounding.
- Use locale-aware platform APIs for rendering.
- Do not use Float or Double for financial values.
- Never sum different currencies. Initial reports and budgets use the primary currency. Multi-currency reports require explicit conversion policy and tests.

Keep calculation logic in pure Kotlin functions and unit-test edge cases.

## 6. Date and period handling

- Store transaction instants consistently and retain intended local transaction date/time semantics.
- Use java.time APIs.
- Calculate month boundaries in the user's current calendar/time zone, not by assuming fixed UTC offsets or 30-day months.
- Test month transitions, leap days, time-zone changes, and daylight-saving boundaries.

## 7. Backup and export

- Use the Storage Access Framework for user-selected files.
- CSV export should have documented columns and stable headers.
- A structured backup must include a format version and be validated before import.
- Never overwrite the user's existing data without explicit confirmation.
- Do not silently import malformed or partially valid backups.
- Keep backup/export local; no cloud storage integration in the MVP.

## 8. Privacy and permissions

- Do not add INTERNET permission for the initial offline-only MVP.
- Avoid analytics, advertising, attribution, crash-reporting, or third-party SDKs that transmit user data.
- Request only permissions justified by an approved feature.
- Do not log transaction amounts, descriptions, or sensitive records.
- Make local data deletion and backup behavior understandable.

## 9. Testing strategy

- Unit tests: money parsing, minor-unit conversion, totals, budgets, category aggregation, date ranges.
- Repository/database tests: insert/update/delete, ordering, persistence, migrations, backup validation.
- Compose UI tests: onboarding, add transaction, edit transaction, budget creation, empty states, settings.
- Build checks: debug assembly, lint, unit tests, instrumented tests where emulator availability permits.

## 10. Implementation guardrails

- Verify SDK, Gradle, Kotlin, Compose, and library compatibility before adding dependencies.
- Do not guess version numbers.
- Do not add a backend or cloud service to solve a problem that can be handled locally.
- Do not add multi-currency conversion, recurring transactions, or notifications to the MVP unless scope is approved.
- Keep financial logic separate from composables.
- Use stable, descriptive names and document non-obvious decisions.
