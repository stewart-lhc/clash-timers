import {
  buildArmySummaryZh,
  computeQualityTier,
  enrichArmyTagsZh,
  enrichBaseTagsZh,
  formatSourceLabelZh,
  type ParsedArmy,
  type QualityTier,
} from "./army-link.ts";
import { runLibrarySync, type SyncOptions } from "./library-sync.ts";
import type { WorkerEnv } from "./types.ts";

const REAL_BASE_IMAGE_SQL =
  "((image_r2_key IS NOT NULL AND image_r2_key != '' AND image_r2_key NOT LIKE 'videos/%') OR (image_source_url IS NOT NULL AND image_source_url != '' AND image_source_url NOT LIKE '%ytimg.com%' AND image_source_url NOT LIKE '%youtube.com%')) AND COALESCE(image_r2_key, '') NOT LIKE 'videos/%' AND COALESCE(image_source_url, '') NOT LIKE '%ytimg.com%' AND COALESCE(image_source_url, '') NOT LIKE '%youtube.com%'";

export interface LibraryVideoDto {
  id: string;
  platform: "youtube" | "bilibili";
  externalId: string;
  title: string;
  channelName: string;
  thumbnailUrl: string | null;
  durationSec: number | null;
  lang: "zh" | "en";
  startSec: number;
  watchUrl: string;
  embedUrl: string;
}

export interface LibraryBaseDto {
  id: string;
  village: "home" | "builder";
  thLevel: number;
  region: "global" | "cn";
  category: string;
  tags: string[];
  titleZh: string;
  titleEn: string;
  imageUrl: string | null;
  fallbackImageUrl: string | null;
  copyUrl: string | null;
  cnShortCode: string | null;
  authorName: string;
  sourceName: string;
  sourceLabel: string;
  qualityTier: QualityTier;
  sourceUrl: string | null;
  copyCount: number;
  publishedAt: number;
  primaryVideo: LibraryVideoDto | null;
  altVideo: LibraryVideoDto | null;
  videoMatchType: "exact" | "archetype" | "none";
  searchFallbackUrl: string;
}

export interface LibraryArmyDto {
  id: string;
  thLevel: number;
  region: string;
  style: string;
  scenario: string;
  difficulty: number;
  tags: string[];
  coreUnits: string[];
  titleZh: string;
  titleEn: string;
  summaryZh: string;
  summaryEn: string;
  copyUrl: string;
  parsedArmy: ParsedArmy | null;
  housingSpace: number;
  authorName: string;
  sourceName: string;
  sourceLabel: string;
  qualityTier: QualityTier;
  sourceUrl: string | null;
  upvotes: number;
  copyCount: number;
  publishedAt: number;
  primaryVideo: LibraryVideoDto | null;
  altVideo: LibraryVideoDto | null;
  videoMatchType: "exact" | "archetype" | "none";
  searchFallbackUrl: string;
}

interface RawVideoRow {
  id: string;
  platform: string;
  external_id: string;
  title: string;
  channel_name: string;
  thumbnail_url: string | null;
  duration_sec: number | null;
  lang: string;
  th_level: number | null;
  kind: string;
  archetype_key: string | null;
  published_at: number;
}

interface RawBaseRow {
  id: string;
  village: string;
  th_level: number;
  region: string;
  category: string;
  tags_json: string;
  title_zh: string;
  title_en: string;
  image_r2_key: string | null;
  image_source_url: string | null;
  copy_url: string | null;
  cn_short_code: string | null;
  author_name: string;
  source_name: string;
  source_url: string | null;
  video_id: string | null;
  video_start_sec: number;
  copy_count: number;
  published_at: number;
}

interface RawArmyRow {
  id: string;
  th_level: number;
  region: string;
  style: string;
  scenario: string;
  difficulty: number;
  tags_json: string;
  core_units_json: string;
  title_zh: string;
  title_en: string;
  summary_zh: string;
  summary_en: string;
  copy_url: string;
  parsed_army_json: string;
  housing_space: number;
  author_name: string;
  source_name: string;
  source_url: string | null;
  video_id: string | null;
  video_start_sec: number;
  upvotes: number;
  copy_count: number;
  published_at: number;
}

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-CCBuddy-Token, X-Sync-Secret",
};

function jsonRes(body: unknown, status = 200, extraHeaders: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
      ...extraHeaders,
    },
  });
}

function safeJsonArray(raw: string): string[] {
  try {
    const parsed = JSON.parse(raw) as unknown;
    return Array.isArray(parsed) ? parsed.map((x) => String(x)) : [];
  } catch {
    return [];
  }
}

function safeParsedArmy(raw: string): ParsedArmy | null {
  try {
    return JSON.parse(raw) as ParsedArmy;
  } catch {
    return null;
  }
}

function toVideoDto(row: RawVideoRow, startSec = 0): LibraryVideoDto {
  const platform: "youtube" | "bilibili" = row.platform === "bilibili" ? "bilibili" : "youtube";
  const sec = Math.max(0, Math.floor(startSec));
  const watchUrl =
    platform === "bilibili"
      ? `https://www.bilibili.com/video/${row.external_id}${sec > 0 ? `?t=${sec}` : ""}`
      : `https://www.youtube.com/watch?v=${row.external_id}${sec > 0 ? `&t=${sec}s` : ""}`;
  const embedUrl =
    platform === "bilibili"
      ? `https://player.bilibili.com/player.html?bvid=${row.external_id}&t=${sec}&high_quality=1&autoplay=1`
      : `https://www.youtube-nocookie.com/embed/${row.external_id}?start=${sec}&autoplay=1&rel=0`;

  return {
    id: row.id,
    platform,
    externalId: row.external_id,
    title: row.title,
    channelName: row.channel_name,
    thumbnailUrl: row.thumbnail_url,
    durationSec: row.duration_sec,
    lang: row.lang === "zh" ? "zh" : "en",
    startSec: sec,
    watchUrl,
    embedUrl,
  };
}

function buildSearchFallbackUrl(
  lang: "zh" | "en",
  kind: "base" | "army",
  thLevel: number,
  archetypeOrCat: string,
): string {
  if (lang === "zh") {
    const kw =
      kind === "base"
        ? `部落冲突 ${thLevel}本 阵型 链接`
        : `部落冲突 ${thLevel}本 ${archetypeOrCat.replace(/_/g, " ")} 配兵`;
    return `https://search.bilibili.com/all?keyword=${encodeURIComponent(kw)}`;
  }
  const kw =
    kind === "base"
      ? `Clash of Clans TH${thLevel} ${archetypeOrCat.replace(/_/g, " ")} base link`
      : `Clash of Clans TH${thLevel} ${archetypeOrCat.replace(/_/g, " ")} attack strategy`;
  return `https://www.youtube.com/results?search_query=${encodeURIComponent(kw)}`;
}

async function loadVideosByIds(
  db: D1Database,
  rawIds: Array<string | null | undefined>,
): Promise<Map<string, RawVideoRow>> {
  const ids = [...new Set(rawIds.map((x) => x?.trim() ?? "").filter(Boolean))];
  const map = new Map<string, RawVideoRow>();
  if (ids.length === 0) return map;

  const placeholders = ids.map(() => "?").join(", ");
  const res = await db
    .prepare(
      `SELECT id, platform, external_id, title, channel_name, thumbnail_url, duration_sec, lang, th_level, kind, archetype_key, published_at
       FROM strategy_videos
       WHERE id IN (${placeholders})`,
    )
    .bind(...ids)
    .all<RawVideoRow>();
  for (const row of res.results ?? []) {
    if (row.id) map.set(row.id, row);
  }
  return map;
}

function buildArmyHaystack(army: {
  titleEn: string;
  titleZh: string;
  coreUnits: string[];
  parsedArmy: ParsedArmy | null;
}): string {
  const tokens: string[] = [army.titleEn, army.titleZh, ...army.coreUnits];
  const p = army.parsedArmy;
  if (p) {
    if (p.archetypeKey) tokens.push(p.archetypeKey.replace(/_/g, " "));
    if (p.style) tokens.push(p.style.replace(/_/g, " "));
    for (const u of p.troops ?? []) tokens.push(u.name);
    for (const u of p.spells ?? []) tokens.push(u.name);
    for (const u of p.sieges ?? []) tokens.push(u.name);
    for (const u of p.ccTroops ?? []) tokens.push(u.name);
    for (const u of p.ccSpells ?? []) tokens.push(u.name);
    for (const h of p.heroes ?? []) {
      tokens.push(h.name);
      if (h.petName) tokens.push(h.petName);
      for (const eq of h.equipmentNames ?? []) tokens.push(eq);
    }
  }
  return tokens.join(" ").toLowerCase();
}

interface ArmyFamilyMatcher {
  key: string;
  videoRegex: RegExp;
  armyRegex: RegExp;
}

const ARMY_VIDEO_FAMILIES: ArmyFamilyMatcher[] = [
  {
    key: "electro_dragon",
    videoRegex: /\b(?:electro\s*dragons?|e-?drags?)\b/i,
    armyRegex: /electro\s*dragon|edrag|雷电飞龙|电龙/i,
  },
  {
    key: "dragon_duke",
    videoRegex: /\bdragon\s*duke\b/i,
    armyRegex: /dragon\s*duke|飞龙公爵/i,
  },
  {
    key: "root_rider",
    videoRegex: /\b(?:root\s*riders?|rr)\b/i,
    armyRegex: /root\s*rider|根蔓/i,
  },
  {
    key: "yeti",
    videoRegex: /\b(?:super\s*)?yetis?\b/i,
    armyRegex: /yeti|大雪怪|雪怪/i,
  },
  {
    key: "lalo",
    videoRegex: /\b(?:la\s*lo|lava\s*loon|lava\s*hound)\b/i,
    armyRegex: /lava\s*hound|ice\s*hound|lalo|lavaloon|熔岩猎犬|寒冰猎犬|狗球/i,
  },
  {
    key: "rocket_balloon",
    videoRegex: /\brocket\s*(?:balloons?|loons?)\b/i,
    armyRegex: /rocket\s*balloon|火箭气球/i,
  },
  {
    key: "thrower",
    videoRegex: /\bthrowers?\b/i,
    armyRegex: /thrower|巨矛投手/i,
  },
  {
    key: "hybrid",
    videoRegex: /\b(?:hybrid|miners?|hog\s*riders?)\b/i,
    armyRegex: /hybrid|miner|hog\s*rider|矿工|野猪/i,
  },
  {
    key: "witch",
    videoRegex: /\b(?:super\s*)?witch(?:es)?\b/i,
    armyRegex: /witch|女巫/i,
  },
  {
    key: "barch",
    videoRegex: /\b(?:super\s*)?(?:barch|barbarians?)\b/i,
    armyRegex: /barch|barbarian|野蛮人/i,
  },
  {
    key: "valkyrie",
    videoRegex: /\bvalk(?:yrie)?s?\b/i,
    armyRegex: /valkyrie|瓦基丽/i,
  },
  {
    key: "bowler",
    videoRegex: /\b(?:super\s*)?bowlers?\b/i,
    armyRegex: /bowler|巨石投手|蓝胖/i,
  },
  {
    key: "furnace",
    videoRegex: /\bfurnace\b/i,
    armyRegex: /furnace|熔炉/i,
  },
  {
    key: "fireball",
    videoRegex: /\bfireball\b/i,
    armyRegex: /fireball|火球/i,
  },
  {
    key: "goblin",
    videoRegex: /\b(?:sneaky\s*)?goblins?\b/i,
    armyRegex: /goblin|哥布林/i,
  },
  {
    key: "pekka",
    videoRegex: /\bp\.?e\.?k\.?k\.?a\.?\b/i,
    armyRegex: /p\.?e\.?k\.?k\.?a|pekka|皮卡/i,
  },
  {
    key: "queen_charge",
    videoRegex: /\b(?:queen\s*(?:charge|walk)|qc)\b/i,
    armyRegex: /queen\s*charge|healer|天女|天使/i,
  },
  {
    key: "warden_charge",
    videoRegex: /\bwarden\s*(?:charge|walk)\b/i,
    armyRegex: /warden\s*charge|warden\s*walk|healer|天咏|天使/i,
  },
];

function extractVideoFamilies(videoTitle: string): string[] {
  const matched: string[] = [];
  for (const matcher of ARMY_VIDEO_FAMILIES) {
    if (matcher.videoRegex.test(videoTitle)) {
      matched.push(matcher.key);
    }
  }
  // Check generic dragon/hydra on a scrubbed title so "Electro Dragon", "Dragon Duke", and "Baby Dragon" don't false-trigger.
  const scrubbedDragonTitle = videoTitle
    .replace(/\belectro\s*dragons?\b/gi, " ")
    .replace(/\bdragon\s*dukes?\b/gi, " ")
    .replace(/\bbaby\s*dragons?\b/gi, " ");
  if (/\b(?:hydra|super\s*dragons?|dragon\s*riders?|dragons?|drags?)\b/i.test(scrubbedDragonTitle)) {
    matched.push("dragon");
  }
  return matched;
}

function armyHasFamily(armyHaystack: string, familyKey: string): boolean {
  if (familyKey === "dragon") {
    return /\b(?:dragon|super\s*dragon|dragon\s*rider|hydra)\b|飞龙|水龙|龙骑士/i.test(armyHaystack);
  }
  const matcher = ARMY_VIDEO_FAMILIES.find((m) => m.key === familyKey);
  return matcher ? matcher.armyRegex.test(armyHaystack) : false;
}

export function extractExplicitTownHalls(text: string): number[] {
  const src = (text ?? "").trim();
  if (!src) return [];
  const pattern = /(?:\b(?:th|town\s*hall)\s*(\d{1,2})\b|(\d{1,2})\s*本|تاون(?:\s*هال)?\s*(\d{1,2}))/gi;
  const out: number[] = [];
  for (const m of src.matchAll(pattern)) {
    const raw = m[1] ?? m[2] ?? m[3];
    const n = Number(raw);
    if (Number.isFinite(n) && n >= 4 && n <= 30 && !out.includes(n)) {
      out.push(n);
    }
  }
  return out;
}

export function isBaseVideoAligned(thLevel: number, videoTitle: string): boolean {
  const title = (videoTitle ?? "").trim();
  if (!title) return false;
  const thMatches = extractExplicitTownHalls(title);
  return thMatches.length === 0 || thMatches.includes(thLevel);
}

export function isArmyVideoAligned(
  army: {
    thLevel: number;
    titleEn: string;
    titleZh: string;
    coreUnits: string[];
    parsedArmy: ParsedArmy | null;
    sourceName: string;
  },
  video: {
    title: string;
    startSec: number;
    thLevel?: number | null;
  },
): boolean {
  const videoTitle = (video.title ?? "").trim();
  if (!videoTitle) return false;

  // Rule 1: Town Hall mismatch (only when video title explicitly names TH level(s))
  const thMatches = extractExplicitTownHalls(videoTitle);
  if (thMatches.length > 0 && !thMatches.includes(army.thLevel)) {
    return false;
  }

  const armyHaystack = buildArmyHaystack(army);
  const videoFamilies = extractVideoFamilies(videoTitle);
  const matchingFamilies = videoFamilies.filter((fk) => armyHasFamily(armyHaystack, fk));

  // Rule 2: Multi-army compilation video at startSec=0 must explicitly name a matching army family
  const isCompilationTitle =
    /\b(?:top\s*\d+|best\s*\d+|\d+\s+(?:best\s+)?(?:th\s*\d+\s+)?(?:armies|attack\s+strateg(?:y|ies)|strategies)|these\s+\d+|you\s+only\s+need\s+these\s+\d+)\b/i.test(
      videoTitle,
    );
  if (video.startSec <= 0 && isCompilationTitle && matchingFamilies.length === 0) {
    return false;
  }

  // Rule 3: When video title specifies troop/strategy families, at least one must exist in the army
  if (videoFamilies.length > 0 && matchingFamilies.length === 0) {
    return false;
  }

  // Rule 4: Blueprint roundup generic titles (e.g. "Copy TH18 Army Link") shouldn't carry unrelated video without matching family
  if (
    army.sourceName === "blueprint" &&
    videoFamilies.length === 0 &&
    /\b(?:copy\b.*army\s*link|triple\s+any\s+base|top\s+\d+)\b/i.test(army.titleEn)
  ) {
    return false;
  }

  return true;
}

function resolveVideosForItem(
  byId: Map<string, RawVideoRow>,
  exactVideoId: string | null,
  exactStartSec: number,
): {
  primaryVideo: LibraryVideoDto | null;
  altVideo: LibraryVideoDto | null;
  videoMatchType: "exact" | "none";
} {
  const exactRow = exactVideoId ? byId.get(exactVideoId) ?? null : null;
  if (exactRow) {
    return {
      primaryVideo: toVideoDto(exactRow, exactStartSec),
      altVideo: null,
      videoMatchType: "exact",
    };
  }
  return { primaryVideo: null, altVideo: null, videoMatchType: "none" };
}

function resolveBaseImageUrl(origin: string, row: RawBaseRow): string | null {
  if (row.image_r2_key) {
    return `${origin}/v1/library/media/${row.image_r2_key}`;
  }
  return row.image_source_url || null;
}

function mapBaseRow(
  row: RawBaseRow,
  origin: string,
  byId: Map<string, RawVideoRow>,
  preferredLang: "zh" | "en",
): LibraryBaseDto {
  const resolved = resolveVideosForItem(
    byId,
    row.video_id,
    row.video_start_sec,
  );
  const videoAligned =
    resolved.primaryVideo !== null &&
    isBaseVideoAligned(row.th_level, resolved.primaryVideo.title);
  const primaryVideo = videoAligned ? resolved.primaryVideo : null;
  const altVideo = videoAligned ? resolved.altVideo : null;
  const videoMatchType: "exact" | "none" = primaryVideo ? resolved.videoMatchType : "none";
  const imageUrl = resolveBaseImageUrl(origin, row);
  const fallbackImageUrl =
    row.image_r2_key && row.image_source_url && row.image_source_url !== imageUrl
      ? row.image_source_url
      : null;
  const village: "home" | "builder" = row.village === "builder" ? "builder" : "home";
  const region: "global" | "cn" = row.region === "cn" ? "cn" : "global";
  const rawTags = safeJsonArray(row.tags_json);
  const hasExactVideo = Boolean(primaryVideo);
  const qualityTier = computeQualityTier("base", row.source_name, hasExactVideo, 0, row.copy_count);
  const sourceLabel = formatSourceLabelZh(row.source_name, region);
  const tags = enrichBaseTagsZh({
    category: row.category,
    titleEn: row.title_en,
    titleZh: row.title_zh,
    rawTags,
    village,
    thLevel: row.th_level,
    sourceName: row.source_name,
    hasExactVideo,
  });
  return {
    id: row.id,
    village,
    thLevel: row.th_level,
    region,
    category: row.category,
    tags,
    titleZh: row.title_zh,
    titleEn: row.title_en,
    imageUrl,
    fallbackImageUrl,
    copyUrl: row.copy_url,
    cnShortCode: row.cn_short_code,
    authorName: row.author_name,
    sourceName: row.source_name,
    sourceLabel,
    qualityTier,
    sourceUrl: row.source_url,
    copyCount: row.copy_count,
    publishedAt: row.published_at,
    primaryVideo,
    altVideo,
    videoMatchType,
    searchFallbackUrl: buildSearchFallbackUrl(preferredLang, "base", row.th_level, row.category),
  };
}

function mapArmyRow(
  row: RawArmyRow,
  byId: Map<string, RawVideoRow>,
  preferredLang: "zh" | "en",
): LibraryArmyDto {
  const parsedArmy = safeParsedArmy(row.parsed_army_json);
  const archetypeKey = parsedArmy?.archetypeKey ?? row.style;
  const rawTags = safeJsonArray(row.tags_json);
  const coreUnits = safeJsonArray(row.core_units_json);
  const resolved = resolveVideosForItem(byId, row.video_id, row.video_start_sec);
  const videoAligned =
    resolved.primaryVideo !== null &&
    isArmyVideoAligned(
      {
        thLevel: row.th_level,
        titleEn: row.title_en,
        titleZh: row.title_zh,
        coreUnits,
        parsedArmy,
        sourceName: row.source_name,
      },
      {
        title: resolved.primaryVideo.title,
        startSec: resolved.primaryVideo.startSec,
      },
    );
  const primaryVideo = videoAligned ? resolved.primaryVideo : null;
  const altVideo = videoAligned ? resolved.altVideo : null;
  const videoMatchType: "exact" | "none" = primaryVideo ? resolved.videoMatchType : "none";
  const hasExactVideo = Boolean(primaryVideo);
  const qualityTier = computeQualityTier("army", row.source_name, hasExactVideo, row.upvotes, row.copy_count);
  const sourceLabel = formatSourceLabelZh(row.source_name, row.region);
  const tags = enrichArmyTagsZh({
    parsed: parsedArmy,
    titleEn: row.title_en,
    rawTags,
    thLevel: row.th_level,
    style: row.style,
    scenario: row.scenario,
    difficulty: row.difficulty,
    sourceName: row.source_name,
    hasExactVideo,
  });
  const summaryZh = row.summary_zh.trim() || buildArmySummaryZh(parsedArmy, row.th_level);
  return {
    id: row.id,
    thLevel: row.th_level,
    region: row.region,
    style: row.style,
    scenario: row.scenario,
    difficulty: row.difficulty,
    tags,
    coreUnits,
    titleZh: row.title_zh,
    titleEn: row.title_en,
    summaryZh,
    summaryEn: row.summary_en,
    copyUrl: row.copy_url,
    parsedArmy,
    housingSpace: row.housing_space,
    authorName: row.author_name,
    sourceName: row.source_name,
    sourceLabel,
    qualityTier,
    sourceUrl: row.source_url,
    upvotes: row.upvotes,
    copyCount: row.copy_count,
    publishedAt: row.published_at,
    primaryVideo,
    altVideo,
    videoMatchType,
    searchFallbackUrl: buildSearchFallbackUrl(preferredLang, "army", row.th_level, archetypeKey),
  };
}

function missingLibraryDbResponse(): Response {
  return jsonRes(
    { error: "LIBRARY_NOT_CONFIGURED", message: "D1 LIBRARY_DB binding is not configured." },
    503,
  );
}

export async function handleLibraryMeta(env: WorkerEnv): Promise<Response> {
  const db = env.LIBRARY_DB;
  if (!db) return missingLibraryDbResponse();

  const [baseStats, armyCount, videoCount, thRows, syncRows] = await Promise.all([
    db
      .prepare(
        `SELECT region, village, COUNT(*) AS cnt
         FROM base_layouts WHERE status = 'active' AND ${REAL_BASE_IMAGE_SQL}
         GROUP BY region, village`,
      )
      .all<{ region: string; village: string; cnt: number }>(),
    db
      .prepare(`SELECT COUNT(*) AS cnt FROM army_comps WHERE status = 'active'`)
      .first<{ cnt: number }>(),
    db
      .prepare(
        `SELECT COUNT(*) AS cnt FROM strategy_videos v
         WHERE EXISTS (SELECT 1 FROM base_layouts b WHERE b.status = 'active' AND b.video_id = v.id)
            OR EXISTS (SELECT 1 FROM army_comps a WHERE a.status = 'active' AND a.video_id = v.id)`,
      )
      .first<{ cnt: number }>(),
    db
      .prepare(
        `SELECT DISTINCT th_level FROM base_layouts WHERE status = 'active' AND village = 'home' AND ${REAL_BASE_IMAGE_SQL}
         UNION
         SELECT DISTINCT th_level FROM army_comps WHERE status = 'active'
         ORDER BY th_level DESC`,
      )
      .all<{ th_level: number }>(),
    db
      .prepare(`SELECT source_name, last_run_at, last_status, items_upserted FROM sync_runs ORDER BY last_run_at DESC`)
      .all<{ source_name: string; last_run_at: number; last_status: string; items_upserted: number }>(),
  ]);

  let totalBases = 0;
  let globalBases = 0;
  let cnBases = 0;
  let builderBases = 0;
  for (const row of baseStats.results ?? []) {
    const cnt = Number(row.cnt ?? 0);
    totalBases += cnt;
    if (row.village === "builder") builderBases += cnt;
    if (row.region === "cn") cnBases += cnt;
    else globalBases += cnt;
  }

  return jsonRes(
    {
      totalBases,
      globalBases,
      cnBases,
      builderBases,
      totalArmies: Number(armyCount?.cnt ?? 0),
      totalVideos: Number(videoCount?.cnt ?? 0),
      availableTownHalls: (thRows.results ?? []).map((r) => Number(r.th_level)).filter((n) => n > 0),
      sources: syncRows.results ?? [],
    },
    200,
    { "Cache-Control": "public, max-age=300" },
  );
}

export async function handleListBases(url: URL, env: WorkerEnv): Promise<Response> {
  const db = env.LIBRARY_DB;
  if (!db) return missingLibraryDbResponse();

  const th = Number(url.searchParams.get("th") ?? "0");
  const village = url.searchParams.get("village")?.trim() || "";
  const region = url.searchParams.get("region")?.trim() || "";
  const category = url.searchParams.get("category")?.trim() || "";
  const tag = url.searchParams.get("tag")?.trim() || "";
  const tier = url.searchParams.get("tier")?.trim() || "";
  const q = url.searchParams.get("q")?.trim() || "";
  const hasVideo = url.searchParams.get("hasVideo") === "1";
  const rawSort = url.searchParams.get("sort")?.trim() || "";
  const sort = rawSort === "hot" || rawSort === "newest" ? rawSort : "recommended";
  const lang: "zh" | "en" = url.searchParams.get("lang") === "en" ? "en" : "zh";
  const limit = Math.min(40, Math.max(1, Number(url.searchParams.get("limit") ?? "20") || 20));
  const offset = Math.max(0, Number(url.searchParams.get("offset") ?? "0") || 0);

  const clauses = ["status = 'active'", REAL_BASE_IMAGE_SQL];
  const params: Array<string | number> = [];

  if (th > 0) {
    clauses.push("th_level = ?");
    params.push(th);
  }
  if (village === "home" || village === "builder") {
    clauses.push("village = ?");
    params.push(village);
  }
  if (region === "global" || region === "cn") {
    clauses.push("region = ?");
    params.push(region);
  }
  if (category && category !== "all") {
    clauses.push("category = ?");
    params.push(category);
  }
  if (tag && tag !== "all") {
    clauses.push("tags_json LIKE ?");
    params.push(`%${tag}%`);
  }
  if (tier === "pro") {
    clauses.push("source_name IN ('blueprint', 'cocbasedrop')");
  }
  if (q) {
    clauses.push("(title_zh LIKE ? OR title_en LIKE ? OR tags_json LIKE ? OR author_name LIKE ?)");
    const like = `%${q}%`;
    params.push(like, like, like, like);
  }
  if (hasVideo) {
    clauses.push("video_id IS NOT NULL AND video_id != ''");
  }

  const whereSql = clauses.join(" AND ");
  const hasRealBaseMapExpr =
    "(CASE WHEN source_name != 'youtube' AND ((image_r2_key IS NOT NULL AND image_r2_key != '') OR (image_source_url IS NOT NULL AND image_source_url != '')) THEN 1 ELSE 0 END)";
  const recommendedScoreExpr =
    "(CASE WHEN source_name IN ('cocbasedrop', 'blueprint') THEN 24 WHEN source_name IN ('clashly', 'aicoc') THEN 16 ELSE 8 END + CASE WHEN video_id IS NOT NULL AND video_id != '' THEN 24 ELSE 0 END + MIN(60, copy_count * 4) + CAST(MAX(0, published_at - 1767225600) / 7200 AS INTEGER))";
  const hotScoreExpr =
    "(copy_count * 10 + CASE WHEN video_id IS NOT NULL AND video_id != '' THEN 15 ELSE 0 END + CAST(MAX(0, published_at - 1767225600) / 86400 AS INTEGER))";
  const orderSql =
    sort === "recommended"
      ? `${hasRealBaseMapExpr} DESC, ${recommendedScoreExpr} DESC, published_at DESC, copy_count DESC`
      : sort === "hot"
        ? `${hasRealBaseMapExpr} DESC, ${hotScoreExpr} DESC, published_at DESC`
        : `${hasRealBaseMapExpr} DESC, published_at DESC, copy_count DESC`;

  const fetchLimit = hasVideo ? Math.min(120, limit * 4) : limit;
  const countRow = await db
    .prepare(`SELECT COUNT(*) AS cnt FROM base_layouts WHERE ${whereSql}`)
    .bind(...params)
    .first<{ cnt: number }>();

  const rowsRes = await db
    .prepare(
      `SELECT id, village, th_level, region, category, tags_json, title_zh, title_en, image_r2_key, image_source_url, copy_url, cn_short_code, author_name, source_name, source_url, video_id, video_start_sec, copy_count, published_at
       FROM base_layouts
       WHERE ${whereSql}
       ORDER BY ${orderSql}
       LIMIT ? OFFSET ?`,
    )
    .bind(...params, fetchLimit, offset)
    .all<RawBaseRow>();

  const rows = rowsRes.results ?? [];
  const byId = await loadVideosByIds(db, rows.map((r) => r.video_id));
  const total = Number(countRow?.cnt ?? rows.length);

  if (hasVideo) {
    const kept: LibraryBaseDto[] = [];
    let consumed = 0;
    for (let i = 0; i < rows.length; i += 1) {
      consumed = i + 1;
      const mapped = mapBaseRow(rows[i]!, url.origin, byId, lang);
      if (mapped.primaryVideo !== null) {
        kept.push(mapped);
        if (kept.length >= limit) break;
      }
    }
    const nextOffset = offset + consumed;
    const moreRowsExist = nextOffset < total && rows.length > consumed ? true : rows.length >= fetchLimit && nextOffset < total;
    return jsonRes(
      {
        items: kept,
        total,
        hasMore: moreRowsExist,
        nextOffset,
      },
      200,
      { "Cache-Control": "public, max-age=300" },
    );
  }

  const items = rows.map((row) => mapBaseRow(row, url.origin, byId, lang));

  return jsonRes(
    {
      items,
      total,
      hasMore: offset + items.length < total,
      nextOffset: offset + items.length,
    },
    200,
    { "Cache-Control": "public, max-age=300" },
  );
}

export async function handleListArmies(url: URL, env: WorkerEnv): Promise<Response> {
  const db = env.LIBRARY_DB;
  if (!db) return missingLibraryDbResponse();

  const th = Number(url.searchParams.get("th") ?? "0");
  const style = url.searchParams.get("style")?.trim() || "";
  const scenario = url.searchParams.get("scenario")?.trim() || "";
  const difficulty = Number(url.searchParams.get("difficulty") ?? "0");
  const unit = url.searchParams.get("unit")?.trim() || "";
  const tag = url.searchParams.get("tag")?.trim() || "";
  const tier = url.searchParams.get("tier")?.trim() || "";
  const q = url.searchParams.get("q")?.trim() || "";
  const hasVideo = url.searchParams.get("hasVideo") === "1";
  const rawSort = url.searchParams.get("sort")?.trim() || "";
  const sort = rawSort === "hot" || rawSort === "newest" ? rawSort : "recommended";
  const lang: "zh" | "en" = url.searchParams.get("lang") === "en" ? "en" : "zh";
  const limit = Math.min(40, Math.max(1, Number(url.searchParams.get("limit") ?? "20") || 20));
  const offset = Math.max(0, Number(url.searchParams.get("offset") ?? "0") || 0);

  const clauses = ["status = 'active'"];
  const params: Array<string | number> = [];

  if (th > 0) {
    clauses.push("th_level = ?");
    params.push(th);
  }
  if (style && style !== "all") {
    clauses.push("style = ?");
    params.push(style);
  }
  if (scenario && scenario !== "all") {
    clauses.push("scenario = ?");
    params.push(scenario);
  }
  if (difficulty >= 1 && difficulty <= 3) {
    clauses.push("difficulty = ?");
    params.push(difficulty);
  }
  if (unit && unit !== "all") {
    clauses.push("parsed_army_json LIKE ?");
    params.push(`%${unit}%`);
  }
  if (tag && tag !== "all") {
    clauses.push("tags_json LIKE ?");
    params.push(`%${tag}%`);
  }
  if (tier === "pro") {
    clauses.push("source_name IN ('blueprint', 'youtube')");
  }
  if (q) {
    clauses.push("(title_zh LIKE ? OR title_en LIKE ? OR core_units_json LIKE ? OR tags_json LIKE ? OR author_name LIKE ?)");
    const like = `%${q}%`;
    params.push(like, like, like, like, like);
  }
  if (hasVideo) {
    clauses.push("video_id IS NOT NULL AND video_id != ''");
  }

  const whereSql = clauses.join(" AND ");
  const orderSql =
    sort === "recommended"
      ? `(CASE WHEN source_name IN ('blueprint', 'youtube') THEN 36 ELSE 0 END + CASE WHEN video_id IS NOT NULL AND video_id != '' THEN 24 ELSE 0 END + MIN(80, upvotes * 2 + copy_count * 3) + CAST(MAX(0, published_at - 1767225600) / 7200 AS INTEGER)) DESC, published_at DESC`
      : sort === "newest"
        ? `published_at DESC, upvotes DESC`
        : `(upvotes + copy_count * 2 + CASE WHEN video_id IS NOT NULL AND video_id != '' THEN 40 ELSE 0 END + CAST(MAX(0, published_at - 1767225600) / 86400 AS INTEGER)) DESC, published_at DESC`;

  const fetchLimit = hasVideo ? Math.min(120, limit * 4) : limit;
  const countRow = await db
    .prepare(`SELECT COUNT(*) AS cnt FROM army_comps WHERE ${whereSql}`)
    .bind(...params)
    .first<{ cnt: number }>();

  const rowsRes = await db
    .prepare(
      `SELECT id, th_level, region, style, scenario, difficulty, tags_json, core_units_json, title_zh, title_en, summary_zh, summary_en, copy_url, parsed_army_json, housing_space, author_name, source_name, source_url, video_id, video_start_sec, upvotes, copy_count, published_at
       FROM army_comps
       WHERE ${whereSql}
       ORDER BY ${orderSql}
       LIMIT ? OFFSET ?`,
    )
    .bind(...params, fetchLimit, offset)
    .all<RawArmyRow>();

  const rows = rowsRes.results ?? [];
  const byId = await loadVideosByIds(db, rows.map((r) => r.video_id));
  const rawTotal = Number(countRow?.cnt ?? rows.length);

  if (hasVideo) {
    const kept: LibraryArmyDto[] = [];
    let consumed = 0;
    for (let i = 0; i < rows.length; i += 1) {
      consumed = i + 1;
      const mapped = mapArmyRow(rows[i]!, byId, lang);
      if (mapped.primaryVideo !== null) {
        kept.push(mapped);
        if (kept.length >= limit) break;
      }
    }
    const nextOffset = offset + consumed;
    const moreRowsExist = nextOffset < rawTotal && rows.length > consumed ? true : rows.length >= fetchLimit && nextOffset < rawTotal;
    return jsonRes(
      {
        items: kept,
        total: rawTotal,
        hasMore: moreRowsExist,
        nextOffset,
      },
      200,
      { "Cache-Control": "public, max-age=300" },
    );
  }

  const items = rows.map((row) => mapArmyRow(row, byId, lang));
  return jsonRes(
    {
      items,
      total: rawTotal,
      hasMore: offset + items.length < rawTotal,
      nextOffset: offset + items.length,
    },
    200,
    { "Cache-Control": "public, max-age=300" },
  );
}

export async function handleLibraryDetail(
  type: string,
  id: string,
  url: URL,
  env: WorkerEnv,
): Promise<Response> {
  const db = env.LIBRARY_DB;
  if (!db) return missingLibraryDbResponse();
  const lang: "zh" | "en" = url.searchParams.get("lang") === "en" ? "en" : "zh";

  if (type === "base") {
    const row = await db
      .prepare(
        `SELECT id, village, th_level, region, category, tags_json, title_zh, title_en, image_r2_key, image_source_url, copy_url, cn_short_code, author_name, source_name, source_url, video_id, video_start_sec, copy_count, published_at
         FROM base_layouts WHERE id = ?`,
      )
      .bind(id)
      .first<RawBaseRow>();
    if (!row) return jsonRes({ error: "NOT_FOUND", message: "Base layout not found." }, 404);
    const byId = await loadVideosByIds(db, [row.video_id]);
    const base = mapBaseRow(row, url.origin, byId, lang);
    return jsonRes({ type: "base", base, relatedVideos: [] }, 200, { "Cache-Control": "public, max-age=300" });
  }

  if (type === "army") {
    const row = await db
      .prepare(
        `SELECT id, th_level, region, style, scenario, difficulty, tags_json, core_units_json, title_zh, title_en, summary_zh, summary_en, copy_url, parsed_army_json, housing_space, author_name, source_name, source_url, video_id, video_start_sec, upvotes, copy_count, published_at
         FROM army_comps WHERE id = ?`,
      )
      .bind(id)
      .first<RawArmyRow>();
    if (!row) return jsonRes({ error: "NOT_FOUND", message: "Army composition not found." }, 404);
    const byId = await loadVideosByIds(db, [row.video_id]);
    const army = mapArmyRow(row, byId, lang);
    return jsonRes({ type: "army", army, relatedVideos: [] }, 200, { "Cache-Control": "public, max-age=300" });
  }

  return jsonRes({ error: "INVALID_TYPE", message: "Type must be 'base' or 'army'." }, 400);
}

export async function handleLibraryMedia(
  rawKey: string,
  request: Request,
  env: WorkerEnv,
  ctx: ExecutionContext,
): Promise<Response> {
  const bucket = env.LIBRARY_MEDIA;
  if (!bucket) {
    return jsonRes({ error: "MEDIA_NOT_CONFIGURED", message: "R2 LIBRARY_MEDIA binding is not configured." }, 503);
  }
  const key = decodeURIComponent(rawKey).replace(/^\/+/, "");
  if (!/^[a-zA-Z0-9/_-]+\.(webp|png|jpg|jpeg)$/i.test(key) || key.includes("..")) {
    return jsonRes({ error: "INVALID_MEDIA_KEY", message: "Invalid media key." }, 400);
  }

  const cache = typeof caches !== "undefined" ? (caches as CacheStorage & { default?: Cache }).default ?? null : null;
  const cacheKey = new Request(request.url, { method: "GET" });
  if (cache) {
    const cached = await cache.match(cacheKey);
    if (cached) return cached;
  }

  const obj = await bucket.get(key);
  if (!obj) {
    return jsonRes({ error: "MEDIA_NOT_FOUND", message: "Media object not found." }, 404);
  }

  const ext = key.split(".").pop()?.toLowerCase() ?? "webp";
  const fallbackCt = ext === "png" ? "image/png" : ext === "jpg" || ext === "jpeg" ? "image/jpeg" : "image/webp";
  const headers = new Headers({
    "Content-Type": obj.httpMetadata?.contentType || fallbackCt,
    "Cache-Control": "public, max-age=604800, immutable",
    ...CORS_HEADERS,
  });
  const bytes = await obj.arrayBuffer();
  const res = new Response(bytes, { status: 200, headers });

  if (cache) {
    ctx.waitUntil(cache.put(cacheKey, res.clone()).catch(() => {}));
  }
  return res;
}

export async function handleLibraryEvent(request: Request, env: WorkerEnv): Promise<Response> {
  const db = env.LIBRARY_DB;
  if (!db) return missingLibraryDbResponse();

  let payload: { type?: string; id?: string; action?: string };
  try {
    payload = (await request.json()) as { type?: string; id?: string; action?: string };
  } catch {
    return jsonRes({ error: "INVALID_JSON", message: "Invalid JSON body." }, 400);
  }

  const type = payload.type;
  const id = payload.id?.trim();
  const action = payload.action;
  if ((type !== "base" && type !== "army") || !id || (action !== "copy" && action !== "report_broken")) {
    return jsonRes({ error: "INVALID_PAYLOAD", message: "Expected { type: 'base'|'army', id, action: 'copy'|'report_broken' }." }, 400);
  }

  const table = type === "base" ? "base_layouts" : "army_comps";
  if (action === "copy") {
    await db
      .prepare(`UPDATE ${table} SET copy_count = copy_count + 1 WHERE id = ?`)
      .bind(id)
      .run();
  } else {
    await db
      .prepare(
        `UPDATE ${table}
         SET report_broken_count = report_broken_count + 1,
             status = CASE WHEN report_broken_count + 1 >= 3 THEN 'suspected_broken' ELSE status END
         WHERE id = ?`,
      )
      .bind(id)
      .run();
  }

  return jsonRes({ ok: true });
}

export async function handleAdminSync(
  request: Request,
  url: URL,
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  timingSafeCompare: (a: string, b: string) => Promise<boolean>,
): Promise<Response> {
  const expected = env.SYNC_ADMIN_TOKEN?.trim();
  if (!expected) {
    return jsonRes({ error: "SYNC_TOKEN_NOT_CONFIGURED", message: "SYNC_ADMIN_TOKEN secret is not configured." }, 503);
  }
  const provided = request.headers.get("X-Sync-Secret")?.trim() || "";
  if (!provided || !(await timingSafeCompare(provided, expected))) {
    return jsonRes({ error: "UNAUTHORIZED", message: "Invalid sync secret." }, 401);
  }

  const rawSource = url.searchParams.get("source")?.trim() || "all";
  const allowedSources = new Set([
    "all",
    "aicoc",
    "cocbases",
    "cocbasedrop",
    "blueprint",
    "blueprint_bases",
    "clasharmies",
    "youtube",
    "bilibili",
    "clashly",
    "basemelon",
    "clashcodes",
    "enrich",
  ]);
  if (!allowedSources.has(rawSource)) {
    return jsonRes({ error: "INVALID_SOURCE", message: "Unknown sync source." }, 400);
  }

  const rawRegion = url.searchParams.get("region")?.trim();
  const regionFilter = rawRegion === "cn" || rawRegion === "global" ? rawRegion : undefined;
  const rawVillage = url.searchParams.get("village")?.trim();
  const villageFilter = rawVillage === "home" || rawVillage === "builder" ? rawVillage : undefined;
  const limitParam = Number(url.searchParams.get("limit") ?? "0");
  const pageParam = Number(url.searchParams.get("page") ?? "0");
  const thParam = Number(url.searchParams.get("th") ?? "0");
  const maxLimit = rawSource === "enrich" ? 300 : 100;

  let prefetchedHtml: string[] | undefined;
  const contentType = request.headers.get("content-type")?.toLowerCase() ?? "";
  if (contentType.includes("application/json")) {
    try {
      const body = (await request.json()) as { prefetchedHtml?: unknown } | null;
      if (Array.isArray(body?.prefetchedHtml)) {
        const cleaned = body.prefetchedHtml
          .filter((item): item is string => typeof item === "string" && item.trim().length > 0)
          .slice(0, 8);
        if (cleaned.length > 0) {
          prefetchedHtml = cleaned;
        }
      }
    } catch {
      // Ignore empty or invalid JSON body.
    }
  }

  const opts: SyncOptions = {
    mode: "manual",
    source: rawSource as SyncOptions["source"],
    ...(regionFilter ? { region: regionFilter } : {}),
    ...(villageFilter ? { village: villageFilter } : {}),
    ...(limitParam > 0 ? { limit: Math.min(maxLimit, limitParam) } : {}),
    ...(pageParam > 0 ? { page: pageParam } : {}),
    ...(thParam > 0 ? { th: thParam } : {}),
    ...(prefetchedHtml ? { prefetchedHtml } : {}),
  };

  const summary = await runLibrarySync(env, fetchImpl, opts);
  return jsonRes(summary);
}
