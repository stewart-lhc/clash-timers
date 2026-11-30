const fs = require('fs');
const path = require('path');

const [pkgDir, outNames, outTimes] = process.argv.slice(2);
const version = JSON.parse(fs.readFileSync(path.join(pkgDir, 'package.json'), 'utf8')).version;
const builderDir = path.join(pkgDir, 'data', 'builder');

const SKIP_DIRS = new Set(['walls', 'leagues']);
const TIME_KEYS = ['buildTime', 'upgradeTime', 'researchTime'];
const secs = t => (((t.days || 0) * 24 + (t.hours || 0)) * 60 + (t.minutes || 0)) * 60 + (t.seconds || 0);

const names = {};
const times = {};

function putTime(id, level, t) {
  if (typeof id !== 'number' || typeof level !== 'number' || !t) return;
  const byLevel = (times[id] = times[id] || {});
  const s = secs(t);
  if (s > 0 && !(level in byLevel)) byLevel[level] = s;
}

function levelTime(l) {
  for (const k of TIME_KEYS) if (l[k]) return l[k];
  return null;
}

function scan(o, skipTimes) {
  if (Array.isArray(o)) return o.forEach(x => scan(x, skipTimes));
  if (!o || typeof o !== 'object') return;
  if (typeof o.dataId === 'number' && typeof o.name === 'string') {
    names[o.dataId] = o.name;
  }
  if (!skipTimes && typeof o.dataId === 'number' && Array.isArray(o.levels)) {
    for (const l of o.levels) putTime(o.dataId, l.level, levelTime(l));
  }
  for (const k in o) if (k !== 'upgrades' && k !== 'levels') scan(o[k], skipTimes);
}

(function walk(d, skipTimes) {
  for (const f of fs.readdirSync(d).sort()) {
    const p = path.join(d, f);
    if (fs.statSync(p).isDirectory()) walk(p, skipTimes || SKIP_DIRS.has(f));
    else if (p.endsWith('.json')) scan(JSON.parse(fs.readFileSync(p, 'utf8')), skipTimes);
  }
})(builderDir, false);

const sortedNames = Object.fromEntries(Object.keys(names).map(Number).sort((a, b) => a - b).map(k => [k, names[k]]));
const sortedTimes = Object.fromEntries(Object.keys(times).map(Number).sort((a, b) => a - b).map(k => [k, times[k]]));

fs.writeFileSync(outNames, JSON.stringify({ source: `clash-of-clans-data@${version} (data/builder)`, names: sortedNames }, null, 1) + '\n');
fs.writeFileSync(outTimes, JSON.stringify({ source: `clash-of-clans-data@${version} (data/builder)`, times: sortedTimes }) + '\n');
console.log(`wrote ${Object.keys(sortedNames).length} BB names and ${Object.keys(sortedTimes).length} BB upgrade time tables`);
