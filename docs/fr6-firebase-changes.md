# Firebase changes for FR6.1 and FR6.2

For the Firebase owner. The FR6.2 rules below are in `firestore.rules` and were deployed to `um-waterwatch-dev` on 2026-12-24. The steps below are kept for setting up another Firebase project.

## FR6.1 Edit sites

No change needed. The current rules already let an admin update `name`, `waterBodyId`, `lat`, `lng`, `description`, `active` and `demo`, and refuse everyone else. The app sends only the fields that changed.

## FR6.2 Flag observations

Without the block below, the rules let only admins set `flagged` and `flagReason` on an observation. Members have nowhere to report a problem, and there is no record of a review. In a project where the block below is not deployed, a member's report fails with "Could not send the report" and the admin's list shows "Could not load the reports".

### 1. New collection `observationFlags/{observationId}_{reporterUid}`

Firestore creates it with the first flag, so there is nothing to set up in the console.

| Field | Type | Notes |
|---|---|---|
| observationId | string | The flagged observation |
| reporterUid | string | Who flagged it. Only they and admins can read the document |
| reason | `incorrect` \| `wrong_place` \| `inappropriate` \| `other` | |
| note | string? | Up to 500 characters. Required for `other` |
| status | `open` \| `upheld` \| `dismissed` | Created as `open` |
| reviews | list of `{status, byUid, at, note}` | One entry per admin decision, never removed. `at` is device time |
| createdAt | timestamp | Server time |
| reviewedAt | timestamp? | Server time of the latest decision |
| demo | boolean | |

The id holds the observation and the reporter, so a second flag by the same person is an update, which the rules refuse.

### 2. New rules

This is in `firestore.rules`, after the `observations` block. It uses helper functions that were already in the file.

```
    // ---------- observationFlags/{observationId}_{reporterUid} ----------

    function flaggedObservation(observationId) {
      return /databases/$(database)/documents/observations/$(observationId);
    }

    // FR6.2: any member, once per observation. The observation itself is not touched.
    function isValidNewFlag(flagId) {
      let d = incoming();
      return hasExactly(['observationId', 'reporterUid', 'reason', 'note', 'status', 'reviews',
          'createdAt', 'reviewedAt', 'demo'])
        && d.reporterUid == myUid()
        && d.observationId is string
        && flagId == d.observationId + '_' + myUid()
        && exists(flaggedObservation(d.observationId))
        && d.reason in ['incorrect', 'wrong_place', 'inappropriate', 'other']
        && isOptionalString(d.note, 500)
        && (d.reason != 'other' || (d.note is string && d.note.size() > 0))
        && d.status == 'open' && d.reviews == [] && d.reviewedAt == null
        && isNewRecord();
    }

    // One decision is added and earlier ones stay. The observation must agree with it
    // once the whole transaction is applied, unless it no longer exists.
    function isValidFlagDecision() {
      let d = incoming();
      let before = resource.data.reviews;
      let entry = d.reviews[before.size()];
      return changedKeys().hasOnly(['status', 'reviews', 'reviewedAt'])
        && d.status in ['upheld', 'dismissed']
        && d.reviewedAt == request.time
        && d.reviews.size() == before.size() + 1
        // An empty list cannot be sliced.
        && (before.size() == 0 || d.reviews[0:before.size()] == before)
        && entry.keys().hasAll(['status', 'byUid', 'at', 'note'])
        && entry.keys().hasOnly(['status', 'byUid', 'at', 'note'])
        && entry.status == d.status
        && entry.byUid == myUid()
        && isDeviceTime(entry.at)
        && isOptionalString(entry.note, 500)
        && ((d.status == 'dismissed' && !exists(flaggedObservation(d.observationId)))
          || getAfter(flaggedObservation(d.observationId)).data.flagged == (d.status == 'upheld'));
    }

    match /observationFlags/{flagId} {
      allow read: if (isMember() && resource.data.reporterUid == myUid()) || isAdmin();
      allow create: if isMember() && isValidNewFlag(flagId);
      allow update: if isAdmin() && isValidFlagDecision();
      allow delete: if false;
    }
```

The existing `observations` rule stays as it is.

### 3. Indexes

None. The three queries (`reporterUid ==`, `status ==`, and newest by `createdAt`) use automatic single-field indexes.

### 4. Test and deploy

1. Done: the block is in `firestore.rules`.
2. Run `npm test` in `tools/rules-test`. The FR6.2 tests in `test/observation-flags.test.js` were skipped until the block was there, so they run now.
3. Deploy with `firebase deploy --only firestore:rules`.

## For you to decide

- **Flagging your own observation is allowed.** No requirement forbids it, and it lets people report their own mistake. The admin sees that the observer reported it. To forbid it, add `&& get(flaggedObservation(d.observationId)).data.uid != myUid()` to `isValidNewFlag`, and ask for the button to be hidden in the app.
- **The admin's note is not private.** It is stored in the flag, which the reporter can read, and in `observations.flagReason`, which every member can read through Firestore. The app shows it only to admins.
- **An admin can still set `flagged` directly**, for example from the console or another client, without a review record. The app never does. Such observations, including the two in the demo data, do not appear in the review list.
