-- CAL: calendar entries. Free entries have no source; entries of other modules are copies keyed by (source, source_id)
-- and kept in sync via schedule.entry.* events (ADR-0022).
CREATE TABLE calendar_entries (
  id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  emoji TEXT NOT NULL,
  note TEXT,
  start_date TEXT NOT NULL,
  start_time TEXT,
  end_date TEXT,
  end_time TEXT,
  last_date TEXT NOT NULL,
  source TEXT,
  source_id TEXT,
  target_type TEXT,
  target_id TEXT,
  created_by TEXT REFERENCES members(id) ON DELETE SET NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  CHECK ((source IS NULL) = (source_id IS NULL))
);
CREATE UNIQUE INDEX uq_calendar_entries_source ON calendar_entries(source, source_id) WHERE source IS NOT NULL;
CREATE INDEX idx_calendar_entries_range ON calendar_entries(start_date, last_date);

CREATE TABLE calendar_entry_participants (
  entry_id TEXT NOT NULL REFERENCES calendar_entries(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  position INTEGER NOT NULL,
  PRIMARY KEY (entry_id, member_id)
);
