import { describe, expect, it, vi } from "vitest";
import { createHandler } from "../src/index.ts";
import { parseSupercellBlogHtml } from "../src/news-sync.ts";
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
        const [id, title, url, category, thumbnail_url, published_at, synced_at] = args;
        const idx = newsRows.findIndex((r) => r.id === id);
        const row = { id, title, url, category, thumbnail_url, published_at, synced_at };
        if (idx >= 0) newsRows[idx] = row;
        else newsRows.push(row);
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
      attribution: string;
    };
    expect(insJson.attribution).toContain("ClashKing");
    expect(insJson.warStats.attacksTotal).toBe(2);
    expect(insJson.warStats.triples).toBe(1);
    expect(insJson.warStats.threeStarRatePct).toBe(50);
    expect(insJson.todayLegend?.netTrophies).toBe(50);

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
