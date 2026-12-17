// Every seeded document must match schema v1 as the Kotlin codecs define it:
// the same keys (optional fields as explicit null), valid enum values, and the
// required fields present.

import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, it } from 'node:test';
import { generateSeed } from '../src/generate.js';
import { fieldObjects, stewardRanges, wireEnums } from './kotlin-schema.js';

const places = JSON.parse(readFileSync(new URL('../data/places.json', import.meta.url)));
const docs = generateSeed({ places, now: new Date('2026-12-13T04:00:00Z') });
const fields = fieldObjects();
const enums = wireEnums();

/** Which Kotlin object lists each collection's keys, and which keys are only for nested maps. */
const COLLECTIONS = {
  users: { object: 'UserFields' },
  waterBodies: { object: 'WaterBodyFields', nested: ['lat', 'lng'] },
  sites: { object: 'SiteFields' },
  observations: { object: 'ObservationFields' },
  sightings: { object: 'SightingFields' },
  incidents: { object: 'IncidentFields' },
  stewardReadings: { object: 'StewardReadingFields' },
  events: { object: 'EventFields' },
  registrations: { object: 'RegistrationFields' },
  private: { object: 'CheckInSecretFields' },
};

const ENUM_FIELDS = {
  users: { role: 'UserRole', language: 'AppLanguage' },
  waterBodies: { type: 'WaterBodyType' },
  sites: { condition: 'SiteCondition', conditionReason: 'ConditionReason' },
  observations: { colour: 'WaterColour', clarity: 'WaterClarity', smell: 'WaterSmell', litter: 'LitterLevel' },
  sightings: { species: 'Species' },
  incidents: { type: 'IncidentType', status: 'IncidentStatus', assignedTo: 'IncidentAssignee' },
  events: { type: 'EventType' },
};

const REQUIRED = {
  users: ['email', 'role', 'language'],
  waterBodies: ['name', 'type'],
  sites: ['name', 'waterBodyId', 'lat', 'lng'],
  observations: ['siteId', 'uid', 'colour', 'clarity', 'smell', 'litter', 'lat', 'lng', 'distanceFromSiteM', 'offSiteFlag', 'deviceTime'],
  sightings: ['siteId', 'uid', 'species', 'count', 'deviceTime'],
  incidents: ['type', 'lat', 'lng', 'reporterUid', 'status', 'deviceTime'],
  stewardReadings: ['siteId', 'uid', 'method', 'deviceTime'],
  events: ['title', 'type', 'siteId', 'start', 'end', 'capacity'],
  registrations: ['eventId', 'uid'],
  private: ['secret'],
};

/** The collection a path belongs to: its second-last segment. */
const collectionOf = (path) => path.split('/').at(-2);

describe('seed documents match schema v1 in core/model', () => {
  it('reads the Kotlin schema', () => {
    for (const { object } of Object.values(COLLECTIONS)) assert.ok(fields[object], `${object} not found`);
    for (const map of Object.values(ENUM_FIELDS)) {
      for (const name of Object.values(map)) assert.ok(enums[name]?.size, `enum ${name} not found`);
    }
  });

  it('seeds every collection', () => {
    const seen = new Set(docs.map((d) => collectionOf(d.path)));
    for (const name of Object.keys(COLLECTIONS)) assert.ok(seen.has(name), `nothing seeded in ${name}`);
  });

  for (const [name, { object, nested = [] }] of Object.entries(COLLECTIONS)) {
    it(`${name}: every document has exactly the schema keys`, () => {
      const expected = [...fields[object]].filter((key) => !nested.includes(key)).sort();
      for (const { path, data } of docs.filter((d) => collectionOf(d.path) === name)) {
        assert.deepEqual(Object.keys(data).sort(), expected, path);
      }
    });
  }

  for (const [name, required] of Object.entries(REQUIRED)) {
    it(`${name}: required fields are set`, () => {
      for (const { path, data } of docs.filter((d) => collectionOf(d.path) === name)) {
        for (const key of required) {
          assert.ok(data[key] !== null && data[key] !== undefined && data[key] !== '', `${path}.${key}`);
        }
      }
    });
  }

  for (const [name, map] of Object.entries(ENUM_FIELDS)) {
    it(`${name}: enum fields use Kotlin wire values`, () => {
      for (const { path, data } of docs.filter((d) => collectionOf(d.path) === name)) {
        for (const [key, enumName] of Object.entries(map)) {
          if (data[key] === null) continue;
          assert.ok(enums[enumName].has(data[key]), `${path}.${key} = ${data[key]} is not a ${enumName}`);
        }
      }
    });
  }

  it('incident history entries use the history keys and enum values', () => {
    const keys = [...fields.IncidentHistoryFields].sort();
    for (const { path, data } of docs.filter((d) => collectionOf(d.path) === 'incidents')) {
      assert.ok(data.history.length >= 1, `${path} has no history`);
      for (const entry of data.history) {
        assert.deepEqual(Object.keys(entry).sort(), keys, path);
        assert.ok(enums.IncidentStatus.has(entry.status), path);
        assert.ok(entry.at instanceof Date, path);
      }
    }
  });

  it('event outcomes use the outcome keys', () => {
    const keys = [...fields.EventOutcomeFields].sort();
    const outcomes = docs.filter((d) => collectionOf(d.path) === 'events' && d.data.outcome);
    assert.ok(outcomes.length >= 1, 'no event has an outcome');
    for (const { path, data } of outcomes) assert.deepEqual(Object.keys(data.outcome).sort(), keys, path);
  });

  it('steward readings are inside StewardReadingRanges (TC-24)', () => {
    const ranges = stewardRanges();
    const keyFor = { pH: 'PH', tempC: 'TEMP_C', turbidityNTU: 'TURBIDITY_NTU', doMgL: 'DO_MG_L' };
    for (const { path, data } of docs.filter((d) => collectionOf(d.path) === 'stewardReadings')) {
      for (const [field, rangeName] of Object.entries(keyFor)) {
        if (data[field] === null) continue;
        const [min, max] = ranges[rangeName];
        assert.ok(data[field] >= min && data[field] <= max, `${path}.${field} = ${data[field]}`);
      }
    }
  });

  it('registration documents are keyed by uid', () => {
    for (const { path, data } of docs.filter((d) => collectionOf(d.path) === 'registrations')) {
      assert.equal(path.split('/').at(-1), data.uid, path);
      assert.equal(path.split('/')[1], data.eventId, path);
    }
  });

  it('sightings have both lat and lng or neither', () => {
    for (const { path, data } of docs.filter((d) => collectionOf(d.path) === 'sightings')) {
      assert.equal(data.lat === null, data.lng === null, path);
    }
  });
});
