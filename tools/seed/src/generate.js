// Builds every demo document in memory. No Firebase here, so it can be tested
// without credentials or the emulator.
//
// Output: [{ path: 'collection/id' | 'collection/id/sub/id', data: {...} }]
// Times are JS Dates; the Admin SDK stores them as Firestore timestamps.
// Field names and enum values follow docs/firestore-schema.md (schema v1), and
// test/schema-contract.test.js checks them against the Kotlin source.

import { computeCondition } from './condition.js';
import { distanceM, offset, round, OFF_SITE_THRESHOLD_M } from './geo.js';
import { createRandom } from './random.js';

export const WEEKS_OF_HISTORY = 8;
const DAY_MS = 24 * 60 * 60 * 1000;
const MALAYSIA_UTC_OFFSET_H = 8;

/**
 * How each site's observations look. Recent = the 14-day condition window, so the
 * demo map shows every condition: good, watch, concern and no data.
 */
const PROFILES = {
  good: { perWeek: [4, 6], recentWarning: 0.04, olderWarning: 0.15, litterAlot: 0 },
  watch: { perWeek: [3, 5], recentWarning: 0.7, olderWarning: 0.3, litterAlot: 0.02 },
  concern: { perWeek: [3, 5], recentWarning: 0.4, olderWarning: 0.35, litterAlot: 0.2 },
  sparse: { perWeek: [1, 1], recentWarning: 0.1, olderWarning: 0.1, litterAlot: 0, recentCount: 2 },
};

const NOTES = [
  'Ducks near the bank.',
  'Water level lower than last week.',
  'Plastic bottles caught in the reeds.',
  'Light rain this morning.',
  'Some foam near the outlet.',
  'Looks clearer after the weekend.',
  'Fallen branch in the water.',
];

const FLAG_REASONS = ['Photo shows a different place', 'Duplicate of another report'];

export function generateSeed({ places, now = new Date(), seed = 6 }) {
  const random = createRandom(seed);
  const docs = [];
  const add = (path, data) => docs.push({ path, data: { ...data } });

  // Users. Profiles only: no Auth accounts, so nobody can sign in as a demo user.
  const members = range(12).map((n) => demoUser('member', n));
  const stewards = range(2).map((n) => demoUser('steward', n));
  const admins = range(1).map((n) => demoUser('admin', n));
  const createdUsersAt = daysAgo(now, WEEKS_OF_HISTORY * 7 + 7);
  for (const user of [...members, ...stewards, ...admins]) {
    add(`users/${user.uid}`, {
      name: user.name,
      email: user.email,
      age: null,
      bio: null,
      role: user.role,
      language: random.chance(0.3) ? 'ms' : 'en',
      fcmToken: null,
      createdAt: createdUsersAt,
      demo: true,
    });
  }

  for (const body of places.waterBodies) {
    add(`waterBodies/${body.id}`, {
      name: body.name,
      type: body.type,
      outline: body.outline.map(({ lat, lng }) => ({ lat, lng })),
      demo: true,
    });
  }

  const sites = places.sites;
  const observationsBySite = new Map(sites.map((s) => [s.id, []]));
  const incidentsBySite = new Map(sites.map((s) => [s.id, []]));

  // Observations.
  let observationNo = 0;
  for (const site of sites) {
    const profile = PROFILES[site.profile];
    if (!profile) throw new Error(`Site ${site.id}: unknown profile "${site.profile}"`);
    for (const time of observationTimes(profile, now, random)) {
      const recent = now - time < 14 * DAY_MS;
      const answers = checklist(profile, recent, random);
      const offSite = random.chance(0.08);
      const position = offset(
        site,
        offSite ? random.int(120, 300) : random.int(3, 80),
        random.int(0, 359),
      );
      const distance = round(distanceM(site, position), 1);
      const id = `demo-obs-${pad(++observationNo, 4)}`;
      const observation = {
        siteId: site.id,
        uid: random.pick(members).uid,
        ...answers,
        photoUrl: null,
        note: random.chance(0.2) ? random.pick(NOTES) : null,
        lat: position.lat,
        lng: position.lng,
        distanceFromSiteM: distance,
        offSiteFlag: distance > OFF_SITE_THRESHOLD_M,
        createdAt: new Date(time.getTime() + random.int(2, 90) * 1000),
        deviceTime: time,
        flagged: false,
        flagReason: null,
        demo: true,
      };
      observationsBySite.get(site.id).push({ id, ...observation });
    }
  }

  // The concern site gets one recent oil film so its reason is pollution_signs.
  const concernSite = sites.find((s) => s.profile === 'concern');
  if (concernSite) {
    const recent = observationsBySite
      .get(concernSite.id)
      .filter((o) => now - o.deviceTime < 7 * DAY_MS);
    if (recent.length > 0) {
      const target = recent[recent.length - 1];
      target.film = true;
      target.note = 'Rainbow sheen on the surface near the drain.';
    }
  }

  // Admin flags two off-site observations (FR6.2).
  const offSite = [...observationsBySite.values()].flat().filter((o) => o.offSiteFlag);
  offSite.slice(0, 2).forEach((o, index) => {
    o.flagged = true;
    o.flagReason = FLAG_REASONS[index % FLAG_REASONS.length];
  });

  for (const list of observationsBySite.values()) {
    for (const { id, ...data } of list) add(`observations/${id}`, data);
  }

  // Wildlife sightings.
  const species = { bird: 5, fish: 3, lizard: 2, turtle: 1, frog: 1, insect: 1, snake: 0.5, mammal: 0.5, other: 0.5 };
  for (let n = 1; n <= 48; n++) {
    const site = random.pick(sites);
    const kind = random.weighted(species);
    const time = randomDaytime(now, random.int(0, WEEKS_OF_HISTORY * 7 - 1), random);
    const position = random.chance(0.7) ? offset(site, random.int(3, 80), random.int(0, 359)) : null;
    add(`sightings/demo-sighting-${pad(n, 3)}`, {
      siteId: site.id,
      uid: random.pick(members).uid,
      species: kind,
      count: kind === 'fish' ? random.int(1, 30) : kind === 'bird' ? random.int(1, 12) : random.int(1, 3),
      photoUrl: null,
      lat: position?.lat ?? null,
      lng: position?.lng ?? null,
      createdAt: new Date(time.getTime() + random.int(2, 90) * 1000),
      deviceTime: time,
      demo: true,
    });
  }

  // Steward readings: weekly at the lake and Sungai Pantai sites.
  let readingNo = 0;
  for (const site of sites.filter((s) => s.profile !== 'sparse')) {
    const stream = site.profile === 'concern';
    for (let week = WEEKS_OF_HISTORY - 1; week >= 0; week--) {
      const time = randomDaytime(now, week * 7 + random.int(0, 2), random);
      const meter = random.chance(0.75);
      add(`stewardReadings/demo-reading-${pad(++readingNo, 3)}`, {
        siteId: site.id,
        uid: random.pick(stewards).uid,
        pH: round(6.4 + random.next() * 1.4, 1),
        tempC: round(27 + random.next() * 4.5, 1),
        turbidityNTU: round(stream ? 20 + random.next() * 100 : 4 + random.next() * 30, 1),
        // The strip kit has no dissolved-oxygen test.
        doMgL: meter ? round((site.profile === 'watch' ? 3.5 : 5) + random.next() * 3, 1) : null,
        method: meter ? 'Multiparameter meter' : 'Test strip kit',
        createdAt: new Date(time.getTime() + random.int(2, 90) * 1000),
        deviceTime: time,
        demo: true,
      });
    }
  }

  // Incidents, one in each status.
  const admin = admins[0].uid;
  const incidentSpecs = [
    { site: concernSite, type: 'litter_buildup', daysAgo: 40, steps: [['assigned', 'water_warriors', 1], ['in_progress', 'water_warriors', 3], ['resolved', 'water_warriors', 6]],
      description: 'Large build-up of plastic at the trash trap.' },
    { site: concernSite, type: 'blocked_trash_trap', daysAgo: 9, steps: [['assigned', 'jpphb', 1], ['in_progress', 'jpphb', 2]],
      description: 'Trash trap full, water backing up.' },
    { site: concernSite, type: 'oil_chemical_film', daysAgo: 5, steps: [['assigned', 'jpphb', 0]],
      description: 'Oily sheen spreading from the drain outlet.' },
    { site: sites.find((s) => s.profile === 'watch'), type: 'animal_release', daysAgo: 2, steps: [],
      description: 'Someone released a bag of small fish into the lake.' },
    { site: null, near: sites[0], type: 'discharge', daysAgo: 1, steps: [],
      description: 'Grey water coming out of a pipe by the road.' },
  ];
  incidentSpecs.forEach((spec, index) => {
    const anchor = spec.site ?? spec.near;
    if (!anchor) return;
    const time = randomDaytime(now, spec.daysAgo, random);
    const reporterUid = random.pick(members).uid;
    const history = [{ status: 'new', byUid: reporterUid, at: time, assignedTo: null }];
    for (const [status, assignedTo, afterDays] of spec.steps) {
      const at = new Date(Math.min(time.getTime() + afterDays * DAY_MS + random.int(1, 6) * 3600_000, now.getTime()));
      history.push({ status, byUid: admin, at, assignedTo });
    }
    const latest = history[history.length - 1];
    const position = offset(anchor, spec.site ? random.int(5, 60) : random.int(150, 250), random.int(0, 359));
    const incident = {
      type: spec.type,
      lat: position.lat,
      lng: position.lng,
      siteId: spec.site?.id ?? null,
      photoUrl: null,
      description: spec.description,
      reporterUid,
      status: latest.status,
      assignedTo: latest.assignedTo,
      history,
      createdAt: new Date(time.getTime() + random.int(2, 90) * 1000),
      deviceTime: time,
      statusUpdatedAt: history.length > 1 ? latest.at : null,
      demo: true,
    };
    if (spec.site) incidentsBySite.get(spec.site.id).push(incident);
    add(`incidents/demo-incident-${pad(index + 1, 3)}`, incident);
  });

  // Events: one past clean-up with an outcome (FR5.3) and one upcoming.
  const pastStart = atMalaysiaHour(daysAgo(now, 21), 8);
  addEvent({
    id: 'demo-event-cleanup',
    title: 'Sungai Pantai clean-up (demo)',
    type: 'cleanup',
    site: concernSite ?? sites[0],
    start: pastStart,
    hours: 3,
    capacity: 30,
    registrants: members.slice(0, 10),
    checkedIn: 8,
    outcome: { participants: 8, hours: 3, litterKg: 42.5, bags: 17 },
    description: 'Clearing litter from the stream banks and the trash trap. Gloves and bags provided.',
  });
  addEvent({
    id: 'demo-event-monitoring',
    title: 'Tasik Varsiti monitoring walk (demo)',
    type: 'monitoring',
    site: sites[0],
    start: atMalaysiaHour(new Date(now.getTime() + 10 * DAY_MS), 9),
    hours: 2,
    capacity: 20,
    registrants: members.slice(4, 7),
    checkedIn: 0,
    outcome: null,
    description: 'Walk round the lake and log an observation at every site.',
  });

  function addEvent(spec) {
    const end = new Date(spec.start.getTime() + spec.hours * 3600_000);
    const secret = hex(random, 32);
    add(`events/${spec.id}`, {
      title: spec.title,
      type: spec.type,
      siteId: spec.site.id,
      start: spec.start,
      end,
      capacity: spec.capacity,
      registeredCount: spec.registrants.length,
      description: spec.description,
      outcome: spec.outcome,
      demo: true,
    });
    add(`events/${spec.id}/private/checkin`, { secret });
    spec.registrants.forEach((user, index) => {
      const registeredAt = new Date(
        Math.min(spec.start.getTime() - random.int(1, 10) * DAY_MS, now.getTime() - 3600_000),
      );
      const checkedIn = index < spec.checkedIn;
      add(`events/${spec.id}/registrations/${user.uid}`, {
        eventId: spec.id,
        uid: user.uid,
        registeredAt,
        checkedInAt: checkedIn ? new Date(spec.start.getTime() + random.int(0, 20) * 60_000) : null,
        checkInCode: checkedIn ? secret : null,
        demo: true,
      });
    });
  }

  // Sites, with the condition the seeded data implies.
  for (const site of sites) {
    add(`sites/${site.id}`, {
      name: site.name,
      waterBodyId: site.waterBodyId,
      lat: site.lat,
      lng: site.lng,
      description: site.description ?? '',
      active: true,
      ...computeCondition({
        observations: observationsBySite.get(site.id),
        incidents: incidentsBySite.get(site.id),
        now,
      }),
      conditionUpdatedAt: now,
      demo: true,
    });
  }

  return docs;
}

function observationTimes(profile, now, random) {
  const times = [];
  for (let week = WEEKS_OF_HISTORY - 1; week >= 0; week--) {
    const recentWeek = week < 2;
    if (recentWeek && profile.recentCount !== undefined) continue;
    const count = random.int(...profile.perWeek);
    for (let i = 0; i < count; i++) times.push(randomDaytime(now, week * 7 + random.int(0, 6), random));
  }
  if (profile.recentCount !== undefined) {
    for (let i = 0; i < profile.recentCount; i++) times.push(randomDaytime(now, random.int(1, 12), random));
  }
  return times.sort((a, b) => a - b);
}

function checklist(profile, recent, random) {
  const warning = random.chance(recent ? profile.recentWarning : profile.olderWarning);
  const answers = {
    colour: 'clear',
    clarity: random.weighted({ clear: 3, cloudy: 2 }),
    smell: random.weighted({ none: 4, earthy: 1 }),
    litter: random.chance(profile.litterAlot) ? 'alot' : 'none',
    film: false,
    algae: false,
    deadFish: false,
  };
  if (warning) {
    const sign = random.weighted({ algae: 3, colour: 2, smell: 1, litter: 2 });
    if (sign === 'algae') {
      answers.algae = true;
      answers.colour = 'green';
    }
    if (sign === 'colour') answers.colour = 'grey';
    if (sign === 'smell') answers.smell = random.pick(['sewage', 'chemical']);
    if (sign === 'litter' && answers.litter === 'none') answers.litter = 'some';
    answers.clarity = random.weighted({ cloudy: 1, murky: 1 });
  } else if (random.chance(0.15)) {
    answers.colour = random.pick(['green', 'brown']);
  }
  return answers;
}

/** A time between 07:00 and 19:00 Malaysia time, `days` days before `now`, never in the future. */
function randomDaytime(now, days, random) {
  const day = atMalaysiaHour(daysAgo(now, days), 7);
  const time = new Date(day.getTime() + random.int(0, 12 * 60 - 1) * 60_000);
  return time > now ? new Date(now.getTime() - random.int(5, 120) * 60_000) : time;
}

function atMalaysiaHour(date, hour) {
  const local = new Date(date.getTime() + MALAYSIA_UTC_OFFSET_H * 3600_000);
  local.setUTCHours(hour, 0, 0, 0);
  return new Date(local.getTime() - MALAYSIA_UTC_OFFSET_H * 3600_000);
}

function daysAgo(now, days) {
  return new Date(now.getTime() - days * DAY_MS);
}

function demoUser(role, index) {
  const label = `${role}-${pad(index + 1, 2)}`;
  return {
    uid: `demo-${label}`,
    role,
    name: `Demo ${role[0].toUpperCase()}${role.slice(1)} ${pad(index + 1, 2)}`,
    // .invalid is reserved (RFC 2606), so these can never reach a real inbox.
    email: `demo-${label}@demo.invalid`,
  };
}

function hex(random, length) {
  let out = '';
  for (let i = 0; i < length; i++) out += random.int(0, 15).toString(16);
  return out;
}

const range = (n) => Array.from({ length: n }, (_, i) => i);
const pad = (n, width) => String(n).padStart(width, '0');
