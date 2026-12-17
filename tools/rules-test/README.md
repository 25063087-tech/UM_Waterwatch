# Security rules tests

Tests for `firestore.rules` (repo root), run on the Firestore emulator. Each test that covers a test-plan case is named after it (TC-01, TC-02, ...).

```sh
cd tools/rules-test
npm install
npm test          # starts the emulator, runs the tests, stops it (needs the Firebase CLI and Java)
```

The emulator prints `PERMISSION_DENIED` for every request a test expects to be refused. Only the `ℹ pass / fail` summary at the end matters.

## What the rules enforce

- **Sign-in:** reading needs a signed-in user. Writing data needs a verified UM email: `@siswa.um.edu.my` or `@um.edu.my` (FR1.1, TC-11, TC-12).
- **Roles:** from the `role` custom claim set by the setRole function. No claim means member.
- **Shape:** observations, sightings, incidents, readings and registrations must have exactly the schema v1 keys, valid enum values, a server `createdAt` and `demo == false`.
- **NFR2:** a record can't be rewritten once created. The owner can only attach `photoUrl`, once.
- **Off-site:** `offSiteFlag` must equal `distanceFromSiteM > 100` (TC-02, TC-03).
- **Steward readings:** stewards and admins only (TC-01), within `StewardReadingRanges` (TC-24).
- **Incidents:** start as `new`. Only admins change the status, and each change appends exactly one history entry (TC-04, TC-05). Members read only their own.
- **Events:** registration and the `registeredCount` change must happen in one batch or transaction, and never past capacity. QR check-in must match the private secret, during the event ±1 hour (TC-08). Only admins record outcomes (TC-09).
- **Sites:** admins edit the editable fields but never the condition, which belongs to the condition function.

The Admin SDK (seed script, Cloud Functions) skips these rules.

## When the schema changes

The key lists and enum values in `firestore.rules` repeat `core/model`. Change both in the same PR and add a test here.
