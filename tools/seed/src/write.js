// Writes generated documents to Firestore and removes earlier demo data.

const BATCH_LIMIT = 400;

/** Top-level collections the seed writes. Wipe only touches documents with demo == true. */
export const SEEDED_COLLECTIONS = [
  'users',
  'waterBodies',
  'sites',
  'observations',
  'sightings',
  'incidents',
  'stewardReadings',
  'events',
];

/** set() every document, in batches. Fixed ids make a re-run overwrite, never duplicate. */
export async function writeDocs(db, docs) {
  for (let i = 0; i < docs.length; i += BATCH_LIMIT) {
    const batch = db.batch();
    for (const { path, data } of docs.slice(i, i + BATCH_LIMIT)) batch.set(db.doc(path), data);
    await batch.commit();
  }
}

/**
 * Deletes every document with demo == true in the seeded collections, plus the
 * subcollections of demo events. Real data (demo == false) is never touched.
 * @returns number of documents deleted
 */
export async function wipeDemo(db) {
  const refs = [];
  for (const name of SEEDED_COLLECTIONS) {
    const snapshot = await db.collection(name).where('demo', '==', true).get();
    for (const doc of snapshot.docs) {
      if (name === 'events') {
        for (const sub of await doc.ref.listCollections()) {
          refs.push(...(await sub.listDocuments()));
        }
      }
      refs.push(doc.ref);
    }
  }
  for (let i = 0; i < refs.length; i += BATCH_LIMIT) {
    const batch = db.batch();
    for (const ref of refs.slice(i, i + BATCH_LIMIT)) batch.delete(ref);
    await batch.commit();
  }
  return refs.length;
}

/** Counts documents per top-level collection, for the summary line. */
export function summarise(docs) {
  const counts = {};
  for (const { path } of docs) {
    const parts = path.split('/');
    const key = parts.length > 2 ? `${parts[0]}/*/${parts[2]}` : parts[0];
    counts[key] = (counts[key] ?? 0) + 1;
  }
  return counts;
}
