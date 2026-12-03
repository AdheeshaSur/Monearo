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
- Let the user select a preferred currency during first-run setup; suggest the device locale's currency but allow manual selection. This preferred currency serves as the default currency for new transactions and budgets.
- Use the device language/locale for formatting where supported.
- Let the user change preferred currency and theme later.
- Explain that records are stored locally and can be exported by the user.
- Start with a clean transaction database; never insert fake financial transactions.

### 5.2 Dashboard
- Show selected-period income, expenses, and net balance grouped cleanly by currency (never combining different currencies into one total).
- Show recent transactions.
- Show a category spending summary (per currency).
- Allow period selection (at minimum current month and previous month).
- Show helpful empty states for a new user.

### 5.3 Transactions
- Add, view, edit, and delete income and expense transactions.
- Required fields: type, amount, currency (defaults to preferred currency), date (`LocalDate` only; no time selection in MVP; disallow future-dated actual transactions), and category.
- Optional field: note.
- Store audit timestamps (`createdAt`, `updatedAt`) separately from the transaction `LocalDate`.
- Provide a fast-entry flow with sensible defaults and a numeric amount input.
- Support transaction search and basic date/category/currency filters.
- Seed default categories (`Expense`: Food & Dining, Groceries, Transport, Housing & Utilities, Health, Shopping, Education, Entertainment, Personal Care, Travel, Other; `Income`: Salary, Freelance, Business, Gifts, Other) that the user can rename, add, archive, or delete safely.
- Archive categories containing transactions rather than silently deleting transaction history; allow hard deletion only when no transactions or budgets reference the category.
- Confirm destructive actions where data could be lost.

### 5.4 Budgets
- Create an overall monthly spending budget (calendar month; monthly budget templates repeat each month with no carry-over in MVP).
- Optionally create monthly budgets for expense categories.
- Show amount spent, remaining amount, and progress.
- Show clear in-app warnings when spending reaches 80% and 100% of a budget; no Android system notifications are included in the MVP.
- Budgets track spending in the budget's currency (defaulting to the user's preferred currency) and never combine transactions from different currencies.

### 5.5 Reports
- Income vs. expenses for a selected period, grouped per currency.
- Spending grouped by category (per currency).
- Basic month-to-month comparison (per currency).
- All totals must be calculated from exact stored amounts.
- Do not aggregate transactions from different currencies without an explicit conversion.

### 5.6 Data ownership
- Export transactions to CSV (export-only).
- Provide a user-controlled versioned JSON full backup and restore path using a documented file format.
- Use Android's Storage Access Framework; do not request broad storage permission.
- Validate JSON backup data completely before performing an atomic database replacement, explain restore behavior, and ask for confirmation before replacing existing data.
- A backup must include schema/version metadata so future app versions can validate and migrate it.

## 6. Global currency and localization requirements

### Currency
- Use ISO 4217 currency codes; do not identify a currency by symbol alone.
- Support currencies available from Android/Java currency data at runtime, with graceful handling of obsolete or unknown codes.
- Support multiple currencies per transaction; store the amount as integer minor units plus the currency code and fraction-digit scale used at entry.
- Use the user's preferred currency as the default for new transactions and budgets.
- Preserve the original amount and currency when the preferred currency changes; changing a display preference must never silently convert stored transactions.
- Never combine different currencies in totals, dashboards, budgets, or reports; group totals by currency instead. Automatic exchange-rate conversion is out of scope for the MVP.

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

## 10. Approved MVP decisions (recorded in docs/DECISIONS.md)

- **Multi-currency transactions (`D-013`):** Each transaction stores its own ISO 4217 currency code and scale; preferred currency is the default for new entries; totals never mix currencies and there is no automatic FX conversion.
- **Backup scope (`D-008`):** CSV export (export-only) plus versioned JSON full backup/restore validated before atomic database replacement.
- **Budget warnings (`D-014`):** In-app warnings at 80% and 100%; no Android system notifications in MVP.

Do not silently expand the MVP. Record approved scope changes in docs/DECISIONS.md.
