import { mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const [sourceDir, outDir] = process.argv.slice(2);
if (!sourceDir || !outDir) {
  console.error('usage: node tools/redact-captures.mjs <captures-dir> <fixtures-dir>');
  process.exit(1);
}

const STREET_PREFIX = /^(towards|toward|onto)\s+/i;
const STREET_KEYS = new Set([
  'android.ongoingActivityNoti.secondaryInfo',
  'android.ongoingActivityNoti.nowbarSecondaryInfo',
]);

const redactStreet = (text) => {
  const match = text.match(STREET_PREFIX);
  return match ? `${match[1]} <STREET>` : '<STREET>';
};

const redactTitle = (text) => text.replace(/\b(onto|towards|toward)\s+[^,]+$/i, '$1 <STREET>');

function redactExtras(extras) {
  for (const [key, entry] of Object.entries(extras)) {
    if (!entry || typeof entry.value !== 'string') continue;
    const value = entry.value;
    if (key === 'android.title') {
      entry.value = redactTitle(value);
    } else if (STREET_KEYS.has(key)) {
      entry.value = redactStreet(value);
    } else if (STREET_PREFIX.test(value)) {
      entry.value = redactStreet(value);
    }
  }
}

const files = readdirSync(sourceDir)
  .filter((name) => name.endsWith('.json'))
  .sort();

const seen = new Set();
const fixtures = [];

for (const name of files) {
  const record = JSON.parse(readFileSync(join(sourceDir, name), 'utf8'));
  if (record.event !== 'posted') continue;

  const extras = record.extras ?? {};
  const signature = [
    extras['android.title']?.value,
    extras['android.ongoingActivityNoti.secondaryInfo']?.value,
    extras['android.subText']?.value,
  ].join('|');
  if (seen.has(signature)) continue;
  seen.add(signature);

  redactExtras(extras);
  fixtures.push({
    recordedAt: record.recordedAt,
    key: record.key,
    groupKey: record.groupKey,
    category: record.category,
    extras,
  });
}

fixtures.sort((left, right) => left.recordedAt - right.recordedAt);
mkdirSync(outDir, { recursive: true });

fixtures.forEach((fixture, index) => {
  const fileName = `fixture-${String(index + 1).padStart(2, '0')}.json`;
  writeFileSync(join(outDir, fileName), `${JSON.stringify(fixture, null, 2)}\n`);
});

console.log(`${fixtures.length} fixtures written to ${outDir}`);
