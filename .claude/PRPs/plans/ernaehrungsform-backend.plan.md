# Plan: Ernährungsform am Rezept – Backend/API (MEAL Phase 13a)

## Summary
Rezepte bekommen eine freiwillige Ernährungsform (vegetarisch, vegan, laktosefrei, glutenfrei) mit eigener Bestätigung.
Alles ist additiv: App 0.19.0 läuft unverändert weiter und löscht nichts, außer sie macht ein vegetarisches Rezept zu
einem Fleisch- oder Fischgericht.

## User Story
Als Elternteil möchte ich festhalten, ob ein Rezept vegetarisch, vegan, laktosefrei oder glutenfrei ist, damit wir bei
Besuch schnell etwas Passendes finden.

## Problem → Solution
Rezepte kennen nur Mahlzeit und Hauptzutat → drittes, eigenes Feld `diets` mit Tabelle, Regeln und Bestätigung.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 13a (Server-Anteil von REQ-MEAL-093, -094, -095)
- **Architektur**: `docs/02-architecture/adr/0027-recipe-diets.md`
- **Estimated Files**: ~20
- **Branch**: `feat/ernaehrungsform-backend`

Pfadkürzel:
- `MAIN` = `backend/meals/src/main/kotlin/de/familyplanner/meals`
- `TEST` = `backend/meals/src/test/kotlin/de/familyplanner/meals`
- `APP` = `backend/app/src/test/kotlin/de/familyplanner/app`

## UX Design
N/A — nur Backend. Die Oberfläche folgt in 13b.

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0027-recipe-diets.md` | Regeln und Begründung |
| P0 | `MAIN/recipe/RecipeCategories.kt`, `RecipeService.kt`, `RecipeRepository.kt` | werden erweitert |
| P0 | `MAIN/persistence/RecipeCategoryRows.kt`, `ExposedRecipeRepository.kt`, `RecipeTables.kt` | Lese- und Schreibwege |
| P0 | `MAIN/web/RecipeApiMappers.kt`, `RecipeRoutes.kt` | Mapping |
| P1 | `APP/MealsRecipeCategoriesApiTest.kt` | Vorlage für die API-Tests |
| P1 | `TEST/persistence/MealsMigrationV23Test.kt`, `ExposedRecipeRepositoryTest.kt`, `TEST/fakes/InMemoryRecipeRepository.kt` | Testaufbau |

**External research:** keine nötig, nur vorhandene interne Muster.

---

## Patterns to Mirror

### ERROR_HANDLING — `MAIN/recipe/RecipeCategories.kt`
```kotlin
/** Without duplicates and in declaration order. */
fun validatedMainIngredients(values: List<MainIngredient>): List<MainIngredient> {
    val distinct = values.distinct().sorted()
    if (distinct.size > MAIN_INGREDIENTS_MAX) throw AppException.Validation("Höchstens $MAIN_INGREDIENTS_MAX Hauptzutaten")
    return distinct
}
```

### LOGGING — `MAIN/recipe/RecipeService.kt` (nur IDs, nie Namen)
```kotlin
log.info("Recipe categories saved: {}", id.value)
```

### REPOSITORY (gruppiert laden) — `MAIN/persistence/RecipeCategoryRows.kt`
```kotlin
private fun mealTypesOf(recipeIds: List<String>): Map<String, List<MealType>> =
    MealRecipeMealTypesTable
        .selectAll()
        .where { MealRecipeMealTypesTable.recipeId inList recipeIds }
        .groupBy({ it[MealRecipeMealTypesTable.recipeId] }) { MealType.valueOf(it[MealRecipeMealTypesTable.mealType]) }
        .mapValues { (_, values) -> values.sorted() }
```

### ROUTE — `MAIN/web/RecipeRoutes.kt`
```kotlin
put("/api/v1/meals/recipes/{recipeId}/categories") {
    call.requireParent()
    val id = call.recipeId()
    val request = call.receive<SaveRecipeCategoriesRequest>()
    recipes.saveCategories(id, request.mealTypes.toMealTypes(), request.mainIngredients.toMainIngredients())
    call.respond(HttpStatusCode.NoContent)
}
```

### TEST_STRUCTURE — `TEST/recipe/RecipeServiceTest.kt`
```kotlin
@Test
fun `REQ-MEAL-086 update without categories keeps them`() =
    runTest {
        // Arrange
        val input = categorizedInput(listOf(MealType.DESSERT), listOf(MainIngredient.DOUGH))
        val recipe = service.create(parent, input)

        // Act
        service.update(recipe.id, input())

        // Assert
        assertEquals(recipe.categories, service.get(recipe.id).categories)
    }
```

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | Schema, Felder, Version 0.18.0 |
| `backend/meals/src/main/resources/db/migration/V24__meals_recipe_diets.sql` | CREATE | Tabelle, Bestätigung |
| `MAIN/recipe/RecipeCategories.kt` | UPDATE | Enum, Regeln, Zusammenführen |
| `MAIN/recipe/RecipeService.kt`, `RecipeRepository.kt` | UPDATE | neues Feld, neue Signatur |
| `MAIN/persistence/RecipeTables.kt`, `RecipeCategoryRows.kt`, `ExposedRecipeRepository.kt` | UPDATE | Persistenz |
| `MAIN/web/RecipeRoutes.kt`, `RecipeApiMappers.kt` | UPDATE | Mapping |
| `TEST/fakes/InMemoryRecipeRepository.kt` | UPDATE | neue Signatur |
| `TEST/persistence/MealsMigrationV24Test.kt`, `APP/MealsRecipeDietsApiTest.kt` | CREATE | Tests |
| `TEST/recipe/RecipeCategoriesTest.kt`, `RecipeServiceTest.kt`, `TEST/persistence/ExposedRecipeRepositoryTest.kt` | UPDATE | Tests |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, PRD | UPDATE | Doku |

## NOT Building
- App-Änderungen (13b)
- Filter als Query-Parameter (die App filtert selbst, ADR-0026)
- Ernährungsform aus Zutaten ableiten, auch nicht „vegetarisch“
- Zustand „enthält Laktose/Gluten“
- Low Carb, „wenig Zucker“

---

## Step-by-Step Tasks

Reihenfolge je Task: Test schreiben (RED), umsetzen (GREEN).

### Task 1: API-Vertrag
- **ACTION**: `api/openapi.yaml`; `info.version` 0.17.0 → **0.18.0**.
- **IMPLEMENT**: Nach `RecipeMainIngredient` einfügen:
```yaml
    RecipeDiet:
      type: string
      description: >-
        VEGETARIAN = vegetarisch, VEGAN = vegan, LACTOSE_FREE = laktosefrei, GLUTEN_FREE = glutenfrei. Ein fehlender Wert
        heißt „nicht geprüft“, nie „enthält“ (ADR-0027).
      enum: [VEGETARIAN, VEGAN, LACTOSE_FREE, GLUTEN_FREE]
```
  In `Recipe.properties` **und** `RecipeSummary.properties`, jeweils **nicht** in `required`:
```yaml
        diets:
          type: array
          maxItems: 4
          description: Additiv seit 0.18.0; VEGAN kommt immer mit VEGETARIAN und LACTOSE_FREE
          items: { $ref: '#/components/schemas/RecipeDiet' }
```
  Zusätzlich nur in `RecipeSummary.properties`, nach `categorized`:
```yaml
        dietsConfirmed: { type: boolean, description: 'Additiv seit 0.18.0; false, solange kein Elternteil die Ernährungsform gespeichert hat' }
```
  In `SaveRecipeRequest.properties` **und** `SaveRecipeCategoriesRequest.properties`, **nicht** in `required`:
```yaml
        diets:
          type: array
          nullable: true
          maxItems: 4
          description: >-
            Additiv seit 0.18.0; fehlt/null = unverändert, [] entfernt alle. Gesetzt = Ernährungsform bestätigt. VEGETARIAN und
            VEGAN mit Hauptzutat MEAT oder FISH sind 400.
          items: { $ref: '#/components/schemas/RecipeDiet' }
```
  `saveRecipeCategories.summary`: „Mahlzeit, Hauptzutat und Ernährungsform festlegen (nur Eltern)“.
- **GOTCHA**: Kein `uniqueItems`; doppelte Werte entfernt der Service.
- **GOTCHA**: Die generierten Request-Felder müssen `List<RecipeDiet>? = null` sein, kein Default `emptyList()`.
- **VALIDATE**: `cd backend && ./gradlew :api-contract:build`

### Task 2: Migration
- **ACTION**: `V24__meals_recipe_diets.sql`. V23 ist die letzte Migration aller Module; vorher prüfen, dass V24 frei ist.
- **IMPLEMENT** (gegen das Schema V1–V23 mit `sqlite3` probeweise ausgeführt):
```sql
-- MEAL phase 13: diets per recipe (ADR-0027). No row = not checked, never "contains".
CREATE TABLE meal_recipe_diets (
  recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
  diet TEXT NOT NULL CHECK (diet IN ('VEGETARIAN','VEGAN','LACTOSE_FREE','GLUTEN_FREE')),
  PRIMARY KEY (recipe_id, diet)
);

-- When a parent last saved the diets, NULL = never confirmed. Separate from categorized_at: every existing recipe is open again for the diets only.
ALTER TABLE meal_recipes ADD COLUMN diets_confirmed_at INTEGER;
```
- **GOTCHA**: Kein Semikolon in SQL-Kommentaren (die Migrationstests trennen an `;`).
- **VALIDATE**: `MealsMigrationV24Test` nach dem Muster von `MealsMigrationV23Test` (dieselben Migrationen, dazu V23, dann
  V24): ein Rezept mit gesetztem `categorized_at` behält es, `diets_confirmed_at` ist `NULL`, `meal_recipe_diets` ist leer.

### Task 3: Domäne
- **ACTION**: `MAIN/recipe/RecipeCategories.kt` erweitern.
- **IMPLEMENT**:
```kotlin
/** Declared in display order; stored by name. A missing value means "not checked", never "contains" (ADR-0027). */
enum class Diet { VEGETARIAN, VEGAN, LACTOSE_FREE, GLUTEN_FREE }

private val IMPLIED_BY_VEGAN = listOf(Diet.VEGETARIAN, Diet.LACTOSE_FREE)
private val MEAT_OR_FISH = setOf(MainIngredient.MEAT, MainIngredient.FISH)

/** What a caller sends; null keeps the stored value (older apps do not know the field). */
data class CategoryChange(
    val mealTypes: List<MealType>?,
    val mainIngredients: List<MainIngredient>?,
    val diets: List<Diet>?,
)

/** Without duplicates, in declaration order, with everything vegan implies. */
fun completedDiets(values: List<Diet>): List<Diet> {
    val implied = if (Diet.VEGAN in values) IMPLIED_BY_VEGAN else emptyList()
    return (values + implied).distinct().sorted()
}

/** Only sent groups are confirmed. Meat or fish from a caller that does not know diets discards them (ADR-0027). */
fun RecipeCategories.changedBy(change: CategoryChange): RecipeCategories {
    val newMealTypes = change.mealTypes?.let(::validatedMealTypes) ?: mealTypes
    val newIngredients = change.mainIngredients?.let(::validatedMainIngredients) ?: mainIngredients
    val sentDiets = change.diets?.let(::completedDiets)
    val newDiets = sentDiets ?: diets
    // Vegan always comes with vegetarian.
    val conflict = Diet.VEGETARIAN in newDiets && newIngredients.any { it in MEAT_OR_FISH }
    if (conflict && sentDiets != null) {
        throw AppException.Validation("„Vegetarisch“ und „vegan“ passen nicht zu Fleisch oder Fisch")
    }
    return RecipeCategories(
        mealTypes = newMealTypes,
        mainIngredients = newIngredients,
        confirmed = change.mealTypes != null || confirmed,
        diets = if (conflict) emptyList() else newDiets,
        dietsConfirmed = sentDiets != null || (dietsConfirmed && !conflict),
    )
}
```
  `RecipeCategories` bekommt **am Ende** `val diets: List<Diet> = emptyList(),` und `val dietsConfirmed: Boolean = false,`.
  Durch die Defaults kompilieren vorhandene Aufrufe weiter.
- **VALIDATE**: `RecipeCategoriesTest`.

### Task 4: Service und Repository-Schnittstelle
- **ACTION**: `RecipeInput` bekommt am Ende `val diets: List<Diet>? = null,`. `categoriesOver` entfällt; `validated` nutzt
  `stored.changedBy(CategoryChange(input.mealTypes, input.mainIngredients, input.diets))`.
- **IMPLEMENT** `RecipeRepository`:
```kotlin
/** Atomically applies [change] to the stored categories; false if the recipe is unknown. */
suspend fun saveCategories(
    id: RecipeId,
    at: Instant,
    change: (RecipeCategories) -> RecipeCategories,
): Boolean
```
  `RecipeService`:
```kotlin
/** Parents only (checked by the route); touches neither ingredients nor steps. Null [diets] keeps the stored ones. */
suspend fun saveCategories(
    id: RecipeId,
    mealTypes: List<MealType>,
    mainIngredients: List<MainIngredient>,
    diets: List<Diet>? = null,
) {
    val change = CategoryChange(mealTypes, mainIngredients, diets)
    // Everything that can be invalid is in the request itself: 400 comes before 404.
    RecipeCategories().changedBy(change)
    if (!recipes.saveCategories(id, clock.instant()) { it.changedBy(change) }) throw AppException.NotFound(RECIPE_NOT_FOUND)
    log.info("Recipe categories saved: {}", id.value)
}
```
- **GOTCHA**: Nicht im Service lesen und danach schreiben. Das Zusammenführen gehört in die Transaktion (ADR-0027, Punkt 6).
- **GOTCHA**: `update` liest die Kategorien weiter vor der Transaktion. Das ist der bekannte LOW-Befund aus dem 12a-Bericht
  und bleibt hier unverändert.
- **ACTION** `InMemoryRecipeRepository.saveCategories`: `recipes[id] = existing.copy(categories = change(existing.categories))`.
- **VALIDATE**: `RecipeServiceTest`.

### Task 5: Persistenz
- **ACTION** `RecipeTables.kt`: `MealRecipesTable` bekommt `val dietsConfirmedAt = long("diets_confirmed_at").nullable()`, dazu:
```kotlin
object MealRecipeDietsTable : Table("meal_recipe_diets") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    val diet = varchar("diet", DIET_LENGTH)

    override val primaryKey = PrimaryKey(recipeId, diet)
}

private const val DIET_LENGTH = 12
```
- **GOTCHA**: Nicht `CATEGORY_LENGTH` (10) nehmen. Exposed prüft die Länge beim Einfügen, `LACTOSE_FREE` hat 12 Zeichen.
- **ACTION** `RecipeCategoryRows.kt`: `recipeCategoriesOf` liest beide Bestätigungen selbst aus der Rezeptzeile:
```kotlin
/** Categories by recipe ID, in declaration order; [rows] are complete rows of [MealRecipesTable]. */
internal fun recipeCategoriesOf(rows: List<ResultRow>): Map<String, RecipeCategories> {
    val ids = rows.map { it[MealRecipesTable.id] }
    val mealTypes = mealTypesOf(ids)
    val mainIngredients = mainIngredientsOf(ids)
    val diets = dietsOf(ids)
    return rows.associate { row ->
        val id = row[MealRecipesTable.id]
        id to
            RecipeCategories(
                mealTypes = mealTypes[id].orEmpty().ifEmpty { listOf(MealType.MAIN) },
                mainIngredients = mainIngredients[id].orEmpty(),
                confirmed = row[MealRecipesTable.categorizedAt] != null,
                diets = diets[id].orEmpty(),
                dietsConfirmed = row[MealRecipesTable.dietsConfirmedAt] != null,
            )
    }
}
```
  `dietsOf` wie `mealTypesOf`; `insertCategories` und `deleteCategories` um `MealRecipeDietsTable` ergänzen.
- **ACTION** `ExposedRecipeRepository`:
  - `findAllSummaries`: `recipeCategoriesOf(rows)`; `recipe(row)`: `recipeCategoriesOf(listOf(row)).getValue(id)`;
    die private Funktion `confirmed()` entfällt.
  - `createIfNameFree`: `it[dietsConfirmedAt] = at.toEpochMilli().takeIf { recipe.categories.dietsConfirmed }`.
  - `updateIfNameFree`: dieselbe Zeile, **ohne** `if`: Nach einem Konflikt muss die Bestätigung wieder `NULL` werden.
  - `saveCategories`:
```kotlin
override suspend fun saveCategories(
    id: RecipeId,
    at: Instant,
    change: (RecipeCategories) -> RecipeCategories,
): Boolean =
    dbQuery(db) {
        val row = MealRecipesTable.selectAll().where { MealRecipesTable.id eq id.value }.firstOrNull() ?: return@dbQuery false
        val categories = change(recipeCategoriesOf(listOf(row)).getValue(id.value))
        MealRecipesTable.update({ MealRecipesTable.id eq id.value }) {
            it[categorizedAt] = at.toEpochMilli().takeIf { categories.confirmed }
            it[dietsConfirmedAt] = at.toEpochMilli().takeIf { categories.dietsConfirmed }
        }
        deleteCategories(id)
        insertCategories(id, categories)
        true
    }
```
- **ACTION** `ExposedRecipeRepositoryTest`: vorhandene Aufrufe auf `saveCategories(RecipeId("r1"), now) { categories }`
  umstellen; der Löschtest zählt auch `MealRecipeDietsTable`.
- **IMPORTS**: `org.jetbrains.exposed.v1.core.ResultRow` in `RecipeCategoryRows.kt`.
- **VALIDATE**: `cd backend && ./gradlew :meals:test --tests '*ExposedRecipeRepositoryTest' --tests '*MealsMigrationV24Test'`

### Task 6: Web
- **ACTION**: `RecipeApiMappers.kt` und `RecipeRoutes.kt`.
- **IMPLEMENT**:
```kotlin
private fun List<Diet>.toApiDiets() = map { ApiRecipeDiet.valueOf(it.name) }

fun List<ApiRecipeDiet>.toDiets() = map { Diet.valueOf(it.name) }
```
  `Recipe.toApi`: `diets = categories.diets.toApiDiets()`. `RecipeSummary.toApi`: zusätzlich
  `dietsConfirmed = categories.dietsConfirmed`. `SaveRecipeRequest.toInput()`: `diets = diets?.toDiets()`. Route
  `/categories`: viertes Argument `request.diets?.toDiets()`.
- **IMPORTS**: `import de.familyplanner.api.model.RecipeDiet as ApiRecipeDiet`
- **GOTCHA**: Enum-Namen mit Unterstrich bleiben im generierten Code erhalten (`IdeaDuration.HALF_DAY` ist so ein Fall),
  `valueOf(it.name)` passt also.
- **VALIDATE**: `cd backend && ./gradlew :app:test --tests 'de.familyplanner.app.MealsRecipe*'`

### Task 7: Dokumentation
- `docs/03-design/meals.md`: REQ-MEAL-093 bis -095 bei „Abgedeckte Anforderungen“; Abschnitt „Ernährungsform (Phase 13a)“ nach
  „App-Seite (Phase 12c)“ mit Werten, Regeln, Tabelle V24, Zusammenführen in der Transaktion und Testklassen. Im Abschnitt
  „Phase 12a“ die Beschreibung von `PUT …/categories` um `diets` ergänzen.
- `docs/04-verification/traceability.md`: Zeilen REQ-MEAL-093 bis -095 nach REQ-MEAL-092, ADR-0027; -093 und -095 „umgesetzt
  (Server 13a)“, -094 „offen (App)“.
- PRD Phase 13: 13a als umgesetzt mit Link auf den Bericht vermerken; den Plan-Link auf `completed/` anpassen.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-093 vegan implies vegetarian and lactose free` | `[VEGAN]` | `[VEGETARIAN, VEGAN, LACTOSE_FREE]` | |
| `REQ-MEAL-093 duplicates are removed and sorted` | `[GLUTEN_FREE, VEGETARIAN, GLUTEN_FREE]` | `[VEGETARIAN, GLUTEN_FREE]` | ✓ |
| `REQ-MEAL-093 vegetarian or vegan with meat or fish is rejected` | je 2 × 2 Kombinationen | `Validation` | ✓ |
| `REQ-MEAL-093 meat can be lactose and gluten free` | `[MEAT]`, `[LACTOSE_FREE, GLUTEN_FREE]` | gespeichert, bestätigt | |
| `REQ-MEAL-093 sent diets are checked against the stored main ingredient` | Hauptzutat `null`, gespeichert `MEAT`, `[VEGETARIAN]` | `Validation` | ✓ |
| `REQ-MEAL-093 missing diets are kept and not confirmed` | `diets = null` | unverändert, `dietsConfirmed` unverändert | ✓ |
| `REQ-MEAL-093 empty diets clear and confirm` | `[]` | leer, bestätigt | ✓ |
| `REQ-MEAL-093 older app choosing meat discards diets and confirmation` | gespeichert vegan, `[MEAT]`, `diets = null` | leer, `dietsConfirmed = false`, `confirmed = true` | ✓ |
| `REQ-MEAL-093 older app choosing meat keeps gluten free without vegetarian` | gespeichert `[GLUTEN_FREE]`, `[MEAT]` | unverändert | ✓ |
| `REQ-MEAL-095 confirming categories alone leaves the diets open` | `mealTypes`, `mainIngredients` | `dietsConfirmed = false` | ✓ |
| `REQ-MEAL-093 diets roundtrip and are replaced` | echte SQLite, alle vier Werte | gleich gelesen, in Liste und Rezept | |
| `REQ-MEAL-093 discarded diets are open again in the database` | echte SQLite, `updateIfNameFree` | `dietsConfirmed = false` nach erneutem Lesen | ✓ |
| `REQ-MEAL-093 deleting a recipe removes its diets` | echte SQLite | Tabelle leer | ✓ |

API (`MealsRecipeDietsApiTest`, über `call(...)` mit Vertragsprüfung, Aufbau wie `MealsRecipeCategoriesApiTest`):
- Anlegen mit `["VEGAN"]`; das Kind liest in Liste und Rezept drei Werte und `dietsConfirmed: true`.
- `PUT` Rezept und `PUT …/categories` **ohne** `diets` und mit `diets: null` behalten Werte und Bestätigung.
- `PUT …/categories` ohne `diets` mit `["MEAT"]` an einem vegetarischen Rezept → 204, danach `diets: []`, `dietsConfirmed: false`,
  `categorized: true`.
- `PUT …/categories` mit `["MEAT"]` und `["VEGETARIAN"]` → 400, auch bei unbekannter ID (400 vor 404). Der Request ist
  schemagültig, also **ohne** `invalidRequestExpected`.
- Unbekannter Wert `"LOW_CARB"` → 400 mit `invalidRequestExpected = true`; Kind → 403.

### Edge Cases Checklist
- [ ] Leere Rezeptliste (`inList` mit leerer Liste)
- [ ] Fehlendes Feld, `null`, leere Liste
- [ ] Längster Wert `LACTOSE_FREE` in echter SQLite gespeichert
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
EXPECT: Der neue Vertrag bricht die unveränderte App nicht. Die Tests mit exaktem JSON bleiben grün, weil die App
`null`-Felder weglässt (`explicitNulls = false`). Ohne `sdk.dir` in `local.properties`
`ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

### Manual Validation
- [ ] Testinstanz (ADR-0015): App 0.19.0 ändert ein Rezept, dessen Ernährungsform per API gesetzt wurde → sie bleibt.

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Alte App verliert beim Ändern keine Ernährungsform, außer bei Fleisch oder Fisch, und bestätigt keine (API-Test)
- [ ] Die Rezeptliste braucht weiter eine feste Zahl Abfragen (eine mehr als heute)

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| `VARCHAR`-Länge zu kurz | Medium | 500 beim Speichern von „laktosefrei“ | eigene Konstante, Test mit echter SQLite |
| Bestätigung bleibt nach Konflikt stehen | Medium | Rezept taucht beim Zuordnen nicht auf | `takeIf` ohne `if`, Datenbanktest |
| Migration V24 inzwischen vergeben | Low | Flyway-Fehler | vor Task 2 prüfen |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/ernaehrungsform-backend.plan.md`
- 13b beginnt erst, wenn 13a gemergt ist.
