import { normalizeTag } from "./coc.ts";
import type { OnlinePlayer, WorkerEnv } from "./types.ts";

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

function achievementVal(player: OnlinePlayer, nameLower: string): number {
  return player.achievements.find((a) => a.name.trim().toLowerCase() === nameLower)?.value ?? 0;
}

export async function recordDailySnapshot(env: WorkerEnv, player: OnlinePlayer): Promise<void> {
  const db = env.LIBRARY_DB;
  if (!db) return;

  const dayUtc = new Date().toISOString().slice(0, 10);
  const nowSec = Math.floor(Date.now() / 1000);
  const gamesChampion = player.gamesChampionPoints || achievementVal(player, "games champion");
  const goldGrab = achievementVal(player, "gold grab");
  const elixirEscapade = achievementVal(player, "elixir escapade");
  const heroicHeist = achievementVal(player, "heroic heist");

  try {
    await db
      .prepare(
        `INSERT INTO player_daily_snapshots
          (player_tag, day_utc, clan_tag, player_name, town_hall, trophies, war_stars, donations, donations_received, games_champion, gold_grab, elixir_escapade, heroic_heist, maxing_pct, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(player_tag, day_utc) DO UPDATE SET
           clan_tag = excluded.clan_tag,
           player_name = excluded.player_name,
           town_hall = excluded.town_hall,
           trophies = excluded.trophies,
           war_stars = excluded.war_stars,
           donations = excluded.donations,
           donations_received = excluded.donations_received,
           games_champion = MAX(excluded.games_champion, player_daily_snapshots.games_champion),
           gold_grab = MAX(excluded.gold_grab, player_daily_snapshots.gold_grab),
           elixir_escapade = MAX(excluded.elixir_escapade, player_daily_snapshots.elixir_escapade),
           heroic_heist = MAX(excluded.heroic_heist, player_daily_snapshots.heroic_heist),
           maxing_pct = excluded.maxing_pct,
           updated_at = excluded.updated_at`,
      )
      .bind(
        player.tag,
        dayUtc,
        player.clan?.tag ?? null,
        player.name,
        player.townHallLevel,
        player.trophies,
        player.warStars,
        player.donations,
        player.donationsReceived,
        gamesChampion,
        goldGrab,
        elixirEscapade,
        heroicHeist,
        player.maxing.overall.pct,
        nowSec,
      )
      .run();
  } catch {
    // Graceful no-op if 0002 migration has not been applied yet
  }
}

export async function handlePlayerSnapshots(
  rawTag: string,
  url: URL,
  env: WorkerEnv,
): Promise<Response> {
  const playerTag = normalizeTag(rawTag);
  if (!playerTag) {
    return jsonRes({ error: "INVALID_TAG", message: "Invalid Clash of Clans player tag." }, 400);
  }
  const db = env.LIBRARY_DB;
  if (!db) {
    return jsonRes({ playerTag, items: [] });
  }
  const limit = Math.min(60, Math.max(1, Number(url.searchParams.get("limit") ?? "30") || 30));

  try {
    const res = await db
      .prepare(
        `SELECT day_utc, town_hall, trophies, war_stars, donations, donations_received, games_champion, gold_grab, elixir_escapade, heroic_heist, maxing_pct, updated_at
         FROM player_daily_snapshots
         WHERE player_tag = ?
         ORDER BY day_utc DESC
         LIMIT ?`,
      )
      .bind(playerTag, limit)
      .all<{
        day_utc: string;
        town_hall: number;
        trophies: number;
        war_stars: number;
        donations: number;
        donations_received: number;
        games_champion: number;
        gold_grab: number;
        elixir_escapade: number;
        heroic_heist: number;
        maxing_pct: number;
        updated_at: number;
      }>();

    const items = (res.results ?? []).map((r) => ({
      dayUtc: r.day_utc,
      townHall: r.town_hall,
      trophies: r.trophies,
      warStars: r.war_stars,
      donations: r.donations,
      donationsReceived: r.donations_received,
      gamesChampion: r.games_champion,
      goldGrab: r.gold_grab,
      elixirEscapade: r.elixir_escapade,
      heroicHeist: r.heroic_heist,
      maxingPct: r.maxing_pct,
      updatedAt: r.updated_at,
    }));
    return jsonRes({ playerTag, items }, 200, { "Cache-Control": "public, max-age=300" });
  } catch {
    return jsonRes({ playerTag, items: [] });
  }
}

export async function handleClanGames(
  rawClanTag: string,
  env: WorkerEnv,
): Promise<Response> {
  const clanTag = normalizeTag(rawClanTag);
  if (!clanTag) {
    return jsonRes({ error: "INVALID_TAG", message: "Invalid Clash of Clans clan tag." }, 400);
  }
  const db = env.LIBRARY_DB;
  const now = new Date();
  const monthPrefix = now.toISOString().slice(0, 7); // YYYY-MM
  const baselineCutoff = `${monthPrefix}-22`;
  const isInOrAfterGames = now.getUTCDate() >= 22;

  if (!db) {
    return jsonRes({ clanTag, month: monthPrefix, totalClanPoints: 0, members: [] });
  }

  try {
    const res = await db
      .prepare(
        `SELECT player_tag, player_name, town_hall, day_utc, games_champion
         FROM player_daily_snapshots
         WHERE clan_tag = ? AND day_utc LIKE ?
         ORDER BY day_utc ASC`,
      )
      .bind(clanTag, `${monthPrefix}-%`)
      .all<{
        player_tag: string;
        player_name: string;
        town_hall: number;
        day_utc: string;
        games_champion: number;
      }>();

    const byPlayer = new Map<
      string,
      {
        tag: string;
        name: string;
        townHall: number;
        baseline: number;
        latest: number;
        baselineDay: string;
        latestDay: string;
      }
    >();

    for (const row of res.results ?? []) {
      const existing = byPlayer.get(row.player_tag);
      if (!existing) {
        byPlayer.set(row.player_tag, {
          tag: row.player_tag,
          name: row.player_name,
          townHall: row.town_hall,
          baseline: row.games_champion,
          latest: row.games_champion,
          baselineDay: row.day_utc,
          latestDay: row.day_utc,
        });
      } else {
        existing.name = row.player_name || existing.name;
        existing.townHall = row.town_hall || existing.townHall;
        // Prefer snapshot on or before the 22nd as baseline once Clan Games starts; before 22nd keep earliest snapshot of the month
        if (isInOrAfterGames && row.day_utc <= baselineCutoff && existing.baselineDay < baselineCutoff) {
          existing.baseline = row.games_champion;
          existing.baselineDay = row.day_utc;
        }
        if (row.day_utc >= existing.latestDay) {
          existing.latest = row.games_champion;
          existing.latestDay = row.day_utc;
        }
      }
    }

    const members = [...byPlayer.values()]
      .map((m) => ({
        tag: m.tag,
        name: m.name,
        townHall: m.townHall,
        deltaPoints: Math.max(0, m.latest - m.baseline),
        totalPoints: m.latest,
        baselineDay: m.baselineDay,
        latestDay: m.latestDay,
      }))
      .sort((a, b) => b.deltaPoints - a.deltaPoints || b.totalPoints - a.totalPoints);

    const totalClanPoints = members.reduce((acc, m) => acc + m.deltaPoints, 0);
    return jsonRes(
      { clanTag, month: monthPrefix, totalClanPoints, members },
      200,
      { "Cache-Control": "public, max-age=300" },
    );
  } catch {
    return jsonRes({ clanTag, month: monthPrefix, totalClanPoints: 0, members: [] });
  }
}
