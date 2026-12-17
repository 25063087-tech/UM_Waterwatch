# UM WaterWatch

Android application skeleton for UM WaterWatch, Track 3.

Users will submit water quality observations, report wildlife sightings, view observation sites on a map, report environmental incidents, join environmental events, and review their own activity. This repository currently contains the application foundation only. Observation entry, wildlife sightings, and Google Maps are not implemented. Firestore collections are owned by Track 6 and described in [docs/firestore-schema.md](docs/firestore-schema.md).

## Stack

- Kotlin, Jetpack Compose, and MVVM
- Navigation Compose
- Hilt
- WorkManager
- Firebase Authentication, Cloud Firestore, and Cloud Storage, once configuration is present
- Gradle Kotlin DSL

The UI and dependency-injection choices stay in the app module so they can be replaced without a data-model migration.

## Package

`my.edu.um.waterwatch`

Register this exact application id in Firebase before changing it. minSdk is 26.

## Open the project

1. Install Android Studio with Android SDK Platform 37 and Build Tools 36. The Compose BOM in this project is 2026.09.00 so it compiles against platform 37.0. BOM 2026.11.01 needs platform 37.1 or newer.
2. Open this directory. Studio will use the Gradle wrapper (Gradle 9.6.0).
3. Let Gradle sync finish.
4. Run the `app` configuration on a device or emulator with Android 8.0 or newer.

The app opens on Map. The bottom bar switches between Map, Log, Events, and Me. Log opens the observation screen directly.

## Firebase configuration from Track 2

This project does not contain a Firebase project id or API key. The app builds and launches without Firebase. Authentication, Firestore, and Storage are added to the build only when this file exists:

`app/google-services.json`

Ask Track 2 for:

- A Firebase Android app registered with application id `my.edu.um.waterwatch`
- The matching `google-services.json`, placed at `app/google-services.json`
- Firebase Authentication, Cloud Firestore, and Cloud Storage enabled on that project

Do not invent a `google-services.json`. Do not commit a file from a different Firebase project. After the file is added, sync Gradle again. The Google Services plugin and the Firebase libraries are applied automatically.

A Google Maps SDK key is not required for this skeleton. It will be needed when the map feature is built.

Location permission is not requested yet. The location package can calculate distance, choose the nearest site, and flag a reading more than 100 metres from a site. Reading the device GPS is not implemented.

## Git

Work continues on `feature/M2-app-skeleton`. Do not commit this work to `main`.
