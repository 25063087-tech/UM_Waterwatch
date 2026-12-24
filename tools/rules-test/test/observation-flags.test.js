// FR6.2 observationFlags. Skipped until the rules in docs/fr6-firebase-changes.md are added.

import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, arrayUnion, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query,
  runTransaction, serverTimestamp, setDoc, updateDoc, where,
} from 'firebase/firestore';
import { readFileSync } from 'node:fs';
import { after, before, beforeEach, describe, it } from 'node:test';
import { USERS, ago, createEnv, db, observation, seedBase } from './helpers.js';

const rules = readFileSync(new URL('../../../firestore.rules', import.meta.url), 'utf8');
const skip = rules.includes('match /observationFlags/') ? false : 'firestore.rules has no observationFlags block yet';
const alice = USERS.member.uid;
const admin = USERS.admin.uid;

const flag = (uid, overrides = {}) => ({
  observationId: 'o1', reporterUid: uid, reason: 'incorrect', note: null, status: 'open',
  reviews: [], createdAt: serverTimestamp(), reviewedAt: null, demo: false, ...overrides,
});
const entry = (status, overrides = {}) => ({ status, byUid: admin, at: ago(1000), note: null, ...overrides });

describe('observationFlags (FR6.2)', { skip }, () => {
  let env;
  const asAdminSdk = (fn) => env.withSecurityRulesDisabled((c) => fn(c.firestore()));
  const seedFlags = (...uids) => asAdminSdk(async (s) => {
    for (const uid of uids) await setDoc(doc(s, `observationFlags/o1_${uid}`), flag(uid, { createdAt: Timestamp.now() }));
  });

  /** What FirestoreObservationFlagRepository.decide writes. */
  const decide = (store, uids, status, { flagged = status === 'upheld', decision = entry(status), observationId = 'o1' } = {}) =>
    runTransaction(store, async (tx) => {
      const target = doc(store, `observations/${observationId}`);
      const current = await tx.get(target);
      const refs = uids.map((uid) => doc(store, `observationFlags/o1_${uid}`));
      for (const ref of refs) await tx.get(ref);
      if (current.exists() && current.data().flagged !== flagged) {
        tx.update(target, { flagged, flagReason: flagged ? 'incorrect' : null });
      }
      for (const ref of refs) tx.update(ref, { status, reviews: arrayUnion(decision), reviewedAt: serverTimestamp() });
    });

  before(async () => { env = await createEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seedBase(env);
    await asAdminSdk((s) => setDoc(doc(s, 'observations/o1'), observation(USERS.otherMember.uid, { createdAt: Timestamp.now() })));
  });

  it('a member and a steward can flag an observation', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'member'), `observationFlags/o1_${alice}`), flag(alice)));
    const erin = USERS.steward.uid;
    await assertSucceeds(setDoc(doc(db(env, 'steward'), `observationFlags/o1_${erin}`), flag(erin, { reason: 'other', note: 'Car park' })));
  });

  it('nobody can flag the same observation twice, or change or delete a flag', async () => {
    const ref = doc(db(env, 'member'), `observationFlags/o1_${alice}`);
    await seedFlags(alice);
    await assertFails(setDoc(ref, flag(alice, { reason: 'inappropriate' })));
    await assertFails(updateDoc(ref, { status: 'dismissed' }));
    await assertFails(deleteDoc(ref));
    await assertFails(setDoc(doc(db(env, 'member'), 'observationFlags/again'), flag(alice)));
  });

  it('invalid flags are refused', async () => {
    const bad = {
      'someone else': { reporterUid: 'bob' },
      'unknown reason': { reason: 'boring' },
      'other without a note': { reason: 'other' },
      'long note': { note: 'x'.repeat(501) },
      'already decided': { status: 'upheld' },
      'made-up review': { reviews: [entry('upheld')] },
      'device time as createdAt': { createdAt: ago(1000) },
      'extra field': { extra: 1 },
    };
    for (const [name, change] of Object.entries(bad)) {
      await assertFails(setDoc(doc(db(env, 'member'), `observationFlags/o1_${alice}`), flag(alice, change)), name);
    }
    await assertFails(setDoc(doc(db(env, 'member'), `observationFlags/none_${alice}`), flag(alice, { observationId: 'none' })));
  });

  it('unverified, outside and signed-out users cannot flag', async () => {
    for (const who of ['unverified', 'outsider']) {
      const { uid } = USERS[who];
      await assertFails(setDoc(doc(db(env, who), `observationFlags/o1_${uid}`), flag(uid)));
    }
    await assertFails(setDoc(doc(db(env), `observationFlags/o1_${alice}`), flag(alice)));
  });

  it('members read only their own flags', async () => {
    await seedFlags(alice, 'bob');
    const store = db(env, 'member');
    await assertSucceeds(getDocs(query(collection(store, 'observationFlags'), where('reporterUid', '==', alice))));
    await assertFails(getDoc(doc(store, 'observationFlags/o1_bob')));
    await assertFails(getDocs(query(collection(store, 'observationFlags'), where('status', '==', 'open'))));
    await assertFails(getDocs(collection(db(env, 'steward'), 'observationFlags')));
  });

  it('an admin can run both review queries', async () => {
    await seedFlags(alice);
    const flags = collection(db(env, 'admin'), 'observationFlags');
    await assertSucceeds(getDocs(query(flags, where('status', '==', 'open'))));
    await assertSucceeds(getDocs(query(flags, orderBy('createdAt', 'desc'), limit(100))));
  });

  it('an admin upholds, then reverses, and both decisions are kept', async () => {
    await seedFlags(alice, 'bob');
    const store = db(env, 'admin');
    await assertSucceeds(decide(store, [alice, 'bob'], 'upheld'));
    await assertSucceeds(decide(store, [alice, 'bob'], 'dismissed'));
    const saved = (await getDoc(doc(store, `observationFlags/o1_${alice}`))).data();
    if (saved.reviews.map((r) => r.status).join() !== 'upheld,dismissed') throw new Error('record lost');
    if ((await getDoc(doc(store, 'observations/o1'))).data().flagged) throw new Error('still left out');
  });

  it('25 flags on one observation can be decided at once', async () => {
    const uids = Array.from({ length: 25 }, (_, i) => `user${i}`);
    await seedFlags(...uids);
    await assertSucceeds(decide(db(env, 'admin'), uids, 'upheld'));
  });

  it('members and stewards cannot decide', async () => {
    await seedFlags(alice);
    for (const who of ['member', 'steward']) {
      const decision = entry('dismissed', { byUid: USERS[who].uid });
      await assertFails(updateDoc(doc(db(env, who), `observationFlags/o1_${alice}`), {
        status: 'dismissed', reviews: arrayUnion(decision), reviewedAt: serverTimestamp(),
      }));
    }
  });

  it('a decision must match the observation and be honest', async () => {
    await seedFlags(alice);
    const store = db(env, 'admin');
    await assertFails(decide(store, [alice], 'upheld', { flagged: false }));
    await assertFails(decide(store, [alice], 'upheld', { decision: entry('upheld', { byUid: alice }) }));
    await assertFails(decide(store, [alice], 'upheld', { decision: entry('dismissed') }));
    await assertFails(updateDoc(doc(store, `observationFlags/o1_${alice}`), { reason: 'other' }));
    await assertFails(updateDoc(doc(store, `observationFlags/o1_${alice}`), { reviews: [] }));
    await assertFails(deleteDoc(doc(store, `observationFlags/o1_${alice}`)));
  });

  it('a flag on an observation that is gone can only be dismissed', async () => {
    await seedFlags(alice);
    await asAdminSdk((s) => deleteDoc(doc(s, 'observations/o1')));
    await assertFails(decide(db(env, 'admin'), [alice], 'upheld'));
    await assertSucceeds(decide(db(env, 'admin'), [alice], 'dismissed'));
  });
});
