// Reads the schema straight from the Kotlin source in core/model, so the seed
// tests fail when the app's schema and the seed disagree.

import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

// Not URL.pathname: on Windows that gives "/C:/...", which resolves to "C:\\C:\\...".
const MODEL_DIR = fileURLToPath(new URL(
  '../../../app/src/main/java/my/edu/um/waterwatch/core/model/',
  import.meta.url,
));

function kotlinSources() {
  const files = [];
  const walk = (dir) => {
    for (const entry of readdirSync(dir, { withFileTypes: true })) {
      const path = join(dir, entry.name);
      if (entry.isDirectory()) walk(path);
      else if (entry.name.endsWith('.kt')) files.push(readFileSync(path, 'utf8'));
    }
  };
  walk(MODEL_DIR);
  return files.join('\n');
}

const source = kotlinSources();

/** { ObjectName: Set of const string values } for every `object X { const val ... }`. */
export function fieldObjects() {
  const objects = {};
  for (const match of source.matchAll(/^object (\w+)\s*\{([\s\S]*?)^\}/gm)) {
    const values = [...match[2].matchAll(/const val \w+ = "([^"]+)"/g)].map((m) => m[1]);
    if (values.length) objects[match[1]] = new Set(values);
  }
  return objects;
}

/** { EnumName: Set of wire values } for every `enum class X(override val wire: String ...)`. */
export function wireEnums() {
  const enums = {};
  for (const match of source.matchAll(/enum class (\w+)\(override val wire: String[^)]*\)[^{]*\{([\s\S]*?)^\}/gm)) {
    enums[match[1]] = new Set([...match[2].matchAll(/^\s+[A-Z_]+\("([^"]+)"/gm)].map((m) => m[1]));
  }
  return enums;
}

/** { PH: [min, max], ... } from `object StewardReadingRanges`. */
export function stewardRanges() {
  const block = source.match(/object StewardReadingRanges\s*\{([\s\S]*?)^\}/m);
  if (!block) throw new Error('StewardReadingRanges not found in core/model');
  const ranges = {};
  for (const m of block[1].matchAll(/val (\w+) = ([\d.]+)\.\.([\d.]+)/g)) {
    ranges[m[1]] = [Number(m[2]), Number(m[3])];
  }
  return ranges;
}
