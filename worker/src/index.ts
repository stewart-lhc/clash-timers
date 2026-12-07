import {
  emptyWarSnapshot,
  encodeTag,
  normalizePlayer,
  normalizeRaidSeason,
  normalizeTag,
  parseCocTime,
  resolveWarOrCwl,
} from "./coc.ts";
import { handlePlayerInsights, handleStaticLookup } from "./clashking.ts";
import {
  handleAdminSync,
  handleLibraryDetail,
  handleLibraryEvent,
  handleLibraryMedia,
  handleLibraryMeta,
  handleListArmies,
  handleListBases,
} from "./library.ts";
import { runLibrarySync } from "./library-sync.ts";
import { handleEventsMeta, syncOfficialNews } from "./news-sync.ts";
import { handleClanGames, handlePlayerSnapshots, recordDailySnapshot } from "./snapshots.ts";
import type {
  BundleResponse,
  RawClan,
  RawPlayer,
  RawRaidSeason,
  RawWarLogEntry,
  UpstreamResult,
  WorkerEnv,
} from "./types.ts";

const SERVICE_NAME = "ccbuddy-api";
const SERVICE_VERSION = "1.0.0";
const DEFAULT_UPSTREAM_BASE_URL = "https://cocproxy.royaleapi.dev/v1";
const DEFAULT_WHITELIST_IP_HINT = "45.79.218.79";

const PLAYER_CACHE_TTL_SEC = 600;
const CLAN_CACHE_TTL_SEC = 1800;
const RAID_CACHE_TTL_SEC = 300;
const BUNDLE_CACHE_TTL_SEC = 180;

interface RawRaidSeasonsResponse {
  items?: RawRaidSeason[];
}

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-CCBuddy-Token, X-Sync-Secret",
};

function jsonResponse(
  body: unknown,
  status = 200,
  extraHeaders: Record<string, string> = {},
): Response {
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
  const cacheStorage = caches as CacheStorage & { default?: Cache };
  return cacheStorage.default ?? null;
}

function getUpstreamBaseUrl(env: WorkerEnv): string {
  const raw = env.UPSTREAM_BASE_URL?.trim() || DEFAULT_UPSTREAM_BASE_URL;
  return raw.replace(/\/+$/, "");
}

function getUpstreamHost(baseUrl: string): string {
  try {
    return new URL(baseUrl).host;
  } catch {
    return "cocproxy.royaleapi.dev";
  }
}

function getWhitelistIpHint(env: WorkerEnv): string {
  return env.WHITELIST_IP_HINT?.trim() || DEFAULT_WHITELIST_IP_HINT;
}

function extractClientToken(request: Request): string | null {
  const custom = request.headers.get("X-CCBuddy-Token")?.trim();
  if (custom) return custom;

  const auth = request.headers.get("Authorization")?.trim();
  if (!auth) return null;
  const match = /^Bearer\s+(.+)$/i.exec(auth);
  return match?.[1]?.trim() || null;
}

/**
 * Compares two secret strings in constant time by hashing both with SHA-256 first
 * so token length is never leaked through timing differences.
 */
async function timingSafeEqualSha256(provided: string, expected: string): Promise<boolean> {
  const encoder = new TextEncoder();
  const [providedHash, expectedHash] = await Promise.all([
    crypto.subtle.digest("SHA-256", encoder.encode(provided)),
    crypto.subtle.digest("SHA-256", encoder.encode(expected)),
  ]);

  if (typeof crypto.subtle.timingSafeEqual === "function") {
    return crypto.subtle.timingSafeEqual(providedHash, expectedHash);
  }

  // Fallback for Node/Vitest where WebCrypto SubtleCrypto.timingSafeEqual is unavailable.
  const a = new Uint8Array(providedHash);
  const b = new Uint8Array(expectedHash);
  let diff = a.length ^ b.length;
  for (let i = 0; i < a.length; i += 1) {
    diff |= (a[i] ?? 0) ^ (b[i] ?? 0);
  }
  return diff === 0;
}

async function authorizeClient(request: Request, env: WorkerEnv): Promise<Response | null> {
  const expectedToken = env.APP_CLIENT_TOKEN?.trim();
  if (!expectedToken) return null;

  const providedToken = extractClientToken(request);
  if (!providedToken) {
    return jsonResponse(
      { error: "UNAUTHORIZED", message: "Missing client token." },
      401,
    );
  }

  const valid = await timingSafeEqualSha256(providedToken, expectedToken);
  if (!valid) {
    return jsonResponse(
      { error: "UNAUTHORIZED", message: "Invalid client token." },
      401,
    );
  }
  return null;
}

function missingApiKeyResponse(env: WorkerEnv): Response {
  const whitelistIp = getWhitelistIpHint(env);
  return jsonResponse(
    {
      error: "API_KEY_NOT_CONFIGURED",
      whitelistIp,
      setupHint: `Run npx wrangler secret put SUPERCELL_API_KEY --name ${SERVICE_NAME} (whitelist ${whitelistIp} in developer.clashofclans.com)`,
    },
    503,
  );
}

function upstreamErrorResponse(
  status: number,
  notFoundPayload: { error: string; message: string; cnServerHint?: boolean },
): Response {
  if (status === 404) {
    return jsonResponse(notFoundPayload, 404);
  }
  if (status === 503) {
    return jsonResponse(
      {
        error: "SUPERCELL_MAINTENANCE",
        message: "Supercell API is currently under maintenance.",
      },
      503,
    );
  }
  return jsonResponse(
    {
      error: "UPSTREAM_ERROR",
      upstreamStatus: status,
      message: "Upstream Supercell API request failed.",
    },
    502,
  );
}

function makeUpstreamFetcher(
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
  bypassCacheRead: boolean,
): <T>(path: string, ttlSec: number) => Promise<UpstreamResult<T>> {
  const baseUrl = getUpstreamBaseUrl(env);
  const apiKey = env.SUPERCELL_API_KEY?.trim() ?? "";
  const cache = getEdgeCache();

  return async <T>(path: string, ttlSec: number): Promise<UpstreamResult<T>> => {
    const targetUrl = `${baseUrl}${path}`;
    const cacheKey = new Request(targetUrl, { method: "GET" });

    if (cache && ttlSec > 0 && !bypassCacheRead) {
      const cached = await cache.match(cacheKey);
      if (cached) {
        try {
          const data = (await cached.json()) as T;
          return { status: 200, data };
        } catch {
          // Ignore corrupt cache entry and refetch upstream.
        }
      }
    }

    try {
      const upstreamRes = await fetchImpl(targetUrl, {
        method: "GET",
        headers: {
          Authorization: `Bearer ${apiKey}`,
          Accept: "application/json",
        },
      });

      if (upstreamRes.status !== 200) {
        await upstreamRes.body?.cancel();
        return { status: upstreamRes.status, data: null };
      }

      const data = (await upstreamRes.json()) as T;
      if (cache && ttlSec > 0) {
        const toCache = jsonResponse(data, 200, {
          "Cache-Control": `public, max-age=${ttlSec}`,
        });
        ctx.waitUntil(
          cache.put(cacheKey, toCache).catch((err: unknown) => {
            console.error(
              JSON.stringify({
                level: "error",
                message: "edge cache put failed",
                path,
                error: err instanceof Error ? err.message : String(err),
              }),
            );
          }),
        );
      }
      return { status: 200, data };
    } catch (err) {
      console.error(
        JSON.stringify({
          level: "error",
          message: "upstream fetch failed",
          path,
          error: err instanceof Error ? err.message : String(err),
        }),
      );
      return {
        status: 502,
        data: null,
        errorText: err instanceof Error ? err.message : String(err),
      };
    }
  };
}

function buildBundleCacheKey(requestUrl: URL): Request {
  const normalized = new URL(requestUrl.toString());
  normalized.searchParams.delete("refresh");
  return new Request(normalized.toString(), { method: "GET" });
}

function extractRaidItems(data: RawRaidSeasonsResponse | RawRaidSeason[] | null): RawRaidSeason[] | undefined {
  if (!data) return undefined;
  return Array.isArray(data) ? data : data.items;
}

async function handleHealth(env: WorkerEnv): Promise<Response> {
  const baseUrl = getUpstreamBaseUrl(env);
  return jsonResponse({
    ok: true,
    service: SERVICE_NAME,
    version: SERVICE_VERSION,
    configured: Boolean(env.SUPERCELL_API_KEY?.trim()),
    upstreamHost: getUpstreamHost(baseUrl),
    whitelistIpHint: getWhitelistIpHint(env),
    serverTimeEpochSec: Math.floor(Date.now() / 1000),
  });
}

async function handleBundle(
  rawTag: string,
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const playerTag = normalizeTag(rawTag);
  if (!playerTag) {
    return jsonResponse(
      { error: "INVALID_TAG", message: "Invalid Clash of Clans player tag." },
      400,
    );
  }

  if (!env.SUPERCELL_API_KEY?.trim()) {
    return missingApiKeyResponse(env);
  }

  const refresh = url.searchParams.get("refresh") === "1";
  const cache = getEdgeCache();
  const bundleCacheKey = buildBundleCacheKey(url);

  if (cache && !refresh) {
    const cached = await cache.match(bundleCacheKey);
    if (cached) {
      const hitHeaders = new Headers(cached.headers);
      for (const [k, v] of Object.entries(CORS_HEADERS)) {
        hitHeaders.set(k, v);
      }
      hitHeaders.set("X-Cache", "HIT");
      return new Response(cached.body, {
        status: cached.status,
        headers: hitHeaders,
      });
    }
  }

  const fetchUpstream = makeUpstreamFetcher(env, ctx, fetchImpl, refresh);
  const playerRes = await fetchUpstream<RawPlayer>(
    `/players/${encodeTag(playerTag)}`,
    PLAYER_CACHE_TTL_SEC,
  );

  if (playerRes.status !== 200 || !playerRes.data) {
    return upstreamErrorResponse(playerRes.status, {
      error: "PLAYER_NOT_FOUND",
      cnServerHint: true,
      message: "Player not found on Global server (Tencent CN accounts are isolated).",
    });
  }

  const rawPlayer = playerRes.data;
  let rawClan: RawClan | null = null;
  let war = emptyWarSnapshot("notInWar");
  let raid = normalizeRaidSeason(undefined, playerTag);

  if (rawPlayer.clan?.tag) {
    const encodedClan = encodeTag(rawPlayer.clan.tag);
    const [clanRes, resolvedWar, raidRes] = await Promise.all([
      fetchUpstream<RawClan>(`/clans/${encodedClan}`, CLAN_CACHE_TTL_SEC),
      resolveWarOrCwl(rawPlayer.clan.tag, playerTag, fetchUpstream),
      fetchUpstream<RawRaidSeasonsResponse | RawRaidSeason[]>(
        `/clans/${encodedClan}/capitalraidseasons?limit=6`,
        RAID_CACHE_TTL_SEC,
      ),
    ]);

    if (clanRes.status === 200 && clanRes.data) {
      rawClan = clanRes.data;
    }
    war = resolvedWar;
    if (raidRes.status === 200) {
      raid = normalizeRaidSeason(extractRaidItems(raidRes.data), playerTag, rawPlayer.townHallLevel ?? null);
    }
  }

  const bundle: BundleResponse = {
    fetchedAt: Math.floor(Date.now() / 1000),
    player: normalizePlayer(rawPlayer, rawClan),
    war,
    raid,
  };

  const response = jsonResponse(bundle, 200, {
    "Cache-Control": `public, max-age=${BUNDLE_CACHE_TTL_SEC}`,
    "X-Cache": "MISS",
  });

  if (env.LIBRARY_DB) {
    ctx.waitUntil(recordDailySnapshot(env, bundle.player));
  }

  if (cache) {
    const cacheCopy = jsonResponse(bundle, 200, {
      "Cache-Control": `public, max-age=${BUNDLE_CACHE_TTL_SEC}`,
    });
    ctx.waitUntil(
      cache.put(bundleCacheKey, cacheCopy).catch((err: unknown) => {
        console.error(
          JSON.stringify({
            level: "error",
            message: "bundle cache put failed",
            playerTag,
            error: err instanceof Error ? err.message : String(err),
          }),
        );
      }),
    );
  }

  return response;
}

async function handlePlayer(
  rawTag: string,
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const playerTag = normalizeTag(rawTag);
  if (!playerTag) {
    return jsonResponse(
      { error: "INVALID_TAG", message: "Invalid Clash of Clans player tag." },
      400,
    );
  }

  if (!env.SUPERCELL_API_KEY?.trim()) {
    return missingApiKeyResponse(env);
  }

  const refresh = url.searchParams.get("refresh") === "1";
  const fetchUpstream = makeUpstreamFetcher(env, ctx, fetchImpl, refresh);
  const playerRes = await fetchUpstream<RawPlayer>(
    `/players/${encodeTag(playerTag)}`,
    PLAYER_CACHE_TTL_SEC,
  );

  if (playerRes.status !== 200 || !playerRes.data) {
    return upstreamErrorResponse(playerRes.status, {
      error: "PLAYER_NOT_FOUND",
      cnServerHint: true,
      message: "Player not found on Global server (Tencent CN accounts are isolated).",
    });
  }

  let rawClan: RawClan | null = null;
  if (playerRes.data.clan?.tag) {
    const clanRes = await fetchUpstream<RawClan>(
      `/clans/${encodeTag(playerRes.data.clan.tag)}`,
      CLAN_CACHE_TTL_SEC,
    );
    if (clanRes.status === 200 && clanRes.data) {
      rawClan = clanRes.data;
    }
  }

  return jsonResponse({
    fetchedAt: Math.floor(Date.now() / 1000),
    player: normalizePlayer(playerRes.data, rawClan),
  });
}

async function handleClanWar(
  rawClanTag: string,
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const clanTag = normalizeTag(rawClanTag);
  if (!clanTag) {
    return jsonResponse(
      { error: "INVALID_TAG", message: "Invalid Clash of Clans clan tag." },
      400,
    );
  }

  if (!env.SUPERCELL_API_KEY?.trim()) {
    return missingApiKeyResponse(env);
  }

  const rawPlayerTag = url.searchParams.get("playerTag");
  const playerTag = rawPlayerTag ? normalizeTag(rawPlayerTag) : null;
  const refresh = url.searchParams.get("refresh") === "1";
  const fetchUpstream = makeUpstreamFetcher(env, ctx, fetchImpl, refresh);

  const war = await resolveWarOrCwl(clanTag, playerTag, fetchUpstream);
  return jsonResponse({
    fetchedAt: Math.floor(Date.now() / 1000),
    war,
  });
}

async function handleClanRaid(
  rawClanTag: string,
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const clanTag = normalizeTag(rawClanTag);
  if (!clanTag) {
    return jsonResponse(
      { error: "INVALID_TAG", message: "Invalid Clash of Clans clan tag." },
      400,
    );
  }

  if (!env.SUPERCELL_API_KEY?.trim()) {
    return missingApiKeyResponse(env);
  }

  const rawPlayerTag = url.searchParams.get("playerTag");
  const playerTag = rawPlayerTag ? normalizeTag(rawPlayerTag) : null;
  const refresh = url.searchParams.get("refresh") === "1";
  const fetchUpstream = makeUpstreamFetcher(env, ctx, fetchImpl, refresh);

  const raidRes = await fetchUpstream<RawRaidSeasonsResponse | RawRaidSeason[]>(
    `/clans/${encodeTag(clanTag)}/capitalraidseasons?limit=6`,
    RAID_CACHE_TTL_SEC,
  );

  if (raidRes.status !== 200 || !raidRes.data) {
    return upstreamErrorResponse(raidRes.status, {
      error: "CLAN_NOT_FOUND",
      message: "Clan not found.",
    });
  }

  return jsonResponse({
    fetchedAt: Math.floor(Date.now() / 1000),
    raid: normalizeRaidSeason(extractRaidItems(raidRes.data), playerTag),
  });
}

interface RawWarLogResponse {
  items?: RawWarLogEntry[];
}

async function handleClanWarLog(
  rawClanTag: string,
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const clanTag = normalizeTag(rawClanTag);
  if (!clanTag) {
    return jsonResponse({ error: "INVALID_TAG", message: "Invalid Clash of Clans clan tag." }, 400);
  }
  if (!env.SUPERCELL_API_KEY?.trim()) {
    return missingApiKeyResponse(env);
  }
  const refresh = url.searchParams.get("refresh") === "1";
  const fetchUpstream = makeUpstreamFetcher(env, ctx, fetchImpl, refresh);
  const res = await fetchUpstream<RawWarLogResponse | RawWarLogEntry[]>(
    `/clans/${encodeTag(clanTag)}/warlog?limit=20`,
    1800,
  );
  if (res.status === 403) {
    return jsonResponse({
      fetchedAt: Math.floor(Date.now() / 1000),
      clanTag,
      isPrivate: true,
      wins: 0,
      losses: 0,
      ties: 0,
      winRatePct: 0,
      avgDestruction: 0,
      items: [],
    });
  }
  if (res.status !== 200 || !res.data) {
    return upstreamErrorResponse(res.status, {
      error: "CLAN_NOT_FOUND",
      message: "Clan not found.",
    });
  }
  const rawItems = Array.isArray(res.data) ? res.data : (res.data.items ?? []);
  let wins = 0;
  let losses = 0;
  let ties = 0;
  let destSum = 0;
  let destCount = 0;
  const items = rawItems.map((entry) => {
    const result = entry.result ?? "unknown";
    if (result === "win") wins += 1;
    else if (result === "lose") losses += 1;
    else if (result === "tie") ties += 1;
    const dest = entry.clan?.destructionPercentage ?? 0;
    if (typeof entry.clan?.destructionPercentage === "number") {
      destSum += dest;
      destCount += 1;
    }
    return {
      result,
      endTime: parseCocTime(entry.endTime),
      teamSize: entry.teamSize ?? 0,
      attacksPerMember: entry.attacksPerMember ?? 2,
      battleModifier: entry.battleModifier ?? null,
      clanStars: entry.clan?.stars ?? 0,
      clanDestruction: Math.round(dest * 100) / 100,
      opponentName: entry.opponent?.name ?? "-",
      opponentTag: entry.opponent?.tag ?? null,
      opponentBadgeUrl: entry.opponent?.badgeUrls?.medium ?? entry.opponent?.badgeUrls?.small ?? null,
      opponentStars: entry.opponent?.stars ?? 0,
      opponentDestruction: Math.round((entry.opponent?.destructionPercentage ?? 0) * 100) / 100,
    };
  });
  const totalDecided = wins + losses + ties;
  return jsonResponse({
    fetchedAt: Math.floor(Date.now() / 1000),
    clanTag,
    isPrivate: false,
    wins,
    losses,
    ties,
    winRatePct: totalDecided > 0 ? Math.round((wins / totalDecided) * 1000) / 10 : 0,
    avgDestruction: destCount > 0 ? Math.round((destSum / destCount) * 10) / 10 : 0,
    items,
  });
}

async function handleVerifyToken(
  rawTag: string,
  request: Request,
  env: WorkerEnv,
  fetchImpl: typeof fetch,
): Promise<Response> {
  const playerTag = normalizeTag(rawTag);
  if (!playerTag) {
    return jsonResponse({ error: "INVALID_TAG", message: "Invalid Clash of Clans player tag." }, 400);
  }
  if (!env.SUPERCELL_API_KEY?.trim()) {
    return missingApiKeyResponse(env);
  }
  let body: { token?: string };
  try {
    body = (await request.json()) as { token?: string };
  } catch {
    return jsonResponse({ error: "INVALID_JSON", message: "Invalid JSON body." }, 400);
  }
  const token = body.token?.trim();
  if (!token) {
    return jsonResponse({ error: "MISSING_TOKEN", message: "Missing player API token." }, 400);
  }
  const targetUrl = `${getUpstreamBaseUrl(env)}/players/${encodeTag(playerTag)}/verifytoken`;
  try {
    const upstreamRes = await fetchImpl(targetUrl, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${env.SUPERCELL_API_KEY.trim()}`,
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: JSON.stringify({ token }),
    });
    if (!upstreamRes.ok) {
      await upstreamRes.body?.cancel();
      return upstreamErrorResponse(upstreamRes.status, {
        error: "PLAYER_NOT_FOUND",
        cnServerHint: true,
        message: "Player not found.",
      });
    }
    const data = (await upstreamRes.json()) as { tag?: string; status?: string };
    return jsonResponse({
      tag: data.tag ?? playerTag,
      status: data.status ?? "invalid",
      valid: data.status === "ok",
    });
  } catch {
    return jsonResponse({ error: "UPSTREAM_ERROR", message: "Upstream verify request failed." }, 502);
  }
}

/**
 * Creates the Cloudflare Worker fetch handler with an injectable `fetch` implementation for testing.
 */
export function createHandler(fetchImpl: typeof fetch = fetch): ExportedHandler<WorkerEnv> {
  return {
    async fetch(request: Request, env: WorkerEnv, ctx: ExecutionContext): Promise<Response> {
      const url = new URL(request.url);
      const pathname = url.pathname;

      try {
        if (request.method === "OPTIONS") {
          return new Response(null, { status: 204, headers: CORS_HEADERS });
        }

        const verifyMatch = /^\/v1\/player\/([^/]+)\/verify\/?$/.exec(pathname);
        const isPostAllowed =
          request.method === "POST" &&
          (pathname === "/v1/library/event" ||
            pathname === "/v1/library/event/" ||
            pathname === "/v1/library/admin/sync" ||
            pathname === "/v1/library/admin/sync/" ||
            Boolean(verifyMatch));

        if (request.method !== "GET" && !isPostAllowed) {
          return jsonResponse(
            { error: "METHOD_NOT_ALLOWED", message: "Method not allowed for this route." },
            405,
            { Allow: "GET, POST, OPTIONS" },
          );
        }

        if (pathname === "/health" || pathname === "/health/") {
          const res = await handleHealth(env);
          console.log(
            JSON.stringify({
              level: "info",
              method: request.method,
              path: pathname,
              status: res.status,
            }),
          );
          return res;
        }

        const mediaMatch = /^\/v1\/library\/media\/(.+)$/.exec(pathname);
        if (request.method === "GET" && mediaMatch?.[1]) {
          return await handleLibraryMedia(mediaMatch[1], request, env, ctx);
        }

        if (request.method === "POST" && (pathname === "/v1/library/admin/sync" || pathname === "/v1/library/admin/sync/")) {
          return await handleAdminSync(request, url, env, fetchImpl, timingSafeEqualSha256);
        }

        if (pathname.startsWith("/v1/")) {
          const authError = await authorizeClient(request, env);
          if (authError) {
            console.log(
              JSON.stringify({
                level: "warn",
                method: request.method,
                path: pathname,
                status: authError.status,
              }),
            );
            return authError;
          }
        }

        let response: Response;
        const bundleMatch = /^\/v1\/bundle\/([^/]+)\/?$/.exec(pathname);
        const playerMatch = /^\/v1\/player\/([^/]+)\/?$/.exec(pathname);
        const snapshotsMatch = /^\/v1\/player\/([^/]+)\/snapshots\/?$/.exec(pathname);
        const warMatch = /^\/v1\/clan\/([^/]+)\/war\/?$/.exec(pathname);
        const warlogMatch = /^\/v1\/clan\/([^/]+)\/warlog\/?$/.exec(pathname);
        const raidMatch = /^\/v1\/clan\/([^/]+)\/raid\/?$/.exec(pathname);
        const clanGamesMatch = /^\/v1\/clan\/([^/]+)\/clangames\/?$/.exec(pathname);
        const insightsMatch = /^\/v1\/insights\/([^/]+)\/?$/.exec(pathname);
        const libDetailMatch = /^\/v1\/library\/detail\/(base|army)\/([^/]+)\/?$/.exec(pathname);

        if (request.method === "POST" && verifyMatch?.[1]) {
          response = await handleVerifyToken(verifyMatch[1], request, env, fetchImpl);
        } else if (bundleMatch?.[1]) {
          response = await handleBundle(bundleMatch[1], url, env, ctx, fetchImpl);
        } else if (snapshotsMatch?.[1]) {
          response = await handlePlayerSnapshots(snapshotsMatch[1], url, env);
        } else if (playerMatch?.[1]) {
          response = await handlePlayer(playerMatch[1], url, env, ctx, fetchImpl);
        } else if (warMatch?.[1]) {
          response = await handleClanWar(warMatch[1], url, env, ctx, fetchImpl);
        } else if (warlogMatch?.[1]) {
          response = await handleClanWarLog(warlogMatch[1], url, env, ctx, fetchImpl);
        } else if (raidMatch?.[1]) {
          response = await handleClanRaid(raidMatch[1], url, env, ctx, fetchImpl);
        } else if (clanGamesMatch?.[1]) {
          response = await handleClanGames(clanGamesMatch[1], env);
        } else if (insightsMatch?.[1]) {
          response = await handlePlayerInsights(insightsMatch[1], url, env, ctx, fetchImpl);
        } else if (request.method === "GET" && (pathname === "/v1/events/meta" || pathname === "/v1/events/meta/")) {
          response = await handleEventsMeta(url, env, ctx, fetchImpl, parseCocTime, getUpstreamBaseUrl);
        } else if (request.method === "GET" && (pathname === "/v1/static/lookup" || pathname === "/v1/static/lookup/")) {
          response = await handleStaticLookup(url, env, ctx, fetchImpl);
        } else if (request.method === "GET" && (pathname === "/v1/library/meta" || pathname === "/v1/library/meta/")) {
          response = await handleLibraryMeta(env);
        } else if (request.method === "GET" && (pathname === "/v1/library/bases" || pathname === "/v1/library/bases/")) {
          response = await handleListBases(url, env);
        } else if (request.method === "GET" && (pathname === "/v1/library/armies" || pathname === "/v1/library/armies/")) {
          response = await handleListArmies(url, env);
        } else if (request.method === "GET" && libDetailMatch?.[1] && libDetailMatch?.[2]) {
          response = await handleLibraryDetail(libDetailMatch[1], libDetailMatch[2], url, env);
        } else if (request.method === "POST" && (pathname === "/v1/library/event" || pathname === "/v1/library/event/")) {
          response = await handleLibraryEvent(request, env);
        } else {
          response = jsonResponse({ error: "NOT_FOUND", message: "Route not found." }, 404);
        }

        console.log(
          JSON.stringify({
            level: "info",
            method: request.method,
            path: pathname,
            status: response.status,
          }),
        );
        return response;
      } catch (err) {
        console.error(
          JSON.stringify({
            level: "error",
            message: "unhandled worker error",
            method: request.method,
            path: pathname,
            error: err instanceof Error ? err.message : String(err),
          }),
        );
        return jsonResponse(
          { error: "INTERNAL_ERROR", message: "Internal server error." },
          500,
        );
      }
    },
    async scheduled(_controller: ScheduledController, env: WorkerEnv, ctx: ExecutionContext): Promise<void> {
      ctx.waitUntil(
        Promise.all([
          runLibrarySync(env, fetchImpl, { mode: "cron" }).then((summary) => {
            console.log(JSON.stringify({ level: "info", message: "scheduled library sync", summary }));
          }),
          syncOfficialNews(env, fetchImpl).then((news) => {
            console.log(JSON.stringify({ level: "info", message: "scheduled news sync", count: news.length }));
          }),
        ]),
      );
    },
  };
}

export default createHandler() satisfies ExportedHandler<WorkerEnv>;
