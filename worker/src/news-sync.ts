import type { WorkerEnv } from "./types.ts";

const DEFAULT_BLOG_URL = "https://supercell.com/en/games/clashofclans/blog/";
const DEFAULT_BLOG_URL_ZH = "https://supercell.com/en/games/clashofclans/zh-hans/blog/";
const EVENTS_CACHE_TTL_SEC = 1800;
const GOLDPASS_CACHE_TTL_SEC = 21600;
const SEASON_ARTICLE_MAX_AGE_SEC = 45 * 86400;
const SEASON_EVENT_RETENTION_SEC = 45 * 86400;
const SEASON_EVENT_QUERY_WINDOW_SEC = 7 * 86400;

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-CCBuddy-Token, X-Sync-Secret",
};

const MONTH_INDEX: Record<string, number> = {
  january: 1,
  february: 2,
  march: 3,
  april: 4,
  may: 5,
  june: 6,
  july: 7,
  august: 8,
  september: 9,
  october: 10,
  november: 11,
  december: 12,
};

const EN_SCHEDULE_RE =
  /^(January|February|March|April|May|June|July|August|September|October|November|December)\s+(\d{1,2})(?:\s*[-–—]\s*(?:(January|February|March|April|May|June|July|August|September|October|November|December)\s+)?(\d{1,2}))?\s*:\s*(.+)$/i;

const ZH_SCHEDULE_RE =
  /^(\d{1,2})\s*月\s*(\d{1,2})\s*日?(?:\s*(?:至|到|-|–|—|~)\s*(?:(\d{1,2})\s*月\s*)?(\d{1,2})\s*日)?\s*[：:]\s*(.+)$/;

const SEASON_TITLE_HINT_RE = /has begun|season|calendar|event|开启|赛季|活动/i;

export interface OfficialNewsItem {
  id: string;
  title: string;
  url: string;
  titleZh?: string | null;
  urlZh?: string | null;
  category: string;
  thumbnailUrl: string | null;
  publishedAt: number;
}

interface ParsedBlogEntry extends OfficialNewsItem {
  contentId: string | null;
}

export type SeasonalEventKind = "event" | "cosmetic" | "cycle";

export interface SeasonalEventItem {
  id: string;
  titleEn: string;
  titleZh: string;
  summaryEn: string;
  summaryZh: string;
  kind: SeasonalEventKind;
  startAt: number;
  endAt: number;
  sourceUrlEn: string;
  sourceUrlZh: string | null;
  seasonTitleEn: string;
  seasonTitleZh: string;
}

export interface ParsedSeasonEventLine {
  title: string;
  summary: string;
  startAt: number;
  endAt: number;
}

export interface ParsedSeasonArticle {
  title: string;
  events: ParsedSeasonEventLine[];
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

function fnv1aHex(input: string): string {
  let h1 = 0x811c9dc5;
  for (let i = 0; i < input.length; i += 1) {
    h1 ^= input.charCodeAt(i);
    h1 = Math.imul(h1, 0x01000193);
  }
  return (h1 >>> 0).toString(16).padStart(8, "0");
}

function stableNewsId(url: string): string {
  return `news_${fnv1aHex(url)}`;
}

function stableSeasonalEventId(seasonKey: string, startAt: number, endAt: number, seq: number): string {
  return `se_${fnv1aHex(`${seasonKey}:${startAt}:${endAt}:${seq}`)}`;
}

function safeAbsoluteSupercellUrl(rawUrl: string): string {
  const trimmed = rawUrl.trim();
  const full = trimmed.startsWith("http") ? trimmed : `https://supercell.com${trimmed}`;
  return /[^\x20-\x7E]/.test(full) ? encodeURI(full) : full;
}

function cleanInlineMarkdown(raw: string): string {
  return raw
    .replace(/\*\*/g, "")
    .replace(/_([^_]+)_/g, "$1")
    .replace(/\s+/g, " ")
    .trim();
}

function extractNextData(html: string): Record<string, unknown> | null {
  const match = /<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)<\/script>/i.exec(html);
  if (!match?.[1]) return null;
  try {
    return JSON.parse(match[1]) as Record<string, unknown>;
  } catch {
    return null;
  }
}

function parseSupercellBlogEntries(html: string): ParsedBlogEntry[] {
  const data = extractNextData(html) as {
    props?: {
      pageProps?: {
        articles?: Array<{
          id?: string;
          title?: string;
          linkUrl?: string;
          publishDate?: string;
          category?: string;
          thumbnail?: { imgUrl?: string };
        }>;
      };
    };
  } | null;
  const articles = data?.props?.pageProps?.articles ?? [];
  const out: ParsedBlogEntry[] = [];
  for (const a of articles) {
    const title = a.title?.trim();
    const rawUrl = a.linkUrl?.trim();
    if (!title || !rawUrl) continue;
    const fullUrl = safeAbsoluteSupercellUrl(rawUrl);
    const ms = a.publishDate ? Date.parse(a.publishDate) : Date.now();
    const publishedAt = Number.isFinite(ms) ? Math.floor(ms / 1000) : Math.floor(Date.now() / 1000);
    out.push({
      id: stableNewsId(fullUrl),
      contentId: a.id?.trim() || null,
      title,
      url: fullUrl,
      category: a.category?.trim() || "News",
      thumbnailUrl: a.thumbnail?.imgUrl?.trim() || null,
      publishedAt,
    });
  }
  return out.slice(0, 20);
}

export function parseSupercellBlogHtml(html: string): OfficialNewsItem[] {
  return parseSupercellBlogEntries(html).map(({ contentId: _contentId, ...item }) => item);
}

function pairBilingualBlogEntries(enEntries: ParsedBlogEntry[], zhEntries: ParsedBlogEntry[]): ParsedBlogEntry[] {
  const zhByContentId = new Map<string, ParsedBlogEntry>();
  for (const z of zhEntries) {
    if (z.contentId && !zhByContentId.has(z.contentId)) {
      zhByContentId.set(z.contentId, z);
    }
  }
  const usedZh = new Set<string>();
  return enEntries.map((en) => {
    let matched: ParsedBlogEntry | undefined;
    if (en.contentId && zhByContentId.has(en.contentId)) {
      matched = zhByContentId.get(en.contentId);
    }
    if (!matched) {
      matched = zhEntries.find((z) => !usedZh.has(z.id) && Math.abs(z.publishedAt - en.publishedAt) <= 120);
    }
    if (matched) {
      usedZh.add(matched.id);
      return {
        ...en,
        titleZh: matched.title,
        urlZh: matched.url,
      };
    }
    return en;
  });
}

function collectParagraphs(node: unknown, out: string[]): void {
  if (!node || typeof node !== "object") return;
  if (Array.isArray(node)) {
    for (const item of node) collectParagraphs(item, out);
    return;
  }
  const record = node as { nodeType?: string; content?: unknown[] };
  if (record.nodeType === "paragraph" && Array.isArray(record.content)) {
    const raw = record.content
      .map((c) => {
        if (c && typeof c === "object" && "value" in c && typeof (c as { value?: unknown }).value === "string") {
          return (c as { value: string }).value;
        }
        return "";
      })
      .join("");
    const cleaned = cleanInlineMarkdown(raw);
    if (cleaned) out.push(cleaned);
    return;
  }
  for (const value of Object.values(record)) {
    collectParagraphs(value, out);
  }
}

function extractArticleParagraphs(html: string): {
  title: string;
  publishDate: string | null;
  paragraphs: string[];
} {
  const data = extractNextData(html) as {
    props?: {
      pageProps?: {
        title?: string;
        publishDate?: string;
        bodyCollection?: unknown;
      };
    };
  } | null;
  const pageProps = data?.props?.pageProps;
  const paragraphs: string[] = [];
  if (pageProps?.bodyCollection) {
    collectParagraphs(pageProps.bodyCollection, paragraphs);
  }
  return {
    title: pageProps?.title?.trim() ?? "",
    publishDate: pageProps?.publishDate?.trim() ?? null,
    paragraphs,
  };
}

function resolveAnchorEpochSec(publishDate: string | null, fallbackPublishedAt?: number): number {
  if (publishDate) {
    const ms = Date.parse(publishDate);
    if (Number.isFinite(ms)) return Math.floor(ms / 1000);
  }
  if (fallbackPublishedAt && Number.isFinite(fallbackPublishedAt) && fallbackPublishedAt > 0) {
    return fallbackPublishedAt;
  }
  return Math.floor(Date.now() / 1000);
}

function resolveEventWindowUtc(
  startMonth: number,
  startDay: number,
  endMonth: number | null,
  endDay: number | null,
  anchorEpochSec: number,
): { startAt: number; endAt: number } {
  const anchor = new Date(anchorEpochSec * 1000);
  const anchorYear = anchor.getUTCFullYear();
  const anchorMonth = anchor.getUTCMonth() + 1;
  const startYear = startMonth < anchorMonth - 6 ? anchorYear + 1 : anchorYear;
  const startAt = Math.floor(Date.UTC(startYear, startMonth - 1, startDay, 8, 0, 0) / 1000);

  if (endDay === null) {
    return { startAt, endAt: startAt + 86400 };
  }
  const resolvedEndMonth = endMonth ?? startMonth;
  const endYear = resolvedEndMonth < startMonth ? startYear + 1 : startYear;
  const endAt = Math.floor(Date.UTC(endYear, resolvedEndMonth - 1, endDay, 8, 0, 0) / 1000);
  if (endAt <= startAt) {
    return { startAt, endAt: startAt + 86400 };
  }
  return { startAt, endAt };
}

export function parseSupercellSeasonEventsEn(
  html: string,
  _sourceUrl: string,
  fallbackPublishedAt?: number,
): ParsedSeasonArticle {
  const { title, publishDate, paragraphs } = extractArticleParagraphs(html);
  const anchorEpochSec = resolveAnchorEpochSec(publishDate, fallbackPublishedAt);
  const events: ParsedSeasonEventLine[] = [];

  for (const para of paragraphs) {
    const m = EN_SCHEDULE_RE.exec(para);
    if (!m) continue;
    const startMonth = MONTH_INDEX[m[1]!.toLowerCase()];
    const startDay = Number.parseInt(m[2]!, 10);
    const endMonth = m[3] ? (MONTH_INDEX[m[3].toLowerCase()] ?? startMonth) : null;
    const endDay = m[4] ? Number.parseInt(m[4], 10) : null;
    const rest = m[5]?.trim() ?? "";
    if (!startMonth || !Number.isFinite(startDay) || startDay < 1 || startDay > 31 || !rest) continue;

    const { startAt, endAt } = resolveEventWindowUtc(startMonth, startDay, endMonth ?? null, endDay, anchorEpochSec);
    const splitMatch = /^(.+?)[.!?](?:\s+([\s\S]*))?$/.exec(rest);
    const rawTitle = splitMatch?.[1] ?? rest;
    const cleanedTitle = rawTitle.replace(/\[([^\]]+)\]/g, "$1").trim();
    const summary = (splitMatch?.[2] ?? "").trim();
    if (!cleanedTitle) continue;
    events.push({ title: cleanedTitle, summary, startAt, endAt });
  }

  return { title, events };
}

export function parseSupercellSeasonEventsZh(
  html: string,
  _sourceUrl: string,
  fallbackPublishedAt?: number,
): ParsedSeasonArticle {
  const { title, publishDate, paragraphs } = extractArticleParagraphs(html);
  const anchorEpochSec = resolveAnchorEpochSec(publishDate, fallbackPublishedAt);
  const events: ParsedSeasonEventLine[] = [];

  for (const para of paragraphs) {
    const m = ZH_SCHEDULE_RE.exec(para);
    if (!m) continue;
    const startMonth = Number.parseInt(m[1]!, 10);
    const startDay = Number.parseInt(m[2]!, 10);
    const endMonth = m[3] ? Number.parseInt(m[3], 10) : null;
    const endDay = m[4] ? Number.parseInt(m[4], 10) : null;
    const rest = m[5]?.trim() ?? "";
    if (
      !Number.isFinite(startMonth) ||
      startMonth < 1 ||
      startMonth > 12 ||
      !Number.isFinite(startDay) ||
      startDay < 1 ||
      startDay > 31 ||
      !rest
    ) {
      continue;
    }

    const { startAt, endAt } = resolveEventWindowUtc(startMonth, startDay, endMonth ?? null, endDay, anchorEpochSec);
    const splitMatch = /^(.+?)[。！？!?]\s*([\s\S]*)$/.exec(rest);
    const cleanedTitle = (splitMatch?.[1] ?? rest).trim();
    const summary = (splitMatch?.[2] ?? "").trim();
    if (!cleanedTitle) continue;
    events.push({ title: cleanedTitle, summary, startAt, endAt });
  }

  return { title, events };
}

export function classifySeasonalEventKind(titleEn: string, titleZh: string): SeasonalEventKind {
  if (
    /\b(gold pass|clan war league|clan games|raid weekend)\b/i.test(titleEn) ||
    /(黄金令牌|部落对战联赛|部落竞赛|都城突袭)/.test(titleZh)
  ) {
    return "cycle";
  }
  if (
    /\b(skin|scenery|cosmetics?|clashmas tree|snow arrives)\b|\((barbarian king|archer queen|grand warden|royal champion|minion prince|dragon duke)\)/i.test(
      titleEn,
    ) ||
    /(皮肤|场景|装扮|圣诞树|下雪了)/.test(titleZh)
  ) {
    return "cosmetic";
  }
  return "event";
}

export function mergeSeasonalEvents(
  seasonArticleId: string,
  seasonTitleEn: string,
  seasonTitleZh: string,
  sourceUrlEn: string,
  sourceUrlZh: string | null,
  enEvents: ParsedSeasonEventLine[],
  zhEvents: ParsedSeasonEventLine[],
): SeasonalEventItem[] {
  const zhByWindow = new Map<string, ParsedSeasonEventLine>();
  const zhCounts = new Map<string, number>();
  for (const z of zhEvents) {
    const winKey = `${z.startAt}_${z.endAt}`;
    const seq = zhCounts.get(winKey) ?? 0;
    zhCounts.set(winKey, seq + 1);
    zhByWindow.set(`${winKey}_${seq}`, z);
  }

  if (enEvents.length === 0 && zhEvents.length > 0) {
    const counts = new Map<string, number>();
    return zhEvents.map((z) => {
      const winKey = `${z.startAt}_${z.endAt}`;
      const seq = counts.get(winKey) ?? 0;
      counts.set(winKey, seq + 1);
      return {
        id: stableSeasonalEventId(seasonArticleId, z.startAt, z.endAt, seq),
        titleEn: z.title,
        titleZh: z.title,
        summaryEn: z.summary,
        summaryZh: z.summary,
        kind: classifySeasonalEventKind(z.title, z.title),
        startAt: z.startAt,
        endAt: z.endAt,
        sourceUrlEn: sourceUrlZh ?? sourceUrlEn,
        sourceUrlZh,
        seasonTitleEn: seasonTitleZh || seasonTitleEn,
        seasonTitleZh,
      };
    });
  }

  const enCounts = new Map<string, number>();
  return enEvents.map((en) => {
    const winKey = `${en.startAt}_${en.endAt}`;
    const seq = enCounts.get(winKey) ?? 0;
    enCounts.set(winKey, seq + 1);
    const zh = zhByWindow.get(`${winKey}_${seq}`);
    const titleZh = zh?.title || en.title;
    const summaryZh = zh?.summary || en.summary;
    return {
      id: stableSeasonalEventId(seasonArticleId, en.startAt, en.endAt, seq),
      titleEn: en.title,
      titleZh,
      summaryEn: en.summary,
      summaryZh,
      kind: classifySeasonalEventKind(en.title, titleZh),
      startAt: en.startAt,
      endAt: en.endAt,
      sourceUrlEn,
      sourceUrlZh,
      seasonTitleEn,
      seasonTitleZh: seasonTitleZh || seasonTitleEn,
    };
  });
}

async function fetchHtmlText(url: string, fetchImpl: typeof fetch): Promise<string | null> {
  try {
    const res = await fetchImpl(url, {
      method: "GET",
      headers: { "User-Agent": "CCBuddy-NewsSync/1.0" },
      signal: AbortSignal.timeout(10000),
    });
    if (!res.ok) {
      await res.body?.cancel();
      return null;
    }
    return await res.text();
  } catch {
    return null;
  }
}

function isPrioritySeasonCandidate(entry: ParsedBlogEntry): boolean {
  if (SEASON_TITLE_HINT_RE.test(entry.title) || (entry.titleZh && SEASON_TITLE_HINT_RE.test(entry.titleZh))) {
    return true;
  }
  const day = new Date(entry.publishedAt * 1000).getUTCDate();
  return day >= 1 && day <= 3;
}

async function syncOfficialNewsAndEvents(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
): Promise<{ news: OfficialNewsItem[]; seasonalEvents: SeasonalEventItem[] }> {
  const customBlogUrl = env.NEWS_BLOG_URL?.trim();
  const blogUrlEn = customBlogUrl || DEFAULT_BLOG_URL;
  const shouldFetchZh = !customBlogUrl;

  const [enHtml, zhHtml] = await Promise.all([
    fetchHtmlText(blogUrlEn, fetchImpl),
    shouldFetchZh ? fetchHtmlText(DEFAULT_BLOG_URL_ZH, fetchImpl) : Promise.resolve(null),
  ]);

  if (!enHtml) {
    return { news: [], seasonalEvents: [] };
  }

  const enEntries = parseSupercellBlogEntries(enHtml);
  const zhEntries = zhHtml ? parseSupercellBlogEntries(zhHtml) : [];
  const pairedEntries = pairBilingualBlogEntries(enEntries, zhEntries);
  const news: OfficialNewsItem[] = pairedEntries.map(({ contentId: _contentId, ...item }) => item);

  const now = Math.floor(Date.now() / 1000);
  const recentCandidates = pairedEntries
    .filter(
      (entry) =>
        entry.url.startsWith("https://supercell.com/") && now - entry.publishedAt <= SEASON_ARTICLE_MAX_AGE_SEC,
    )
    .slice(0, 8)
    .sort((a, b) => {
      const pa = isPrioritySeasonCandidate(a) ? 0 : 1;
      const pb = isPrioritySeasonCandidate(b) ? 0 : 1;
      if (pa !== pb) return pa - pb;
      return b.publishedAt - a.publishedAt;
    })
    .slice(0, 5);

  let seasonalEvents: SeasonalEventItem[] = [];
  for (const candidate of recentCandidates) {
    const [artEnHtml, artZhHtml] = await Promise.all([
      fetchHtmlText(candidate.url, fetchImpl),
      candidate.urlZh ? fetchHtmlText(candidate.urlZh, fetchImpl) : Promise.resolve(null),
    ]);
    if (!artEnHtml && !artZhHtml) continue;

    const parsedEn = artEnHtml
      ? parseSupercellSeasonEventsEn(artEnHtml, candidate.url, candidate.publishedAt)
      : { title: candidate.title, events: [] };
    const parsedZh = artZhHtml
      ? parseSupercellSeasonEventsZh(artZhHtml, candidate.urlZh ?? candidate.url, candidate.publishedAt)
      : { title: candidate.titleZh ?? "", events: [] };

    if (parsedEn.events.length >= 3 || parsedZh.events.length >= 3) {
      seasonalEvents = mergeSeasonalEvents(
        candidate.contentId || candidate.id,
        parsedEn.title || candidate.title,
        parsedZh.title || candidate.titleZh || parsedEn.title || candidate.title,
        candidate.url,
        candidate.urlZh ?? null,
        parsedEn.events,
        parsedZh.events,
      );
      break;
    }
  }

  const db = env.LIBRARY_DB;
  if (db && news.length > 0) {
    try {
      const newsStmts = news.map((item) =>
        db
          .prepare(
            `INSERT INTO official_news (id, title, url, title_zh, url_zh, category, thumbnail_url, published_at, synced_at)
             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
             ON CONFLICT(id) DO UPDATE SET
               title = excluded.title,
               url = excluded.url,
               title_zh = COALESCE(excluded.title_zh, official_news.title_zh),
               url_zh = COALESCE(excluded.url_zh, official_news.url_zh),
               category = excluded.category,
               thumbnail_url = COALESCE(excluded.thumbnail_url, official_news.thumbnail_url),
               published_at = excluded.published_at,
               synced_at = excluded.synced_at`,
          )
          .bind(
            item.id,
            item.title,
            item.url,
            item.titleZh ?? null,
            item.urlZh ?? null,
            item.category,
            item.thumbnailUrl,
            item.publishedAt,
            now,
          ),
      );
      await db.batch(newsStmts);
    } catch {
      // Ignore if migration has not been applied yet
    }
  }

  if (db && seasonalEvents.length > 0) {
    try {
      const eventStmts = seasonalEvents.map((ev) =>
        db
          .prepare(
            `INSERT INTO seasonal_events (
               id, title_en, title_zh, summary_en, summary_zh, kind, start_at, end_at,
               source_url_en, source_url_zh, season_title_en, season_title_zh, synced_at
             )
             VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
             ON CONFLICT(id) DO UPDATE SET
               title_en = excluded.title_en,
               title_zh = excluded.title_zh,
               summary_en = excluded.summary_en,
               summary_zh = excluded.summary_zh,
               kind = excluded.kind,
               start_at = excluded.start_at,
               end_at = excluded.end_at,
               source_url_en = excluded.source_url_en,
               source_url_zh = COALESCE(excluded.source_url_zh, seasonal_events.source_url_zh),
               season_title_en = excluded.season_title_en,
               season_title_zh = excluded.season_title_zh,
               synced_at = excluded.synced_at`,
          )
          .bind(
            ev.id,
            ev.titleEn,
            ev.titleZh,
            ev.summaryEn,
            ev.summaryZh,
            ev.kind,
            ev.startAt,
            ev.endAt,
            ev.sourceUrlEn,
            ev.sourceUrlZh,
            ev.seasonTitleEn,
            ev.seasonTitleZh,
            now,
          ),
      );
      eventStmts.push(
        db
          .prepare(`DELETE FROM seasonal_events WHERE end_at < ?`)
          .bind(now - SEASON_EVENT_RETENTION_SEC),
      );
      await db.batch(eventStmts);
    } catch {
      // Ignore if 0003 migration has not been applied yet
    }
  }

  return { news, seasonalEvents };
}

export async function syncOfficialNews(
  env: WorkerEnv,
  fetchImpl: typeof fetch,
): Promise<OfficialNewsItem[]> {
  const { news } = await syncOfficialNewsAndEvents(env, fetchImpl);
  return news;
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

  const now = Math.floor(Date.now() / 1000);
  let news: OfficialNewsItem[] = [];
  let seasonalEvents: SeasonalEventItem[] = [];
  const db = env.LIBRARY_DB;
  if (db) {
    try {
      const rows = await db
        .prepare(
          `SELECT id, title, url, title_zh, url_zh, category, thumbnail_url, published_at
           FROM official_news
           ORDER BY published_at DESC
           LIMIT 12`,
        )
        .all<{
          id: string;
          title: string;
          url: string;
          title_zh: string | null;
          url_zh: string | null;
          category: string;
          thumbnail_url: string | null;
          published_at: number;
        }>();
      news = (rows.results ?? []).map((r) => ({
        id: r.id,
        title: r.title,
        url: r.url,
        titleZh: r.title_zh,
        urlZh: r.url_zh,
        category: r.category,
        thumbnailUrl: r.thumbnail_url,
        publishedAt: r.published_at,
      }));
    } catch {
      news = [];
    }

    try {
      const rows = await db
        .prepare(
          `SELECT id, title_en, title_zh, summary_en, summary_zh, kind, start_at, end_at,
                  source_url_en, source_url_zh, season_title_en, season_title_zh
           FROM seasonal_events
           WHERE end_at >= ?
           ORDER BY start_at ASC, id ASC
           LIMIT 30`,
        )
        .bind(now - SEASON_EVENT_QUERY_WINDOW_SEC)
        .all<{
          id: string;
          title_en: string;
          title_zh: string;
          summary_en: string;
          summary_zh: string;
          kind: SeasonalEventKind;
          start_at: number;
          end_at: number;
          source_url_en: string;
          source_url_zh: string | null;
          season_title_en: string;
          season_title_zh: string;
        }>();
      seasonalEvents = (rows.results ?? []).map((r) => ({
        id: r.id,
        titleEn: r.title_en,
        titleZh: r.title_zh,
        summaryEn: r.summary_en,
        summaryZh: r.summary_zh,
        kind: r.kind,
        startAt: r.start_at,
        endAt: r.end_at,
        sourceUrlEn: r.source_url_en,
        sourceUrlZh: r.source_url_zh,
        seasonTitleEn: r.season_title_en,
        seasonTitleZh: r.season_title_zh,
      }));
    } catch {
      seasonalEvents = [];
    }
  }

  if (news.length === 0 || seasonalEvents.length === 0 || refresh) {
    const fresh = await syncOfficialNewsAndEvents(env, fetchImpl);
    if (fresh.news.length > 0) news = fresh.news.slice(0, 12);
    if (fresh.seasonalEvents.length > 0) {
      seasonalEvents = fresh.seasonalEvents
        .filter((ev) => ev.endAt >= now - SEASON_EVENT_QUERY_WINDOW_SEC)
        .sort((a, b) => a.startAt - b.startAt || a.id.localeCompare(b.id))
        .slice(0, 30);
    }
  }

  const payload = {
    fetchedAt: Math.floor(Date.now() / 1000),
    maintenance,
    goldPass: {
      startTime: goldPassStart,
      endTime: goldPassEnd,
    },
    news,
    seasonalEvents,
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
