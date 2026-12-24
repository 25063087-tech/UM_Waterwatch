# Firestore schema v1

**Owner:** Track 6 (database). **Status:** draft for review by Track 2 and Track 3. It becomes frozen once both approve the pull request.
**Code:** `app/src/main/java/my/edu/um/waterwatch/core/model/` (models) and `core/model/firestore/` (field names and codecs).

This document extends proposal section 6.6. Where the two differ, this document wins, and the reason is listed under [Changes from proposal 6.6](#changes-from-proposal-66).

## How the app reads and writes documents

The models are plain Kotlin data classes. They do not import Firebase, for two reasons:

1. The Firebase libraries are only on the build classpath when `app/google-services.json` exists, and that file is not committed because the repository is public. Plain models compile on every machine.
2. Firestore's automatic mapping (`toObject()`) has traps that would break the contract with the TypeScript functions and the seed script:
   - It names a Kotlin property `pH` as `ph`.
   - It stores enums as `IN_PROGRESS` rather than `in_progress`.
   - It crashes a whole list when one document holds an enum value the app does not know.

Instead, each collection has a codec that names every stored key explicitly:

```kotlin
// Write: generate the id on the device, then set(). A retry overwrites itself (NFR2).
val ref = db.collection(FirestoreCollections.OBSERVATIONS).document()
ref.set(ObservationCodec.encode(observation.copy(id = ref.id), FieldValue.serverTimestamp()))

// Read one document.
val site = SiteCodec.decode(snapshot.id, snapshot.schemaData())

// Read a list: a document that breaks the schema is skipped instead of crashing the screen.
val sites = query.get().await().documents.mapNotNull { SiteCodec.decodeOrNull(it.id, it.schemaData()) }
```

### Reading documents

Snapshots return `com.google.firebase.Timestamp`, which `core/model` cannot see. Convert timestamps to `java.util.Date` once, in the Firebase data layer (Track 3's repositories):

```kotlin
fun DocumentSnapshot.schemaData(): Map<String, Any?> =
    data.orEmpty().mapValues { (_, value) -> value.withDates() }

private fun Any?.withDates(): Any? = when (this) {
    is Timestamp -> toDate()
    is Map<*, *> -> entries.associate { (key, value) -> key.toString() to value.withDates() }
    is List<*> -> map { it.withDates() }
    else -> this
}
```

If a `Timestamp` reaches a decoder unconverted, decoding throws `IllegalStateException`. It deliberately fails loudly instead of reading as null.

## Conventions

- **Field names:** camelCase, as in proposal 6.6. Use the constants in `FirestoreSchema.kt` (for example `ObservationFields.SITE_ID`), never string literals.
- **Enums:** stored as lowercase snake_case strings (the `wire` value). A stored value never changes once data exists.
- **Document ids:**
  - Observations, sightings and incidents use ids generated on the device (`collection.document()`), written with `set()`, so offline retries cannot duplicate (NFR2).
  - A registration's id is the user's uid.
  - Sites and water bodies use readable slugs, for example `tv-boathouse`.
- **Times:**
  - `createdAt` / `registeredAt` are server timestamps. They read as `null` on the device until the record has synced, so sort unsynced records by `deviceTime`.
  - Other times are written from the device as `Date`.
  - Firestore cannot store a server timestamp inside an array.
- **Positions:** stored as two numbers, `lat` and `lng`, never as a GeoPoint. In Kotlin they become `Coordinates`, so `nearestSite(origin, sites) { it.position }` works directly.
- **Optional fields** are written as explicit `null`, so every document in a collection has the same keys. This keeps CSV export columns stable.
- **Demo data:** every document has `demo` (boolean). The seed script sets `true`, the app writes `false`, and exports (FR6.3) and pilot counts filter on `demo == false`.

## Collections

`R` = required. `S` = set by the server. Writers are what the security rules should allow.

### `users/{uid}`
| Field | Type | | Notes |
|---|---|---|---|
| name | string | | May be empty |
| email | string | R | Never exported |
| age | integer? | | 13–120. Asked at sign-up; editable on the Me tab |
| bio | string? | | Up to 500 characters. Optional; null when removed |
| role | `member` \| `steward` \| `admin` | R | Decides what the user may do. The rules read it (FR1.3) |
| language | `en` \| `ms` | R | |
| fcmToken | string? | | Required key at sign-up. The app writes null while push notifications are disabled. |
| createdAt | timestamp | S | |
| demo | boolean | | |

Writers: the user creates their own profile with role `member` at sign-up (before verifying their email), writing every key, with `age` and `bio` as explicit null when unset. Once verified they may change `name`, `age`, `bio`, `language` and `fcmToken`. Only an admin changes `role`, and never their own; nobody changes `email`. Readable by the user (UM email) and admins only. Passwords are never stored here: Firebase Authentication holds them.

### `waterBodies/{id}`
| Field | Type | | Notes |
|---|---|---|---|
| name | string | R | Tasik Varsiti, Sungai Pantai, Anak Air Batu |
| type | `lake` \| `stream` | R | |
| outline | list of `{lat, lng}` | | Traced on Google Maps |
| demo | boolean | | |

### `sites/{siteId}`
| Field | Type | | Notes |
|---|---|---|---|
| name | string | R | |
| waterBodyId | string | R | Id in `waterBodies` |
| lat, lng | number | R | Traced on Google Maps |
| description | string | | "About this ecosystem" (FR4.2) |
| active | boolean | | Missing reads as `true`; admins retire a site by setting `false` (FR6.1) |
| condition | `good` \| `watch` \| `concern` \| `no_data` | S | Written by the seed script only, and not shown: the app works the condition out from observations (see [enum values](#enum-values)). Missing reads as `no_data` |
| conditionReason | see [enum values](#enum-values) | S | A code, so the app can show it in English or Malay |
| conditionObservationCount | integer | S | Observations the condition is based on (proposal 6.5) |
| conditionUpdatedAt | timestamp | S | |
| demo | boolean | | |

Admins write the editable fields with `SiteCodec.encodeEditableFields()` and `SetOptions.merge()`, so they never overwrite the condition.

### `observations/{id}`
| Field | Type | | Notes |
|---|---|---|---|
| siteId | string | R | |
| uid | string | R | |
| colour | `clear` \| `brown` \| `green` \| `grey` | R | Same options as the form's tiles |
| clarity | `clear` \| `cloudy` \| `murky` | R | |
| smell | `none` \| `earthy` \| `sewage` \| `chemical` | R | What kind of smell |
| litter | `none` \| `some` \| `alot` | R | |
| film, algae, deadFish | boolean | | Missing reads as `false` |
| photoUrl | string? | | Set when the queued upload finishes. The rules accept only a `drive.google.com/thumbnail` link that the photo service signed for this report, here and in the other collections. A new report always has `null` |
| note | string? | | |
| lat, lng | number | R | Device GPS when the observation was made |
| distanceFromSiteM | number | R | Distance from lat/lng to the site |
| offSiteFlag | boolean | R | `true` when the distance is over 100 m |
| createdAt | timestamp | S | |
| deviceTime | timestamp | R | |
| flagged | boolean | | Admin only (FR6.2). Flagged observations are left out of conditions and charts |
| flagReason | string? | | Admin only |
| demo | boolean | | |

### `observationFlags/{observationId}_{reporterUid}`
What members report about an observation, and the admins' decisions (FR6.2). The rules for it are deployed. Fields and rules: [fr6-firebase-changes.md](fr6-firebase-changes.md).

### `photoService/signing`
One field, `key` (string): the secret that signs photo links. Set by hand in the Firebase console, and no app user can read it. See [tools/drive-photos](../tools/drive-photos/README.md#the-signing-key).

### `sightings/{id}`
| Field | Type | | Notes |
|---|---|---|---|
| siteId, uid | string | R | |
| species | `bird` \| `fish` \| `turtle` \| `frog` \| `lizard` \| `snake` \| `insect` \| `mammal` \| `other` | R | Temporary animal groups until an approved UM species list exists |
| count | integer | R | |
| photoUrl | string? | | |
| lat, lng | number? | | Both or neither |
| createdAt | timestamp | S | |
| deviceTime | timestamp | R | |
| demo | boolean | | |

### `incidents/{id}`
| Field | Type | | Notes |
|---|---|---|---|
| type | `discharge` \| `oil_chemical_film` \| `litter_buildup` \| `blocked_trash_trap` \| `dead_fish` \| `animal_release` \| `other` | R | |
| lat, lng | number | R | |
| siteId | string? | | |
| photoUrl | string? | | Optional so a report can be made offline |
| description | string | | |
| reporterUid | string | R | Members may read only their own incidents |
| status | `new` \| `assigned` \| `in_progress` \| `resolved` | R | Created as `new`; admins change it |
| assignedTo | `water_warriors` \| `jpphb` \| null | | Admin only |
| history | list of `{status, byUid, at, assignedTo}` | | Append with `arrayUnion(IncidentCodec.encodeHistoryEntry(...))`. `at` is device time |
| createdAt | timestamp | S | |
| deviceTime | timestamp | R | |
| statusUpdatedAt | timestamp? | S | Server time of the latest status change |
| demo | boolean | | |

### `stewardReadings/{id}`
| Field | Type | | Notes |
|---|---|---|---|
| siteId, uid | string | R | Stewards only |
| pH | number? | | 0 to 14 |
| tempC | number? | | 15 to 40 °C |
| turbidityNTU | number? | | 0 to 1000 NTU |
| doMgL | number? | | 0 to 20 mg/L |
| method | string | R | Kit or meter used |
| createdAt | timestamp | S | |
| deviceTime | timestamp | R | |
| demo | boolean | | |

The ranges live in `StewardReadingRanges` and are draft values until the test kits are confirmed. The security rules should apply the same ranges (TC-24).

### `events/{id}`
| Field | Type | | Notes |
|---|---|---|---|
| title | string | R | |
| type | `cleanup` \| `monitoring` \| `talk` | R | |
| siteId | string | R | |
| start, end | timestamp | R | |
| capacity | integer | R | |
| registeredCount | integer | | Incremented in the registration transaction |
| description | string | | |
| outcome | `{participants, hours, litterKg?, bags?}` or null | | Organiser records it after the event (FR5.3) |
| demo | boolean | | |

### `events/{eventId}/registrations/{uid}`
| Field | Type | | Notes |
|---|---|---|---|
| eventId | string | R | Lets a collection-group query find a user's events |
| uid | string | R | Must equal the document id |
| registeredAt | timestamp | S | |
| checkedInAt | timestamp? | | Set at check-in |
| checkInCode | string? | | The scanned QR secret; rules compare it with the private secret |
| demo | boolean | | |

### `events/{eventId}/private/checkin`
| Field | Type | | Notes |
|---|---|---|---|
| secret | string | R | Admins only. Shown as the organiser's QR code |

## Enum values

Every value list is in the collection tables above. The site condition reasons are:

| conditionReason | Condition | Rule (proposal 6.3) |
|---|---|---|
| `pollution_signs` | concern | Film, discharge or dead fish in the last 14 days |
| `heavy_litter` | concern | At least 3 "a lot of litter" observations |
| `warning_signs` | watch | At least 3 observations of algae, bad smell, unusual colour or some litter |
| `no_issues` | good | At least 3 observations and none of the above |
| `too_few_observations` | no_data | Fewer than 3 observations |

The app applies this rule itself (`sites/ConditionRule.kt`), because a server function needs the paid Firebase plan. The map and the site page both use it, on non-flagged observations with `createdAt` in the last 14 days. Nothing is written back to `sites`. Until decision 1 below is confirmed, incidents do not change a site's condition in the app: members can read only their own incidents (decision 5), so two people would see different conditions for the same site. The seed script's copy of the rule does count them.

"Unusual colour" means `grey` (`WaterColour.unusual`). "Bad smell" means `sewage` or `chemical` (`WaterSmell.bad`).

## Changes from proposal 6.6

| Change | Reason |
|---|---|
| `demo` on every collection | Work division: every seeded record is marked demo. Exports and pilot counts filter on it |
| `deviceTime` on sightings, incidents and steward readings | NFR2: show and sort records before they sync |
| `lat`/`lng` on sightings (optional) | NFR2: records carry a GPS position |
| `incidents.photoUrl` optional; `statusUpdatedAt` added | Offline reports; Firestore cannot put a server timestamp inside `history[]` |
| `history[]` entries are `{status, byUid, at, assignedTo}` | 6.6 did not define them |
| `users.counts` removed | Nothing was assigned to write it, it could not hold the distinct-site count FR2.3 needs, and the client could fake it. The Me tab computes counts from the user's own documents |
| `events.qrSecret` moved to `events/{id}/private/checkin` | Every member can read the event document, so the secret would be visible and check-in could be faked |
| `events.registeredCount` added | A client transaction cannot count a subcollection, which the capacity check needs (FR5.2) |
| `eventId`, `uid`, `checkInCode` on registrations | The Me tab's "clean-ups joined" query, and the QR check-in rule |
| `conditionReason` is a code; `conditionObservationCount` added | English and Malay explanations; proposal 6.5 shows the observation count |
| Enum values defined for colour, clarity, smell and event type | 6.6 named the fields but not their values. Colour, clarity, smell and species match the form's tiles (agreed 2026-12-13) |

## Decisions to confirm before freezing

| # | Question | Who | Proposed answer |
|---|---|---|---|
| 1 | Proposal 6.3 says "verified" film, discharge or dead fish. Observations have no verified flag, and discharge exists only as an incident type. What counts? | T2 | Non-flagged observations with `film` or `deadFish`, plus incidents of type `discharge`, `oil_chemical_film` or `dead_fish` at the site whose status has moved past `new` |
| 2 | Colour, clarity and smell values, and which count toward Watch | T5, T2 | **Decided 2026-12-13:** the form's options. Grey counts as unusual; sewage and chemical count as a bad smell |
| 3 | Check-in: QR secret in a private document, checked by the rule against `checkInCode` and the event date | T2, T4 | As above |
| 4 | Must every checklist item be answered? | T3, T5 | Yes: colour, clarity, smell and litter are required |
| 5 | Members read only their own incidents | T2 | Yes, so the reporter stays hidden from other members |
| 6 | Site descriptions are one language. Add `descriptionMs`? | T5 | Open |
| 7 | Firebase on the build classpath | T3 | The models do not need it. Repositories add the `schemaData()` helper above |

## Queries and the indexes they need

For Track 2's `firestore.indexes.json`:

| Query | Used by | Index |
|---|---|---|
| observations where `siteId ==` and `flagged == false` and `createdAt >=` 14 days ago | Site page condition and charts (8 weeks) | siteId ASC, flagged ASC, createdAt DESC |
| observations where `createdAt >=` 14 days ago | Map conditions, all sites | Single field, automatic |
| users where `email ==` | Manage roles (admins) | Single field, automatic |
| observations where `uid ==` order by `createdAt` desc | Me tab history | uid ASC, createdAt DESC |
| observations where `offSiteFlag == true` order by `createdAt` desc | Admin review | offSiteFlag ASC, createdAt DESC |
| observations, readings, incidents where `demo == false` and `createdAt` in a range | CSV export (FR6.3), pilot counts | demo ASC, createdAt ASC (each collection) |
| sightings where `siteId ==` order by `createdAt` desc | Site page | siteId ASC, createdAt DESC |
| stewardReadings where `siteId ==` order by `createdAt` desc | Site page | siteId ASC, createdAt DESC |
| incidents where `reporterUid ==` order by `createdAt` desc | My incidents | reporterUid ASC, createdAt DESC |
| incidents where `status in [...]` order by `createdAt` desc | Admin list | status ASC, createdAt DESC |
| events where `start >=` now order by `start` | Events list | Single field, automatic |
| collection group `registrations` where `uid ==` | Me tab clean-ups | Collection-group single-field exemption on `uid` |

## Changing the schema after it is frozen

1. Open a pull request that changes `core/model`, this document and `FirestoreContractTest` together. Track 2 and Track 3 review it.
2. Never change or reuse a stored enum value or field name that already has data. Add a new one instead.
3. Adding an enum value: update the app first. An older app reads a document with an unknown value as a schema violation and skips it in lists.
4. Tell Track 2 so the rules, functions and seed script change in the same week.
