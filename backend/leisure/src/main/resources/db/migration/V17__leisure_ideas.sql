-- LEIS phase 1: leisure ideas. Parents' ideas start APPROVED, children's ideas PENDING until a parent decides.
CREATE TABLE leisure_ideas (
  id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  emoji TEXT NOT NULL,
  note TEXT,
  link TEXT,
  setting TEXT CHECK (setting IN ('INDOOR','OUTDOOR','EITHER')),
  cost TEXT CHECK (cost IN ('FREE','LOW','HIGH')),
  duration TEXT CHECK (duration IN ('SHORT','HALF_DAY','FULL_DAY','WEEKEND')),
  status TEXT NOT NULL CHECK (status IN ('PENDING','APPROVED','REJECTED')),
  rejection_reason TEXT,
  author_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  decided_by TEXT REFERENCES members(id) ON DELETE SET NULL,
  decided_at INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX idx_leisure_ideas_status ON leisure_ideas(status, created_at);

-- One thumbs-up per member and idea; removed together with the idea.
CREATE TABLE leisure_idea_votes (
  idea_id TEXT NOT NULL REFERENCES leisure_ideas(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  voted_at INTEGER NOT NULL,
  PRIMARY KEY (idea_id, member_id)
);
