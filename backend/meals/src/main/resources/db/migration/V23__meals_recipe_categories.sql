-- MEAL phase 12: fixed categories per recipe (ADR-0026). Meal type is mandatory, main ingredient optional (at most two, checked in Kotlin).
CREATE TABLE meal_recipe_meal_types (
  recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
  meal_type TEXT NOT NULL CHECK (meal_type IN ('STARTER','MAIN','DESSERT')),
  PRIMARY KEY (recipe_id, meal_type)
);

CREATE TABLE meal_recipe_main_ingredients (
  recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
  main_ingredient TEXT NOT NULL
    CHECK (main_ingredient IN ('MEAT','FISH','PASTA','RICE','POTATOES','VEGETABLES','LEGUMES','DOUGH')),
  PRIMARY KEY (recipe_id, main_ingredient)
);

-- When a parent last saved the categories, NULL = never confirmed (only the start value below).
ALTER TABLE meal_recipes ADD COLUMN categorized_at INTEGER;

-- Start values: recipes planned only as starter or dessert keep that meal type, all others are main dishes.
INSERT INTO meal_recipe_meal_types (recipe_id, meal_type)
SELECT DISTINCT c.recipe_id, c.course
FROM meal_dish_courses c
WHERE c.recipe_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM meal_dishes d WHERE d.recipe_id = c.recipe_id);

INSERT INTO meal_recipe_meal_types (recipe_id, meal_type)
SELECT r.id, 'MAIN'
FROM meal_recipes r
WHERE NOT EXISTS (SELECT 1 FROM meal_recipe_meal_types t WHERE t.recipe_id = r.id);

-- The recipe list looks up the last day of every recipe.
CREATE INDEX idx_meal_dishes_recipe ON meal_dishes(recipe_id);
CREATE INDEX idx_meal_dish_courses_recipe ON meal_dish_courses(recipe_id);
