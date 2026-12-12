-- LEIS phase 2: planned activities of an idea; the calendar gets a copy via schedule.entry.* events (ADR-0022).
CREATE TABLE leisure_activities (
  id TEXT PRIMARY KEY,
  idea_id TEXT NOT NULL REFERENCES leisure_ideas(id) ON DELETE CASCADE,
  start_date TEXT NOT NULL,
  start_time TEXT,
  end_date TEXT,
  end_time TEXT,
  last_date TEXT NOT NULL,
  status TEXT NOT NULL CHECK (status IN ('PLANNED','CANCELLED')),
  created_by TEXT REFERENCES members(id) ON DELETE SET NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  cancelled_at INTEGER
);
CREATE INDEX idx_leisure_activities_idea ON leisure_activities(idea_id, status, last_date);
CREATE INDEX idx_leisure_activities_last_date ON leisure_activities(last_date);

CREATE TABLE leisure_activity_participants (
  activity_id TEXT NOT NULL REFERENCES leisure_activities(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  position INTEGER NOT NULL,
  PRIMARY KEY (activity_id, member_id)
);
