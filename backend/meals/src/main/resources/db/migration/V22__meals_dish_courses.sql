-- MEAL phase 11: optional starter and dessert as part of a dish (ADR-0025). Cook, status and day stay on meal_dishes.
CREATE TABLE meal_dish_courses (
  dish_id TEXT NOT NULL REFERENCES meal_dishes(id) ON DELETE CASCADE,
  course TEXT NOT NULL CHECK (course IN ('STARTER','DESSERT')),
  name TEXT NOT NULL,
  recipe_id TEXT REFERENCES meal_recipes(id) ON DELETE SET NULL,
  servings INTEGER CHECK (servings IS NULL OR servings BETWEEN 1 AND 20),
  PRIMARY KEY (dish_id, course)
);

CREATE TABLE meal_dish_course_ingredients (
  dish_id TEXT NOT NULL,
  course TEXT NOT NULL,
  position INTEGER NOT NULL,
  name TEXT NOT NULL,
  quantity REAL,
  unit TEXT,
  PRIMARY KEY (dish_id, course, position),
  FOREIGN KEY (dish_id, course) REFERENCES meal_dish_courses(dish_id, course) ON DELETE CASCADE
);
