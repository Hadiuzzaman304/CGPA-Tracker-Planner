# CGPA Tracker & Planner

A lightweight, modern Android app built with **Kotlin**, **Jetpack Compose**, and **Material 3** for tracking semester results, monitoring ongoing course marks, and planning target CGPA goals.

---

## Key Features

### 1. Account Access & Cloud Sync
- **Sign Up**: Create an account with University Name, Full Name, Email Address, Student ID, and Password (minimum 6 characters), with duplicate Student ID and Email checks.
- **Log In**: Sign in using **Student ID + Password** or **Email + Password**.
- **Password Recovery**: Built-in **Forgot Password** flow (reminds users to check their spam/junk folder if needed).
- **Cloud Sync & Offline Cache**: Keeps academic records synced across sessions while caching preferences and data locally.

### 2. Academic Dashboard (`Tracker`)
- **Live Overview Card**: Displays personalized greetings, university/student info, **Overall CGPA** with progress indicator, **Completed Semesters**, **Total Courses**, and **Total Credits**.
- **Quick Actions**:
  - **Add / Import Semester**: Add multiple courses in one form with UGC grading scale selection and mark range reference, or import single/multiple semesters via **JSON** (text paste or `.json` file picker) with a built-in **Copy AI Prompt** helper.
  - **Save Default & Restore Default**: Store a baseline semester record and revert edits whenever needed.
- **Default Transcript PDF Export**: Download or share your saved default CGPA transcript as a formatted multi-page PDF directly from the header bar.
- **Expandable Semester Cards**: View SGPA, course codes, titles, credits, letter grades, and grade points, with whole-semester editing and delete actions.

### 3. Semester Progress Tracker
- Track ongoing semester courses across **Attendance**, **Quiz 1–3**, **Presentation**, **Assignment**, **Midterm**, and **Final** marks.
- Shows obtained marks out of `100`, current grade point, remaining marks needed for `A+`, and a live semester **SGPA** progress ring.

### 4. Goal Planner & Retake Suggestions
- Compares current/default CGPA and earned credits against **Target CGPA**, **Remaining Semesters**, and **Remaining Credits**.
- When a target cannot be reached through remaining credits alone, suggests eligible **retake courses** (`B` / `3.00` or lower) with interactive toggles to simulate projected CGPA.

### 5. Personalization & In-App Updates
- **Themes**: Supports **Light Mode**, **Dark Mode**, and **Follow System Settings**.
- **In-App Updates**: Checks GitHub Releases once per day silently in the background (plus manual **Check for Updates** in **Developer Info**), downloads the APK directly inside the app, and prompts with an **Install Update** button when ready.

---

## Download & Installation

1. Open the [**Releases**](https://github.com/Hadiuzzaman304/CGPA-Tracker-Planner/releases) page.
2. Download the latest `CGPA-Tracker-Planner.apk` asset (`v1.0.1` or `v1.0.0`).
3. Install the signed APK on your Android device (Android 7.0 / API 24 or higher).

---

## Building from Source

> **Note:** Private backend configuration files, signing keystores, and personal test datasets are intentionally excluded from this public repository.

1. Open the project in **Android Studio** (or build via Gradle CLI with Android SDK `compileSdk 35` / `minSdk 24`).
2. Add your own local backend configuration (`firebase.properties` based on `firebase.properties.example`, or `app/google-services.json`) if building with cloud sync enabled.
3. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Build an APK:
   ```bash
   ./gradlew assembleDebug
   ```

---

## Developer

- **Hadiuzzaman Ome** — CSE65, Daffodil International University
- Telegram: [t.me/hadiuzzamanome](https://t.me/hadiuzzamanome)
