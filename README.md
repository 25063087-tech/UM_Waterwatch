# UM WaterWatch

Android app for UM WaterWatch (WIA2007 group project). UM students and staff log water observations and wildlife sightings at campus water sites, see the sites on a map, report incidents, join events, and review their own activity.

Firestore collections are owned by Track 6 and described in [docs/firestore-schema.md](docs/firestore-schema.md). Track 5's screens are described in [docs/track-5-ui-ux.md](docs/track-5-ui-ux.md).

## What works today

"Tested" means automated tests cover the logic or the security rules. It does not mean the feature was tried on the live Firebase project.

| Requirement | Status | Code |
|---|---|---|
| FR1.1 Sign-up with a UM email, verification, login, profile | Done | `auth/`, `profile/` |
| FR1.2 Password reset by email | Done | `auth/` |
| FR1.3 Roles: member, steward, admin | Done in code, tested. The rules are deployed. Needs a first admin (below) | `auth/`, `core/session/` |
| FR2.1 Water observation, GPS, 100 m off-site flag, photo | Done | `observe/` |
| FR2.2 Wildlife sighting | Done | `wildlife/` |
| FR2.3 My activity | Done | `profile/` |
| FR3.1 Report an incident, also offline | Done | `incident/` |
| FR3.2 Admin assigns and resolves incidents | Done, tested. No push notifications | `incident/` |
| FR3.3 My incidents, updated live | Done. No push notifications | `incident/` |
| FR4.1 Map with site conditions | Done, tested. Incidents do not affect a condition yet (below) | `sites/` |
| FR4.2, FR4.3 Site page, trends, steward readings | Done | `sites/page/`, `sites/readings/` |
| FR5.1 Admin creates events | Done, tested. No push notifications: new events appear live in the Events tab | `events/` |
| FR5.2, FR5.3 Registration, QR check-in, results | Done. The QR scan has not been tried on two phones | `events/` |
| FR6.1 Edit sites | Done | `sites/admin/` |
| FR6.2 Flag observations | Done. The rules are deployed ([details](docs/fr6-firebase-changes.md)) | `flags/` |
| FR6.3 CSV export | Not started | |

### Known limits

- **Free plan only.** The project stays on the Firebase Spark plan, so there are no Cloud Functions, push notifications or Firebase Storage.
- **Conditions and quota.** Opening the Map tab reads the last 14 days of observations. Spark allows 50,000 document reads a day, so with 200 recent observations that is about 250 map openings a day.
- **Conditions offline** use only the observations already on the phone.
- **Decision needed:** whether incidents should count toward a site's condition ([schema](docs/firestore-schema.md), decision 1).
- **Events** cannot be edited or cancelled in the app. No requirement asks for it.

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

## Deploy the security rules

The app and `firestore.rules` must match. Someone with access to the Firebase project deploys them, which is free:

```sh
firebase deploy --only firestore:rules,firestore:indexes --project <project id>
```

Report photos also need the [signing key](tools/drive-photos/README.md#the-signing-key). Without it the rules refuse every new photo link; reports still save.

## Roles and the first admin

A person's role is the `role` field of `users/{uid}`: `member`, `steward` or `admin`. Admins change other people's roles in the app (Me, Manage roles). The rules refuse everyone else, and nobody can change their own.

The first admin cannot be made in the app. After that person has signed up, a project owner sets `role` to `admin` in the Firebase console, spelled exactly like that. It works without signing in again. A `role` custom claim from an earlier setup is no longer read, so those users need the field set too.

## Demo data and tests

All of these work on Windows, macOS and Linux:

| What | Command |
|---|---|
| App build, unit tests and lint | `./gradlew assembleDebug testDebugUnitTest lintDebug` |
| Seed script tests | `cd tools/seed`, then `npm install` and `npm test` |
| Security rules tests (Firebase CLI and Java) | `cd tools/rules-test`, then `npm install` and `npm test` |
| Fill the local emulator with demo data | `cd tools/seed`, then `node seed.js --emulator` |

[tools/seed](tools/seed/README.md) explains how to seed a real project. It replaces only documents marked `demo: true`, and running it twice gives the same documents.

`local.properties` holds this computer's SDK path. Android Studio writes it and git ignores it. In that file on Windows, write the colon as `C\:`.

## Git

Never commit straight to `main`. Work on a feature branch named after the module and requirement, for example `feature/M2-offline-retry`, and merge through a pull request with one reviewer (see the 6-track work division). Tag commit messages with the requirement, for example `M2: reuse the observation id on retry (NFR2)`.
