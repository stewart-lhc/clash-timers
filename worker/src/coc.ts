import type {
  MaxingCategoryStat,
  MaxingSummary,
  OnlineAchievement,
  OnlineCapitalDistrict,
  OnlineClan,
  OnlineClanMember,
  OnlineCwlMemberStat,
  OnlineCwlPlayerRound,
  OnlineCwlPlayerStats,
  OnlineCwlStanding,
  OnlineEquipment,
  OnlineHero,
  OnlinePlayer,
  OnlineRaidDistrict,
  OnlineRaidHistoryItem,
  OnlineRaidSnapshot,
  OnlineUnit,
  OnlineWarAttack,
  OnlineWarEnemyBase,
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
  const activeSuperTroops: string[] = [];
  for (const t of raw.troops ?? []) {
    if (SUPER_TROOPS.has(t.name)) {
      if (t.superTroopIsActive) activeSuperTroops.push(t.name);
      continue;
    }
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
    const capitalDistricts: OnlineCapitalDistrict[] = (rawClan?.clanCapital?.districts ?? [])
      .filter((d) => typeof d.name === "string")
      .map((d) => ({
        name: d.name!,
        level: d.districtHallLevel ?? 1,
      }));
    const memberRoster: OnlineClanMember[] = (rawClan?.memberList ?? [])
      .slice(0, 50)
      .map((m) => ({
        tag: m.tag,
        name: m.name,
        role: m.role ?? "member",
        townHallLevel: m.townHallLevel ?? 1,
        trophies: m.trophies ?? 0,
        donations: m.donations ?? 0,
        donationsReceived: m.donationsReceived ?? 0,
      }));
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
      capitalLeague: rawClan?.capitalLeague?.name ?? null,
      capitalDistricts,
      memberRoster,
    };
  }

  const achievements: OnlineAchievement[] = (raw.achievements ?? []).map((a) => ({
    name: a.name,
    stars: a.stars ?? 0,
    value: a.value ?? 0,
    target: a.target ?? 0,
    village: a.village ?? "home",
  }));
  const gamesChampionPoints =
    achievements.find((a) => a.name.toLowerCase() === "games champion")?.value ?? 0;

  const leagueObj = raw.leagueTier ?? raw.league;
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
    leagueTierId: leagueObj?.id ?? null,
    leagueName: leagueObj?.name ?? null,
    leagueIconUrl: pickIconUrl(leagueObj?.iconUrls),
    builderBaseLeague: raw.builderBaseLeague?.name ?? null,
    legendRank: raw.legendStatistics?.currentSeason?.rank ?? null,
    legendTrophies: raw.legendStatistics?.legendTrophies ?? null,
    legendPrevRank: raw.legendStatistics?.previousSeason?.rank ?? null,
    legendPrevTrophies: raw.legendStatistics?.previousSeason?.trophies ?? null,
    legendBestRank: raw.legendStatistics?.bestSeason?.rank ?? null,
    legendBestTrophies: raw.legendStatistics?.bestSeason?.trophies ?? null,
    activeSuperTroops,
    achievements,
    gamesChampionPoints,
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
    battleModifier: null,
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
    opponentMembers: [],
    cwlSeason: null,
    cwlStandings: [],
    cwlBonusCandidates: [],
    cwlPlayerStats: null,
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

  const opponentBestMap = new Map<string, { stars: number; destruction: number; count: number }>();
  for (const m of members) {
    for (const a of m.attacks ?? []) {
      const key = normalizeTag(a.defenderTag) ?? a.defenderTag;
      const prev = opponentBestMap.get(key) ?? { stars: 0, destruction: 0, count: 0 };
      const better =
        a.stars > prev.stars ||
        (a.stars === prev.stars && a.destructionPercentage > prev.destruction);
      opponentBestMap.set(key, {
        stars: better ? a.stars : prev.stars,
        destruction: better ? Math.round(a.destructionPercentage * 10) / 10 : prev.destruction,
        count: prev.count + 1,
      });
    }
  }

  const opponentMembers: OnlineWarEnemyBase[] = (theirClan?.members ?? [])
    .map((m) => {
      const key = normalizeTag(m.tag) ?? m.tag;
      const fromUs = opponentBestMap.get(key);
      const bestAtk = m.bestOpponentAttack;
      const bestStars = Math.max(bestAtk?.stars ?? 0, fromUs?.stars ?? 0);
      const bestDestruction = Math.max(
        Math.round((bestAtk?.destructionPercentage ?? 0) * 10) / 10,
        fromUs?.destruction ?? 0,
      );
      return {
        tag: m.tag,
        name: m.name,
        townHallLevel: m.townhallLevel ?? 1,
        mapPosition: m.mapPosition ?? 99,
        bestStars,
        bestDestruction,
        defensesCount: Math.max(m.opponentAttacks ?? 0, fromUs?.count ?? 0),
      };
    })
    .sort((a, b) => a.mapPosition - b.mapPosition);

  const playerAttacksUsed = playerMember?.attacks?.length ?? 0;
  return {
    warType,
    state,
    cwlRound,
    battleModifier: rawWar.battleModifier ?? null,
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
    opponentMembers,
    cwlSeason: null,
    cwlStandings: [],
    cwlBonusCandidates: [],
    cwlPlayerStats: null,
  };
}

export function aggregateCwlGroup(
  clanTag: string,
  allWars: Array<{ roundNum: number; war: RawWar }>,
  playerTag: string | null = null,
): {
  standings: OnlineCwlStanding[];
  bonusCandidates: OnlineCwlMemberStat[];
  cwlPlayerStats: OnlineCwlPlayerStats | null;
} {
  const normOur = normalizeTag(clanTag);
  const normPlayer = playerTag ? normalizeTag(playerTag) : null;
  const clanMap = new Map<string, OnlineCwlStanding>();
  const memberMap = new Map<string, OnlineCwlMemberStat>();
  const sortedWars = [...allWars].sort((a, b) => a.roundNum - b.roundNum);

  let playerName = "";
  let playerTh = 1;
  let triples = 0;
  let twoStars = 0;
  let oneStars = 0;
  let zeroStars = 0;
  let defensesTaken = 0;
  let defenseStarsConceded = 0;
  let totalDefenseDestruction = 0;
  const playerRounds: OnlineCwlPlayerRound[] = [];
  const seenPlayerRoundNums = new Set<number>();

  const ensureClan = (side?: RawWarClan): OnlineCwlStanding | null => {
    if (!side?.tag) return null;
    const key = normalizeTag(side.tag) ?? side.tag;
    const existing = clanMap.get(key);
    if (existing) {
      if (!existing.badgeUrl && side.badgeUrls) existing.badgeUrl = pickIconUrl(side.badgeUrls);
      return existing;
    }
    const created: OnlineCwlStanding = {
      tag: key,
      name: side.name ?? key,
      badgeUrl: pickIconUrl(side.badgeUrls),
      stars: 0,
      destruction: 0,
      warsWon: 0,
      warsPlayed: 0,
      isOurClan: normOur === key,
    };
    clanMap.set(key, created);
    return created;
  };

  for (const { roundNum, war } of sortedWars) {
    const isActiveOrEnded = war.state === "inWar" || war.state === "warEnded";
    if (isActiveOrEnded) {
      const c1 = ensureClan(war.clan);
      const c2 = ensureClan(war.opponent);
      if (c1 && war.clan) {
        c1.stars += war.clan.stars ?? 0;
        c1.destruction += war.clan.destructionPercentage ?? 0;
        c1.warsPlayed += 1;
      }
      if (c2 && war.opponent) {
        c2.stars += war.opponent.stars ?? 0;
        c2.destruction += war.opponent.destructionPercentage ?? 0;
        c2.warsPlayed += 1;
      }
      if (war.state === "warEnded" && c1 && c2 && war.clan && war.opponent) {
        const s1 = war.clan.stars ?? 0;
        const s2 = war.opponent.stars ?? 0;
        const d1 = war.clan.destructionPercentage ?? 0;
        const d2 = war.opponent.destructionPercentage ?? 0;
        if (s1 > s2 || (s1 === s2 && d1 > d2)) {
          c1.stars += 10;
          c1.warsWon += 1;
        } else if (s2 > s1 || (s2 === s1 && d2 > d1)) {
          c2.stars += 10;
          c2.warsWon += 1;
        }
      }
    }

    const { ourClan, theirClan } = orientWarSides(war, clanTag);
    if (ourClan && (ourClan.tag ? normalizeTag(ourClan.tag) : null) === normOur) {
      if (isActiveOrEnded) {
        for (const m of ourClan.members ?? []) {
          const mKey = normalizeTag(m.tag) ?? m.tag;
          const prev = memberMap.get(mKey) ?? {
            tag: mKey,
            name: m.name,
            townHallLevel: m.townhallLevel ?? 1,
            stars: 0,
            destruction: 0,
            attacksUsed: 0,
            attacksPossible: 0,
          };
          prev.townHallLevel = m.townhallLevel ?? prev.townHallLevel;
          prev.attacksPossible += 1;
          for (const a of m.attacks ?? []) {
            prev.attacksUsed += 1;
            prev.stars += a.stars;
            prev.destruction += a.destructionPercentage;
          }
          memberMap.set(mKey, prev);
        }
      }

      if (normPlayer && !seenPlayerRoundNums.has(roundNum) && (isActiveOrEnded || war.state === "preparation")) {
        const pMember = (ourClan.members ?? []).find(
          (m) => (normalizeTag(m.tag) ?? m.tag) === normPlayer,
        );
        if (pMember) {
          seenPlayerRoundNums.add(roundNum);
          playerName = pMember.name || playerName;
          playerTh = pMember.townhallLevel ?? playerTh;

          const oppByTag = new Map(
            (theirClan?.members ?? []).map((m) => [normalizeTag(m.tag) ?? m.tag, m]),
          );
          const atk = pMember.attacks?.[0];
          const attacked = Boolean(atk);
          const defKey = atk?.defenderTag ? (normalizeTag(atk.defenderTag) ?? atk.defenderTag) : null;
          const defMember = defKey ? oppByTag.get(defKey) : undefined;
          const atkStars = atk?.stars ?? 0;
          const atkDest = Math.round((atk?.destructionPercentage ?? 0) * 10) / 10;

          if (attacked && isActiveOrEnded) {
            if (atkStars >= 3) triples += 1;
            else if (atkStars === 2) twoStars += 1;
            else if (atkStars === 1) oneStars += 1;
            else zeroStars += 1;
          }

          let defStars: number | null = null;
          let defDest: number | null = null;
          let defAttackerTh: number | null = null;
          if (isActiveOrEnded) {
            let bestDef = pMember.bestOpponentAttack ?? null;
            if (!bestDef) {
              for (const om of theirClan?.members ?? []) {
                for (const oa of om.attacks ?? []) {
                  if ((normalizeTag(oa.defenderTag) ?? oa.defenderTag) === normPlayer) {
                    if (
                      !bestDef ||
                      oa.stars > bestDef.stars ||
                      (oa.stars === bestDef.stars && oa.destructionPercentage > bestDef.destructionPercentage)
                    ) {
                      bestDef = oa;
                    }
                  }
                }
              }
            }
            if (bestDef) {
              defStars = bestDef.stars;
              defDest = Math.round(bestDef.destructionPercentage * 10) / 10;
              const attackerMember = oppByTag.get(normalizeTag(bestDef.attackerTag) ?? bestDef.attackerTag);
              defAttackerTh = attackerMember?.townhallLevel ?? null;
              defensesTaken += 1;
              defenseStarsConceded += bestDef.stars;
              totalDefenseDestruction += bestDef.destructionPercentage;
            }
          }

          playerRounds.push({
            round: roundNum,
            state: war.state ?? "unknown",
            opponentName: theirClan?.name ?? theirClan?.tag ?? "-",
            opponentTag: theirClan?.tag ?? null,
            mapPosition: pMember.mapPosition ?? 0,
            attacked,
            stars: atkStars,
            destruction: atkDest,
            defenderTag: atk?.defenderTag ?? null,
            defenderName: defMember?.name ?? null,
            defenderTownHall: defMember?.townhallLevel ?? null,
            defenderMapPosition: defMember?.mapPosition ?? null,
            defenseStars: defStars,
            defenseDestruction: defDest,
            defenseAttackerTownHall: defAttackerTh,
          });
        }
      }
    }
  }

  const standings = [...clanMap.values()]
    .map((s) => ({ ...s, destruction: Math.round(s.destruction * 100) / 100 }))
    .sort((a, b) => b.stars - a.stars || b.destruction - a.destruction);

  const sortedMembers = [...memberMap.values()]
    .map((m) => ({ ...m, destruction: Math.round(m.destruction * 10) / 10 }))
    .sort((a, b) => b.stars - a.stars || b.destruction - a.destruction || a.attacksUsed - b.attacksUsed);

  const bonusCandidates = sortedMembers.slice(0, 20);

  let cwlPlayerStats: OnlineCwlPlayerStats | null = null;
  if (normPlayer && (memberMap.has(normPlayer) || playerRounds.length > 0)) {
    const agg = memberMap.get(normPlayer);
    const rankIdx = sortedMembers.findIndex((m) => m.tag === normPlayer);
    const stars = agg?.stars ?? 0;
    const destruction = agg?.destruction ?? 0;
    const attacksUsed = agg?.attacksUsed ?? 0;
    const attacksPossible = agg?.attacksPossible ?? 0;

    cwlPlayerStats = {
      tag: normPlayer,
      name: agg?.name || playerName || normPlayer,
      townHallLevel: agg?.townHallLevel ?? playerTh,
      rankInClan: rankIdx >= 0 ? rankIdx + 1 : 0,
      rosterSize: sortedMembers.length,
      stars,
      destruction,
      avgStars: attacksUsed > 0 ? Math.round((stars / attacksUsed) * 100) / 100 : 0,
      avgDestruction: attacksUsed > 0 ? Math.round((destruction / attacksUsed) * 10) / 10 : 0,
      attacksUsed,
      attacksPossible,
      triples,
      twoStars,
      oneStars,
      zeroStars,
      defensesTaken,
      defenseStarsConceded,
      avgDefenseDestruction:
        defensesTaken > 0 ? Math.round((totalDefenseDestruction / defensesTaken) * 10) / 10 : 0,
      rounds: playerRounds,
    };
  }

  return { standings, bonusCandidates, cwlPlayerStats };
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

  // Fetch all populated rounds (warEnded wars are cached longer by edge cache inside fetchUpstream or standard TTL)
  const allRoundWars: Array<{ roundNum: number; war: RawWar }> = [];
  const ourCandidates: Array<{ roundNum: number; war: RawWar }> = [];

  for (let idx = rounds.length - 1; idx >= 0; idx--) {
    const warTags = (rounds[idx]?.warTags ?? []).filter((t) => t && t !== "#0");
    if (warTags.length === 0) continue;

    const roundWars = await Promise.all(
      warTags.map((wt) => fetchUpstream<RawWar>(`/clanwarleagues/wars/${encodeTag(wt)}`, 180)),
    );
    for (const r of roundWars) {
      if (r.status !== 200 || !r.data) continue;
      allRoundWars.push({ roundNum: idx + 1, war: r.data });
      const c = r.data.clan?.tag ? normalizeTag(r.data.clan.tag) : null;
      const o = r.data.opponent?.tag ? normalizeTag(r.data.opponent.tag) : null;
      if (c === normClan || o === normClan) {
        ourCandidates.push({ roundNum: idx + 1, war: r.data });
      }
    }
  }

  if (ourCandidates.length === 0) {
    return emptyWarSnapshot("notInWar");
  }

  const rank = (s?: string) => (s === "inWar" ? 3 : s === "preparation" ? 2 : s === "warEnded" ? 1 : 0);
  ourCandidates.sort((a, b) => rank(b.war.state) - rank(a.war.state) || b.roundNum - a.roundNum);
  const picked = ourCandidates[0]!;
  const snapshot = normalizeWar(picked.war, clanTag, playerTag, "cwl", picked.roundNum);
  const { standings, bonusCandidates, cwlPlayerStats } = aggregateCwlGroup(clanTag, allRoundWars, playerTag);
  return {
    ...snapshot,
    cwlSeason: cwlRes.data.season ?? null,
    cwlStandings: standings,
    cwlBonusCandidates: bonusCandidates,
    cwlPlayerStats,
  };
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
      currentDistricts: [],
      recentSeasons: [],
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

  // Extract unfinished enemy districts from the active raid target (or latest attackLog entry)
  const attackLog = latest.attackLog ?? [];
  const activeTarget =
    attackLog.find((entry) => (entry.districts ?? []).some((d) => (d.destructionPercent ?? 0) < 100)) ??
    attackLog[0];
  const currentDistricts: OnlineRaidDistrict[] = (activeTarget?.districts ?? [])
    .filter((d) => typeof d.name === "string")
    .map((d) => ({
      enemyClanName: activeTarget?.defender?.name ?? "",
      districtName: d.name!,
      hallLevel: d.districtHallLevel ?? 1,
      destructionPercent: d.destructionPercent ?? 0,
      attackCount: d.attackCount ?? 0,
    }));

  const recentSeasons: OnlineRaidHistoryItem[] = (items ?? []).slice(0, 6).map((s) => {
    const pm = normPlayer
      ? (s.members ?? []).find((m) => (normalizeTag(m.tag) ?? m.tag) === normPlayer)
      : undefined;
    return {
      startTime: parseCocTime(s.startTime),
      endTime: parseCocTime(s.endTime),
      totalLoot: s.capitalTotalLoot ?? 0,
      raidsCompleted: s.raidsCompleted ?? 0,
      offensiveReward: s.offensiveReward ?? 0,
      defensiveReward: s.defensiveReward ?? 0,
      playerAttacksUsed: nonNegInt(pm?.attacks, 0),
      playerLooted: nonNegInt(pm?.capitalResourcesLooted, 0),
    };
  });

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
    currentDistricts,
    recentSeasons,
  };
}
