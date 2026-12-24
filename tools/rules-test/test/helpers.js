import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Timestamp, doc, serverTimestamp, setDoc } from 'firebase/firestore';
import { readFileSync } from 'node:fs';

export const HOUR_MS = 60 * 60 * 1000;
export const DAY_MS = 24 * HOUR_MS;

export async function createEnv() {
  return initializeTestEnvironment({
    projectId: 'demo-um-waterwatch',
    firestore: { rules: readFileSync(new URL('../../../firestore.rules', import.meta.url), 'utf8') },
  });
}

/** Signed-in users. The rules read `role` from their profile, not from the token. */
export const USERS = {
  member: { uid: 'alice', email: 'alice@siswa.um.edu.my', email_verified: true },
  otherMember: { uid: 'bob', email: 'bob@um.edu.my', email_verified: true },
  unverified: { uid: 'carol', email: 'carol@siswa.um.edu.my', email_verified: false },
  outsider: { uid: 'dave', email: 'dave@gmail.com', email_verified: true },
  steward: { uid: 'erin', email: 'erin@um.edu.my', email_verified: true, role: 'steward' },
  admin: { uid: 'frank', email: 'frank@um.edu.my', email_verified: true, role: 'admin' },
};

export function db(env, who) {
  if (!who) return env.unauthenticatedContext().firestore();
  const { uid, role, ...claims } = USERS[who];
  return env.authenticatedContext(uid, claims).firestore();
}

export const ago = (ms) => Timestamp.fromMillis(Date.now() - ms);
export const fromNow = (ms) => Timestamp.fromMillis(Date.now() + ms);

/** Base data every test starts from, written with the rules off (like the seed script). */
export async function seedBase(env) {
  await env.withSecurityRulesDisabled(async (context) => {
    const store = context.firestore();
    for (const who of ['steward', 'admin']) {
      await setDoc(doc(store, `users/${USERS[who].uid}`), profile(who, { role: USERS[who].role, createdAt: Timestamp.now() }));
    }
    await setDoc(doc(store, 'waterBodies/tasik-varsiti'), { name: 'Tasik Varsiti', type: 'lake', outline: [], demo: false });
    await setDoc(doc(store, 'sites/tv-north'), {
      name: 'North bank', waterBodyId: 'tasik-varsiti', lat: 3.1223, lng: 101.654,
      description: '', active: true, condition: 'good', conditionReason: 'no_issues',
      conditionObservationCount: 3, conditionUpdatedAt: Timestamp.now(), demo: false,
    });
  });
}

/** A profile as the app writes it at sign-up. */
export function profile(who, overrides = {}) {
  return {
    name: 'Alice', email: USERS[who].email, age: 21, bio: null, role: 'member', language: 'en',
    fcmToken: null, createdAt: serverTimestamp(), demo: false, ...overrides,
  };
}

/** A valid new observation from `uid`, as ObservationCodec.encode writes it. */
export function observation(uid, overrides = {}) {
  return {
    siteId: 'tv-north', uid,
    colour: 'clear', clarity: 'clear', smell: 'none', litter: 'none',
    film: false, algae: false, deadFish: false,
    photoUrl: null, note: null,
    lat: 3.1224, lng: 101.6541, distanceFromSiteM: 12.5, offSiteFlag: false,
    createdAt: serverTimestamp(), deviceTime: ago(60_000),
    flagged: false, flagReason: null, demo: false,
    ...overrides,
  };
}

export function sighting(uid, overrides = {}) {
  return {
    siteId: 'tv-north', uid, species: 'bird', count: 3, photoUrl: null,
    lat: 3.1224, lng: 101.6541, createdAt: serverTimestamp(), deviceTime: ago(60_000), demo: false,
    ...overrides,
  };
}

export function incident(uid, overrides = {}) {
  const deviceTime = ago(60_000);
  return {
    type: 'dead_fish', lat: 3.1224, lng: 101.6541, siteId: 'tv-north', photoUrl: null,
    description: 'Several dead fish at the edge.', reporterUid: uid,
    status: 'new', assignedTo: null,
    history: [{ status: 'new', byUid: uid, at: deviceTime, assignedTo: null }],
    createdAt: serverTimestamp(), deviceTime, statusUpdatedAt: null, demo: false,
    ...overrides,
  };
}

export function reading(uid, overrides = {}) {
  return {
    siteId: 'tv-north', uid, pH: 7.1, tempC: 29.5, turbidityNTU: 12, doMgL: 6.2,
    method: 'Multiparameter meter', createdAt: serverTimestamp(), deviceTime: ago(60_000), demo: false,
    ...overrides,
  };
}

export function event(overrides = {}) {
  return {
    title: 'Clean-up', type: 'cleanup', siteId: 'tv-north',
    start: fromNow(3 * DAY_MS), end: fromNow(3 * DAY_MS + 3 * HOUR_MS),
    capacity: 2, registeredCount: 0, description: '', outcome: null, demo: false,
    ...overrides,
  };
}

export function registration(eventId, uid, overrides = {}) {
  return {
    eventId, uid, registeredAt: serverTimestamp(), checkedInAt: null, checkInCode: null, demo: false,
    ...overrides,
  };
}
