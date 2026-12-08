# Firebase setup (one-time, ~5 minutes)

Cashflow uses Firebase Authentication (login) and Cloud Firestore (your data). The free
**Spark** plan is enough and the database never sleeps or pauses.

## 1. Create the project
1. Open https://console.firebase.google.com → **Create a project**.
2. Name it `Cashflow`. Google Analytics: **off** (not needed). → **Create project**.

## 2. Add the Android app
1. On the project home page click the **Android** icon ("Add app").
2. **Android package name:** `com.cashflow.app`  ← must be exactly this.
3. App nickname: `Cashflow`. Leave SHA-1 empty for now. → **Register app**.
4. **Download `google-services.json`** and put it here:
   `C:\Users\dsath\OneDrive\Desktop\cashflow\app\google-services.json`
5. Skip the remaining "add SDK" steps — already done in the code.

## 3. Turn on email/password login
**Build → Authentication → Get started → Sign-in method → Email/Password → Enable → Save.**

## 4. Create the Firestore database
1. **Build → Firestore Database → Create database.**
2. Location: **asia-south1 (Mumbai)** — closest to you, can't be changed later.
3. Start in **production mode** (locked). I'll give you the exact security rules to paste in Phase 2.

## 5. Publish the security rules (Phase 2)
1. **Build → Firestore Database → Rules** tab.
2. Delete everything there and paste the full contents of `firestore.rules` from the project folder.
3. Click **Publish**.

Without this, the database refuses every read and write (production mode), and the app's home
screen will show the profile as not saved. Re-publish whenever `firestore.rules` changes; each
phase that changes it says so.

## 6. Google sign-in (fingerprints + fresh config)
Google sign-in only works when Firebase knows the certificate the app is signed with.
1. **Authentication → Sign-in method → Google** is enabled (you did this already).
2. **Project settings (gear) → Your apps → Cashflow (com.cashflow.app) → Add fingerprint**, and add both
   fingerprints of this computer's debug key:
   - SHA-1: `53:1C:53:1A:3E:D8:14:17:12:E6:4E:84:1A:7C:78:BF:3F:81:C5:B6`
   - SHA-256: `A3:35:34:66:9A:A8:80:0C:50:67:FB:AF:FE:10:F2:35:A6:93:50:03:8A:09:50:5C:17:F0:E0:45:D0:CC:D0:58`
3. On the same page, **download google-services.json again** and replace `app/google-services.json`.
   The new file contains the OAuth "web client" entry Google sign-in needs; the old one has none.
4. When we make a release build later, its signing key's fingerprints get added here too.

Fingerprints are public certificate hashes, not secrets.

## 7. Tell me it's done
Once `google-services.json` is in `app/`, the Phase 0 screen on your phone will show
"Firebase config: found ✓" after the next install.

> `google-services.json` is not a secret (it only identifies your project; security comes from
> the Firestore rules), but it is git-ignored anyway. No service-account or admin key is ever
> put in the app.
