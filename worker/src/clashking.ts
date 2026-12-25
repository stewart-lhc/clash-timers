import { encodeTag, normalizeTag, parseCocTime } from "./coc.ts";
import type { WorkerEnv } from "./types.ts";

const DEFAULT_CLASHKING_BASE = "https://api.clashk.ing";
const DEFAULT_STATIC_DATA_URL = "https://assets.clashk.ing/static_data.json";
const INSIGHTS_CACHE_TTL_SEC = 900;
const STATIC_CACHE_TTL_SEC = 86400;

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

function getEdgeCache(): Cache | null {
  if (typeof caches === "undefined") return null;
  const cs = caches as CacheStorage & { default?: Cache };
  return cs.default ?? null;
}

function getClashKingBase(env: WorkerEnv): string {
  return (env.CLASHKING_BASE_URL?.trim() || DEFAULT_CLASHKING_BASE).replace(/\/+$/, "");
}

function getStaticDataUrl(env: WorkerEnv): string {
  return env.STATIC_DATA_URL?.trim() || DEFAULT_STATIC_DATA_URL;
}

async function fetchJsonSafe<T>(
  url: string,
  fetchImpl: typeof fetch,
  timeoutMs = 6000,
): Promise<T | null> {
  try {
    const res = await fetchImpl(url, {
      method: "GET",
      headers: {
        Accept: "application/json",
        "User-Agent": "CCBuddy-Worker/1.0",
      },
      signal: AbortSignal.timeout(timeoutMs),
    });
    if (!res.ok) {
      await res.body?.cancel();
      return null;
    }
    return (await res.json()) as T;
  } catch {
    return null;
  }
}

interface RawCkWarItem {
  teamSize?: number;
  type?: string;
  startTime?: string;
  endTime?: string;
  clan?: { tag?: string; name?: string; stars?: number; destructionPercentage?: number };
  opponent?: { tag?: string; name?: string; stars?: number; destructionPercentage?: number };
  attacks?: Array<{ stars?: number; destructionPercentage?: number }>;
  member?: { attacks?: Array<{ stars?: number; destructionPercentage?: number }> };
}

interface RawCkCwlItem {
  season?: string;
  townHallLevel?: number;
  teamSize?: number;
  clan?: {
    tag?: string;
    name?: string;
    warLeague?: { name?: string };
    wars?: { won?: number; lost?: number; tied?: number };
    totalStars?: number;
    placement?: { group?: number | null };
  };
  attacks?: Array<{
    round?: number;
    stars?: number;
    destructionPercentage?: number;
  }>;
}

interface RawCkLegendSeason {
  seasonStart?: string;
  seasonEnd?: string;
  rankPopulation?: number;
  stats?: {
    attacks?: number;
    defenses?: number;
    attackTriples?: number;
    defenseTriples?: number;
    averageOffense?: number | null;
    averageDefense?: number | null;
  };
}

interface RawCkLegendDay {
  day?: string;
  attackTrophies?: number;
  defenseTrophies?: number;
  trophies?: number;
  attacks?: unknown[];
  defenses?: unknown[];
}

interface RawCkActivity {
  from?: string;
  until?: string;
  gold?: string | number;
  elixir?: string | number;
  darkElixir?: string | number;
  donated?: string | number;
  received?: string | number;
  farmingAttacks?: number;
  rankedAttacks?: number;
  legendAttacks?: number;
  upgradeLevels?: number;
}

interface RawCkFarming {
  totalLoot?: string | number;
  attacks?: number;
}

interface RawCkJoinLeave {
  items?: Array<{
    time?: string;
    type?: string;
    clan?: { name?: string; tag?: string };
  }>;
}

interface RawCkRankedHistory {
  items?: Array<{
    seasonId?: string;
    season?: string;
    leagueGroupId?: string;
    league?: { id?: number; name?: string } | string | null;
    leagueTier?: { id?: number; name?: string } | null;
    maxBattles?: number;
    placement?: number | null;
    rank?: number | null;
    leagueTrophies?: number | null;
    trophies?: number | null;
    attackWins?: number;
    attackLosses?: number;
    attackStars?: number;
    defenseWins?: number;
    defenseLosses?: number;
    defenseStars?: number;
    attacks?: number;
    triples?: number;
  }>;
}

function toNum(v: string | number | undefined | null): number {
  if (typeof v === "number" && Number.isFinite(v)) return v;
  if (typeof v === "string") {
    const n = Number(v);
    if (Number.isFinite(n)) return n;
  }
  return 0;
}

export async function handlePlayerInsights(
  rawTag: string,
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const playerTag = normalizeTag(rawTag);
  if (!playerTag) {
    return jsonRes({ error: "INVALID_TAG", message: "Invalid Clash of Clans player tag." }, 400);
  }

  const refresh = url.searchParams.get("refresh") === "1";
  const cache = getEdgeCache();
  const normalizedUrl = new URL(url.toString());
  normalizedUrl.searchParams.delete("refresh");
  const cacheKey = new Request(normalizedUrl.toString(), { method: "GET" });

  if (cache && !refresh) {
    const cached = await cache.match(cacheKey);
    if (cached) {
      const headers = new Headers(cached.headers);
      for (const [k, v] of Object.entries(CORS_HEADERS)) headers.set(k, v);
      headers.set("X-Cache", "HIT");
      return new Response(cached.body, { status: cached.status, headers });
    }
  }

  const base = getClashKingBase(env);
  const enc = encodeTag(playerTag);
  const todayUtc = new Date().toISOString().slice(0, 10);

  const [warRes, cwlRes, legSeasonRes, legDayRes, rankedRes, actRes, farmRes, jlRes] =
    await Promise.all([
      fetchJsonSafe<{ items?: RawCkWarItem[] }>(`${base}/v2/player/${enc}/war/stats?limit=25`, fetchImpl),
      fetchJsonSafe<{ items?: RawCkCwlItem[] }>(`${base}/v2/player/${enc}/cwl/history?limit=6`, fetchImpl),
      fetchJsonSafe<RawCkLegendSeason>(`${base}/v2/player/${enc}/legend/season`, fetchImpl),
      fetchJsonSafe<RawCkLegendDay>(`${base}/v2/player/${enc}/legend/${todayUtc}/battlelog`, fetchImpl),
      fetchJsonSafe<RawCkRankedHistory>(`${base}/v2/player/${enc}/ranked/history`, fetchImpl),
      fetchJsonSafe<RawCkActivity>(`${base}/v2/player/${enc}/activity-summary`, fetchImpl),
      fetchJsonSafe<RawCkFarming>(`${base}/v2/player/${enc}/farming`, fetchImpl),
      fetchJsonSafe<RawCkJoinLeave>(`${base}/v2/player/${enc}/join-leave?limit=15`, fetchImpl),
    ]);

  // Aggregate personal war attack statistics
  const warItems = warRes?.items ?? [];
  let attacksTotal = 0;
  let triples = 0;
  let starsSum = 0;
  let destSum = 0;
  const recentWars = warItems.slice(0, 10).map((w) => {
    const myAtks = w.attacks ?? w.member?.attacks ?? [];
    for (const a of myAtks) {
      const s = a.stars ?? 0;
      const d = a.destructionPercentage ?? 0;
      attacksTotal += 1;
      if (s >= 3) triples += 1;
      starsSum += s;
      destSum += d;
    }
    return {
      warType: w.type ?? "regular",
      teamSize: w.teamSize ?? 0,
      endTime: parseCocTime(w.endTime),
      clanName: w.clan?.name ?? "",
      opponentName: w.opponent?.name ?? "",
      clanStars: w.clan?.stars ?? 0,
      opponentStars: w.opponent?.stars ?? 0,
      playerStars: myAtks.reduce((acc, a) => acc + (a.stars ?? 0), 0),
      playerAttacks: myAtks.length,
    };
  });

  // Also include remaining war items beyond 10 in aggregate stats
  for (const w of warItems.slice(10)) {
    const myAtks = w.attacks ?? w.member?.attacks ?? [];
    for (const a of myAtks) {
      const s = a.stars ?? 0;
      const d = a.destructionPercentage ?? 0;
      attacksTotal += 1;
      if (s >= 3) triples += 1;
      starsSum += s;
      destSum += d;
    }
  }

  const cwlHistory = (cwlRes?.items ?? []).map((item) => {
    const atks = item.attacks ?? [];
    const totalStars = atks.reduce((acc, a) => acc + (a.stars ?? 0), 0);
    const avgDest =
      atks.length > 0
        ? Math.round((atks.reduce((acc, a) => acc + (a.destructionPercentage ?? 0), 0) / atks.length) * 10) / 10
        : 0;
    return {
      season: item.season ?? "",
      clanName: item.clan?.name ?? "",
      leagueName: item.clan?.warLeague?.name ?? "",
      placement: item.clan?.placement?.group ?? null,
      stars: totalStars,
      attacksCount: atks.length,
      avgDestruction: avgDest,
    };
  });

  const ls = legSeasonRes?.stats;
  const legendSeason = legSeasonRes
    ? {
        seasonStart: parseCocTime(legSeasonRes.seasonStart),
        seasonEnd: parseCocTime(legSeasonRes.seasonEnd),
        attacks: ls?.attacks ?? 0,
        defenses: ls?.defenses ?? 0,
        attackTriples: ls?.attackTriples ?? 0,
        defenseTriples: ls?.defenseTriples ?? 0,
        avgOffense: ls?.averageOffense ?? null,
        avgDefense: ls?.averageDefense ?? null,
      }
    : null;

  const todayLegend = legDayRes
    ? {
        day: legDayRes.day ?? todayUtc,
        attackTrophies: legDayRes.attackTrophies ?? 0,
        defenseTrophies: legDayRes.defenseTrophies ?? 0,
        netTrophies: (legDayRes.attackTrophies ?? 0) - (legDayRes.defenseTrophies ?? 0),
        trophies: legDayRes.trophies ?? 0,
        attackCount: legDayRes.attacks?.length ?? 0,
        defenseCount: legDayRes.defenses?.length ?? 0,
      }
    : null;

  const rankedHistory = (rankedRes?.items ?? []).slice(0, 8).map((r) => {
    const leagueObj = typeof r.league === "object" && r.league !== null ? r.league : r.leagueTier ?? null;
    const attackWins = r.attackWins ?? 0;
    const attackLosses = r.attackLosses ?? 0;
    return {
      season: r.seasonId ?? r.season ?? "",
      leagueId: leagueObj?.id ?? null,
      leagueName: leagueObj?.name ?? (typeof r.league === "string" ? r.league : ""),
      rank: r.placement ?? r.rank ?? null,
      trophies: r.leagueTrophies ?? r.trophies ?? null,
      maxBattles: r.maxBattles ?? 0,
      attackWins,
      attackLosses,
      attackStars: r.attackStars ?? 0,
      defenseWins: r.defenseWins ?? 0,
      defenseLosses: r.defenseLosses ?? 0,
      defenseStars: r.defenseStars ?? 0,
      attacks: r.attacks ?? attackWins + attackLosses,
      triples: r.triples ?? 0,
    };
  });

  const activity30d =
    actRes || farmRes
      ? {
          gold: toNum(actRes?.gold),
          elixir: toNum(actRes?.elixir),
          darkElixir: toNum(actRes?.darkElixir),
          donated: toNum(actRes?.donated),
          received: toNum(actRes?.received),
          farmingAttacks: actRes?.farmingAttacks ?? farmRes?.attacks ?? 0,
          rankedAttacks: actRes?.rankedAttacks ?? 0,
          legendAttacks: actRes?.legendAttacks ?? 0,
          upgradeLevels: actRes?.upgradeLevels ?? 0,
          seasonTotalLoot: toNum(farmRes?.totalLoot),
        }
      : null;

  const clanHistory = (jlRes?.items ?? []).slice(0, 15).map((e) => ({
    time: parseCocTime(e.time),
    type: e.type ?? "join",
    clanName: e.clan?.name ?? "",
    clanTag: e.clan?.tag ?? "",
  }));

  const payload = {
    fetchedAt: Math.floor(Date.now() / 1000),
    playerTag,
    attribution: "ClashKing API (api.clashk.ing)",
    warStats: {
      warsCount: warItems.length,
      attacksTotal,
      triples,
      threeStarRatePct: attacksTotal > 0 ? Math.round((triples / attacksTotal) * 1000) / 10 : 0,
      avgStars: attacksTotal > 0 ? Math.round((starsSum / attacksTotal) * 100) / 100 : 0,
      avgDestruction: attacksTotal > 0 ? Math.round((destSum / attacksTotal) * 10) / 10 : 0,
      recentWars,
    },
    cwlHistory,
    legendSeason,
    todayLegend,
    rankedHistory,
    activity30d,
    clanHistory,
  };

  const response = jsonRes(payload, 200, {
    "Cache-Control": `public, max-age=${INSIGHTS_CACHE_TTL_SEC}`,
    "X-Cache": "MISS",
  });
  if (cache) {
    ctx.waitUntil(
      cache
        .put(
          cacheKey,
          jsonRes(payload, 200, { "Cache-Control": `public, max-age=${INSIGHTS_CACHE_TTL_SEC}` }),
        )
        .catch(() => {}),
    );
  }
  return response;
}

const STATIC_CATEGORIES: Array<{ key: string; category: string; villageFallback: string }> = [
  { key: "buildings", category: "building", villageFallback: "home" },
  { key: "traps", category: "trap", villageFallback: "home" },
  { key: "troops", category: "troop", villageFallback: "home" },
  { key: "guardians", category: "guardian", villageFallback: "home" },
  { key: "spells", category: "spell", villageFallback: "home" },
  { key: "heroes", category: "hero", villageFallback: "home" },
  { key: "pets", category: "pet", villageFallback: "home" },
  { key: "equipment", category: "equipment", villageFallback: "home" },
  { key: "helpers", category: "helper", villageFallback: "home" },
];

export async function handleStaticLookup(
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const rawIds = url.searchParams.get("ids") ?? "";
  const ids = [...new Set(rawIds.split(",").map((s) => Number(s.trim())).filter((n) => Number.isInteger(n) && n > 0))].slice(
    0,
    50,
  );
  if (ids.length === 0) {
    return jsonRes({ items: {} });
  }

  const staticUrl = getStaticDataUrl(env);
  const cache = getEdgeCache();
  const staticCacheKey = new Request(staticUrl, { method: "GET" });

  let staticData: Record<string, Array<{ _id?: number; name?: string; village?: string }>> | null = null;
  if (cache) {
    const cached = await cache.match(staticCacheKey);
    if (cached) {
      staticData = (await cached.json().catch(() => null)) as typeof staticData;
    }
  }

  if (!staticData) {
    staticData = await fetchJsonSafe<Record<string, Array<{ _id?: number; name?: string; village?: string }>>>(
      staticUrl,
      fetchImpl,
      12000,
    );
    if (!staticData) {
      return jsonRes({ error: "STATIC_DATA_UNAVAILABLE", message: "Static game data unavailable." }, 502);
    }
    if (cache) {
      ctx.waitUntil(
        cache
          .put(
            staticCacheKey,
            jsonRes(staticData, 200, { "Cache-Control": `public, max-age=${STATIC_CACHE_TTL_SEC}` }),
          )
          .catch(() => {}),
      );
    }
  }

  const wanted = new Set(ids);
  const items: Record<string, { id: number; name: string; category: string; village: string }> = {};
  for (const cat of STATIC_CATEGORIES) {
    const arr = staticData[cat.key];
    if (!Array.isArray(arr)) continue;
    for (const entry of arr) {
      if (typeof entry._id === "number" && wanted.has(entry._id) && typeof entry.name === "string") {
        items[String(entry._id)] = {
          id: entry._id,
          name: entry.name,
          category: cat.category,
          village: entry.village ?? cat.villageFallback,
        };
      }
    }
  }

  return jsonRes({ items }, 200, { "Cache-Control": "public, max-age=3600" });
}
