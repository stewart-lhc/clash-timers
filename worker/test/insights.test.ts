import { describe, expect, it, vi } from "vitest";
import { createHandler } from "../src/index.ts";
import {
  classifySeasonalEventKind,
  mergeSeasonalEvents,
  parseSupercellBlogHtml,
  parseSupercellSeasonEventsEn,
  parseSupercellSeasonEventsZh,
} from "../src/news-sync.ts";
import type { WorkerEnv } from "../src/types.ts";

class MockSpan {
  get isTraced(): boolean {
    return false;
  }
  setAttribute(): void {}
  end(): void {}
}

function createTestContext(): { ctx: ExecutionContext; waitUntilCalls: Promise<unknown>[] } {
  const waitUntilCalls: Promise<unknown>[] = [];
  const ctx: ExecutionContext = {
    waitUntil(promise: Promise<unknown>) {
      waitUntilCalls.push(promise);
    },
    passThroughOnException() {},
    props: {},
    tracing: {
      enterSpan(_name, callback, ...args) {
        return callback(new MockSpan(), ...args);
      },
      startActiveSpan(_name, callback, ...args) {
        return callback(new MockSpan(), ...args);
      },
      Span: MockSpan,
    },
  };
  return { ctx, waitUntilCalls };
}

function makeJsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function makeMockSnapshotsDb(): D1Database {
  const snapshotRows: Array<Record<string, unknown>> = [];
  const newsRows: Array<Record<string, unknown>> = [];
  const seasonalEventRows: Array<Record<string, unknown>> = [];

  const createStatement = (sql: string, args: unknown[] = []) => ({
    bind(...nextArgs: unknown[]) {
      return createStatement(sql, nextArgs);
    },
    async run() {
      if (sql.includes("INSERT INTO player_daily_snapshots")) {
        const [
          player_tag,
          day_utc,
          clan_tag,
          player_name,
          town_hall,
          trophies,
          war_stars,
          donations,
          donations_received,
          games_champion,
          gold_grab,
          elixir_escapade,
          heroic_heist,
          maxing_pct,
          updated_at,
        ] = args;
        const idx = snapshotRows.findIndex(
          (r) => r.player_tag === player_tag && r.day_utc === day_utc,
        );
        const row = {
          player_tag,
          day_utc,
          clan_tag,
          player_name,
          town_hall,
          trophies,
          war_stars,
          donations,
          donations_received,
          games_champion,
          gold_grab,
          elixir_escapade,
          heroic_heist,
          maxing_pct,
          updated_at,
        };
        if (idx >= 0) snapshotRows[idx] = row;
        else snapshotRows.push(row);
      } else if (sql.includes("INSERT INTO official_news")) {
        const [id, title, url, title_zh, url_zh, category, thumbnail_url, published_at, synced_at] = args;
        const idx = newsRows.findIndex((r) => r.id === id);
        const row = { id, title, url, title_zh, url_zh, category, thumbnail_url, published_at, synced_at };
        if (idx >= 0) newsRows[idx] = row;
        else newsRows.push(row);
      } else if (sql.includes("INSERT INTO seasonal_events")) {
        const [
          id,
          title_en,
          title_zh,
          summary_en,
          summary_zh,
          kind,
          start_at,
          end_at,
          source_url_en,
          source_url_zh,
          season_title_en,
          season_title_zh,
          synced_at,
        ] = args;
        const idx = seasonalEventRows.findIndex((r) => r.id === id);
        const row = {
          id,
          title_en,
          title_zh,
          summary_en,
          summary_zh,
          kind,
          start_at,
          end_at,
          source_url_en,
          source_url_zh,
          season_title_en,
          season_title_zh,
          synced_at,
        };
        if (idx >= 0) seasonalEventRows[idx] = row;
        else seasonalEventRows.push(row);
      } else if (sql.includes("DELETE FROM seasonal_events WHERE end_at < ?")) {
        const cutoff = Number(args[0] ?? 0);
        for (let i = seasonalEventRows.length - 1; i >= 0; i -= 1) {
          if (Number(seasonalEventRows[i]!.end_at ?? 0) < cutoff) {
            seasonalEventRows.splice(i, 1);
          }
        }
      }
      return { success: true, meta: {} } as D1Result;
    },
    async first<T>() {
      return null as T | null;
    },
    async all<T>() {
      if (sql.includes("FROM official_news")) {
        return { results: newsRows as T[], success: true, meta: {} } as D1Result<T>;
      }
      if (sql.includes("FROM seasonal_events")) {
        const cutoff = Number(args[0] ?? 0);
        const filtered = seasonalEventRows
          .filter((r) => Number(r.end_at ?? 0) >= cutoff)
          .sort((a, b) => Number(a.start_at ?? 0) - Number(b.start_at ?? 0));
        return { results: filtered as T[], success: true, meta: {} } as D1Result<T>;
      }
      if (sql.includes("FROM player_daily_snapshots") && sql.includes("WHERE player_tag = ?")) {
        const tag = args[0];
        const filtered = snapshotRows.filter((r) => r.player_tag === tag);
        return { results: filtered as T[], success: true, meta: {} } as D1Result<T>;
      }
      if (sql.includes("FROM player_daily_snapshots") && sql.includes("WHERE clan_tag = ?")) {
        const clanTag = args[0];
        const filtered = snapshotRows.filter((r) => r.clan_tag === clanTag);
        return { results: filtered as T[], success: true, meta: {} } as D1Result<T>;
      }
      return { results: [] as T[], success: true, meta: {} } as D1Result<T>;
    },
    async raw() {
      return [];
    },
  });

  return {
    prepare(sql: string) {
      return createStatement(sql) as unknown as D1PreparedStatement;
    },
    async batch(stmts: D1PreparedStatement[]) {
      const results = [];
      for (const s of stmts) results.push(await s.run());
      return results;
    },
    async exec() {
      return { count: 0, duration: 0 };
    },
    async dump() {
      return new ArrayBuffer(0);
    },
  } as unknown as D1Database;
}

describe("Extended Worker Insights, WarLog, Events, Static Lookup, and Snapshots", () => {
  it("parses Supercell blog __NEXT_DATA__ articles and serves /v1/events/meta", async () => {
    const sampleHtml = `<html><body><script id="__NEXT_DATA__" type="application/json">${JSON.stringify({
      props: {
        pageProps: {
          articles: [
            {
              title: "TH19 Winter Update",
              linkUrl: "/en/games/clashofclans/blog/news/th19-winter",
              publishDate: "2026-12-07T13:00:00.000Z",
              category: "Release Notes",
              thumbnail: { imgUrl: "https://cdn.example.com/th19.png" },
            },
          ],
        },
      },
    })}</script></body></html>`;

    const parsed = parseSupercellBlogHtml(sampleHtml);
    expect(parsed).toHaveLength(1);
    expect(parsed[0]?.url).toBe("https://supercell.com/en/games/clashofclans/blog/news/th19-winter");

    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/goldpass/seasons/current")) {
        return makeJsonResponse({
          startTime: "20261201T080000.000Z",
          endTime: "20270101T080000.000Z",
        });
      }
      if (url.includes("supercell.com/en/games/clashofclans/blog")) {
        return new Response(sampleHtml, { status: 200, headers: { "Content-Type": "text/html" } });
      }
      return makeJsonResponse({}, 404);
    });

    const db = makeMockSnapshotsDb();
    const env: WorkerEnv = {
      UPSTREAM_BASE_URL: "https://cocproxy.royaleapi.dev/v1",
      SUPERCELL_API_KEY: "test-key",
      LIBRARY_DB: db,
    };
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();
    const res = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/events/meta"), env, ctx);
    expect(res.status).toBe(200);
    const json = (await res.json()) as {
      maintenance: boolean;
      goldPass: { startTime: number | null; endTime: number | null };
      news: Array<{ title: string }>;
    };
    expect(json.maintenance).toBe(false);
    expect(json.goldPass.endTime).toBeGreaterThan(json.goldPass.startTime!);
    expect(json.news[0]?.title).toBe("TH19 Winter Update");
  });

  it("parses bilingual Supercell season events and serves them via /v1/events/meta", async () => {
    const enSeasonHtml = `<html><body><script id="__NEXT_DATA__" type="application/json">${JSON.stringify({
      props: {
        pageProps: {
          title: "The Winter Hunt Has Begun!",
          publishDate: "2026-12-01T08:00:14.314Z",
          bodyCollection: {
            items: [
              {
                text: {
                  json: {
                    content: [
                      {
                        nodeType: "paragraph",
                        content: [{ value: "December 1-January 1: Gold Pass. Unlock rewards and claim Grouch Duke." }],
                      },
                      {
                        nodeType: "paragraph",
                        content: [{ value: "December 15: Frost Age Cosmetics Return. Missed last year’s December cosmetics? Look cool." }],
                      },
                      {
                        nodeType: "paragraph",
                        content: [{ value: "December 23-January 1: Controllable Hunt Challenge. Take direct control of your Heroes." }],
                      },
                      {
                        nodeType: "paragraph",
                        content: [{ value: "December 28–29: Mass Troops: [Mega C.O.O.K.I.E]. The Clashmas baking has gotten out of hand." }],
                      },
                    ],
                  },
                },
              },
            ],
          },
        },
      },
    })}</script></body></html>`;

    const zhSeasonHtml = `<html><body><script id="__NEXT_DATA__" type="application/json">${JSON.stringify({
      props: {
        pageProps: {
          title: "冬日猎场开启！",
          publishDate: "2026-12-01T08:00:14.687Z",
          bodyCollection: {
            items: [
              {
                text: {
                  json: {
                    content: [
                      {
                        nodeType: "paragraph",
                        content: [{ value: "**12月1日至1月1日：黄金令牌。**解锁奖励并领取专属皮肤。" }],
                      },
                      {
                        nodeType: "paragraph",
                        content: [{ value: "12月15日：冰霜时代装扮返场。再给你一次装_冷酷_的机会。" }],
                      },
                      {
                        nodeType: "paragraph",
                        content: [{ value: "**12月23日至1月1日：可控狩猎挑战。**在特别挑战中直接操控你的英雄。" }],
                      },
                      {
                        nodeType: "paragraph",
                        content: [{ value: "**12月28至29日：兵种大狂欢——超大饼干皮卡。**Clash圣诞节的烘焙已经失控了。" }],
                      },
                    ],
                  },
                },
              },
            ],
          },
        },
      },
    })}</script></body></html>`;

    const enUrl = "https://supercell.com/en/games/clashofclans/blog/news/the-winter-hunt-has-begun";
    const zhUrl = encodeURI("https://supercell.com/en/games/clashofclans/zh-hans/blog/news/冬日-猎场-开启");
    const enParsed = parseSupercellSeasonEventsEn(enSeasonHtml, enUrl);
    const zhParsed = parseSupercellSeasonEventsZh(zhSeasonHtml, zhUrl);
    expect(enParsed.events).toHaveLength(4);
    expect(zhParsed.events).toHaveLength(4);

    const merged = mergeSeasonalEvents(
      "3DKnosUeI5VW4AZUXtZY10",
      enParsed.title,
      zhParsed.title,
      enUrl,
      zhUrl,
      enParsed.events,
      zhParsed.events,
    );
    expect(merged[0]?.kind).toBe("cycle");
    expect(merged[1]?.kind).toBe("cosmetic");
    expect(merged[1]!.endAt - merged[1]!.startAt).toBe(86400);
    expect(merged[1]?.summaryZh).toContain("装冷酷的机会");
    expect(merged[2]?.kind).toBe("event");
    expect(merged[2]?.startAt).toBe(Math.floor(Date.UTC(2026, 11, 23, 8, 0, 0) / 1000));
    expect(merged[2]?.endAt).toBe(Math.floor(Date.UTC(2027, 0, 1, 8, 0, 0) / 1000));
    expect(merged[2]?.titleZh).toBe("可控狩猎挑战");
    expect(merged[3]?.kind).toBe("event");
    expect(merged[3]?.titleEn).toBe("Mass Troops: Mega C.O.O.K.I.E");
    expect(merged[3]?.titleZh).toBe("兵种大狂欢——超大饼干皮卡");
    expect(merged[3]?.startAt).toBe(Math.floor(Date.UTC(2026, 11, 28, 8, 0, 0) / 1000));
    expect(merged[3]?.endAt).toBe(Math.floor(Date.UTC(2026, 11, 29, 8, 0, 0) / 1000));
    expect(classifySeasonalEventKind("Jingle Prince (Minion Prince)", "颂铃王子（亡灵王子皮肤）")).toBe("cosmetic");

    const enIndexHtml = `<html><body><script id="__NEXT_DATA__" type="application/json">${JSON.stringify({
      props: {
        pageProps: {
          articles: [
            {
              id: "3DKnosUeI5VW4AZUXtZY10",
              title: "The Winter Hunt Has Begun!",
              linkUrl: "/en/games/clashofclans/blog/news/the-winter-hunt-has-begun",
              publishDate: new Date().toISOString(),
              category: "News",
            },
          ],
        },
      },
    })}</script></body></html>`;

    const zhIndexHtml = `<html><body><script id="__NEXT_DATA__" type="application/json">${JSON.stringify({
      props: {
        pageProps: {
          articles: [
            {
              id: "3DKnosUeI5VW4AZUXtZY10",
              title: "冬日猎场开启！",
              linkUrl: "/en/games/clashofclans/zh-hans/blog/news/冬日-猎场-开启",
              publishDate: new Date().toISOString(),
              category: "新闻",
            },
          ],
        },
      },
    })}</script></body></html>`;

    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url === "https://supercell.com/en/games/clashofclans/blog/") {
        return new Response(enIndexHtml, { status: 200, headers: { "Content-Type": "text/html" } });
      }
      if (url === "https://supercell.com/en/games/clashofclans/zh-hans/blog/") {
        return new Response(zhIndexHtml, { status: 200, headers: { "Content-Type": "text/html" } });
      }
      if (url === enUrl) {
        return new Response(enSeasonHtml, { status: 200, headers: { "Content-Type": "text/html" } });
      }
      if (url === zhUrl) {
        return new Response(zhSeasonHtml, { status: 200, headers: { "Content-Type": "text/html" } });
      }
      return makeJsonResponse({}, 404);
    });

    const env: WorkerEnv = {
      UPSTREAM_BASE_URL: "https://cocproxy.royaleapi.dev/v1",
      LIBRARY_DB: makeMockSnapshotsDb(),
    };
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();
    const res = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/events/meta?refresh=1"), env, ctx);
    expect(res.status).toBe(200);
    const json = (await res.json()) as {
      news: Array<{ title: string; titleZh: string | null; urlZh: string | null }>;
      seasonalEvents: Array<{ titleZh: string; kind: string; endAt: number }>;
    };
    expect(json.news[0]?.titleZh).toBe("冬日猎场开启！");
    expect(json.news[0]?.urlZh).toBe(zhUrl);
    const nowSec = Math.floor(Date.now() / 1000);
    expect(json.seasonalEvents.length).toBeGreaterThanOrEqual(3);
    expect(json.seasonalEvents.every((e) => e.endAt >= nowSec - 7 * 86400)).toBe(true);
    expect(json.seasonalEvents.some((e) => e.titleZh === "可控狩猎挑战" && e.kind === "event")).toBe(true);
    expect(json.seasonalEvents.some((e) => e.titleZh === "兵种大狂欢——超大饼干皮卡" && e.kind === "event")).toBe(true);
  });

  it("handles /v1/clan/:tag/warlog for both public and private logs", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.includes("%232PRV")) return makeJsonResponse({ reason: "accessDenied" }, 403);
      return makeJsonResponse({
        items: [
          {
            result: "win",
            endTime: "20261205T100000.000Z",
            teamSize: 15,
            attacksPerMember: 2,
            battleModifier: "hardMode",
            clan: { stars: 44, destructionPercentage: 98.5 },
            opponent: { tag: "#OPP", name: "Enemy", stars: 40, destructionPercentage: 91.2 },
          },
          {
            result: "lose",
            endTime: "20261203T100000.000Z",
            teamSize: 15,
            clan: { stars: 38, destructionPercentage: 88.0 },
            opponent: { tag: "#OPP2", name: "Enemy2", stars: 42, destructionPercentage: 93.0 },
          },
        ],
      });
    });

    const env: WorkerEnv = {
      UPSTREAM_BASE_URL: "https://cocproxy.royaleapi.dev/v1",
      SUPERCELL_API_KEY: "test-key",
    };
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const privRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/clan/2PRV/warlog"), env, ctx);
    expect(privRes.status).toBe(200);
    const privJson = (await privRes.json()) as { isPrivate: boolean };
    expect(privJson.isPrivate).toBe(true);

    const pubRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/clan/2PP/warlog"), env, ctx);
    expect(pubRes.status).toBe(200);
    const pubJson = (await pubRes.json()) as { isPrivate: boolean; wins: number; losses: number; winRatePct: number; items: unknown[] };
    expect(pubJson.isPrivate).toBe(false);
    expect(pubJson.wins).toBe(1);
    expect(pubJson.losses).toBe(1);
    expect(pubJson.winRatePct).toBe(50);
    expect(pubJson.items).toHaveLength(2);
  });

  it("aggregates /v1/insights/:tag gracefully even on partial ClashKing failures and resolves /v1/static/lookup", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.includes("/war/stats")) {
        return makeJsonResponse({
          items: [
            {
              type: "regular",
              teamSize: 15,
              attacks: [
                { stars: 3, destructionPercentage: 100 },
                { stars: 2, destructionPercentage: 88 },
              ],
            },
          ],
        });
      }
      if (url.includes("/legend/season")) {
        return makeJsonResponse({
          seasonStart: "2026-11-23T05:00:00.000Z",
          seasonEnd: "2026-12-21T05:00:00.000Z",
          stats: { attacks: 16, defenses: 14, attackTriples: 6, defenseTriples: 2, averageOffense: 280, averageDefense: 230 },
        });
      }
      if (url.includes("/battlelog")) {
        return makeJsonResponse({ day: "2026-12-08", attackTrophies: 240, defenseTrophies: 190, trophies: 5450, attacks: [1, 2], defenses: [1] });
      }
      if (url.includes("/ranked/history")) {
        return makeJsonResponse({
          items: [
            {
              seasonId: "2026-W50",
              leagueGroupId: "grp-1",
              league: { id: 105000032, name: "Electro League 32" },
              maxBattles: 18,
              placement: 12,
              leagueTrophies: 640,
              attackWins: 15,
              attackLosses: 3,
              attackStars: 46,
              defenseWins: 2,
              defenseLosses: 10,
              defenseStars: 26,
            },
          ],
        });
      }
      if (url.includes("static_data.json")) {
        return makeJsonResponse({
          buildings: [{ _id: 1000099, name: "Monolith Mk2", village: "home" }],
          troops: [{ _id: 4000200, name: "Thrower", village: "home" }],
        });
      }
      return makeJsonResponse({ error: "timeout" }, 500);
    });

    const env: WorkerEnv = {
      UPSTREAM_BASE_URL: "https://cocproxy.royaleapi.dev/v1",
      SUPERCELL_API_KEY: "test-key",
    };
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const insRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/insights/R0PYUPCUG"), env, ctx);
    expect(insRes.status).toBe(200);
    const insJson = (await insRes.json()) as {
      warStats: { attacksTotal: number; triples: number; threeStarRatePct: number };
      todayLegend: { netTrophies: number } | null;
      rankedHistory: Array<{
        season: string;
        leagueId: number | null;
        leagueName: string;
        rank: number | null;
        trophies: number | null;
        attacks: number;
        maxBattles: number;
        attackWins: number;
        attackLosses: number;
        attackStars: number;
        defenseWins: number;
        defenseLosses: number;
        defenseStars: number;
      }>;
      attribution: string;
    };
    expect(insJson.attribution).toContain("ClashKing");
    expect(insJson.warStats.attacksTotal).toBe(2);
    expect(insJson.warStats.triples).toBe(1);
    expect(insJson.warStats.threeStarRatePct).toBe(50);
    expect(insJson.todayLegend?.netTrophies).toBe(50);
    expect(insJson.rankedHistory).toHaveLength(1);
    expect(insJson.rankedHistory[0]).toMatchObject({
      season: "2026-W50",
      leagueId: 105000032,
      leagueName: "Electro League 32",
      rank: 12,
      trophies: 640,
      attacks: 18,
      maxBattles: 18,
      attackWins: 15,
      attackLosses: 3,
      attackStars: 46,
      defenseWins: 2,
      defenseLosses: 10,
      defenseStars: 26,
    });
    expect(typeof insJson.rankedHistory[0]?.leagueName).toBe("string");

    const staticRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/static/lookup?ids=1000099,4000200"), env, ctx);
    expect(staticRes.status).toBe(200);
    const staticJson = (await staticRes.json()) as { items: Record<string, { name: string }> };
    expect(staticJson.items["1000099"]?.name).toBe("Monolith Mk2");
    expect(staticJson.items["4000200"]?.name).toBe("Thrower");
  });

  it("records daily snapshots during bundle and computes /v1/clan/:tag/clangames delta + /v1/player/:tag/verify", async () => {
    const db = makeMockSnapshotsDb();
    const monthPrefix = new Date().toISOString().slice(0, 7);
    await db
      .prepare(
        `INSERT INTO player_daily_snapshots (player_tag, day_utc, clan_tag, player_name, town_hall, trophies, war_stars, donations, donations_received, games_champion, gold_grab, elixir_escapade, heroic_heist, maxing_pct, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      )
      .bind("#R0PYUPCUG", `${monthPrefix}-01`, "#2PP", "ChiefTest", 16, 5400, 1200, 100, 50, 50000, 0, 0, 0, 80, 1000)
      .run();

    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/players/%23R0PYUPCUG/verifytoken")) {
        return makeJsonResponse({ tag: "#R0PYUPCUG", status: "ok" });
      }
      if (url.endsWith("/players/%23R0PYUPCUG")) {
        return makeJsonResponse({
          tag: "#R0PYUPCUG",
          name: "ChiefTest",
          townHallLevel: 16,
          clan: { tag: "#2PP", name: "TestClan" },
          achievements: [{ name: "Games Champion", stars: 3, value: 54000, target: 50000 }],
          troops: [{ name: "Sneaky Goblin", level: 10, maxLevel: 10, village: "home", superTroopIsActive: true }],
        });
      }
      if (url.endsWith("/clans/%232PP")) {
        return makeJsonResponse({ tag: "#2PP", name: "TestClan", clanLevel: 20 });
      }
      if (url.endsWith("/clans/%232PP/currentwar")) {
        return makeJsonResponse({ state: "notInWar" });
      }
      if (url.endsWith("/clans/%232PP/currentwar/leaguegroup")) {
        return makeJsonResponse({ state: "notInWar" }, 404);
      }
      if (url.includes("/capitalraidseasons")) {
        return makeJsonResponse({ items: [] });
      }
      return makeJsonResponse({}, 404);
    });

    const env: WorkerEnv = {
      UPSTREAM_BASE_URL: "https://cocproxy.royaleapi.dev/v1",
      SUPERCELL_API_KEY: "test-key",
      LIBRARY_DB: db,
    };
    const handler = createHandler(fetchMock);
    const { ctx, waitUntilCalls } = createTestContext();

    const bundleRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"), env, ctx);
    expect(bundleRes.status).toBe(200);
    await Promise.all(waitUntilCalls);
    const bundle = (await bundleRes.json()) as { player: { activeSuperTroops: string[]; gamesChampionPoints: number } };
    expect(bundle.player.activeSuperTroops).toEqual(["Sneaky Goblin"]);
    expect(bundle.player.gamesChampionPoints).toBe(54000);

    const cgRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/clan/2PP/clangames"), env, ctx);
    expect(cgRes.status).toBe(200);
    const cgJson = (await cgRes.json()) as { totalClanPoints: number; members: Array<{ deltaPoints: number }> };
    expect(cgJson.totalClanPoints).toBe(4000);
    expect(cgJson.members[0]?.deltaPoints).toBe(4000);

    const snapRes = await handler.fetch!(new Request("https://ccbuddy-api.workers.dev/v1/player/R0PYUPCUG/snapshots"), env, ctx);
    expect(snapRes.status).toBe(200);
    const snapJson = (await snapRes.json()) as { items: unknown[] };
    expect(snapJson.items.length).toBeGreaterThanOrEqual(1);

    const verifyRes = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/player/R0PYUPCUG/verify", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token: "abc123" }),
      }),
      env,
      ctx,
    );
    expect(verifyRes.status).toBe(200);
    expect(await verifyRes.json()).toMatchObject({ valid: true, status: "ok" });
  });
});
