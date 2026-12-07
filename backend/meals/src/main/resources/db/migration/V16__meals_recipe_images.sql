-- Phase 10: recipe images (ADR-0020). One JPEG per recipe, stored in the database so that backups include it.
CREATE TABLE meal_recipe_images (
  recipe_id TEXT PRIMARY KEY REFERENCES meal_recipes(id) ON DELETE CASCADE,
  image_id TEXT NOT NULL,
  content BLOB NOT NULL,
  size_bytes INTEGER NOT NULL CHECK (size_bytes BETWEEN 1 AND 1048576),
  updated_at INTEGER NOT NULL
);
