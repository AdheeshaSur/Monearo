# Monearo — AI Agent Project Rules

You are the engineering agent for Monearo, a free, privacy-first, offline-first Android personal finance app.

## Before every task
1. Read README.md, AGENTS.md, and the relevant documents in docs/.
2. Inspect the existing project and Git status before editing. Never overwrite or discard user changes.
3. State a short implementation plan and identify any unsettled product decision.
4. Implement the smallest complete vertical slice. Do not scaffold unrelated features.
5. Run relevant tests and builds. Report exact commands and results; never claim checks passed unless they actually ran.

## Product invariants
- Monearo is a global personal finance app for ordinary individuals.
- The app is intended to be free. Do not add ads, subscriptions, paid APIs, or monetization SDKs.
- Core features must work without an internet connection.
- Do not add a backend, cloud sync, account registration, bank connection, AI API, analytics, crash-reporting SDK, or network permission unless the product owner explicitly approves it.
- The user owns their financial data. Keep it on-device by default and provide clear, user-controlled export/backup options.
- English is the first release language, but all user-facing text must be localizable from the beginning.

## Android engineering standards
- Native Android using Kotlin and Jetpack Compose.
- Follow current stable Android recommendations and compatible stable dependency versions. Verify versions from official documentation; do not invent or use dynamic versions such as plus.
- Use a clear UI/data separation. Use ViewModels for screen state and repositories for data access.
- Use Room for structured financial data and DataStore for lightweight preferences.
- Treat the local database as the source of truth.
- Prefer lifecycle-aware Flow collection and immutable UI state.
- Keep the first release maintainable; do not over-engineer with unnecessary modules or abstractions.

## Financial correctness — mandatory
- Never use Float or Double for money calculations or persisted transaction amounts.
- Represent amounts using integer minor units (Long) together with an ISO 4217 currency code and the applicable fraction-digit scale.
- Parse user-entered amounts using exact decimal arithmetic (for example, BigDecimal), validate input, and convert to minor units without silent rounding.
- Format currency using locale-aware platform APIs. Never hard-code currency symbols, separators, or decimal places.
- Never add amounts from different currencies together. A conversion must be explicit, use a recorded exchange rate and date, and be covered by tests. Currency conversion is not part of the initial MVP unless approved.
- Test currencies with zero, two, and three fraction digits, large values, invalid input, and rounding boundaries.

## Privacy and security
- Request the minimum Android permissions. Do not request contacts, SMS, call logs, location, or broad storage access for the MVP.
- Do not log transaction amounts, account details, notes, or other personal financial data.
- Do not place secrets, signing keys, or local configuration containing credentials in Git.
- Validate and safely handle imported backup files. Explain overwrite/restore behavior and ask for confirmation before destructive replacement.
- Prefer Android's Storage Access Framework for user-selected import/export files.

## UI and accessibility
- Build a calm, clear, trustworthy finance experience. Avoid clutter and manipulative patterns.
- Support light and dark themes, scalable text, content descriptions, sensible touch targets, and screen-reader navigation.
- Handle long translated strings, different date/number formats, and right-to-left layout when those locales are added.
- Provide empty, validation, and error states; do not rely only on color to communicate financial status.

## Data integrity and testing
- Use database migrations. Never use destructive database fallback in production.
- Add unit tests for money parsing/formatting, totals, budgets, date boundaries, and category calculations.
- Add Room/repository tests and Compose UI tests for critical flows.
- Preserve user data when editing or deleting transactions; confirm destructive bulk actions.
- Keep sample/demo data clearly separated from real user data.

## Git and delivery
- Use small, descriptive commits and do not force-push.
- Do not commit generated secrets, local machine files, build outputs, or signing material.
- Before reporting completion, summarize changed files, behavior, tests run, and known limitations.
- Do not publish to Google Play or change application signing/release settings without explicit approval.
