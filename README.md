# Cashflow

A personal finance app for Android. Keep separate **workplaces** (for example Personal and Shop), log
income and expenses with optional categories, track **money you lent** and money you **paid on behalf**
of someone until it comes back, and move what won't come back into your expenses without counting it twice.

Amounts are Indian rupees, stored as whole paise and shown with Indian digit grouping (₹1,00,000).
Data lives in Cloud Firestore under your own account, and the phone keeps a copy for reading offline.
A save counts as done only when the cloud confirms it, so failures are never shown as success.

## What's in it

| Area | What it does |
| --- | --- |
| Workplaces | Create, switch, rename, set an opening balance, delete safely |
| Income and expenses | Add, edit, delete with Undo; categories are optional (Uncategorized is the default) |
| History | Search, filter by type, category and dates, sort |
| Lent money | Records per person, partial repayments, due dates, overdue marks |
| Paid on behalf | Same shape, with reimbursements; **Move to expenses** turns the unpaid rest into one expense in a single atomic write |
| Available balance | Opening + income + repaid − expenses − lent − (paid on behalf − reimbursed − moved) |
| Offline | Banner when the phone has no usable internet; saved data stays readable; pull to refresh |

## Requirements

- Android Studio (or the command line) with **JDK 21** and the Android SDK (compile SDK 36).
- A phone or emulator running **Android 8.0 (API 26)** or newer.
- A Firebase project of your own. Setup takes about five minutes: see [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
- For the rules tests only: **Node.js 18+** and Java (already needed for Android).

## First run

1. Follow [FIREBASE_SETUP.md](FIREBASE_SETUP.md). You'll end up with `app/google-services.json`,
   email and Google sign-in turned on, and a Firestore database.
2. Publish the security rules (next section).
3. Plug in your phone with USB debugging on, then:

```powershell
./gradlew installDebug
```

## Security rules

Everything a person owns sits under `users/{uid}`, and the rules refuse every other path. On top of
ownership, they check:

- **Field shapes:** amounts are whole paise within range, text has length limits, and timestamps have the right types.
- **Write times:** every write inside a workplace must stamp `updatedAt` with the server's clock.
- **Running totals:** a repayment or reimbursement is accepted only in the same batch that moves its record's total by exactly that amount.
- **Moves to expenses:** a moved expense and its record change together or not at all, and the expense can't be resized or deleted on its own.
- **Deletion:** nothing can be written into a workplace that is being deleted.

**Publish** by pasting [firestore.rules](firestore.rules) into Firebase console → Firestore Database → Rules → Publish.
Or use the CLI that the tests install:

```powershell
cd firestore-tests; npx firebase login; npx firebase deploy --only firestore:rules --config ../firebase.json --project YOUR_PROJECT_ID
```

**Test** against the local emulator. The tests never touch your real project, because they run as `demo-cashflow`:

```powershell
cd firestore-tests; npm install; npm test
```

The suite covers isolation between users, field validation, repayment totals, delete with Undo, and
the full move-to-expenses flow. Expect "evaluation error" lines in the output: those are the emulator
logging writes that the tests expect to be refused.

## Unit tests

```powershell
./gradlew testDebugUnitTest
```

They cover money parsing and formatting, the balance formula, filters, sorting, due dates and statuses.

## Release build

Release builds are minified and shrunk with R8.

**1. Create a signing key (once).** Run this yourself; it asks you to choose a password. Keep the
file and the password safe: you need them for every future update.

```powershell
keytool -genkeypair -v -keystore cashflow-release.jks -alias cashflow -keyalg RSA -keysize 4096 -validity 10000
```

**2. Tell Gradle where it is.** Create `keystore.properties` in the project root. It's git-ignored,
and so are `*.jks` files:

```properties
storeFile=cashflow-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=cashflow
keyPassword=YOUR_KEY_PASSWORD
```

**3. Let Google sign-in accept the release build.** Print the key's SHA-1, add it under Firebase
console → Project settings → Your apps → Add fingerprint, then download a fresh `google-services.json`:

```powershell
keytool -list -v -keystore cashflow-release.jks -alias cashflow
```

**4. Build and install:**

```powershell
./gradlew assembleRelease
```

```powershell
adb install -r app/build/outputs/apk/release/app-release.apk
```

Without `keystore.properties`, release builds are signed with the debug key. That's fine for trying
the minified build on your own phone, but not for publishing.

## Project layout

```
app/src/main/java/com/cashflow/app/
  core/        money (Paise, ₹ formatting, parsing), results and error messages, connectivity, UI kit, theme
  data/        Firestore repositories: auth, profile, workplaces, ledger, lent money and paid on behalf
  feature/     screens and view models: auth, home, ledger (history, categories), lending, workplaces, shell
firestore.rules       security rules
firestore-tests/      rules tests (emulator only)
design/               brand notes, logo and fonts
```
