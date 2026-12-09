<p align="center">
  <img src="design/logo.svg" width="96" alt="Cashflow logo">
</p>

<h1 align="center">Cashflow</h1>

<p align="center">
  A calm, honest money book for Android: what you have, what you spent, and who still owes you.
  <br>
  <b>Kotlin · Jetpack Compose · Firebase</b>
</p>

<p align="center">
  <a href="releases/cashflow-1.2.0.apk"><b>Download the APK (v1.2.0, 4 MB)</b></a>
  &nbsp;·&nbsp;
  <a href="#install-on-your-phone">Install</a>
  &nbsp;·&nbsp;
  <a href="#build-it-yourself">Build from source</a>
</p>

<p align="center">
  <img src="docs/screenshots/home-dark.png" width="200" alt="Home with the balance card">
  &nbsp;
  <img src="docs/screenshots/reports-dark.png" width="200" alt="Reports by month, quarter and year">
  &nbsp;
  <img src="docs/screenshots/add-dark.png" width="200" alt="Adding an expense">
  &nbsp;
  <img src="docs/screenshots/people-dark.png" width="200" alt="Lent money and paid on behalf">
</p>

---

## Why Cashflow

Most expense apps either ask for too much or quietly lie when the network drops. Cashflow keeps each
book small and every number trustworthy:

- **A save is only "saved" when the cloud says so.** No silent offline queue that fails later. If you
  are offline, the app tells you, shows what's stored on the phone, and refuses to pretend.
- **Money is exact.** Every amount is stored as whole paise (₹1 = 100 paise), never as floating point.
  Totals can't drift by a paisa.
- **Lending is tracked properly.** Money you lend, or pay for someone else, isn't "spent". It's money
  out that should come back, and Cashflow keeps it separate until it does, or until you decide it won't.

## Features

| | |
| --- | --- |
| **Workplaces** | Separate books such as Personal and Shop, each with its own balance and records. Swipe the balance card to switch, or pick one from the list. |
| **Income and expenses** | Add from the round **+** button or the balance card. Categories are optional; Uncategorized is the default. Edit or delete with **Undo**. |
| **Calculator keypad** | Every amount has a large number pad. Tap **+/.** and a panel slides in from the edge with **+ − × ÷** and the point. The big number shows the answer as you type (`85 × 4 + 60` shows **₹400**), with the sum underneath. × and ÷ work before + and −, and results are rounded to the paisa. Hold ‹ to clear. |
| **History** | Search by description, category or amount; filter by type, category and dates; sort by date or amount. |
| **Reports** | Month, quarter or year view: spending chart, money in against money out, where it went by category, biggest expenses, and a month-by-month table. Tap any month to open its monthly report. |
| **Lent money** | Who has your money, partial repayments, due dates and overdue marks. Group by person. |
| **Paid on behalf** | Bills you covered for someone, with reimbursements. If the rest won't come back, **Move to expenses** turns it into one expense, without counting it twice. |
| **Available balance** | Opening balance + income + repaid − expenses − still lent − still owed back. Tap the balance to see the sum. |
| **Themes** | System, light or dark mode, plus eight gradient colours: Midnight (default), Khata, Sunset ember, Indigo dusk, Ocean, Emerald, Aurora and Haldi gold. |
| **Offline** | A banner when there's no usable internet; saved data stays readable; pull down on any list to refresh. |
| **Indian formatting** | Amounts in ₹ with Indian digit grouping: ₹1,00,000. |

**Opening balance is fixed.** You set it when you create a workplace. After that it's locked, both
in the app and by the security rules, so a book's starting point can't be changed by accident.

## Install on your phone

You need Android 8.0 or newer.

1. On your phone, open this repository and download
   [`releases/cashflow-1.2.0.apk`](releases/cashflow-1.2.0.apk) (tap **View raw** or the download icon).
2. Open the downloaded file. If Android asks, allow your browser or file manager to
   **install unknown apps**.
3. Tap **Install**, then open Cashflow and sign in with email or Google.

Your records live in the cloud under your account, so a fresh install (even on a new phone) shows
everything again after you sign in.

**Updating:** install the newer APK over the old one. If Android says the app *conflicts with an
existing package*, the new APK was signed with a different key: uninstall the old app first, then install. Your data is
safe in the cloud.

<details>
<summary>Install from a computer with adb</summary>

```powershell
adb install -r releases/cashflow-1.2.0.apk
```
</details>

## How the balance works

```
Available = opening balance
          + income
          − expenses
          − (lent − repaid)                          money still out with people
          − (paid on behalf − reimbursed − moved)    bills still to be paid back
```

When a paid-on-behalf record is moved to expenses, its unpaid rest becomes a normal expense and
leaves the "still to be paid back" bucket in the same write, so Available doesn't change and nothing is
counted twice.

## Build it yourself

### Requirements

- Android Studio (or just the command line) with **JDK 21** and the Android SDK (compile SDK 36)
- A Firebase project of your own (free tier is plenty)
- Node.js 18+ only if you want to run the security-rules tests

### 1. Firebase

Follow [FIREBASE_SETUP.md](FIREBASE_SETUP.md) (about five minutes). You'll end up with
`app/google-services.json`, email and Google sign-in turned on, and a Firestore database.
`google-services.json` is git-ignored, so every build uses its own Firebase project.

### 2. Security rules

Everything a person owns sits under `users/{uid}`, and the rules refuse every other path. On top of
that they check:

- **Field shapes:** amounts are whole paise within range, text has length limits, and timestamps have the right types.
- **Write times:** every write inside a workplace stamps `updatedAt` with the server's clock.
- **Fixed opening balance:** a workplace can be renamed, but its opening balance and creation time can't change.
- **Running totals:** a repayment or reimbursement is accepted only in the same batch that moves its record's total by exactly that amount.
- **Moves to expenses:** a moved expense and its record change together or not at all, and the moved expense can't be resized or deleted on its own.
- **Deletion:** nothing can be written into a workplace that is being deleted.

Publish [firestore.rules](firestore.rules) from Firebase console → Firestore Database → Rules, or
with the CLI:

```powershell
cd firestore-tests; npx firebase login; npx firebase deploy --only firestore:rules --config ../firebase.json --project YOUR_PROJECT_ID
```

### 3. Run it

```powershell
./gradlew installDebug
```

## Tests

**Unit tests** cover money parsing and formatting (including + − × ÷ calculations and the keypad), the balance formula, reports,
filters, sorting, due dates and statuses:

```powershell
./gradlew testDebugUnitTest
```

**Security-rules tests** run against the local Firestore emulator as the `demo-cashflow` project. They never touch a real project:

```powershell
cd firestore-tests; npm install; npm test
```

They cover isolation between users, field validation, the fixed opening balance, repayment totals,
delete with Undo, and the whole move-to-expenses flow. Lines saying "evaluation error" are the emulator
logging writes the tests expect to be refused.

## Release builds

Release builds are minified and shrunk with R8.

```powershell
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/app-release.apk`.

**Signing.** Without a release key, the release build is signed with this computer's debug key. That's
fine for your own phone, but updates then have to be built on the same computer. To sign with a
permanent key:

1. Create a key once. It asks you to choose a password; keep the file and the password safe.

   ```powershell
   keytool -genkeypair -v -keystore cashflow-release.jks -alias cashflow -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Create `keystore.properties` in the project root. It's git-ignored, and so are `*.jks` files.

   ```properties
   storeFile=cashflow-release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=cashflow
   keyPassword=YOUR_KEY_PASSWORD
   ```

3. So Google sign-in accepts the new key, add its SHA-1 under Firebase console → Project settings →
   Your apps → Add fingerprint, then download a fresh `google-services.json`. To print the SHA-1:

   ```powershell
   keytool -list -v -keystore cashflow-release.jks -alias cashflow
   ```

## Tech stack

- **UI:** Jetpack Compose with Material 3, custom design system (Anek Latin type, 8dp grid, gradient themes)
- **Architecture:** MVVM with Hilt, Kotlin coroutines and `StateFlow`
- **Data:** Cloud Firestore with on-device persistence for reads; Firebase Auth (email and Google via Credential Manager)
- **Navigation:** Navigation Compose with a bottom bar
- **Quality:** JUnit unit tests, Firestore emulator rules tests, R8 for release

## Project layout

```
app/src/main/java/com/cashflow/app/
  core/       money (Paise, ₹ formatting, calculator parsing), results and errors, connectivity, UI kit and keypad, themes
  data/       Firestore repositories: auth, profile, workplaces, ledger, lent money and paid on behalf
  feature/    screens and view models
    home/         balance card, totals, recent entries
    ledger/       history, categories, add and edit sheet
    reports/      month, quarter and year reports
    lending/      lent money, paid on behalf, move to expenses
    main/         app shell, bottom bar, workplace and account sheets
firestore.rules       security rules
firestore-tests/      rules tests (emulator only)
releases/             ready-to-install APKs
design/               logo, fonts and brand notes
docs/screenshots/     images used in this README
```

## Privacy

Cashflow has no analytics, ads or trackers. Your records are stored only in your own Firebase
project, under your account, and the security rules stop any other account from reading or writing them.
Signing out clears the copy on the phone.
