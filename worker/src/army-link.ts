import { ARMY_LINK_CATALOG, type ArmyLinkCatalog } from "./army-link-catalog.ts";

export interface ParsedArmyHero {
  heroId: number;
  name: string;
  mode: number | null;
  petId: number | null;
  petName: string | null;
  equipmentIds: number[];
  equipmentNames: string[];
}

export interface ParsedArmyUnit {
  unitId: number;
  name: string;
  count: number;
  type: "Troop" | "Spell" | "Siege";
  housingSpace: number;
  isSuper: boolean;
  isFlying: boolean;
}

export interface ParsedArmy {
  heroes: ParsedArmyHero[];
  troops: ParsedArmyUnit[];
  spells: ParsedArmyUnit[];
  sieges: ParsedArmyUnit[];
  ccTroops: ParsedArmyUnit[];
  ccSpells: ParsedArmyUnit[];
  housingSpace: number;
  coreUnits: string[];
  style: ArmyStyle;
  archetypeKey: string;
}

export type ArmyStyle =
  | "ground"
  | "air"
  | "hybrid"
  | "smash"
  | "queen_charge"
  | "blimp"
  | "spam"
  | "farming";

export interface BuildCopyArmyInput {
  heroes?: Array<{
    heroClashId: number;
    mode?: number | null;
    petClashId?: number | null;
    equipmentClashIds?: number[];
  }>;
  troops?: Array<{ clashId: number; count: number }>;
  spells?: Array<{ clashId: number; count: number }>;
  ccTroops?: Array<{ clashId: number; count: number }>;
  ccSpells?: Array<{ clashId: number; count: number }>;
}

export interface ParsedBaseRef {
  thLevel: number;
  village: "home" | "builder";
  isWarBase: boolean;
  region: "global" | "cn";
  layoutId: string;
  copyUrl: string | null;
  cnShortCode: string | null;
}

export function unescapeHtmlEntities(raw: string): string {
  return raw
    .replace(/&amp;/gi, "&")
    .replace(/&#0*38;/gi, "&")
    .replace(/&#x0*26;/gi, "&")
    .trim();
}

function parseUnitList(
  rawSection: string,
  kind: "troop" | "spell",
  catalog: ArmyLinkCatalog,
): ParsedArmyUnit[] {
  if (!rawSection) return [];
  const out: ParsedArmyUnit[] = [];
  for (const part of rawSection.split("-")) {
    const trimmed = part.trim();
    if (!trimmed) continue;
    const match = /^(\d+)x(\d+)$/i.exec(trimmed);
    if (!match) continue;
    const count = Number(match[1]);
    const unitId = Number(match[2]);
    if (!Number.isFinite(count) || !Number.isFinite(unitId) || count <= 0) continue;

    const meta = kind === "spell" ? catalog.spells[String(unitId)] : catalog.troops[String(unitId)];
    const type: "Troop" | "Spell" | "Siege" =
      kind === "spell"
        ? "Spell"
        : meta?.type === "Siege"
          ? "Siege"
          : "Troop";

    out.push({
      unitId,
      name: meta?.name ?? `${type}#${unitId}`,
      count,
      type,
      housingSpace: meta?.housingSpace ?? (type === "Spell" ? 1 : 1),
      isSuper: Boolean(meta?.isSuper),
      isFlying: Boolean(meta?.isFlying),
    });
  }
  return out;
}

function parseHeroSection(rawSection: string, catalog: ArmyLinkCatalog): ParsedArmyHero[] {
  if (!rawSection) return [];
  const out: ParsedArmyHero[] = [];
  for (const part of rawSection.split("-")) {
    const trimmed = part.trim();
    if (!trimmed) continue;
    const match = /^(\d+)(?:m(\d+))?(?:p(\d+))?(?:e(\d+(?:_\d+)*))?$/i.exec(trimmed);
    if (!match) continue;
    const heroId = Number(match[1]);
    const mode = match[2] !== undefined ? Number(match[2]) : null;
    const petId = match[3] !== undefined ? Number(match[3]) : null;
    const equipRaw = match[4];
    const equipmentIds = equipRaw
      ? equipRaw
          .split("_")
          .map((x) => Number(x))
          .filter((x) => Number.isFinite(x))
      : [];

    const name = catalog.heroes[String(heroId)] ?? `Hero#${heroId}`;
    const petName = petId !== null ? (catalog.pets[String(petId)] ?? `Pet#${petId}`) : null;
    const equipmentNames = equipmentIds.map(
      (id) => catalog.equipment[String(id)]?.name ?? `Equipment#${id}`,
    );

    out.push({
      heroId,
      name,
      mode,
      petId,
      petName,
      equipmentIds,
      equipmentNames,
    });
  }
  return out;
}

export function classifyArmy(
  troops: ParsedArmyUnit[],
  spells: ParsedArmyUnit[],
  sieges: ParsedArmyUnit[],
  ccTroops: ParsedArmyUnit[],
): { coreUnits: string[]; style: ArmyStyle; archetypeKey: string } {
  const allMainTroops = [...troops].sort(
    (a, b) => b.count * Math.max(1, b.housingSpace) - a.count * Math.max(1, a.housingSpace),
  );
  const meaningful = allMainTroops.filter((u) => u.count * u.housingSpace >= 10);
  const top = (meaningful.length > 0 ? meaningful : allMainTroops).slice(0, 3);
  const coreUnits = top.map((u) => u.name);

  const unitCounts = new Map<string, number>();
  const unitSpaces = new Map<string, number>();
  for (const u of [...troops, ...sieges, ...ccTroops]) {
    const key = u.name.toLowerCase();
    unitCounts.set(key, (unitCounts.get(key) ?? 0) + u.count);
    unitSpaces.set(key, (unitSpaces.get(key) ?? 0) + u.count * Math.max(1, u.housingSpace));
  }
  const spellCounts = new Map<string, number>();
  for (const s of spells) {
    const key = s.name.toLowerCase();
    spellCounts.set(key, (spellCounts.get(key) ?? 0) + s.count);
  }

  const hasUnit = (needle: string, minCount = 1): boolean =>
    (unitCounts.get(needle.toLowerCase()) ?? 0) >= minCount;
  const hasSpell = (needle: string, minCount = 1): boolean =>
    (spellCounts.get(needle.toLowerCase()) ?? 0) >= minCount;

  const totalMainSpace = troops.reduce((sum, u) => sum + u.count * Math.max(1, u.housingSpace), 0);
  const flyingSpace = troops
    .filter((u) => u.isFlying)
    .reduce((sum, u) => sum + u.count * Math.max(1, u.housingSpace), 0);

  let archetypeKey = "general";
  if (hasUnit("Sneaky Goblin", 15) || hasUnit("Goblin", 40) || hasUnit("Super Barbarian", 15)) {
    archetypeKey = "farming";
  } else if (hasUnit("Root Rider", 2)) {
    archetypeKey = "root_rider";
  } else if (hasUnit("Electro Dragon", 3)) {
    archetypeKey = "electro_dragon";
  } else if (hasUnit("Super Archer", 2) && hasUnit("Battle Blimp", 1) && hasSpell("Invisibility", 3)) {
    archetypeKey = "super_archer_blimp";
  } else if (hasUnit("Super Wizard", 2) && hasUnit("Battle Blimp", 1) && hasSpell("Invisibility", 3)) {
    archetypeKey = "super_archer_blimp";
  } else if ((hasUnit("Miner", 5) || hasUnit("Super Miner", 2)) && (hasUnit("Hog Rider", 5) || hasUnit("Super Hog Rider", 3))) {
    archetypeKey = "hybrid";
  } else if (hasUnit("Super Witch", 2)) {
    archetypeKey = "super_witch";
  } else if (hasUnit("Super Bowler", 2) || hasUnit("Bowler", 6)) {
    archetypeKey = "bowler";
  } else if (hasUnit("Dragon", 5) || hasUnit("Super Dragon", 3) || hasUnit("Dragon Rider", 3)) {
    archetypeKey = "dragon";
  } else if (hasUnit("Lava Hound", 1) && hasUnit("Balloon", 12)) {
    archetypeKey = "lava_loon";
  } else if (hasUnit("Yeti", 3) || hasUnit("Thrower", 3)) {
    archetypeKey = "yeti_smash";
  } else if (hasUnit("Witch", 5)) {
    archetypeKey = "witch";
  } else if (hasUnit("Valkyrie", 6)) {
    archetypeKey = "valkyrie";
  } else if (hasUnit("Electro Titan", 2)) {
    archetypeKey = "electro_titan";
  } else if (hasUnit("Healer", 4)) {
    archetypeKey = "queen_charge";
  } else if (coreUnits[0]) {
    archetypeKey = coreUnits[0].toLowerCase().replace(/[^a-z0-9]+/g, "_");
  }

  let style: ArmyStyle = "ground";
  if (archetypeKey === "farming") {
    style = "farming";
  } else if (hasUnit("Battle Blimp", 1) && (hasSpell("Invisibility", 3) || hasSpell("Clone", 1))) {
    style = "blimp";
  } else if (totalMainSpace > 0 && flyingSpace / totalMainSpace >= 0.58) {
    style = "air";
  } else if (hasUnit("Healer", 4) && archetypeKey !== "super_witch") {
    style = "queen_charge";
  } else if (archetypeKey === "hybrid") {
    style = "hybrid";
  } else if (
    archetypeKey === "super_witch" ||
    archetypeKey === "bowler" ||
    archetypeKey === "yeti_smash" ||
    archetypeKey === "electro_titan"
  ) {
    style = "smash";
  } else if (archetypeKey === "root_rider" || archetypeKey === "witch" || archetypeKey === "valkyrie") {
    style = "spam";
  }

  return { coreUnits, style, archetypeKey };
}

export function parseCopyArmyUrl(
  rawUrl: string,
  catalog: ArmyLinkCatalog = ARMY_LINK_CATALOG,
): ParsedArmy | null {
  const clean = unescapeHtmlEntities(rawUrl);
  let armyParam = "";
  try {
    const parsed = new URL(clean);
    if (parsed.searchParams.get("action")?.toLowerCase() !== "copyarmy") return null;
    armyParam = parsed.searchParams.get("army") ?? "";
  } catch {
    const match = /[?&]army=([^&\s]+)/i.exec(clean);
    if (!match?.[1]) return null;
    armyParam = decodeURIComponent(match[1]);
  }
  if (!armyParam) return null;

  const sections = new Map<string, string>();
  const sectionRe = /([hidus])([^hidus]*)/gi;
  let m: RegExpExecArray | null;
  while ((m = sectionRe.exec(armyParam)) !== null) {
    const key = m[1]?.toLowerCase();
    const val = m[2] ?? "";
    if (key) sections.set(key, val);
  }

  const heroes = parseHeroSection(sections.get("h") ?? "", catalog);
  const mainUnits = parseUnitList(sections.get("u") ?? "", "troop", catalog);
  const troops = mainUnits.filter((u) => u.type !== "Siege");
  const sieges = mainUnits.filter((u) => u.type === "Siege");
  const spells = parseUnitList(sections.get("s") ?? "", "spell", catalog);
  const ccTroops = parseUnitList(sections.get("i") ?? "", "troop", catalog);
  const ccSpells = parseUnitList(sections.get("d") ?? "", "spell", catalog);

  if (troops.length === 0 && spells.length === 0 && heroes.length === 0 && ccTroops.length === 0) {
    return null;
  }

  const housingSpace = troops.reduce((sum, u) => sum + u.count * u.housingSpace, 0);
  const { coreUnits, style, archetypeKey } = classifyArmy(troops, spells, sieges, ccTroops);

  return {
    heroes,
    troops,
    spells,
    sieges,
    ccTroops,
    ccSpells,
    housingSpace,
    coreUnits,
    style,
    archetypeKey,
  };
}

export function buildCopyArmyUrl(input: BuildCopyArmyInput, lang = "en"): string {
  const parts: string[] = [];

  if (input.heroes && input.heroes.length > 0) {
    const heroSegs = input.heroes.map((h) => {
      let s = `${h.heroClashId}`;
      if (h.mode !== undefined && h.mode !== null) s += `m${h.mode}`;
      if (h.petClashId !== undefined && h.petClashId !== null) s += `p${h.petClashId}`;
      if (h.equipmentClashIds && h.equipmentClashIds.length > 0) {
        s += `e${h.equipmentClashIds.join("_")}`;
      }
      return s;
    });
    parts.push(`h${heroSegs.join("-")}`);
  }

  if (input.ccTroops && input.ccTroops.length > 0) {
    const ccSegs = input.ccTroops.filter((u) => u.count > 0).map((u) => `${u.count}x${u.clashId}`);
    if (ccSegs.length > 0) parts.push(`i${ccSegs.join("-")}`);
  }

  if (input.ccSpells && input.ccSpells.length > 0) {
    const ccSpellSegs = input.ccSpells.filter((s) => s.count > 0).map((s) => `${s.count}x${s.clashId}`);
    if (ccSpellSegs.length > 0) parts.push(`d${ccSpellSegs.join("-")}`);
  }

  if (input.troops && input.troops.length > 0) {
    const troopSegs = input.troops.filter((u) => u.count > 0).map((u) => `${u.count}x${u.clashId}`);
    if (troopSegs.length > 0) parts.push(`u${troopSegs.join("-")}`);
  }

  if (input.spells && input.spells.length > 0) {
    const spellSegs = input.spells.filter((s) => s.count > 0).map((s) => `${s.count}x${s.clashId}`);
    if (spellSegs.length > 0) parts.push(`s${spellSegs.join("-")}`);
  }

  return `https://link.clashofclans.com/${lang}?action=CopyArmy&army=${parts.join("")}`;
}

export function parseBaseLinkOrCode(raw: string): ParsedBaseRef | null {
  const clean = unescapeHtmlEntities(raw);
  if (!clean) return null;

  // Bare CN short code e.g. TH18:WB:AAAA... or TH10:BB2:... or BH10:BB:...
  const shortMatch = /^((TH|BH)(\d{1,2}):(WB|HV|BB2?):[A-Za-z0-9_-]{6,})$/i.exec(clean);
  if (shortMatch?.[1] && shortMatch[2] && shortMatch[3] && shortMatch[4]) {
    const kindPrefix = shortMatch[2].toUpperCase();
    const thLevel = Number(shortMatch[3]);
    const layoutType = shortMatch[4].toUpperCase();
    return {
      thLevel,
      village: kindPrefix === "BH" || layoutType.startsWith("BB") ? "builder" : "home",
      isWarBase: layoutType === "WB",
      region: "cn",
      layoutId: shortMatch[1],
      copyUrl: null,
      cnShortCode: shortMatch[1],
    };
  }

  try {
    const url = new URL(clean);
    if (!url.hostname.endsWith("clashofclans.com")) return null;
    if (url.searchParams.get("action")?.toLowerCase() !== "openlayout") return null;
    const rawId = url.searchParams.get("id") ?? "";
    const decodedId = decodeURIComponent(rawId);
    const idMatch = /^(TH|BH)(\d{1,2}):(WB|HV|BB2?|CC):/i.exec(decodedId);
    const kindPrefix = (idMatch?.[1] ?? "TH").toUpperCase();
    const thLevel = idMatch?.[2] ? Number(idMatch[2]) : 0;
    const layoutType = (idMatch?.[3] ?? "HV").toUpperCase();
    const isCn = url.searchParams.get("platform")?.toLowerCase() === "tencent";

    return {
      thLevel,
      village: kindPrefix === "BH" || layoutType.startsWith("BB") ? "builder" : "home",
      isWarBase: layoutType === "WB",
      region: isCn ? "cn" : "global",
      layoutId: decodedId || rawId,
      copyUrl: url.toString(),
      cnShortCode: isCn && decodedId ? decodedId : null,
    };
  } catch {
    return null;
  }
}

const UNIT_ZH_MAP: Record<string, string> = {
  "Barbarian": "野蛮人",
  "Archer": "弓箭手",
  "Giant": "巨人",
  "Goblin": "哥布林",
  "Wall Breaker": "炸弹人",
  "Balloon": "气球兵",
  "Wizard": "法师",
  "Healer": "天使",
  "Dragon": "飞龙",
  "P.E.K.K.A": "皮卡超人",
  "Baby Dragon": "飞龙宝宝",
  "Miner": "矿工",
  "Electro Dragon": "雷电飞龙",
  "Yeti": "大雪怪",
  "Dragon Rider": "龙骑士",
  "Electro Titan": "雷霆泰坦",
  "Root Rider": "根蔓骑士",
  "Thrower": "巨矛投手",
  "Minion": "亡灵",
  "Hog Rider": "野猪骑士",
  "Valkyrie": "瓦基丽武神",
  "Golem": "戈仑石人",
  "Witch": "女巫",
  "Lava Hound": "熔岩猎犬",
  "Bowler": "巨石投手",
  "Ice Golem": "戈仑冰人",
  "Headhunter": "英雄猎手",
  "Apprentice Warden": "守护者学徒",
  "Druid": "德鲁伊",
  "Super Barbarian": "超级野蛮人",
  "Super Archer": "超级弓箭手",
  "Sneaky Goblin": "隐秘哥布林",
  "Super Wall Breaker": "超级炸弹人",
  "Super Giant": "超级巨人",
  "Rocket Balloon": "火箭气球兵",
  "Super Wizard": "超级法师",
  "Super Dragon": "超级飞龙",
  "Super Miner": "超级矿工",
  "Super Valkyrie": "超级瓦基丽武神",
  "Super Witch": "超级女巫",
  "Ice Hound": "寒冰猎犬",
  "Super Bowler": "超级巨石投手",
  "Super Hog Rider": "超级野猪骑士",
  "Super Yeti": "超级大雪怪",
  "Ruin Witch": "废墟女巫",
  "Furnace": "熔炉",
  "Meteor Golem": "陨石戈仑",
  "Inferno Dragon": "地狱飞龙",
  "Super Minion": "超级亡灵",
  "Battle Blimp": "攻城飞艇",
  "Log Launcher": "攻城滚木车",
  "Siege Barracks": "攻城训练营",
  "Flame Flinger": "攻城烈焰车",
  "Battle Drill": "攻城钻机",
  "Stone Slammer": "攻城气球",
  "Wall Wrecker": "攻城战车",
  "Troop Launcher": "部队发射器",
  "Sky Wagon": "飞天战车",
  "Barch Squad": "蛮弓小队",
  "Giant Wizard Squad": "胖法小队",
  "Wall Breaker Squad": "炸弹人小队",
  "Minion Squad": "亡灵小队",
  "Balloon Squad": "气球小队",
  "Golem Witch Squad": "石巫小队",
  "Hog Rider Squad": "野猪骑士小队",
  "Miner Squad": "矿工小队",
  "Healer Squad": "天使小队",
  "P.E.K.K.A Titan Squad": "皮卡泰坦小队",
  "Dragon Squad": "飞龙小队",
  "Baby Dragon Squad": "龙宝小队",
};

const SPELL_ZH_MAP: Record<string, string> = {
  "Lightning": "雷电",
  "Healing": "治疗",
  "Rage": "狂暴",
  "Jump": "弹跳",
  "Freeze": "冰冻",
  "Poison": "毒药",
  "Earthquake": "地震",
  "Haste": "急速",
  "Clone": "镜像",
  "Skeleton": "骷髅",
  "Bat": "蝙蝠",
  "Invisibility": "隐身",
  "Recall": "召回",
  "Overgrowth": "根蔓法术",
  "Revive": "复活",
  "Ice Block": "冰块",
  "Totem": "图腾",
  "Angry Spell": "愤怒",
  "Heroic": "英雄",
};

const CATEGORY_ZH_MAP: Record<string, string> = {
  war_anti3: "部落战防三阵",
  war_anti2: "部落战防二阵",
  cwl: "联赛防三星阵",
  trophy: "传奇杯冲杯阵",
  farming: "护资源打鱼阵",
  hybrid: "综合万金油阵",
  progress: "种树/升级阵",
  builder: "夜世界实战阵型",
};

export function translateUnitZh(enName: string): string {
  if (UNIT_ZH_MAP[enName]) return UNIT_ZH_MAP[enName];
  if (enName.toLowerCase().endsWith(" squad")) {
    const base = enName.slice(0, -6).trim();
    const zhBase = UNIT_ZH_MAP[base];
    return zhBase ? `${zhBase}小队` : enName;
  }
  return enName;
}

export function translateSpellZh(enName: string): string {
  return SPELL_ZH_MAP[enName] ?? SPELL_ZH_MAP[enName.replace(/\s+Spell$/i, "")] ?? enName;
}

export type QualityTier = "pro" | "featured" | "community";

export function computeQualityTier(
  kind: "base" | "army",
  sourceName: string,
  hasExactVideo: boolean,
  upvotes = 0,
  copyCount = 0,
): QualityTier {
  if (kind === "base") {
    if (sourceName === "blueprint" || sourceName === "cocbasedrop" || (sourceName === "youtube" && hasExactVideo)) {
      return "pro";
    }
    if (sourceName === "clashly" || sourceName === "aicoc") {
      return "featured";
    }
    return "community";
  }
  if (sourceName === "blueprint" || sourceName === "youtube") {
    return "pro";
  }
  if (sourceName === "clasharmies" && (upvotes >= 5 || copyCount >= 3)) {
    return "featured";
  }
  return "community";
}

export function formatSourceLabelZh(sourceName: string, region = "global"): string {
  switch (sourceName) {
    case "blueprint":
      return "Blueprint 职业团队";
    case "cocbasedrop":
      return "CocBaseDrop 职业阵";
    case "youtube":
      return "YouTube 实测";
    case "clashly":
      return "Clashly 热度榜";
    case "aicoc":
      return region === "cn" ? "阵型工坊 · 国服" : "阵型工坊";
    case "basemelon":
      return "BaseMelon";
    case "cocbases":
      return "Cocbases";
    case "clashcodes":
      return "ClashCodes";
    case "clasharmies":
      return "ClashArmies 社区";
    default:
      return sourceName || "战术库";
  }
}

export function enrichBaseTagsZh(opts: {
  category: string;
  titleEn: string;
  titleZh: string;
  rawTags: string[];
  village: "home" | "builder";
  thLevel: number;
  sourceName: string;
  hasExactVideo: boolean;
}): string[] {
  const result: string[] = [];
  const pushTag = (t: string) => {
    const clean = t.trim();
    if (clean && !result.includes(clean)) result.push(clean);
  };

  const tier = computeQualityTier("base", opts.sourceName, opts.hasExactVideo);
  if (tier === "pro") pushTag("职业精选");
  if (opts.hasExactVideo) pushTag("实测视频");

  const sceneMap: Record<string, string> = {
    war_anti3: "防三星",
    war_anti2: "防二星",
    cwl: "部落联赛",
    trophy: "传奇冲杯",
    farming: "护资源",
    hybrid: "万金油",
    progress: "种树阵",
    builder: "夜世界",
  };
  if (opts.village === "builder") {
    pushTag("夜世界");
  } else if (sceneMap[opts.category]) {
    pushTag(sceneMap[opts.category]!);
  }
  if (opts.village === "home" && opts.thLevel >= 4 && opts.thLevel <= 9) pushTag("低本神阵");

  const haystack = `${opts.titleEn} ${opts.titleZh} ${opts.rawTags.join(" ")}`;
  if (/anti[\s-]?(?:air|dragon)|防飞龙|防空/i.test(haystack)) pushTag("防飞龙");
  if (/root\s*rider|anti[\s-]?rr|防根蔓/i.test(haystack)) pushTag("防根蔓");
  if (/edrag|electro\s*dragon|防电龙|防雷龙/i.test(haystack)) pushTag("防电龙");
  if (/anti[\s-]?(?:ground|smash|yeti|bowler)|防地面/i.test(haystack)) pushTag("防地面");
  if (/ring|box|回字/i.test(haystack)) pushTag("回字阵");
  if (/teaser|bait|trap|引导/i.test(haystack)) pushTag("引导阵");
  if (/island|diamond|孤岛|菱形/i.test(haystack)) pushTag("孤岛阵");
  if (/poison|毒药塔|双毒/i.test(haystack)) pushTag("双毒塔");
  if (/invis|隐身塔/i.test(haystack)) pushTag("隐身塔");
  if (/dark\s*elixir|\bde\b|护黑/i.test(haystack)) pushTag("护黑水");

  // Keep clean Chinese tags from rawTags; drop noisy raw English tokens or IDs
  for (const raw of opts.rawTags) {
    const clean = raw.trim();
    if (/[\u4e00-\u9fff]/.test(clean) && clean.length >= 2 && clean.length <= 10) {
      pushTag(clean);
    }
  }

  return result.slice(0, 6);
}

export function enrichArmyTagsZh(opts: {
  parsed: ParsedArmy | null;
  titleEn: string;
  rawTags: string[];
  thLevel: number;
  style: string;
  scenario: string;
  difficulty: number;
  sourceName: string;
  hasExactVideo: boolean;
}): string[] {
  const result: string[] = [];
  const pushTag = (t: string) => {
    const clean = t.trim();
    if (clean && !result.includes(clean)) result.push(clean);
  };

  if (opts.sourceName === "blueprint" || opts.sourceName === "youtube") pushTag("职业教学");
  if (opts.hasExactVideo) pushTag("实测视频");
  if (opts.difficulty === 1) pushTag("新手友好");
  if (opts.thLevel >= 1 && opts.thLevel <= 9) pushTag("低本强推");

  const parsed = opts.parsed;
  const unitSet = new Set<string>();
  const spellSet = new Set<string>();
  const equipSet = new Set<string>();
  if (parsed) {
    for (const u of [...parsed.troops, ...parsed.sieges, ...parsed.ccTroops]) unitSet.add(u.name.toLowerCase());
    for (const s of [...parsed.spells, ...parsed.ccSpells]) spellSet.add(s.name.toLowerCase());
    for (const h of parsed.heroes) {
      for (const eq of h.equipmentNames) equipSet.add(eq.toLowerCase());
    }
  }

  const lowerTitle = opts.titleEn.toLowerCase();
  if (equipSet.has("fireball") || lowerTitle.includes("fireball")) pushTag("火球流");
  if (equipSet.has("electro boots") || lowerTitle.includes("rc charge") || lowerTitle.includes("spirit walk")) pushTag("电靴流");
  if (unitSet.has("root rider") || lowerTitle.includes("root rider")) pushTag("根蔓流");
  if (unitSet.has("dragon") || unitSet.has("super dragon")) pushTag("飞龙流");
  if (unitSet.has("electro dragon")) pushTag("雷龙流");
  if (unitSet.has("super yeti") || unitSet.has("yeti")) pushTag("超雪流");
  if (unitSet.has("thrower")) pushTag("巨矛流");
  if ((unitSet.has("battle blimp") && (spellSet.has("invisibility") || spellSet.has("clone"))) || opts.style === "blimp") {
    pushTag("飞艇爆本");
  }
  if (opts.style === "queen_charge") pushTag("天女滑步");
  if (opts.style === "hybrid") pushTag("矿猪流");
  if (unitSet.has("lava hound") && unitSet.has("balloon")) pushTag("狗球流");
  if (unitSet.has("witch") || unitSet.has("super witch") || unitSet.has("ruin witch")) pushTag("女巫流");
  if ([...unitSet].some((n) => n.endsWith(" squad"))) pushTag("小队流");
  if (unitSet.has("sneaky goblin") || opts.style === "farming") pushTag("打鱼偷本");

  return result.slice(0, 6);
}

export function buildArmySummaryZh(parsed: ParsedArmy | null, _thLevel: number): string {
  if (!parsed) return "";
  const sortedTroops = [...parsed.troops].sort(
    (a, b) => b.count * Math.max(1, b.housingSpace) - a.count * Math.max(1, a.housingSpace),
  );
  const topTroops = sortedTroops.slice(0, 3).map((u) => `${translateUnitZh(u.name)}×${u.count}`);

  const spellNames: string[] = [];
  for (const s of [...parsed.spells].sort((a, b) => b.count - a.count)) {
    const zh = translateSpellZh(s.name);
    if (!spellNames.includes(zh)) spellNames.push(zh);
    if (spellNames.length >= 2) break;
  }

  const siege = parsed.sieges[0]?.name ? translateUnitZh(parsed.sieges[0].name) : "";
  const parts: string[] = [];
  if (topTroops.length > 0) parts.push(`核心：${topTroops.join(" · ")}`);
  if (spellNames.length > 0) parts.push(`法术：${spellNames.join("/")}`);
  if (siege) parts.push(siege);
  else if (parsed.heroes.length > 0) parts.push(`${parsed.heroes.length}英雄`);
  return parts.join(" | ");
}

export function translateTitleAndTagsZh(
  titleEn: string,
  tags: string[],
  coreUnits: string[],
  thLevel: number,
  kind: "base" | "army",
  categoryOrStyle?: string,
): { titleZh: string; tagsZh: string[] } {
  const hasCjk = /[\u4e00-\u9fff]/.test(titleEn);
  if (hasCjk) {
    return { titleZh: titleEn, tagsZh: tags };
  }

  if (kind === "base") {
    const catName = CATEGORY_ZH_MAP[categoryOrStyle ?? "war_anti3"] ?? "实战阵型";
    const hints: string[] = [];
    const lower = `${titleEn} ${tags.join(" ")}`.toLowerCase();
    if (lower.includes("anti 3") || lower.includes("anti-3")) hints.push("防三星");
    if (lower.includes("anti 2") || lower.includes("anti-2")) hints.push("防二星");
    if (lower.includes("anti air") || lower.includes("anti-dragon") || lower.includes("anti dragon")) hints.push("防飞龙");
    if (lower.includes("anti root") || lower.includes("root rider")) hints.push("防根蔓");
    if (lower.includes("ring")) hints.push("回字阵");
    if (lower.includes("teaser")) hints.push("引导阵");
    if (lower.includes("poison")) hints.push("双毒塔");
    if (lower.includes("invis")) hints.push("隐身塔");

    const thPrefix = categoryOrStyle === "builder" ? `夜${thLevel}本` : `${thLevel}本`;
    const titleZh = hints.length > 0
      ? `${thPrefix} ${catName}（${hints.slice(0, 2).join("·")}）`
      : `${thPrefix} ${catName}`;
    return { titleZh, tagsZh: [...new Set(hints.concat(tags))] };
  }

  const unitNamesZh = coreUnits.slice(0, 3).map(translateUnitZh);
  const lower = `${titleEn} ${tags.join(" ")}`.toLowerCase();
  let prefix = "";
  if (lower.includes("queen charge") || lower.includes("qc ")) prefix = "天女";
  else if (lower.includes("warden walk") || lower.includes("warden charge")) prefix = "天咏";
  else if (lower.includes("blimp") || lower.includes("sarch") || lower.includes("super archer")) prefix = "飞艇";
  else if (lower.includes("smash")) prefix = "暴力";
  else if (lower.includes("hydra")) prefix = "水龙";

  const titleZh = unitNamesZh.length > 0
    ? `${thLevel}本 ${prefix}${unitNamesZh.join("+")}`
    : `${thLevel}本 ${titleEn}`;
  return { titleZh, tagsZh: tags };
}
