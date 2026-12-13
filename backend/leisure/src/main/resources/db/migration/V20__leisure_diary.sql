-- LEIS phase 3a: diary entries of completed activities (REQ-LEIS-020–023). Title, symbol and dates are copied, so an
-- entry survives the deletion of its idea or activity; photos follow in phase 3c (ADR-0023).
CREATE TABLE leisure_diary_entries (
  id TEXT PRIMARY KEY,
  activity_id TEXT UNIQUE REFERENCES leisure_activities(id) ON DELETE SET NULL,
  idea_id TEXT REFERENCES leisure_ideas(id) ON DELETE SET NULL,
  title TEXT NOT NULL,
  emoji TEXT NOT NULL,
  start_date TEXT NOT NULL,
  start_time TEXT,
  end_date TEXT,
  end_time TEXT,
  completed_by TEXT REFERENCES members(id) ON DELETE SET NULL,
  completed_at INTEGER NOT NULL
);
CREATE INDEX idx_leisure_diary_entries_start ON leisure_diary_entries(start_date);

CREATE TABLE leisure_diary_participants (
  entry_id TEXT NOT NULL REFERENCES leisure_diary_entries(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  position INTEGER NOT NULL,
  PRIMARY KEY (entry_id, member_id)
);

CREATE TABLE leisure_diary_ratings (
  entry_id TEXT NOT NULL REFERENCES leisure_diary_entries(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  mood TEXT NOT NULL CHECK (mood IN ('LOVED','LIKED','OKAY','DISLIKED')),
  comment TEXT,
  rated_at INTEGER NOT NULL,
  PRIMARY KEY (entry_id, member_id)
);
