import {
  buildArmySummaryZh,
  buildCopyArmyUrl,
  enrichArmyTagsZh,
  enrichBaseTagsZh,
  parseBaseLinkOrCode,
  parseCopyArmyUrl,
  translateTitleAndTagsZh,
  unescapeHtmlEntities,
} from "./army-link.ts";
import { extractExplicitTownHalls, isArmyVideoAligned, isBaseVideoAligned } from "./library.ts";
import type { WorkerEnv } from "./types.ts";

export const FRESHNESS_MIN_EPOCH_SEC = 1767225600; // 2026-01-01T00:00:00Z

export interface SyncOptions {
  mode?: "cron" | "manual";
  source?:
    | "all"
    | "aicoc"
    | "cocbases"
    | "cocbasedrop"
    | "blueprint"
    | "blueprint_bases"
    | "clasharmies"
    | "youtube"
    | "bilibili"
    | "clashly"
    | "basemelon"
    | "clashcodes"
    | "enrich";
  region?: "cn" | "global";
  village?: "home" | "builder";
  limit?: number;
  page?: number;
  th?: number;
  prefetchedHtml?: string[];
}

interface MirrorBudget {
  remaining: number;
}

export interface SourceSyncReport {
  source: string;
  ok: boolean;
  upserted: number;
  error?: string;
}

export interface LibrarySyncSummary {
  ranAt: number;
  reports: SourceSyncReport[];
}

const YOUTUBE_CHANNELS = [
  { id: "UCQJJGSWnPUCb8uKV_MoJeOA", name: "Blueprint CoC", lang: "en" },
  { id: "UCRLwJPXYefbfbKLyWSPKLWQ", name: "Coc War League Xo", lang: "en" },
  { id: "UCFn8X8ddUJxFbzdywMmK6IQ", name: "Sir Moose Gaming", lang: "en" },
  { id: "UC85aYbNSFjsJdxfpxgQr8tA", name: "Judo Sloth Gaming", lang: "en" },
  { id: "UCXqIe8YrT3zw8f3W73Q7qhg", name: "CorruptYT", lang: "en" },
  { id: "UCHZaisOyzF3duSKuBPT8CjQ", name: "Clash Champs", lang: "en" },
  { id: "UCj36AB2gZB0T-3flRor6elw", name: "Aky16 Gaming", lang: "en" },
  { id: "UCyOXgawf4VgNVOg6eZ8xTuw", name: "iTzu Gaming", lang: "en" },
  { id: "UC0SI2TVDPnYxFKjROETF5OQ", name: "ClashWithBs", lang: "en" },
  { id: "UCOigsbKiByxFZMpzQ-BdYqQ", name: "HookedToClash", lang: "en" },
  { id: "UCHKfptaMaHcCk74IuOCX1-w", name: "Trample Damage", lang: "en" },
  { id: "UCJBboGVe7LDwNuQ02L4zmbQ", name: "Clash Bashing", lang: "en" },
  { id: "UCNL6sUET_O5MYNqESOIIBpw", name: "CarbonFin Gaming", lang: "en" },
];

function nowEpochSec(): number {
  return Math.floor(Date.now() / 1000);
}

function stableId(prefix: string, seed: string): string {
  // Deterministic FNV-1a 64-bit hex hash so upserts keep stable IDs without needing crypto await everywhere.
  let h1 = 0x811c9dc5;
  let h2 = 0x9e3779b9;
  for (let i = 0; i < seed.length; i += 1) {
    const c = seed.charCodeAt(i);
    h1 ^= c;
    h1 = Math.imul(h1, 0x01000193);
    h2 ^= c + i;
    h2 = Math.imul(h2, 0x85ebca6b);
  }
  const hex = `${(h1 >>> 0).toString(16).padStart(8, "0")}${(h2 >>> 0).toString(16).padStart(8, "0")}`;
  return `${prefix}_${hex}`;
}

function parseIsoEpochSec(raw: unknown): number {
  if (Array.isArray(raw) && raw[0] === "Date" && typeof raw[1] === "string") {
    const ms = Date.parse(raw[1]);
    return Number.isFinite(ms) ? Math.floor(ms / 1000) : nowEpochSec();
  }
  if (typeof raw === "string") {
    const ms = Date.parse(raw);
    return Number.isFinite(ms) ? Math.floor(ms / 1000) : nowEpochSec();
  }
  if (typeof raw === "number" && Number.isFinite(raw)) {
    return raw > 1e12 ? Math.floor(raw / 1000) : Math.floor(raw);
  }
  return nowEpochSec();
}

function hydrateDevalue(data: unknown[], idx = 0, seen = new Map<number, unknown>()): unknown {
  if (typeof idx !== "number" || idx < 0 || idx >= data.length) return idx;
  if (seen.has(idx)) return seen.get(idx);
  const val = data[idx];
  if (val === null || typeof val !== "object") return val;
  if (Array.isArray(val)) {
    // Preserve SvelteKit devalue special tuple ["Date", "..."]
    if (val.length === 2 && val[0] === "Date" && typeof val[1] === "string") {
      return val;
    }
    const arr: unknown[] = [];
    seen.set(idx, arr);
    for (const item of val) {
      arr.push(hydrateDevalue(data, item as number, seen));
    }
    return arr;
  }
  const obj: Record<string, unknown> = {};
  seen.set(idx, obj);
  for (const [k, v] of Object.entries(val as Record<string, unknown>)) {
    obj[k] = typeof v === "number" ? hydrateDevalue(data, v, seen) : v;
  }
  return obj;
}

async function mirrorImageToR2(
  env: WorkerEnv,
  imageUrl: string | null,
  r2Key: string,
  fetchImpl: typeof fetch,
  budget: MirrorBudget,
): Promise<string | null> {
  if (!imageUrl || !env.LIBRARY_MEDIA) return null;
  try {
    const existing = await env.LIBRARY_MEDIA.head(r2Key);
    if (existing) return r2Key;
    if (budget.remaining <= 0) return null;
    budget.remaining -= 1;

    const res = await fetchImpl(imageUrl, {
      headers: { "User-Agent": "CCBuddy-MediaMirror/1.0" },
      signal: AbortSignal.timeout(8000),
    });
    if (!res.ok) {
      await res.body?.cancel();
      return null;
    }
    const ct = res.headers.get("Content-Type") || "image/webp";
    if (!ct.toLowerCase().startsWith("image/")) {
      await res.body?.cancel();
      return null;
    }
    const buf = await res.arrayBuffer();
    if (buf.byteLength === 0 || buf.byteLength > 5 * 1024 * 1024) return null;

    await env.LIBRARY_MEDIA.put(r2Key, buf, {
      httpMetadata: {
        contentType: ct.split(";")[0]?.trim() || "image/webp",
        cacheControl: "public, max-age=604800, immutable",
      },
    });
    return r2Key;
  } catch {
    return null;
  }
}

async function recordSyncRun(
  db: D1Database,
  sourceName: string,
  ok: boolean,
  upserted: number,
  error?: string,
): Promise<void> {
  await db
    .prepare(
      `INSERT INTO sync_runs (source_name, last_run_at, last_status, items_upserted, last_error)
       VALUES (?, ?, ?, ?, ?)
       ON CONFLICT(source_name) DO UPDATE SET
         last_run_at = excluded.last_run_at,
         last_status = excluded.last_status,
         items_upserted = excluded.items_upserted,
         last_error = excluded.last_error`,
    )
    .bind(sourceName, nowEpochSec(), ok ? "ok" : "error", upserted, error ?? null)
    .run();
}

async function upsertVideo(
  db: D1Database,
  video: {
    id: string;
    platform: "youtube" | "bilibili";
    externalId: string;
    title: string;
    channelName: string;
    channelId: string | null;
    thumbnailUrl: string | null;
    durationSec: number | null;
    lang: "zh" | "en";
    thLevel: number | null;
    kind: "base" | "army" | "both";
    archetypeKey: string | null;
    publishedAt: number;
  },
): Promise<void> {
  await db
    .prepare(
      `INSERT INTO strategy_videos
        (id, platform, external_id, title, channel_name, channel_id, thumbnail_url, duration_sec, lang, th_level, kind, archetype_key, published_at, updated_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(id) DO UPDATE SET
         title = excluded.title,
         channel_name = excluded.channel_name,
         thumbnail_url = COALESCE(excluded.thumbnail_url, strategy_videos.thumbnail_url),
         duration_sec = COALESCE(excluded.duration_sec, strategy_videos.duration_sec),
         th_level = COALESCE(excluded.th_level, strategy_videos.th_level),
         kind = excluded.kind,
         archetype_key = COALESCE(excluded.archetype_key, strategy_videos.archetype_key),
         updated_at = excluded.updated_at`,
    )
    .bind(
      video.id,
      video.platform,
      video.externalId,
      video.title,
      video.channelName,
      video.channelId,
      video.thumbnailUrl,
      video.durationSec,
      video.lang,
      video.thLevel,
      video.kind,
      video.archetypeKey,
      video.publishedAt,
      nowEpochSec(),
    )
    .run();
}

interface BaseLayoutUpsertRow {
  id: string;
  dedupKey: string;
  village: "home" | "builder";
  thLevel: number;
  region: "global" | "cn";
  category: string;
  tags: string[];
  titleZh: string;
  titleEn: string;
  imageR2Key: string | null;
  imageSourceUrl: string | null;
  copyUrl: string | null;
  cnShortCode: string | null;
  authorName: string;
  sourceName: string;
  sourceUrl: string | null;
  videoId: string | null;
  videoStartSec: number;
  publishedAt: number;
}

function buildUpsertBaseLayoutStmt(db: D1Database, row: BaseLayoutUpsertRow): D1PreparedStatement {
  return db
    .prepare(
      `INSERT INTO base_layouts
        (id, dedup_key, village, th_level, region, category, tags_json, title_zh, title_en, image_r2_key, image_source_url, copy_url, cn_short_code, author_name, source_name, source_url, video_id, video_start_sec, published_at, synced_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(dedup_key) DO UPDATE SET
         category = excluded.category,
         tags_json = excluded.tags_json,
         title_zh = excluded.title_zh,
         title_en = excluded.title_en,
         image_r2_key = COALESCE(excluded.image_r2_key, base_layouts.image_r2_key),
         image_source_url = COALESCE(excluded.image_source_url, base_layouts.image_source_url),
         copy_url = COALESCE(excluded.copy_url, base_layouts.copy_url),
         cn_short_code = COALESCE(excluded.cn_short_code, base_layouts.cn_short_code),
         video_id = COALESCE(excluded.video_id, base_layouts.video_id),
         video_start_sec = CASE WHEN excluded.video_id IS NOT NULL THEN excluded.video_start_sec ELSE base_layouts.video_start_sec END,
         synced_at = excluded.synced_at`,
    )
    .bind(
      row.id,
      row.dedupKey,
      row.village,
      row.thLevel,
      row.region,
      row.category,
      JSON.stringify(row.tags),
      row.titleZh,
      row.titleEn,
      row.imageR2Key,
      row.imageSourceUrl,
      row.copyUrl,
      row.cnShortCode,
      row.authorName,
      row.sourceName,
      row.sourceUrl,
      row.videoId,
      row.videoStartSec,
      row.publishedAt,
      nowEpochSec(),
    );
}

async function runBaseLayoutBatch(db: D1Database, stmts: D1PreparedStatement[]): Promise<void> {
  if (stmts.length === 0) return;
  if (typeof db.batch === "function") {
    for (let i = 0; i < stmts.length; i += 40) {
      await db.batch(stmts.slice(i, i + 40));
    }
    return;
  }
  for (const stmt of stmts) {
    await stmt.run();
  }
}

async function mirrorImagesInParallel(
  env: WorkerEnv,
  tasks: Array<{ dedupKey: string; imageUrl: string; r2Key: string }>,
  fetchImpl: typeof fetch,
  budget: MirrorBudget,
  maxItems: number,
): Promise<Map<string, string | null>> {
  const results = new Map<string, string | null>();
  const cap = Math.max(0, Math.min(maxItems, budget.remaining));
  if (cap === 0 || !env.LIBRARY_MEDIA || tasks.length === 0) return results;

  const slice = tasks.slice(0, cap);
  budget.remaining -= slice.length;
  for (let i = 0; i < slice.length; i += 4) {
    const chunk = slice.slice(i, i + 4);
    await Promise.all(
      chunk.map(async (task) => {
        const key = await mirrorImageToR2(env, task.imageUrl, task.r2Key, fetchImpl, { remaining: 1 });
        results.set(task.dedupKey, key);
      }),
    );
  }
  return results;
}

async function upsertBaseLayout(db: D1Database, row: BaseLayoutUpsertRow): Promise<void> {
  await buildUpsertBaseLayoutStmt(db, row).run();
}

async function upsertArmyComp(
  db: D1Database,
  row: {
    id: string;
    dedupKey: string;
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
    parsedArmyJson: string;
    housingSpace: number;
    authorName: string;
    sourceName: string;
    sourceUrl: string | null;
    videoId: string | null;
    videoStartSec: number;
    upvotes: number;
    publishedAt: number;
  },
): Promise<void> {
  await db
    .prepare(
      `INSERT INTO army_comps
        (id, dedup_key, th_level, region, style, scenario, difficulty, tags_json, core_units_json, title_zh, title_en, summary_zh, summary_en, copy_url, parsed_army_json, housing_space, author_name, source_name, source_url, video_id, video_start_sec, upvotes, published_at, synced_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON CONFLICT(dedup_key) DO UPDATE SET
         style = excluded.style,
         scenario = excluded.scenario,
         difficulty = excluded.difficulty,
         tags_json = excluded.tags_json,
         core_units_json = excluded.core_units_json,
         title_zh = excluded.title_zh,
         title_en = excluded.title_en,
         summary_zh = CASE WHEN excluded.summary_zh != '' THEN excluded.summary_zh ELSE army_comps.summary_zh END,
         summary_en = CASE WHEN excluded.summary_en != '' THEN excluded.summary_en ELSE army_comps.summary_en END,
         copy_url = excluded.copy_url,
         parsed_army_json = excluded.parsed_army_json,
         housing_space = excluded.housing_space,
         video_id = COALESCE(excluded.video_id, army_comps.video_id),
         upvotes = MAX(excluded.upvotes, army_comps.upvotes),
         synced_at = excluded.synced_at`,
    )
    .bind(
      row.id,
      row.dedupKey,
      row.thLevel,
      row.region,
      row.style,
      row.scenario,
      row.difficulty,
      JSON.stringify(row.tags),
      JSON.stringify(row.coreUnits),
      row.titleZh,
      row.titleEn,
      row.summaryZh,
      row.summaryEn,
      row.copyUrl,
      row.parsedArmyJson,
      row.housingSpace,
      row.authorName,
      row.sourceName,
      row.sourceUrl,
      row.videoId,
      row.videoStartSec,
      row.upvotes,
      row.publishedAt,
      nowEpochSec(),
    )
    .run();
}

function mapBaseCategory(raw: string, titleAndTags = ""): string {
  const s = `${raw} ${titleAndTags}`.toLowerCase();
  if (s.includes("cwl") || s.includes("league") || s.includes("联赛")) return "cwl";
  if (s.includes("anti-2") || s.includes("anti 2") || s.includes("防二")) return "war_anti2";
  if (s.includes("farm") || s.includes("loot") || s.includes("resource") || s.includes("护资源") || s.includes("打鱼")) return "farming";
  if (s.includes("trophy") || s.includes("legend") || s.includes("push") || s.includes("冲杯") || s.includes("传奇")) return "trophy";
  if (s.includes("hybrid") || s.includes("混合")) return "hybrid";
  if (s.includes("progress") || s.includes("funny") || s.includes("art") || s.includes("种树")) return "progress";
  return "war_anti3";
}

function inferYoutubeVideoMeta(title: string, desc: string): {
  thLevel: number | null;
  kind: "base" | "army" | "both";
  archetypeKey: string | null;
} {
  const text = `${title}\n${desc.slice(0, 600)}`.toLowerCase();
  const thMatch = /\b(?:th|town\s*hall)\s*(\d{1,2})\b/i.exec(text);
  const thLevel = thMatch?.[1] ? Number(thMatch[1]) : null;
  const hasBase = /action=openlayout|base link|war base|cwl base|trophy base|legend base|farming base/.test(text);
  const hasArmy = /action=copyarmy|attack strateg|army link|armies/.test(text);
  const kind: "base" | "army" | "both" = hasBase && hasArmy ? "both" : hasBase ? "base" : "army";

  let archetypeKey: string | null = null;
  if (text.includes("root rider")) archetypeKey = "root_rider";
  else if (text.includes("electro dragon") || text.includes("edrag")) archetypeKey = "electro_dragon";
  else if (text.includes("super archer") || text.includes("sarch")) archetypeKey = "super_archer_blimp";
  else if (text.includes("super witch")) archetypeKey = "super_witch";
  else if (text.includes("hybrid") || (text.includes("miner") && text.includes("hog"))) archetypeKey = "hybrid";
  else if (text.includes("lalo") || text.includes("lava")) archetypeKey = "lava_loon";
  else if (text.includes("dragon")) archetypeKey = "dragon";
  else if (text.includes("sneaky goblin") || text.includes("farming")) archetypeKey = "farming";
  else if (kind === "base") archetypeKey = mapBaseCategory("", text);

  return { thLevel, kind, archetypeKey };
}

function extractYoutubeId(rawUrl: string): string | null {
  const match = /(?:youtube\.com\/(?:watch\?v=|embed\/|shorts\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/i.exec(rawUrl);
  return match?.[1] ?? null;
}

interface YoutubeOEmbedResult {
  status: "ok" | "invalid" | "fallback";
  title?: string;
  authorName?: string;
}

async function fetchYoutubeOEmbed(
  ytId: string,
  fetchImpl: typeof fetch,
  cache: Map<string, YoutubeOEmbedResult>,
): Promise<YoutubeOEmbedResult> {
  const cached = cache.get(ytId);
  if (cached) return cached;
  try {
    const res = await fetchImpl(
      `https://www.youtube.com/oembed?url=${encodeURIComponent(`https://www.youtube.com/watch?v=${ytId}`)}&format=json`,
      {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(5000),
      },
    );
    if (res.status === 401 || res.status === 403 || res.status === 404) {
      await res.body?.cancel();
      const out: YoutubeOEmbedResult = { status: "invalid" };
      cache.set(ytId, out);
      return out;
    }
    if (!res.ok) {
      await res.body?.cancel();
      const out: YoutubeOEmbedResult = { status: "fallback" };
      cache.set(ytId, out);
      return out;
    }
    const data = (await res.json()) as { title?: string; author_name?: string };
    const out: YoutubeOEmbedResult = {
      status: "ok",
      ...(data.title ? { title: data.title.trim() } : {}),
      ...(data.author_name ? { authorName: data.author_name.trim() } : {}),
    };
    cache.set(ytId, out);
    return out;
  } catch {
    const out: YoutubeOEmbedResult = { status: "fallback" };
    cache.set(ytId, out);
    return out;
  }
}

function findNearestChapterTimestamp(
  text: string,
  linkIndex: number,
  itemIndex = 0,
  kind: "base" | "army" = "base",
): number {
  const windowStart = Math.max(0, linkIndex - 180);
  const slice = text.slice(windowStart, linkIndex);
  const matches = [...slice.matchAll(/(?:^|[\s(\[])(?:(\d{1,2}):)?(\d{1,2}):(\d{2})\b/g)];
  const last = matches[matches.length - 1];
  if (last) {
    const hours = last[1] ? Number(last[1]) : 0;
    const mins = Number(last[2] ?? 0);
    const secs = Number(last[3] ?? 0);
    return hours * 3600 + mins * 60 + secs;
  }
  if (itemIndex > 0) {
    const linePattern =
      kind === "base"
        ? new RegExp(`(?:^|\\n)\\s*(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})[^\\n]{0,40}\\b(?:base|layout|th\\d+)[^\\n]{0,12}#?${itemIndex}\\b`, "i")
        : new RegExp(`(?:^|\\n)\\s*(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})[^\\n]{0,40}\\b(?:attack|army|strategy|#)${itemIndex}\\b`, "i");
    const m = linePattern.exec(text);
    if (m) {
      const hours = m[1] ? Number(m[1]) : 0;
      const mins = Number(m[2] ?? 0);
      const secs = Number(m[3] ?? 0);
      return hours * 3600 + mins * 60 + secs;
    }
  }
  return 0;
}

function inferDifficulty(style: string, housingSpace: number): number {
  if (style === "spam" || style === "farming" || style === "air") return 1;
  if (style === "blimp" || style === "queen_charge" || style === "hybrid") return 3;
  return housingSpace > 0 ? 2 : 2;
}

export async function syncBilibiliVideos(_env: WorkerEnv, _fetchImpl: typeof fetch): Promise<number> {
  // Standalone Bilibili videos without a directly paired base/army link are disabled
  // to guarantee 100% 1-to-1 video correspondence.
  return 0;
}

async function loadExistingBaseR2Keys(db: D1Database, sourceName: string): Promise<Map<string, string>> {
  const res = await db
    .prepare(
      `SELECT dedup_key, image_r2_key
       FROM base_layouts
       WHERE source_name = ? AND image_r2_key IS NOT NULL AND image_r2_key != ''`,
    )
    .bind(sourceName)
    .all<{ dedup_key: string; image_r2_key: string }>();
  const map = new Map<string, string>();
  for (const row of res.results ?? []) {
    if (row.dedup_key && row.image_r2_key) {
      map.set(row.dedup_key, row.image_r2_key);
    }
  }
  return map;
}

export function extractCocbasesImageUrl(html: string): string | null {
  const optimizedMatches = [
    ...html.matchAll(/https:\/\/media\.oneclash\.com\/optimized\/resized-[^"'\s<>]+-(1200w|800w|1600w)\.webp/gi),
  ];
  const preferred1200 = optimizedMatches.find((m) => m[1]?.toLowerCase() === "1200w");
  if (preferred1200?.[0]) return preferred1200[0];
  const preferred800 = optimizedMatches.find((m) => m[1]?.toLowerCase() === "800w");
  if (preferred800?.[0]) return preferred800[0];
  if (optimizedMatches[0]?.[0]) return optimizedMatches[0][0];

  const layoutMatches = [
    ...html.matchAll(/https:\/\/media\.oneclash\.com\/layout\/[^"'\s<>]+\.(?:webp|jpg|jpeg|png)/gi),
  ].map((m) => m[0]);
  const nonThumb = layoutMatches.find((u) => !/thumbniled-/i.test(u));
  return nonThumb ?? layoutMatches[0] ?? null;
}

export async function syncAicocBases(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 18 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const res = await fetchImpl("https://aicoc.xyz/api/layouts?limit=500", {
    headers: { "User-Agent": "CCBuddy-Sync/1.0" },
    signal: AbortSignal.timeout(12000),
  });
  if (!res.ok) {
    await res.body?.cancel();
    throw new Error(`AiCOC API HTTP ${res.status}`);
  }

  const payload = (await res.json()) as {
    layouts?: Array<{
      id: number;
      hall: number;
      category?: string;
      title?: string;
      share_url?: string;
      share_code?: string;
      image_url?: string;
      tags?: string[];
      created_at?: string;
      client?: string;
    }>;
  };

  const existingR2Map = await loadExistingBaseR2Keys(db, "aicoc");
  const isCron = options.mode === "cron";

  type NormalizedAicoc = {
    raw: NonNullable<typeof payload.layouts>[number];
    parsedRef: ReturnType<typeof parseBaseLinkOrCode>;
    region: "cn" | "global";
    thLevel: number;
    dedupKey: string;
    hasR2: boolean;
  };

  const candidates: NormalizedAicoc[] = [];
  const seenDedup = new Set<string>();

  for (const item of payload.layouts ?? []) {
    const rawUrl = item.share_url?.trim() || "";
    const rawCode = item.share_code?.trim() || "";
    if (!rawUrl && !rawCode) continue;

    const parsedRef = parseBaseLinkOrCode(rawUrl || rawCode);
    const region: "cn" | "global" =
      item.client === "cn" || parsedRef?.region === "cn" ? "cn" : "global";
    const thLevel = item.hall || parsedRef?.thLevel || 17;

    if (options.region && region !== options.region) continue;
    if (options.th && thLevel !== options.th) continue;

    const dedupKey = `aicoc:${region}:${parsedRef?.layoutId ?? rawCode ?? rawUrl ?? item.id}`;
    if (seenDedup.has(dedupKey)) continue;
    seenDedup.add(dedupKey);

    candidates.push({
      raw: item,
      parsedRef,
      region,
      thLevel,
      dedupKey,
      hasR2: existingR2Map.has(dedupKey),
    });
  }

  // Prioritize unmirrored entries first so manual/cron syncs backfill 100% of images cleanly.
  candidates.sort((a, b) => Number(a.hasR2) - Number(b.hasR2));

  const maxItems = options.limit ? options.limit : isCron ? 50 : candidates.length;
  const picked = candidates.slice(0, maxItems);
  const mirrorTasks: Array<{ dedupKey: string; imageUrl: string; r2Key: string }> = [];
  for (const entry of picked) {
    if (entry.hasR2 || !entry.raw.image_url) continue;
    const imgSrc = entry.raw.image_url.startsWith("http")
      ? entry.raw.image_url
      : `https://aicoc.xyz${entry.raw.image_url}`;
    mirrorTasks.push({
      dedupKey: entry.dedupKey,
      imageUrl: imgSrc,
      r2Key: `bases/aicoc_${entry.raw.id}.webp`,
    });
  }
  const mirroredMap = await mirrorImagesInParallel(
    env,
    mirrorTasks,
    fetchImpl,
    budget,
    isCron ? 10 : 16,
  );

  const stmts: D1PreparedStatement[] = [];
  for (const entry of picked) {
    const { raw: item, parsedRef, region, thLevel, dedupKey } = entry;
    const rawUrl = item.share_url?.trim() || "";
    const rawCode = item.share_code?.trim() || "";
    const tags = Array.isArray(item.tags) ? item.tags.map((t) => String(t)) : [];
    const category = mapBaseCategory(item.category ?? "", `${item.title ?? ""} ${tags.join(" ")}`);
    const titleZh = item.title?.trim() || `${thLevel}本实战阵型`;
    const titleEn = `TH${thLevel} ${category.replace("_", " ").toUpperCase()} Base`;
    const village = parsedRef?.village ?? "home";
    const enrichedTags = enrichBaseTagsZh({
      category,
      titleEn,
      titleZh,
      rawTags: tags,
      village,
      thLevel,
      sourceName: "aicoc",
      hasExactVideo: false,
    });

    const imgSrc = item.image_url
      ? item.image_url.startsWith("http")
        ? item.image_url
        : `https://aicoc.xyz${item.image_url}`
      : null;
    const existingR2Key = existingR2Map.get(dedupKey) ?? null;
    const r2Key = existingR2Key ?? (mirroredMap.get(dedupKey) ?? null);

    stmts.push(
      buildUpsertBaseLayoutStmt(db, {
        id: stableId("base", dedupKey),
        dedupKey,
        village,
        thLevel,
        region,
        category,
        tags: enrichedTags,
        titleZh,
        titleEn,
        imageR2Key: r2Key,
        imageSourceUrl: imgSrc,
        copyUrl: rawUrl || parsedRef?.copyUrl || null,
        cnShortCode: rawCode || parsedRef?.cnShortCode || null,
        authorName: "阵型工坊 (aicoc.xyz)",
        sourceName: "aicoc",
        sourceUrl: `https://aicoc.xyz/layouts/th-${thLevel}`,
        videoId: null,
        videoStartSec: 0,
        publishedAt: parseIsoEpochSec(item.created_at),
      }),
    );
  }
  await runBaseLayoutBatch(db, stmts);
  return stmts.length;
}

export async function syncCocbasesGlobal(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 18 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const isCron = options.mode === "cron";
  const maxPages = options.limit ?? (isCron ? 4 : 25);
  const page = Math.max(1, options.page ?? 1);
  const sitemapUrls = options.mode === "cron"
    ? ["https://cocbases.com/base-sitemap5.xml"]
    : [
        "https://cocbases.com/base-sitemap5.xml",
        "https://cocbases.com/base-sitemap4.xml",
        "https://cocbases.com/base-sitemap.xml",
      ];
  const candidateUrls: Array<{ loc: string; lastmod: string }> = [];
  const seenLocs = new Set<string>();

  for (const smUrl of sitemapUrls) {
    if (!options.th && !options.page && candidateUrls.length >= maxPages * 2) break;
    try {
      const res = await fetchImpl(smUrl, {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const xml = await res.text();
      for (const m of xml.matchAll(/<url>\s*<loc>([^<]+)<\/loc>(?:\s*<lastmod>([^<]+)<\/lastmod>)?/g)) {
        const loc = m[1]?.trim();
        const lastmod = m[2]?.trim() ?? "";
        if (!loc || seenLocs.has(loc) || !/town-hall-(?:1[0-9]|[4-9])|builder-hall-(?:10|[4-9])/i.test(loc)) continue;
        if (lastmod && lastmod < "2026-01-01") continue;
        if (options.village === "builder" && !/builder-hall-/i.test(loc)) continue;
        if (options.village === "home" && /builder-hall-/i.test(loc)) continue;
        if (options.th) {
          const thNeedle = options.village === "builder" ? `builder-hall-${options.th}` : `town-hall-${options.th}`;
          if (!loc.includes(thNeedle)) continue;
        }
        seenLocs.add(loc);
        candidateUrls.push({ loc, lastmod });
      }
    } catch {
      // Skip failing sitemap and continue.
    }
  }

  candidateUrls.sort((a, b) => b.lastmod.localeCompare(a.lastmod));
  const existingR2Map = await loadExistingBaseR2Keys(db, "cocbases");
  const start = (page - 1) * maxPages;
  const picked = candidateUrls.slice(start, start + maxPages);
  let upserted = 0;

  for (const entry of picked) {
    try {
      const res = await fetchImpl(entry.loc, {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const html = await res.text();
      const rawLink = html.match(/https:\/\/link\.clashofclans\.com[^"'\s<>]+/i)?.[0];
      if (!rawLink) continue;

      const parsedRef = parseBaseLinkOrCode(rawLink);
      if (!parsedRef || !parsedRef.copyUrl) continue;

      const rawTitle = html.match(/<title>(.*?)<\/title>/i)?.[1]?.replace(/\s*\|\s*Cocbases.*$/i, "").trim() || "";
      const imgUrl = extractCocbasesImageUrl(html);
      const slug = entry.loc.replace(/^https?:\/\/[^/]+\//, "").replace(/[^a-z0-9]+/gi, "_").replace(/^_|_$/g, "");
      const dedupKey = `cocbases:${parsedRef.layoutId}`;
      const existingR2 = existingR2Map.get(dedupKey);
      const r2Key = existingR2?.startsWith("bases/cocbases_v2_")
        ? existingR2
        : imgUrl
          ? await mirrorImageToR2(env, imgUrl, `bases/cocbases_v2_${slug}.webp`, fetchImpl, budget)
          : null;

      const tags = [...html.matchAll(/rel="tag"[^>]*>([^<]+)</gi)].map((m) => m[1]?.trim() ?? "").filter(Boolean);
      const category =
        parsedRef.village === "builder"
          ? "builder"
          : mapBaseCategory(entry.loc, `${rawTitle} ${tags.join(" ")}`);
      const thLevel = parsedRef.thLevel || Number(/town-hall-(\d+)|builder-hall-(\d+)/i.exec(entry.loc)?.[1] ?? /builder-hall-(\d+)/i.exec(entry.loc)?.[1] ?? 17);
      const titleEn = rawTitle || `${parsedRef.village === "builder" ? "BH" : "TH"}${thLevel} ${category} Layout`;
      const { titleZh } = translateTitleAndTagsZh(titleEn, tags, [], thLevel, "base", category);
      const enrichedTags = enrichBaseTagsZh({
        category,
        titleEn,
        titleZh,
        rawTags: tags,
        village: parsedRef.village,
        thLevel,
        sourceName: "cocbases",
        hasExactVideo: false,
      });

      await upsertBaseLayout(db, {
        id: stableId("base", dedupKey),
        dedupKey,
        village: parsedRef.village,
        thLevel,
        region: parsedRef.region,
        category,
        tags: enrichedTags,
        titleZh,
        titleEn,
        imageR2Key: r2Key,
        imageSourceUrl: imgUrl,
        copyUrl: parsedRef.copyUrl,
        cnShortCode: parsedRef.cnShortCode,
        authorName: "Cocbases Community",
        sourceName: "cocbases",
        sourceUrl: entry.loc,
        videoId: null,
        videoStartSec: 0,
        publishedAt: parseIsoEpochSec(entry.lastmod),
      });
      upserted += 1;
    } catch {
      // Skip individual failed page.
    }
  }
  return upserted;
}

export async function syncClashArmies(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const isCron = options.mode === "cron";
  const startPage = Math.max(1, options.page ?? 1);
  const feedUrls: string[] = [];

  if (options.th) {
    const pages = isCron ? [startPage] : [startPage, startPage + 1];
    for (const p of pages) {
      feedUrls.push(`https://clasharmies.com/armies/__data.json?townHall=${options.th}&page=${p}`);
    }
  } else if (options.page) {
    feedUrls.push(
      `https://clasharmies.com/armies/__data.json?page=${startPage}`,
      `https://clasharmies.com/armies/__data.json?page=${startPage + 1}`,
    );
  } else if (isCron) {
    feedUrls.push(
      "https://clasharmies.com/armies/__data.json?page=1",
      "https://clasharmies.com/armies/__data.json?page=2",
      "https://clasharmies.com/armies/__data.json?townHall=19&page=1",
      "https://clasharmies.com/armies/__data.json?townHall=18&page=1",
    );
  } else {
    feedUrls.push(
      "https://clasharmies.com/armies/__data.json?page=1",
      "https://clasharmies.com/armies/__data.json?page=2",
      "https://clasharmies.com/armies/__data.json?townHall=19&page=1",
      "https://clasharmies.com/armies/__data.json?townHall=18&page=1",
    );
  }

  let upserted = 0;
  const maxTotal = options.limit ?? Number.MAX_SAFE_INTEGER;
  const seenIds = new Set<number>();

  for (const feedUrl of feedUrls) {
    if (upserted >= maxTotal) break;
    try {
      const res = await fetchImpl(feedUrl, {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(9000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const json = (await res.json()) as { nodes?: Array<{ data?: unknown[] }> };
      const rootNodeData = json.nodes?.[0]?.data;
      const listNodeData = json.nodes?.slice(1).find((n) => Array.isArray(n?.data))?.data;
      if (!Array.isArray(rootNodeData) || !Array.isArray(listNodeData)) continue;

      const rootCatalog = hydrateDevalue(rootNodeData) as {
        units?: Array<{ id: number; clashId: number; type: string; name: string }>;
        equipment?: Array<{ id: number; clashId: number; hero: string; name: string }>;
        pets?: Array<{ id: number; clashId: number; name: string }>;
        heroes?: Array<{ clashId: number; name: string }>;
      };
      const listData = hydrateDevalue(listNodeData) as { armies?: Array<Record<string, unknown>> };

      const unitByDbId = new Map<number, { clashId: number; type: string; name: string }>();
      for (const u of rootCatalog.units ?? []) unitByDbId.set(u.id, u);
      const equipByDbId = new Map<number, { clashId: number; hero: string; name: string }>();
      for (const e of rootCatalog.equipment ?? []) equipByDbId.set(e.id, e);
      const petByDbId = new Map<number, { clashId: number; name: string }>();
      for (const p of rootCatalog.pets ?? []) petByDbId.set(p.id, p);
      const heroByName = new Map<string, number>();
      for (const h of rootCatalog.heroes ?? []) heroByName.set(h.name.toLowerCase(), h.clashId);

      for (const army of listData.armies ?? []) {
        if (upserted >= maxTotal) break;
        const armyId = Number(army.id);
        if (!Number.isFinite(armyId) || seenIds.has(armyId)) continue;
        seenIds.add(armyId);

        const publishedAt = parseIsoEpochSec(army.updatedTime ?? army.createdTime);
        if (publishedAt < FRESHNESS_MIN_EPOCH_SEC) continue;

        const thLevel = Number(army.townHall ?? 0);
        if (thLevel < 6) continue;

        const troops: Array<{ clashId: number; count: number }> = [];
        const spells: Array<{ clashId: number; count: number }> = [];
        const ccTroops: Array<{ clashId: number; count: number }> = [];
        const ccSpells: Array<{ clashId: number; count: number }> = [];

        const rawUnits = Array.isArray(army.units) ? (army.units as Array<{ home?: string; unitId?: number; amount?: number }>) : [];
        for (const row of rawUnits) {
          const meta = row.unitId !== undefined ? unitByDbId.get(Number(row.unitId)) : undefined;
          const count = Number(row.amount ?? 0);
          if (!meta || count <= 0) continue;
          const isCc = row.home === "clanCastle";
          if (meta.type === "Spell") {
            (isCc ? ccSpells : spells).push({ clashId: meta.clashId, count });
          } else {
            (isCc ? ccTroops : troops).push({ clashId: meta.clashId, count });
          }
        }

        const heroEquipMap = new Map<number, number[]>();
        const heroPetMap = new Map<number, number>();
        const rawEquips = Array.isArray(army.equipment) ? (army.equipment as Array<{ equipmentId?: number }>) : [];
        for (const eq of rawEquips) {
          const meta = eq.equipmentId !== undefined ? equipByDbId.get(Number(eq.equipmentId)) : undefined;
          if (!meta) continue;
          const heroId = heroByName.get(meta.hero.toLowerCase());
          if (heroId === undefined) continue;
          const list = heroEquipMap.get(heroId) ?? [];
          if (!list.includes(meta.clashId)) list.push(meta.clashId);
          heroEquipMap.set(heroId, list);
        }

        const rawPets = Array.isArray(army.pets) ? (army.pets as Array<{ petId?: number }>) : [];
        const fallbackHeroes = [0, 1, 2, 4, 6, 7];
        rawPets.forEach((p, idx) => {
          const meta = p.petId !== undefined ? petByDbId.get(Number(p.petId)) : undefined;
          if (!meta) return;
          const heroKeys = [...heroEquipMap.keys()];
          const targetHero = heroKeys[idx] ?? fallbackHeroes[idx];
          if (targetHero !== undefined) heroPetMap.set(targetHero, meta.clashId);
        });

        const heroes = [...new Set([...heroEquipMap.keys(), ...heroPetMap.keys()])].map((heroClashId) => ({
          heroClashId,
          petClashId: heroPetMap.get(heroClashId) ?? null,
          equipmentClashIds: heroEquipMap.get(heroClashId) ?? [],
        }));

        const copyUrl = buildCopyArmyUrl({ heroes, troops, spells, ccTroops, ccSpells });
        const parsedArmy = parseCopyArmyUrl(copyUrl);
        if (!parsedArmy) continue;

        const titleEn = String(army.name ?? "").trim() || `TH${thLevel} Army`;
        const tags = Array.isArray(army.tags)
          ? (army.tags as unknown[]).map((t) => (typeof t === "string" ? t : String((t as { name?: string })?.name ?? ""))).filter(Boolean)
          : [];
        const { titleZh, tagsZh } = translateTitleAndTagsZh(titleEn, tags, parsedArmy.coreUnits, thLevel, "army");

        let videoId: string | null = null;
        const rawVideoGuides = Array.isArray(army.videoGuides) ? (army.videoGuides as unknown[]) : [];
        for (const vg of rawVideoGuides) {
          const urlStr = typeof vg === "string" ? vg : String((vg as { url?: string; link?: string })?.url ?? (vg as { link?: string })?.link ?? "");
          const ytId = extractYoutubeId(urlStr);
          if (ytId) {
            videoId = `yt:${ytId}`;
            await upsertVideo(db, {
              id: videoId,
              platform: "youtube",
              externalId: ytId,
              title: `${titleEn} (Guide)`,
              channelName: String(army.username ?? "ClashArmies"),
              channelId: null,
              thumbnailUrl: `https://i.ytimg.com/vi/${ytId}/hqdefault.jpg`,
              durationSec: null,
              lang: "en",
              thLevel,
              kind: "army",
              archetypeKey: parsedArmy.archetypeKey,
              publishedAt: parseIsoEpochSec(army.updatedTime ?? army.createdTime),
            });
            break;
          }
        }

        const rawGuideText =
          typeof army.guide === "string"
            ? army.guide
            : typeof (army.guide as { text?: string } | null)?.text === "string"
              ? String((army.guide as { text?: string }).text)
              : "";
        const summaryEn = rawGuideText.replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim().slice(0, 320);
        const scenario = parsedArmy.style === "farming" ? "farming" : tags.some((t) => /trophy|legend/i.test(t)) ? "trophy" : "war";
        const difficulty = inferDifficulty(parsedArmy.style, parsedArmy.housingSpace);
        const enrichedTags = enrichArmyTagsZh({
          parsed: parsedArmy,
          titleEn,
          rawTags: tagsZh,
          thLevel,
          style: parsedArmy.style,
          scenario,
          difficulty,
          sourceName: "clasharmies",
          hasExactVideo: Boolean(videoId),
        });
        const summaryZh = buildArmySummaryZh(parsedArmy, thLevel);

        await upsertArmyComp(db, {
          id: stableId("army", `ca:${armyId}`),
          dedupKey: `clasharmies:${armyId}`,
          thLevel,
          region: "both",
          style: parsedArmy.style,
          scenario,
          difficulty,
          tags: enrichedTags,
          coreUnits: parsedArmy.coreUnits,
          titleZh,
          titleEn,
          summaryZh,
          summaryEn,
          copyUrl,
          parsedArmyJson: JSON.stringify(parsedArmy),
          housingSpace: parsedArmy.housingSpace,
          authorName: String(army.username ?? "ClashArmies").replace(/^system:/, "ClashMeta "),
          sourceName: "clasharmies",
          sourceUrl: `https://clasharmies.com/armies/${armyId}`,
          videoId,
          videoStartSec: 0,
          upvotes: Number(army.votes ?? 0),
          publishedAt: parseIsoEpochSec(army.updatedTime ?? army.createdTime),
        });
        upserted += 1;
      }
    } catch {
      // Continue across feeds.
    }
  }
  return upserted;
}

export interface ParsedCocBaseDropEntry {
  id: string;
  name: string;
  thLevel: number;
  type: string;
  baseLink: string;
  imageUrl: string | null;
  ytId: string | null;
  hasExplicitDefenseLink: boolean;
  tags: string[];
  publishedAt: number;
}

function cleanRscValue(val: unknown): string | null {
  if (typeof val !== "string") return null;
  const trimmed = val.trim();
  if (!trimmed || trimmed === "$undefined" || trimmed === "undefined" || trimmed === "null") return null;
  return trimmed;
}

function extractBalancedJsonObject(text: string, anchorIdx: number): Record<string, unknown> | null {
  let inStr = false;
  let escaped = false;
  let start = -1;
  let depth = 0;

  for (let i = anchorIdx - 1; i >= 0 && anchorIdx - i < 2500; i -= 1) {
    const ch = text[i];
    if (ch === '"') {
      let bs = 0;
      for (let j = i - 1; j >= 0 && text[j] === "\\"; j -= 1) bs += 1;
      if (bs % 2 === 0) inStr = !inStr;
      continue;
    }
    if (inStr) continue;
    if (ch === "}") depth += 1;
    else if (ch === "{") {
      if (depth === 0) {
        start = i;
        break;
      }
      depth -= 1;
    }
  }
  if (start < 0) return null;

  inStr = false;
  escaped = false;
  depth = 0;
  let end = -1;
  for (let i = start; i < text.length && i - start < 5000; i += 1) {
    const ch = text[i];
    if (escaped) {
      escaped = false;
      continue;
    }
    if (ch === "\\" && inStr) {
      escaped = true;
      continue;
    }
    if (ch === '"') {
      inStr = !inStr;
      continue;
    }
    if (inStr) continue;
    if (ch === "{") depth += 1;
    else if (ch === "}") {
      depth -= 1;
      if (depth === 0) {
        end = i;
        break;
      }
    }
  }
  if (end < 0) return null;
  try {
    return JSON.parse(text.slice(start, end + 1)) as Record<string, unknown>;
  } catch {
    return null;
  }
}

export function parseCocBaseDropPayload(html: string): ParsedCocBaseDropEntry[] {
  const chunks = [...html.matchAll(/self\.__next_f\.push\(\[1,"((?:[^"\\]|\\.)*)"\]\)/g)]
    .map((m) => {
      try {
        return JSON.parse(`"${m[1]}"`) as string;
      } catch {
        return "";
      }
    })
    .filter(Boolean)
    .join("\n");

  const searchText = chunks.includes("OpenLayout") ? chunks : html.replace(/\\"/g, '"');
  const results: ParsedCocBaseDropEntry[] = [];
  const seenKeys = new Set<string>();
  const anchorRegex = /"baseLink":"(https:\/\/link\.clashofclans\.com[^"]+)"/g;
  let m: RegExpExecArray | null;

  while ((m = anchorRegex.exec(searchText)) !== null) {
    const obj = extractBalancedJsonObject(searchText, m.index);
    if (!obj) continue;
    const baseLink = cleanRscValue(obj.baseLink);
    if (!baseLink || !/action=OpenLayout/i.test(baseLink)) continue;

    const id = cleanRscValue(obj.id) ?? baseLink;
    if (seenKeys.has(id)) continue;
    seenKeys.add(id);

    const thLevel = Number(obj.thLevel ?? 0);
    if (!Number.isFinite(thLevel) || thLevel < 4) continue;

    const name = cleanRscValue(obj.name) ?? `TH${thLevel} Base`;
    const type = cleanRscValue(obj.type) ?? "";
    const imageUrl = cleanRscValue(obj.imageUrl) ?? cleanRscValue(obj.thumbnailUrl);
    const defenseRaw = cleanRscValue(obj.defenseLink);
    const ytRaw = cleanRscValue(obj.youtubeVideoId);

    let ytId: string | null = null;
    let hasExplicitDefenseLink = false;
    if (defenseRaw) {
      ytId = extractYoutubeId(defenseRaw);
      if (ytId) hasExplicitDefenseLink = true;
    }
    if (!ytId && ytRaw) {
      ytId = /^[A-Za-z0-9_-]{11}$/.test(ytRaw) ? ytRaw : extractYoutubeId(ytRaw);
    }

    const tags = Array.isArray(obj.tags) ? obj.tags.map((t) => String(t)).filter(Boolean) : [];
    const createdRaw = cleanRscValue(obj.createdAt)?.replace(/^\$D/, "") ?? "";
    const publishedAt = parseIsoEpochSec(createdRaw);

    results.push({
      id,
      name,
      thLevel,
      type,
      baseLink,
      imageUrl,
      ytId,
      hasExplicitDefenseLink,
      tags,
      publishedAt,
    });
  }
  return results;
}

export async function syncCocBaseDrop(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 24 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const isCron = options.mode === "cron";
  const routes = isCron
    ? ["https://cocbasedrop.com/browse", "https://cocbasedrop.com/pro-bases/trending"]
    : [
        "https://cocbasedrop.com/browse",
        "https://cocbasedrop.com/pro-bases/trending",
        "https://cocbasedrop.com/pro-bases/most-searched",
        "https://cocbasedrop.com/pro-bases/high-trophy",
        "https://cocbasedrop.com/pro-bases/tournament",
      ];
  const existingR2Map = await loadExistingBaseR2Keys(db, "cocbasedrop");
  const oembedCache = new Map<string, YoutubeOEmbedResult>();
  const seenLayoutIds = new Set<string>();
  const collected: ParsedCocBaseDropEntry[] = [];

  for (const routeUrl of routes) {
    try {
      const res = await fetchImpl(routeUrl, {
        headers: {
          "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36",
          Accept: "text/html,application/xhtml+xml",
        },
        signal: AbortSignal.timeout(9000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const html = await res.text();
      for (const entry of parseCocBaseDropPayload(html)) {
        const parsedRef = parseBaseLinkOrCode(entry.baseLink);
        if (!parsedRef || !parsedRef.copyUrl) continue;
        if (entry.thLevel > 0 && parsedRef.thLevel > 0 && entry.thLevel !== parsedRef.thLevel) continue;
        if (options.th && parsedRef.thLevel !== options.th && entry.thLevel !== options.th) continue;
        if (options.region && parsedRef.region !== options.region) continue;
        if (seenLayoutIds.has(parsedRef.layoutId)) continue;
        seenLayoutIds.add(parsedRef.layoutId);
        collected.push(entry);
      }
    } catch {
      // Skip failing CocBaseDrop route and continue.
    }
  }

  // Prioritize entries with videos and missing R2 mirrors so manual runs backfill cleanly.
  collected.sort((a, b) => {
    const aRef = parseBaseLinkOrCode(a.baseLink);
    const bRef = parseBaseLinkOrCode(b.baseLink);
    const aHasR2 = existingR2Map.has(`cocbasedrop:${aRef?.layoutId ?? a.id}`) ? 1 : 0;
    const bHasR2 = existingR2Map.has(`cocbasedrop:${bRef?.layoutId ?? b.id}`) ? 1 : 0;
    if (aHasR2 !== bHasR2) return aHasR2 - bHasR2;
    return Number(Boolean(b.ytId)) - Number(Boolean(a.ytId));
  });

  const maxItems = options.limit ?? (options.mode === "cron" ? 30 : collected.length);
  let upserted = 0;

  for (const entry of collected.slice(0, maxItems)) {
    const parsedRef = parseBaseLinkOrCode(entry.baseLink);
    if (!parsedRef || !parsedRef.copyUrl) continue;
    if (entry.thLevel > 0 && parsedRef.thLevel > 0 && entry.thLevel !== parsedRef.thLevel) continue;

    const dedupKey = `cocbasedrop:${parsedRef.layoutId}`;
    const thLevel = parsedRef.thLevel || entry.thLevel;
    const imgThMatch = /\/bases\/th(\d{1,2})\//i.exec(entry.imageUrl ?? "");
    if (imgThMatch && Number(imgThMatch[1]) !== thLevel) continue;
    const nameThs = extractExplicitTownHalls(entry.name);
    if (nameThs.length > 0 && !nameThs.includes(thLevel)) continue;
    const category = mapBaseCategory(entry.type, `${entry.name} ${entry.tags.join(" ")}`);
    const { titleZh, tagsZh } = translateTitleAndTagsZh(
      entry.name,
      entry.tags,
      [],
      thLevel,
      "base",
      category,
    );

    let videoId: string | null = null;
    let videoAuthor: string | null = null;
    if (entry.ytId) {
      const check = await fetchYoutubeOEmbed(entry.ytId, fetchImpl, oembedCache);
      if (check.title && !isBaseVideoAligned(thLevel, check.title)) {
        continue;
      }
      const isAttackStrategyVideo = Boolean(
        check.title &&
          /\b(?:attack\s+strateg(?:y|ies)|army\s+link|spam\s+army|thrower\s+army|super\s+bowler\s+(?:meta|smash)|queen\s*charge|warden\s*walk|proving\s+th\d+\s+can\s+3-?star)\b/i.test(
            check.title,
          ),
      );
      const isGenuineBaseVideo =
        entry.hasExplicitDefenseLink ||
        (Boolean(
          check.title &&
            /\b(?:base|bases|layout|layouts|defen(?:se|ce|d))\b|防|阵|تصميم/i.test(check.title),
        ) &&
          !isAttackStrategyVideo);
      const isAutoScraped = /\/bases\/th\d+\/auto\//i.test(entry.imageUrl ?? "");
      if (isAutoScraped && check.status === "ok" && !isGenuineBaseVideo) {
        continue;
      }
      if (check.status !== "invalid" && isGenuineBaseVideo) {
        videoId = `yt:${entry.ytId}`;
        videoAuthor = check.authorName ?? null;
        await upsertVideo(db, {
          id: videoId,
          platform: "youtube",
          externalId: entry.ytId,
          title: check.title ?? entry.name,
          channelName: check.authorName ?? "YouTube Showcase",
          channelId: null,
          thumbnailUrl: `https://i.ytimg.com/vi/${entry.ytId}/hqdefault.jpg`,
          durationSec: null,
          lang: "en",
          thLevel,
          kind: "base",
          archetypeKey: category,
          publishedAt: entry.publishedAt,
        });
      }
    }

    const enrichedTags = enrichBaseTagsZh({
      category,
      titleEn: entry.name,
      titleZh,
      rawTags: tagsZh,
      village: parsedRef.village,
      thLevel,
      sourceName: "cocbasedrop",
      hasExactVideo: Boolean(videoId),
    });

    const cleanId = entry.id.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48);
    const existingR2 = existingR2Map.get(dedupKey) ?? null;
    const r2Key = existingR2
      ?? (entry.imageUrl
        ? await mirrorImageToR2(env, entry.imageUrl, `bases/cbd_${cleanId}.jpg`, fetchImpl, budget)
        : null);

    await upsertBaseLayout(db, {
      id: stableId("base", dedupKey),
      dedupKey,
      village: parsedRef.village,
      thLevel,
      region: parsedRef.region,
      category,
      tags: enrichedTags,
      titleZh,
      titleEn: entry.name,
      imageR2Key: r2Key,
      imageSourceUrl: entry.imageUrl,
      copyUrl: parsedRef.copyUrl,
      cnShortCode: parsedRef.cnShortCode,
      authorName: videoAuthor ?? "CocBaseDrop",
      sourceName: "cocbasedrop",
      sourceUrl: "https://cocbasedrop.com/browse",
      videoId,
      videoStartSec: 0,
      publishedAt: entry.publishedAt,
    });
    upserted += 1;
  }

  return upserted;
}

export interface ParsedBlueprintArmyEntry {
  title: string;
  copyUrl: string;
  ytId: string | null;
}

export function extractBlueprintArticleArmies(html: string, _articleUrl: string): ParsedBlueprintArmyEntry[] {
  const pageTitle = unescapeHtmlEntities(
    html.match(/<title>([\s\S]*?)<\/title>/i)?.[1]?.replace(/\s*[-–|]\s*Blueprint.*$/i, "").trim() ?? "",
  );

  // Narrow down to the main article section when available so header/footer promos aren't matched.
  const mainMatch = /<(?:main|article)\b[^>]*>([\s\S]*?)<\/(?:main|article)>/i.exec(html);
  const scopeHtml = mainMatch?.[1] && /action=CopyArmy/i.test(mainMatch[1]) ? mainMatch[1] : html;

  const videoMatches: Array<{ index: number; ytId: string }> = [];
  const ytRegex = /(?:https?:)?\/\/(?:www\.)?(?:youtube\.com\/(?:embed\/|watch\?v=)|youtu\.be\/)([A-Za-z0-9_-]{11})/gi;
  let ym: RegExpExecArray | null;
  while ((ym = ytRegex.exec(scopeHtml)) !== null) {
    if (ym[1]) videoMatches.push({ index: ym.index, ytId: ym[1] });
  }
  const uniqueYtIds = [...new Set(videoMatches.map((v) => v.ytId))];

  const headings: Array<{ index: number; text: string }> = [];
  const hdrRegex = /<h[23]\b[^>]*>([\s\S]*?)<\/h[23]>/gi;
  let hm: RegExpExecArray | null;
  while ((hm = hdrRegex.exec(scopeHtml)) !== null) {
    const clean = unescapeHtmlEntities((hm[1] ?? "").replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim());
    if (clean && !/watch next|subscribe|related|comment/i.test(clean)) {
      headings.push({ index: hm.index, text: clean });
    }
  }

  const results: ParsedBlueprintArmyEntry[] = [];
  const seenCopyUrls = new Set<string>();
  const copyRegex = /https:\/\/link\.clashofclans\.com\/[^\s<"'\])]+action=CopyArmy[^\s<"'\])]+/gi;
  let cm: RegExpExecArray | null;

  while ((cm = copyRegex.exec(scopeHtml)) !== null) {
    const cleanUrl = unescapeHtmlEntities(cm[0]);
    if (seenCopyUrls.has(cleanUrl)) continue;
    seenCopyUrls.add(cleanUrl);

    const precedingHeadings = headings.filter((h) => h.index < cm!.index);
    const lastHeading = precedingHeadings[precedingHeadings.length - 1];
    const sectionStart = lastHeading?.index ?? 0;
    const sectionTitle = lastHeading?.text;
    const title = sectionTitle && sectionTitle.length <= 90 ? sectionTitle : pageTitle || "Blueprint Attack";

    // Only attach a video if it sits in the SAME heading section (or if the entire article only has 1 copy link).
    const sectionVideos = videoMatches.filter((v) => v.index >= sectionStart && v.index < cm!.index);
    results.push({
      title,
      copyUrl: cleanUrl,
      ytId: sectionVideos[sectionVideos.length - 1]?.ytId ?? null,
    });
  }

  // If the entire article had only 1 copy link and 1 unique video, allow attaching that article video.
  if (results.length === 1 && results[0] && !results[0].ytId && uniqueYtIds.length === 1) {
    results[0].ytId = uniqueYtIds[0] ?? null;
  }

  return results;
}

const BLUEPRINT_FETCH_HEADERS: Record<string, string> = {
  "User-Agent":
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
  Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
  "Accept-Language": "en-US,en;q=0.9",
};

async function fetchBlueprint(
  url: string,
  fetchImpl: typeof fetch,
  timeoutMs = 9000,
): Promise<Response> {
  const attempt = () =>
    fetchImpl(url, {
      headers: BLUEPRINT_FETCH_HEADERS,
      signal: AbortSignal.timeout(timeoutMs),
    });

  let res: Response;
  try {
    res = await attempt();
  } catch {
    await new Promise((r) => setTimeout(r, 400));
    return await attempt();
  }

  if (res.status === 403 || res.status === 429 || res.status >= 500) {
    const delayMs = res.status === 429 ? 800 : 400;
    await res.body?.cancel().catch(() => {});
    await new Promise((r) => setTimeout(r, delayMs));
    return await attempt();
  }
  return res;
}

export async function syncBlueprintArmies(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const smRes = await fetchBlueprint("https://blueprintcoc.com/sitemap_articles_1.xml", fetchImpl, 9000);
  if (!smRes.ok) {
    await smRes.body?.cancel();
    throw new Error(`Blueprint sitemap HTTP ${smRes.status}`);
  }
  const smXml = await smRes.text();
  const entries = [...smXml.matchAll(/<url>\s*<loc>([^<]+)<\/loc>(?:\s*<lastmod>([^<]+)<\/lastmod>)?/g)]
    .map((m) => ({ loc: m[1]?.trim() ?? "", lastmod: m[2]?.trim() ?? "" }))
    .filter((e) => {
      if (!e.lastmod || e.lastmod < "2026-01-01") return false;
      if (!/attack|army|strateg|armies/i.test(e.loc)) return false;
      if (/clan-capital|hero-skins|equipment|pet|upgrade|cosmetics/i.test(e.loc)) return false;
      if (options.th && !new RegExp(`town-hall-${options.th}|th${options.th}`, "i").test(e.loc)) return false;
      return true;
    })
    .sort((a, b) => b.lastmod.localeCompare(a.lastmod));

  const maxArticles = options.limit ?? (options.mode === "cron" ? 4 : 18);
  const page = Math.max(1, options.page ?? 1);
  const start = (page - 1) * maxArticles;
  const picked = entries.slice(start, start + maxArticles);
  const oembedCache = new Map<string, YoutubeOEmbedResult>();
  let upserted = 0;
  let fetchedOkCount = 0;
  let lastHttpStatus: number | null = null;

  for (const article of picked) {
    try {
      const res = await fetchBlueprint(article.loc, fetchImpl, 8000);
      if (!res.ok) {
        lastHttpStatus = res.status;
        await res.body?.cancel();
        continue;
      }
      fetchedOkCount += 1;
      const html = await res.text();
      const armies = extractBlueprintArticleArmies(html, article.loc);
      if (armies.length === 0) continue;

      const urlThMatch = /(?:town-hall-|th)(\d{1,2})/i.exec(article.loc);
      const fallbackTh = urlThMatch?.[1] ? Number(urlThMatch[1]) : 17;
      const slug = article.loc.split("/").pop() || stableId("bp", article.loc);
      const publishedAt = parseIsoEpochSec(article.lastmod);

      for (let idx = 0; idx < armies.length; idx += 1) {
        const item = armies[idx]!;
        const parsedArmy = parseCopyArmyUrl(item.copyUrl);
        if (!parsedArmy) continue;

        const titleThMatch = /\bTH\s*(\d{1,2})\b/i.exec(item.title);
        const thLevel = titleThMatch?.[1] ? Number(titleThMatch[1]) : fallbackTh;

        const { titleZh, tagsZh } = translateTitleAndTagsZh(
          item.title,
          ["Blueprint"],
          parsedArmy.coreUnits,
          thLevel,
          "army",
        );

        let videoId: string | null = null;
        if (item.ytId) {
          const check = await fetchYoutubeOEmbed(item.ytId, fetchImpl, oembedCache);
          if (check.status !== "invalid") {
            const candidateTitle = check.title ?? item.title;
            const aligned = isArmyVideoAligned(
              {
                thLevel,
                titleEn: item.title,
                titleZh,
                coreUnits: parsedArmy.coreUnits,
                parsedArmy,
                sourceName: "blueprint",
              },
              {
                title: candidateTitle,
                startSec: 0,
              },
            );
            if (aligned) {
              videoId = `yt:${item.ytId}`;
              await upsertVideo(db, {
                id: videoId,
                platform: "youtube",
                externalId: item.ytId,
                title: candidateTitle,
                channelName: check.authorName ?? "Blueprint CoC",
                channelId: null,
                thumbnailUrl: `https://i.ytimg.com/vi/${item.ytId}/hqdefault.jpg`,
                durationSec: null,
                lang: "en",
                thLevel,
                kind: "army",
                archetypeKey: parsedArmy.archetypeKey,
                publishedAt,
              });
            }
          }
        }
        const scenario = parsedArmy.style === "farming" ? "farming" : "war";
        const difficulty = inferDifficulty(parsedArmy.style, parsedArmy.housingSpace);
        const enrichedTags = enrichArmyTagsZh({
          parsed: parsedArmy,
          titleEn: item.title,
          rawTags: tagsZh,
          thLevel,
          style: parsedArmy.style,
          scenario,
          difficulty,
          sourceName: "blueprint",
          hasExactVideo: Boolean(videoId),
        });
        const summaryZh = buildArmySummaryZh(parsedArmy, thLevel);
        const dedupKey = `blueprint:${slug}:${idx + 1}`;
        await upsertArmyComp(db, {
          id: stableId("army", dedupKey),
          dedupKey,
          thLevel,
          region: "both",
          style: parsedArmy.style,
          scenario,
          difficulty,
          tags: enrichedTags,
          coreUnits: parsedArmy.coreUnits,
          titleZh,
          titleEn: item.title,
          summaryZh,
          summaryEn: "",
          copyUrl: item.copyUrl,
          parsedArmyJson: JSON.stringify(parsedArmy),
          housingSpace: parsedArmy.housingSpace,
          authorName: "Blueprint CoC",
          sourceName: "blueprint",
          sourceUrl: article.loc,
          videoId,
          videoStartSec: 0,
          upvotes: 25,
          publishedAt,
        });
        upserted += 1;
      }
    } catch {
      // Skip failing article and continue.
    }
  }

  if (picked.length > 0 && fetchedOkCount === 0 && lastHttpStatus !== null) {
    throw new Error(`Blueprint articles blocked (HTTP ${lastHttpStatus})`);
  }

  return upserted;
}

export interface ParsedBlueprintBaseEntry {
  title: string;
  copyUrl: string;
  ytId: string | null;
  imageUrl: string | null;
}

const BP_NON_BASE_IMG_RE =
  /(?:logo|blue-pack|base-pack|pack-web|pack-square|gold-pass|master-class|bp-le-|thumbnail|header|banner|avatar|icon|sccc|sphere|240x240|480x480|_10x\.)/i;

function normalizeBlueprintImgSrc(rawSrc: string): string {
  const trimmed = unescapeHtmlEntities(rawSrc).trim();
  if (trimmed.startsWith("//")) return `https:${trimmed}`;
  return trimmed;
}

function scoreBlueprintOverheadImg(alt: string, src: string): number {
  const text = `${alt} ${src}`;
  if (/\bscout\b/i.test(text)) return 3;
  if (!/\b(?:trap|skeleton)\b/i.test(text)) return 2;
  if (/\btrap\b/i.test(text)) return 1;
  return 0;
}

export function extractBlueprintArticleBases(html: string, _articleUrl: string): ParsedBlueprintBaseEntry[] {
  const pageTitle = unescapeHtmlEntities(
    html.match(/<title>([\s\S]*?)<\/title>/i)?.[1]?.replace(/\s*[-–|]\s*Blueprint.*$/i, "").trim() ?? "",
  );

  const mainMatch = /<(?:main|article)\b[^>]*>([\s\S]*?)<\/(?:main|article)>/i.exec(html);
  const rawScopeHtml = mainMatch?.[1] && /action=OpenLayout/i.test(mainMatch[1]) ? mainMatch[1] : html;
  const scopeHtml = rawScopeHtml
    .replace(/<script\b[^>]*>[\s\S]*?<\/script>/gi, " ")
    .replace(/<style\b[^>]*>[\s\S]*?<\/style>/gi, " ");

  const videoMatches: Array<{ index: number; ytId: string }> = [];
  const ytRegex = /(?:https?:)?\/\/(?:www\.)?(?:youtube\.com\/(?:embed\/|watch\?v=)|youtu\.be\/)([A-Za-z0-9_-]{11})/gi;
  let ym: RegExpExecArray | null;
  while ((ym = ytRegex.exec(scopeHtml)) !== null) {
    if (ym[1]) videoMatches.push({ index: ym.index, ytId: ym[1] });
  }
  const uniqueYtIds = [...new Set(videoMatches.map((v) => v.ytId))];

  const imgCandidates: Array<{ index: number; src: string; alt: string }> = [];
  const imgRegex = /<img\b[^>]*>/gi;
  let im: RegExpExecArray | null;
  while ((im = imgRegex.exec(scopeHtml)) !== null) {
    const tag = im[0];
    const srcMatch = tag.match(/\bsrc=["']([^"']+)["']/i);
    if (!srcMatch?.[1]) continue;
    const src = normalizeBlueprintImgSrc(srcMatch[1]);
    if (!src.startsWith("https://")) continue;
    if (!/(?:cdn\.shopify\.com\/s\/files\/|\/cdn\/shop\/files\/)/i.test(src)) continue;
    if (/\/cdn\/shop\/articles\/|ytimg\.com|youtube\.com/i.test(src)) continue;
    const alt = unescapeHtmlEntities(tag.match(/\balt=["']([^"']*)["']/i)?.[1] ?? "");
    if (BP_NON_BASE_IMG_RE.test(src) || BP_NON_BASE_IMG_RE.test(alt)) continue;
    imgCandidates.push({ index: im.index, src, alt });
  }

  const headings: Array<{ index: number; text: string }> = [];
  const hdrRegex = /<h[23]\b[^>]*>([\s\S]*?)<\/h[23]>/gi;
  let hm: RegExpExecArray | null;
  while ((hm = hdrRegex.exec(scopeHtml)) !== null) {
    const clean = unescapeHtmlEntities((hm[1] ?? "").replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim());
    if (clean && !/watch next|subscribe|related|comment/i.test(clean)) {
      headings.push({ index: hm.index, text: clean });
    }
  }

  const linkMatches: Array<{ index: number; end: number; cleanUrl: string; rawTag: string; isAnchor: boolean }> = [];
  const openRegex = /<a\b[^>]*href=["'](https:\/\/link\.clashofclans\.com\/[^"']*action=OpenLayout[^"']*)["'][^>]*>|https:\/\/link\.clashofclans\.com\/[^\s<"'\])]+action=OpenLayout[^\s<"'\])]+/gi;
  let om: RegExpExecArray | null;
  while ((om = openRegex.exec(scopeHtml)) !== null) {
    const rawUrl = om[1] ?? om[0];
    linkMatches.push({
      index: om.index,
      end: om.index + om[0].length,
      cleanUrl: unescapeHtmlEntities(rawUrl),
      rawTag: om[0],
      isAnchor: Boolean(om[1]),
    });
  }

  const orderedEntries: ParsedBlueprintBaseEntry[] = [];
  const entryByUrl = new Map<string, ParsedBlueprintBaseEntry>();
  const usedImgIndices = new Set<number>();
  let prevLinkEnd = 0;

  for (let i = 0; i < linkMatches.length; i += 1) {
    const match = linkMatches[i]!;
    const existing = entryByUrl.get(match.cleanUrl);
    if (existing && existing.imageUrl) {
      prevLinkEnd = match.end;
      continue;
    }

    const precedingSectionHeading = [...headings]
      .reverse()
      .find((h) => h.index < match.index && !/\b(?:copy|base)\b[\s\S]{0,25}\blink\b/i.test(h.text));
    const minImgIndex = Math.max(prevLinkEnd, precedingSectionHeading?.index ?? 0, match.index - 2500);
    let imageUrl: string | null = null;
    for (let j = imgCandidates.length - 1; j >= 0; j -= 1) {
      const cand = imgCandidates[j]!;
      if (cand.index < minImgIndex) break;
      if (
        cand.index < match.index &&
        !usedImgIndices.has(cand.index) &&
        !/\b(?:defense|defending|hit\s*\d+|replay)\b/i.test(`${cand.alt} ${cand.src}`)
      ) {
        usedImgIndices.add(cand.index);
        imageUrl = cand.src;
        break;
      }
    }

    if (!imageUrl) {
      let nextDistinctLinkStart = scopeHtml.length;
      for (let k = i + 1; k < linkMatches.length; k += 1) {
        if (linkMatches[k]!.cleanUrl !== match.cleanUrl) {
          nextDistinctLinkStart = linkMatches[k]!.index;
          break;
        }
      }
      const nextHeadingStart = headings.find((h) => h.index > match.end)?.index ?? scopeHtml.length;
      const maxImgIndex = Math.min(nextDistinctLinkStart, nextHeadingStart, match.end + 1800);
      const forwardCandidates = imgCandidates.filter(
        (cand) => cand.index > match.end && cand.index < maxImgIndex && !usedImgIndices.has(cand.index),
      );
      if (forwardCandidates.length > 0) {
        const overhead = forwardCandidates.filter(
          (cand) => !/\b(?:defense|hit\s*\d+|replay)\b/i.test(`${cand.alt} ${cand.src}`),
        );
        const pool = overhead.length > 0 ? overhead : forwardCandidates;
        pool.sort((a, b) => {
          const scoreDiff = scoreBlueprintOverheadImg(b.alt, b.src) - scoreBlueprintOverheadImg(a.alt, a.src);
          return scoreDiff !== 0 ? scoreDiff : a.index - b.index;
        });
        const best = pool[0]!;
        usedImgIndices.add(best.index);
        imageUrl = best.src;
      }
    }

    prevLinkEnd = match.end;

    const precedingVideos = videoMatches.filter((v) => v.index < match.index);
    let ytId: string | null = null;
    if (precedingVideos.length > 0) {
      ytId = precedingVideos[precedingVideos.length - 1]?.ytId ?? null;
    } else if (uniqueYtIds.length === 1) {
      ytId = uniqueYtIds[0] ?? null;
    }

    const anchorTitle = match.isAnchor
      ? unescapeHtmlEntities(match.rawTag.match(/title=["']([^"']+)["']/i)?.[1] ?? "")
      : "";
    const precedingHeadings = headings.filter((h) => h.index < match.index);
    const sectionTitle = precedingHeadings[precedingHeadings.length - 1]?.text;
    const chosenHeading = sectionTitle && sectionTitle.length <= 90 ? sectionTitle : pageTitle || "Blueprint Pro Base";
    const title =
      anchorTitle && anchorTitle.length <= 80 && !/^base link\b/i.test(anchorTitle)
        ? anchorTitle
        : chosenHeading;

    if (existing) {
      if (imageUrl) {
        existing.imageUrl = imageUrl;
        if (!existing.ytId && ytId) existing.ytId = ytId;
        const genericFallback = pageTitle || "Blueprint Pro Base";
        if (existing.title === genericFallback && title !== genericFallback) {
          existing.title = title;
        }
      }
    } else {
      const entry: ParsedBlueprintBaseEntry = {
        title,
        copyUrl: match.cleanUrl,
        ytId,
        imageUrl,
      };
      orderedEntries.push(entry);
      entryByUrl.set(match.cleanUrl, entry);
    }
  }

  return orderedEntries;
}

export async function syncBlueprintBases(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 18 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const smRes = await fetchBlueprint("https://blueprintcoc.com/sitemap_articles_1.xml", fetchImpl, 9000);
  if (!smRes.ok) {
    await smRes.body?.cancel();
    throw new Error(`Blueprint sitemap HTTP ${smRes.status}`);
  }
  const smXml = await smRes.text();
  const entries = [...smXml.matchAll(/<url>\s*<loc>([^<]+)<\/loc>(?:\s*<lastmod>([^<]+)<\/lastmod>)?/g)]
    .map((m) => ({ loc: m[1]?.trim() ?? "", lastmod: m[2]?.trim() ?? "" }))
    .filter((e) => {
      if (!e.lastmod || e.lastmod < "2026-01-01") return false;
      if (!/\/blogs\/(?:coc-base-layouts|town-hall-\d+|coc-legend-league)\//i.test(e.loc)) return false;
      if (!/base|layout/i.test(e.loc)) return false;
      if (/clan-capital|pack|pre-order|limited-edition|blue-packs|essential-packs|exclusive-packs/i.test(e.loc)) {
        return false;
      }
      if (options.th && !new RegExp(`town-hall-${options.th}|th${options.th}|every-th`, "i").test(e.loc)) return false;
      return true;
    })
    .sort((a, b) => b.lastmod.localeCompare(a.lastmod));

  const maxArticles = options.limit ?? (options.mode === "cron" ? 6 : 10);
  const page = Math.max(1, options.page ?? 1);
  const start = (page - 1) * maxArticles;
  const picked = entries.slice(start, start + maxArticles);
  const existingR2Map = await loadExistingBaseR2Keys(db, "blueprint");
  const oembedCache = new Map<string, YoutubeOEmbedResult>();
  let upserted = 0;
  let fetchedOkCount = 0;
  let lastHttpStatus: number | null = null;

  for (const article of picked) {
    try {
      const res = await fetchBlueprint(article.loc, fetchImpl, 9000);
      if (!res.ok) {
        lastHttpStatus = res.status;
        await res.body?.cancel();
        continue;
      }
      fetchedOkCount += 1;
      const html = await res.text();
      const bases = extractBlueprintArticleBases(html, article.loc);
      if (bases.length === 0) continue;

      const publishedAt = parseIsoEpochSec(article.lastmod);
      for (let idx = 0; idx < bases.length; idx += 1) {
        const item = bases[idx]!;
        // Hard gate: never store Blueprint layouts without a real overhead base screenshot.
        if (!item.imageUrl) continue;

        const parsedBase = parseBaseLinkOrCode(item.copyUrl);
        if (!parsedBase || !parsedBase.copyUrl) continue;
        if (options.th && parsedBase.thLevel !== options.th) continue;
        if (options.village && parsedBase.village !== options.village) continue;
        if (options.region && parsedBase.region !== options.region) continue;

        const thLevel = parsedBase.thLevel || 17;
        const category =
          parsedBase.village === "builder"
            ? "builder"
            : mapBaseCategory(article.loc, item.title);

        let videoId: string | null = null;
        let videoAuthor: string | null = null;
        if (item.ytId) {
          const check = await fetchYoutubeOEmbed(item.ytId, fetchImpl, oembedCache);
          if (check.status !== "invalid" && isBaseVideoAligned(thLevel, check.title ?? item.title)) {
            videoId = `yt:${item.ytId}`;
            videoAuthor = check.authorName ?? "Blueprint CoC";
            await upsertVideo(db, {
              id: videoId,
              platform: "youtube",
              externalId: item.ytId,
              title: check.title ?? item.title,
              channelName: videoAuthor,
              channelId: null,
              thumbnailUrl: `https://i.ytimg.com/vi/${item.ytId}/hqdefault.jpg`,
              durationSec: null,
              lang: "en",
              thLevel,
              kind: "base",
              archetypeKey: category,
              publishedAt,
            });
          }
        }

        const dedupKey = `blueprint_base:${parsedBase.layoutId}`;
        const rawExistingR2 = existingR2Map.get(dedupKey) ?? null;
        const existingR2 = rawExistingR2 && !rawExistingR2.startsWith("videos/") ? rawExistingR2 : null;
        const targetR2Key = `bases/${stableId("bp", parsedBase.layoutId)}.jpg`;
        const r2Key = existingR2 ?? (await mirrorImageToR2(env, item.imageUrl, targetR2Key, fetchImpl, budget));

        const titleEn = `${item.title.slice(0, 68)} #${idx + 1}`;
        const { titleZh, tagsZh } = translateTitleAndTagsZh(titleEn, [category], [], thLevel, "base", category);
        const enrichedTags = enrichBaseTagsZh({
          category,
          titleEn,
          titleZh,
          rawTags: tagsZh,
          village: parsedBase.village,
          thLevel,
          sourceName: "blueprint",
          hasExactVideo: Boolean(videoId),
        });

        await upsertBaseLayout(db, {
          id: stableId("base", dedupKey),
          dedupKey,
          village: parsedBase.village,
          thLevel,
          region: parsedBase.region,
          category,
          tags: enrichedTags,
          titleZh,
          titleEn,
          imageR2Key: r2Key,
          imageSourceUrl: item.imageUrl,
          copyUrl: parsedBase.copyUrl,
          cnShortCode: parsedBase.cnShortCode,
          authorName: videoAuthor ?? "Blueprint CoC",
          sourceName: "blueprint",
          sourceUrl: article.loc,
          videoId,
          videoStartSec: 0,
          publishedAt,
        });
        upserted += 1;
      }
      if (options.mode === "cron" && !options.limit && (upserted >= 6 || budget.remaining <= 0)) {
        break;
      }
    } catch {
      // Skip failing article and continue.
    }
  }

  if (picked.length > 0 && fetchedOkCount === 0 && lastHttpStatus !== null) {
    throw new Error(`Blueprint articles blocked (HTTP ${lastHttpStatus})`);
  }

  return upserted;
}

export async function syncYoutubeRss(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 18 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const maxEntriesPerChannel = options.limit ?? (options.mode === "cron" ? 5 : 15);
  const channelsToSync =
    options.mode === "cron" && options.source !== "youtube"
      ? (() => {
          const half = Math.ceil(YOUTUBE_CHANNELS.length / 2);
          const slot = Math.floor(Date.now() / (4 * 3600 * 1000)) % 2;
          return slot === 0 ? YOUTUBE_CHANNELS.slice(0, half) : YOUTUBE_CHANNELS.slice(half);
        })()
      : YOUTUBE_CHANNELS;
  let upserted = 0;

  for (const ch of channelsToSync) {
    try {
      const rssUrl = `https://www.youtube.com/feeds/videos.xml?channel_id=${ch.id}`;
      const res = await fetchImpl(rssUrl, {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const xml = await res.text();
      const entries = [...xml.matchAll(/<entry>([\s\S]*?)<\/entry>/g)].slice(0, maxEntriesPerChannel);

      for (const entryMatch of entries) {
        const entryXml = entryMatch[1] ?? "";
        const ytId = entryXml.match(/<yt:videoId>([^<]+)<\/yt:videoId>/)?.[1]?.trim();
        const title = unescapeHtmlEntities(entryXml.match(/<title>([\s\S]*?)<\/title>/)?.[1] ?? "");
        const published = entryXml.match(/<published>([^<]+)<\/published>/)?.[1]?.trim();
        const desc = unescapeHtmlEntities(
          entryXml.match(/<media:description>([\s\S]*?)<\/media:description>/)?.[1] ?? "",
        );
        if (!ytId || !title) continue;

        const publishedAt = parseIsoEpochSec(published);
        if (publishedAt < FRESHNESS_MIN_EPOCH_SEC) continue;

        const videoMeta = inferYoutubeVideoMeta(title, desc);
        const videoDbId = `yt:${ytId}`;
        const thumbUrl = `https://i.ytimg.com/vi/${ytId}/hqdefault.jpg`;

        await upsertVideo(db, {
          id: videoDbId,
          platform: "youtube",
          externalId: ytId,
          title,
          channelName: ch.name,
          channelId: ch.id,
          thumbnailUrl: thumbUrl,
          durationSec: null,
          lang: ch.lang as "en" | "zh",
          thLevel: videoMeta.thLevel,
          kind: videoMeta.kind,
          archetypeKey: videoMeta.archetypeKey,
          publishedAt,
        });
        upserted += 1;

        const isBaseShowcaseVideo = /base|layout|防|阵/i.test(title);
        const linkRegex = /https:\/\/link\.clashofclans\.com\/[^\s<"'\])]+/gi;
        let linkMatch: RegExpExecArray | null;
        let baseIdx = 0;
        let armyIdx = 0;

        while ((linkMatch = linkRegex.exec(desc)) !== null) {
          const cleanLink = unescapeHtmlEntities(linkMatch[0]);

          if (/action=openlayout/i.test(cleanLink)) {
            if (!isBaseShowcaseVideo) continue;
            const parsedBase = parseBaseLinkOrCode(cleanLink);
            if (!parsedBase || !parsedBase.copyUrl) continue;
            baseIdx += 1;
            if (baseIdx > 10) continue;
            const startSec = findNearestChapterTimestamp(desc, linkMatch.index, baseIdx, "base");

            // Never create thumbnail-only base_layouts rows from YouTube RSS; only attach exact videos onto existing real-screenshot layouts.
            const idToken = parsedBase.layoutId.split(":").pop()?.trim() ?? "";
            if (idToken.length >= 16) {
              await db
                .prepare(
                  `UPDATE base_layouts
                   SET video_id = ?, video_start_sec = ?
                   WHERE status = 'active'
                     AND (video_id IS NULL OR video_id = '')
                     AND copy_url LIKE ?`,
                )
                .bind(videoDbId, startSec, `%${idToken}%`)
                .run();
            }
          } else if (/action=copyarmy/i.test(cleanLink)) {
            const parsedArmy = parseCopyArmyUrl(cleanLink);
            if (!parsedArmy) continue;
            armyIdx += 1;
            if (armyIdx > 8) continue;
            const startSec = findNearestChapterTimestamp(desc, linkMatch.index, armyIdx, "army");

            const thLevel = videoMeta.thLevel ?? 17;
            const titleEn = armyIdx === 1 ? title.slice(0, 72) : `${title.slice(0, 62)} #${armyIdx}`;
            const { titleZh, tagsZh } = translateTitleAndTagsZh(titleEn, [], parsedArmy.coreUnits, thLevel, "army");
            const scenario = parsedArmy.style === "farming" ? "farming" : "war";
            const difficulty = inferDifficulty(parsedArmy.style, parsedArmy.housingSpace);
            const enrichedTags = enrichArmyTagsZh({
              parsed: parsedArmy,
              titleEn,
              rawTags: tagsZh,
              thLevel,
              style: parsedArmy.style,
              scenario,
              difficulty,
              sourceName: "youtube",
              hasExactVideo: true,
            });
            const summaryZh = buildArmySummaryZh(parsedArmy, thLevel);
            const dedupKey = `yt_army:${ytId}:${armyIdx}`;

            await upsertArmyComp(db, {
              id: stableId("army", dedupKey),
              dedupKey,
              thLevel,
              region: "both",
              style: parsedArmy.style,
              scenario,
              difficulty,
              tags: enrichedTags,
              coreUnits: parsedArmy.coreUnits,
              titleZh,
              titleEn,
              summaryZh,
              summaryEn: title,
              copyUrl: cleanLink,
              parsedArmyJson: JSON.stringify(parsedArmy),
              housingSpace: parsedArmy.housingSpace,
              authorName: ch.name,
              sourceName: "youtube",
              sourceUrl: `https://www.youtube.com/watch?v=${ytId}`,
              videoId: videoDbId,
              videoStartSec: startSec,
              upvotes: 10,
              publishedAt,
            });
            upserted += 1;
          }
        }
      }
    } catch {
      // Skip failing channel RSS and continue.
    }
  }
  return upserted;
}

export interface ParsedClashlyEntry {
  id: string;
  imageUrl: string | null;
  shareUrl: string;
  hall: string;
  baseTag: string;
  tags: string[];
  weekDownloads: number;
  createdAtSec: number;
  refreshedAtSec: number;
  authorName: string;
}

export function parseClashlyPayload(html: string): ParsedClashlyEntry[] {
  const chunks = [...html.matchAll(/self\.__next_f\.push\(\[1,"((?:[^"\\]|\\.)*)"\]\)/g)]
    .map((m) => {
      try {
        return JSON.parse(`"${m[1]}"`) as string;
      } catch {
        return "";
      }
    })
    .filter(Boolean)
    .join("\n");

  const searchText = chunks.includes("OpenLayout") ? chunks : html.replace(/\\"/g, '"');
  const results: ParsedClashlyEntry[] = [];
  const seenIds = new Set<string>();
  const anchorRegex = /"shareUrl":"(https:\/\/link\.clashofclans\.com[^"]+)"/g;
  let m: RegExpExecArray | null;

  while ((m = anchorRegex.exec(searchText)) !== null) {
    const obj = extractBalancedJsonObject(searchText, m.index);
    if (!obj) continue;
    const shareUrl = cleanRscValue(obj.shareUrl);
    if (!shareUrl || !/action=OpenLayout/i.test(shareUrl)) continue;

    const id = cleanRscValue(obj.id) ?? shareUrl;
    if (seenIds.has(id)) continue;
    seenIds.add(id);

    const imageUrl = cleanRscValue(obj.imageUrl);
    const hall = cleanRscValue(obj.hall) ?? "";
    const baseTag = cleanRscValue(obj.baseTag) ?? "";
    const defenseTags = Array.isArray(obj.defenseTags) ? obj.defenseTags.map((t) => String(t)).filter(Boolean) : [];
    const structuralTags = Array.isArray(obj.structuralTags)
      ? obj.structuralTags.map((t) => String(t)).filter(Boolean)
      : [];
    const tags = [...new Set([...defenseTags, ...structuralTags])];
    const weekDownloads = Number(obj.weekDownloads ?? 0) || 0;
    const createdRaw = cleanRscValue(obj.createdAt)?.replace(/^\$D/, "") ?? "";
    const refreshedRaw = cleanRscValue(obj.refreshedAt)?.replace(/^\$D/, "") ?? "";
    const createdAtSec = createdRaw ? parseIsoEpochSec(createdRaw) : 0;
    const refreshedAtSec = refreshedRaw ? parseIsoEpochSec(refreshedRaw) : createdAtSec;
    const authorObj = obj.author as { name?: unknown } | null | undefined;
    const authorName = cleanRscValue(authorObj?.name) ?? "Clashly Community";

    results.push({
      id,
      imageUrl,
      shareUrl,
      hall,
      baseTag,
      tags,
      weekDownloads,
      createdAtSec,
      refreshedAtSec,
      authorName,
    });
  }
  return results;
}

export async function syncClashlyBases(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 24 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const isCron = options.mode === "cron";
  const routes: string[] = [];
  if (options.village === "builder") {
    const bhList = options.th ? [options.th] : [10, 9, 8, 7, 6, 5, 4];
    for (const bh of bhList) routes.push(`https://clashly.app/bases/bh${bh}`);
  } else if (options.th) {
    routes.push(`https://clashly.app/bases/th${options.th}`);
    if (options.th >= 17) {
      for (const cat of ["war", "cwl", "trophy", "farming", "legend", "hybrid"]) {
        routes.push(`https://clashly.app/bases/th${options.th}/${cat}`);
      }
    }
  } else if (options.village === "home") {
    for (const th of [19, 18, 17, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4]) {
      routes.push(`https://clashly.app/bases/th${th}`);
    }
  } else if (isCron) {
    const cronSlots: string[][] = [
      ["th19", "th18", "th17", "bh10"],
      ["th19", "th16", "th15", "th14", "bh9"],
      ["th19", "th18", "th13", "th12", "th11", "bh8"],
      ["th10", "th9", "th8", "th7", "bh7"],
      ["th6", "th5", "th4", "bh6", "bh5", "bh4"],
    ];
    const slot = Math.floor(Date.now() / (4 * 3600 * 1000)) % cronSlots.length;
    for (const hall of cronSlots[slot] ?? cronSlots[0]!) {
      routes.push(`https://clashly.app/bases/${hall}`);
    }
  } else {
    routes.push(
      "https://clashly.app/bases/th19",
      "https://clashly.app/bases/th18",
      "https://clashly.app/bases/th17",
      "https://clashly.app/bases/bh10",
    );
  }

  const existingR2Map = await loadExistingBaseR2Keys(db, "clashly");
  const collected: Array<{
    entry: ParsedClashlyEntry;
    parsedRef: NonNullable<ReturnType<typeof parseBaseLinkOrCode>>;
    dedupKey: string;
    publishedAt: number;
    hasR2: boolean;
  }> = [];
  const seenLayoutIds = new Set<string>();

  const collectFromHtml = (html: string) => {
    for (const entry of parseClashlyPayload(html)) {
      const parsedRef = parseBaseLinkOrCode(entry.shareUrl);
      if (!parsedRef || !parsedRef.copyUrl) continue;
      if (options.village && parsedRef.village !== options.village) continue;
      if (options.th && parsedRef.thLevel !== options.th) continue;
      if (options.region && parsedRef.region !== options.region) continue;
      if (seenLayoutIds.has(parsedRef.layoutId)) continue;

      const isBuilder = parsedRef.village === "builder";
      const isLowTh = parsedRef.thLevel >= 1 && parsedRef.thLevel <= 9;
      const isFresh2026 = isBuilder || isLowTh
        ? entry.refreshedAtSec >= FRESHNESS_MIN_EPOCH_SEC || entry.createdAtSec >= FRESHNESS_MIN_EPOCH_SEC
        : entry.createdAtSec >= FRESHNESS_MIN_EPOCH_SEC ||
          (entry.refreshedAtSec >= FRESHNESS_MIN_EPOCH_SEC && entry.weekDownloads >= 20);
      if (!isFresh2026) continue;

      const publishedAt = isLowTh
        ? Math.max(entry.createdAtSec, entry.refreshedAtSec)
        : entry.createdAtSec >= FRESHNESS_MIN_EPOCH_SEC
          ? entry.createdAtSec
          : entry.refreshedAtSec;
      const dedupKey = `clashly:${parsedRef.layoutId}`;
      seenLayoutIds.add(parsedRef.layoutId);
      collected.push({
        entry,
        parsedRef,
        dedupKey,
        publishedAt,
        hasR2: existingR2Map.has(dedupKey),
      });
    }
  };

  if (options.prefetchedHtml && options.prefetchedHtml.length > 0) {
    for (const html of options.prefetchedHtml) {
      collectFromHtml(html);
    }
  } else {
    let fetchedOkCount = 0;
    let lastHttpStatus: number | null = null;
    for (const routeUrl of routes) {
      try {
        const res = await fetchImpl(routeUrl, {
          headers: {
            "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36",
            Accept: "text/html,application/xhtml+xml",
            "Accept-Language": "en-US,en;q=0.9",
          },
          signal: AbortSignal.timeout(9000),
        });
        if (!res.ok) {
          lastHttpStatus = res.status;
          await res.body?.cancel();
          continue;
        }
        fetchedOkCount += 1;
        const html = await res.text();
        collectFromHtml(html);
      } catch {
        // Skip failing Clashly route.
      }
    }
    if (routes.length > 0 && fetchedOkCount === 0 && lastHttpStatus !== null) {
      throw new Error(`Clashly routes blocked (HTTP ${lastHttpStatus})`);
    }
  }

  const pageSize = options.limit ?? (isCron ? 16 : 30);
  const page = Math.max(1, options.page ?? 1);
  if (!options.page) {
    collected.sort((a, b) => {
      if (a.hasR2 !== b.hasR2) return Number(a.hasR2) - Number(b.hasR2);
      return b.publishedAt - a.publishedAt;
    });
  } else {
    collected.sort((a, b) => b.publishedAt - a.publishedAt);
  }
  const start = (page - 1) * pageSize;
  const picked = collected.slice(start, start + pageSize);

  const mirrorTasks: Array<{ dedupKey: string; imageUrl: string; r2Key: string }> = [];
  for (const item of picked) {
    if (existingR2Map.has(item.dedupKey) || !item.entry.imageUrl) continue;
    const cleanId = item.entry.id.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48);
    mirrorTasks.push({
      dedupKey: item.dedupKey,
      imageUrl: item.entry.imageUrl,
      r2Key: `bases/clashly_${cleanId}.jpg`,
    });
  }
  const mirroredMap = await mirrorImagesInParallel(
    env,
    mirrorTasks,
    fetchImpl,
    budget,
    isCron ? 10 : 16,
  );

  const stmts: D1PreparedStatement[] = [];
  for (const item of picked) {
    const { entry, parsedRef, dedupKey, publishedAt } = item;
    const thLevel = parsedRef.thLevel || Number(entry.hall.replace(/^(?:th|bh)/i, "")) || 17;
    const category =
      parsedRef.village === "builder" ? "builder" : mapBaseCategory(entry.baseTag, entry.tags.join(" "));
    const titleEn =
      parsedRef.village === "builder"
        ? `BH${thLevel} Builder ${entry.baseTag || "Battle"} Base`
        : `TH${thLevel} ${entry.baseTag ? `${entry.baseTag} ` : ""}${entry.tags.slice(0, 2).join(" ")} Base`.replace(
            /\s+/g,
            " ",
          );
    const { titleZh, tagsZh } = translateTitleAndTagsZh(
      titleEn,
      [entry.baseTag, ...entry.tags].filter(Boolean),
      [],
      thLevel,
      "base",
      category,
    );
    const enrichedTags = enrichBaseTagsZh({
      category,
      titleEn,
      titleZh,
      rawTags: tagsZh,
      village: parsedRef.village,
      thLevel,
      sourceName: "clashly",
      hasExactVideo: false,
    });

    const existingR2 = existingR2Map.get(dedupKey) ?? null;
    const r2Key = existingR2 ?? (mirroredMap.get(dedupKey) ?? null);

    stmts.push(
      buildUpsertBaseLayoutStmt(db, {
        id: stableId("base", dedupKey),
        dedupKey,
        village: parsedRef.village,
        thLevel,
        region: parsedRef.region,
        category,
        tags: enrichedTags,
        titleZh,
        titleEn,
        imageR2Key: r2Key,
        imageSourceUrl: entry.imageUrl,
        copyUrl: parsedRef.copyUrl,
        cnShortCode: parsedRef.cnShortCode,
        authorName: entry.authorName,
        sourceName: "clashly",
        sourceUrl: `https://clashly.app/layout/${entry.id}`,
        videoId: null,
        videoStartSec: 0,
        publishedAt,
      }),
    );
  }
  await runBaseLayoutBatch(db, stmts);

  return stmts.length;
}

export interface ParsedExternalBasePage {
  title: string;
  copyUrl: string;
  imageUrl: string | null;
  tags: string[];
  ytId: string | null;
}

export function extractBasemelonPage(html: string, pageUrl: string): ParsedExternalBasePage | null {
  const rawLink = html.match(/https:\/\/link\.clashofclans\.com\/[^\s<"'\])]+action=OpenLayout[^\s<"'\])]+/i)?.[0];
  if (!rawLink) return null;
  const copyUrl = unescapeHtmlEntities(rawLink);

  const rawTitle = unescapeHtmlEntities(
    html.match(/<title>([\s\S]*?)<\/title>/i)?.[1] ?? "",
  )
    .replace(/^NEW!\s*/i, "")
    .replace(/\s*[•|].*$/, "")
    .replace(/\s+COC Base Layout\s+202\d\s+with Copy Link$/i, "")
    .trim();

  const imgMatch =
    html.match(/https:\/\/img\.basemelon\.com\/bases\/[^"'\s<>]+\/md-750\.webp/i)?.[0] ??
    html.match(/https:\/\/img\.basemelon\.com\/bases\/[^"'\s<>]+\/lg\.webp/i)?.[0] ??
    html.match(/https:\/\/img\.basemelon\.com\/bases\/[^"'\s<>]+\/lg\.jpg/i)?.[0] ??
    html.match(/https:\/\/img\.basemelon\.com\/bases\/[^"'\s<>]+\.(?:webp|jpg|jpeg|png)/i)?.[0] ??
    null;

  const slug = pageUrl.split("/").pop() ?? "";
  const slugWords = slug.replace(/-id\d+$/i, "").split("-").filter(Boolean);
  return {
    title: rawTitle || slugWords.join(" ") || "BaseMelon Layout",
    copyUrl,
    imageUrl: imgMatch,
    tags: slugWords,
    ytId: null,
  };
}

async function gunzipOrText(res: Response): Promise<string> {
  const buf = new Uint8Array(await res.arrayBuffer());
  const isGzip = buf.length >= 2 && buf[0] === 0x1f && buf[1] === 0x8b;
  if (!isGzip || typeof DecompressionStream === "undefined") {
    return new TextDecoder("utf-8").decode(buf);
  }
  const ds = new DecompressionStream("gzip");
  const decompressedStream = new Blob([buf]).stream().pipeThrough(ds);
  return await new Response(decompressedStream).text();
}

export async function syncBasemelonBases(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 18 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const smRes = await fetchImpl("https://basemelon.com/sitemaps/bases_all.xml.gz", {
    headers: { "User-Agent": "CCBuddy-Sync/1.0" },
    signal: AbortSignal.timeout(12000),
  });
  if (!smRes.ok) {
    await smRes.body?.cancel();
    return 0;
  }
  const xml = await gunzipOrText(smRes);
  const candidates: Array<{ loc: string; numId: number; village: "home" | "builder"; th: number }> = [];
  const seen = new Set<string>();

  for (const m of xml.matchAll(/<loc>([^<]+)<\/loc>/g)) {
    const loc = m[1]?.trim();
    if (!loc || seen.has(loc)) continue;
    const match = /\/coc-bases-(th|bh)(\d{1,2})\/[^<]*?-id(\d+)/i.exec(loc);
    if (!match?.[1] || !match[2] || !match[3]) continue;
    const village: "home" | "builder" = match[1].toLowerCase() === "bh" ? "builder" : "home";
    const th = Number(match[2]);
    const numId = Number(match[3]);
    if (options.village && village !== options.village) continue;
    if (options.th && th !== options.th) continue;
    seen.add(loc);
    candidates.push({ loc, numId, village, th });
  }

  candidates.sort((a, b) => b.numId - a.numId);
  const isCron = options.mode === "cron";
  const pageSize = options.limit ?? (isCron ? 4 : 20);
  const page = Math.max(1, options.page ?? 1);
  const start = (page - 1) * pageSize;
  const picked = candidates.slice(start, start + pageSize);
  const existingR2Map = await loadExistingBaseR2Keys(db, "basemelon");
  const syncedAt = nowEpochSec();
  let upserted = 0;

  for (const cand of picked) {
    try {
      const res = await fetchImpl(cand.loc, {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const html = await res.text();
      const parsedPage = extractBasemelonPage(html, cand.loc);
      if (!parsedPage) continue;

      const parsedRef = parseBaseLinkOrCode(parsedPage.copyUrl);
      if (!parsedRef || !parsedRef.copyUrl) continue;
      if (options.region && parsedRef.region !== options.region) continue;

      const dedupKey = `basemelon:${parsedRef.layoutId}`;
      const existingR2 = existingR2Map.get(dedupKey) ?? null;
      const r2Key =
        existingR2 ??
        (parsedPage.imageUrl
          ? await mirrorImageToR2(env, parsedPage.imageUrl, `bases/bm_${cand.numId}.webp`, fetchImpl, budget)
          : null);

      const thLevel = parsedRef.thLevel || cand.th;
      const category =
        parsedRef.village === "builder" ? "builder" : mapBaseCategory(cand.loc, parsedPage.title);
      const { titleZh, tagsZh } = translateTitleAndTagsZh(
        parsedPage.title,
        parsedPage.tags,
        [],
        thLevel,
        "base",
        category,
      );
      const enrichedTags = enrichBaseTagsZh({
        category,
        titleEn: parsedPage.title,
        titleZh,
        rawTags: tagsZh,
        village: parsedRef.village,
        thLevel,
        sourceName: "basemelon",
        hasExactVideo: false,
      });

      await upsertBaseLayout(db, {
        id: stableId("base", dedupKey),
        dedupKey,
        village: parsedRef.village,
        thLevel,
        region: parsedRef.region,
        category,
        tags: enrichedTags,
        titleZh,
        titleEn: parsedPage.title,
        imageR2Key: r2Key,
        imageSourceUrl: parsedPage.imageUrl,
        copyUrl: parsedRef.copyUrl,
        cnShortCode: parsedRef.cnShortCode,
        authorName: "BaseMelon",
        sourceName: "basemelon",
        sourceUrl: cand.loc,
        videoId: null,
        videoStartSec: 0,
        publishedAt: syncedAt,
      });
      upserted += 1;
    } catch {
      // Skip failing BaseMelon page.
    }
  }

  return upserted;
}

export function extractClashCodesPage(html: string, pageUrl: string): ParsedExternalBasePage | null {
  const rawLink = html.match(/https:\/\/link\.clashofclans\.com\/[^\s<"'\])]+action=OpenLayout[^\s<"'\])]+/i)?.[0];
  if (!rawLink) return null;
  const copyUrl = unescapeHtmlEntities(rawLink);

  const rawTitle = unescapeHtmlEntities(
    html.match(/<title>([\s\S]*?)<\/title>/i)?.[1] ?? "",
  )
    .replace(/\s*[-–|]\s*ClashCodes.*$/i, "")
    .trim();

  const imgUrl =
    html.match(/https:\/\/clashcodes\.com\/uploads\/bases\/[^"'\s<>]+\.(?:webp|jpg|jpeg|png)/i)?.[0] ?? null;

  const ytMatch = /(?:youtube\.com\/(?:embed\/|watch\?v=)|youtu\.be\/)([A-Za-z0-9_-]{11})/i.exec(html);
  const slugWords = (pageUrl.split("/").pop() ?? "").split("-").filter(Boolean);
  return {
    title: rawTitle || slugWords.join(" ") || "ClashCodes Base",
    copyUrl,
    imageUrl: imgUrl,
    tags: slugWords.filter((w) => !/^(?:link|base|layout|coc)$/i.test(w)).slice(0, 5),
    ytId: ytMatch?.[1] ?? null,
  };
}

export async function syncClashCodesBases(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
  options: SyncOptions = {},
  budget: MirrorBudget = { remaining: 18 },
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const smRes = await fetchImpl("https://clashcodes.com/sitemap.xml", {
    headers: { "User-Agent": "CCBuddy-Sync/1.0" },
    signal: AbortSignal.timeout(12000),
  });
  if (!smRes.ok) {
    await smRes.body?.cancel();
    return 0;
  }
  const smXml = await smRes.text();
  const candidates: Array<{ loc: string; lastmod: string; village: "home" | "builder"; th: number | null }> = [];

  for (const m of smXml.matchAll(/<url>([\s\S]*?)<\/url>/g)) {
    const block = m[1] ?? "";
    const loc = block.match(/<loc>([^<]+)<\/loc>/)?.[1]?.trim() ?? "";
    const lastmod = block.match(/<lastmod>([^<]+)<\/lastmod>/)?.[1]?.trim() ?? "";
    if (!loc || !lastmod || lastmod < "2026-01-01") continue;

    let path = "";
    try {
      path = new URL(loc).pathname;
    } catch {
      continue;
    }
    if (/^\/(?:es|pt|de|ja|fr|ko|zh|ar|tr|it|pl|ru|id|vi|th|hi|nl)\//i.test(path)) continue;
    if (/^\/(?:coc-bases|builder-base-layouts|coc-guide|clan-capital-layouts)?\/?$/i.test(path)) continue;
    if (/clan-capital|coc-guide|army-link|attack-strateg/i.test(path)) continue;
    if (!/(?:th|bh)\d{1,2}|builder/i.test(path)) continue;

    const bhMatch = /\bbh(\d{1,2})\b|builder-hall-(\d{1,2})/i.exec(path);
    const thMatch = /\bth(\d{1,2})\b|town-hall-(\d{1,2})/i.exec(path);
    const village: "home" | "builder" = bhMatch || /builder/i.test(path) ? "builder" : "home";
    const th = Number(bhMatch?.[1] ?? bhMatch?.[2] ?? thMatch?.[1] ?? thMatch?.[2] ?? 0) || null;

    if (options.village && village !== options.village) continue;
    if (options.th && th !== options.th) continue;

    candidates.push({ loc, lastmod, village, th });
  }

  candidates.sort((a, b) => b.lastmod.localeCompare(a.lastmod));
  const isCron = options.mode === "cron";
  const pageSize = options.limit ?? (isCron ? 4 : 18);
  const page = Math.max(1, options.page ?? 1);
  const start = (page - 1) * pageSize;
  const picked = candidates.slice(start, start + pageSize);

  const existingR2Map = await loadExistingBaseR2Keys(db, "clashcodes");
  const oembedCache = new Map<string, YoutubeOEmbedResult>();
  let upserted = 0;

  for (const cand of picked) {
    try {
      const res = await fetchImpl(cand.loc, {
        headers: { "User-Agent": "CCBuddy-Sync/1.0" },
        signal: AbortSignal.timeout(8000),
      });
      if (!res.ok) {
        await res.body?.cancel();
        continue;
      }
      const html = await res.text();
      const parsedPage = extractClashCodesPage(html, cand.loc);
      if (!parsedPage) continue;

      const parsedRef = parseBaseLinkOrCode(parsedPage.copyUrl);
      if (!parsedRef || !parsedRef.copyUrl) continue;
      if (options.region && parsedRef.region !== options.region) continue;

      const publishedAt = parseIsoEpochSec(cand.lastmod);
      const thLevel = parsedRef.thLevel || cand.th || 17;
      const category =
        parsedRef.village === "builder" ? "builder" : mapBaseCategory(cand.loc, parsedPage.title);

      let videoId: string | null = null;
      if (parsedPage.ytId) {
        const check = await fetchYoutubeOEmbed(parsedPage.ytId, fetchImpl, oembedCache);
        if (check.status !== "invalid" && check.title && /base|layout|defen|防|阵|تصميم/i.test(check.title)) {
          videoId = `yt:${parsedPage.ytId}`;
          await upsertVideo(db, {
            id: videoId,
            platform: "youtube",
            externalId: parsedPage.ytId,
            title: check.title,
            channelName: check.authorName ?? "YouTube Showcase",
            channelId: null,
            thumbnailUrl: `https://i.ytimg.com/vi/${parsedPage.ytId}/hqdefault.jpg`,
            durationSec: null,
            lang: "en",
            thLevel,
            kind: "base",
            archetypeKey: category,
            publishedAt,
          });
        }
      }

      const cleanSlug = (cand.loc.split("/").pop() ?? parsedRef.layoutId).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 48);
      const dedupKey = `clashcodes:${parsedRef.layoutId}`;
      const existingR2 = existingR2Map.get(dedupKey) ?? null;
      const r2Key =
        existingR2 ??
        (parsedPage.imageUrl
          ? await mirrorImageToR2(env, parsedPage.imageUrl, `bases/cc_${cleanSlug}.jpg`, fetchImpl, budget)
          : null);

      const { titleZh, tagsZh } = translateTitleAndTagsZh(
        parsedPage.title,
        parsedPage.tags,
        [],
        thLevel,
        "base",
        category,
      );
      const enrichedTags = enrichBaseTagsZh({
        category,
        titleEn: parsedPage.title,
        titleZh,
        rawTags: tagsZh,
        village: parsedRef.village,
        thLevel,
        sourceName: "clashcodes",
        hasExactVideo: Boolean(videoId),
      });

      await upsertBaseLayout(db, {
        id: stableId("base", dedupKey),
        dedupKey,
        village: parsedRef.village,
        thLevel,
        region: parsedRef.region,
        category,
        tags: enrichedTags,
        titleZh,
        titleEn: parsedPage.title,
        imageR2Key: r2Key,
        imageSourceUrl: parsedPage.imageUrl,
        copyUrl: parsedRef.copyUrl,
        cnShortCode: parsedRef.cnShortCode,
        authorName: "ClashCodes",
        sourceName: "clashcodes",
        sourceUrl: cand.loc,
        videoId,
        videoStartSec: 0,
        publishedAt,
      });
      upserted += 1;
    } catch {
      // Skip failing ClashCodes page.
    }
  }

  return upserted;
}

export async function enrichExistingLibraryMetadata(
  env: WorkerEnv,
  options: SyncOptions = {},
): Promise<number> {
  const db = env.LIBRARY_DB;
  if (!db) return 0;

  const limit = Math.min(300, Math.max(1, options.limit ?? 150));
  const page = Math.max(1, options.page ?? 1);
  const offset = (page - 1) * limit;

  const [baseRes, armyRes] = await Promise.all([
    db
      .prepare(
        `SELECT id, village, th_level, category, tags_json, title_zh, title_en, source_name, video_id
         FROM base_layouts
         ORDER BY synced_at DESC, id ASC
         LIMIT ? OFFSET ?`,
      )
      .bind(limit, offset)
      .all<{
        id: string;
        village: string;
        th_level: number;
        category: string;
        tags_json: string;
        title_zh: string;
        title_en: string;
        source_name: string;
        video_id: string | null;
      }>(),
    db
      .prepare(
        `SELECT id, th_level, style, scenario, difficulty, tags_json, title_en, summary_zh, parsed_army_json, source_name, video_id
         FROM army_comps
         ORDER BY synced_at DESC, id ASC
         LIMIT ? OFFSET ?`,
      )
      .bind(limit, offset)
      .all<{
        id: string;
        th_level: number;
        style: string;
        scenario: string;
        difficulty: number;
        tags_json: string;
        title_en: string;
        summary_zh: string;
        parsed_army_json: string;
        source_name: string;
        video_id: string | null;
      }>(),
  ]);

  const stmts: D1PreparedStatement[] = [];
  for (const row of baseRes.results ?? []) {
    let rawTags: string[] = [];
    try {
      const parsed = JSON.parse(row.tags_json) as unknown;
      if (Array.isArray(parsed)) rawTags = parsed.map((x) => String(x));
    } catch {
      rawTags = [];
    }
    const enrichedTags = enrichBaseTagsZh({
      category: row.category,
      titleEn: row.title_en,
      titleZh: row.title_zh,
      rawTags,
      village: row.village === "builder" ? "builder" : "home",
      thLevel: Number(row.th_level),
      sourceName: row.source_name,
      hasExactVideo: Boolean(row.video_id && row.video_id.trim()),
    });
    stmts.push(
      db
        .prepare(`UPDATE base_layouts SET tags_json = ? WHERE id = ?`)
        .bind(JSON.stringify(enrichedTags), row.id),
    );
  }

  for (const row of armyRes.results ?? []) {
    let rawTags: string[] = [];
    try {
      const parsed = JSON.parse(row.tags_json) as unknown;
      if (Array.isArray(parsed)) rawTags = parsed.map((x) => String(x));
    } catch {
      rawTags = [];
    }
    let parsedArmy = null;
    try {
      parsedArmy = JSON.parse(row.parsed_army_json);
    } catch {
      parsedArmy = null;
    }
    const enrichedTags = enrichArmyTagsZh({
      parsed: parsedArmy,
      titleEn: row.title_en,
      rawTags,
      thLevel: Number(row.th_level),
      style: row.style,
      scenario: row.scenario,
      difficulty: Number(row.difficulty),
      sourceName: row.source_name,
      hasExactVideo: Boolean(row.video_id && row.video_id.trim()),
    });
    const summaryZh = row.summary_zh?.trim() ? row.summary_zh : buildArmySummaryZh(parsedArmy, Number(row.th_level));
    stmts.push(
      db
        .prepare(`UPDATE army_comps SET tags_json = ?, summary_zh = ? WHERE id = ?`)
        .bind(JSON.stringify(enrichedTags), summaryZh, row.id),
    );
  }

  for (let i = 0; i < stmts.length; i += 80) {
    await db.batch(stmts.slice(i, i + 80));
  }
  return stmts.length;
}

export async function runLibrarySync(
  env: WorkerEnv,
  fetchImpl: typeof fetch = fetch,
  options: SyncOptions = {},
): Promise<LibrarySyncSummary> {
  const ranAt = nowEpochSec();
  const db = env.LIBRARY_DB;
  if (!db) {
    return {
      ranAt,
      reports: [{ source: "all", ok: false, upserted: 0, error: "LIBRARY_DB binding is not configured" }],
    };
  }

  const target = options.source ?? "all";
  const budget: MirrorBudget = {
    remaining: options.mode === "cron" ? 10 : target !== "all" ? 40 : 24,
  };
  const runners: Array<{ name: string; run: () => Promise<number> }> = [];

  if (target === "bilibili") {
    runners.push({ name: "bilibili", run: () => syncBilibiliVideos(env, fetchImpl) });
  }
  if (target === "enrich") {
    runners.push({ name: "enrich", run: () => enrichExistingLibraryMetadata(env, options) });
  }
  if (target === "all" || target === "clashly") {
    runners.push({ name: "clashly", run: () => syncClashlyBases(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "cocbasedrop") {
    runners.push({ name: "cocbasedrop", run: () => syncCocBaseDrop(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "blueprint") {
    runners.push({ name: "blueprint", run: () => syncBlueprintArmies(env, fetchImpl, options) });
  }
  if (target === "all" || target === "blueprint_bases") {
    runners.push({ name: "blueprint_bases", run: () => syncBlueprintBases(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "youtube") {
    runners.push({ name: "youtube", run: () => syncYoutubeRss(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "aicoc") {
    runners.push({ name: "aicoc", run: () => syncAicocBases(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "clasharmies") {
    runners.push({ name: "clasharmies", run: () => syncClashArmies(env, fetchImpl, options) });
  }
  if (target === "all" || target === "cocbases") {
    runners.push({ name: "cocbases", run: () => syncCocbasesGlobal(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "basemelon") {
    runners.push({ name: "basemelon", run: () => syncBasemelonBases(env, fetchImpl, options, budget) });
  }
  if (target === "all" || target === "clashcodes") {
    runners.push({ name: "clashcodes", run: () => syncClashCodesBases(env, fetchImpl, options, budget) });
  }

  const reports: SourceSyncReport[] = [];
  for (const runner of runners) {
    try {
      const count = await runner.run();
      await recordSyncRun(db, runner.name, true, count);
      reports.push({ source: runner.name, ok: true, upserted: count });
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      await recordSyncRun(db, runner.name, false, 0, msg).catch(() => {});
      reports.push({ source: runner.name, ok: false, upserted: 0, error: msg });
    }
  }

  return { ranAt, reports };
}
