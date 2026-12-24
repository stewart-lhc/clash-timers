-- Bilingual official news columns & parsed monthly seasonal events

ALTER TABLE official_news ADD COLUMN title_zh TEXT;
ALTER TABLE official_news ADD COLUMN url_zh TEXT;

CREATE TABLE IF NOT EXISTS seasonal_events (
  id TEXT PRIMARY KEY,
  title_en TEXT NOT NULL,
  title_zh TEXT NOT NULL DEFAULT '',
  summary_en TEXT NOT NULL DEFAULT '',
  summary_zh TEXT NOT NULL DEFAULT '',
  kind TEXT NOT NULL DEFAULT 'event',
  start_at INTEGER NOT NULL,
  end_at INTEGER NOT NULL,
  source_url_en TEXT NOT NULL DEFAULT '',
  source_url_zh TEXT,
  season_title_en TEXT NOT NULL DEFAULT '',
  season_title_zh TEXT NOT NULL DEFAULT '',
  synced_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_seasonal_events_window
  ON seasonal_events(end_at DESC, start_at ASC);
