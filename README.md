# CivicSense

**AI-Powered Civic Issue Detection, Verification and Resolution Tracking**

CivicSense is an Android app that lets citizens report civic problems (potholes, garbage, broken streetlights, waterlogging, fallen trees, damaged infrastructure) with a photo and their location. An AI model checks the photo, duplicate reports nearby are merged, every report gets a priority score, and a complaint is closed only after the citizen confirms the repair.



> Status: working prototype. See [Limitations](#limitations) before using it for anything beyond a demo.

---

## Why this project

Most people now carry a phone and take photos of everything, including the broken road or garbage pile they pass every day. But reporting it usually means a long form, a municipal office visit, or a helpline call, and there is no proof that the complaint is real, no way to see duplicates, and no check that the repair was actually done. CivicSense turns the photo you already take into the complaint.

## Screenshots

<!-- Replace these with your own images in docs/screenshots/ -->

| Sign in | Report + AI result | My reports |
|---|---|---|
| ![Sign in](docs/screenshots/01_signin.png) | ![Report](docs/screenshots/02_report.png) | ![My reports](docs/screenshots/03_my_reports.png) |

| Report details | Authority dashboard | Before / After |
|---|---|---|
| ![Details](docs/screenshots/04_details.png) | ![Dashboard](docs/screenshots/05_dashboard.png) | ![Before After](docs/screenshots/06_before_after.png) |

## Features

| Feature | How it works |
|---|---|
| **Roles** | Citizen or Authority (staff). Role is stored in Firestore `users/{uid}`; authority sign-up needs an access code. |
| **Photo capture** | CameraX in-app camera, or pick from the gallery. Image is rotated correctly and shrunk before use. |
| **AI validation and classification** | Photo is sent to a Gemini vision model. It rejects unrelated images and returns a category, confidence, severity and location importance. |
| **User confirmation** | If the AI is unsure or unavailable, the citizen picks the category manually. The AI never blocks a report. |
| **Location** | Google Fused Location Provider for GPS; Android `Geocoder` for the street address. |
| **Duplicate detection** | Same category, still open, active in the last 60 days and within 50 m (haversine distance). The new report is linked to the existing one and its support count goes up. |
| **Priority score (0-100)** | Weighted score from severity, supporters, days open, location importance and AI confidence. Authorities see reports sorted by it. |
| **Authority dashboard** | Live list with statistics, search, category and status filters; assign a team, start work, upload a resolution photo. |
| **Citizen verification** | Before/After view; **Issue fixed** resolves the report, **Not fixed** reopens it with higher priority. |
| **Offline support** | Reports are saved in a Room database first and uploaded with WorkManager when the network is available. |
| **Notifications** | FCM receiver in the app, plus an optional Cloud Function (`functions/`) that sends push messages on status changes. |

### Priority score

```
P = 35*(severity/5) + 25*(min(supporters,10)/10) + 15*(min(daysOpen,14)/14)
  + 10*(locationImportance/5) + 15*(aiConfidence) + 3*min(reopens,3)
```

`P` is capped at 100. Levels: **>= 70 Critical, >= 50 High, >= 30 Medium**, otherwise Low. The weights are our own choice and live in one function (`domain/PriorityCalculator.kt`).

### Report life cycle

```
SUBMITTED -> ASSIGNED -> IN_PROGRESS -> PENDING_VERIFICATION -> RESOLVED
                 ^                              |
                 |                       (citizen: not fixed)
                 +------------- REOPENED <------+
```

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin 1.9.24 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | MVVM (ViewModel + StateFlow), manual dependency container |
| Camera | CameraX 1.3.4 |
| Location | Google Play Services Fused Location |
| AI | Gemini API (vision, REST/JSON) |
| Backend | Firebase Authentication, Cloud Firestore, Firebase Cloud Messaging |
| Local storage | Room 2.6.1 |
| Background work | WorkManager 2.9.0 |
| Images | Coil 2.6.0 |
| Build | Gradle 8.7, Android Gradle Plugin 8.5.2, JDK 17 |
| Android | minSdk 26, targetSdk 34 |

## Architecture

```
UI (Compose screens)  ->  ViewModels (StateFlow)  ->  Repositories / services  ->  Firebase, Gemini, Room
                                                        |
                                                        +-- domain: PriorityCalculator, GeoUtils, AI verdict rules
```

### Project structure

```
app/src/main/java/com/civicsense/app/
├── CivicSenseApp.kt, AppContainer.kt, MainActivity.kt
├── data/            Models, AuthRepository, ReportRepository
│   ├── local/       Room entity, DAO, database (offline queue)
│   └── remote/      GeminiService (REST call, retry, JSON parsing)
├── domain/          PriorityCalculator, GeoUtils, AiAnalysis (verdict rules)
├── work/            SyncWorker (WorkManager upload)
├── fcm/             Notification helper and messaging service
├── util/            ImageUtils, ImageData (Base64), LocationHelper, formatters
└── ui/              auth, home, report, reports, detail, dashboard, profile, components, theme
docs/                firestore.rules and other notes
functions/           Optional Cloud Function for push notifications
```

## Getting started

### Prerequisites

- Android Studio (Koala or newer) with JDK 17
- An Android phone with USB debugging enabled (recommended: camera and GPS are needed), or an emulator with a virtual camera and location
- A Google account for Firebase and for a Gemini API key
- About 5 GB free disk space for the first Gradle sync

### 1. Clone and open

```bash
git clone https://github.com/<your-username>/CivicSense.git
```

Open the folder in Android Studio and let Gradle sync. The first sync downloads Gradle 8.7 and all libraries, and can take several minutes.

### 2. Set up Firebase (free Spark plan is enough)

1. Create a project in the [Firebase console](https://console.firebase.google.com).
2. Add an **Android app** with package name **`com.civicsense.app`**.
3. Download `google-services.json` and put it in the **`app/`** folder (copy `app/google-services.json.example` for the expected shape; do not commit the real file).
4. **Authentication:** enable the **Email/Password** provider.
5. **Firestore Database:** create a database, open the **Rules** tab, paste the contents of [`docs/firestore.rules`](docs/firestore.rules), and click **Publish**.

Photos are stored as compressed Base64 text inside Firestore documents, so **Firebase Storage is not needed** and no billing plan is required.

### 3. Add your Gemini API key

Create a key at <https://aistudio.google.com/apikey>, then add these lines to `local.properties` (the file Android Studio creates in the project root; do not change the `sdk.dir` line):

```properties
GEMINI_API_KEY=your_key_here
GEMINI_MODEL=gemini-3.5-flash-lite
AUTHORITY_CODE=CIVIC-ADMIN-2026
```

- `GEMINI_MODEL` can be any current vision-capable Gemini Flash model. Model names are retired over time, so check the [model list](https://ai.google.dev/gemini-api/docs/models) if you get HTTP 404. The service also retries and falls back to other models automatically.
- `AUTHORITY_CODE` is the code needed to register as staff. Change it to anything you like.
- Without a key the app still works: the AI step shows "AI isn't sure" and you choose the category yourself.

### 4. Memory settings (recommended)

Add to `gradle.properties` if the Kotlin compiler crashes on a low-RAM machine:

```properties
org.gradle.jvmargs=-Xmx3072m -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8
kotlin.daemon.jvmargs=-Xmx2048m
kotlin.compiler.execution.strategy=in-process
```

### 5. Run

Connect the phone, select it in Android Studio and press **Run**.

## Using the app

**Citizen**

1. Create an account.
2. Report tab: take a photo, check the AI result (or choose the category), add details, confirm the location and submit.
3. My reports: follow the status. Pending uploads show as "waiting to upload" with a **Retry now** button.
4. When a report is **Awaiting verification**, open it and tap **Issue fixed** or **Not fixed**.

**Authority / staff**

1. Create an account, switch on **I am municipal staff** and enter the access code.
2. Dashboard: reports sorted by priority; filter and search.
3. Open a report: assign a team, start work, upload a resolution photo and note.

**Try the duplicate detection:** submit two reports of the **same category** within 50 m using **two different citizen accounts**. The second one is linked to the first, whose support count and priority increase. (A second report from the same account does not increase the count.)

## Optional: push notifications

The app can receive Firebase Cloud Messaging notifications. Sending them needs the Cloud Function in `functions/` (requires the pay-as-you-go Blaze plan):

```bash
cd functions && npm install && firebase deploy --only functions
```

Without it, reports that need verification are marked "Action needed" in the list.

## Troubleshooting

| Problem | Likely cause and fix |
|---|---|
| "API key not valid" on sign-up | Still using the placeholder `google-services.json`. Add your own from the Firebase console. |
| Spinner never stops on sign-up | Firestore rules not published (default "deny all"). Publish `docs/firestore.rules`. |
| Report stays "waiting to upload" | Read the error under the card. `PERMISSION_DENIED` = publish the rules; `RESOURCE_EXHAUSTED` = daily free quota used; offline = check internet. |
| AI error HTTP 404 | Model name retired. Change `GEMINI_MODEL`. |
| AI error HTTP 503 or 429 | Gemini overloaded or quota reached. Wait, or choose the category manually. |
| "Module was compiled with an incompatible version of Kotlin" | Library versions drifted. Keep the Firebase BoM enforced and the Kotlin/coroutines versions forced as in `app/build.gradle.kts`. |
| Many red errors but the app runs | Stale IDE index. **File > Invalidate Caches > Invalidate and Restart**. |
| New report not in the list | It may have been merged into a nearby report of the same category (duplicate detection). Check the older report's support count. |

Firestore's free tier allows 50,000 reads and 20,000 writes per day per project; the counters reset around midnight Pacific time.

## Limitations

- The Gemini API key is compiled into the APK. Fine for a demo; for production, call the AI through a backend.
- The Authority role is chosen at sign-up with an access code and checked in the app. Production should assign roles on the server (custom claims).
- Firestore security rules are prototype-level.
- Photos are stored as Base64 inside Firestore documents (1 MiB document limit). Production should use object storage.
- AI accuracy has not been measured on a labelled dataset; the 0.6 / 0.7 thresholds and the priority weights were chosen by us.
- The 50 m duplicate radius is the same for every category.
- Push notifications need the Cloud Function, which is not deployed by default.
- Tested by the project team on a small scale (physical Android phone, Firebase free plan); not tested with real citizens or a municipal office.

## Roadmap

- Move AI calls and role management to a secure backend
- Measure AI accuracy on a local dataset and tune thresholds
- Per-category duplicate radius and image-similarity matching
- Map view and heat map for authorities; ward-wise routing
- Web dashboard, Hindi and other regional languages, voice input
- Rating and feedback after resolution

## Repository hygiene (read before pushing)

Do **not** commit secrets or local files. Make sure `.gitignore` contains:

```
local.properties
app/google-services.json
*.iml
.gradle/
.idea/
build/
app/build/
```

Commit `app/google-services.json.example` (placeholder values) instead of the real file. If you ever pushed a real API key by mistake, revoke it in Google AI Studio and create a new one.



## License

Add a license of your choice (for example MIT) as a `LICENSE` file, or remove this section if the repository is only for submission.

## Acknowledgements

Firebase, Google Gemini API, Android Jetpack (Compose, CameraX, Room, WorkManager), Coil, and the open civic-reporting platforms that inspired this work (FixMyStreet, SeeClickFix, Swachhata).
