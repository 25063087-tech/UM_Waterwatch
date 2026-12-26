# Security rules tests

Tests for `firestore.rules` (repo root), run on the Firestore emulator. Each test that covers a test-plan case is named after it (TC-01, TC-02, ...).

```sh
cd tools/rules-test
npm install
npm test          # starts the emulator, runs the tests, stops it (needs the Firebase CLI and Java)
```

On Windows the emulator's Java process can keep running after the tests and hold port 8080. If the next run says the port is taken, end that process.

The emulator prints `PERMISSION_DENIED` for every request a test expects to be refused. Only the `ℹ pass / fail` summary at the end matters.

## What the rules enforce

- **Sign-in:** reading and writing data need a verified UM email: `@siswa.um.edu.my` or `@um.edu.my` (FR1.1, TC-11, TC-12). The one exception is `users/{uid}`: a new UM user creates and reads their own profile before verifying.
- **Profiles:** created as `member` with every key; `age` 13–120 and `bio` up to 500 characters, both optional. Only the verified owner edits `name`, `age`, `bio`, `language` and `fcmToken`.
- **Roles:** from `users/{uid}.role`. No profile means member. Only a verified admin changes a role, never their own, and nothing else in that profile (FR1.3, TC-14). A `role` claim in the sign-in token is ignored.
- **Shape:** observations, sightings, incidents, readings and registrations must have exactly the schema v1 keys, valid enum values, a server `createdAt` and `demo == false`.
- **NFR2:** a record can't be rewritten once created. The owner can only attach `photoUrl`, once.
- **Photo links:** only a link that the photo service signed for that report. The tests run the real `tools/drive-photos/Code.gs`, so they fail if the script and the rules stop agreeing. Nobody can read the signing key.
- **Off-site:** `offSiteFlag` must equal `distanceFromSiteM > 100` (TC-02, TC-03).
- **Steward readings:** stewards and admins only (TC-01), within `StewardReadingRanges` (TC-24).
- **Incidents:** start as `new`. Only admins change the status, one step at a time: `new`, `assigned`, `in_progress`, `resolved`. The team is chosen when it is assigned and then stays the same. Each change appends exactly one history entry (TC-04, TC-05). Members read only their own.
- **Events:** only admins create them, with a title, a known type and site, at least one place and an end after the start (FR5.1). Registration and the `registeredCount` change must happen in one batch or transaction, and never past capacity. QR check-in must match the private secret, during the event ±1 hour (TC-08). Only admins record outcomes (TC-09).
- **Observation flags:** a member flags an observation once and reads only their own flags. Only admins decide. Each decision adds one review entry and must agree with the observation's `flagged` value (FR6.2).
- **Sites:** admins edit the editable fields but never the condition, which the app works out from observations (FR4.1).

The Admin SDK (seed script) skips these rules.

## When the schema changes

The key lists and enum values in `firestore.rules` repeat `core/model`. Change both in the same PR and add a test here.
