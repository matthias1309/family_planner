-- MEAL phase 13: diets per recipe (ADR-0027). No row = not checked, never "contains".
CREATE TABLE meal_recipe_diets (
  recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
  diet TEXT NOT NULL CHECK (diet IN ('VEGETARIAN','VEGAN','LACTOSE_FREE','GLUTEN_FREE')),
  PRIMARY KEY (recipe_id, diet)
);

-- When a parent last saved the diets, NULL = never confirmed. Separate from categorized_at: every existing recipe is open again for the diets only.
ALTER TABLE meal_recipes ADD COLUMN diets_confirmed_at INTEGER;
