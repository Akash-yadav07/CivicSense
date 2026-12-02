# CivicSense – AI-Powered Civic Issue Detection, Verification & Resolution Tracking

Android app (Kotlin, Jetpack Compose, MVVM) implementing the CivicSense minor-project synopsis.

## Features (mapped to the synopsis)
| Synopsis step | Implementation |
|---|---|
| 1. Registration / auth, roles | Firebase Auth (email+password); role `CITIZEN` or `AUTHORITY` stored in Firestore `users/{uid}` |
| 2. Issue reporting | CameraX capture or gallery pick, Fused Location (+ address), optional description |
| 3. AI image validation | Gemini vision API (`GeminiService`): rejects selfies/irrelevant photos |
| 4. Classification | 6 categories + confidence, severity, location importance; uncertain predictions ask the user to confirm |
| 5. Duplicate detection | Same category, still open, active within 60 days, within **50 m** (Haversine) → linked to the existing report, support count +1 |
| 6. Priority score | `PriorityCalculator` (0–100): severity 35 + supporters 25 + days open 15 + location importance 10 + AI confidence 15 (+ reopen bonus) |
| 7. Authority processing | Dashboard sorted by priority, filter by category / status, search by location; assign team, start work, upload resolution photo |
| 8. Verification | Citizen sees Before/After and taps **Issue fixed → Resolved** or **Not fixed → Reopened** |
| Offline + sync | Room queue (`pending_reports`) + WorkManager `SyncWorker` (retries when online); Firestore offline cache for reading |
| Notifications | FCM service in app + optional Cloud Function (`functions/`) that pushes status changes |

Architecture: `ui` (Compose screens + ViewModels, StateFlow) → `data` (repositories, Room, Gemini REST) → Firebase.  `domain` holds the rule-based duplicate/priority logic.

## Setup (≈10 minutes)
1. **Open** the `CivicSense` folder in Android Studio (Koala or newer). Let Gradle sync (JDK 17 is bundled).
2. **Firebase** (required – the bundled `app/google-services.json` is only a placeholder so the project compiles):
   - Create a project at https://console.firebase.google.com → *Add app → Android*, package name **`com.civicsense.app`**.
   - Download the real `google-services.json` and **replace** `app/google-services.json`.
   - Enable **Authentication → Email/Password**.
   - Create **Cloud Firestore** (production mode) and paste `docs/firestore.rules` in the Rules tab.
   - Enable **Storage** and paste `docs/storage.rules`. *(Firebase now requires the pay-as-you-go "Blaze" plan to use Storage; usage for a demo stays within the free quota.)*
3. **AI key**: create a free key at https://aistudio.google.com/apikey and add to `local.properties` (see `local.properties.example`):
   ```
   GEMINI_API_KEY=your_key
   ```
   Without a key the app still works – AI check falls back to "please choose the category manually".
4. **Run** on a real phone (recommended – camera + GPS) or an emulator with a virtual camera/location set.

## Using it
- **Citizen**: Create account → *Report* tab → take photo → AI verdict → confirm category → Submit. Track under *My reports*.
- **Authority**: Create account, switch on *"I am municipal staff"* and enter the access code (default `CIVIC-ADMIN-2026`, change via `AUTHORITY_CODE` in `local.properties`). Open a report → assign team → upload resolution photo → citizen is asked to verify.
- **Test duplicates**: submit two photos of the same category from the same place (within 50 m) using two accounts – the second merges into the first and raises its priority.

## Optional: push notifications
`cd functions && npm install && firebase deploy --only functions` (Blaze plan). Without it, citizens still see "Action needed" on reports awaiting verification.

## Prototype limitations (be upfront about these in your viva)
- The Gemini key is compiled into the APK – fine for a demo; for production, call the AI through a backend (e.g. Cloud Function).
- Authority role is chosen at sign-up with an access code; production should assign roles server-side (custom claims).
- Firestore rules are prototype-level (see `docs/firestore.rules`).
- Gradle wrapper JAR isn't bundled; Android Studio downloads Gradle 8.7 automatically from `gradle-wrapper.properties`.

## Tech versions
AGP 8.5.2 · Kotlin 1.9.24 · Compose BOM 2024.06 · CameraX 1.3.4 · Room 2.6.1 · WorkManager 2.9.0 · Firebase BoM 33.1.2 · minSdk 26 / targetSdk 34
