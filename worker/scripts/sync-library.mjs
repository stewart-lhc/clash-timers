#!/usr/bin/env node
/**
 * Triggers chunked library synchronization on the ccbuddy-api Worker so each
 * source, Town Hall tier, and page stays well under Cloudflare Worker subrequest limits.
 *
 * Env vars:
 *   WORKER_URL        (default: https://ccbuddy-api.stewart-jas23.workers.dev)
 *   SYNC_ADMIN_TOKEN  (required; matches Worker secret SYNC_ADMIN_TOKEN)
 *   MODE              ("regular" | "backfill" | "lowth_and_enrich")
 */

const WORKER_URL = (process.env.WORKER_URL || "https://ccbuddy-api.stewart-jas23.workers.dev").replace(/\/+$/, "");
const TOKEN = (process.env.SYNC_ADMIN_TOKEN || "").trim();
const MODE = (process.env.MODE || "regular").trim();

if (!TOKEN) {
  console.error("Missing SYNC_ADMIN_TOKEN environment variable.");
  process.exit(1);
}

function buildIncrementalUpgradeChunks() {
  const list = [];

  // 1. Blueprint CoC 2026 pro base articles + paired YouTube videos
  for (let p = 1; p <= 4; p += 1) {
    list.push(`source=blueprint_bases&page=${p}&limit=8`);
  }

  // 2. Low-TH Home (TH9..TH4) & Builder Base (BH6..BH4) via Clashly
  for (const th of [9, 8, 7, 6, 5, 4]) {
    list.push(`source=clashly&village=home&th=${th}&page=1&limit=30`);
  }
  for (const bh of [6, 5, 4]) {
    list.push(`source=clashly&village=builder&th=${bh}&page=1&limit=30`);
  }

  // 3. Low-TH Home (TH9..TH4) & Builder Base (BH6..BH4) via BaseMelon
  for (const th of [9, 8, 7, 6, 5, 4]) {
    list.push(`source=basemelon&village=home&th=${th}&page=1&limit=18`);
  }
  for (const bh of [6, 5, 4]) {
    list.push(`source=basemelon&village=builder&th=${bh}&page=1&limit=15`);
  }

  // 4. Low-TH 2026 Armies (TH10..TH5) via ClashArmies
  for (const th of [10, 9, 8, 7, 6, 5]) {
    list.push(`source=clasharmies&th=${th}&page=1`);
  }

  // 5. Enrich existing D1 metadata (tags_json + summary_zh) in 160-row pages
  for (let p = 1; p <= 16; p += 1) {
    list.push(`source=enrich&page=${p}&limit=160`);
  }

  return list;
}

function buildBackfillChunks() {
  const list = [
    "source=youtube&limit=15",
    "source=cocbasedrop&limit=40",
    "source=cocbasedrop&limit=40",
    "source=aicoc&region=cn&limit=80",
    "source=aicoc&region=cn&limit=80",
    "source=aicoc&region=global&limit=80",
    "source=blueprint_bases&page=1&limit=8",
    "source=blueprint_bases&page=2&limit=8",
    "source=blueprint_bases&page=3&limit=8",
    "source=blueprint_bases&page=4&limit=8",
  ];

  // Clashly Home (TH19..TH4) & Builder Base (BH10..BH4)
  for (const [th, pages] of [
    [19, 5],
    [18, 4],
    [17, 3],
    [16, 2],
    [15, 2],
    [14, 2],
    [13, 2],
    [12, 2],
    [11, 2],
    [10, 1],
    [9, 1],
    [8, 1],
    [7, 1],
    [6, 1],
    [5, 1],
    [4, 1],
  ]) {
    for (let p = 1; p <= pages; p += 1) {
      list.push(`source=clashly&village=home&th=${th}&page=${p}&limit=30`);
    }
  }
  for (const [bh, pages] of [
    [10, 2],
    [9, 2],
    [8, 2],
    [7, 2],
    [6, 1],
    [5, 1],
    [4, 1],
  ]) {
    for (let p = 1; p <= pages; p += 1) {
      list.push(`source=clashly&village=builder&th=${bh}&page=${p}&limit=30`);
    }
  }

  // BaseMelon Home (TH19..TH4) & Builder (BH10..BH4)
  for (const [th, pages] of [
    [19, 2],
    [18, 2],
    [17, 1],
    [16, 1],
    [15, 1],
    [14, 1],
    [13, 1],
    [12, 1],
    [9, 1],
    [8, 1],
    [7, 1],
    [6, 1],
    [5, 1],
    [4, 1],
  ]) {
    for (let p = 1; p <= pages; p += 1) {
      list.push(`source=basemelon&village=home&th=${th}&page=${p}&limit=18`);
    }
  }
  for (const bh of [10, 9, 6, 5, 4]) {
    list.push(`source=basemelon&village=builder&th=${bh}&page=1&limit=15`);
  }

  // ClashCodes English 2026 bases (TH19..TH15)
  for (const [th, pages] of [
    [19, 2],
    [18, 2],
    [17, 1],
    [16, 1],
    [15, 1],
  ]) {
    for (let p = 1; p <= pages; p += 1) {
      list.push(`source=clashcodes&th=${th}&page=${p}&limit=18`);
    }
  }

  // Cocbases 2026 Home bases
  for (const th of [18, 17, 16, 15, 14]) {
    list.push(`source=cocbases&th=${th}&page=1&limit=18`);
    list.push(`source=cocbases&th=${th}&page=2&limit=18`);
  }

  // Blueprint CoC 2026 armies (79 articles -> 5 pages of 18)
  for (let p = 1; p <= 5; p += 1) {
    list.push(`source=blueprint&page=${p}&limit=18`);
  }

  // ClashArmies newest-first 2026 pages & per-TH TH19..TH5
  for (let p = 1; p <= 25; p += 2) {
    list.push(`source=clasharmies&page=${p}`);
  }
  for (const th of [19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5]) {
    list.push(`source=clasharmies&th=${th}&page=1`);
  }

  return list;
}

const regularChunks = [
  "source=youtube&limit=10",
  "source=cocbasedrop&limit=30",
  "source=blueprint_bases&page=1&limit=8",
  "source=aicoc&region=cn&limit=60",
  "source=aicoc&region=global&limit=60",
  "source=clashly&village=home&th=19&page=1&limit=25",
  "source=clashly&village=home&th=18&page=1&limit=25",
  "source=clashly&village=home&th=17&page=1&limit=25",
  "source=clashly&village=builder&th=10&page=1&limit=25",
  "source=basemelon&village=home&th=19&page=1&limit=15",
  "source=basemelon&village=home&th=18&page=1&limit=15",
  "source=basemelon&village=builder&th=10&page=1&limit=15",
  "source=clashcodes&th=19&page=1&limit=15",
  "source=clashcodes&th=18&page=1&limit=15",
  "source=cocbases&page=1&limit=15",
  "source=blueprint&page=1&limit=15",
  "source=clasharmies&page=1",
  "source=clasharmies&page=3",
  "source=clasharmies&th=19&page=1",
  "source=clasharmies&th=18&page=1",
];

const chunks =
  MODE === "backfill"
    ? buildBackfillChunks()
    : MODE === "lowth_and_enrich"
      ? buildIncrementalUpgradeChunks()
      : regularChunks;

async function main() {
  let failures = 0;
  for (let i = 0; i < chunks.length; i += 1) {
    const query = chunks[i];
    const url = `${WORKER_URL}/v1/library/admin/sync?${query}`;
    try {
      const res = await fetch(url, {
        method: "POST",
        headers: { "X-Sync-Secret": TOKEN },
        signal: AbortSignal.timeout(65000),
      });
      const text = await res.text();
      if (!res.ok) {
        failures += 1;
        console.error(`[FAIL ${res.status}] (${i + 1}/${chunks.length}) ${query}: ${text}`);
      } else {
        console.log(`[OK] (${i + 1}/${chunks.length}) ${query}: ${text}`);
      }
    } catch (err) {
      failures += 1;
      console.error(`[ERR] (${i + 1}/${chunks.length}) ${query}:`, err instanceof Error ? err.message : String(err));
    }
  }
  if (failures > 0) {
    process.exitCode = 1;
  }
}

main();
