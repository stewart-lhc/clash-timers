import type {
  MaxingCategoryStat,
  MaxingSummary,
  OnlineClan,
  OnlineEquipment,
  OnlineHero,
  OnlinePlayer,
  OnlineRaidSnapshot,
  OnlineUnit,
  OnlineWarAttack,
  OnlineWarMember,
  OnlineWarSnapshot,
  RawClan,
  RawCwlGroup,
  RawPlayer,
  RawRaidSeason,
  RawWar,
  RawWarClan,
  UpstreamResult,
} from "./types.ts";

const VALID_TAG_REGEX = /^[0289PYLQGRJCUV]{3,15}$/;

const SIEGE_MACHINES = new Set([
  "Wall Wrecker",
  "Battle Blimp",
  "Stone Slammer",
  "Siege Barracks",
  "Log Launcher",
  "Flame Flinger",
  "Battle Drill",
  "Troop Launcher",
]);

const PETS = new Set([
  "L.A.S.S.I",
  "Electro Owl",
  "Mighty Yak",
  "Unicorn",
  "Frosty",
  "Diggy",
  "Poison Lizard",
  "Phoenix",
  "Spirit Fox",
  "Angry Jelly",
  "Sneezy",
]);

const SUPER_TROOPS = new Set([
  "Super Barbarian",
  "Super Archer",
  "Sneaky Goblin",
  "Super Wall Breaker",
  "Super Giant",
  "Rocket Balloon",
  "Super Wizard",
  "Super Dragon",
  "Inferno Dragon",
  "Super Minion",
  "Super Valkyrie",
  "Super Witch",
  "Ice Hound",
  "Super Bowler",
  "Super Miner",
  "Super Hog Rider",
  "Super Yeti",
]);

const EPIC_EQUIPMENT = new Set([
  "Giant Gauntlet",
  "Frozen Arrow",
  "Fireball",
  "Spiky Ball",
  "Rocket Spear",
  "Magic Mirror",
  "Lavaloon Puppet",
  "Electro Boots",
  "Snake Bracelet",
  "Action Figure",
  "Dark Crown",
  "Heroic Torch",
]);

/**
 * Normalizes a Clash of Clans player/clan tag (`#...`) and replaces ambiguous `O` with `0`.
 * Returns normalized `#TAG` or `null` if invalid.
 */
export function normalizeTag(raw: string): string | null {
  let decoded = raw;
  try {
    decoded = decodeURIComponent(raw);
  } catch {
    decoded = raw;
  }
  const clean = decoded
    .trim()
    .replace(/^#+/, "")
    .toUpperCase()
    .replace(/O/g, "0");
  if (!VALID_TAG_REGEX.test(clean)) return null;
  return `#${clean}`;
}

export function encodeTag(tag: string): string {
  return encodeURIComponent(tag.startsWith("#") ? tag : `#${tag}`);
}

/**
 * Parses Supercell's compact ISO-8601 format (`YYYYMMDDTHHmmss.000Z`) or standard ISO timestamps
 * into Unix epoch seconds.
 */
export function parseCocTime(raw?: string | null): number | null {
  if (!raw || typeof raw !== "string") return null;
  const trimmed = raw.trim();
  const compact = /^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})(?:\.\d+)?Z$/.exec(trimmed);
  const iso = compact
    ? `${compact[1]}-${compact[2]}-${compact[3]}T${compact[4]}:${compact[5]}:${compact[6]}Z`
    : trimmed;
  const ms = Date.parse(iso);
  if (Number.isNaN(ms)) return null;
  return Math.floor(ms / 1000);
}

function pickIconUrl(icons?: { tiny?: string; small?: string; medium?: string; large?: string }): string | null {
  return icons?.medium ?? icons?.small ?? icons?.large ?? icons?.tiny ?? null;
}

function buildCategoryStat(items: ReadonlyArray<{ level: number; maxLevel: number }>): MaxingCategoryStat {
  let currentLevels = 0;
  let maxLevels = 0;
  let maxedCount = 0;
  for (const item of items) {
    if (item.maxLevel <= 0) continue;
    const clamped = Math.min(Math.max(0, item.level), item.maxLevel);
    currentLevels += clamped;
    maxLevels += item.maxLevel;
    if (clamped >= item.maxLevel) maxedCount += 1;
  }
  const totalCount = items.filter((i) => i.maxLevel > 0).length;
  const pct = maxLevels > 0 ? Math.round((currentLevels / maxLevels) * 100) : 100;
  return { currentLevels, maxLevels, maxedCount, totalCount, pct };
}

function sumStats(parts: MaxingCategoryStat[]): MaxingCategoryStat {
  const currentLevels = parts.reduce((acc, p) => acc + p.currentLevels, 0);
  const maxLevels = parts.reduce((acc, p) => acc + p.maxLevels, 0);
  const maxedCount = parts.reduce((acc, p) => acc + p.maxedCount, 0);
  const totalCount = parts.reduce((acc, p) => acc + p.totalCount, 0);
  const pct = maxLevels > 0 ? Math.round((currentLevels / maxLevels) * 100) : 0;
  return { currentLevels, maxLevels, maxedCount, totalCount, pct };
}

export function isEpicEquipment(name: string, maxLevel: number): boolean {
  if (EPIC_EQUIPMENT.has(name)) return true;
  return maxLevel >= 27;
}

export function normalizePlayer(raw: RawPlayer, rawClan?: RawClan | null): OnlinePlayer {
  const heroes: OnlineHero[] = (raw.heroes ?? []).map((h) => ({
    name: h.name,
    level: h.level,
    maxLevel: h.maxLevel,
    village: h.village ?? "home",
    equipment: (h.equipment ?? []).map((eq) => ({
      name: eq.name,
      level: eq.level,
      maxLevel: eq.maxLevel,
      isEpic: isEpicEquipment(eq.name, eq.maxLevel),
    })),
  }));

  const heroEquipment: OnlineEquipment[] = (raw.heroEquipment ?? []).map((eq) => ({
    name: eq.name,
    level: eq.level,
    maxLevel: eq.maxLevel,
    isEpic: isEpicEquipment(eq.name, eq.maxLevel),
  }));

  const units: OnlineUnit[] = [];
  for (const h of heroes) {
    units.push({
      name: h.name,
      level: h.level,
      maxLevel: h.maxLevel,
      category: h.village === "builderBase" ? "bb_hero" : "hero",
    });
  }
  for (const t of raw.troops ?? []) {
    if (SUPER_TROOPS.has(t.name)) continue;
    const category =
      t.village === "builderBase"
        ? "bb_troop"
        : PETS.has(t.name)
          ? "pet"
          : SIEGE_MACHINES.has(t.name)
            ? "siege"
            : "troop";
    units.push({
      name: t.name,
      level: t.level,
      maxLevel: t.maxLevel,
      category,
    });
  }
  for (const s of raw.spells ?? []) {
    units.push({
      name: s.name,
      level: s.level,
      maxLevel: s.maxLevel,
      category: s.village === "builderBase" ? "bb_spell" : "spell",
    });
  }

  const maxing: MaxingSummary = (() => {
    const homeHeroes = buildCategoryStat(units.filter((u) => u.category === "hero"));
    const equip = buildCategoryStat(heroEquipment);
    const homeTroops = buildCategoryStat(units.filter((u) => u.category === "troop"));
    const spells = buildCategoryStat(units.filter((u) => u.category === "spell"));
    const siegeMachines = buildCategoryStat(units.filter((u) => u.category === "siege"));
    const pets = buildCategoryStat(units.filter((u) => u.category === "pet"));
    const builderBase = buildCategoryStat(units.filter((u) => u.category === "bb_troop" || u.category === "bb_hero"));
    const overall = sumStats([homeHeroes, equip, homeTroops, spells, siegeMachines, pets, builderBase]);
    return {
      overall,
      heroes: homeHeroes,
      equipment: equip,
      homeTroops,
      spells,
      siegeMachines,
      pets,
      builderBase,
    };
  })();

  let clan: OnlineClan | null = null;
  if (raw.clan) {
    clan = {
      tag: raw.clan.tag,
      name: raw.clan.name,
      level: rawClan?.clanLevel ?? raw.clan.clanLevel ?? 1,
      badgeUrl: pickIconUrl(rawClan?.badgeUrls ?? raw.clan.badgeUrls),
      role: raw.role ?? null,
      membersCount: rawClan?.members ?? null,
      warWinStreak: rawClan?.warWinStreak ?? null,
      warWins: rawClan?.warWins ?? null,
      warLeague: rawClan?.warLeague?.name ?? null,
      isWarLogPublic: rawClan?.isWarLogPublic ?? null,
      capitalHallLevel: rawClan?.clanCapital?.capitalHallLevel ?? null,
    };
  }

  const leagueObj = raw.league ?? raw.leagueTier;
  return {
    tag: raw.tag,
    name: raw.name,
    townHallLevel: raw.townHallLevel ?? 1,
    townHallWeaponLevel: raw.townHallWeaponLevel ?? null,
    builderHallLevel: raw.builderHallLevel ?? null,
    expLevel: raw.expLevel ?? 1,
    trophies: raw.trophies ?? 0,
    bestTrophies: raw.bestTrophies ?? 0,
    builderBaseTrophies: raw.builderBaseTrophies ?? 0,
    bestBuilderBaseTrophies: raw.bestBuilderBaseTrophies ?? 0,
    warStars: raw.warStars ?? 0,
    attackWins: raw.attackWins ?? 0,
    defenseWins: raw.defenseWins ?? 0,
    warPreference: raw.warPreference ?? null,
    donations: raw.donations ?? 0,
    donationsReceived: raw.donationsReceived ?? 0,
    clanCapitalContributions: raw.clanCapitalContributions ?? 0,
    leagueName: leagueObj?.name ?? null,
    leagueIconUrl: pickIconUrl(leagueObj?.iconUrls),
    builderBaseLeague: raw.builderBaseLeague?.name ?? null,
    legendRank: raw.legendStatistics?.currentSeason?.rank ?? null,
    legendTrophies: raw.legendStatistics?.legendTrophies ?? null,
    clan,
    heroes,
    heroEquipment,
    units,
    maxing,
  };
}

export function emptyWarSnapshot(state = "notInWar"): OnlineWarSnapshot {
  return {
    warType: "none",
    state,
    cwlRound: null,
    teamSize: 0,
    attacksPerMember: 2,
    preparationStartTime: null,
    startTime: null,
    endTime: null,
    clanName: null,
    clanTag: null,
    clanBadgeUrl: null,
    clanStars: 0,
    clanDestruction: 0,
    clanAttacksUsed: 0,
    opponentName: null,
    opponentTag: null,
    opponentBadgeUrl: null,
    opponentStars: 0,
    opponentDestruction: 0,
    opponentAttacksUsed: 0,
    playerInWar: false,
    playerAttacksUsed: 0,
    playerAttacksTotal: 0,
    playerBestStars: 0,
    playerAttacks: [],
    unattackedMembers: [],
  };
}

function orientWarSides(rawWar: RawWar, clanTag: string): { ourClan?: RawWarClan; theirClan?: RawWarClan } {
  const norm = normalizeTag(clanTag);
  const cTag = rawWar.clan?.tag ? normalizeTag(rawWar.clan.tag) : null;
  const oTag = rawWar.opponent?.tag ? normalizeTag(rawWar.opponent.tag) : null;
  if (norm && oTag === norm && cTag !== norm) {
    return { ourClan: rawWar.opponent, theirClan: rawWar.clan };
  }
  return { ourClan: rawWar.clan, theirClan: rawWar.opponent };
}

export function normalizeWar(
  rawWar: RawWar,
  clanTag: string,
  playerTag: string | null,
  warType: "regular" | "cwl",
  cwlRound: number | null = null,
): OnlineWarSnapshot {
  const state = rawWar.state ?? "notInWar";
  if (state === "notInWar") {
    return emptyWarSnapshot("notInWar");
  }

  const { ourClan, theirClan } = orientWarSides(rawWar, clanTag);
  const attacksPerMember = warType === "cwl" ? 1 : (rawWar.attacksPerMember ?? 2);
  const members = ourClan?.members ?? [];
  const oppByTag = new Map((theirClan?.members ?? []).map((m) => [normalizeTag(m.tag) ?? m.tag, m]));

  const normPlayer = playerTag ? normalizeTag(playerTag) : null;
  const playerMember = normPlayer
    ? members.find((m) => (normalizeTag(m.tag) ?? m.tag) === normPlayer)
    : undefined;

  const playerAttacks: OnlineWarAttack[] = (playerMember?.attacks ?? []).map((a) => {
    const defKey = normalizeTag(a.defenderTag) ?? a.defenderTag;
    const def = oppByTag.get(defKey);
    return {
      defenderTag: a.defenderTag,
      defenderName: def?.name ?? null,
      defenderTownHall: def?.townhallLevel ?? null,
      stars: a.stars,
      destructionPercentage: Math.round(a.destructionPercentage * 10) / 10,
    };
  });

  const unattackedMembers: OnlineWarMember[] = members
    .filter((m) => (m.attacks?.length ?? 0) < attacksPerMember)
    .map((m) => ({
      tag: m.tag,
      name: m.name,
      townHallLevel: m.townhallLevel ?? 1,
      mapPosition: m.mapPosition ?? 99,
      attacksUsed: m.attacks?.length ?? 0,
      attacksTotal: attacksPerMember,
    }))
    .sort((a, b) => a.mapPosition - b.mapPosition);

  const playerAttacksUsed = playerMember?.attacks?.length ?? 0;
  return {
    warType,
    state,
    cwlRound,
    teamSize: rawWar.teamSize ?? members.length,
    attacksPerMember,
    preparationStartTime: parseCocTime(rawWar.preparationStartTime),
    startTime: parseCocTime(rawWar.startTime),
    endTime: parseCocTime(rawWar.endTime),
    clanName: ourClan?.name ?? null,
    clanTag: ourClan?.tag ?? null,
    clanBadgeUrl: pickIconUrl(ourClan?.badgeUrls),
    clanStars: ourClan?.stars ?? 0,
    clanDestruction: Math.round((ourClan?.destructionPercentage ?? 0) * 100) / 100,
    clanAttacksUsed: ourClan?.attacks ?? 0,
    opponentName: theirClan?.name ?? null,
    opponentTag: theirClan?.tag ?? null,
    opponentBadgeUrl: pickIconUrl(theirClan?.badgeUrls),
    opponentStars: theirClan?.stars ?? 0,
    opponentDestruction: Math.round((theirClan?.destructionPercentage ?? 0) * 100) / 100,
    opponentAttacksUsed: theirClan?.attacks ?? 0,
    playerInWar: Boolean(playerMember),
    playerAttacksUsed,
    playerAttacksTotal: playerMember ? attacksPerMember : 0,
    playerBestStars: playerAttacks.reduce((mx, a) => Math.max(mx, a.stars), 0),
    playerAttacks,
    unattackedMembers,
  };
}

export async function resolveWarOrCwl(
  clanTag: string,
  playerTag: string | null,
  fetchUpstream: <T>(path: string, ttlSec: number) => Promise<UpstreamResult<T>>,
): Promise<OnlineWarSnapshot> {
  const encodedClan = encodeTag(clanTag);
  const warRes = await fetchUpstream<RawWar>(`/clans/${encodedClan}/currentwar`, 180);

  if (warRes.status === 403) {
    return emptyWarSnapshot("privateWarLog");
  }
  if (warRes.status === 200 && warRes.data && warRes.data.state && warRes.data.state !== "notInWar") {
    return normalizeWar(warRes.data, clanTag, playerTag, "regular", null);
  }

  // Fallback: check if the clan is currently in CWL
  const cwlRes = await fetchUpstream<RawCwlGroup>(`/clans/${encodedClan}/currentwar/leaguegroup`, 300);
  if (cwlRes.status !== 200 || !cwlRes.data || cwlRes.data.state === "notInWar") {
    return emptyWarSnapshot("notInWar");
  }

  const rounds = cwlRes.data.rounds ?? [];
  const normClan = normalizeTag(clanTag);

  // Inspect populated rounds from newest to oldest so active war comes first
  const candidates: Array<{ roundNum: number; war: RawWar }> = [];
  for (let idx = rounds.length - 1; idx >= 0; idx--) {
    const warTags = (rounds[idx]?.warTags ?? []).filter((t) => t && t !== "#0");
    if (warTags.length === 0) continue;

    const roundWars = await Promise.all(
      warTags.map((wt) => fetchUpstream<RawWar>(`/clanwarleagues/wars/${encodeTag(wt)}`, 180)),
    );
    const match = roundWars.find((r) => {
      if (r.status !== 200 || !r.data) return false;
      const c = r.data.clan?.tag ? normalizeTag(r.data.clan.tag) : null;
      const o = r.data.opponent?.tag ? normalizeTag(r.data.opponent.tag) : null;
      return c === normClan || o === normClan;
    });
    if (match?.data) {
      candidates.push({ roundNum: idx + 1, war: match.data });
      if (match.data.state === "inWar") break;
    }
  }

  if (candidates.length === 0) {
    return emptyWarSnapshot("notInWar");
  }

  const rank = (s?: string) => (s === "inWar" ? 3 : s === "preparation" ? 2 : s === "warEnded" ? 1 : 0);
  candidates.sort((a, b) => rank(b.war.state) - rank(a.war.state) || b.roundNum - a.roundNum);
  const picked = candidates[0]!;
  return normalizeWar(picked.war, clanTag, playerTag, "cwl", picked.roundNum);
}

function nonNegInt(value: number | undefined, fallback: number): number {
  if (typeof value === "number" && Number.isFinite(value)) {
    return Math.max(0, Math.trunc(value));
  }
  return fallback;
}

export function normalizeRaidSeason(
  items: RawRaidSeason[] | undefined,
  playerTag: string | null,
  playerTownHallLevel: number | null = null,
): OnlineRaidSnapshot {
  const latest = items?.[0];
  if (!latest) {
    return {
      state: "none",
      startTime: null,
      endTime: null,
      capitalTotalLoot: 0,
      raidsCompleted: 0,
      totalAttacks: 0,
      enemyDistrictsDestroyed: 0,
      offensiveReward: 0,
      defensiveReward: 0,
      playerAttacksUsed: 0,
      playerAttacksTotal: 0,
      playerAttackLimit: 0,
      playerBonusAttackLimit: 0,
      playerLooted: 0,
      participantsCount: 0,
    };
  }

  const state = latest.state === "ongoing" ? "ongoing" : "ended";
  const members = latest.members ?? [];
  const participantsCount = members.length;
  const normPlayer = playerTag ? normalizeTag(playerTag) : null;
  const member = normPlayer
    ? members.find((m) => (normalizeTag(m.tag) ?? m.tag) === normPlayer)
    : undefined;

  let playerAttacksUsed = 0;
  let playerAttackLimit = 0;
  let playerBonusAttackLimit = 0;
  let playerAttacksTotal = 0;

  if (member) {
    playerAttacksUsed = nonNegInt(member.attacks, 0);
    playerAttackLimit = nonNegInt(member.attackLimit, 5);
    playerBonusAttackLimit = nonNegInt(member.bonusAttackLimit, 0);
    playerAttacksTotal = playerAttackLimit + playerBonusAttackLimit;
  } else if (state === "ongoing" && normPlayer !== null) {
    const ineligible =
      (playerTownHallLevel !== null && playerTownHallLevel < 6) ||
      participantsCount >= 50;
    if (!ineligible) {
      const sampleBase = members.find(
        (m) => typeof m.attackLimit === "number" && Number.isFinite(m.attackLimit) && m.attackLimit > 0,
      )?.attackLimit;
      playerAttackLimit = sampleBase !== undefined ? Math.max(0, Math.trunc(sampleBase)) : 5;
      playerAttacksTotal = playerAttackLimit;
    }
  }

  return {
    state,
    startTime: parseCocTime(latest.startTime),
    endTime: parseCocTime(latest.endTime),
    capitalTotalLoot: latest.capitalTotalLoot ?? 0,
    raidsCompleted: latest.raidsCompleted ?? 0,
    totalAttacks: latest.totalAttacks ?? 0,
    enemyDistrictsDestroyed: latest.enemyDistrictsDestroyed ?? 0,
    offensiveReward: latest.offensiveReward ?? 0,
    defensiveReward: latest.defensiveReward ?? 0,
    playerAttacksUsed,
    playerAttacksTotal,
    playerAttackLimit,
    playerBonusAttackLimit,
    playerLooted: nonNegInt(member?.capitalResourcesLooted, 0),
    participantsCount,
  };
}
