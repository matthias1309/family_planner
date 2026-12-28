# Plan: Vor- und Nachspeise – Backend/API (MEAL Phase 11a)

## Summary
Ein Gericht (`Dish`) bekommt optional eine Vorspeise und eine Nachspeise (`courses`) mit Name, Zutaten und Rezeptbezug.
Koch, Tag, Status, Frist und Kochbestätigung bleiben allein am Gericht. Alles ist additiv in `api/openapi.yaml`; die
heutige App läuft unverändert weiter und löscht beim Ändern keine Vor-/Nachspeise.

## User Story
Als Elternteil oder kochendes Kind möchte ich zu einem Gericht eine Vor- oder Nachspeise eintragen („Kartoffelsuppe,
danach Apfelringe“), damit der Plan das ganze Essen zeigt und alle Zutaten auf der Einkaufsliste stehen.

## Problem → Solution
Ein Tag kennt genau ein Gericht → das Gericht trägt bis zu zwei zusätzliche Gänge in eigenen Tabellen.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 11a (REQ-MEAL-081, -082, -084, -085, Server-Anteil von -083)
- **Architektur**: `docs/02-architecture/adr/0025-dish-courses.md`
- **Estimated Files**: ~20
- **Branch**: `feat/vor-nachspeise-backend`

Pfadkürzel:
- `MAIN` = `backend/meals/src/main/kotlin/de/familyplanner/meals`
- `TEST` = `backend/meals/src/test/kotlin/de/familyplanner/meals`
- `APP` = `backend/app/src/test/kotlin/de/familyplanner/app`

## UX Design
N/A — nur Backend. Die Oberfläche folgt in 11b.

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0025-dish-courses.md` | Entscheidung, `null` = behalten |
| P0 | `MAIN/plan/MealPlanService.kt` | Validierung, Kind-Regeln, `keepStructure` |
| P0 | `MAIN/persistence/ExposedMealPlanRepository.kt` | Atomare Schreibwege, `toDish` |
| P0 | `MAIN/web/PlanRoutes.kt`, `MAIN/web/PlanApiMappers.kt` | Request/Response-Mapping |
| P1 | `MAIN/shopping/ShoppingList.kt` | `mergedIngredients`, Herkunft |
| P1 | `MAIN/persistence/ExposedRecipeRepository.kt:87-94` | Rezept löschen setzt Bezüge explizit auf `null` |
| P1 | `TEST/fakes/PlanFixture.kt`, `TEST/plan/MealPlanServiceTest.kt` | Testaufbau |
| P1 | `APP/ApiTestSupport.kt`, `APP/MealsPlanApiTest.kt`, `APP/MealsRecipeApiTest.kt` | API-Tests mit Vertragsprüfung |

**External research:** keine nötig, nur vorhandene interne Muster.

---

## Patterns to Mirror

### ERROR_HANDLING — `MAIN/recipe/RecipeRules.kt`
```kotlin
fun validatedServings(value: Int): Int {
    if (value !in 1..SERVINGS_MAX) throw AppException.Validation("Portionen müssen zwischen 1 und $SERVINGS_MAX liegen")
    return value
}
```

### LOGGING — `MAIN/plan/MealPlanService.kt` (nur IDs und Status, nie Namen)
```kotlin
log.info("Dish updated: {} {}", draft.dish.id.value, draft.dish.status)
```

### SERVICE_INPUT — `MAIN/recipe/RecipeService.kt`
```kotlin
/** What a caller wants to store; validated and completed by [RecipeService]. */
data class RecipeInput(val name: String, val servings: Int, val ingredients: List<Ingredient>, …)
```

### REPOSITORY — `MAIN/persistence/ExposedMealPlanRepository.kt`
```kotlin
MealDishIngredientsTable.deleteWhere { MealDishIngredientsTable.dishId eq dish.id.value }
insertIngredients(dish)
```

### TEST_STRUCTURE — `TEST/plan/MealPlanServiceTest.kt`
```kotlin
@Test
fun `REQ-MEAL-032 dish without ingredients is allowed`() =
    runTest {
        // Act
        val dish = service.create(admin, date("2026-10-20"), parent(), "Reste", emptyList())

        // Assert
        assertEquals(emptyList(), dish.ingredients)
    }
```

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | Schemas, Version 0.16.0 |
| `backend/meals/src/main/resources/db/migration/V22__meals_dish_courses.sql` | CREATE | zwei Tabellen |
| `MAIN/plan/DishCourse.kt` | CREATE | Domänentyp + Validierung |
| `MAIN/plan/Plan.kt` | UPDATE | `Dish.courses` |
| `MAIN/plan/MealPlanService.kt` | UPDATE | öffentlicher `DishInput`, Gänge |
| `MAIN/persistence/PlanTables.kt` | UPDATE | Tabellenobjekte |
| `MAIN/persistence/DishCourseRows.kt` | CREATE | Lesen/Schreiben der Gänge |
| `MAIN/persistence/ExposedMealPlanRepository.kt` | UPDATE | Gänge in allen Wegen |
| `MAIN/persistence/ExposedRecipeRepository.kt` | UPDATE | Rezeptbezug der Gänge beim Löschen |
| `MAIN/shopping/ShoppingList.kt` | UPDATE | Zutaten + Herkunft |
| `MAIN/web/PlanRoutes.kt`, `MAIN/web/PlanApiMappers.kt` | UPDATE | Mapping |
| `TEST/fakes/PlanFixture.kt` | UPDATE | Test-Erweiterungen mit alter Signatur |
| `TEST/plan/DishCourseTest.kt`, `TEST/plan/DishCourseServiceTest.kt` | CREATE | Regeln |
| `TEST/persistence/ExposedMealPlanRepositoryTest.kt`, `ExposedRecipeRepositoryTest.kt` | UPDATE | echte SQLite |
| `TEST/shopping/ShoppingListTest.kt` | UPDATE | Einkaufsliste |
| `APP/MealsDishCoursesApiTest.kt` | CREATE | Integration/Vertrag |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, PRD | UPDATE | Doku |

## NOT Building
- App-Änderungen (11b)
- Eigener Koch, eigene Freigabe oder eigene Punkte je Gang
- Mehr als ein Gang je Typ, Beilagen, Getränke
- Umbau von `meal_dish_ingredients` oder `meal_dishes`

---

## Step-by-Step Tasks

Reihenfolge je Task: Test schreiben (RED), umsetzen (GREEN).

### Task 1: API-Vertrag
- **ACTION**: `api/openapi.yaml`; `info.version` 0.15.0 → **0.16.0**.
- **IMPLEMENT**: Nach dem Schema `SaveDishRequest` einfügen:
```yaml
    DishCourseType:
      type: string
      description: STARTER = Vorspeise, DESSERT = Nachspeise
      enum: [STARTER, DESSERT]

    DishCourse:
      type: object
      required: [type, name, ingredients]
      properties:
        type: { $ref: '#/components/schemas/DishCourseType' }
        name: { type: string, minLength: 1, maxLength: 60 }
        ingredients:
          type: array
          maxItems: 30
          items: { $ref: '#/components/schemas/Ingredient' }
        recipeId: { type: string, format: uuid, nullable: true }
        recipeImageId: { type: string, format: uuid, nullable: true, description: 'Bild des Rezepts, null ohne Bild' }
        servings: { type: integer, minimum: 1, maximum: 20, nullable: true }

    SaveDishCourse:
      type: object
      required: [type, name, ingredients]
      properties:
        type: { $ref: '#/components/schemas/DishCourseType' }
        name: { type: string, minLength: 1, maxLength: 60 }
        ingredients:
          type: array
          maxItems: 30
          items: { $ref: '#/components/schemas/Ingredient' }
        recipeId: { type: string, format: uuid, nullable: true }
        servings: { type: integer, nullable: true }
```
  In `Dish.properties` (nach `servings`), **nicht** in `required`:
```yaml
        courses:
          type: array
          maxItems: 2
          description: Additiv seit 0.16.0; Vor- und Nachspeise, je Typ höchstens eine, Vorspeise zuerst (ADR-0025)
          items: { $ref: '#/components/schemas/DishCourse' }
```
  In `SaveDishRequest.properties`:
```yaml
        courses:
          type: array
          nullable: true
          maxItems: 2
          description: Additiv seit 0.16.0; fehlt/null = beim Ändern unverändert, beim Anlegen keine; eine Liste (auch []) ersetzt alle.
          items: { $ref: '#/components/schemas/SaveDishCourse' }
```
- **GOTCHA**: `courses` im Request darf generiert **keinen** Default `emptyList()` bekommen, sonst löscht eine alte App die
  Gänge. Generierten Typ prüfen: `List<SaveDishCourse>? = null`.
- **VALIDATE**: `cd backend && ./gradlew :api-contract:build`

### Task 2: Migration
- **ACTION**: `V22__meals_dish_courses.sql` anlegen. V21 ist die letzte echte Migration (`V100__extra.sql` liegt nur in
  `backend/core/src/test/resources`). Vorher prüfen, dass V22 noch frei ist.
- **IMPLEMENT**:
```sql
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
```
- **GOTCHA**: Kein Semikolon in SQL-Kommentaren (die Migrationstests trennen an `;`).
- **VALIDATE**: Repository-Tests aus Task 5 (Flyway läuft dort über `DatabaseFactory`).

### Task 3: Domäne
- **ACTION**: `MAIN/plan/DishCourse.kt` anlegen, `Dish` erweitern.
- **IMPLEMENT**:
```kotlin
package de.familyplanner.meals.plan

import de.familyplanner.core.error.AppException

/** Declared in serving order; stored by name. */
enum class CourseType { STARTER, DESSERT }

/** Starter or dessert of a dish (ADR-0025); cook, day and status belong to the dish. */
data class DishCourse(
    val type: CourseType,
    val name: String,
    val ingredients: List<Ingredient> = emptyList(),
    val recipe: RecipeRef? = null,
)

/** At most one course per type, returned in serving order. */
fun requireDistinctCourses(courses: List<DishCourse>): List<DishCourse> {
    if (courses.distinctBy { it.type }.size != courses.size) {
        throw AppException.Validation("Höchstens eine Vorspeise und eine Nachspeise")
    }
    return courses.sortedBy { it.type }
}
```
  In `Plan.kt` als letzte Eigenschaft von `Dish`: `val courses: List<DishCourse> = emptyList(),`
- **MIRROR**: ERROR_HANDLING
- **VALIDATE**: `DishCourseTest`: doppelte Nachspeise → `Validation`; [DESSERT, STARTER] → [STARTER, DESSERT]; leer → leer.

### Task 4: Service
- **ACTION**: `MealPlanService` auf ein Eingabeobjekt umstellen und Gänge validieren.
- **IMPLEMENT**: Das private `DishInput` ersetzen durch:
```kotlin
/** What a caller wants to store; validated and completed by [MealPlanService]. */
data class DishInput(
    val date: LocalDate,
    val cookId: MemberId,
    val name: String,
    val ingredients: List<Ingredient>,
    val recipe: RecipeRef? = null,
    /** Null keeps the stored courses (older apps do not know them), a list replaces them (ADR-0025). */
    val courses: List<DishCourse>? = null,
)
```
  Signaturen: `create(actor: Actor, input: DishInput): Dish`, `update(actor: Actor, id: DishId, input: DishInput): Dish`.
  `update`:
```kotlin
val existing = plan.findById(id) ?: throw AppException.NotFound(DISH_NOT_FOUND)
requireMayWriteFor(actor, existing.cookId)
requireMayWriteFor(actor, input.cookId)
val draft = draft(actor, existing, id, input.completedFrom(existing))
```
  Private Top-Level-Funktion:
```kotlin
/** Fills in what an older app cannot send: unchanged display lines keep their structure, missing courses stay. */
private fun DishInput.completedFrom(existing: Dish): DishInput {
    val withCourses = copy(courses = courses ?: existing.courses)
    val keepStructure = recipe == null && isUnchangedDisplayLines(existing.ingredients, ingredients)
    return if (keepStructure) withCourses.copy(ingredients = existing.ingredients, recipe = existing.recipe) else withCourses
}
```
  `draft(actor, existing, id, input)` prüft erst alle Eingaben, dann die Rezepte:
```kotlin
val name = validatedName(input.name, "Name", DISH_NAME_MAX)
val ingredients = validatedIngredients(input.ingredients)
val checkedCourses = validatedCourses(input.courses.orEmpty())
val recipe = validatedRecipeRef(input.recipe)
val courses = checkedCourses.map { it.copy(recipe = validatedRecipeRef(it.recipe)) }
```
```kotlin
/** Types, names and ingredients only; recipes are looked up afterwards, so bad input fails with 400 before 404. */
private fun validatedCourses(courses: List<DishCourse>): List<DishCourse> =
    requireDistinctCourses(courses).map {
        it.copy(name = validatedName(it.name, "Name", DISH_NAME_MAX), ingredients = validatedIngredients(it.ingredients))
    }
```
  und übergibt `courses = courses` an `Dish(...)`. `childDraft` arbeitet mit `dish.copy(...)`, die Gänge bleiben also erhalten;
  die Prüfung „mindestens eine Zutat“ gilt weiter nur für `dish.ingredients`.
- **TESTAUFRUFE**: Rund 50 Aufrufe nutzen die alte Parameterliste (`MealPlanServiceTest` 46, dazu `CookingConfirmationServiceTest`,
  `CookingWeekServiceTest`, `DishReviewServiceTest`, `ShoppingListServiceTest`). Nicht umschreiben, sondern in
  `TEST/fakes/PlanFixture.kt` Erweiterungen mit alter Signatur ergänzen und dort importieren, wo der Compiler es verlangt:
```kotlin
suspend fun MealPlanService.create(
    actor: Actor,
    date: LocalDate,
    cookId: MemberId,
    name: String,
    ingredients: List<Ingredient>,
    recipe: RecipeRef? = null,
): Dish = create(actor, DishInput(date, cookId, name, ingredients, recipe))

suspend fun MealPlanService.update(
    actor: Actor,
    id: DishId,
    date: LocalDate,
    cookId: MemberId,
    name: String,
    ingredients: List<Ingredient>,
    recipe: RecipeRef? = null,
): Dish = update(actor, id, DishInput(date, cookId, name, ingredients, recipe))
```
- **GOTCHA**: Detekt erlaubt höchstens 7 Parameter je Funktion und 14 Funktionen je Klasse.
- **GOTCHA**: Reihenfolge der Prüfungen bleibt 403 → 400 → 404 → Kind-Regeln → 409. Ein unbekanntes Rezept eines Gangs ist 404.
  Deshalb steht `validatedCourses` in `draft` vor jedem Rezept-Zugriff.
- **VALIDATE**: `DishCourseServiceTest` mit `PlanFixture`, Fälle siehe Testing Strategy.

### Task 5: Persistenz
- **ACTION**: Tabellenobjekte in `PlanTables.kt` (die Längenkonstanten sind dort `private`):
```kotlin
object MealDishCoursesTable : Table("meal_dish_courses") {
    val dishId = varchar("dish_id", ID_LENGTH)
    val course = varchar("course", COURSE_LENGTH)
    val name = varchar("name", NAME_LENGTH)
    val recipeId = varchar("recipe_id", ID_LENGTH).nullable()
    val servings = integer("servings").nullable()

    override val primaryKey = PrimaryKey(dishId, course)
}

object MealDishCourseIngredientsTable : Table("meal_dish_course_ingredients") {
    val dishId = varchar("dish_id", ID_LENGTH)
    val course = varchar("course", COURSE_LENGTH)
    val position = integer("position")
    val name = varchar("name", INGREDIENT_LENGTH)
    val quantity = double("quantity").nullable()
    val unit = varchar("unit", UNIT_LENGTH).nullable()

    override val primaryKey = PrimaryKey(dishId, course, position)
}

private const val COURSE_LENGTH = 7
```
- **IMPLEMENT**: Neue Datei `MAIN/persistence/DishCourseRows.kt` (hält das Repository unter dem Detekt-Limit):
```kotlin
/** Courses by dish ID, in serving order, each with its recipe's current image. */
internal fun coursesOf(dishIds: List<String>): Map<String, List<DishCourse>> {
    if (dishIds.isEmpty()) return emptyMap()
    val rows = MealDishCoursesTable.selectAll().where { MealDishCoursesTable.dishId inList dishIds }.toList()
    if (rows.isEmpty()) return emptyMap()
    val images = recipeImageIds(rows.mapNotNull { it[MealDishCoursesTable.recipeId] })
    val ingredients = courseIngredientsOf(dishIds)
    return rows
        .groupBy({ it[MealDishCoursesTable.dishId] }) { row ->
            val key = row[MealDishCoursesTable.dishId] to row[MealDishCoursesTable.course]
            row.toCourse(ingredients[key].orEmpty(), images)
        }.mapValues { (_, courses) -> courses.sortedBy { it.type } }
}

internal fun JdbcTransaction.insertCourses(dish: Dish) {
    dish.courses.forEach { course ->
        MealDishCoursesTable.insert {
            it[dishId] = dish.id.value
            it[MealDishCoursesTable.course] = course.type.name
            it[name] = course.name
            it[recipeId] = course.recipe?.recipeId?.value
            it[servings] = course.recipe?.servings
        }
        MealDishCourseIngredientsTable.batchInsert(course.ingredients.withIndex()) { (index, ingredient) ->
            this[MealDishCourseIngredientsTable.dishId] = dish.id.value
            this[MealDishCourseIngredientsTable.course] = course.type.name
            this[MealDishCourseIngredientsTable.position] = index
            this[MealDishCourseIngredientsTable.name] = ingredient.name
            this[MealDishCourseIngredientsTable.quantity] = ingredient.quantity
            this[MealDishCourseIngredientsTable.unit] = ingredient.unit
        }
    }
}

internal fun JdbcTransaction.deleteCourses(dishIds: List<String>) {
    MealDishCourseIngredientsTable.deleteWhere { MealDishCourseIngredientsTable.dishId inList dishIds }
    MealDishCoursesTable.deleteWhere { MealDishCoursesTable.dishId inList dishIds }
}
```
  `courseIngredientsOf(dishIds): Map<Pair<String, String>, List<Ingredient>>` sortiert nach `position` und gruppiert nach
  (dishId, course). `toCourse` baut den `RecipeRef` nur, wenn `recipeId` **und** `servings` gesetzt sind (wie `toRecipeRef`).
- **ACTION** in `ExposedMealPlanRepository`:
  - `toDish(...)` bekommt `courses: List<DishCourse>`; `findBetween` und `findById` übergeben `coursesOf(ids)[id].orEmpty()`.
  - `createIfDayFree`: nach `insertIngredients(dish)` → `insertCourses(dish)`.
  - `updateIfDayFree`: nach dem Neuschreiben der Zutaten → `deleteCourses(listOf(dish.id.value))`, `insertCourses(dish)`.
  - `delete` und `cancel`: `deleteCourses(...)` vor dem Löschen in `MealDishesTable`.
- **ACTION** in `ExposedRecipeRepository.delete` neben der vorhandenen Zeile für `MealDishesTable`:
```kotlin
MealDishCoursesTable.update({ MealDishCoursesTable.recipeId eq id.value }) { it[recipeId] = null }
```
- **IMPORTS**: wie `ExposedMealPlanRepository.kt` (`org.jetbrains.exposed.v1.core.*`, `…v1.jdbc.*`).
- **GOTCHA**: `InMemoryMealPlanRepository` speichert ganze `Dish`-Objekte, dort ist nichts zu tun.
- **VALIDATE**: `cd backend && ./gradlew :meals:test --tests '*ExposedMealPlanRepositoryTest' --tests '*ExposedRecipeRepositoryTest'`

### Task 6: Einkaufsliste
- **ACTION**: `ShoppingList.kt`; Zutaten der Gänge einrechnen, Herkunft je Gang.
- **IMPLEMENT**:
```kotlin
/** One contribution to the list: the main dish ([course] null) or one of its courses. */
private data class Part(
    val course: CourseType?,
    val ingredients: List<Ingredient>,
    val source: EntrySource,
)

private fun Dish.parts(): List<Part> =
    listOf(Part(null, ingredients, EntrySource(id, name, date))) +
        courses.map { Part(it.type, it.ingredients, EntrySource(id, it.name, date)) }
```
  `Accumulator.sources` wird `LinkedHashMap<Pair<DishId, CourseType?>, EntrySource>`; `mergedIngredients` iteriert über
  `dishes.flatMap { it.parts() }` und ruft `acc.sources.putIfAbsent(part.source.dishId to part.course, part.source)`.
- **GOTCHA**: `entryKey` nicht ändern, sonst verlieren gespeicherte Häkchen ihre Zuordnung. `dishName` ist im Vertrag auf 60
  Zeichen begrenzt, also keine zusammengesetzten Namen.
- **VALIDATE**: `ShoppingListTest`, Fälle siehe Testing Strategy.

### Task 7: Web
- **ACTION**: `PlanRoutes.kt` und `PlanApiMappers.kt`.
- **IMPLEMENT**: In `PlanRoutes.kt`:
```kotlin
private fun SaveDishRequest.toInput() =
    DishInput(
        date = parseDate(date, "date"),
        cookId = MemberId(parseUuid(cookId, "cookId")),
        name = name,
        ingredients = ingredientList(),
        recipe = recipeRefOf(recipeId, servings),
        courses = courses?.map { it.toDomain() },
    )

private fun SaveDishCourse.toDomain() =
    DishCourse(CourseType.valueOf(type.name), name, ingredients.map { it.toDomain() }, recipeRefOf(recipeId, servings))
```
  Aus `SaveDishRequest.recipeRef()` wird `recipeRefOf(id: String?, servings: Int?): RecipeRef?` mit gleichem Verhalten. Die Routen
  rufen `plan.create(actor, request.toInput())` und `plan.update(actor, id, request.toInput())`.
  In `PlanApiMappers.kt` ergänzt `Dish.toApi` `courses = courses.map { it.toApi() }`, dazu:
```kotlin
fun DishCourse.toApi() =
    ApiDishCourse(
        type = ApiDishCourseType.valueOf(type.name),
        name = name,
        ingredients = ingredients.map { it.toApi() },
        recipeId = recipe?.recipeId?.value,
        recipeImageId = recipe?.imageId?.value,
        servings = recipe?.servings,
    )
```
- **GOTCHA**: Die generierten Enum-Konstanten heißen wie die Werte (siehe `ApiDishStatus.valueOf(status.name)`).
- **VALIDATE**: `cd backend && ./gradlew :app:test --tests 'de.familyplanner.app.Meals*'`

### Task 8: Dokumentation
- `docs/03-design/meals.md`: REQ-MEAL-081–085 bei „Abgedeckte Anforderungen“; Abschnitt „Vor- und Nachspeise (Phase 11a)“ mit
  Begriffen, Regeln (`null` = behalten, höchstens eine je Typ, Kind-Zutatenpflicht nur Hauptgericht, Herkunft je Gang), Tabellen V22
  und Testklassen.
- `docs/04-verification/traceability.md`: Zeilen REQ-MEAL-081–085 nach dem Muster von REQ-MEAL-080, Status „umgesetzt (Server 11a)“.
- PRD Phase 11: 11a als umgesetzt mit Link auf den Bericht vermerken.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-081 parent saves dish with starter and dessert` | beide Gänge | gespeichert, Vorspeise zuerst | |
| `REQ-MEAL-081 two desserts are rejected` | 2× DESSERT | `Validation` | ✓ |
| `REQ-MEAL-081 blank course name is rejected` | `" "` | `Validation` | ✓ |
| `REQ-MEAL-081 update without courses keeps them` | `courses = null` | Gänge unverändert | ✓ |
| `REQ-MEAL-081 update with empty list removes them` | `courses = []` | keine Gänge, Hauptgericht gleich | ✓ |
| `REQ-MEAL-081 child may add dessert without ingredients` | Kind, Nachspeise ohne Zutaten | `SUBMITTED` | ✓ |
| `REQ-MEAL-081 child dish still needs an ingredient of its own` | nur Nachspeise hat Zutaten | `Validation` | ✓ |
| `REQ-MEAL-082 child change of dessert resubmits approved dish` | freigegeben → Kind ändert | `SUBMITTED` | |
| `REQ-MEAL-084 unknown course recipe is not found` | unbekannte `recipeId` | `NotFound` | ✓ |
| `REQ-MEAL-084 deleting the recipe keeps course name and ingredients` | Rezept löschen | Bezug `null`, Rest bleibt | ✓ |
| `REQ-MEAL-081 delete and cancel remove courses` | echte SQLite | beide Tabellen leer | ✓ |
| `REQ-MEAL-081 courses roundtrip with recipe image` | echte SQLite | gleiche Werte in `findBetween` und `findById` | |
| `REQ-MEAL-085 dessert ingredients are merged with other dishes` | Äpfel zweimal | Summe, zwei Quellen | |
| `REQ-MEAL-085 source names the course` | Nachspeise | `dishName` = Name der Nachspeise | |
| `REQ-MEAL-085 same ingredient in dish and dessert has two sources` | Zucker in beiden | ein Eintrag, zwei Quellen, gleiche `dishId` | ✓ |
| `REQ-MEAL-085 submitted dish keeps its dessert off the list` | `SUBMITTED` | nicht enthalten | ✓ |

API (`MealsDishCoursesApiTest`, über `call(...)` mit Vertragsprüfung): Anlegen und Lesen über den Wochenplan; PUT **ohne** Feld
`courses` behält die Gänge; PUT mit `"courses":[]` entfernt sie; Kind ergänzt Nachspeise am eigenen Gericht (201, `SUBMITTED`);
Kind an fremdem Gericht 403; doppelter Typ 400; `recipeId` ohne `servings` 400; Einkaufsliste enthält die Nachspeise nach Freigabe.

### Edge Cases Checklist
- [ ] Leere Liste, fehlendes Feld, `null`
- [ ] 60/61 Zeichen Name, 30/31 Zutaten
- [ ] Unbekannter Typ → 400 (Deserialisierung)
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
- [ ] Testinstanz (ADR-0015): Die heutige App ändert ein Gericht, das per API eine Nachspeise hat → die Nachspeise bleibt.

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Alte App verliert beim Ändern keine Gänge (API-Test)
- [ ] Wochenstatus, Absage, Kochbestätigung und Kochpunkte unverändert (bestehende Tests ohne inhaltliche Anpassung grün)

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Generierter Request-Typ hat `courses = emptyList()` als Default | Low | Datenverlust bei alter App | GOTCHA in Task 1, API-Test „PUT ohne Feld“ |
| Testaufrufe mit alter Signatur | High | Kompilierfehler | Test-Erweiterungen in `PlanFixture.kt` |
| Migration V22 inzwischen vergeben | Low | Flyway-Fehler | vor Task 2 prüfen |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/vor-nachspeise-backend.plan.md`
- 11b beginnt erst, wenn 11a gemergt ist.
