-- Tactical Library Schema for CC Buddy (Global + CN dual-server)

CREATE TABLE IF NOT EXISTS strategy_videos (
  id TEXT PRIMARY KEY,
  platform TEXT NOT NULL,
  external_id TEXT NOT NULL,
  title TEXT NOT NULL,
  channel_name TEXT NOT NULL,
  channel_id TEXT,
  thumbnail_url TEXT,
  duration_sec INTEGER,
  lang TEXT NOT NULL DEFAULT 'en',
  th_level INTEGER,
  kind TEXT NOT NULL DEFAULT 'both',
  archetype_key TEXT,
  published_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS base_layouts (
  id TEXT PRIMARY KEY,
  dedup_key TEXT NOT NULL UNIQUE,
  village TEXT NOT NULL DEFAULT 'home',
  th_level INTEGER NOT NULL,
  region TEXT NOT NULL,
  category TEXT NOT NULL,
  tags_json TEXT NOT NULL DEFAULT '[]',
  title_zh TEXT NOT NULL,
  title_en TEXT NOT NULL,
  image_r2_key TEXT,
  image_source_url TEXT,
  copy_url TEXT,
  cn_short_code TEXT,
  author_name TEXT NOT NULL,
  source_name TEXT NOT NULL,
  source_url TEXT,
  video_id TEXT,
  video_start_sec INTEGER NOT NULL DEFAULT 0,
  copy_count INTEGER NOT NULL DEFAULT 0,
  report_broken_count INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'active',
  published_at INTEGER NOT NULL,
  synced_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS army_comps (
  id TEXT PRIMARY KEY,
  dedup_key TEXT NOT NULL UNIQUE,
  th_level INTEGER NOT NULL,
  region TEXT NOT NULL DEFAULT 'both',
  style TEXT NOT NULL,
  scenario TEXT NOT NULL DEFAULT 'war',
  difficulty INTEGER NOT NULL DEFAULT 2,
  tags_json TEXT NOT NULL DEFAULT '[]',
  core_units_json TEXT NOT NULL DEFAULT '[]',
  title_zh TEXT NOT NULL,
  title_en TEXT NOT NULL,
  summary_zh TEXT NOT NULL DEFAULT '',
  summary_en TEXT NOT NULL DEFAULT '',
  copy_url TEXT NOT NULL,
  parsed_army_json TEXT NOT NULL,
  housing_space INTEGER NOT NULL DEFAULT 0,
  author_name TEXT NOT NULL,
  source_name TEXT NOT NULL,
  source_url TEXT,
  video_id TEXT,
  video_start_sec INTEGER NOT NULL DEFAULT 0,
  upvotes INTEGER NOT NULL DEFAULT 0,
  copy_count INTEGER NOT NULL DEFAULT 0,
  report_broken_count INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL DEFAULT 'active',
  published_at INTEGER NOT NULL,
  synced_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS sync_runs (
  source_name TEXT PRIMARY KEY,
  last_run_at INTEGER NOT NULL,
  last_status TEXT NOT NULL,
  items_upserted INTEGER NOT NULL DEFAULT 0,
  last_error TEXT
);

CREATE INDEX IF NOT EXISTS idx_bases_filter ON base_layouts(status, region, village, th_level, category, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_bases_hot ON base_layouts(status, copy_count DESC, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_armies_filter ON army_comps(status, th_level, style, scenario, upvotes DESC);
CREATE INDEX IF NOT EXISTS idx_videos_match ON strategy_videos(kind, lang, archetype_key, th_level, published_at DESC);
