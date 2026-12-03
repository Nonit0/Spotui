CREATE TABLE IF NOT EXISTS reports (
  id INTEGER PRIMARY KEY,
  created_at TEXT NOT NULL DEFAULT (datetime('now')),
  kind TEXT NOT NULL,
  title TEXT NOT NULL,
  artist TEXT NOT NULL,
  spotify_id TEXT,
  duration_ms INTEGER,
  wrong_video TEXT,
  link TEXT,
  lyrics TEXT,
  note TEXT,
  app TEXT,
  source TEXT,
  done INTEGER NOT NULL DEFAULT 0
);
