# Seed script

**Owner:** Track 6. Fills Firestore with demo data that follows schema v1 (`docs/firestore-schema.md`). Every document has `demo: true`, so exports and pilot counts can leave it out.

## What it writes

About 225 documents, the same ones every run:

| Collection | Count | Notes |
|---|---|---|
| `users` | 15 | 12 members, 2 stewards, 1 admin. Profiles only, no Auth accounts. Emails end in `@demo.invalid` |
| `waterBodies` | 3 | Tasik Varsiti, Sungai Pantai, Anak Air Batu |
| `sites` | 4 | One in each condition: good, watch, concern, no data |
| `observations` | ~110 | 8 weeks; about 8% off-site, 2 flagged by the admin |
| `sightings` | 48 | |
| `stewardReadings` | 24 | Weekly at three sites, inside `StewardReadingRanges` |
| `incidents` | 5 | One in each status, with history |
| `events` | 2 | One past clean-up with an outcome and check-ins, one upcoming walk. Each has its `private/checkin` secret and registrations |

The site conditions are worked out with the proposal 6.3 rule (`src/condition.js`), so the seed can check that each demo site shows a different one. The app does not read them: it applies the same rule to the observations itself (`sites/ConditionRule.kt`), without the incident part. Observations count for 14 days, so seed again before a demo to bring the colours back.

**The sites in `data/places.json` are real places** from Track 1's site list (21 December 2026), not yet confirmed by Water Warriors. The lake and stream outlines come from OpenStreetMap (© OpenStreetMap contributors, ODbL). The observations and conditions seeded for them are made up. Keep the ids once data exists.

## Run it

Needs Node 20 or later.

```sh
cd tools/seed
npm install
npm test                       # checks the documents against the Kotlin schema
```

**Local emulator** (no credentials needed):

```sh
firebase emulators:start --only firestore      # in another terminal, port 8080
npm run seed -- --emulator
```

**Real project** (dev or demo). Use your own Google login, not a key file:

```sh
gcloud auth application-default login
npm run seed -- --project um-waterwatch-dev --yes
```

`--yes` is required for a real project, so a typo cannot write there by accident.

Other options: `--dry-run --out seed.json` builds the documents without writing; `--no-wipe` keeps earlier demo documents; `--seed <n>` gives a different but repeatable data set.

## Safe to re-run

- Before writing, it deletes only documents with `demo == true` (and the subcollections of demo events). Real data is never touched.
- Ids are fixed (`demo-obs-0001`, ...), so running it twice gives the same data, never duplicates.
- The Admin SDK skips security rules, so the seed can write server-only fields such as `condition` and backdated `createdAt`.

## When the schema changes

`test/schema-contract.test.js` reads field names, enum values and reading ranges straight from `app/src/main/java/.../core/model`. If someone changes the schema without updating the seed, `npm test` fails and names the field.
