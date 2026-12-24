#!/usr/bin/env node
// Seeds UM WaterWatch demo data. See README.md.
//
//   node seed.js --emulator                 # local emulator (default host 127.0.0.1:8080)
//   node seed.js --project um-waterwatch-dev --yes
//   node seed.js --dry-run [--out file.json]

import { readFile, writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';
import { generateSeed } from './src/generate.js';
import { summarise, wipeDemo, writeDocs } from './src/write.js';

const { values: args } = parseArgs({
  options: {
    project: { type: 'string' },
    emulator: { type: 'boolean', default: false },
    'dry-run': { type: 'boolean', default: false },
    out: { type: 'string' },
    'no-wipe': { type: 'boolean', default: false },
    yes: { type: 'boolean', default: false },
    seed: { type: 'string', default: '6' },
    places: { type: 'string', default: fileURLToPath(new URL('./data/places.json', import.meta.url)) },
    help: { type: 'boolean', short: 'h', default: false },
  },
});

if (args.help) {
  console.log(`Usage:
  node seed.js --emulator [--project <id>]   seed the local Firestore emulator
  node seed.js --project <id> --yes          seed a real Firebase project (needs credentials)
  node seed.js --dry-run [--out seed.json]   build the documents without writing

Options:
  --no-wipe     keep existing demo documents (default: delete demo == true first)
  --seed <n>    random seed (default 6); the same seed gives the same documents
  --places <f>  water bodies and sites file (default data/places.json)`);
  process.exit(0);
}

const places = JSON.parse(await readFile(args.places, 'utf8'));
const docs = generateSeed({ places, seed: Number(args.seed) });
const counts = summarise(docs);

if (args['dry-run']) {
  if (args.out) {
    await writeFile(args.out, JSON.stringify(docs, null, 2));
    console.log(`Wrote ${docs.length} documents to ${args.out}`);
  }
  console.table(counts);
  process.exit(0);
}

if (args.emulator) {
  process.env.FIRESTORE_EMULATOR_HOST ??= '127.0.0.1:8080';
}
const usingEmulator = Boolean(process.env.FIRESTORE_EMULATOR_HOST);
const projectId = args.project ?? (usingEmulator ? 'demo-um-waterwatch' : undefined);

if (!projectId) {
  fail('Choose a target: --emulator, or --project <id> --yes for a real project.');
}
if (!usingEmulator && !args.yes) {
  fail(`This writes to the real project "${projectId}". Add --yes to confirm.`);
}

const { initializeApp, applicationDefault } = await import('firebase-admin/app');
const { getFirestore } = await import('firebase-admin/firestore');
initializeApp(usingEmulator ? { projectId } : { projectId, credential: applicationDefault() });
const db = getFirestore();

const target = usingEmulator ? `emulator ${process.env.FIRESTORE_EMULATOR_HOST} (${projectId})` : projectId;
console.log(`Seeding ${target}`);

if (!args['no-wipe']) {
  const deleted = await wipeDemo(db);
  console.log(`Deleted ${deleted} earlier demo documents`);
}
await writeDocs(db, docs);
console.table(counts);
console.log(`Wrote ${docs.length} demo documents.`);

function fail(message) {
  console.error(message);
  process.exit(1);
}
