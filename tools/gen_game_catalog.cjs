#!/usr/bin/env node
/**
 * Generates app/src/main/assets/game_catalog.json from clash-of-clans-data@0.19.1
 * and assets.clashk.ing/static_data.json.
 *
 * Usage:
 *   node tools/gen_game_catalog.cjs [outFile] [optionalUnpackedPkgDir]
 */
const fs = require("node:fs");
const path = require("node:path");
const zlib = require("node:zlib");

const DEFAULT_OUT = path.resolve("app/src/main/assets/game_catalog.json");
const outFile = path.resolve(process.argv[2] || DEFAULT_OUT);
const localPkgDir = process.argv[3] ? path.resolve(process.argv[3]) : null;

const TARBALL_URL = "https://registry.npmjs.org/clash-of-clans-data/-/clash-of-clans-data-0.19.1.tgz";
const STATIC_DATA_URL = "https://assets.clashk.ing/static_data.json";

const TIME_KEYS = ["buildTime", "upgradeTime", "researchTime"];
const COST_KEYS = ["buildCost", "upgradeCost", "researchCost"];
const RES_KEYS = ["buildCostResource", "upgradeCostResource", "researchCostResource"];

const HOME_DIRS = new Set([
  "defenses",
  "traps",
  "army-buildings",
  "resource-buildings",
  "other",
  "walls",
  "town-hall",
  "heroes",
  "pets",
  "troops",
  "spells",
  "siege-machines",
  "guardians",
]);

const BUILDER_DIRS = new Set([
  "defenses",
  "traps",
  "army-buildings",
  "resource-buildings",
  "other",
  "walls",
  "builder-hall",
  "heroes",
  "troops",
]);

const ZAPQUAKE_NAMES = new Set([
  "Air Defense",
  "Inferno Tower",
  "Scattershot",
  "Eagle Artillery",
  "X-Bow",
  "Monolith",
  "Wizard Tower",
  "Bomb Tower",
  "Air Sweeper",
  "Mortar",
  "Spell Tower",
  "Multi-Archer Tower",
  "Ricochet Cannon",
  "Multi-Gear Tower",
  "Firespitter",
  "Clan Castle",
  "Town Hall",
  "Builder's Hut",
]);

const FALLBACK_STAR_BONUS = {
  "8": { shiny: 325, glowy: 18, starry: 0 },
  "9": { shiny: 400, glowy: 22, starry: 0 },
  "10": { shiny: 500, glowy: 27, starry: 0 },
  "11": { shiny: 625, glowy: 34, starry: 0 },
  "12": { shiny: 750, glowy: 42, starry: 0 },
  "13": { shiny: 925, glowy: 50, starry: 1 },
  "14": { shiny: 1050, glowy: 57, starry: 1 },
  "15": { shiny: 1200, glowy: 66, starry: 2 },
  "16": { shiny: 1300, glowy: 69, starry: 2 },
  "17": { shiny: 1400, glowy: 78, starry: 2 },
  "18": { shiny: 1450, glowy: 82, starry: 2 },
  "19": { shiny: 1500, glowy: 85, starry: 2 },
};

const WAR_ORE_BY_TH = {
  "8": { shiny: 380, glowy: 15, starry: 0 },
  "9": { shiny: 440, glowy: 18, starry: 0 },
  "10": { shiny: 560, glowy: 22, starry: 3 },
  "11": { shiny: 680, glowy: 26, starry: 4 },
  "12": { shiny: 810, glowy: 30, starry: 4 },
  "13": { shiny: 940, glowy: 34, starry: 5 },
  "14": { shiny: 1000, glowy: 36, starry: 5 },
  "15": { shiny: 1050, glowy: 37, starry: 6 },
  "16": { shiny: 1110, glowy: 39, starry: 6 },
  "17": { shiny: 1110, glowy: 39, starry: 6 },
  "18": { shiny: 1110, glowy: 39, starry: 6 },
  "19": { shiny: 1110, glowy: 39, starry: 6 },
};

function toSecs(t) {
  if (!t || typeof t !== "object") return 0;
  return (((t.days || 0) * 24 + (t.hours || 0)) * 60 + (t.minutes || 0)) * 60 + (t.seconds || 0);
}

function firstValue(obj, keys) {
  for (const k of keys) {
    if (obj[k] !== undefined && obj[k] !== null) return obj[k];
  }
  return null;
}

function normalizeResource(raw, village) {
  const s = String(raw || "").trim().toLowerCase();
  if (s === "dark elixir") return "dark_elixir";
  if (s === "elixir") return village === "builder" ? "builder_elixir" : "elixir";
  if (s === "gold") return village === "builder" ? "builder_gold" : "gold";
  if (s === "builder elixir") return "builder_elixir";
  if (s === "builder gold") return "builder_gold";
  return s.replace(/\s+/g, "_") || (village === "builder" ? "builder_gold" : "gold");
}

function parseTarFiles(tarBuf) {
  const map = new Map();
  let pos = 0;
  while (pos < tarBuf.length) {
    const hdr = tarBuf.subarray(pos, pos + 512);
    if (hdr[0] === 0) break;
    const name = hdr.subarray(0, 100).toString("utf8").replace(/\0.*$/, "");
    const sizeStr = hdr.subarray(124, 136).toString("utf8").replace(/\0.*$/, "").trim();
    const size = parseInt(sizeStr, 8) || 0;
    pos += 512;
    const body = tarBuf.subarray(pos, pos + size);
    if (name.endsWith(".json")) {
      try {
        map.set(name.replace(/^package\//, ""), JSON.parse(body.toString("utf8")));
      } catch {
        // Ignore unparseable JSON
      }
    }
    pos += Math.ceil(size / 512) * 512;
  }
  return map;
}

function readLocalDirFiles(pkgDir) {
  const map = new Map();
  function walk(dir) {
    for (const f of fs.readdirSync(dir).sort()) {
      const p = path.join(dir, f);
      if (fs.statSync(p).isDirectory()) walk(p);
      else if (f.endsWith(".json")) {
        const rel = path.relative(pkgDir, p).replace(/\\/g, "/");
        map.set(rel, JSON.parse(fs.readFileSync(p, "utf8")));
      }
    }
  }
  walk(path.join(pkgDir, "data"));
  const pkgJson = JSON.parse(fs.readFileSync(path.join(pkgDir, "package.json"), "utf8"));
  map.set("package.json", pkgJson);
  return map;
}

function buildFacilityThLookup(jsonFiles, relPath) {
  const obj = jsonFiles.get(relPath);
  const out = {};
  if (!obj || !Array.isArray(obj.levels)) return out;
  for (const l of obj.levels) {
    const req = l.townHallRequired ?? l.builderHallRequired;
    if (typeof l.level === "number" && typeof req === "number") {
      out[l.level] = req;
    }
  }
  return out;
}

async function main() {
  let jsonFiles;
  if (localPkgDir) {
    jsonFiles = readLocalDirFiles(localPkgDir);
  } else {
    const res = await fetch(TARBALL_URL, { signal: AbortSignal.timeout(30000) });
    if (!res.ok) throw new Error(`Failed to fetch ${TARBALL_URL}: HTTP ${res.status}`);
    const gz = Buffer.from(await res.arrayBuffer());
    const tar = zlib.gunzipSync(gz);
    jsonFiles = parseTarFiles(tar);
  }

  const pkgVersion = jsonFiles.get("package.json")?.version || "0.19.1";

  const labThMap = buildFacilityThLookup(jsonFiles, "data/home/army-buildings/laboratory.json");
  const petHouseThMap = buildFacilityThLookup(jsonFiles, "data/home/army-buildings/pet-house.json");
  const heroHallThMap = buildFacilityThLookup(jsonFiles, "data/home/other/hero-hall.json");
  const workshopThMap = buildFacilityThLookup(jsonFiles, "data/home/army-buildings/workshop.json");
  const starLabBhMap = buildFacilityThLookup(jsonFiles, "data/builder/army-buildings/star-laboratory.json");

  const items = {};
  const equipment = {};
  const zapQuakeDefenses = [];
  let lightningLevels = {};
  let earthquakeLevels = {};
  const achievements = {};

  for (const [relPath, obj] of jsonFiles.entries()) {
    if (relPath === "data/achievements/achievements.json" && Array.isArray(obj.achievements)) {
      for (const ach of obj.achievements) {
        if (!ach.name || !Array.isArray(ach.tiers)) continue;
        achievements[ach.name] = ach.tiers.map((t) => ({
          tier: t.tier,
          req: typeof t.requirement === "number" ? t.requirement : 0,
          ...(typeof t.requirement === "string" ? { reqText: t.requirement } : {}),
          gems: t.gemsRewarded || 0,
        }));
      }
      continue;
    }

    if (relPath.startsWith("data/home/hero-equipment/") && typeof obj.dataId === "number") {
      const levels = Array.isArray(obj.levels)
        ? obj.levels.map((l) => ({
            lvl: l.level,
            shiny: l.upgradeShinyOre || 0,
            glowy: l.upgradeGlowingOre || 0,
            starry: l.upgradeStarryOre || 0,
            bsReq: l.blacksmithLevelRequired || 1,
          }))
        : [];
      const maxLevel = levels.reduce((mx, l) => Math.max(mx, l.lvl || 0), 0);
      equipment[String(obj.dataId)] = {
        id: obj.id || String(obj.dataId),
        name: obj.name || String(obj.dataId),
        hero: obj.hero || "",
        rarity: String(obj.rarity || "Common").toLowerCase(),
        maxLevel,
        levels,
      };
      continue;
    }

    const parts = relPath.split("/");
    if (parts[0] !== "data") continue;
    const village = parts[1];
    const dir = parts[2];
    if (village === "home" && !HOME_DIRS.has(dir)) continue;
    if (village === "builder" && !BUILDER_DIRS.has(dir)) continue;
    if (typeof obj.dataId !== "number" || !Array.isArray(obj.levels)) continue;

    // Exclude supercharge levels
    const normalRawLevels = obj.levels.filter((l) => l.supercharge === undefined);
    if (normalRawLevels.length === 0) continue;

    const countsByTh = {};
    const availArr = Array.isArray(obj.availablePerTownHall)
      ? obj.availablePerTownHall
      : Array.isArray(obj.availablePerBuilderHall)
        ? obj.availablePerBuilderHall
        : null;
    if (availArr) {
      for (const entry of availArr) {
        const th = entry.townHallLevel ?? entry.builderHallLevel;
        if (typeof th === "number" && typeof entry.count === "number" && entry.count > 0) {
          countsByTh[String(th)] = entry.count;
        }
      }
    }

    let primaryResource = null;
    const levels = normalRawLevels.map((l) => {
      const cost = Number(firstValue(l, COST_KEYS) || 0);
      const time = toSecs(firstValue(l, TIME_KEYS));
      const resRaw = firstValue(l, RES_KEYS);
      if (!primaryResource && resRaw) primaryResource = normalizeResource(resRaw, village);

      let thReq = null;
      if (village === "home") {
        thReq =
          l.townHallRequired ??
          (dir === "town-hall" ? l.level : null) ??
          (typeof l.heroHallLevelRequired === "number" ? heroHallThMap[l.heroHallLevelRequired] : null) ??
          (typeof l.petHouseLevelRequired === "number" ? petHouseThMap[l.petHouseLevelRequired] : null) ??
          (typeof l.laboratoryRequired === "number" ? labThMap[l.laboratoryRequired] : null) ??
          (typeof obj.workshopLevelRequired === "number" ? workshopThMap[obj.workshopLevelRequired] : null);
      } else {
        thReq =
          l.builderHallRequired ??
          (dir === "builder-hall" ? l.level : null) ??
          (typeof l.starLaboratoryRequired === "number" ? starLabBhMap[l.starLaboratoryRequired] : null) ??
          (typeof l.laboratoryRequired === "number" ? starLabBhMap[l.laboratoryRequired] : null);
      }

      const row = {
        lvl: l.level,
        cost,
        time,
        thReq: typeof thReq === "number" ? thReq : 1,
      };
      if (typeof l.hitpoints === "number" && l.hitpoints > 0) row.hp = l.hitpoints;
      if (typeof l.damage === "number" && l.damage > 0) row.dmg = l.damage;
      if (typeof l.buildingDamagePercent === "number" && l.buildingDamagePercent > 0) {
        row.eqPct = l.buildingDamagePercent;
      }
      return row;
    });

    items[String(obj.dataId)] = {
      id: obj.id || String(obj.dataId),
      name: obj.name || String(obj.dataId),
      category: dir,
      village,
      resource: primaryResource || (village === "builder" ? "builder_gold" : "gold"),
      countsByTh,
      levels,
    };

    if (village === "home" && obj.dataId === 26000000) {
      for (const l of levels) {
        if (l.dmg) lightningLevels[String(l.lvl)] = l.dmg;
      }
    }
    if (village === "home" && obj.dataId === 26000010) {
      for (const l of levels) {
        if (l.eqPct) earthquakeLevels[String(l.lvl)] = l.eqPct;
      }
    }
    if (village === "home" && ZAPQUAKE_NAMES.has(obj.name)) {
      const hpLevels = levels.filter((l) => l.hp).map((l) => ({ lvl: l.lvl, hp: l.hp }));
      if (hpLevels.length > 0) {
        zapQuakeDefenses.push({
          dataId: obj.dataId,
          name: obj.name,
          levels: hpLevels,
        });
      }
    }
  }

  zapQuakeDefenses.sort((a, b) => a.dataId - b.dataId);

  let starBonusByTh = { ...FALLBACK_STAR_BONUS };
  let warLeagues = {};
  let leagueTiers = {};
  let staticSource = "fallback";
  let sd = null;
  try {
    const sdRes = await fetch(STATIC_DATA_URL, { signal: AbortSignal.timeout(15000) });
    if (sdRes.ok) {
      sd = await sdRes.json();
      staticSource = "assets.clashk.ing/static_data.json";
    }
  } catch {
    // Fall back to local cache when offline
  }
  if (!sd) {
    const cachedStaticPath = path.resolve(".cache/clashking/clashking_static_data.json");
    if (fs.existsSync(cachedStaticPath)) {
      try {
        sd = JSON.parse(fs.readFileSync(cachedStaticPath, "utf8"));
        staticSource = "local-cache/clashking_static_data.json";
      } catch {
        sd = null;
      }
    }
  }
  if (sd) {
    if (Array.isArray(sd.star_bonus)) {
      const parsedBonus = {};
      for (const row of sd.star_bonus) {
        const th = row.townhall_level;
        const r = row.resources || {};
        if (typeof th === "number") {
          parsedBonus[String(th)] = {
            shiny: r.shiny_ore || 0,
            glowy: r.glowy_ore || 0,
            starry: r.starry_ore || 0,
          };
        }
      }
      if (Object.keys(parsedBonus).length > 0) starBonusByTh = parsedBonus;
    }
    if (Array.isArray(sd.war_leagues)) {
      for (const wl of sd.war_leagues) {
        if (!wl.name || !wl.cwl_medals) continue;
        warLeagues[wl.name] = {
          firstPlace: wl.cwl_medals.first_place || 0,
          positionDiff: wl.cwl_medals.position_medal_diff || 0,
          bonusReward: wl.cwl_medals.bonus_reward || 0,
          minBonuses: wl.cwl_medals.minimum_bonus_amount || 0,
          promotions: wl.promotions || 0,
          demotions: wl.demotions || 0,
        };
      }
    }
    if (Array.isArray(sd.league_tiers)) {
      for (const lt of sd.league_tiers) {
        if (!lt || !lt.name) continue;
        const maxWeeklyMedals =
          lt.ranked_medals && typeof lt.ranked_medals.maximum_per_week === "number"
            ? lt.ranked_medals.maximum_per_week
            : Array.isArray(lt.ranked_medals?.placement_rewards)
              ? Math.max(...lt.ranked_medals.placement_rewards.map((p) => p.medals || 0), 0)
              : 0;
        leagueTiers[lt.name] = {
          id: lt._id || 0,
          tier: lt.league_tier || 0,
          groupSize: lt.group_size || 100,
          battleCount: lt.battle_count || 0,
          promotePct: lt.promote_percentage || 0,
          demotePct: lt.demote_percentage || 0,
          maxWeeklyMedals,
          battleModifier: lt.battle_modifier || null,
        };
      }
    }
  }

  const catalog = {
    source: `clash-of-clans-data@${pkgVersion} + ${staticSource}`,
    items,
    equipment,
    starBonusByTh,
    warOreByTh: WAR_ORE_BY_TH,
    warLeagues,
    leagueTiers,
    achievements,
    zapQuake: {
      lightning: lightningLevels,
      earthquake: earthquakeLevels,
      defenses: zapQuakeDefenses,
    },
  };

  fs.mkdirSync(path.dirname(outFile), { recursive: true });
  fs.writeFileSync(outFile, JSON.stringify(catalog) + "\n");
  console.log(
    `wrote ${Object.keys(items).length} items, ${Object.keys(equipment).length} equipment, ${zapQuakeDefenses.length} zapQuake defenses, ${Object.keys(achievements).length} achievements to ${outFile}`,
  );
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
