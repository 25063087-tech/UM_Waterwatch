// firestore.rules against the emulator. Test case ids (TC-xx) are from the test plan.

import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, arrayUnion, collectionGroup, deleteDoc, doc, getDoc, getDocs, increment,
  query, serverTimestamp, setDoc, updateDoc, where, writeBatch,
} from 'firebase/firestore';
import { after, before, beforeEach, describe, it } from 'node:test';
import {
  DAY_MS, HOUR_MS, USERS, ago, createEnv, db, event, fromNow, incident, observation,
  reading, registration, seedBase, sighting,
} from './helpers.js';

let env;
const asAdminSdk = (fn) => env.withSecurityRulesDisabled((c) => fn(c.firestore()));

before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await seedBase(env);
});

describe('who can write (FR1.1)', () => {
  it('a signed-out user cannot read sites', async () => {
    await assertFails(getDoc(doc(db(env), 'sites/tv-north')));
  });

  it('a signed-in user can read sites', async () => {
    await assertSucceeds(getDoc(doc(db(env, 'member'), 'sites/tv-north')));
  });

  it('TC-11: a non-UM email cannot read data', async () => {
    await assertFails(getDoc(doc(db(env, 'outsider'), 'sites/tv-north')));
    await assertFails(getDocs(query(collectionGroup(db(env, 'outsider'), 'registrations'), where('uid', '==', USERS.outsider.uid))));
  });

  it('TC-12: an unverified user cannot read data', async () => {
    await assertFails(getDoc(doc(db(env, 'unverified'), 'sites/tv-north')));
    await assertFails(getDoc(doc(db(env, 'unverified'), 'waterBodies/tasik-varsiti')));
  });

  it('TC-11: a non-UM email cannot write data', async () => {
    await assertFails(setDoc(doc(db(env, 'outsider'), 'observations/o1'), observation(USERS.outsider.uid)));
  });

  it('TC-12: an unverified user cannot write data', async () => {
    await assertFails(setDoc(doc(db(env, 'unverified'), 'observations/o1'), observation(USERS.unverified.uid)));
  });
});

describe('users', () => {
  const profile = (who, overrides = {}) => ({
    name: 'Alice', email: USERS[who].email, age: 21, bio: null, role: 'member', language: 'en',
    fcmToken: null, createdAt: serverTimestamp(), demo: false, ...overrides,
  });

  it('a new user creates their own member profile, even before verifying', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'unverified'), 'users/carol'), profile('unverified')));
  });

  it('nobody can make themselves an admin', async () => {
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { role: 'admin' })));
    await asAdminSdk((s) => setDoc(doc(s, 'users/alice'), profile('member', { createdAt: Timestamp.now() })));
    await assertFails(updateDoc(doc(db(env, 'member'), 'users/alice'), { role: 'admin' }));
  });

  it('a user can change their name and language', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/alice'), profile('member', { createdAt: Timestamp.now() })));
    await assertSucceeds(updateDoc(doc(db(env, 'member'), 'users/alice'), { name: 'Alicia', language: 'ms' }));
  });

  it('sign-up profile: age and bio are optional, and checked when present', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { age: null, bio: 'Biology student' })));
    await env.clearFirestore();
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { age: 12 })));
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { age: 121 })));
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { age: '21' })));
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { age: 21.5 })));
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { bio: 'x'.repeat(501) })));
  });

  it('sign-up profile: every key is required, including age and bio', async () => {
    const { age, ...withoutAge } = profile('member');
    const { bio, ...withoutBio } = profile('member');
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), withoutAge));
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), withoutBio));
  });

  it('nobody can create a profile for someone else, or with another email', async () => {
    await assertFails(setDoc(doc(db(env, 'member'), 'users/bob'), profile('member')));
    await assertFails(setDoc(doc(db(env, 'member'), 'users/alice'), profile('member', { email: 'other@siswa.um.edu.my' })));
  });

  it('TC-11: a non-UM account cannot create or read a profile', async () => {
    await assertFails(setDoc(doc(db(env, 'outsider'), 'users/dave'), profile('outsider')));
    await asAdminSdk((s) => setDoc(doc(s, 'users/dave'), profile('outsider', { createdAt: Timestamp.now() })));
    await assertFails(getDoc(doc(db(env, 'outsider'), 'users/dave')));
  });

  it('a signed-in UM user can read their own profile, even before verification', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/carol'), profile('unverified', { createdAt: Timestamp.now() })));
    await assertSucceeds(getDoc(doc(db(env, 'unverified'), 'users/carol')));
  });

  it('a verified user can change their age and add, edit and remove their bio', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/alice'), profile('member', { createdAt: Timestamp.now() })));
    const me = doc(db(env, 'member'), 'users/alice');
    await assertSucceeds(updateDoc(me, { name: 'Alicia', age: 22, bio: 'Hello' }));
    await assertSucceeds(updateDoc(me, { bio: 'Hello again' }));
    await assertSucceeds(updateDoc(me, { bio: null }));
  });

  it('profile edits are checked: age range, bio length, no email/role/createdAt/demo change', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/alice'), profile('member', { createdAt: Timestamp.now() })));
    const me = doc(db(env, 'member'), 'users/alice');
    await assertFails(updateDoc(me, { age: 7 }));
    await assertFails(updateDoc(me, { age: '22' }));
    await assertFails(updateDoc(me, { bio: 'x'.repeat(501) }));
    await assertFails(updateDoc(me, { name: 'x'.repeat(101) }));
    await assertFails(updateDoc(me, { email: 'new@um.edu.my' }));
    await assertFails(updateDoc(me, { createdAt: Timestamp.now() }));
    await assertFails(updateDoc(me, { demo: true }));
  });

  it('an older profile without age and bio can still be edited', async () => {
    const { age, bio, ...legacy } = profile('member', { createdAt: Timestamp.now() });
    await asAdminSdk((s) => setDoc(doc(s, 'users/alice'), legacy));
    await assertSucceeds(updateDoc(doc(db(env, 'member'), 'users/alice'), { name: 'Alicia' }));
    await assertSucceeds(updateDoc(doc(db(env, 'member'), 'users/alice'), { age: 30, bio: 'Added later' }));
  });

  it('TC-12: an unverified user cannot edit their profile yet', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/carol'), profile('unverified', { createdAt: Timestamp.now() })));
    await assertFails(updateDoc(doc(db(env, 'unverified'), 'users/carol'), { name: 'Caroline' }));
  });

  it("nobody can edit someone else's profile or delete a profile", async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/bob'), profile('otherMember', { createdAt: Timestamp.now() })));
    await assertFails(updateDoc(doc(db(env, 'member'), 'users/bob'), { name: 'Hacked' }));
    await assertFails(deleteDoc(doc(db(env, 'otherMember'), 'users/bob')));
  });

  it("members cannot read someone else's profile; admins can", async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'users/bob'), profile('otherMember', { createdAt: Timestamp.now() })));
    await assertFails(getDoc(doc(db(env, 'member'), 'users/bob')));
    await assertSucceeds(getDoc(doc(db(env, 'admin'), 'users/bob')));
  });
});

describe('sites (FR6.1)', () => {
  it('members cannot edit sites', async () => {
    await assertFails(updateDoc(doc(db(env, 'member'), 'sites/tv-north'), { name: 'Mine' }));
  });

  it('admins edit the editable fields', async () => {
    await assertSucceeds(updateDoc(doc(db(env, 'admin'), 'sites/tv-north'), { name: 'North bank (path)', active: false }));
  });

  it('admins cannot write the condition, which belongs to the condition function', async () => {
    await assertFails(updateDoc(doc(db(env, 'admin'), 'sites/tv-north'), { condition: 'concern' }));
  });

  it('nobody deletes a site', async () => {
    await assertFails(deleteDoc(doc(db(env, 'admin'), 'sites/tv-north')));
  });
});

describe('observations (FR2.1)', () => {
  const alice = USERS.member.uid;

  it('TC-02: a member logs an on-site observation', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'member'), 'observations/o1'), observation(alice)));
  });

  it('TC-03: an observation 300 m away is saved only with offSiteFlag = true', async () => {
    const store = db(env, 'member');
    await assertSucceeds(setDoc(doc(store, 'observations/o1'),
      observation(alice, { distanceFromSiteM: 300, offSiteFlag: true })));
    await assertFails(setDoc(doc(store, 'observations/o2'),
      observation(alice, { distanceFromSiteM: 300, offSiteFlag: false })));
  });

  it('accepts every agreed checklist answer', async () => {
    const store = db(env, 'member');
    await assertSucceeds(setDoc(doc(store, 'observations/a1'), observation(alice, { colour: 'grey', clarity: 'cloudy', smell: 'chemical' })));
    await assertSucceeds(setDoc(doc(store, 'observations/a2'), observation(alice, { colour: 'brown', clarity: 'murky', smell: 'earthy' })));
    await assertFails(setDoc(doc(store, 'observations/a3'), observation(alice, { smell: 'bad' })));
  });

  it('exactly 100 m is on-site', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'member'), 'observations/o1'),
      observation(alice, { distanceFromSiteM: 100, offSiteFlag: false })));
  });

  it('refuses documents that break the schema', async () => {
    const store = db(env, 'member');
    const bad = {
      'someone else\'s uid': observation('bob'),
      'unknown colour': observation(alice, { colour: 'purple' }),
      'unknown site': observation(alice, { siteId: 'nowhere' }),
      'missing key': (() => { const o = observation(alice); delete o.note; return o; })(),
      'extra key': observation(alice, { score: 10 }),
      'demo data from the app': observation(alice, { demo: true }),
      'already flagged': observation(alice, { flagged: true }),
      'client createdAt': observation(alice, { createdAt: Timestamp.now() }),
      'deviceTime in the future': observation(alice, { deviceTime: fromNow(DAY_MS) }),
      'note too long': observation(alice, { note: 'x'.repeat(1001) }),
    };
    for (const [why, data] of Object.entries(bad)) {
      await assertFails(setDoc(doc(store, `observations/${why.replace(/\W/g, '-')}`), data), why);
    }
  });

  it('accepts an observation made offline days ago (NFR2)', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'member'), 'observations/o1'), observation(alice, { deviceTime: ago(3 * DAY_MS) })));
  });

  it('NFR2: a second write to the same id cannot rewrite the record', async () => {
    const store = db(env, 'member');
    await assertSucceeds(setDoc(doc(store, 'observations/o1'), observation(alice)));
    await assertFails(setDoc(doc(store, 'observations/o1'), observation(alice, { colour: 'brown' })));
  });

  it('the owner attaches the photo once, after the upload', async () => {
    const store = db(env, 'member');
    await setDoc(doc(store, 'observations/o1'), observation(alice));
    await assertFails(updateDoc(doc(db(env, 'otherMember'), 'observations/o1'), { photoUrl: 'https://x/p.jpg' }));
    await assertSucceeds(updateDoc(doc(store, 'observations/o1'), { photoUrl: 'https://x/p.jpg' }));
    await assertFails(updateDoc(doc(store, 'observations/o1'), { photoUrl: 'https://x/other.jpg' }));
    await assertFails(updateDoc(doc(store, 'observations/o1'), { colour: 'brown' }));
  });

  it('FR6.2: only admins flag observations', async () => {
    await setDoc(doc(db(env, 'member'), 'observations/o1'), observation(alice));
    await assertFails(updateDoc(doc(db(env, 'member'), 'observations/o1'), { flagged: true, flagReason: 'x' }));
    await assertSucceeds(updateDoc(doc(db(env, 'admin'), 'observations/o1'), { flagged: true, flagReason: 'Wrong place' }));
  });

  it('nobody deletes an observation', async () => {
    await setDoc(doc(db(env, 'member'), 'observations/o1'), observation(alice));
    await assertFails(deleteDoc(doc(db(env, 'admin'), 'observations/o1')));
  });
});

describe('sightings (FR2.2)', () => {
  const alice = USERS.member.uid;

  it('a member logs a sighting, with or without a position', async () => {
    const store = db(env, 'member');
    await assertSucceeds(setDoc(doc(store, 'sightings/s1'), sighting(alice)));
    await assertSucceeds(setDoc(doc(store, 'sightings/s3'), sighting(alice, { species: 'frog' })));
    await assertSucceeds(setDoc(doc(store, 'sightings/s2'), sighting(alice, { lat: null, lng: null })));
  });

  it('refuses a count of 0, an unknown species, or half a position', async () => {
    const store = db(env, 'member');
    await assertFails(setDoc(doc(store, 'sightings/s1'), sighting(alice, { count: 0 })));
    await assertFails(setDoc(doc(store, 'sightings/s2'), sighting(alice, { species: 'dragon' })));
    await assertFails(setDoc(doc(store, 'sightings/s3'), sighting(alice, { lng: null })));
  });
});

describe('steward readings (FR1.3)', () => {
  it('TC-01: a member cannot submit steward readings', async () => {
    await assertFails(setDoc(doc(db(env, 'member'), 'stewardReadings/r1'), reading(USERS.member.uid)));
  });

  it('a steward submits a reading', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'steward'), 'stewardReadings/r1'), reading(USERS.steward.uid)));
  });

  it('TC-24: out-of-range values are refused', async () => {
    const store = db(env, 'steward');
    const uid = USERS.steward.uid;
    await assertFails(setDoc(doc(store, 'stewardReadings/r1'), reading(uid, { pH: 14.5 })));
    await assertFails(setDoc(doc(store, 'stewardReadings/r2'), reading(uid, { tempC: 10 })));
    await assertFails(setDoc(doc(store, 'stewardReadings/r3'), reading(uid, { turbidityNTU: -1 })));
    await assertFails(setDoc(doc(store, 'stewardReadings/r4'), reading(uid, { doMgL: 25 })));
  });

  it('a reading may leave out a measurement the kit does not have', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'steward'), 'stewardReadings/r1'), reading(USERS.steward.uid, { doMgL: null })));
  });
});

describe('incidents (FR3)', () => {
  const alice = USERS.member.uid;
  const admin = USERS.admin.uid;

  it('TC-04: a member reports an incident; it starts as New', async () => {
    const store = db(env, 'member');
    await assertSucceeds(setDoc(doc(store, 'incidents/i1'), incident(alice)));
    await assertFails(setDoc(doc(store, 'incidents/i2'), incident(alice, { status: 'resolved' })));
  });

  it('an incident away from any site has siteId null', async () => {
    await assertSucceeds(setDoc(doc(db(env, 'member'), 'incidents/i1'), incident(alice, { siteId: null })));
  });

  it('schema decision 5: members see only their own incidents', async () => {
    await setDoc(doc(db(env, 'member'), 'incidents/i1'), incident(alice));
    await assertSucceeds(getDoc(doc(db(env, 'member'), 'incidents/i1')));
    await assertFails(getDoc(doc(db(env, 'otherMember'), 'incidents/i1')));
    await assertSucceeds(getDoc(doc(db(env, 'admin'), 'incidents/i1')));
  });

  it('TC-05: an admin resolves it, adding one history entry', async () => {
    await setDoc(doc(db(env, 'member'), 'incidents/i1'), incident(alice));
    await assertSucceeds(updateDoc(doc(db(env, 'admin'), 'incidents/i1'), {
      status: 'resolved', assignedTo: 'water_warriors', statusUpdatedAt: serverTimestamp(),
      history: arrayUnion({ status: 'resolved', byUid: admin, at: Timestamp.now(), assignedTo: 'water_warriors' }),
    }));
  });

  it('a status change without a matching history entry is refused', async () => {
    await setDoc(doc(db(env, 'member'), 'incidents/i1'), incident(alice));
    const store = db(env, 'admin');
    await assertFails(updateDoc(doc(store, 'incidents/i1'), { status: 'resolved', statusUpdatedAt: serverTimestamp() }));
    await assertFails(updateDoc(doc(store, 'incidents/i1'), {
      status: 'resolved', statusUpdatedAt: serverTimestamp(),
      history: arrayUnion({ status: 'assigned', byUid: admin, at: Timestamp.now(), assignedTo: null }),
    }));
  });

  it('history cannot be rewritten', async () => {
    await setDoc(doc(db(env, 'member'), 'incidents/i1'), incident(alice));
    await assertFails(updateDoc(doc(db(env, 'admin'), 'incidents/i1'), {
      status: 'resolved', assignedTo: null, statusUpdatedAt: serverTimestamp(),
      history: [{ status: 'resolved', byUid: admin, at: Timestamp.now(), assignedTo: null }],
    }));
  });

  it('members cannot change the status', async () => {
    await setDoc(doc(db(env, 'member'), 'incidents/i1'), incident(alice));
    await assertFails(updateDoc(doc(db(env, 'member'), 'incidents/i1'), {
      status: 'resolved', statusUpdatedAt: serverTimestamp(),
      history: arrayUnion({ status: 'resolved', byUid: alice, at: Timestamp.now(), assignedTo: null }),
    }));
  });
});

describe('events (FR5)', () => {
  const alice = USERS.member.uid;
  const bob = USERS.otherMember.uid;

  async function register(who, eventId) {
    const store = db(env, who);
    const batch = writeBatch(store);
    batch.set(doc(store, `events/${eventId}/registrations/${USERS[who].uid}`), registration(eventId, USERS[who].uid));
    batch.update(doc(store, `events/${eventId}`), { registeredCount: increment(1) });
    return batch.commit();
  }

  it('members cannot create events; admins can', async () => {
    await assertFails(setDoc(doc(db(env, 'member'), 'events/e1'), event()));
    await assertSucceeds(setDoc(doc(db(env, 'admin'), 'events/e1'), event()));
  });

  it('FR5.2: register and raise the count together', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event()));
    await assertSucceeds(register('member', 'e1'));
  });

  it('registering without raising the count is refused', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event()));
    await assertFails(setDoc(doc(db(env, 'member'), `events/e1/registrations/${alice}`), registration('e1', alice)));
  });

  it('raising the count without registering is refused', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event()));
    await assertFails(updateDoc(doc(db(env, 'member'), 'events/e1'), { registeredCount: increment(1) }));
  });

  it('a full event refuses another registration', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event({ capacity: 1 })));
    await assertSucceeds(register('member', 'e1'));
    await assertFails(register('otherMember', 'e1'));
  });

  it('nobody registers for an event that has started', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event({ start: ago(HOUR_MS), end: fromNow(HOUR_MS) })));
    await assertFails(register('member', 'e1'));
  });

  it('a member cancels before the event, lowering the count', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event()));
    await register('member', 'e1');
    const store = db(env, 'member');
    const batch = writeBatch(store);
    batch.delete(doc(store, `events/e1/registrations/${alice}`));
    batch.update(doc(store, 'events/e1'), { registeredCount: increment(-1) });
    await assertSucceeds(batch.commit());
  });

  it("the Me tab finds a member's own registrations, and nobody else's", async () => {
    await asAdminSdk(async (s) => {
      await setDoc(doc(s, 'events/e1'), event({ registeredCount: 2 }));
      await setDoc(doc(s, `events/e1/registrations/${alice}`), registration('e1', alice, { registeredAt: Timestamp.now() }));
      await setDoc(doc(s, `events/e1/registrations/${bob}`), registration('e1', bob, { registeredAt: Timestamp.now() }));
    });
    const store = db(env, 'member');
    await assertSucceeds(getDocs(query(collectionGroup(store, 'registrations'), where('uid', '==', alice))));
    await assertFails(getDocs(query(collectionGroup(store, 'registrations'), where('uid', '==', bob))));
  });

  describe('QR check-in', () => {
    async function setUpEvent(start, end) {
      await asAdminSdk(async (s) => {
        await setDoc(doc(s, 'events/e1'), event({ start, end, registeredCount: 1 }));
        await setDoc(doc(s, 'events/e1/private/checkin'), { secret: 'right-secret' });
        await setDoc(doc(s, `events/e1/registrations/${alice}`), registration('e1', alice, { registeredAt: ago(DAY_MS) }));
      });
    }
    const checkIn = (code) => updateDoc(doc(db(env, 'member'), `events/e1/registrations/${alice}`), {
      checkedInAt: serverTimestamp(), checkInCode: code,
    });

    it('members cannot read the secret', async () => {
      await setUpEvent(ago(HOUR_MS / 2), fromNow(2 * HOUR_MS));
      await assertFails(getDoc(doc(db(env, 'member'), 'events/e1/private/checkin')));
      await assertSucceeds(getDoc(doc(db(env, 'admin'), 'events/e1/private/checkin')));
    });

    it('checks in with the right code during the event', async () => {
      await setUpEvent(ago(HOUR_MS / 2), fromNow(2 * HOUR_MS));
      await assertSucceeds(checkIn('right-secret'));
    });

    it('refuses the wrong code', async () => {
      await setUpEvent(ago(HOUR_MS / 2), fromNow(2 * HOUR_MS));
      await assertFails(checkIn('wrong-secret'));
    });

    it('TC-08: refuses the right code on the wrong day', async () => {
      await setUpEvent(fromNow(3 * DAY_MS), fromNow(3 * DAY_MS + 3 * HOUR_MS));
      await assertFails(checkIn('right-secret'));
    });
  });

  it('TC-09: the organiser records the outcome; members cannot', async () => {
    await asAdminSdk((s) => setDoc(doc(s, 'events/e1'), event({ start: ago(DAY_MS), end: ago(DAY_MS - 3 * HOUR_MS) })));
    const outcome = { participants: 8, hours: 3, litterKg: 12, bags: 5 };
    await assertFails(updateDoc(doc(db(env, 'member'), 'events/e1'), { outcome }));
    await assertSucceeds(updateDoc(doc(db(env, 'admin'), 'events/e1'), { outcome }));
  });
});
