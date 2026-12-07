-- Daily progression snapshots & official news feed for CC Buddy

CREATE TABLE IF NOT EXISTS player_daily_snapshots (
  player_tag TEXT NOT NULL,
  day_utc TEXT NOT NULL,
  clan_tag TEXT,
  player_name TEXT NOT NULL DEFAULT '',
  town_hall INTEGER NOT NULL DEFAULT 1,
  trophies INTEGER NOT NULL DEFAULT 0,
  war_stars INTEGER NOT NULL DEFAULT 0,
  donations INTEGER NOT NULL DEFAULT 0,
  donations_received INTEGER NOT NULL DEFAULT 0,
  games_champion INTEGER NOT NULL DEFAULT 0,
  gold_grab INTEGER NOT NULL DEFAULT 0,
  elixir_escapade INTEGER NOT NULL DEFAULT 0,
  heroic_heist INTEGER NOT NULL DEFAULT 0,
  maxing_pct INTEGER NOT NULL DEFAULT 0,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (player_tag, day_utc)
);

CREATE INDEX IF NOT EXISTS idx_snapshots_clan_day ON player_daily_snapshots(clan_tag, day_utc DESC);

CREATE TABLE IF NOT EXISTS official_news (
  id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  url TEXT NOT NULL,
  category TEXT NOT NULL DEFAULT 'News',
  thumbnail_url TEXT,
  published_at INTEGER NOT NULL,
  synced_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_news_published ON official_news(published_at DESC);
