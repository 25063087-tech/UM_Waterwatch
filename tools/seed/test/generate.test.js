import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, it } from 'node:test';
import { generateSeed, WEEKS_OF_HISTORY } from '../src/generate.js';
import { distanceM, OFF_SITE_THRESHOLD_M } from '../src/geo.js';

const places = JSON.parse(readFileSync(new URL('../data/places.json', import.meta.url)));
const now = new Date('2026-12-13T04:00:00Z');
const docs = generateSeed({ places, now });
const inCollection = (name) => docs.filter((d) => d.path.split('/').at(-2) === name);
const DAY_MS = 24 * 60 * 60 * 1000;

describe('generateSeed', () => {
  it('is deterministic, so a re-run overwrites the same documents', () => {
    const again = generateSeed({ places, now });
    assert.deepEqual(again, docs);
  });

  it('uses unique, demo-prefixed ids for generated records', () => {
    const paths = docs.map((d) => d.path);
    assert.equal(new Set(paths).size, paths.length);
    for (const name of ['users', 'observations', 'sightings', 'incidents', 'stewardReadings', 'events']) {
      for (const { path } of inCollection(name)) assert.match(path.split('/')[1], /^demo-/, path);
    }
  });

  it('marks every record as demo', () => {
    for (const { path, data } of docs) {
      if (path.endsWith('/private/checkin')) continue; // holds only the secret
      assert.equal(data.demo, true, path);
    }
  });

  it('spans about 8 weeks of observations, none in the future', () => {
    const times = inCollection('observations').map((d) => d.data.deviceTime.getTime());
    const oldest = Math.min(...times);
    assert.ok(now - oldest > (WEEKS_OF_HISTORY - 1) * 7 * DAY_MS, 'history is shorter than 7 weeks');
    assert.ok(now - oldest <= WEEKS_OF_HISTORY * 7 * DAY_MS, 'history is longer than 8 weeks');
    for (const name of ['observations', 'sightings', 'stewardReadings', 'incidents']) {
      for (const { path, data } of inCollection(name)) {
        assert.ok(data.deviceTime <= now, `${path} deviceTime is in the future`);
        assert.ok(data.createdAt >= data.deviceTime, `${path} createdAt is before deviceTime`);
      }
    }
  });

  it('seeds a useful amount of data', () => {
    assert.ok(inCollection('observations').length >= 80);
    assert.ok(inCollection('sightings').length >= 30);
    assert.ok(inCollection('stewardReadings').length >= 16);
  });

  it('sets distance and offSiteFlag the way the app does (over 100 m is off-site)', () => {
    const sites = Object.fromEntries(places.sites.map((s) => [s.id, s]));
    const observations = inCollection('observations');
    for (const { path, data } of observations) {
      const distance = distanceM(sites[data.siteId], data);
      assert.ok(Math.abs(distance - data.distanceFromSiteM) < 1, path);
      assert.equal(data.offSiteFlag, data.distanceFromSiteM > OFF_SITE_THRESHOLD_M, path);
    }
    assert.ok(observations.some((d) => d.data.offSiteFlag), 'no off-site observations to review');
  });

  it('flags only off-site observations, with a reason', () => {
    const flagged = inCollection('observations').filter((d) => d.data.flagged);
    assert.ok(flagged.length >= 1, 'nothing flagged for the admin review screen');
    for (const { path, data } of flagged) {
      assert.ok(data.offSiteFlag, path);
      assert.ok(data.flagReason, path);
    }
  });

  it('gives the demo map one site in each condition', () => {
    const bySite = Object.fromEntries(inCollection('sites').map((d) => [d.path.split('/')[1], d.data]));
    const expected = {
      good: ['good', 'no_issues'],
      watch: ['watch', 'warning_signs'],
      concern: ['concern', 'pollution_signs'],
      sparse: ['no_data', 'too_few_observations'],
    };
    for (const site of places.sites) {
      const [condition, reason] = expected[site.profile];
      assert.equal(bySite[site.id].condition, condition, site.id);
      assert.equal(bySite[site.id].conditionReason, reason, site.id);
    }
  });

  it('keeps registeredCount equal to the registrations and checks in only with the secret', () => {
    for (const { path, data } of inCollection('events')) {
      const registrations = docs.filter((d) => d.path.startsWith(`${path}/registrations/`));
      assert.equal(data.registeredCount, registrations.length, path);
      assert.ok(data.registeredCount <= data.capacity, path);
      const secret = docs.find((d) => d.path === `${path}/private/checkin`).data.secret;
      for (const r of registrations) {
        assert.equal(r.data.checkedInAt !== null, r.data.checkInCode !== null, r.path);
        if (r.data.checkInCode !== null) assert.equal(r.data.checkInCode, secret, r.path);
      }
    }
  });

  it('has one past event with an outcome and one upcoming event', () => {
    const events = inCollection('events').map((d) => d.data);
    assert.ok(events.some((e) => e.end < now && e.outcome), 'no past event with an outcome');
    assert.ok(events.some((e) => e.start > now && e.outcome === null), 'no upcoming event');
  });

  it('keeps incident status, history and statusUpdatedAt consistent', () => {
    const statuses = new Set();
    for (const { path, data } of inCollection('incidents')) {
      const last = data.history.at(-1);
      assert.equal(data.history[0].status, 'new', path);
      assert.equal(data.status, last.status, path);
      assert.equal(data.assignedTo, last.assignedTo, path);
      if (data.history.length > 1) assert.deepEqual(data.statusUpdatedAt, last.at, path);
      else assert.equal(data.statusUpdatedAt, null, path);
      statuses.add(data.status);
    }
    assert.deepEqual([...statuses].sort(), ['assigned', 'in_progress', 'new', 'resolved']);
  });

  it('uses addresses that cannot reach a real inbox', () => {
    for (const { path, data } of inCollection('users')) assert.match(data.email, /@demo\.invalid$/, path);
  });
});
