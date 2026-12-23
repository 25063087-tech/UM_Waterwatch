# UM WaterWatch

Android app for UM WaterWatch (WIA2007 group project). UM students and staff log water observations and wildlife sightings at campus water sites, see the sites on a map, and review their own activity. Incident reports and events are being built by Track 4.

Firestore collections are owned by Track 6 and described in [docs/firestore-schema.md](docs/firestore-schema.md). Track 5's screens are described in [docs/track-5-ui-ux.md](docs/track-5-ui-ux.md).

## What works today

| Area | Status | Code |
|---|---|---|
| Sign-up, login, UM email verification, profile (FR1.1) | Done | `auth/`, `profile/` |
| Bottom navigation: Map, Log, Events, Me | Done | `core/navigation/` |
| Water observation checklist, GPS, nearest site, 100 m off-site flag (FR2.1) | Done; photos upload to Google Drive | `observe/` |
| Wildlife sighting (FR2.2) | Done; photos upload to Google Drive | `wildlife/` |
| Me tab history and counts (FR2.3) | Done; clean-ups joined waits for events | `profile/` |
| Map with site pins and Browse sites (FR4.1) | Partial: no condition colours, water-body outlines or Report incident button yet | `sites/map/` |
| Site page and steward readings (FR4.2, FR4.3) | Done (Track 5) | `sites/page/`, `sites/readings/` |
| Events and incidents (FR3, FR5) | Not started (Track 4) | `events/`, `incident/` |

## Stack

- Kotlin, Jetpack Compose, MVVM
- Navigation Compose
- Hilt
- Firebase Authentication and Cloud Firestore
- MapLibre Native with the OpenFreeMap Liberty style (no API key or billing)
- Android's own location service (no Play services location)
- WorkManager for the photo upload queue. Photos go to Google Drive, because Firebase Storage needs the paid plan. Set it up with [tools/drive-photos](tools/drive-photos/README.md); without it the app works and photos stay on the phone
- Gradle Kotlin DSL

## How the code is organised

Each screen has a ViewModel, and each ViewModel talks to a repository interface. Hilt binds the interfaces in `core/di/AppModule.kt`.

The site, observation, sighting and Me tab repositories are "session" repositories. They use Firestore when a user with a verified `@um.edu.my` or `@siswa.um.edu.my` email is signed in. Otherwise (demo mode, or a build without Firebase) they use in-memory data and demo sites that are lost when the app closes.

Observations and sightings get their document id on the device. A retry sends the same id, and the security rules allow only a create, so a record is never stored twice (NFR2).

## Package

`my.edu.um.waterwatch`

Register this exact application id in Firebase before changing it. minSdk is 26.

## Build and run

1. Install Android Studio with Android SDK Platform 37 and Build Tools 36. The Compose BOM in this project is 2026.09.00 so it compiles against platform 37.0. BOM 2026.11.01 needs platform 37.1 or newer.
2. Open this directory. Studio uses the Gradle wrapper (Gradle 9.6.0) and its own JDK.
3. Let Gradle sync finish.
4. Run the `app` configuration on a device or emulator with Android 8.0 or newer.

From a terminal, Gradle 9 needs JDK 17 or newer. If `java -version` shows an older version, point `JAVA_HOME` at Android Studio's JDK first. In PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testDebugUnitTest
```

## Firebase configuration from Track 2

This repository does not contain a Firebase project id or API key. Without Firebase configuration the app builds and starts in demo mode. To connect to Firebase, add:

`app/google-services.json`

Ask Track 2 for the file of the Firebase Android app registered with application id `my.edu.um.waterwatch`. The file is git-ignored: never commit it, and never use a file from a different Firebase project. Sync Gradle again after adding it.

## Git

Never commit straight to `main`. Work on a feature branch named after the module and requirement, for example `feature/M2-offline-retry`, and merge through a pull request with one reviewer (see the 6-track work division). Tag commit messages with the requirement, for example `M2: reuse the observation id on retry (NFR2)`.
