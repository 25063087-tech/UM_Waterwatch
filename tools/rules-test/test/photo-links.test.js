// Report photos (FR2.1, FR2.2, FR3.1): only a link that the photo service made for that report.

import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, doc, getDoc, getDocs, setDoc, updateDoc } from 'firebase/firestore';
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { after, before, beforeEach, describe, it } from 'node:test';
import { USERS, createEnv, db, incident, observation, seedBase, sighting } from './helpers.js';
import { JPEG, photoService } from './photo-service.js';

const alice = USERS.member.uid;
const bob = USERS.otherMember.uid;
const KEY = 'k'.repeat(72);
const ID = '11111111-2222-4333-8444-555555555555';
const OTHER_ID = '99999999-2222-4333-8444-555555555555';
const PLAIN_LINK = 'https://drive.google.com/thumbnail?id=abc_1-2&sz=w1600';

/** Each kind of report: its path, a valid new one, and the field that names its owner. */
const REPORTS = [
  [`observations/${ID}`, observation, 'uid'],
  [`sightings/${ID}`, sighting, 'uid'],
  [`incidents/${ID}`, incident, 'reporterUid'],
];
const [[OBSERVATION]] = REPORTS;

let env;
const asAdminSdk = (fn) => env.withSecurityRulesDisabled((c) => fn(c.firestore()));
const setKey = (key) => asAdminSdk((store) => setDoc(doc(store, 'photoService/signing'), { key }));
const save = (path, build, uid = alice) => asAdminSdk((store) => setDoc(doc(store, path), build(uid)));
const attach = (path, photoUrl, who = 'member') => updateDoc(doc(db(env, who), path), { photoUrl });

function linkFor(path, { uid = alice, owner = 'uid', key = KEY } = {}) {
  const answer = photoService({ reports: { [path]: { [owner]: uid } }, key }).upload(path, uid);
  // The app accepts exactly this (DrivePhotoLink.kt).
  assert.match(answer, /^OK https:\/\/drive[.]google[.]com\/thumbnail[?]id=[A-Za-z0-9_-]+&sz=w1600#[0-9a-f]{64}$/);
  return answer.slice(3);
}

before(async () => { env = await createEnv(); });
after(async () => { await env.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await seedBase(env);
  await setKey(KEY);
});

describe('photo links', () => {
  for (const [path, build, owner] of REPORTS) {
    const kind = path.split('/')[0];

    it(`${kind}: the owner attaches the service's link, once`, async () => {
      await assertSucceeds(setDoc(doc(db(env, 'member'), path), build(alice)));
      const link = linkFor(path, { owner });
      await assertFails(attach(path, link, 'otherMember'));
      await assertFails(updateDoc(doc(db(env, 'member'), path), { photoUrl: link, demo: true }));
      await assertSucceeds(attach(path, link));
      await assertFails(attach(path, `${link}0`));
      await assertFails(attach(path, null));
    });

    it(`${kind}: a made-up link is refused`, async () => {
      await save(path, build);
      const link = linkFor(path, { owner });
      const [plain, signature] = link.split('#');
      const guess = (text) => createHash('sha256').update(text).digest('hex');
      for (const photoUrl of [
        PLAIN_LINK,
        `${PLAIN_LINK}#`,
        `${PLAIN_LINK}#${'0'.repeat(64)}`,
        `${PLAIN_LINK}#${signature}`,
        `${PLAIN_LINK}#${guess([path, PLAIN_LINK].join('\n'))}`,
        `${PLAIN_LINK}#${guess(['', path, PLAIN_LINK, ''].join('\n'))}`,
        plain,
        `${plain}#${signature.toUpperCase()}`,
        `${link}#${signature}`,
        ` ${link}`,
        link.replace('https:', 'http:'),
        link.replace('drive.google.com', 'example.com'),
        'https://example.com/p.jpg',
        'file:///data/p.jpg',
        '',
        5,
        { link },
      ]) {
        await assertFails(attach(path, photoUrl), JSON.stringify(photoUrl));
      }
      await assertSucceeds(attach(path, link));
    });

    it(`${kind}: a new report never has a photo yet, not even with a genuine link`, async () => {
      const store = db(env, 'member');
      await assertFails(setDoc(doc(store, path), build(alice, { photoUrl: linkFor(path, { owner }) })));
      await assertFails(setDoc(doc(store, path), build(alice, { photoUrl: PLAIN_LINK })));
      await assertSucceeds(setDoc(doc(store, path), build(alice)));
    });
  }

  it('a genuine link works only on the report it was made for', async () => {
    const other = `observations/${OTHER_ID}`;
    const sameId = `sightings/${ID}`;
    await save(OBSERVATION, observation);
    await save(other, observation);
    await save(sameId, sighting);
    const link = linkFor(OBSERVATION);
    await assertFails(attach(other, link));
    await assertFails(attach(sameId, link));
    await assertSucceeds(attach(OBSERVATION, link));
  });

  it('a link signed with another key is refused', async () => {
    await save(OBSERVATION, observation);
    await assertFails(attach(OBSERVATION, linkFor(OBSERVATION, { key: 'x'.repeat(72) })));
  });

  it('no photo is accepted while the key is missing or too short', async () => {
    await save(OBSERVATION, observation);
    await setKey('short');
    await assertFails(attach(OBSERVATION, linkFor(OBSERVATION, { key: 'short' })));
    await setKey('');
    await assertFails(attach(OBSERVATION, linkFor(OBSERVATION)));
    await env.clearFirestore();
    await seedBase(env);
    await save(OBSERVATION, observation);
    await assertFails(attach(OBSERVATION, linkFor(OBSERVATION)));
  });

  it('nobody reads or changes the key, not even an admin', async () => {
    for (const who of ['member', 'steward', 'admin', 'outsider', 'unverified', null]) {
      const store = db(env, who);
      await assertFails(getDoc(doc(store, 'photoService/signing')), String(who));
      await assertFails(getDocs(collection(store, 'photoService')), String(who));
      await assertFails(setDoc(doc(store, 'photoService/signing'), { key: KEY }), String(who));
    }
  });

  it('an admin flags an observation that has an older link without a signature', async () => {
    await asAdminSdk((store) => setDoc(doc(store, OBSERVATION), observation(alice, { photoUrl: PLAIN_LINK })));
    await assertSucceeds(updateDoc(doc(db(env, 'admin'), OBSERVATION), { flagged: true, flagReason: 'x' }));
    await assertFails(attach(OBSERVATION, linkFor(OBSERVATION)));
  });
});

describe('photo service script', () => {
  it('setup makes a key once, and the rules accept links signed with it', async () => {
    const service = photoService({ reports: { [OBSERVATION]: { uid: alice } } });
    service.setup();
    const key = service.key();
    assert.ok(key.length >= 32);
    assert.ok(service.logs.at(-1).endsWith(key));
    service.setup();
    assert.equal(service.key(), key);

    await setKey(key);
    await save(OBSERVATION, observation);
    await assertSucceeds(attach(OBSERVATION, service.upload(OBSERVATION, alice).slice(3)));
  });

  it('saves nothing before setup, and the app tries again later', () => {
    const service = photoService({ reports: { [OBSERVATION]: { uid: alice } } });
    assert.equal(service.upload(OBSERVATION, alice), 'WAIT setup');
    assert.equal(service.files.size, 0);
  });

  it('a repeated upload gives the same link and keeps one file', () => {
    const service = photoService({ reports: { [OBSERVATION]: { uid: alice } }, key: KEY });
    assert.equal(service.upload(OBSERVATION, alice), service.upload(OBSERVATION, alice));
    assert.equal(service.files.size, 1);
  });

  it('signs nothing for someone else, a report with a photo, or a missing report', () => {
    const reports = { [OBSERVATION]: { uid: alice }, [`observations/${OTHER_ID}`]: { uid: alice, photoUrl: PLAIN_LINK } };
    const service = photoService({ reports, key: KEY });
    assert.equal(service.upload(OBSERVATION, bob), 'NO not yours');
    assert.equal(service.upload(`observations/${OTHER_ID}`, alice), 'NO has a photo');
    assert.equal(service.upload(`sightings/${ID}`, alice), 'WAIT report 404');
    assert.equal(service.files.size, 0);
  });

  it('accepts only a complete JPEG', () => {
    const service = photoService({ reports: { [OBSERVATION]: { uid: alice } }, key: KEY });
    const end = Buffer.from([0xff, 0xd9]);
    const start = Buffer.from([0xff, 0xd8, 0xff]);
    const noSize = Buffer.from(JPEG);
    const frame = noSize.indexOf(Buffer.from([0xff, 0xc0]));
    noSize.fill(0, frame + 5, frame + 9);
    const fakes = {
      empty: Buffer.alloc(0),
      text: Buffer.from('not a photo'),
      'text behind the first JPEG bytes': Buffer.concat([start, Buffer.from('not a photo')]),
      'text between the first and last JPEG bytes': Buffer.concat([start, Buffer.from('<html>hello</html>'), end]),
      'start and end only': Buffer.concat([start.subarray(0, 2), end]),
      'cut off': JPEG.subarray(0, JPEG.length - 20),
      'no width or height': noSize,
      png: Buffer.from('89504e470d0a1a0a0000000d49484452', 'hex'),
    };
    for (const [name, bytes] of Object.entries(fakes)) {
      assert.equal(service.upload(OBSERVATION, alice, bytes), 'NO not a photo', name);
    }
    assert.equal(service.files.size, 0);
    assert.match(service.upload(OBSERVATION, alice), /^OK /);
  });
});
