import { describe, expect, it, vi } from "vitest";
import { aggregateCwlGroup, normalizePlayer, normalizeRaidSeason, normalizeTag, parseCocTime } from "../src/coc.ts";
import { createHandler } from "../src/index.ts";
import type {
  BundleResponse,
  RawClan,
  RawCwlGroup,
  RawPlayer,
  RawRaidSeason,
  RawWar,
  WorkerEnv,
} from "../src/types.ts";

class MockSpan {
  get isTraced(): boolean {
    return false;
  }
  setAttribute(): void {}
  end(): void {}
}

function createTestContext(): {
  ctx: ExecutionContext;
  waitUntilCalls: Promise<unknown>[];
} {
  const waitUntilCalls: Promise<unknown>[] = [];
  const ctx: ExecutionContext = {
    waitUntil(promise: Promise<unknown>) {
      waitUntilCalls.push(promise);
    },
    passThroughOnException() {
      // Unused in Worker handler; present to satisfy ExecutionContext.
    },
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

function makeBaseEnv(overrides: Partial<WorkerEnv> = {}): WorkerEnv {
  return {
    UPSTREAM_BASE_URL: "https://cocproxy.royaleapi.dev/v1",
    WHITELIST_IP_HINT: "45.79.218.79",
    SUPERCELL_API_KEY: "test-supercell-key",
    ...overrides,
  };
}

function samplePlayer(): RawPlayer {
  return {
    tag: "#R0PYUPCUG",
    name: "ChiefTest",
    townHallLevel: 16,
    townHallWeaponLevel: 1,
    builderHallLevel: 10,
    expLevel: 240,
    trophies: 5420,
    bestTrophies: 5800,
    builderBaseTrophies: 4200,
    bestBuilderBaseTrophies: 4500,
    warStars: 1200,
    attackWins: 85,
    defenseWins: 12,
    role: "coLeader",
    warPreference: "in",
    donations: 3200,
    donationsReceived: 1800,
    clanCapitalContributions: 950000,
    clan: {
      tag: "#2PP",
      name: "TestClan",
      clanLevel: 20,
      badgeUrls: { medium: "https://example.com/clan.png" },
    },
    league: {
      id: 29000022,
      name: "Legend League",
      iconUrls: { small: "https://example.com/legend.png" },
    },
    legendStatistics: {
      legendTrophies: 1500,
      currentSeason: { rank: 4200, trophies: 5420 },
    },
    heroes: [
      {
        name: "Barbarian King",
        level: 95,
        maxLevel: 95,
        village: "home",
        equipment: [
          { name: "Giant Gauntlet", level: 27, maxLevel: 27, village: "home" },
          { name: "Rage Vial", level: 18, maxLevel: 18, village: "home" },
        ],
      },
      {
        name: "Battle Machine",
        level: 30,
        maxLevel: 35,
        village: "builderBase",
      },
    ],
    heroEquipment: [
      { name: "Giant Gauntlet", level: 27, maxLevel: 27, village: "home" },
      { name: "Rage Vial", level: 9, maxLevel: 18, village: "home" },
    ],
    troops: [
      { name: "Barbarian", level: 12, maxLevel: 12, village: "home" },
      { name: "Super Barbarian", level: 12, maxLevel: 12, village: "home" },
      { name: "Spirit Fox", level: 10, maxLevel: 10, village: "home" },
      { name: "Log Launcher", level: 4, maxLevel: 5, village: "home" },
      { name: "Raged Barbarian", level: 18, maxLevel: 20, village: "builderBase" },
    ],
    spells: [{ name: "Rage Spell", level: 6, maxLevel: 6, village: "home" }],
  };
}

function sampleClan(): RawClan {
  return {
    tag: "#2PP",
    name: "TestClan",
    clanLevel: 22,
    members: 48,
    warWinStreak: 7,
    warWins: 410,
    isWarLogPublic: true,
    warLeague: { id: 48000018, name: "Champion League I" },
    clanCapital: { capitalHallLevel: 10 },
    badgeUrls: { medium: "https://example.com/clan-full.png" },
  };
}

function sampleRegularWar(): RawWar {
  return {
    state: "inWar",
    teamSize: 15,
    attacksPerMember: 2,
    preparationStartTime: "20261201T100000.000Z",
    startTime: "20261202T100000.000Z",
    endTime: "20261203T100000.000Z",
    clan: {
      tag: "#2PP",
      name: "TestClan",
      stars: 38,
      destructionPercentage: 89.456,
      attacks: 20,
      badgeUrls: { medium: "https://example.com/clan.png" },
      members: [
        {
          tag: "#R0PYUPCUG",
          name: "ChiefTest",
          townhallLevel: 16,
          mapPosition: 1,
          attacks: [
            {
              attackerTag: "#R0PYUPCUG",
              defenderTag: "#OPP1",
              stars: 3,
              destructionPercentage: 100,
              order: 5,
            },
          ],
        },
        {
          tag: "#MEMBER2",
          name: "SecondPlayer",
          townhallLevel: 16,
          mapPosition: 2,
          attacks: [],
        },
      ],
    },
    opponent: {
      tag: "#OPP",
      name: "RivalClan",
      stars: 30,
      destructionPercentage: 75.1,
      attacks: 18,
      badgeUrls: { medium: "https://example.com/opp.png" },
      members: [
        {
          tag: "#OPP1",
          name: "OppOne",
          townhallLevel: 16,
          mapPosition: 1,
        },
      ],
    },
  };
}

function sampleRaidSeason(): { items: RawRaidSeason[] } {
  return {
    items: [
      {
        state: "ongoing",
        startTime: "20261128T070000.000Z",
        endTime: "20261201T070000.000Z",
        capitalTotalLoot: 1450000,
        raidsCompleted: 14,
        totalAttacks: 210,
        enemyDistrictsDestroyed: 82,
        offensiveReward: 1350,
        defensiveReward: 240,
        members: [
          {
            tag: "#R0PYUPCUG",
            name: "ChiefTest",
            attacks: 3,
            attackLimit: 5,
            bonusAttackLimit: 1,
            capitalResourcesLooted: 24500,
          },
        ],
      },
    ],
  };
}

describe("CoC tag and time utilities", () => {
  it("normalizes valid tags and maps O to 0", () => {
    expect(normalizeTag("#o2p")).toBe("#02P");
    expect(normalizeTag("  o2p  ")).toBe("#02P");
    expect(normalizeTag("%23r0pyupcug")).toBe("#R0PYUPCUG");
  });

  it("rejects invalid tags", () => {
    expect(normalizeTag("AB")).toBeNull();
    expect(normalizeTag("INVALID")).toBeNull();
    expect(normalizeTag("#123")).toBeNull();
    expect(normalizeTag("WAYTOOLONGTAG123456")).toBeNull();
  });

  it("parses compact Supercell timestamps and standard ISO strings", () => {
    expect(parseCocTime("20261202T100000.000Z")).toBe(Date.parse("2026-12-02T10:00:00Z") / 1000);
    expect(parseCocTime("2026-12-02T10:00:00Z")).toBe(Date.parse("2026-12-02T10:00:00Z") / 1000);
    expect(parseCocTime(null)).toBeNull();
    expect(parseCocTime("not-a-date")).toBeNull();
  });
});

describe("ccbuddy-api Worker endpoints", () => {
  it("GET /health reports configured=false when SUPERCELL_API_KEY is missing and configured=true when set", async () => {
    const handler = createHandler(vi.fn());
    const { ctx } = createTestContext();

    const resUnconfigured = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/health"),
      makeBaseEnv({ SUPERCELL_API_KEY: "" }),
      ctx,
    );
    expect(resUnconfigured.status).toBe(200);
    const bodyUnconfigured = (await resUnconfigured.json()) as Record<string, unknown>;
    expect(bodyUnconfigured).toMatchObject({
      ok: true,
      service: "ccbuddy-api",
      version: "1.0.0",
      configured: false,
      upstreamHost: "cocproxy.royaleapi.dev",
      whitelistIpHint: "45.79.218.79",
    });
    expect(typeof bodyUnconfigured.serverTimeEpochSec).toBe("number");

    const resConfigured = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/health"),
      makeBaseEnv({ SUPERCELL_API_KEY: "real-secret" }),
      ctx,
    );
    expect(resConfigured.status).toBe(200);
    const bodyConfigured = (await resConfigured.json()) as Record<string, unknown>;
    expect(bodyConfigured.configured).toBe(true);
  });

  it("returns 400 on invalid player tag", async () => {
    const fetchMock = vi.fn();
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const res = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/INVALID"),
      makeBaseEnv(),
      ctx,
    );
    expect(res.status).toBe(400);
    expect(await res.json()).toMatchObject({ error: "INVALID_TAG" });
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("returns 503 API_KEY_NOT_CONFIGURED with whitelistIp when SUPERCELL_API_KEY is unset", async () => {
    const fetchMock = vi.fn();
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const res = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
      makeBaseEnv({ SUPERCELL_API_KEY: undefined }),
      ctx,
    );
    expect(res.status).toBe(503);
    const json = (await res.json()) as Record<string, unknown>;
    expect(json).toMatchObject({
      error: "API_KEY_NOT_CONFIGURED",
      whitelistIp: "45.79.218.79",
    });
    expect(typeof json.setupHint).toBe("string");
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("returns 404 PLAYER_NOT_FOUND with cnServerHint=true when upstream returns 404", async () => {
    const fetchMock = vi.fn(async () => makeJsonResponse({ reason: "notFound" }, 404));
    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const res = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
      makeBaseEnv(),
      ctx,
    );
    expect(res.status).toBe(404);
    expect(await res.json()).toMatchObject({
      error: "PLAYER_NOT_FOUND",
      cnServerHint: true,
    });
  });

  it("returns normalized bundle with regular war, hero equipment, maxing percentages, and 3/6 raid weekend", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/players/%23R0PYUPCUG")) {
        return makeJsonResponse(samplePlayer());
      }
      if (url.endsWith("/clans/%232PP")) {
        return makeJsonResponse(sampleClan());
      }
      if (url.endsWith("/clans/%232PP/currentwar")) {
        return makeJsonResponse(sampleRegularWar());
      }
      if (url.includes("/clans/%232PP/capitalraidseasons")) {
        return makeJsonResponse(sampleRaidSeason());
      }
      return makeJsonResponse({ error: "unexpected" }, 500);
    });

    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const res = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/roPyUpCuG"),
      makeBaseEnv(),
      ctx,
    );

    expect(res.status).toBe(200);
    const bundle = (await res.json()) as BundleResponse;
    expect(bundle.player.tag).toBe("#R0PYUPCUG");
    expect(bundle.player.clan?.membersCount).toBe(48);
    expect(bundle.player.heroEquipment).toEqual([
      { name: "Giant Gauntlet", level: 27, maxLevel: 27, isEpic: true },
      { name: "Rage Vial", level: 9, maxLevel: 18, isEpic: false },
    ]);
    // Equipment: 27+9 = 36 / 45 = 80%
    expect(bundle.player.maxing.equipment.pct).toBe(80);
    // Home heroes: 95/95 = 100%, spells: 6/6 = 100%, pets: 10/10 = 100%, siege: 4/5 = 80%
    expect(bundle.player.maxing.heroes.pct).toBe(100);
    expect(bundle.player.maxing.siegeMachines.pct).toBe(80);
    expect(bundle.player.maxing.overall.pct).toBeGreaterThan(80);

    expect(bundle.war.warType).toBe("regular");
    expect(bundle.war.state).toBe("inWar");
    expect(bundle.war.playerInWar).toBe(true);
    expect(bundle.war.playerAttacksUsed).toBe(1);
    expect(bundle.war.playerAttacksTotal).toBe(2);
    expect(bundle.war.playerBestStars).toBe(3);
    expect(bundle.war.playerAttacks[0]?.defenderName).toBe("OppOne");
    expect(bundle.war.unattackedMembers).toHaveLength(2);

    expect(bundle.raid.state).toBe("ongoing");
    expect(bundle.raid.playerAttacksUsed).toBe(3);
    expect(bundle.raid.playerAttacksTotal).toBe(6);
    expect(bundle.raid.playerAttackLimit).toBe(5);
    expect(bundle.raid.playerBonusAttackLimit).toBe(1);
    expect(bundle.raid.playerLooted).toBe(24500);
  });

  it("falls back to CWL active round when currentwar returns notInWar", async () => {
    const cwlGroup: RawCwlGroup = {
      state: "inWar",
      season: "2026-12",
      rounds: [
        { warTags: ["#CWL1A", "#CWL1B"] },
        { warTags: ["#CWL2A", "#CWL2B"] },
        { warTags: ["#0", "#0"] },
      ],
    };

    const cwlRound2Match: RawWar = {
      state: "inWar",
      teamSize: 15,
      startTime: "20261202T120000.000Z",
      endTime: "20261203T120000.000Z",
      clan: {
        tag: "#OPP",
        name: "CwlOpponent",
        stars: 20,
        destructionPercentage: 65.5,
        attacks: 10,
        members: [],
      },
      opponent: {
        tag: "#2PP",
        name: "TestClan",
        stars: 29,
        destructionPercentage: 84.2,
        attacks: 12,
        members: [
          {
            tag: "#R0PYUPCUG",
            name: "ChiefTest",
            townhallLevel: 16,
            mapPosition: 3,
            attacks: [],
          },
        ],
      },
    };

    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/players/%23R0PYUPCUG")) {
        return makeJsonResponse(samplePlayer());
      }
      if (url.endsWith("/clans/%232PP")) {
        return makeJsonResponse(sampleClan());
      }
      if (url.endsWith("/clans/%232PP/currentwar")) {
        return makeJsonResponse({ state: "notInWar" });
      }
      if (url.endsWith("/clans/%232PP/currentwar/leaguegroup")) {
        return makeJsonResponse(cwlGroup);
      }
      if (url.endsWith("/clanwarleagues/wars/%23CWL2A")) {
        return makeJsonResponse({
          state: "inWar",
          clan: { tag: "#OTHER1", name: "Other1", members: [] },
          opponent: { tag: "#OTHER2", name: "Other2", members: [] },
        });
      }
      if (url.endsWith("/clanwarleagues/wars/%23CWL2B")) {
        return makeJsonResponse(cwlRound2Match);
      }
      if (url.includes("/clans/%232PP/capitalraidseasons")) {
        return makeJsonResponse({ items: [] });
      }
      return makeJsonResponse({ error: "unexpected" }, 500);
    });

    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const res = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
      makeBaseEnv(),
      ctx,
    );

    expect(res.status).toBe(200);
    const bundle = (await res.json()) as BundleResponse;
    expect(bundle.war.warType).toBe("cwl");
    expect(bundle.war.state).toBe("inWar");
    expect(bundle.war.cwlRound).toBe(2);
    expect(bundle.war.attacksPerMember).toBe(1);
    expect(bundle.war.clanTag).toBe("#2PP");
    expect(bundle.war.opponentTag).toBe("#OPP");
    expect(bundle.war.playerInWar).toBe(true);
    expect(bundle.war.playerAttacksTotal).toBe(1);
  });

  it("maps 403 from currentwar to state=privateWarLog", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/players/%23R0PYUPCUG")) {
        return makeJsonResponse(samplePlayer());
      }
      if (url.endsWith("/clans/%232PP")) {
        return makeJsonResponse(sampleClan());
      }
      if (url.endsWith("/clans/%232PP/currentwar")) {
        return makeJsonResponse({ reason: "accessDenied" }, 403);
      }
      if (url.includes("/clans/%232PP/capitalraidseasons")) {
        return makeJsonResponse(sampleRaidSeason());
      }
      return makeJsonResponse({ error: "unexpected" }, 500);
    });

    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();

    const res = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
      makeBaseEnv(),
      ctx,
    );

    expect(res.status).toBe(200);
    const bundle = (await res.json()) as BundleResponse;
    expect(bundle.war.warType).toBe("none");
    expect(bundle.war.state).toBe("privateWarLog");
  });

  it("enforces APP_CLIENT_TOKEN with timing-safe SHA-256 verification when configured", async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input);
      if (url.endsWith("/players/%23R0PYUPCUG")) {
        return makeJsonResponse(samplePlayer());
      }
      if (url.endsWith("/clans/%232PP")) {
        return makeJsonResponse(sampleClan());
      }
      if (url.endsWith("/clans/%232PP/currentwar")) {
        return makeJsonResponse({ state: "notInWar" });
      }
      if (url.endsWith("/clans/%232PP/currentwar/leaguegroup")) {
        return makeJsonResponse({ state: "notInWar" }, 404);
      }
      if (url.includes("/clans/%232PP/capitalraidseasons")) {
        return makeJsonResponse({ items: [] });
      }
      return makeJsonResponse({ error: "unexpected" }, 500);
    });

    const handler = createHandler(fetchMock);
    const { ctx } = createTestContext();
    const env = makeBaseEnv({ APP_CLIENT_TOKEN: "super-secret-client-token" });

    // Missing token -> 401
    const resMissing = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
      env,
      ctx,
    );
    expect(resMissing.status).toBe(401);

    // Wrong token (different length) -> 401
    const resWrong = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG", {
        headers: { "X-CCBuddy-Token": "wrong" },
      }),
      env,
      ctx,
    );
    expect(resWrong.status).toBe(401);

    // Matching token via X-CCBuddy-Token -> 200
    const resCustomHeader = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG", {
        headers: { "X-CCBuddy-Token": "super-secret-client-token" },
      }),
      env,
      ctx,
    );
    expect(resCustomHeader.status).toBe(200);

    // Matching token via Authorization: Bearer -> 200
    const resBearer = await handler.fetch!(
      new Request("https://ccbuddy-api.workers.dev/v1/player/R0PYUPCUG", {
        headers: { Authorization: "Bearer super-secret-client-token" },
      }),
      env,
      ctx,
    );
    expect(resBearer.status).toBe(200);
  });

  it("supports /v1/clan/:clanTag/war, /v1/clan/:clanTag/raid, and ?refresh=1 edge cache bypass", async () => {
    const store = new Map<string, Response>();
    const mockCache: Cache = {
      async match(req: RequestInfo | URL) {
        const key = typeof req === "string" ? req : req instanceof URL ? req.toString() : req.url;
        const found = store.get(key);
        return found ? found.clone() : undefined;
      },
      async put(req: RequestInfo | URL, res: Response) {
        const key = typeof req === "string" ? req : req instanceof URL ? req.toString() : req.url;
        store.set(key, res.clone());
      },
      async delete(req: RequestInfo | URL) {
        const key = typeof req === "string" ? req : req instanceof URL ? req.toString() : req.url;
        return store.delete(key);
      },
    };
    vi.stubGlobal("caches", { default: mockCache });

    try {
      let playerFetches = 0;
      const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.endsWith("/players/%23R0PYUPCUG")) {
          playerFetches += 1;
          return makeJsonResponse(samplePlayer());
        }
        if (url.endsWith("/clans/%232PP")) {
          return makeJsonResponse(sampleClan());
        }
        if (url.endsWith("/clans/%232PP/currentwar")) {
          return makeJsonResponse(sampleRegularWar());
        }
        if (url.includes("/clans/%232PP/capitalraidseasons")) {
          return makeJsonResponse(sampleRaidSeason());
        }
        return makeJsonResponse({ error: "unexpected" }, 500);
      });

      const handler = createHandler(fetchMock);
      const env = makeBaseEnv();

      // 1st bundle call populates edge cache
      const ctx1 = createTestContext();
      const res1 = await handler.fetch!(
        new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
        env,
        ctx1.ctx,
      );
      expect(res1.status).toBe(200);
      expect(res1.headers.get("X-Cache")).toBe("MISS");
      await Promise.all(ctx1.waitUntilCalls);
      expect(playerFetches).toBe(1);

      // 2nd bundle call hits edge cache without calling fetchMock
      const ctx2 = createTestContext();
      const res2 = await handler.fetch!(
        new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG"),
        env,
        ctx2.ctx,
      );
      expect(res2.status).toBe(200);
      expect(res2.headers.get("X-Cache")).toBe("HIT");
      expect(playerFetches).toBe(1);

      // ?refresh=1 bypasses edge cache read and refreshes upstream
      const ctx3 = createTestContext();
      const res3 = await handler.fetch!(
        new Request("https://ccbuddy-api.workers.dev/v1/bundle/R0PYUPCUG?refresh=1"),
        env,
        ctx3.ctx,
      );
      expect(res3.status).toBe(200);
      expect(res3.headers.get("X-Cache")).toBe("MISS");
      await Promise.all(ctx3.waitUntilCalls);
      expect(playerFetches).toBe(2);

      // Standalone clan war & raid routes
      const ctx4 = createTestContext();
      const warRes = await handler.fetch!(
        new Request("https://ccbuddy-api.workers.dev/v1/clan/2PP/war?playerTag=R0PYUPCUG"),
        env,
        ctx4.ctx,
      );
      expect(warRes.status).toBe(200);
      const warJson = (await warRes.json()) as { war: BundleResponse["war"] };
      expect(warJson.war.warType).toBe("regular");
      expect(warJson.war.playerInWar).toBe(true);

      const raidRes = await handler.fetch!(
        new Request("https://ccbuddy-api.workers.dev/v1/clan/2PP/raid?playerTag=R0PYUPCUG"),
        env,
        ctx4.ctx,
      );
      expect(raidRes.status).toBe(200);
      const raidJson = (await raidRes.json()) as { raid: BundleResponse["raid"] };
      expect(raidJson.raid.playerAttacksUsed).toBe(3);
      expect(raidJson.raid.playerAttacksTotal).toBe(6);
    } finally {
      vi.unstubAllGlobals();
    }
  });

  it("preserves exact attackLimit and bonusAttackLimit=0 instead of assuming 6 raid attacks", () => {
    const raidWithZeroBonusOngoing: RawRaidSeason = {
      state: "ongoing",
      startTime: "20261204T070000.000Z",
      endTime: "20261207T070000.000Z",
      members: [
        {
          tag: "#R0PYUPCUG",
          name: "ChiefTest",
          attacks: 5,
          attackLimit: 5,
          bonusAttackLimit: 0,
          capitalResourcesLooted: 19000,
        },
      ],
    };

    const finished5of5 = normalizeRaidSeason([raidWithZeroBonusOngoing], "#R0PYUPCUG", 16);
    expect(finished5of5.playerAttacksUsed).toBe(5);
    expect(finished5of5.playerAttackLimit).toBe(5);
    expect(finished5of5.playerBonusAttackLimit).toBe(0);
    expect(finished5of5.playerAttacksTotal).toBe(5);

    const ended5of5 = normalizeRaidSeason([{ ...raidWithZeroBonusOngoing, state: "ended" }], "#R0PYUPCUG", 16);
    expect(ended5of5.state).toBe("ended");
    expect(ended5of5.playerAttacksUsed).toBe(5);
    expect(ended5of5.playerAttackLimit).toBe(5);
    expect(ended5of5.playerBonusAttackLimit).toBe(0);
    expect(ended5of5.playerAttacksTotal).toBe(5);

    const partial3of5 = normalizeRaidSeason(
      [
        {
          ...raidWithZeroBonusOngoing,
          members: [
            {
              tag: "#R0PYUPCUG",
              name: "ChiefTest",
              attacks: 3,
              attackLimit: 5,
              bonusAttackLimit: 0,
              capitalResourcesLooted: 11200,
            },
          ],
        },
      ],
      "#R0PYUPCUG",
      16,
    );
    expect(partial3of5.playerAttacksUsed).toBe(3);
    expect(partial3of5.playerAttacksTotal).toBe(5);
    expect(partial3of5.playerBonusAttackLimit).toBe(0);

    const withBonus = normalizeRaidSeason(
      [
        {
          ...raidWithZeroBonusOngoing,
          members: [
            {
              tag: "#R0PYUPCUG",
              name: "ChiefTest",
              attacks: 5,
              attackLimit: 5,
              bonusAttackLimit: 1,
              capitalResourcesLooted: 22000,
            },
          ],
        },
      ],
      "#R0PYUPCUG",
      16,
    );
    expect(withBonus.playerAttacksUsed).toBe(5);
    expect(withBonus.playerAttacksTotal).toBe(6);
    expect(withBonus.playerAttackLimit).toBe(5);
    expect(withBonus.playerBonusAttackLimit).toBe(1);

    const customLimit = normalizeRaidSeason(
      [
        {
          ...raidWithZeroBonusOngoing,
          members: [
            {
              tag: "#R0PYUPCUG",
              name: "ChiefTest",
              attacks: 2,
              attackLimit: 4,
              bonusAttackLimit: 0,
              capitalResourcesLooted: 7000,
            },
          ],
        },
      ],
      "#R0PYUPCUG",
      16,
    );
    expect(customLimit.playerAttacksTotal).toBe(4);
    expect(customLimit.playerAttackLimit).toBe(4);
    expect(customLimit.playerBonusAttackLimit).toBe(0);

    // Absent from members during ongoing: base 5 (never 6), or 0 when TH < 6 / 50-raider cap / null tag / ended
    const absentEligible = normalizeRaidSeason([raidWithZeroBonusOngoing], "#2PP0Q8YV", 12);
    expect(absentEligible.playerAttacksUsed).toBe(0);
    expect(absentEligible.playerAttackLimit).toBe(5);
    expect(absentEligible.playerBonusAttackLimit).toBe(0);
    expect(absentEligible.playerAttacksTotal).toBe(5);

    const absentTh5 = normalizeRaidSeason([raidWithZeroBonusOngoing], "#2PP0Q8YV", 5);
    expect(absentTh5.playerAttacksTotal).toBe(0);
    expect(absentTh5.playerAttackLimit).toBe(0);

    const fiftyMembers = Array.from({ length: 50 }, (_, idx) => ({
      tag: `#P${idx.toString().padStart(4, "0")}PY`,
      name: `Raider${idx}`,
      attacks: 5,
      attackLimit: 5,
      bonusAttackLimit: 0,
      capitalResourcesLooted: 10000,
    }));
    const absentFullClan = normalizeRaidSeason(
      [{ ...raidWithZeroBonusOngoing, members: fiftyMembers }],
      "#2PP0Q8YV",
      16,
    );
    expect(absentFullClan.playerAttacksTotal).toBe(0);

    const absentNoTag = normalizeRaidSeason([raidWithZeroBonusOngoing], null, 16);
    expect(absentNoTag.playerAttacksTotal).toBe(0);

    const absentEnded = normalizeRaidSeason([{ ...raidWithZeroBonusOngoing, state: "ended" }], "#2PP0Q8YV", 16);
    expect(absentEnded.playerAttacksTotal).toBe(0);
  });

  it("computes detailed per-player CWL stats, clan rank, and per-round breakdown", () => {
    const rounds: Array<{ roundNum: number; war: RawWar }> = [
      {
        roundNum: 1,
        war: {
          state: "warEnded",
          clan: {
            tag: "#2PP0Q8YV",
            name: "Alpha",
            stars: 35,
            destructionPercentage: 88.5,
            members: [
              {
                tag: "#R0PYUPCUG",
                name: "ChiefMe",
                townhallLevel: 17,
                mapPosition: 2,
                attacks: [{ attackerTag: "#R0PYUPCUG", defenderTag: "#8P9Q0L2C", stars: 3, destructionPercentage: 100 }],
                bestOpponentAttack: { attackerTag: "#9U2Y8G0L", defenderTag: "#R0PYUPCUG", stars: 2, destructionPercentage: 76.5 },
              },
              {
                tag: "#2CC0P9LQ",
                name: "TopMate",
                townhallLevel: 17,
                mapPosition: 1,
                attacks: [{ attackerTag: "#2CC0P9LQ", defenderTag: "#9U2Y8G0L", stars: 3, destructionPercentage: 100 }],
              },
            ],
          },
          opponent: {
            tag: "#Q0L2P8UR",
            name: "Beta",
            stars: 28,
            destructionPercentage: 74.0,
            members: [
              { tag: "#8P9Q0L2C", name: "OppOne", townhallLevel: 17, mapPosition: 2 },
              { tag: "#9U2Y8G0L", name: "OppTwo", townhallLevel: 16, mapPosition: 1 },
            ],
          },
        },
      },
      {
        roundNum: 2,
        war: {
          state: "inWar",
          clan: {
            tag: "#2PP0Q8YV",
            name: "Alpha",
            stars: 18,
            destructionPercentage: 54.0,
            members: [
              {
                tag: "#R0PYUPCUG",
                name: "ChiefMe",
                townhallLevel: 17,
                mapPosition: 2,
                attacks: [{ attackerTag: "#R0PYUPCUG", defenderTag: "#G9Q2U8YR", stars: 2, destructionPercentage: 84.5 }],
              },
              {
                tag: "#2CC0P9LQ",
                name: "TopMate",
                townhallLevel: 17,
                mapPosition: 1,
                attacks: [{ attackerTag: "#2CC0P9LQ", defenderTag: "#G9Q2U8YR", stars: 3, destructionPercentage: 100 }],
              },
            ],
          },
          opponent: {
            tag: "#L0P8Q2CY",
            name: "Gamma",
            stars: 12,
            destructionPercentage: 40.0,
            members: [{ tag: "#G9Q2U8YR", name: "OppThree", townhallLevel: 17, mapPosition: 3 }],
          },
        },
      },
      {
        roundNum: 3,
        war: {
          state: "preparation",
          clan: {
            tag: "#2PP0Q8YV",
            name: "Alpha",
            members: [{ tag: "#R0PYUPCUG", name: "ChiefMe", townhallLevel: 17, mapPosition: 2 }],
          },
          opponent: {
            tag: "#V0U8P2CQ",
            name: "Delta",
            members: [],
          },
        },
      },
    ];

    const res = aggregateCwlGroup("#2PP0Q8YV", rounds, "roPyUpCuG");
    expect(res.standings[0]?.tag).toBe("#2PP0Q8YV");
    expect(res.cwlPlayerStats).not.toBeNull();
    const ps = res.cwlPlayerStats!;
    expect(ps.tag).toBe("#R0PYUPCUG");
    expect(ps.rankInClan).toBe(2);
    expect(ps.rosterSize).toBe(2);
    expect(ps.stars).toBe(5);
    expect(ps.destruction).toBe(184.5);
    expect(ps.avgStars).toBe(2.5);
    expect(ps.avgDestruction).toBe(92.3);
    expect(ps.attacksUsed).toBe(2);
    expect(ps.attacksPossible).toBe(2); // preparation doesn't increment attacksPossible
    expect(ps.triples).toBe(1);
    expect(ps.twoStars).toBe(1);
    expect(ps.oneStars).toBe(0);
    expect(ps.zeroStars).toBe(0);
    expect(ps.defensesTaken).toBe(1);
    expect(ps.defenseStarsConceded).toBe(2);
    expect(ps.avgDefenseDestruction).toBe(76.5);
    expect(ps.rounds).toHaveLength(3);
    expect(ps.rounds[0]?.defenderName).toBe("OppOne");
    expect(ps.rounds[0]?.defenderMapPosition).toBe(2);
    expect(ps.rounds[0]?.defenseAttackerTownHall).toBe(16);
    expect(ps.rounds[2]?.state).toBe("preparation");
    expect(ps.rounds[2]?.attacked).toBe(false);
  });

  it("prefers modern leagueTier over legacy league and exposes leagueTierId", () => {
    const p = normalizePlayer({
      ...samplePlayer(),
      league: { id: 29000000, name: "Unranked" },
      leagueTier: {
        id: 105000032,
        name: "Electro League 32",
        iconUrls: { small: "https://example.com/electro32.png" },
      },
    });
    expect(p.leagueTierId).toBe(105000032);
    expect(p.leagueName).toBe("Electro League 32");
    expect(p.leagueIconUrl).toBe("https://example.com/electro32.png");
  });
});
