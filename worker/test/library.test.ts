import { describe, expect, it } from "vitest";
import {
  buildArmySummaryZh,
  buildCopyArmyUrl,
  enrichArmyTagsZh,
  enrichBaseTagsZh,
  parseBaseLinkOrCode,
  parseCopyArmyUrl,
} from "../src/army-link.ts";
import { createHandler } from "../src/index.ts";
import {
  extractBasemelonPage,
  extractBlueprintArticleArmies,
  extractBlueprintArticleBases,
  extractClashCodesPage,
  extractCocbasesImageUrl,
  parseClashlyPayload,
  parseCocBaseDropPayload,
  runLibrarySync,
} from "../src/library-sync.ts";
import { extractExplicitTownHalls, isArmyVideoAligned, isBaseVideoAligned } from "../src/library.ts";
import type { WorkerEnv } from "../src/types.ts";

class MockSpan {
  get isTraced(): boolean {
    return false;
  }
  setAttribute(): void {}
  end(): void {}
}

function createTestContext(): ExecutionContext {
  return {
    waitUntil() {},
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
}

class InMemoryR2 {
  private readonly store = new Map<string, { body: Uint8Array; contentType: string }>();

  putItem(key: string, bytes: Uint8Array, contentType = "image/webp"): void {
    this.store.set(key, { body: bytes, contentType });
  }

  async head(key: string): Promise<{ key: string } | null> {
    return this.store.has(key) ? { key } : null;
  }

  async put(
    key: string,
    value: ArrayBuffer | Uint8Array | string,
    opts?: { httpMetadata?: { contentType?: string } },
  ): Promise<void> {
    const body =
      typeof value === "string"
        ? new TextEncoder().encode(value)
        : value instanceof Uint8Array
          ? value
          : new Uint8Array(value);
    this.store.set(key, {
      body,
      contentType: opts?.httpMetadata?.contentType ?? "application/octet-stream",
    });
  }

  async get(key: string): Promise<{
    httpMetadata: { contentType: string };
    arrayBuffer: () => Promise<ArrayBuffer>;
  } | null> {
    const entry = this.store.get(key);
    if (!entry) return null;
    return {
      httpMetadata: { contentType: entry.contentType },
      async arrayBuffer() {
        return entry.body.slice().buffer;
      },
    };
  }
}

class MockLibraryD1 {
  bases: Array<Record<string, unknown>> = [];
  armies: Array<Record<string, unknown>> = [];
  videos: Array<Record<string, unknown>> = [];
  syncRuns: Array<Record<string, unknown>> = [];

  batchCalls = 0;
  executedSqls: string[] = [];

  async batch(stmts: Array<{ run: () => Promise<unknown> }>): Promise<unknown[]> {
    this.batchCalls += 1;
    const out: unknown[] = [];
    for (const stmt of stmts) {
      out.push(await stmt.run());
    }
    return out;
  }

  prepare(sql: string): {
    bind: (...args: unknown[]) => {
      first: <T>() => Promise<T | null>;
      all: <T>() => Promise<{ results: T[] }>;
      run: () => Promise<{ success: boolean }>;
    };
    first: <T>() => Promise<T | null>;
    all: <T>() => Promise<{ results: T[] }>;
    run: () => Promise<{ success: boolean }>;
  } {
    const db = this;
    db.executedSqls.push(sql.replace(/\s+/g, " ").trim());
    const exec = (params: unknown[]) => ({
      async first<T>(): Promise<T | null> {
        const res = await this.all<T>();
        return res.results[0] ?? null;
      },
      async all<T>(): Promise<{ results: T[] }> {
        const norm = sql.replace(/\s+/g, " ").trim();
        if (norm.includes("SELECT region, village, COUNT(*) AS cnt FROM base_layouts")) {
          const map = new Map<string, { region: string; village: string; cnt: number }>();
          for (const b of db.bases) {
            if (b.status !== "active") continue;
            const k = `${b.region}:${b.village}`;
            const cur = map.get(k) ?? { region: String(b.region), village: String(b.village), cnt: 0 };
            cur.cnt += 1;
            map.set(k, cur);
          }
          return { results: [...map.values()] as unknown as T[] };
        }
        if (norm.includes("SELECT COUNT(*) AS cnt FROM army_comps")) {
          return { results: [{ cnt: db.armies.filter((a) => a.status === "active").length }] as unknown as T[] };
        }
        if (norm.includes("SELECT COUNT(*) AS cnt FROM base_layouts")) {
          const active = db.bases.filter((b) => b.status === "active");
          const regionParam = norm.includes("region = ?") ? params.find((p) => p === "cn" || p === "global") : null;
          const filtered = regionParam ? active.filter((b) => b.region === regionParam) : active;
          return { results: [{ cnt: filtered.length }] as unknown as T[] };
        }
        if (norm.includes("SELECT COUNT(*) AS cnt FROM strategy_videos")) {
          return { results: [{ cnt: db.videos.length }] as unknown as T[] };
        }
        if (norm.includes("SELECT DISTINCT th_level")) {
          const set = new Set<number>();
          for (const b of db.bases) if (b.status === "active") set.add(Number(b.th_level));
          for (const a of db.armies) if (a.status === "active") set.add(Number(a.th_level));
          return {
            results: [...set].sort((a, b) => b - a).map((th_level) => ({ th_level })) as unknown as T[],
          };
        }
        if (norm.includes("FROM sync_runs")) {
          return { results: db.syncRuns as unknown as T[] };
        }
        if (norm.includes("FROM strategy_videos")) {
          if (norm.includes("WHERE id IN (")) {
            const idSet = new Set(params.map((p) => String(p)));
            return { results: db.videos.filter((v) => idSet.has(String(v.id))) as unknown as T[] };
          }
          return { results: db.videos as unknown as T[] };
        }
        if (norm.includes("FROM base_layouts WHERE id = ?")) {
          const id = params[0];
          return { results: db.bases.filter((b) => b.id === id) as unknown as T[] };
        }
        if (norm.includes("FROM base_layouts WHERE")) {
          const wherePart = norm.split("ORDER BY")[0] ?? norm;
          let rows = db.bases.filter((b) => b.status === "active");
          if (wherePart.includes("NOT LIKE 'videos/%'")) {
            rows = rows.filter((b) => {
              const r2 = String(b.image_r2_key ?? "");
              const src = String(b.image_source_url ?? "");
              const hasRealImg =
                (r2 !== "" && !r2.startsWith("videos/")) ||
                (src !== "" && !src.includes("ytimg.com") && !src.includes("youtube.com"));
              return hasRealImg && !r2.startsWith("videos/") && !src.includes("ytimg.com") && !src.includes("youtube.com");
            });
          }
          if (wherePart.includes("region = ?")) {
            const r = params.find((p) => p === "cn" || p === "global");
            if (r) rows = rows.filter((b) => b.region === r);
          }
          if (wherePart.includes("video_id IS NOT NULL")) {
            rows = rows.filter((b) => Boolean(b.video_id));
          }
          if (wherePart.includes("source_name IN ('blueprint', 'cocbasedrop')")) {
            rows = rows.filter(
              (b) => b.source_name === "blueprint" || b.source_name === "cocbasedrop",
            );
          }
          return { results: rows as unknown as T[] };
        }
        if (norm.includes("FROM army_comps WHERE id = ?")) {
          const id = params[0];
          return { results: db.armies.filter((a) => a.id === id) as unknown as T[] };
        }
        if (norm.includes("FROM army_comps WHERE")) {
          const wherePart = norm.split("ORDER BY")[0] ?? norm;
          let rows = db.armies.filter((a) => a.status === "active");
          if (wherePart.includes("source_name IN ('blueprint', 'youtube')")) {
            rows = rows.filter((a) => a.source_name === "blueprint" || a.source_name === "youtube");
          }
          return { results: rows as unknown as T[] };
        }
        return { results: [] };
      },
      async run(): Promise<{ success: boolean }> {
        const norm = sql.replace(/\s+/g, " ").trim();
        if (norm.startsWith("UPDATE base_layouts SET copy_count")) {
          const id = params[0];
          for (const b of db.bases) {
            if (b.id === id) b.copy_count = Number(b.copy_count ?? 0) + 1;
          }
        } else if (norm.startsWith("UPDATE base_layouts SET report_broken_count")) {
          const id = params[0];
          for (const b of db.bases) {
            if (b.id === id) {
              const next = Number(b.report_broken_count ?? 0) + 1;
              b.report_broken_count = next;
              if (next >= 3) b.status = "suspected_broken";
            }
          }
        } else if (norm.startsWith("INSERT INTO strategy_videos")) {
          const [id, platform, external_id, title, channel_name, _cid, thumbnail_url, duration_sec, lang, th_level, kind, archetype_key, published_at] = params;
          const idx = db.videos.findIndex((v) => v.id === id);
          const row = { id, platform, external_id, title, channel_name, thumbnail_url, duration_sec, lang, th_level, kind, archetype_key, published_at };
          if (idx >= 0) db.videos[idx] = row;
          else db.videos.push(row);
        } else if (norm.startsWith("INSERT INTO base_layouts")) {
          const [
            id,
            dedup_key,
            village,
            th_level,
            region,
            category,
            tags_json,
            title_zh,
            title_en,
            image_r2_key,
            image_source_url,
            copy_url,
            cn_short_code,
            author_name,
            source_name,
            source_url,
            video_id,
            video_start_sec,
            published_at,
            synced_at,
          ] = params;
          const idx = db.bases.findIndex((b) => b.dedup_key === dedup_key || b.id === id);
          const row = {
            id,
            dedup_key,
            village,
            th_level,
            region,
            category,
            tags_json,
            title_zh,
            title_en,
            image_r2_key,
            image_source_url,
            copy_url,
            cn_short_code,
            author_name,
            source_name,
            source_url,
            video_id,
            video_start_sec,
            copy_count: idx >= 0 ? Number(db.bases[idx]?.copy_count ?? 0) : 0,
            report_broken_count: idx >= 0 ? Number(db.bases[idx]?.report_broken_count ?? 0) : 0,
            status: "active",
            published_at,
            synced_at,
          };
          if (idx >= 0) db.bases[idx] = row;
          else db.bases.push(row);
        } else if (norm.startsWith("INSERT INTO sync_runs")) {
          const [source_name, last_run_at, last_status, items_upserted, last_error] = params;
          const idx = db.syncRuns.findIndex((s) => s.source_name === source_name);
          const row = { source_name, last_run_at, last_status, items_upserted, last_error };
          if (idx >= 0) db.syncRuns[idx] = row;
          else db.syncRuns.push(row);
        }
        return { success: true };
      },
    });

    return {
      bind: (...args: unknown[]) => exec(args),
      first: () => exec([]).first(),
      all: () => exec([]).all(),
      run: () => exec([]).run(),
    };
  }
}

describe("Army Link Codec & Base Parser", () => {
  it("decodes real TH18/TH19 CopyArmy URL including Dragon Duke, Warden mode, pets, equipment, CC and separates troop/spell IDs", () => {
    const url =
      "https://link.clashofclans.com/en?action=CopyArmy&amp;army=h1p9e17_48-2m1p16e4_34-4p10e6_13-7p4e53_60i1x62-1x81-1x63-1x5d1x2-1x5-1x120u2x205-4x57-1x63-1x17-2x10-1x1-5x8-1x62-1x188-1x75s2x70-1x98-2x5-1x10-1x2";
    const parsed = parseCopyArmyUrl(url);
    expect(parsed).not.toBeNull();
    expect(parsed?.heroes.map((h) => h.name)).toEqual([
      "Archer Queen",
      "Grand Warden",
      "Royal Champion",
      "Dragon Duke",
    ]);
    const warden = parsed?.heroes.find((h) => h.heroId === 2);
    expect(warden?.mode).toBe(1);
    expect(warden?.petName).toBe("Sneezy");
    expect(warden?.equipmentNames).toEqual(["Eternal Tome", "Healing Tome"]);

    // Verify collision: id=5 in troops is Balloon, id=5 in spells is Freeze; id=2 in spells is Rage
    expect(parsed?.ccTroops.find((u) => u.unitId === 5)?.name).toBe("Balloon");
    expect(parsed?.ccSpells.find((s) => s.unitId === 2)?.name).toBe("Rage");
    expect(parsed?.spells.find((s) => s.unitId === 5)?.name).toBe("Freeze");
    expect(parsed?.spells.find((s) => s.unitId === 2)?.name).toBe("Rage");
    expect(parsed?.troops.some((t) => t.name === "Dragon" && t.count === 5)).toBe(true);
    expect(parsed?.sieges.some((s) => s.name === "Sky Wagon" && s.count === 1)).toBe(true);
    expect(parsed?.sieges.some((s) => s.name === "Siege Barracks" && s.count === 1)).toBe(true);
    expect(parsed?.style).toBe("air");
    expect(parsed?.archetypeKey).toBe("dragon");
  });

  it("round-trips buildCopyArmyUrl back through parseCopyArmyUrl", () => {
    const built = buildCopyArmyUrl({
      heroes: [
        { heroClashId: 0, petClashId: 4, equipmentClashIds: [10, 14] },
        { heroClashId: 2, mode: 0, petClashId: 10, equipmentClashIds: [4, 34] },
      ],
      troops: [
        { clashId: 110, count: 6 }, // Root Rider
        { clashId: 12, count: 8 },  // Valkyrie
      ],
      spells: [
        { clashId: 2, count: 2 },   // Rage
        { clashId: 5, count: 3 },   // Freeze
      ],
      ccTroops: [{ clashId: 87, count: 1 }], // Log Launcher
      ccSpells: [{ clashId: 2, count: 1 }],  // Rage
    });
    const parsed = parseCopyArmyUrl(built);
    expect(parsed).not.toBeNull();
    expect(parsed?.troops.find((t) => t.name === "Root Rider")?.count).toBe(6);
    expect(parsed?.spells.find((s) => s.name === "Rage")?.count).toBe(2);
    expect(parsed?.ccTroops[0]?.name).toBe("Log Launcher");
    expect(parsed?.archetypeKey).toBe("root_rider");
  });

  it("parses Global OpenLayout, CN platform=tencent OpenLayout, and CN bare short codes", () => {
    const globalRef = parseBaseLinkOrCode(
      "https://link.clashofclans.com/en?action=OpenLayout&#038;id=TH17%3AWB%3AAAAALQAAAAKAKRRligTobPqSihqJV-Vh",
    );
    expect(globalRef).toMatchObject({
      thLevel: 17,
      village: "home",
      isWarBase: true,
      region: "global",
    });

    const cnUrlRef = parseBaseLinkOrCode(
      "https://link.clashofclans.com/cn?action=OpenLayout&id=TH18%3AWB%3AAAAAWAAAAAAjRNHU8fL4YRKoQoKDTvuy&platform=tencent",
    );
    expect(cnUrlRef).toMatchObject({
      thLevel: 18,
      village: "home",
      isWarBase: true,
      region: "cn",
    });

    const cnShortRef = parseBaseLinkOrCode("TH18:WB:AAAAAwAAAAAqtwZ6G41VwmSv8RlkVfQt");
    expect(cnShortRef).toMatchObject({
      thLevel: 18,
      village: "home",
      isWarBase: true,
      region: "cn",
      cnShortCode: "TH18:WB:AAAAAwAAAAAqtwZ6G41VwmSv8RlkVfQt",
      copyUrl: null,
    });

    const bhRef = parseBaseLinkOrCode("BH10:BB:AAAAAwAAAABBBBBB");
    expect(bhRef).toMatchObject({
      thLevel: 10,
      village: "builder",
      region: "cn",
    });

    const bb2UrlRef = parseBaseLinkOrCode(
      "https://link.clashofclans.com/en?action=OpenLayout&id=TH10%3ABB2%3AAAAARgAAAAHbeAtgeRcYt1p1r3QkBWoM",
    );
    expect(bb2UrlRef).toMatchObject({
      thLevel: 10,
      village: "builder",
      region: "global",
      layoutId: "TH10:BB2:AAAARgAAAAHbeAtgeRcYt1p1r3QkBWoM",
    });
  });
});

describe("Library Worker Endpoints", () => {
  function setupMockEnv(): { env: WorkerEnv; db: MockLibraryD1; r2: InMemoryR2 } {
    const db = new MockLibraryD1();
    const r2 = new InMemoryR2();
    r2.putItem("bases/test_1.webp", new Uint8Array([1, 2, 3, 4]), "image/webp");

    db.videos.push({
      id: "bili:BV1ZZCgBvEpw",
      platform: "bilibili",
      external_id: "BV1ZZCgBvEpw",
      title: "部落冲突 17/18本版本主流飞龙与根蔓配兵解析",
      channel_name: "星辰-部落冲突",
      thumbnail_url: null,
      duration_sec: null,
      lang: "zh",
      th_level: 18,
      kind: "army",
      archetype_key: "dragon",
      published_at: 1764500000,
    });
    db.videos.push({
      id: "yt:abc12345678",
      platform: "youtube",
      external_id: "abc12345678",
      title: "TH18 Anti-3 War Base",
      channel_name: "Blueprint CoC",
      thumbnail_url: "https://i.ytimg.com/vi/abc12345678/hqdefault.jpg",
      duration_sec: 420,
      lang: "en",
      th_level: 18,
      kind: "base",
      archetype_key: "war_anti3",
      published_at: 1764600000,
    });
    db.bases.push({
      id: "base_cn_1",
      village: "home",
      th_level: 18,
      region: "cn",
      category: "war_anti3",
      tags_json: '["防三星"]',
      title_zh: "18本国服防三星阵",
      title_en: "TH18 CN War Base",
      image_r2_key: "bases/test_1.webp",
      image_source_url: "https://aicoc.xyz/previews/site/test.webp",
      copy_url: null,
      cn_short_code: "TH18:WB:TESTCODE123",
      author_name: "阵型工坊",
      source_name: "aicoc",
      source_url: "https://aicoc.xyz/layouts/th-18",
      video_id: null,
      video_start_sec: 0,
      copy_count: 5,
      report_broken_count: 0,
      status: "active",
      published_at: 1764600000,
    });
    db.armies.push({
      id: "army_1",
      th_level: 18,
      region: "both",
      style: "air",
      scenario: "war",
      difficulty: 2,
      tags_json: '["飞龙"]',
      core_units_json: '["Dragon","Balloon"]',
      title_zh: "18本 飞龙+气球兵",
      title_en: "TH18 Dragon Hydra",
      summary_zh: "",
      summary_en: "Strong air spam",
      copy_url: "https://link.clashofclans.com/en?action=CopyArmy&army=u5x8-4x5s2x2",
      parsed_army_json: JSON.stringify({
        heroes: [],
        troops: [],
        spells: [],
        sieges: [],
        ccTroops: [],
        ccSpells: [],
        housingSpace: 120,
        coreUnits: ["Dragon", "Balloon"],
        style: "air",
        archetypeKey: "dragon",
      }),
      housing_space: 120,
      author_name: "Judo",
      source_name: "clasharmies",
      source_url: "https://clasharmies.com/armies/1",
      video_id: null,
      video_start_sec: 0,
      upvotes: 20,
      copy_count: 3,
      report_broken_count: 0,
      status: "active",
      published_at: 1764600000,
    });

    const env: WorkerEnv = {
      LIBRARY_DB: db as unknown as D1Database,
      LIBRARY_MEDIA: r2 as unknown as R2Bucket,
      SYNC_ADMIN_TOKEN: "secret-sync-token",
    };
    return { env, db, r2 };
  }

  it("enforces strict exact-only video matching (no unrelated archetype fallbacks or relatedVideos)", async () => {
    const { env, db } = setupMockEnv();
    db.bases.push({
      id: "base_exact_1",
      village: "home",
      th_level: 18,
      region: "global",
      category: "war_anti3",
      tags_json: '["Anti-3"]',
      title_zh: "18本国际服实测防三阵",
      title_en: "TH18 Global Exact Video Base",
      image_r2_key: "bases/test_1.webp",
      image_source_url: "https://storage.googleapis.com/coc-base-drop/base.jpg",
      copy_url: "https://link.clashofclans.com/en?action=OpenLayout&id=TH18%3AWB%3AEXACTVIDEO",
      cn_short_code: null,
      author_name: "Blueprint CoC",
      source_name: "cocbasedrop",
      source_url: "https://cocbasedrop.com/browse",
      video_id: "yt:abc12345678",
      video_start_sec: 45,
      copy_count: 10,
      report_broken_count: 0,
      status: "active",
      published_at: 1764700000,
    });

    const handler = createHandler(fetch);
    const fetchFn = handler.fetch!;
    const ctx = createTestContext();

    const metaRes = await fetchFn(new Request("https://api.test/v1/library/meta"), env, ctx);
    expect(metaRes.status).toBe(200);
    const meta = (await metaRes.json()) as { cnBases: number; totalArmies: number; totalVideos: number };
    expect(meta.cnBases).toBe(1);
    expect(meta.totalArmies).toBe(1);

    // Base with no exact video MUST NOT attach random YouTube/Bilibili video
    const basesRes = await fetchFn(new Request("https://api.test/v1/library/bases?region=cn&lang=zh"), env, ctx);
    expect(basesRes.status).toBe(200);
    const bases = (await basesRes.json()) as {
      items: Array<{
        imageUrl: string;
        fallbackImageUrl: string | null;
        cnShortCode: string;
        primaryVideo: unknown;
        altVideo: unknown;
        videoMatchType: string;
      }>;
    };
    expect(bases.items[0]?.imageUrl).toBe("https://api.test/v1/library/media/bases/test_1.webp");
    expect(bases.items[0]?.fallbackImageUrl).toBe("https://aicoc.xyz/previews/site/test.webp");
    expect(bases.items[0]?.cnShortCode).toBe("TH18:WB:TESTCODE123");
    expect(bases.items[0]?.primaryVideo).toBeNull();
    expect(bases.items[0]?.altVideo).toBeNull();
    expect(bases.items[0]?.videoMatchType).toBe("none");

    // Base with exact video returns ONLY that exact video with startSec
    const globalRes = await fetchFn(new Request("https://api.test/v1/library/bases?region=global&lang=zh"), env, ctx);
    const globalBases = (await globalRes.json()) as {
      items: Array<{ id: string; primaryVideo: { externalId: string; startSec: number } | null; altVideo: unknown; videoMatchType: string }>;
    };
    expect(globalBases.items[0]?.primaryVideo?.externalId).toBe("abc12345678");
    expect(globalBases.items[0]?.primaryVideo?.startSec).toBe(45);
    expect(globalBases.items[0]?.altVideo).toBeNull();
    expect(globalBases.items[0]?.videoMatchType).toBe("exact");

    // Army with no exact video MUST NOT attach Bilibili seed fallback
    const armiesRes = await fetchFn(new Request("https://api.test/v1/library/armies?lang=zh"), env, ctx);
    expect(armiesRes.status).toBe(200);
    const armies = (await armiesRes.json()) as {
      items: Array<{ primaryVideo: unknown; altVideo: unknown; videoMatchType: string }>;
    };
    expect(armies.items[0]?.primaryVideo).toBeNull();
    expect(armies.items[0]?.altVideo).toBeNull();
    expect(armies.items[0]?.videoMatchType).toBe("none");

    // Detail endpoint must not return unrelated same-TH relatedVideos
    const detailRes = await fetchFn(new Request("https://api.test/v1/library/detail/base/base_cn_1?lang=zh"), env, ctx);
    expect(detailRes.status).toBe(200);
    const detail = (await detailRes.json()) as { relatedVideos: unknown[] };
    expect(detail.relatedVideos).toEqual([]);

    const mediaRes = await fetchFn(new Request("https://api.test/v1/library/media/bases/test_1.webp"), env, ctx);
    expect(mediaRes.status).toBe(200);
    expect(mediaRes.headers.get("Content-Type")).toBe("image/webp");
    expect(new Uint8Array(await mediaRes.arrayBuffer())).toEqual(new Uint8Array([1, 2, 3, 4]));
  });

  it("increments copy_count and auto-hides base after 3 broken reports", async () => {
    const { env, db } = setupMockEnv();
    const handler = createHandler(fetch);
    const fetchFn = handler.fetch!;
    const ctx = createTestContext();

    const copyRes = await fetchFn(
      new Request("https://api.test/v1/library/event", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ type: "base", id: "base_cn_1", action: "copy" }),
      }),
      env,
      ctx,
    );
    expect(copyRes.status).toBe(200);
    expect(db.bases[0]?.copy_count).toBe(6);

    for (let i = 0; i < 3; i += 1) {
      await fetchFn(
        new Request("https://api.test/v1/library/event", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ type: "base", id: "base_cn_1", action: "report_broken" }),
        }),
        env,
        ctx,
      );
    }
    expect(db.bases[0]?.status).toBe("suspected_broken");
  });

  it("enforces X-Sync-Secret on /v1/library/admin/sync and disables standalone bilibili seeding", async () => {
    const { env, db } = setupMockEnv();
    const mockFetch: typeof fetch = async () => new Response(JSON.stringify({ code: -1 }), { status: 200 });
    const handler = createHandler(mockFetch);
    const fetchFn = handler.fetch!;
    const ctx = createTestContext();

    const unauth = await fetchFn(
      new Request("https://api.test/v1/library/admin/sync?source=bilibili", { method: "POST" }),
      env,
      ctx,
    );
    expect(unauth.status).toBe(401);

    const ok = await fetchFn(
      new Request("https://api.test/v1/library/admin/sync?source=bilibili", {
        method: "POST",
        headers: { "X-Sync-Secret": "secret-sync-token" },
      }),
      env,
      ctx,
    );
    expect(ok.status).toBe(200);
    const body = (await ok.json()) as { reports: Array<{ source: string; ok: boolean; upserted: number }> };
    expect(body.reports[0]?.source).toBe("bilibili");
    expect(body.reports[0]?.ok).toBe(true);
    expect(body.reports[0]?.upserted).toBe(0);
    expect(db.videos.length).toBe(2);
  });

  it("parses CocBaseDrop paired base+image+video objects and BlueprintCoC article army+video pairs", () => {
    const cbdHtml = `
      <script>self.__next_f.push([1,"28:[{\\"id\\":\\"abc123\\",\\"name\\":\\"TH19 War Base\\",\\"thLevel\\":19,\\"type\\":\\"war\\",\\"baseLink\\":\\"https://link.clashofclans.com/en?action=OpenLayout&id=TH19%3AWB%3AAAAAJAAAAALG5MhC\\",\\"imageUrl\\":\\"https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th19/auto/73f2.jpg\\",\\"defenseLink\\":\\"$undefined\\",\\"youtubeVideoId\\":\\"7biuhzix52Y\\",\\"tags\\":[\\"war\\"],\\"createdAt\\":\\"$D2026-11-25T00:00:00.000Z\\"},{\\"id\\":\\"def456\\",\\"name\\":\\"TH18 Legend Base\\",\\"thLevel\\":18,\\"type\\":\\"trophy\\",\\"baseLink\\":\\"https://link.clashofclans.com/en?action=OpenLayout&id=TH18%3AHV%3AAAAAJAAAAALG5MhD\\",\\"imageUrl\\":\\"https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/e51c.png\\",\\"defenseLink\\":\\"https://youtu.be/sS6CwxG_aZ4?si=xyz\\",\\"youtubeVideoId\\":\\"$undefined\\",\\"tags\\":[],\\"createdAt\\":\\"$D2026-11-26T00:00:00.000Z\\"}]"])</script>
    `;
    const parsedCbd = parseCocBaseDropPayload(cbdHtml);
    expect(parsedCbd).toHaveLength(2);
    expect(parsedCbd[0]).toMatchObject({
      id: "abc123",
      thLevel: 19,
      ytId: "7biuhzix52Y",
    });
    expect(parsedCbd[1]).toMatchObject({
      id: "def456",
      thLevel: 18,
      ytId: "sS6CwxG_aZ4",
    });

    const bpHtml = `
      <html><head><title>Top 2 TH19 Armies - Blueprint CoC</title></head><body><main>
        <h2>Super Yeti Smash</h2>
        <iframe src="https://www.youtube.com/embed/HxSAMyVyMQI"></iframe>
        <a href="https://link.clashofclans.com/en?action=CopyArmy&amp;army=u5x8s2x2">Copy</a>
        <h2>Root Rider Hybrid</h2>
        <iframe src="https://www.youtube.com/embed/utZxDD0X7-c"></iframe>
        <a href="https://link.clashofclans.com/en?action=CopyArmy&amp;army=u4x110s1x5">Copy 2</a>
      </main></body></html>
    `;
    const bpArmies = extractBlueprintArticleArmies(bpHtml, "https://blueprintcoc.com/blogs/town-hall-19/top-2");
    expect(bpArmies).toEqual([
      {
        title: "Super Yeti Smash",
        copyUrl: "https://link.clashofclans.com/en?action=CopyArmy&army=u5x8s2x2",
        ytId: "HxSAMyVyMQI",
      },
      {
        title: "Root Rider Hybrid",
        copyUrl: "https://link.clashofclans.com/en?action=CopyArmy&army=u4x110s1x5",
        ytId: "utZxDD0X7-c",
      },
    ]);
  });

  it("extracts real media.oneclash.com 1200w base map and ignores cocbases header PNG and 400w thumbnails", () => {
    const html = `
      <img src="https://cocbases.com/wp-content/uploads/2026/02/cocbases-favicon-150x150.webp" />
      <img src="https://cocbases.com/wp-content/uploads/2026/02/246b0d11-7992-478d-a18b-cd8d5f4c0659-4.png" />
      <img srcset="https://media.oneclash.com/optimized/resized-1777764079646-1600w.webp 1600w, https://media.oneclash.com/optimized/resized-1777764079646-800w.webp 800w, https://media.oneclash.com/optimized/resized-1777764079646-1200w.webp 1200w" />
      <img src="https://media.oneclash.com/optimized/resized-26270-400w.webp" />
      <img src="https://media.oneclash.com/layout/thumbniled-26270.jpg" />
    `;
    expect(extractCocbasesImageUrl(html)).toBe(
      "https://media.oneclash.com/optimized/resized-1777764079646-1200w.webp",
    );

    const logoOnlyHtml = `
      <img src="https://cocbases.com/wp-content/uploads/2026/02/246b0d11-7992-478d-a18b-cd8d5f4c0659-4.png" />
    `;
    expect(extractCocbasesImageUrl(logoOnlyHtml)).toBeNull();
  });

  it("parses Clashly RSC payloads for TH19 home and BH10 builder layouts", () => {
    const html = `
      <script>self.__next_f.push([1,"40:[{\\"id\\":\\"qbreN3buDH\\",\\"imageUrl\\":\\"https://storage.clashly.app/th19.jpg\\",\\"shareUrl\\":\\"https://link.clashofclans.com/en?action=OpenLayout&id=TH19%3AWB%3AAAAAMwAAAAKZjPi0ttZsgklEr3TH4laI\\",\\"hall\\":\\"th19\\",\\"baseTag\\":\\"trophy\\",\\"defenseTags\\":[\\"Anti-3\\"],\\"structuralTags\\":[\\"Ring\\"],\\"weekDownloads\\":1804,\\"createdAt\\":\\"2026-12-01T14:27:03.433Z\\",\\"refreshedAt\\":\\"2026-12-07T09:50:17.690Z\\",\\"author\\":{\\"id\\":\\"u1\\",\\"name\\":\\"KingMaker\\"}},{\\"id\\":\\"6EyFYE8yq6\\",\\"imageUrl\\":\\"https://storage.clashly.app/bh10.jpg\\",\\"shareUrl\\":\\"https://link.clashofclans.com/en?action=OpenLayout&id=TH10%3ABB2%3AAAAARgAAAAHbeAtgeRcYt1p1r3QkBWoM\\",\\"hall\\":\\"bh10\\",\\"baseTag\\":\\"builder\\",\\"defenseTags\\":[],\\"structuralTags\\":[],\\"weekDownloads\\":109,\\"createdAt\\":\\"2023-11-12T07:38:23.635Z\\",\\"refreshedAt\\":\\"2026-12-07T01:36:28.684Z\\",\\"author\\":{\\"id\\":\\"u2\\",\\"name\\":\\"XLR8\\"}}]"])</script>
    `;
    const entries = parseClashlyPayload(html);
    expect(entries).toHaveLength(2);
    expect(entries[0]).toMatchObject({
      id: "qbreN3buDH",
      hall: "th19",
      baseTag: "trophy",
      weekDownloads: 1804,
      authorName: "KingMaker",
      imageUrl: "https://storage.clashly.app/th19.jpg",
    });
    expect(entries[1]).toMatchObject({
      id: "6EyFYE8yq6",
      hall: "bh10",
      baseTag: "builder",
      authorName: "XLR8",
    });
  });

  it("extracts BaseMelon & ClashCodes pages while rejecting site logos/newsletters", () => {
    const bmHtml = `
      <html><head><title>NEW! Town Hall 19 War COC Base Layout 2026 with Copy Link • TH19</title></head><body>
        <img src="https://basemelon.com/assets/logo.png" />
        <img src="https://img.basemelon.com/bases/th19/4115/md-750.webp" />
        <a href="https://link.clashofclans.com/en?action=OpenLayout&amp;id=TH19%3AWB%3AAAAAVwAAAAH-EseC3obWizpw">Copy</a>
      </body></html>
    `;
    const bm = extractBasemelonPage(bmHtml, "https://basemelon.com/coc-bases-th19/war-anti-3-stars-id4115");
    expect(bm).toMatchObject({
      title: "Town Hall 19 War",
      imageUrl: "https://img.basemelon.com/bases/th19/4115/md-750.webp",
      copyUrl: "https://link.clashofclans.com/en?action=OpenLayout&id=TH19%3AWB%3AAAAAVwAAAAH-EseC3obWizpw",
      ytId: null,
    });

    const ccHtml = `
      <html><head><title>Unbeatable TH19 Ranked Defense Layout Link | ClashCodes</title></head><body>
        <img src="https://clashcodes.com/uploads/logo/logo_6984.png" />
        <img src="https://clashcodes.com/assets/img/newsletter.webp" />
        <img src="https://clashcodes.com/uploads/bases/th19-ranked-battle-defense.jpg" />
        <a href="https://link.clashofclans.com/en/?action=OpenLayout&amp;id=TH19%3AWB%3AAAAADgAAA">Copy</a>
        <iframe src="https://www.youtube.com/embed/dQw4w9WgXcQ"></iframe>
      </body></html>
    `;
    const cc = extractClashCodesPage(ccHtml, "https://clashcodes.com/unbeatable-th19-ranked-defense-layout-link");
    expect(cc).toMatchObject({
      title: "Unbeatable TH19 Ranked Defense Layout Link",
      imageUrl: "https://clashcodes.com/uploads/bases/th19-ranked-battle-defense.jpg",
      copyUrl: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH19%3AWB%3AAAAADgAAA",
      ytId: "dQw4w9WgXcQ",
    });
  });

  it("resolves exact videos by ID even when 300+ newer videos exist in strategy_videos", async () => {
    const { env, db } = setupMockEnv();
    for (let i = 0; i < 300; i += 1) {
      db.videos.push({
        id: `yt:noise_${i}`,
        platform: "youtube",
        external_id: `noise_${String(i).padStart(7, "0")}`,
        title: `Newer Video ${i}`,
        channel_name: "Filler",
        thumbnail_url: null,
        duration_sec: null,
        lang: "en",
        th_level: 19,
        kind: "army",
        archetype_key: "dragon",
        published_at: 1800000000 + i,
      });
    }
    db.armies[0]!.video_id = "yt:abc12345678";
    db.armies[0]!.video_start_sec = 12;

    const handler = createHandler(fetch);
    const res = await handler.fetch!(
      new Request("https://api.test/v1/library/armies?lang=zh"),
      env,
      createTestContext(),
    );
    expect(res.status).toBe(200);
    const body = (await res.json()) as {
      items: Array<{ primaryVideo: { externalId: string; startSec: number } | null; videoMatchType: string }>;
    };
    expect(body.items[0]?.videoMatchType).toBe("exact");
    expect(body.items[0]?.primaryVideo?.externalId).toBe("abc12345678");
    expect(body.items[0]?.primaryVideo?.startSec).toBe(12);
  });

  it("extracts Blueprint CoC pro base links with real base screenshots, ignores promo banners, and marks text-only links null", () => {
    const html = `
      <html><head><title>Top 10 Bases Every TH - Blueprint CoC</title></head><body>
      <header><img src="https://cdn.shopify.com/s/files/banner.jpg" /></header>
      <main>
        <img src="//blueprintcoc.com/cdn/shop/articles/BP-Thumbnail-Top10.jpg" alt="Article Cover" />
        <h3>TH19 Anti-3 Legend Layout</h3>
        <iframe src="https://www.youtube.com/embed/PikLwDXLges"></iframe>
        <img src="https://cdn.shopify.com/s/files/1/0472/7265/7051/files/B1_1024x1024.jpg?v=1796635886" alt="Copy Base Link #1" />
        <a title="Base Link #1" href="https://link.clashofclans.com/en/?action=OpenLayout&amp;id=TH19%3AHV%3AAAAASgAAAAIaQ1Fb">Base Link #1</a>
        <img src="https://cdn.shopify.com/s/files/1/0472/7265/7051/files/Blueprint-CoC---Blue-Pack-Web_480x480.jpg" alt="TH19 Blue Base Pack" />
        <h3>TH9 Lower Hall War Base</h3>
        <iframe src="https://www.youtube.com/embed/k9876543210"></iframe>
        <a title="TH9 CWL Anti-Air" href="https://link.clashofclans.com/en/?action=OpenLayout&amp;id=TH9%3AWB%3AAAAAUQAAAAHf4OoX">Base Link #2</a>
      </main></body></html>
    `;
    const entries = extractBlueprintArticleBases(html, "https://blueprintcoc.com/blogs/coc-base-layouts/top-10-bases-every-th");
    expect(entries).toEqual([
      {
        title: "TH19 Anti-3 Legend Layout",
        copyUrl: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH19%3AHV%3AAAAASgAAAAIaQ1Fb",
        ytId: "PikLwDXLges",
        imageUrl: "https://cdn.shopify.com/s/files/1/0472/7265/7051/files/B1_1024x1024.jpg?v=1796635886",
      },
      {
        title: "TH9 CWL Anti-Air",
        copyUrl: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH9%3AWB%3AAAAAUQAAAAHf4OoX",
        ytId: "k9876543210",
        imageUrl: null,
      },
    ]);
  });

  it("enriches Chinese base/army metadata, computes qualityTier/sourceLabel, and filters tier=pro", async () => {
    const baseTags = enrichBaseTagsZh({
      category: "war_anti3",
      titleEn: "TH9 Anti Dragon Ring Base with Double Poison",
      titleZh: "9本 防三星",
      rawTags: ["cwl", "anti air", "id991", "护资源"],
      village: "home",
      thLevel: 9,
      sourceName: "blueprint",
      hasExactVideo: true,
    });
    expect(baseTags).toContain("职业精选");
    expect(baseTags).toContain("实测视频");
    expect(baseTags).toContain("防飞龙");
    expect(baseTags).toContain("回字阵");
    expect(baseTags).toContain("低本神阵");
    expect(baseTags).not.toContain("id991");

    const parsedArmy = parseCopyArmyUrl(
      "https://link.clashofclans.com/en?action=CopyArmy&army=h0p4e10_14-1p9e17_48u8x8-4x5s2x2-3x5",
    );
    expect(parsedArmy).not.toBeNull();
    const summaryZh = buildArmySummaryZh(parsedArmy, 17);
    expect(summaryZh).toContain("飞龙×8");
    expect(summaryZh).toContain("狂暴");

    const armyTags = enrichArmyTagsZh({
      parsed: parsedArmy,
      titleEn: "TH17 Dragon Smash",
      rawTags: [],
      thLevel: 17,
      style: "air",
      scenario: "war",
      difficulty: 1,
      sourceName: "blueprint",
      hasExactVideo: true,
    });
    expect(armyTags).toContain("职业教学");
    expect(armyTags).toContain("飞龙流");
    expect(armyTags).toContain("新手友好");

    const { env, db } = setupMockEnv();
    db.bases.push({
      id: "base_pro_bp",
      village: "home",
      th_level: 19,
      region: "global",
      category: "war_anti3",
      tags_json: '["Anti-3"]',
      title_zh: "19本 职业联赛阵",
      title_en: "TH19 Pro League Base",
      image_r2_key: "bases/bp_test1.jpg",
      image_source_url: "https://cdn.shopify.com/s/files/1/0472/7265/7051/files/B1_1024x1024.jpg",
      copy_url: "https://link.clashofclans.com/en?action=OpenLayout&id=TH19%3AWB%3ABlueprint1",
      cn_short_code: null,
      author_name: "Blueprint CoC",
      source_name: "blueprint",
      source_url: "https://blueprintcoc.com/blogs/coc-base-layouts/top-10",
      video_id: "yt:abc12345678",
      video_start_sec: 0,
      copy_count: 15,
      report_broken_count: 0,
      status: "active",
      published_at: 1796500000,
    });
    db.bases.push({
      id: "base_yt_thumb_bad",
      village: "home",
      th_level: 19,
      region: "global",
      category: "war_anti3",
      tags_json: '["Anti-3"]',
      title_zh: "假阵图测试项",
      title_en: "Bad Video Thumb Base",
      image_r2_key: "videos/yt_bad12345678.jpg",
      image_source_url: "https://i.ytimg.com/vi/bad12345678/hqdefault.jpg",
      copy_url: "https://link.clashofclans.com/en?action=OpenLayout&id=TH19%3AWB%3ABadThumb",
      cn_short_code: null,
      author_name: "Blueprint CoC",
      source_name: "blueprint",
      source_url: "https://blueprintcoc.com/blogs/coc-base-layouts/top-10",
      video_id: "yt:abc12345678",
      video_start_sec: 0,
      copy_count: 99,
      report_broken_count: 0,
      status: "active",
      published_at: 1796600000,
    });
    db.armies.push({
      ...db.armies[0]!,
      id: "army_bp_pro",
      source_name: "blueprint",
      author_name: "Blueprint CoC",
      summary_zh: "",
      video_id: "yt:abc12345678",
    });

    const handler = createHandler(fetch);
    const allBasesRes = await handler.fetch!(
      new Request("https://api.test/v1/library/bases?lang=zh"),
      env,
      createTestContext(),
    );
    expect(allBasesRes.status).toBe(200);
    const allBases = (await allBasesRes.json()) as { items: Array<{ id: string }> };
    expect(allBases.items.some((i) => i.id === "base_yt_thumb_bad")).toBe(false);

    const proBasesRes = await handler.fetch!(
      new Request("https://api.test/v1/library/bases?tier=pro&lang=zh"),
      env,
      createTestContext(),
    );
    expect(proBasesRes.status).toBe(200);
    const proBases = (await proBasesRes.json()) as {
      items: Array<{ id: string; qualityTier: string; sourceLabel: string }>;
    };
    expect(proBases.items.some((i) => i.id === "base_yt_thumb_bad")).toBe(false);
    expect(proBases.items.every((i) => i.qualityTier === "pro")).toBe(true);
    expect(proBases.items[0]?.sourceLabel).toBe("Blueprint 职业团队");

    const proArmiesRes = await handler.fetch!(
      new Request("https://api.test/v1/library/armies?tier=pro&lang=zh"),
      env,
      createTestContext(),
    );
    expect(proArmiesRes.status).toBe(200);
    const proArmies = (await proArmiesRes.json()) as {
      items: Array<{ id: string; qualityTier: string; sourceLabel: string; summaryZh: string }>;
    };
    expect(proArmies.items).toHaveLength(1);
    expect(proArmies.items[0]?.qualityTier).toBe("pro");
    expect(proArmies.items[0]?.sourceLabel).toBe("Blueprint 职业团队");
  });

  it("rejects mismatched army videos while preserving aligned strategy videos", () => {
    expect(
      isArmyVideoAligned(
        {
          thLevel: 17,
          titleEn: "Triple Any Base: Best TH17 Attack Strategies + Link!",
          titleZh: "17本 超级大雪怪+超级炸弹人",
          coreUnits: ["Super Yeti", "Super Wall Breaker"],
          parsedArmy: null,
          sourceName: "blueprint",
        },
        {
          title: "Get 320 Trophies Every Time with This RC Walk Dragon Strategy! | TH17",
          startSec: 0,
        },
      ),
    ).toBe(false);

    expect(
      isArmyVideoAligned(
        {
          thLevel: 18,
          titleEn: "Copy Dragon Army Link",
          titleZh: "18本 飞龙+气球",
          coreUnits: ["Dragon", "Balloon"],
          parsedArmy: null,
          sourceName: "blueprint",
        },
        {
          title: "STRONGEST Top 4 TH9 Attack Strategies in CoC 2025",
          startSec: 0,
        },
      ),
    ).toBe(false);

    expect(
      isArmyVideoAligned(
        {
          thLevel: 16,
          titleEn: "🔗 Copy Hydra Spam Army Link 🔗",
          titleZh: "16本 水龙飞龙+龙骑士+气球兵",
          coreUnits: ["Dragon", "Dragon Rider", "Balloon"],
          parsedArmy: null,
          sourceName: "blueprint",
        },
        {
          title: "Top 3 TH16 Attack Strategies for Easy 3 Stars 2026 | Clash of Clans",
          startSec: 0,
        },
      ),
    ).toBe(false);

    expect(
      isArmyVideoAligned(
        {
          thLevel: 17,
          titleEn: "BEST TH17 Root Rider Strategy",
          titleZh: "17本 根蔓骑士+天使",
          coreUnits: ["Root Rider", "Healer"],
          parsedArmy: null,
          sourceName: "blueprint",
        },
        {
          title: "BEST TH17 Root Rider Strategy I Recommend for Legend League Ranked Mode",
          startSec: 0,
        },
      ),
    ).toBe(true);
  });

  it("extracts Blueprint forward-placed Scout view image, ignores JSON-LD script copy links, and stops at next heading", () => {
    const html = `
      <html><head><title>Best TH13 Hybrid Base - Blueprint CoC</title></head><body>
      <main>
        <script type="application/ld+json">{"url":"https://link.clashofclans.com/en/?action=OpenLayout&id=TH13%3AHV%3AAAAJHP123456"}</script>
        <h2>The ULTIMATE TH13 HYBRID Base</h2>
        <a href="https://link.clashofclans.com/en/?action=OpenLayout&amp;id=TH13%3AHV%3AAAAJHP123456">Base Link</a>
        <a href="https://link.clashofclans.com/en/?action=OpenLayout&amp;id=TH13%3AHV%3AAAAJHP123456">Copy Link</a>
        <img alt="Skeleton view" src="https://cdn.shopify.com/s/files/1/0472/7265/7051/files/TH13-HB-Skeleton_view_600x600.jpg" />
        <img alt="Scout view" src="https://cdn.shopify.com/s/files/1/0472/7265/7051/files/TH13-HB-Scout_view_600x600.jpg" />
        <img alt="Trap view" src="https://cdn.shopify.com/s/files/1/0472/7265/7051/files/TH13-HB-Trap_view_600x600.jpg" />
        <h3>QC Hybrid defense</h3>
        <img alt="QC Hybrid defense" src="https://cdn.shopify.com/s/files/1/0472/7265/7051/files/TH13-HB-QC_Hybrid_defense_600x600.jpg" />
        <h3>Second Base Without Image</h3>
        <a href="https://link.clashofclans.com/en/?action=OpenLayout&amp;id=TH13%3AHV%3AAAAJHP999999">Second Link</a>
      </main></body></html>
    `;
    const entries = extractBlueprintArticleBases(
      html,
      "https://blueprintcoc.com/blogs/town-hall-13/best-th13-hybrid-base",
    );
    expect(entries).toEqual([
      {
        title: "The ULTIMATE TH13 HYBRID Base",
        copyUrl: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH13%3AHV%3AAAAJHP123456",
        ytId: null,
        imageUrl: "https://cdn.shopify.com/s/files/1/0472/7265/7051/files/TH13-HB-Scout_view_600x600.jpg",
      },
      {
        title: "Second Base Without Image",
        copyUrl: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH13%3AHV%3AAAAJHP999999",
        ytId: null,
        imageUrl: null,
      },
    ]);
  });

  it("reports Blueprint HTTP 403 sitemap blocks as error instead of silent ok/0", async () => {
    const { env, db } = setupMockEnv();
    const blockedFetch: typeof fetch = async () => new Response("Forbidden", { status: 403 });
    const summary = await runLibrarySync(env, blockedFetch, {
      mode: "cron",
      source: "blueprint_bases",
    });
    expect(summary.reports).toHaveLength(1);
    expect(summary.reports[0]).toMatchObject({
      source: "blueprint_bases",
      ok: false,
      upserted: 0,
    });
    expect(summary.reports[0]?.error).toMatch(/HTTP 403/);
    expect(db.syncRuns[0]).toMatchObject({
      source_name: "blueprint_bases",
      last_status: "error",
      items_upserted: 0,
    });
  });

  it("supports prefetchedHtml on /v1/library/admin/sync for clashly without calling clashly.app from Worker", async () => {
    const { env, db } = setupMockEnv();
    env.SYNC_ADMIN_TOKEN = "secret-sync-token";
    const fetchedUrls: string[] = [];
    const mockFetch: typeof fetch = async (input) => {
      const u = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      fetchedUrls.push(u);
      return new Response(new Uint8Array([1, 2, 3, 4]), {
        status: 200,
        headers: { "Content-Type": "image/jpeg" },
      });
    };

    const samplePayload = JSON.stringify({
      id: "cl_th19_1",
      shareUrl: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH19%3AHV%3AAAAAClashlyTest1",
      imageUrl: "https://storage.clashly.app/test_th19.jpg",
      hall: "th19",
      baseTag: "War",
      defenseTags: ["Anti 3 Star"],
      structuralTags: [],
      weekDownloads: 120,
      createdAt: "$D2026-12-10T00:00:00.000Z",
      refreshedAt: "$D2026-12-17T00:00:00.000Z",
      author: { name: "ClashlyBuilder" },
    });
    const html = `<script>self.__next_f.push([1,${JSON.stringify(samplePayload)}])</script>`;

    const handler = createHandler(mockFetch);
    const res = await handler.fetch!(
      new Request("https://api.test/v1/library/admin/sync?source=clashly&village=home&th=19&limit=5", {
        method: "POST",
        headers: {
          "X-Sync-Secret": "secret-sync-token",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ prefetchedHtml: [html] }),
      }),
      env,
      createTestContext(),
    );
    expect(res.status).toBe(200);
    const body = (await res.json()) as { reports: Array<{ source: string; ok: boolean; upserted: number }> };
    expect(body.reports[0]).toMatchObject({ source: "clashly", ok: true, upserted: 1 });
    expect(fetchedUrls.some((u) => u.includes("clashly.app/bases/"))).toBe(false);
    expect(db.bases.some((b) => b.dedup_key === "clashly:TH19:HV:AAAAClashlyTest1")).toBe(true);
    expect(db.batchCalls).toBeGreaterThan(0);
  });

  it("reports Clashly HTTP 403 blocks as error instead of silent ok/0", async () => {
    const { env, db } = setupMockEnv();
    const blockedFetch: typeof fetch = async () => new Response("Forbidden", { status: 403 });
    const summary = await runLibrarySync(env, blockedFetch, {
      mode: "manual",
      source: "clashly",
      village: "home",
      th: 19,
    });
    expect(summary.reports[0]).toMatchObject({
      source: "clashly",
      ok: false,
      upserted: 0,
    });
    expect(summary.reports[0]?.error).toMatch(/HTTP 403/);
    expect(db.syncRuns[0]).toMatchObject({
      source_name: "clashly",
      last_status: "error",
    });
  });

  it("mirrors AiCOC images concurrently and batches D1 upserts", async () => {
    const { env, db, r2 } = setupMockEnv();
    const mockFetch: typeof fetch = async (input) => {
      const u = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      if (u.startsWith("https://aicoc.xyz/api/layouts")) {
        return new Response(
          JSON.stringify({
            layouts: [
              {
                id: 101,
                hall: 18,
                category: "war",
                title: "18本测试阵型1",
                share_url: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAAAiCocBatchOne",
                image_url: "/previews/site/101.webp",
                created_at: "2026-12-16T00:00:00Z",
                client: "global",
              },
              {
                id: 102,
                hall: 18,
                category: "trophy",
                title: "18本测试阵型2",
                share_url: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AHV%3AAAAAiCocBatchTwo",
                image_url: "/previews/site/102.webp",
                created_at: "2026-12-16T01:00:00Z",
                client: "global",
              },
            ],
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      return new Response(new Uint8Array([9, 8, 7, 6]), {
        status: 200,
        headers: { "Content-Type": "image/webp" },
      });
    };

    const summary = await runLibrarySync(env, mockFetch, {
      mode: "manual",
      source: "aicoc",
      region: "global",
      limit: 10,
    });
    expect(summary.reports[0]).toMatchObject({ source: "aicoc", ok: true, upserted: 2 });
    expect(db.batchCalls).toBe(1);
    expect(await r2.head("bases/aicoc_101.webp")).not.toBeNull();
    expect(await r2.head("bases/aicoc_102.webp")).not.toBeNull();
    expect(db.bases.some((b) => b.dedup_key === "aicoc:global:TH18:WB:AAAAiCocBatchOne")).toBe(true);
    expect(db.bases.some((b) => b.dedup_key === "aicoc:global:TH18:HV:AAAAiCocBatchTwo")).toBe(true);
  });

  it("sorts bases and armies chronologically on sort=newest and blends recency on sort=recommended", async () => {
    const { env, db } = setupMockEnv();
    const handler = createHandler(fetch);

    db.executedSqls = [];
    const baseNewestRes = await handler.fetch!(
      new Request("https://api.test/v1/library/bases?sort=newest&limit=5"),
      env,
      createTestContext(),
    );
    expect(baseNewestRes.status).toBe(200);
    const baseNewestSql = db.executedSqls.find((s) => s.includes("FROM base_layouts") && s.includes("ORDER BY")) ?? "";
    const baseNewestOrder = baseNewestSql.split("ORDER BY")[1] ?? "";
    expect(baseNewestOrder).toContain("published_at DESC");
    expect(baseNewestOrder).not.toContain("video_id IS NOT NULL");

    db.executedSqls = [];
    const baseRecRes = await handler.fetch!(
      new Request("https://api.test/v1/library/bases?sort=recommended&limit=5"),
      env,
      createTestContext(),
    );
    expect(baseRecRes.status).toBe(200);
    const baseRecSql = db.executedSqls.find((s) => s.includes("FROM base_layouts") && s.includes("ORDER BY")) ?? "";
    const baseRecOrder = baseRecSql.split("ORDER BY")[1] ?? "";
    expect(baseRecOrder).toContain("published_at - 1767225600");

    db.executedSqls = [];
    const armyNewestRes = await handler.fetch!(
      new Request("https://api.test/v1/library/armies?sort=newest&limit=5"),
      env,
      createTestContext(),
    );
    expect(armyNewestRes.status).toBe(200);
    const armyNewestSql = db.executedSqls.find((s) => s.includes("FROM army_comps") && s.includes("ORDER BY")) ?? "";
    expect(armyNewestSql).toContain("ORDER BY published_at DESC, upvotes DESC LIMIT ? OFFSET ?");
  });

  it("extracts multilingual explicit Town Halls and aligns base videos", () => {
    expect(extractExplicitTownHalls("Best TH19 War Base With Link")).toEqual([19]);
    expect(extractExplicitTownHalls("Town Hall 19 CWL Base")).toEqual([19]);
    expect(extractExplicitTownHalls("19本冲杯阵型")).toEqual([19]);
    expect(extractExplicitTownHalls("قویترین ترکیب زمینی تاون هال 19")).toEqual([19]);
    expect(extractExplicitTownHalls("أقوى تصميم تاون 18 ضد المسح")).toEqual([18]);
    expect(extractExplicitTownHalls("Best Base for TH15–TH18")).toEqual([15, 18]);
    expect(extractExplicitTownHalls("Anti 3 Star Legend Layout")).toEqual([]);

    expect(isBaseVideoAligned(18, "TH19 War Base With Link")).toBe(false);
    expect(isBaseVideoAligned(18, "قویترین ترکیب زمینی تاون هال 19")).toBe(false);
    expect(isBaseVideoAligned(18, "19本最强防守阵")).toBe(false);
    expect(isBaseVideoAligned(18, "Best Base for TH15–TH18")).toBe(true);
    expect(isBaseVideoAligned(18, "Anti 3 Star Legend Layout")).toBe(true);
    expect(isBaseVideoAligned(18, "")).toBe(false);
  });

  it("strips TH-mismatched videos on /v1/library/bases and omits them when hasVideo=1", async () => {
    const { env, db } = setupMockEnv();
    db.videos.push(
      {
        id: "yt:bad19vid001",
        platform: "youtube",
        external_id: "bad19vid001",
        title: "This TH19 Base Is a NIGHTMARE! (Base Link)",
        channel_name: "TestChan",
        thumbnail_url: "https://i.ytimg.com/vi/bad19vid001/hqdefault.jpg",
        duration_sec: 600,
        lang: "en",
        th_level: 19,
        kind: "base",
        archetype_key: "war",
        published_at: 1796256000,
      },
      {
        id: "yt:good18vid01",
        platform: "youtube",
        external_id: "good18vid01",
        title: "Best TH18 War Base With Link",
        channel_name: "TestChan",
        thumbnail_url: "https://i.ytimg.com/vi/good18vid01/hqdefault.jpg",
        duration_sec: 600,
        lang: "en",
        th_level: 18,
        kind: "base",
        archetype_key: "war",
        published_at: 1796256000,
      },
    );
    db.bases.push(
      {
        id: "base_th18_badvid",
        village: "home",
        th_level: 18,
        region: "global",
        category: "war",
        tags_json: "[]",
        title_zh: "18本阵型A",
        title_en: "TH18 War Base A",
        image_r2_key: "bases/th18_a.jpg",
        image_source_url: "https://example.com/a.jpg",
        copy_url: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAAA1",
        cn_short_code: null,
        author_name: "CocBaseDrop",
        source_name: "cocbasedrop",
        source_url: "https://cocbasedrop.com/browse",
        video_id: "yt:bad19vid001",
        video_start_sec: 0,
        copy_count: 1,
        published_at: 1796256000,
        status: "active",
      },
      {
        id: "base_th18_goodvid",
        village: "home",
        th_level: 18,
        region: "global",
        category: "war",
        tags_json: "[]",
        title_zh: "18本阵型B",
        title_en: "TH18 War Base B",
        image_r2_key: "bases/th18_b.jpg",
        image_source_url: "https://example.com/b.jpg",
        copy_url: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAAA2",
        cn_short_code: null,
        author_name: "CocBaseDrop",
        source_name: "cocbasedrop",
        source_url: "https://cocbasedrop.com/browse",
        video_id: "yt:good18vid01",
        video_start_sec: 0,
        copy_count: 1,
        published_at: 1796256000,
        status: "active",
      },
    );

    const handler = createHandler(fetch);
    const listRes = await handler.fetch!(
      new Request("https://api.test/v1/library/bases?village=home&region=global&limit=20"),
      env,
      createTestContext(),
    );
    expect(listRes.status).toBe(200);
    const listBody = (await listRes.json()) as {
      items: Array<{ id: string; primaryVideo: { externalId: string } | null; videoMatchType: string }>;
    };
    const badItem = listBody.items.find((i) => i.id === "base_th18_badvid");
    const goodItem = listBody.items.find((i) => i.id === "base_th18_goodvid");
    expect(badItem?.primaryVideo).toBeNull();
    expect(badItem?.videoMatchType).toBe("none");
    expect(goodItem?.primaryVideo?.externalId).toBe("good18vid01");
    expect(goodItem?.videoMatchType).toBe("exact");

    const vidRes = await handler.fetch!(
      new Request("https://api.test/v1/library/bases?village=home&region=global&hasVideo=1&limit=20"),
      env,
      createTestContext(),
    );
    expect(vidRes.status).toBe(200);
    const vidBody = (await vidRes.json()) as { items: Array<{ id: string }> };
    expect(vidBody.items.map((i) => i.id)).toEqual(["base_th18_goodvid"]);
  });

  it("skips TH-mismatched and auto-scraped attack-video entries during cocbasedrop sync", async () => {
    const { env, db } = setupMockEnv();
    const entries = [
      {
        id: "cbd_link_mismatch",
        name: "TH18 War Base",
        thLevel: 18,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH17%3AWB%3AAAAMismatch1",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/auto/mismatch1.jpg",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
      {
        id: "cbd_img_mismatch",
        name: "TH13 War Base",
        thLevel: 13,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH13%3AWB%3AAAAImgMis1",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th9/manual/bad9.png",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
      {
        id: "cbd_th19_vid",
        name: "TH18 War Base",
        thLevel: 18,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAATh19Vid1",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/auto/th19vid.jpg",
        youtubeVideoId: "Th19Vid0001",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
      {
        id: "cbd_persian_th19",
        name: "TH18 War Base",
        thLevel: 18,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAAPersian1",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/auto/persian19.jpg",
        youtubeVideoId: "Pers19Vid01",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
      {
        id: "cbd_thrower_army",
        name: "TH18 War Base",
        thLevel: 18,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAAThrower1",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/auto/thrower.jpg",
        youtubeVideoId: "Thrower0001",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
      {
        id: "cbd_bowler_meta",
        name: "TH18 War Base",
        thLevel: 18,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAABowlerM1",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/auto/bowler.jpg",
        youtubeVideoId: "BowlerM0001",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
      {
        id: "cbd_good_th18",
        name: "TH18 War Base",
        thLevel: 18,
        type: "war",
        baseLink: "https://link.clashofclans.com/en/?action=OpenLayout&id=TH18%3AWB%3AAAAGoodTh18",
        imageUrl: "https://storage.googleapis.com/coc-base-drop.firebasestorage.app/bases/th18/auto/good18.jpg",
        youtubeVideoId: "GoodTh18Vid",
        createdAt: "$D2026-12-10T00:00:00.000Z",
      },
    ];
    const html = `<script>self.__next_f.push([1,${JSON.stringify(JSON.stringify(entries))}])</script>`;
    const oembedTitles: Record<string, string> = {
      Th19Vid0001: "TH19 War Base With Link",
      Pers19Vid01: "قویترین ترکیب زمینی تاون هال 19",
      Thrower0001: "NEW EASIEST TH18 THROWER ARMY",
      BowlerM0001: "NEW TH18 SUPER BOWLER META! DESTROYS LEGEND LEAGUE 1 BASES!",
      GoodTh18Vid: "Best TH18 War Base With Link",
    };

    const mockFetch: typeof fetch = async (input) => {
      const u = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
      if (u.includes("cocbasedrop.com")) {
        return new Response(u.endsWith("/browse") ? html : "<html></html>", {
          status: 200,
          headers: { "Content-Type": "text/html" },
        });
      }
      if (u.includes("youtube.com/oembed")) {
        const ytMatch = /v%3D([A-Za-z0-9_-]{11})|v=([A-Za-z0-9_-]{11})/.exec(u);
        const ytId = ytMatch?.[1] ?? ytMatch?.[2] ?? "";
        return new Response(
          JSON.stringify({
            title: oembedTitles[ytId] ?? "Unknown",
            author_name: "BuilderChan",
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      return new Response(new Uint8Array([1, 2, 3, 4]), {
        status: 200,
        headers: { "Content-Type": "image/jpeg" },
      });
    };

    const summary = await runLibrarySync(env, mockFetch, {
      mode: "manual",
      source: "cocbasedrop",
    });
    expect(summary.reports[0]).toMatchObject({ source: "cocbasedrop", ok: true, upserted: 1 });
    const cbdBases = db.bases.filter((b) => b.source_name === "cocbasedrop");
    expect(cbdBases).toHaveLength(1);
    expect(cbdBases[0]?.dedup_key).toBe("cocbasedrop:TH18:WB:AAAGoodTh18");
    expect(cbdBases[0]?.video_id).toBe("yt:GoodTh18Vid");
  });
});
