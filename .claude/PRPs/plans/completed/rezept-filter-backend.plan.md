# Plan: Rezepte ordnen & filtern – Backend/API (MEAL Phase 12a)

## Summary
Rezepte bekommen Mahlzeit (Pflicht, mehrere) und Hauptzutat (höchstens zwei). Die Rezeptliste liefert zusätzlich
Zutatennamen und den letzten Tag im Plan, damit die App filtern, suchen und sortieren kann. Alles ist additiv; die heutige
App läuft unverändert weiter und löscht keine Zuordnung.

## User Story
Als Familienmitglied möchte ich Rezepte nach Mahlzeit und Hauptzutat finden, damit ich beim Planen schnell etwas Passendes sehe.

## Problem → Solution
Rezepte kennen nur Name und Zutaten → feste Kategorien in eigenen Tabellen, Startwerte per Migration, eigener Endpunkt
zum Zuordnen.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 12a (Server-Anteil von REQ-MEAL-086, -088, -090, -091, -092)
- **Architektur**: `docs/02-architecture/adr/0026-recipe-categories.md`
- **Estimated Files**: ~22
- **Branch**: `feat/rezept-filter-backend`

Pfadkürzel:
- `MAIN` = `backend/meals/src/main/kotlin/de/familyplanner/meals`
- `TEST` = `backend/meals/src/test/kotlin/de/familyplanner/meals`
- `APP` = `backend/app/src/test/kotlin/de/familyplanner/app`

## UX Design
N/A — nur Backend. Die Oberfläche folgt in 12b und 12c.

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0026-recipe-categories.md` | Entscheidung, `null` = behalten |
| P0 | `MAIN/recipe/RecipeService.kt`, `Recipe.kt`, `RecipeRules.kt`, `RecipeRepository.kt` | werden erweitert |
| P0 | `MAIN/persistence/ExposedRecipeRepository.kt`, `RecipeTables.kt` | Schreibwege, `delete`, Tabellenobjekte |
| P0 | `MAIN/web/RecipeRoutes.kt`, `RecipeApiMappers.kt` | Mapping |
| P1 | `MAIN/persistence/DishCourseRows.kt`, `ExposedRecipeImageRepository.kt` (`recipeImageIds`) | gruppiertes Laden ohne N+1 |
| P1 | `MAIN/attendance/Attendance.kt:13` | `ZONE` = Europe/Berlin |
| P1 | `TEST/persistence/MealsMigrationV5Test.kt`, `TEST/persistence/ExposedRecipeRepositoryTest.kt` | Testaufbau |
| P1 | `APP/MealsRecipeApiTest.kt`, `APP/ApiTestSupport.kt` | API-Tests mit Vertragsprüfung |

**External research:** keine nötig, nur vorhandene interne Muster.

---

## Patterns to Mirror

### ERROR_HANDLING — `MAIN/recipe/RecipeRules.kt:16-19`
```kotlin
fun validatedServings(value: Int): Int {
    if (value !in 1..SERVINGS_MAX) throw AppException.Validation("Portionen müssen zwischen 1 und $SERVINGS_MAX liegen")
    return value
}
```

### LOGGING — `MAIN/recipe/RecipeService.kt:50` (nur IDs, nie Namen)
```kotlin
log.info("Recipe updated: {}", id.value)
```

### REPOSITORY (gruppiert laden) — `MAIN/persistence/ExposedRecipeImageRepository.kt:66-72`
```kotlin
internal fun recipeImageIds(recipeIds: List<String>): Map<String, RecipeImageId> {
    if (recipeIds.isEmpty()) return emptyMap()
    return MealRecipeImagesTable
        .select(MealRecipeImagesTable.recipeId, MealRecipeImagesTable.imageId)
        .where { MealRecipeImagesTable.recipeId inList recipeIds }
        .associate { it[MealRecipeImagesTable.recipeId] to RecipeImageId(it[MealRecipeImagesTable.imageId]) }
}
```

### ROUTE — `MAIN/web/RecipeRoutes.kt:44-49`
```kotlin
put("/api/v1/meals/recipes/{recipeId}") {
    call.requireParent()
    val id = call.recipeId()
    val recipe = recipes.update(id, call.receive<SaveRecipeRequest>().toInput())
    call.respond(RecipeResponse(success = true, data = recipe.toApi(notes.list(id))))
}
```

### TEST_STRUCTURE — `TEST/recipe/RecipeServiceTest.kt`
```kotlin
@Test
fun `REQ-MEAL-060 update keeps creator and allows same name`() =
    runTest {
        // Arrange
        val recipe = service.create(parent, input())

        // Act
        val updated = service.update(recipe.id, input(ingredients = lines("Nudeln")))

        // Assert
        assertEquals(parent, updated.createdBy)
    }
```

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | Schemas, Endpunkt, Version 0.17.0 |
| `backend/meals/src/main/resources/db/migration/V23__meals_recipe_categories.sql` | CREATE | Tabellen, Startwerte |
| `MAIN/recipe/RecipeCategories.kt` | CREATE | Enums, Typ, Validierung |
| `MAIN/recipe/Recipe.kt`, `RecipeService.kt`, `RecipeRepository.kt`, `RecipeRules.kt` | UPDATE | Kategorien, Suche, letzter Tag |
| `MAIN/persistence/RecipeTables.kt` | UPDATE | zwei Tabellen, eine Spalte |
| `MAIN/persistence/RecipeCategoryRows.kt` | CREATE | Lesen/Schreiben der Kategorien, Zutatennamen, letzter Tag |
| `MAIN/persistence/ExposedRecipeRepository.kt` | UPDATE | alle Lese- und Schreibwege |
| `MAIN/web/RecipeRoutes.kt`, `RecipeApiMappers.kt` | UPDATE | Mapping, neuer Endpunkt |
| `TEST/fakes/InMemoryRecipeRepository.kt` | UPDATE | neue Signaturen |
| `TEST/recipe/RecipeCategoriesTest.kt`, `TEST/persistence/MealsMigrationV23Test.kt`, `APP/MealsRecipeCategoriesApiTest.kt` | CREATE | Tests |
| `TEST/recipe/RecipeRulesTest.kt`, `RecipeServiceTest.kt`, `TEST/persistence/ExposedRecipeRepositoryTest.kt` | UPDATE | Tests |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, PRD | UPDATE | Doku |

## NOT Building
- App-Änderungen (12b, 12c)
- Ernährungsform (Phase 13)
- Filter oder Sortierung als Query-Parameter
- Vorschlag der Hauptzutat auf dem Server
- `lastPlannedOn` als gespeicherte Spalte

---

## Step-by-Step Tasks

Reihenfolge je Task: Test schreiben (RED), umsetzen (GREEN).

### Task 1: API-Vertrag
- **ACTION**: `api/openapi.yaml`; `info.version` 0.16.0 → **0.17.0**.
- **IMPLEMENT**: Vor dem Schema `Recipe` einfügen:
```yaml
    RecipeMealType:
      type: string
      description: STARTER = Vorspeise, MAIN = Hauptspeise, DESSERT = Nachspeise
      enum: [STARTER, MAIN, DESSERT]

    RecipeMainIngredient:
      type: string
      description: >-
        MEAT = Fleisch, FISH = Fisch, PASTA = Nudeln, RICE = Reis, POTATOES = Kartoffeln, VEGETABLES = Gemüse,
        LEGUMES = Hülsenfrüchte, DOUGH = Teig/Brot
      enum: [MEAT, FISH, PASTA, RICE, POTATOES, VEGETABLES, LEGUMES, DOUGH]

    SaveRecipeCategoriesRequest:
      type: object
      required: [mealTypes, mainIngredients]
      properties:
        mealTypes: { type: array, minItems: 1, maxItems: 3, items: { $ref: '#/components/schemas/RecipeMealType' } }
        mainIngredients: { type: array, maxItems: 2, items: { $ref: '#/components/schemas/RecipeMainIngredient' } }
```
  In `Recipe.properties` **und** `RecipeSummary.properties`, jeweils **nicht** in `required`:
```yaml
        mealTypes:
          type: array
          description: Additiv seit 0.17.0; mindestens eine, in Essensreihenfolge (ADR-0026)
          items: { $ref: '#/components/schemas/RecipeMealType' }
        mainIngredients:
          type: array
          maxItems: 2
          description: Additiv seit 0.17.0
          items: { $ref: '#/components/schemas/RecipeMainIngredient' }
```
  Zusätzlich nur in `RecipeSummary.properties`:
```yaml
        categorized: { type: boolean, description: 'Additiv seit 0.17.0; false, solange kein Elternteil die Zuordnung gespeichert hat' }
        ingredientNames:
          type: array
          maxItems: 30
          description: Additiv seit 0.17.0; Namen der Zutaten in Rezeptreihenfolge, für Suche und Vorschlag in der App
          items: { type: string, maxLength: 80 }
        lastPlannedOn:
          type: string
          format: date
          nullable: true
          description: Additiv seit 0.17.0; letzter Tag bis heute mit einem freigegebenen Gericht aus diesem Rezept, auch als Vor- oder Nachspeise
```
  In `SaveRecipeRequest.properties`:
```yaml
        mealTypes:
          type: array
          nullable: true
          minItems: 1
          maxItems: 3
          description: Additiv seit 0.17.0; fehlt/null = beim Ändern unverändert, beim Anlegen MAIN. Gesetzt = Zuordnung bestätigt.
          items: { $ref: '#/components/schemas/RecipeMealType' }
        mainIngredients:
          type: array
          nullable: true
          maxItems: 2
          description: Additiv seit 0.17.0; fehlt/null = beim Ändern unverändert, beim Anlegen keine; [] entfernt alle.
          items: { $ref: '#/components/schemas/RecipeMainIngredient' }
```
  Neuer Pfad vor `/api/v1/meals/recipes/{recipeId}/notes/mine`:
```yaml
  /api/v1/meals/recipes/{recipeId}/categories:
    put:
      operationId: saveRecipeCategories
      tags: [meals]
      summary: Mahlzeit und Hauptzutat festlegen (nur Eltern)
      description: Ändert nur die Zuordnung, nicht Zutaten oder Schritte (ADR-0026).
      parameters:
        - $ref: '#/components/parameters/RecipeId'
      requestBody:
        required: true
        content:
          application/json:
            schema: { $ref: '#/components/schemas/SaveRecipeCategoriesRequest' }
      responses:
        '204':
          description: Zuordnung gespeichert
        '400': { $ref: '#/components/responses/ValidationFailed' }
        '401': { $ref: '#/components/responses/Unauthorized' }
        '403': { $ref: '#/components/responses/Forbidden' }
        '404': { $ref: '#/components/responses/NotFound' }
        '429': { $ref: '#/components/responses/RateLimited' }
```
  `listRecipes.description` neu: „Ohne query alle Rezepte, sonst Name oder eine Zutat enthält query (ohne
  Groß-/Kleinschreibung); Namenstreffer zuerst, jeweils sortiert nach Name.“
- **GOTCHA**: Kein `uniqueItems`, der Generator könnte daraus ein `Set` machen. Doppelte Werte entfernt der Service.
- **GOTCHA**: Die generierten Request-Felder müssen `List<…>? = null` sein, kein Default `emptyList()`.
- **VALIDATE**: `cd backend && ./gradlew :api-contract:build`

### Task 2: Migration
- **ACTION**: `V23__meals_recipe_categories.sql`. V22 ist die letzte echte Migration; vorher prüfen, dass V23 frei ist.
- **IMPLEMENT** (gegen das Schema V1–V22 mit `sqlite3` probeweise ausgeführt):
```sql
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
```
- **GOTCHA**: Kein Semikolon in SQL-Kommentaren (die Migrationstests trennen an `;`).
- **VALIDATE**: `MealsMigrationV23Test` nach dem Muster von `MealsMigrationV5Test`: V1–V5 und V22 ausführen
  (`V1__auth.sql`, `V2__meals_attendance.sql`, `V3__meals_plan.sql`, `V4__meals_submissions.sql`, `V5__meals_recipes.sql`,
  `V22__meals_dish_courses.sql`), Daten einfügen, V23 ausführen. Fälle: nur Nachspeise → `DESSERT`; Haupt- und Nachspeise →
  `MAIN`; Vor- und Nachspeise, nie Hauptgericht → `STARTER` und `DESSERT`; nie geplant → `MAIN`; `categorized_at` überall `NULL`.

### Task 3: Domäne
- **ACTION**: `MAIN/recipe/RecipeCategories.kt` anlegen; `Recipe`, `RecipeSummary`, `RecipeRules` erweitern.
- **IMPLEMENT**:
```kotlin
package de.familyplanner.meals.recipe

import de.familyplanner.core.error.AppException

/** Declared in serving order; stored by name. */
enum class MealType { STARTER, MAIN, DESSERT }

enum class MainIngredient { MEAT, FISH, PASTA, RICE, POTATOES, VEGETABLES, LEGUMES, DOUGH }

const val MAIN_INGREDIENTS_MAX = 2

/** Fixed categories of a recipe (ADR-0026); [confirmed] is false until a parent has saved them once. */
data class RecipeCategories(
    val mealTypes: List<MealType> = listOf(MealType.MAIN),
    val mainIngredients: List<MainIngredient> = emptyList(),
    val confirmed: Boolean = false,
)

/** Without duplicates and in declaration order. */
fun validatedMealTypes(values: List<MealType>): List<MealType> {
    if (values.isEmpty()) throw AppException.Validation("Bitte mindestens eine Mahlzeit wählen")
    return values.distinct().sorted()
}

fun validatedMainIngredients(values: List<MainIngredient>): List<MainIngredient> {
    val distinct = values.distinct().sorted()
    if (distinct.size > MAIN_INGREDIENTS_MAX) throw AppException.Validation("Höchstens $MAIN_INGREDIENTS_MAX Hauptzutaten")
    return distinct
}
```
  `Recipe` bekommt als letzte Eigenschaft `val categories: RecipeCategories = RecipeCategories(),`. `RecipeSummary` bekommt
  `val categories: RecipeCategories = RecipeCategories(),`, `val ingredientNames: List<String> = emptyList(),` und
  `val lastPlannedOn: LocalDate? = null,`. Durch die Defaults kompilieren alle vorhandenen Aufrufe weiter.
  `matchingRecipes` in `RecipeRules.kt`:
```kotlin
/** Recipes whose name or an ingredient contains [query] (case-insensitive; null or blank = all); name matches first, then by name and id. */
fun matchingRecipes(
    all: List<RecipeSummary>,
    query: String?,
): List<RecipeSummary> {
    val needle = query?.trim().orEmpty()
    if (needle.length > RECIPE_QUERY_MAX) throw AppException.Validation("Suchbegriff darf höchstens $RECIPE_QUERY_MAX Zeichen lang sein")
    val key = nameKey(needle)
    val (byName, others) = all.sortedWith(compareBy({ nameKey(it.name) }, { it.id.value })).partition { nameKey(it.name).contains(key) }
    return byName + others.filter { recipe -> recipe.ingredientNames.any { nameKey(it).contains(key) } }
}
```
- **GOTCHA**: Bei leerem Suchbegriff ist jeder Name ein Treffer, die bisherige Reihenfolge bleibt also.
- **VALIDATE**: `RecipeCategoriesTest`, `RecipeRulesTest`.

### Task 4: Service
- **ACTION**: `RecipeInput` und `RecipeService` erweitern.
- **IMPLEMENT**: `RecipeInput` bekommt am Ende:
```kotlin
    /** Null keeps the stored value (older apps do not know the field), see ADR-0026. */
    val mealTypes: List<MealType>? = null,
    val mainIngredients: List<MainIngredient>? = null,
```
  `list` übergibt den heutigen Tag, `validated` bekommt die vorhandenen Kategorien:
```kotlin
suspend fun list(query: String?): List<RecipeSummary> =
    matchingRecipes(recipes.findAllSummaries(LocalDate.ofInstant(clock.instant(), ZONE)), query)

/** Parents only (checked by the route); touches neither ingredients nor steps. */
suspend fun saveCategories(
    id: RecipeId,
    mealTypes: List<MealType>,
    mainIngredients: List<MainIngredient>,
) {
    val categories = RecipeCategories(validatedMealTypes(mealTypes), validatedMainIngredients(mainIngredients), confirmed = true)
    if (!recipes.saveCategories(id, categories, clock.instant())) throw AppException.NotFound(RECIPE_NOT_FOUND)
    log.info("Recipe categories saved: {}", id.value)
}
```
```kotlin
/** Only a caller that knows meal types confirms the categories. */
private fun RecipeInput.categoriesOver(stored: RecipeCategories) =
    RecipeCategories(
        mealTypes = mealTypes?.let(::validatedMealTypes) ?: stored.mealTypes,
        mainIngredients = mainIngredients?.let(::validatedMainIngredients) ?: stored.mainIngredients,
        confirmed = mealTypes != null || stored.confirmed,
    )
```
  `create` ruft `validated(RecipeId(newId()), createdBy, input, RecipeCategories())`, `update` ruft
  `validated(id, existing.createdBy, input, existing.categories)`; `validated` setzt
  `categories = input.categoriesOver(stored)`.
- **IMPORTS**: `de.familyplanner.meals.attendance.ZONE`, `java.time.LocalDate`
- **GOTCHA**: `ZONE` benutzen, nicht die Zone der `Clock`: `FIXED_NOW` und die Produktions-Clock sind UTC.
- **GOTCHA**: Prüfreihenfolge beim Endpunkt: 403 → 400 → 404.
- **VALIDATE**: `RecipeServiceTest`, Fälle siehe Testing Strategy.

### Task 5: Persistenz
- **ACTION**: `RecipeRepository`:
```kotlin
/** [today] bounds [RecipeSummary.lastPlannedOn]: later days are only planned, not eaten yet. */
suspend fun findAllSummaries(today: LocalDate): List<RecipeSummary>

/** Atomically replaces the categories; false if the recipe is unknown. */
suspend fun saveCategories(
    id: RecipeId,
    categories: RecipeCategories,
    at: Instant,
): Boolean
```
- **ACTION**: `RecipeTables.kt`: `MealRecipesTable` bekommt `val categorizedAt = long("categorized_at").nullable()`, dazu:
```kotlin
object MealRecipeMealTypesTable : Table("meal_recipe_meal_types") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val mealType = varchar("meal_type", CATEGORY_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, mealType)
}

object MealRecipeMainIngredientsTable : Table("meal_recipe_main_ingredients") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val mainIngredient = varchar("main_ingredient", CATEGORY_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, mainIngredient)
}

private const val CATEGORY_LENGTH = 10
```
- **IMPLEMENT**: Neue Datei `MAIN/persistence/RecipeCategoryRows.kt` (hält das Repository unter dem Detekt-Limit von 14 Funktionen):
```kotlin
internal fun mealTypesOf(recipeIds: List<String>): Map<String, List<MealType>> =
    MealRecipeMealTypesTable
        .selectAll()
        .where { MealRecipeMealTypesTable.recipeId inList recipeIds }
        .groupBy({ it[MealRecipeMealTypesTable.recipeId] }) { MealType.valueOf(it[MealRecipeMealTypesTable.mealType]) }
        .mapValues { (_, values) -> values.sorted() }

internal fun mainIngredientsOf(recipeIds: List<String>): Map<String, List<MainIngredient>> =
    MealRecipeMainIngredientsTable
        .selectAll()
        .where { MealRecipeMainIngredientsTable.recipeId inList recipeIds }
        .groupBy({ it[MealRecipeMainIngredientsTable.recipeId] }) {
            MainIngredient.valueOf(it[MealRecipeMainIngredientsTable.mainIngredient])
        }.mapValues { (_, values) -> values.sorted() }

internal fun JdbcTransaction.insertCategories(
    recipeId: RecipeId,
    categories: RecipeCategories,
) {
    MealRecipeMealTypesTable.batchInsert(categories.mealTypes) {
        this[MealRecipeMealTypesTable.recipeId] = recipeId.value
        this[MealRecipeMealTypesTable.mealType] = it.name
    }
    MealRecipeMainIngredientsTable.batchInsert(categories.mainIngredients) {
        this[MealRecipeMainIngredientsTable.recipeId] = recipeId.value
        this[MealRecipeMainIngredientsTable.mainIngredient] = it.name
    }
}

internal fun JdbcTransaction.deleteCategories(recipeId: RecipeId) {
    MealRecipeMealTypesTable.deleteWhere { MealRecipeMealTypesTable.recipeId eq recipeId.value }
    MealRecipeMainIngredientsTable.deleteWhere { MealRecipeMainIngredientsTable.recipeId eq recipeId.value }
}

/** Ingredient names of all recipes in recipe order. */
internal fun ingredientNamesByRecipe(): Map<String, List<String>> =
    MealRecipeIngredientsTable
        .select(MealRecipeIngredientsTable.recipeId, MealRecipeIngredientsTable.name)
        .orderBy(MealRecipeIngredientsTable.position)
        .groupBy({ it[MealRecipeIngredientsTable.recipeId] }) { it[MealRecipeIngredientsTable.name] }

/** Last day up to [today] with an approved dish from the recipe, as main dish or course. ISO dates compare as text. */
internal fun lastPlannedDays(today: LocalDate): Map<String, LocalDate> {
    val served = (MealDishesTable.status eq DishStatus.APPROVED.name) and (MealDishesTable.mealDate lessEq today.toString())
    val mainDishes =
        MealDishesTable
            .select(MealDishesTable.recipeId, MealDishesTable.mealDate)
            .where { served and MealDishesTable.recipeId.isNotNull() }
            .map { it[MealDishesTable.recipeId] to it[MealDishesTable.mealDate] }
    val courses =
        MealDishCoursesTable
            .join(MealDishesTable, JoinType.INNER, MealDishCoursesTable.dishId, MealDishesTable.id)
            .select(MealDishCoursesTable.recipeId, MealDishesTable.mealDate)
            .where { served and MealDishCoursesTable.recipeId.isNotNull() }
            .map { it[MealDishCoursesTable.recipeId] to it[MealDishesTable.mealDate] }
    return (mainDishes + courses)
        .mapNotNull { (id, day) -> id?.let { it to day } }
        .groupBy({ it.first }) { it.second }
        .mapValues { (_, days) -> LocalDate.parse(days.max()) }
}
```
- **ACTION** in `ExposedRecipeRepository`:
  - `findAllSummaries(today)`: IDs sammeln, dann je **einmal** `recipeImageIds`, `mealTypesOf`, `mainIngredientsOf`,
    `ingredientNamesByRecipe`, `lastPlannedDays`; daraus die Summaries bauen.
  - `recipe(row)`: `categories` aus `mealTypesOf(listOf(id))`, `mainIngredientsOf(listOf(id))` und `row[categorizedAt] != null`.
  - `createIfNameFree`: `it[categorizedAt] = at.toEpochMilli().takeIf { recipe.categories.confirmed }`, danach
    `insertCategories(recipe.id, recipe.categories)`.
  - `updateIfNameFree`: `if (recipe.categories.confirmed) it[categorizedAt] = at.toEpochMilli()`, danach
    `deleteCategories(recipe.id)` und `insertCategories(…)`.
  - `delete`: `deleteCategories(id)` neben `deleteContent(id)`.
  - `saveCategories`: in **einer** `dbQuery`: `categorizedAt` per `update` setzen; 0 Zeilen → `false`; sonst löschen und neu einfügen.
- **ACTION** `InMemoryRecipeRepository`: `findAllSummaries(today)` füllt `categories` und `ingredientNames`, `lastPlannedOn`
  bleibt `null` (der Fake kennt keinen Plan); `saveCategories` ersetzt mit `copy(categories = …)`.
- **IMPORTS**: `org.jetbrains.exposed.v1.core.{JoinType, and, eq, inList, isNotNull, lessEq}`, `…v1.jdbc.{select, selectAll, batchInsert, deleteWhere}`.
- **GOTCHA**: Fehlt wider Erwarten eine Mahlzeit in der Tabelle, `.orEmpty().ifEmpty { listOf(MealType.MAIN) }` liefern.
- **VALIDATE**: `cd backend && ./gradlew :meals:test --tests '*ExposedRecipeRepositoryTest' --tests '*MealsMigrationV23Test'`

### Task 6: Web
- **ACTION**: `RecipeApiMappers.kt` und `RecipeRoutes.kt`.
- **IMPLEMENT**:
```kotlin
private fun List<MealType>.toApiMealTypes() = map { ApiRecipeMealType.valueOf(it.name) }

private fun List<MainIngredient>.toApiMainIngredients() = map { ApiRecipeMainIngredient.valueOf(it.name) }
```
  `Recipe.toApi` ergänzt `mealTypes` und `mainIngredients`; `RecipeSummary.toApi` zusätzlich `categorized = categories.confirmed`,
  `ingredientNames = ingredientNames`, `lastPlannedOn = lastPlannedOn?.toString()`.
```kotlin
put("/api/v1/meals/recipes/{recipeId}/categories") {
    call.requireParent()
    val id = call.recipeId()
    val request = call.receive<SaveRecipeCategoriesRequest>()
    recipes.saveCategories(id, request.mealTypes.toMealTypes(), request.mainIngredients.toMainIngredients())
    call.respond(HttpStatusCode.NoContent)
}
```
  `SaveRecipeRequest.toInput()` ergänzt `mealTypes = mealTypes?.toMealTypes()` und
  `mainIngredients = mainIngredients?.toMainIngredients()` (Rückrichtung ebenfalls über `valueOf(it.name)`).
- **VALIDATE**: `cd backend && ./gradlew :app:test --tests 'de.familyplanner.app.MealsRecipe*'`

### Task 7: Dokumentation
- `docs/03-design/meals.md`: REQ-MEAL-086, -088, -090, -091, -092 bei „Abgedeckte Anforderungen“; Abschnitt „Rezepte ordnen & filtern
  (Phase 12a)“ nach „Vor- und Nachspeise“ mit Werten, Regeln (`null` = behalten, Bestätigung, `lastPlannedOn`, Suche), Tabellen V23
  und Testklassen. In „Rezepte & strukturierte Zutaten (Phase 5a)“ die Zeile „Suche“ anpassen.
- `docs/04-verification/traceability.md`: Zeilen REQ-MEAL-086 bis -092 nach REQ-MEAL-085, Status „umgesetzt (Server 12a)“;
  -087 und -089 „offen (App)“.
- PRD Phase 12: 12a als umgesetzt mit Link auf den Bericht vermerken.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-086 new recipe without categories is an unconfirmed main dish` | beide `null` | `[MAIN]`, `[]`, `confirmed = false` | ✓ |
| `REQ-MEAL-086 soup can be starter and main dish` | `[MAIN, STARTER]` | `[STARTER, MAIN]`, bestätigt | |
| `REQ-MEAL-086 update without categories keeps them` | `null` nach Zuordnung | unverändert, weiter bestätigt | ✓ |
| `REQ-MEAL-086 update without meal types does not confirm` | nur `mainIngredients` | `confirmed = false` | ✓ |
| `REQ-MEAL-086 empty list clears main ingredients` | `[]` | leer | ✓ |
| `REQ-MEAL-086 empty meal types are rejected` | `[]` | `Validation` | ✓ |
| `REQ-MEAL-086 three main ingredients are rejected, duplicates are not` | 3 verschiedene / 3× PASTA | `Validation` / `[PASTA]` | ✓ |
| `REQ-MEAL-092 saving categories keeps ingredients and steps` | `saveCategories` | Inhalt gleich, bestätigt | |
| `REQ-MEAL-092 unknown recipe is not found` | unbekannte ID | `NotFound` | ✓ |
| `REQ-MEAL-091 search finds ingredient, name matches first` | „lauch“; „Carbonara“ mit Lauch, „Lauchsuppe“ | Lauchsuppe, Carbonara | |
| `REQ-MEAL-090 last day counts approved dishes and courses up to today` | echte SQLite | spätester Tag je Rezept | |
| `REQ-MEAL-090 future, submitted and rejected dishes do not count` | echte SQLite | `null` | ✓ |
| `REQ-MEAL-090 dish of today counts` | Tag = heute | heute | ✓ |
| `REQ-MEAL-090 today is the day in Berlin` | Clock `2026-10-14T22:30:00Z` | übergeben wird 2026-10-15 | ✓ |
| `REQ-MEAL-086 deleting a recipe removes its categories` | echte SQLite | beide Tabellen leer | ✓ |

Für den Berlin-Test merkt sich `InMemoryRecipeRepository` den zuletzt übergebenen Tag (`var requestedToday: LocalDate?`).

API (`MealsRecipeCategoriesApiTest`, über `call(...)` mit Vertragsprüfung): Anlegen mit Kategorien, Kind liest sie in Liste und Rezept;
PUT **ohne** Felder und mit `null` behält sie; Anlegen ohne Felder → `categorized: false`; `PUT …/categories` als Elternteil 204, als Kind
403, unbekannt 404; leere `mealTypes`, drei `mainIngredients` und unbekannter Wert → 400 (jeweils `invalidRequestExpected = true`);
Suche nach Zutat; `lastPlannedOn` nach einem Gericht am 2026-10-14 (`FIXED_NOW` ist der 14.10.2026) und `null` bei einem am 2026-10-20.

### Edge Cases Checklist
- [ ] Leere Rezeptliste (`inList` mit leerer Liste)
- [ ] Fehlendes Feld, `null`, leere Liste
- [ ] Rezept zugleich Haupt- und Nachspeise am selben Tag
- [ ] Fehlende Rechte

---

## Validation Commands

```bash
cd backend && ./gradlew ktlintCheck detekt
```
EXPECT: keine Befunde (`./gradlew ktlintFormat` behebt Formatierung)

```bash
cd backend && ./gradlew :meals:test
```
EXPECT: alle grün

```bash
cd backend && ./gradlew check koverVerify
```
EXPECT: keine Regressionen, Coverage ≥ 80 %

```bash
cd android && ./gradlew :feature:meals:testDebugUnitTest
```
EXPECT: Der neue Vertrag bricht die unveränderte App nicht. Ohne `sdk.dir` in `local.properties`
`ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

### Manual Validation
- [ ] Testinstanz (ADR-0015): Die heutige App ändert ein Rezept, das per API zugeordnet wurde → die Zuordnung bleibt.

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Alte App verliert beim Ändern keine Zuordnung und bestätigt keine (API-Test)
- [ ] Die Rezeptliste braucht eine feste Zahl Abfragen, unabhängig von der Rezeptzahl

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Generierter Request-Typ hat Default `emptyList()` | Low | Zuordnung geht bei alter App verloren | GOTCHA in Task 1, API-Test „PUT ohne Feld“ |
| Vertragsprüfung lehnt Tests mit ungültigen Requests ab | Medium | Testfehler | `invalidRequestExpected = true` |
| Migration V23 inzwischen vergeben | Low | Flyway-Fehler | vor Task 2 prüfen |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/rezept-filter-backend.plan.md`
- 12b beginnt erst, wenn 12a gemergt ist.
