# Monearo — Git Workflow & Branching Strategy

Monearo uses a simple, trunk-based **feature-branch + Pull Request** workflow around `main`. There is no separate `develop` branch.

## 1. Branch Naming Conventions

- **`main`**: Always holds stable, reviewed, passing code. Never push unreviewed work directly to `main`.
- **Phase feature branches**: `feature/phase-<number>-<short-slug>` for product/engineering phases.
- **Release-readiness / maintenance branches**: `chore/phase-<number>-<short-slug>` (or `fix/<short-slug>` / `docs/<short-slug>` for targeted follow-ups).

## 2. Phase-by-Phase Branching Strategy

Only one active phase branch should be developed at a time. Each phase branch is created **from the latest `main`** only after the previous phase has been reviewed and merged into `main`:

| Phase | Branch Name | Scope |
|---|---|---|
| Phase 1 | `feature/phase-1-foundation` | Android project foundation, Gradle, Compose theme, navigation shell |
| Phase 2 | `feature/phase-2-financial-core` | Money/currency types, Room database, DataStore, repositories, financial tests |
| Phase 3 | `feature/phase-3-core-ux` | Onboarding currency selection, dashboard, fast entry, transaction history, categories |
| Phase 4 | `feature/phase-4-budgets-reports` | Calendar-month budgets, 80%/100% in-app warnings, reports, boundary tests |
| Phase 5 | `feature/phase-5-backup-polish` | SAF CSV export, validated JSON backup/restore, accessibility, responsive QA |
| Phase 6 | `chore/phase-6-release-readiness` | App identity polish, privacy/security review, signing documentation (no publishing without approval) |

Do **not** pre-create future phase branches before the current phase merges to `main`.

## 3. Commit Message Conventions

Use small, descriptive, Conventional-style commits matching the repository history:

- `docs: <summary>` — documentation, PRD, architecture, decisions, roadmap, workflow updates
- `feat(<scope>): <summary>` — new application or module capability (e.g., `feat(android): ...`, `feat(money): ...`, `feat(budgets): ...`)
- `fix(<scope>): <summary>` — bug fixes and QA/lint corrections
- `test(<scope>): <summary>` — unit or instrumentation test additions
- `chore(<scope>): <summary>` — build, dependency, or repository maintenance

Keep documentation changes and implementation changes in distinct commits when practical, and inspect staged files before every commit to ensure `local.properties`, `build/`, `.gradle/`, IDE caches, signing keys, and credentials are never staged.

## 4. Pull Request Procedure

1. Ensure your working branch is up to date and has no untracked secrets or build artifacts.
2. Run all local verification checks before pushing:
   ```bash
   git diff --check
   ./gradlew :app:assembleDebug
   ./gradlew :app:lintDebug
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:connectedDebugAndroidTest
   ```
3. Push the branch to `origin`:
   ```bash
   git push -u origin <branch-name>
   ```
4. Open a Pull Request targeting `main` summarizing scope, changed files, test/lint/emulator results, and any remaining limitations.
5. Merge into `main` only after review and passing checks, then delete the merged feature branch before branching the next phase from the updated `main`.

## 5. `main` Branch Protection Principles

- **No direct feature commits on `main`:** All phase work lands via Pull Request.
- **No force-pushes or history rewrites:** Never run `git push --force` or rewrite shared commits on `main` or published branches.
- **No broken builds on `main`:** Debug assembly, Android Lint (`abortOnError = true`), JVM unit tests, and instrumented tests must pass before merging.
- **No secrets or local machine files:** `.gitignore` excludes `local.properties`, keystores (`*.jks`, `*.keystore`, `*.p12`, `*.pem`, `key.properties`), `.gradle/`, `build/`, and IDE metadata; release signing/publishing changes require explicit product-owner approval.
