import type { WorkerEnv } from "./types.ts";

const DEFAULT_BLOG_URL = "https://supercell.com/en/games/clashofclans/blog/";
const EVENTS_CACHE_TTL_SEC = 1800;
const GOLDPASS_CACHE_TTL_SEC = 21600;

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-CCBuddy-Token, X-Sync-Secret",
};

export interface OfficialNewsItem {
  id: string;
  title: string;
  url: string;
  category: string;
  thumbnailUrl: string | null;
  publishedAt: number;
}

interface RawGoldPassSeason {
  startTime?: string;
  endTime?: string;
}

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

function stableNewsId(url: string): string {
  let h1 = 0x811c9dc5;
  for (let i = 0; i < url.length; i += 1) {
    h1 ^= url.charCodeAt(i);
    h1 = Math.imul(h1, 0x01000193);
  }
  return `news_${(h1 >>> 0).toString(16).padStart(8, "0")}`;
}

export function parseSupercellBlogHtml(html: string): OfficialNewsItem[] {
  const match = /<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)<\/script>/i.exec(html);
  if (!match?.[1]) return [];
  try {
    const data = JSON.parse(match[1]) as {
      props?: {
        pageProps?: {
          articles?: Array<{
            title?: string;
            linkUrl?: string;
            publishDate?: string;
            category?: string;
            thumbnail?: { imgUrl?: string };
          }>;
        };
      };
    };
    const articles = data.props?.pageProps?.articles ?? [];
    const out: OfficialNewsItem[] = [];
    for (const a of articles) {
      const title = a.title?.trim();
      const rawUrl = a.linkUrl?.trim();
      if (!title || !rawUrl) continue;
      const fullUrl = rawUrl.startsWith("http") ? rawUrl : `https://supercell.com${rawUrl}`;
      const ms = a.publishDate ? Date.parse(a.publishDate) : Date.now();
      const publishedAt = Number.isFinite(ms) ? Math.floor(ms / 1000) : Math.floor(Date.now() / 1000);
      out.push({
        id: stableNewsId(fullUrl),
        title,
        url: fullUrl,
        category: a.category?.trim() || "News",
        thumbnailUrl: a.thumbnail?.imgUrl?.trim() || null,
        publishedAt,
      });
    }
    return out.slice(0, 20);
  } catch {
    return [];
  }
}

export async function syncOfficialNews(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
): Promise<OfficialNewsItem[]> {
  const blogUrl = env.NEWS_BLOG_URL?.trim() || DEFAULT_BLOG_URL;
  let items: OfficialNewsItem[] = [];
  try {
    const res = await fetchImpl(blogUrl, {
      method: "GET",
      headers: { "User-Agent": "CCBuddy-NewsSync/1.0" },
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) {
      await res.body?.cancel();
      return [];
    }
    const html = await res.text();
    items = parseSupercellBlogHtml(html);
  } catch {
    return [];
  }

  const db = env.LIBRARY_DB;
  if (db && items.length > 0) {
    const now = Math.floor(Date.now() / 1000);
    try {
      const stmts = items.map((item) =>
        db
          .prepare(
            `INSERT INTO official_news (id, title, url, category, thumbnail_url, published_at, synced_at)
             VALUES (?, ?, ?, ?, ?, ?, ?)
             ON CONFLICT(id) DO UPDATE SET
               title = excluded.title,
               url = excluded.url,
               category = excluded.category,
               thumbnail_url = COALESCE(excluded.thumbnail_url, official_news.thumbnail_url),
               published_at = excluded.published_at,
               synced_at = excluded.synced_at`,
          )
          .bind(item.id, item.title, item.url, item.category, item.thumbnailUrl, item.publishedAt, now),
      );
      await db.batch(stmts);
    } catch {
      // Ignore if 0002 migration has not been applied yet
    }
  }
  return items;
}

export async function handleEventsMeta(
  url: URL,
  env: WorkerEnv,
  ctx: ExecutionContext,
  fetchImpl: typeof fetch,
  parseCocTime: (raw?: string | null) => number | null,
  getUpstreamBaseUrl: (env: WorkerEnv) => string,
): Promise<Response> {
  const refresh = url.searchParams.get("refresh") === "1";
  const cache =
    typeof caches !== "undefined" ? (caches as CacheStorage & { default?: Cache }).default ?? null : null;
  const normUrl = new URL(url.toString());
  normUrl.searchParams.delete("refresh");
  const cacheKey = new Request(normUrl.toString(), { method: "GET" });

  if (cache && !refresh) {
    const cached = await cache.match(cacheKey);
    if (cached) {
      const headers = new Headers(cached.headers);
      for (const [k, v] of Object.entries(CORS_HEADERS)) headers.set(k, v);
      headers.set("X-Cache", "HIT");
      return new Response(cached.body, { status: cached.status, headers });
    }
  }

  let maintenance = false;
  let goldPassStart: number | null = null;
  let goldPassEnd: number | null = null;

  const apiKey = env.SUPERCELL_API_KEY?.trim();
  if (apiKey) {
    const gpUrl = `${getUpstreamBaseUrl(env)}/goldpass/seasons/current`;
    try {
      const gpRes = await fetchImpl(gpUrl, {
        method: "GET",
        headers: {
          Authorization: `Bearer ${apiKey}`,
          Accept: "application/json",
        },
        signal: AbortSignal.timeout(6000),
      });
      if (gpRes.status === 503) {
        maintenance = true;
        await gpRes.body?.cancel();
      } else if (gpRes.ok) {
        const gp = (await gpRes.json()) as RawGoldPassSeason;
        goldPassStart = parseCocTime(gp.startTime);
        goldPassEnd = parseCocTime(gp.endTime);
      } else {
        await gpRes.body?.cancel();
      }
    } catch {
      // Graceful fallback when upstream fails
    }
  }

  let news: OfficialNewsItem[] = [];
  const db = env.LIBRARY_DB;
  if (db) {
    try {
      const rows = await db
        .prepare(
          `SELECT id, title, url, category, thumbnail_url, published_at
           FROM official_news
           ORDER BY published_at DESC
           LIMIT 12`,
        )
        .all<{
          id: string;
          title: string;
          url: string;
          category: string;
          thumbnail_url: string | null;
          published_at: number;
        }>();
      news = (rows.results ?? []).map((r) => ({
        id: r.id,
        title: r.title,
        url: r.url,
        category: r.category,
        thumbnailUrl: r.thumbnail_url,
        publishedAt: r.published_at,
      }));
    } catch {
      news = [];
    }
  }

  if (news.length === 0 || refresh) {
    const fresh = await syncOfficialNews(env, fetchImpl);
    if (fresh.length > 0) news = fresh.slice(0, 12);
  }

  const payload = {
    fetchedAt: Math.floor(Date.now() / 1000),
    maintenance,
    goldPass: {
      startTime: goldPassStart,
      endTime: goldPassEnd,
    },
    news,
  };

  const ttl = maintenance ? 60 : Math.min(EVENTS_CACHE_TTL_SEC, GOLDPASS_CACHE_TTL_SEC);
  const response = jsonRes(payload, 200, {
    "Cache-Control": `public, max-age=${ttl}`,
    "X-Cache": "MISS",
  });
  if (cache && !maintenance) {
    ctx.waitUntil(
      cache.put(cacheKey, jsonRes(payload, 200, { "Cache-Control": `public, max-age=${ttl}` })).catch(() => {}),
    );
  }
  return response;
}
