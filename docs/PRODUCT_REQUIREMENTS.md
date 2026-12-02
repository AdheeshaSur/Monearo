# Monearo — Product Requirements Document

**Status:** Initial product brief — proposed MVP scope  
**Product:** Monearo  
**Category:** Personal finance / expense tracking  
**Platform:** Native Android  
**Audience:** Global — individuals of different ages, countries, and income levels  
**Business model:** Free; no ads or subscription in the initial product  
**Connectivity:** Offline-first; core functionality must not require an account or internet connection

## 1. Product vision

Help people understand where their money goes and manage everyday spending with a simple, reliable, private tool that works offline.

**Positioning:** Monearo is a free personal money manager that makes recording income and expenses, setting budgets, and understanding spending straightforward.

## 2. Problem

People often lose visibility over everyday spending because transactions are scattered across memory, notes, messages, receipts, and bank apps. Many finance apps introduce friction through account creation, advertising, bank linking, cloud dependencies, or overly complex interfaces.

Monearo should make manual money tracking quick, understandable, private, and dependable.

## 3. Target users

- Anyone who wants to record personal income and expenses.
- Students, employees, freelancers, families, and people managing a household budget.
- Users in countries with different currencies, date conventions, and number formats.
- Users who prefer not to connect their bank account or upload financial information.

The product must not assume a particular country, bank, language, or income level.

## 4. Product principles

1. **Free by design:** No ads, subscriptions, paid APIs, or required paid services in the initial release.
2. **Offline-first:** Core operations work without internet.
3. **Privacy-first:** No mandatory sign-in; financial records remain on the device by default.
4. **Fast entry:** A user should be able to record a simple expense in a few taps.
5. **Financial accuracy:** No floating-point money arithmetic and no mixing currencies in totals.
6. **Understandable:** Clear labels, restrained charts, and helpful empty states.
7. **Global-ready:** Locale-aware currency, date, and number formatting from the beginning.
8. **Accessible:** Support larger text, screen readers, contrast, and touch targets.

## 5. MVP scope

### 5.1 First launch and settings
- No account creation or sign-in.
- Let the user select a preferred currency during first-run setup; suggest the device locale's currency but allow manual selection.
- Use the device language/locale for formatting where supported.
- Let the user change preferred currency and theme later.
- Explain that records are stored locally and can be exported by the user.

### 5.2 Dashboard
- Show selected-period income, expenses, and net balance.
- Show recent transactions.
- Show a category spending summary.
- Allow period selection (at minimum current month and previous month).
- Show helpful empty states for a new user.

### 5.3 Transactions
- Add, view, edit, and delete income and expense transactions.
- Required fields: type, amount, date, and category.
- Optional field: note.
- Provide a fast-entry flow with sensible defaults and a numeric amount input.
- Support transaction search and basic date/category filters.
- Use seeded default categories that the user can rename, add, or delete safely.
- Confirm destructive actions where data could be lost.

### 5.4 Budgets
- Create an overall monthly spending budget.
- Optionally create monthly budgets for expense categories.
- Show amount spent, remaining amount, and progress.
- Show a clear warning when a budget threshold is reached; notifications are optional and must be user-controlled.
- Budgets use the user's selected primary currency in the first release.

### 5.5 Reports
- Income vs. expenses for a selected period.
- Spending grouped by category.
- Basic month-to-month comparison.
- All totals must be calculated from exact stored amounts.
- Do not aggregate transactions from different currencies without an explicit conversion.

### 5.6 Data ownership
- Export transactions to CSV.
- Provide a user-controlled backup and restore path using a documented file format.
- Use Android's Storage Access Framework; do not request broad storage permission.
- Explain restore behavior and confirm before replacing existing data.
- A backup must include schema/version metadata so future app versions can validate and migrate it.

## 6. Global currency and localization requirements

### Currency
- Use ISO 4217 currency codes; do not identify a currency by symbol alone.
- Support currencies available from Android/Java currency data at runtime, with graceful handling of obsolete or unknown codes.
- Store the amount as integer minor units plus the currency code and scale used at entry.
- Use the selected primary currency throughout the MVP.
- Preserve the original amount and currency when the preferred currency changes; changing a display preference must never silently convert stored transactions.
- Multi-currency transaction entry and foreign-exchange conversion are future scope. If multi-currency support is later implemented, totals must be grouped by currency unless the user explicitly converts them using a recorded rate and date.

### Locale and language
- English is the initial release language.
- Store all UI strings in Android resources; no hard-coded user-facing strings in Kotlin.
- Format currency, numbers, dates, and month names using locale-aware platform APIs.
- Do not assume month/day ordering or comma/period decimal separators.
- Design layouts to accommodate future translations and right-to-left languages.

## 7. Non-functional requirements

- Core app functionality works with airplane mode enabled.
- No network permission is needed for the MVP unless a documented, approved feature requires it.
- No financial data is sent to third parties.
- Database changes use safe migrations; never wipe user data during upgrades.
- App startup and common transaction flows should feel responsive on supported mid-range Android devices.
- Respect system dark mode and font scaling.
- Provide accessible labels and logical focus/navigation order.
- Handle invalid input and database errors without losing user-entered data.

## 8. Out of scope for MVP

- Bank account linking, open banking, card synchronization, SMS scraping, or automatic transaction detection.
- Cloud accounts, cross-device synchronization, and web dashboard.
- AI assistant, receipt OCR, predictive finance, or paid AI APIs.
- Cryptocurrency portfolio tracking, investment recommendations, loans, or tax advice.
- Automatic live exchange rates.
- Ads, subscriptions, or in-app purchases.

## 9. MVP acceptance criteria

1. A new user can start using Monearo without registering.
2. The user can choose a preferred currency from a searchable list.
3. The user can create, edit, and delete income and expense transactions.
4. Amount parsing and display are correct for the selected currency and device locale.
5. Dashboard and reports show correct totals for the selected period.
6. Budgets calculate spent and remaining amounts correctly.
7. All core flows continue working in airplane mode.
8. User data remains after app restart and normal app upgrades.
9. CSV export and backup/restore work through user-selected files and validate malformed input.
10. Automated tests cover money arithmetic, totals, budgets, and date boundaries.
11. No ads, tracking SDKs, bank connections, or external AI APIs are included.

## 10. Proposed decisions requiring product-owner confirmation

- Whether the first release should use one primary currency per installation (recommended for a reliable MVP) or allow different currencies per transaction immediately.
- Whether the first release includes JSON backup/restore alongside CSV export.
- Whether budget notifications are enabled by default or opt-in.

Do not silently expand the MVP. Record approved scope changes in docs/DECISIONS.md.
