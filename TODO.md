# Cashflow — Build Roadmap

One feature at a time. Each phase ends with: build → install on phone over USB (`gradlew installDebug`) → you test → sign-off → next phase.

---

## Tech stack (decided)

| Layer | Choice | Why |
|---|---|---|
| Language / UI | Kotlin + Jetpack Compose (Material 3, heavily customised) | Modern native Android, smooth animations |
| Architecture | MVVM + Repository, Kotlin Coroutines/Flow, Hilt DI | Clean separation, testable |
| Auth | Firebase Authentication (email + password, Google sign-in optional) | Free, sessions + token refresh handled, never sleeps |
| Cloud DB | Cloud Firestore | **Never sleeps / never pauses** (unlike Supabase free tier, which pauses after 7 idle days). Free tier: 50k reads + 20k writes/day — far more than one person needs |
| Local cache | Firestore's built-in offline cache | Cloud stays the single source of truth; no Room-vs-cloud conflicts |
| Access control | Firestore Security Rules (the Firestore equivalent of RLS) | Each user can only touch `users/{theirUid}/**`; rules validate workplace ownership + field types |
| Atomic ops | Firestore transactions + deterministic doc IDs | Transfer-to-Expense and repayments are atomic and idempotent (double-taps can't duplicate) |
| Money | `Long` paise everywhere, one `Inr` formatter (en-IN, ₹1,00,000) | No floating-point errors |
| Connectivity | `ConnectivityManager.NetworkCallback` + `NET_CAPABILITY_VALIDATED`, debounced | Offline banner only for real loss of internet, not for one failed request |
| Build | Gradle wrapper (local), AGP + JDK 21, minSdk 26, targetSdk 36 | Install via USB debugging |

**Write rule:** a write is reported as successful only after Firestore confirms the server commit. If offline, the UI says so and does not pretend it saved.

### Data model (Firestore)

```
users/{uid}
  ├─ profile: name, email, selectedWorkplaceId, createdAt
  └─ workplaces/{wpId}         name, openingBalancePaise, createdAt, archived
       ├─ transactions/{id}    type(INCOME|EXPENSE), amountPaise, description, categoryId?(null = Uncategorized),
       │                       occurredAt, source(MANUAL|PAID_ON_BEHALF_CONVERSION), linkedRecordId?
       ├─ categories/{id}      name, type, icon
       ├─ lendings/{id}        person, description, amountPaise, occurredAt, notes, dueDate?
       │    └─ repayments/{id} amountPaise, occurredAt, notes
       └─ reimbursements/{id}  person, description, amountPaise, occurredAt, notes, dueDate?,
            │                  convertedToExpense, convertedAmountPaise, linkedExpenseId?
            └─ payments/{id}   amountPaise, occurredAt, notes
```
Nesting under the workplace makes isolation automatic — no record can leak between workplaces.

### Accounting model (corrected — please confirm)

The formula in the spec counts reimbursement payments twice (once as "+ received" and again by shrinking "− outstanding"). Worked example: pay ₹3,000 for someone, they return ₹1,000 → your balance should be −₹2,000, but the spec formula gives −₹1,000. The version that never double-counts:

```
Available = Opening + Income + Lending repayments received
          − Expenses (incl. converted-to-expense)
          − Money lent
          − Total paid on behalf
          + Reimbursements received
          + Amount converted to expense          ← cancels the converted expense (no cash moved)
```
Equivalent shorter form: `Opening + Income + LendingRepaid − Expenses − Lent − OutstandingReimbursements`.
Transfer-to-Expense check: outstanding −₹2,000, expenses +₹2,000 → balance unchanged ✅

---

## Phases

### Phase 0 — Project foundation
- [x] Gradle project (wrapper, version catalog), Compose, Hilt, Firebase BoM
- [x] Package structure: `core/` (money, network, ui), `data/`, `feature/*`
- [x] Central `Inr` formatter + `Money` (paise) type + unit tests
- [x] Connectivity monitor (validated internet, debounced)
- [x] `Result`/error propagation pattern for every repository call
- [x] **You:** create Firebase project, add Android app, drop `google-services.json` in `app/` (I'll give exact click-by-click steps)
- [x] First install over USB → blank app runs on your phone

### Phase 1 — Brand: logo, app icon, splash/loading screen  🎨 *design checkpoint*
- [x] Logo + adaptive launcher icon (vector, light/dark/themed-icon)
- [x] Android 12+ SplashScreen API + branded animated loading screen
- [x] Design system: colour tokens, typography, spacing, shapes (light default, dark supported)
- [x] Brand font Anek Latin bundled (fixed instances, own ₹ glyph)
- [x] Core components: AmountText, buttons, text/amount fields, grouped rows, status pills

### Phase 2 — Authentication
- [x] Sign up / login / logout / forgot password
- [x] Session restore with no login-screen flash (splash holds until auth state known)
- [x] Logout clears local cache + selected workplace; never deletes cloud data
- [x] Account switch never shows previous user's cache
- [x] Firestore security rules v1 (user can only read/write own tree)
- [x] Google sign-in (Credential Manager) with debug SHA-1/SHA-256 registered
- [x] Rules published; profile saved to cloud; session restore verified on device

### Phase 3 — Workplaces
- [x] Create / rename / delete (with confirmation explaining what's removed) / list
- [x] Opening balance per workplace
- [x] Instant switcher; selected workplace persisted per user in cloud profile
- [x] Safe deletion: batched delete of all child records (no orphans) — or archive option
- [x] Auto-create "Personal" on first login; empty state if none
- [x] Firestore rules: workplace field validation; no writes into a missing or deleting workplace (re-published)
- [x] Verified on phone: Personal auto-created, create + switch, edit, delete with counts, fallback selection

### Phase 4 — Transactions (income & expenses)
- [x] Add / edit / delete income & expense; amount, description, date+time
- [x] Categories: optional, **Uncategorized by default**, never auto-assigned; manage custom categories
- [x] History: search, filter (type, category, date range), sort
- [x] Double-submit protection (client-generated IDs)
- [x] Optimistic saves: lists update instantly, rows marked syncing until the cloud confirms; failures shown as messages
- [x] Delete with Undo; deleting a category returns its transactions to Uncategorized atomically
- [x] Verified on phone: add with new category, keyboard-only add, history, delete + undo
- [x] Firestore rules for transactions and categories published and verified (create with category, edit, delete)

### Phase 5 — Dashboard
- [x] Available balance hero (tap for the line-by-line breakdown) + all summary figures for the selected workplace
- [x] This month: spent, earned, comparison with last month, top categories (tap to open filtered history)
- [x] Recent transactions, quick-add actions
- [x] Live recalculation on any change / workplace switch
- [x] Unit tests for the balance engine (lending, paid on behalf, conversion never double-counts) and month summary
- [x] Lending totals feed the engine (paid on behalf joins in Phase 7)

### Phase 6 — Lent Money
- [x] Records: person, description, amount, date/time, notes, due date
- [x] Partial/full repayments; edit/delete repayments (with Undo); history
- [x] Status: Pending / Partially Repaid / Fully Repaid
- [x] Summary, person-wise totals, search / filter / sort, details screen
- [x] Repaid total updated atomically with each repayment; rules reject any mismatch or over-repayment
- [x] Feeds the dashboard: Lent out tile and Available balance
- [x] Phase 6 Firestore rules published and verified on device

### Phase 7 — Paid on Behalf / Reimbursements
- [x] Same screens/components as Lending (shared generic components, only terminology + data differ)
- [x] Partial/full reimbursements, statuses, person-wise outstanding
- [x] Reimbursed total updated atomically with each reimbursement; rules reject any mismatch
- [x] Feeds the dashboard: Paid on behalf tile and Available balance (₹3,000 paid, ₹1,000 back → −₹2,000)
- [x] Phase 7 Firestore rules published and verified on device

### Phase 8 — Transfer to Expense
- [x] Dialog: original / reimbursed / outstanding, description, category, date, exact amount, final confirm
- [x] Atomic write (one batch): creates linked expense (deterministic ID `conv-{recordId}` = idempotent) + marks record converted; rules accept the two only together
- [x] History preserved; expense visible in transactions with "From paid on behalf" tag; amount locked, removed only by undoing the move
- [x] Undo the move (snackbar and from the record); deleting the record takes its expense along, and Undo restores both
- [x] Rejected write shows an error and rolls back (verified against the old rules)
- [x] Publish the Phase 8 Firestore rules and verify the move, undo and delete on device

### Phase 9 — Offline & sync polish
- [x] Offline banner (validated-network based), clears promptly; "Back online" confirmation; stale offline notes dismissed
- [x] Distinguish "no internet" vs "server error" messages
- [x] Pull-to-refresh (restarts cloud listeners) on Home, History, Lent and Paid on behalf, including empty states
- [x] Loading placeholders instead of blank screens or a ₹0 balance; read errors show a card with Try again

### Phase 10 — Hardening & release build
- [x] Final security rules with field validation (server-stamped updatedAt, amount bounds, lengths) + 23 emulator rules tests (`firestore-tests/`)
- [x] R8-minified release APK verified on device; release signing reads git-ignored keystore.properties
- [x] README: setup, Firebase rules deploy, rules tests, release signing, install steps
- [ ] Publish the hardened rules
- [ ] Create the release keystore (you) and add its SHA-1 to Firebase

### Phase 11 — Redesign round (from the Dribbble references)
- [x] Bottom navigation bar
- [x] Expense report (by category, over time) and monthly report
- [x] Amount fields accept + and − (e.g. 1200+350-50)
- [x] Dark theme
- [x] Choice of colour gradient themes (you pick from a sheet of combos)
- [x] Opening balance fixed after a workplace is created
- [x] Quick, smooth workplace switching

---

## Design checkpoints
I'll stop and tell you before **Phase 1** (brand + design system) and before the first screen of each UI-heavy phase, so you can run `/frontend-design:frontend-design` if you want. Visual direction: minimal, calm, fintech-grade (GPay / slice / Navi feel) — big clear numbers, generous whitespace, one strong accent colour, no gradients-everywhere, no generic template look.
- [ ] Publish the updated rules (opening balance locked)
