-- Phase 8: recipe notes (ADR-0019). One note per member and recipe; deleting the recipe deletes its notes.
CREATE TABLE meal_recipe_notes (
  recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  text TEXT NOT NULL,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (recipe_id, member_id)
);
