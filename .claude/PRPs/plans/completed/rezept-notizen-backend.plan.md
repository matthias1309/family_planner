# Plan: Rezept-Notizen — Backend/API (Phase 8a)

## Summary
Jedes Rezept bekommt einen gemeinsamen Notizbereich: je Familienmitglied höchstens ein Beitrag (1–500 Zeichen), den nur
der Autor schreibt, überschreibt oder löscht; Eltern dürfen fremde Beiträge löschen. Phase 8a liefert den API-Vertrag
(zuerst `api/openapi.yaml`), die Flyway-Migration `V15`, Domäne/Service/Repository im Modul `meals` und die
serverseitige Rechteprüfung nach ADR-0019 (Autor nur aus dem Geräte-Token). Die App folgt in Phase 8b.

## User Story
Als Familienmitglied (auch als Kind) möchte ich zu einem Rezept meinen eigenen Hinweis speichern, den alle sehen und
den niemand sonst umschreiben kann, damit Erfahrungen wie „weniger Salz nehmen“ beim nächsten Kochen da sind.

## Problem → Solution
Rezepte haben nur Name, Zutaten, Schritte, Quelle; Hinweise gehen per WhatsApp verloren →
`GET /recipes/{id}` liefert zusätzlich `notes`; neue Routen `PUT|DELETE /recipes/{id}/notes/mine` und
`DELETE /recipes/{id}/notes/{memberId}` (Moderation, nur Eltern für fremde Beiträge).

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 8 Rezept-Notizen — Teil 8a Backend/API (REQ-MEAL-064–069)
- **Architektur**: `docs/02-architecture/adr/0019-recipe-notes-ownership.md` (verbindlich), ADR-0004 (API-first), ADR-0012
- **Estimated Files**: ~16 (6 neu, ~10 geändert)

---

## UX Design
N/A — interne Änderung (Backend/API). Oberfläche in Phase 8b (`.claude/PRPs/plans/rezept-notizen-app.plan.md`).

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| `GET /api/v1/meals/recipes/{recipeId}` | Rezept | Rezept + `notes[]` (zuletzt geändert zuerst) | additiv, alle Mitglieder |
| `POST`/`PUT /api/v1/meals/recipes[/{id}]` | Rezept | Rezept + `notes[]` (POST: `[]`, PUT: aktuelle Notizen) | gleiches Schema `Recipe` |
| `PUT …/recipes/{id}/notes/mine` | – | eigenen Beitrag anlegen/ersetzen → `200 RecipeNotesResponse` | alle Mitglieder |
| `DELETE …/recipes/{id}/notes/mine` | – | eigenen Beitrag löschen (idempotent) → `200 RecipeNotesResponse` | alle Mitglieder |
| `DELETE …/recipes/{id}/notes/{memberId}` | – | Beitrag eines Mitglieds löschen → `200 RecipeNotesResponse` | eigener: alle; fremder: nur Eltern, sonst 403 |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/02-architecture/adr/0019-recipe-notes-ownership.md` | all | Verbindliche Entscheidungen (Routen, Upsert, Kaskade, Antwortform) |
| P0 | `docs/01-requirements/meals.prd.md` | REQ-MEAL-064–069, „Fachliche Regeln → Rezept-Notizen“ | Abnahmekriterien = Testfälle |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeRoutes.kt` | all | Routen-, Auth- und Antwortmuster |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeService.kt` | all | Service-Muster (Validierung, `AppException`, Logging) |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepository.kt` | all | `dbQuery`, atomare Prüfungen in einer Transaktion, `delete` |
| P0 | `api/openapi.yaml` | 480–575 (Rezept-Pfade), 1427–1451 (Parameter), 1994–2075 (`Recipe`, `RecipeResponse`), 2755–2762 (`updatedAt` date-time) | Vertragsmuster |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/RecipeTables.kt` | all | Exposed-Tabellenmuster, Längen-Konstanten |
| P1 | `backend/meals/src/main/resources/db/migration/V5__meals_recipes.sql` | all | Migrationsstil (Kommentare, FK, CASCADE) |
| P1 | `backend/core/src/main/kotlin/de/familyplanner/core/auth/RoleGuard.kt` | all | `principalOrThrow`, `requireParent`, `uuidParameter` |
| P1 | `backend/core/src/main/kotlin/de/familyplanner/core/error/AppException.kt`, `Validation.kt` | all | Fehlertypen, `validatedName`-Stil |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/plan/Plan.kt` | 47–52 | `Actor(id, role)`, `isParent` |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/web/PlanApiMappers.kt` | 14 | `DevicePrincipal.toActor()` |
| P1 | `backend/gamification/src/main/kotlin/de/familyplanner/gamification/persistence/ExposedGameSettingsRepository.kt` | 1–40 | Exposed-`upsert`-Beispiel |
| P1 | `backend/gamification/src/main/kotlin/de/familyplanner/gamification/web/AvatarApiMappers.kt` | 68 | `Instant` → `updatedAt.toString()` (date-time) |
| P2 | `backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeApiTest.kt` | 1–150 | Integrations-/Vertragstest-Muster |
| P2 | `backend/app/src/test/kotlin/de/familyplanner/app/ApiTestSupport.kt` | 30–110 | `call(...)` validiert gegen OpenAPI; `setupFamilyWithChild`, `addPairedChild` |
| P2 | `backend/meals/src/test/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepositoryTest.kt` | 1–60 | Repository-Test gegen echte SQLite |
| P2 | `backend/meals/src/test/kotlin/de/familyplanner/meals/recipe/RecipeServiceTest.kt`, `fakes/PlanFixture.kt`, `fakes/InMemoryRecipeRepository.kt` | all | Unit-Test-Muster mit Fakes |
| P2 | `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | 115–128 | Routen-Registrierung |
| P2 | `docs/03-design/meals.md` | 139–176 | Stil des Design-Abschnitts (Begriffe + Regeltabelle) |

## External Documentation
No external research needed — feature uses established internal patterns (Ktor, Exposed v1 `upsert`, Flyway, OpenAPI-Generator).

---

## Patterns to Mirror

### NAMING_CONVENTION
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/Recipe.kt:6-25
@JvmInline
value class RecipeId(
    val value: String,
)

data class RecipeSummary(
    val id: RecipeId,
    val name: String,
    val servings: Int,
)
```
Konstanten der Eingabegrenzen auf Top-Level in `*Rules.kt` (`const val STEP_MAX = 1000`), Fehlermeldungen auf Deutsch,
Log-Meldungen auf Englisch, Kommentare/KDoc auf Englisch.

### ERROR_HANDLING
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeService.kt:31,54-57
suspend fun get(id: RecipeId): Recipe = recipes.findById(id) ?: throw AppException.NotFound(RECIPE_NOT_FOUND)

suspend fun delete(id: RecipeId) {
    if (!recipes.delete(id)) throw AppException.NotFound(RECIPE_NOT_FOUND)
    log.info("Recipe deleted: {}", id.value)
}
```
```kotlin
// SOURCE: backend/core/src/main/kotlin/de/familyplanner/core/error/Validation.kt:7-17
fun validatedName(value: String, field: String, max: Int): String {
    val trimmed = value.trim()
    if (trimmed.isEmpty() || trimmed.length > max) {
        throw AppException.Validation("$field muss zwischen 1 und $max Zeichen lang sein")
    }
    return trimmed
}
```
`AppException` wird von StatusPages in den Envelope `{success:false, error}` mit passendem HTTP-Status übersetzt —
in Routen nichts selbst abfangen.

### LOGGING_PATTERN
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeService.kt:27,39
private val log = LoggerFactory.getLogger(RecipeService::class.java)
log.info("Recipe created: {}", recipe.id.value)
```
Nur IDs loggen, **nie den Notiztext** (Freitext von Kindern).

### REPOSITORY_PATTERN
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepository.kt:64-82
override suspend fun updateIfNameFree(recipe: Recipe, at: Instant): RecipeSaveOutcome =
    dbQuery(db) {
        val exists = MealRecipesTable.selectAll().where { MealRecipesTable.id eq recipe.id.value }.any()
        if (!exists) return@dbQuery RecipeSaveOutcome.NOT_FOUND
        ...
        RecipeSaveOutcome.SAVED
    }
```
Existenzprüfung und Schreiben in **einer** `dbQuery`-Transaktion (sonst FK-Fehler → 500, wenn das Rezept parallel
gelöscht wird).

### UPSERT (Exposed v1)
```kotlin
// SOURCE: backend/gamification/src/main/kotlin/de/familyplanner/gamification/persistence/ExposedGameSettingsRepository.kt (Import Z. 8, Aufruf Z. 23)
import org.jetbrains.exposed.v1.jdbc.upsert
GameSettingsTable.upsert { ... }
```

### ROUTE_PATTERN
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeRoutes.kt:24-37,51
fun Route.recipeRoutes(recipes: RecipeService) {
    authenticate(AUTH_DEVICE) {
        get("/api/v1/meals/recipes/{recipeId}") {
            call.principalOrThrow()
            call.respond(RecipeResponse(success = true, data = recipes.get(call.recipeId()).toApi()))
        }
        ...
    }
}
private fun ApplicationCall.recipeId() = RecipeId(uuidParameter("recipeId"))
```
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/web/PlanRoutes.kt:36
val actor = call.principalOrThrow().toActor()
```

### SERVICE_PATTERN
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeService.kt:22-26
class RecipeService(
    private val recipes: RecipeRepository,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
)
```
Koin-Verdrahtung in `MealsModule.kt` (`single { RecipeService(get(), clock) }`).

### MIGRATION_PATTERN
```sql
-- SOURCE: backend/meals/src/main/resources/db/migration/V5__meals_recipes.sql:15-21
CREATE TABLE meal_recipe_ingredients (
  recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
  position INTEGER NOT NULL,
  ...
  PRIMARY KEY (recipe_id, position)
);
```
SQLite läuft mit `foreign_keys=true` (`core/.../DatabaseFactory.kt:51`); Zeitstempel als `INTEGER` (Epoch-Millis).

### TEST_STRUCTURE
```kotlin
// SOURCE: backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeApiTest.kt:118-136
@Test
fun `REQ-MEAL-060 parent creates recipe and everyone sees it`() =
    testApplication {
        start()
        val family = setupFamilyWithChild()
        val created = client.createRecipe(family.parentToken, recipeJson(sourceUrl = REWE_URL))
        val id = created.recipe().id
        val detail = client.call(HttpMethod.Get, "$RECIPES/$id", family.childToken).recipe()
        assertEquals(HttpStatusCode.Created, created.status)
        ...
    }
```
```kotlin
// SOURCE: backend/meals/src/test/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepositoryTest.kt:30-46
@TempDir lateinit var dir: Path
@BeforeTest
fun setUp() = runTest {
    db = DatabaseFactory.create(dir.resolve("t.db"), MutableClock(now))
    parentId = ExposedMemberRepository(db).create(aMember(role = Role.PARENT)).id
    repository = ExposedRecipeRepository(db)
}
```
Testnamen beginnen mit der REQ-ID, Struktur Arrange/Act/Assert. `client.call(...)` prüft Request und Response gegen
`api/openapi.yaml`; für absichtlich ungültige Requests `invalidRequestExpected = true`.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | Zuerst: neue Pfade, Schemas `RecipeNote`, `RecipeNotes`, `RecipeNotesResponse`, `SaveRecipeNoteRequest`; `Recipe.notes`; Version 0.10.0 → 0.11.0 |
| `backend/meals/src/main/resources/db/migration/V15__meals_recipe_notes.sql` | CREATE | Tabelle `meal_recipe_notes` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNote.kt` | CREATE | Domänentyp + Regeln (`NOTE_TEXT_MAX`, `validatedNoteText`, Sortierung) |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNoteRepository.kt` | CREATE | Interface |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNoteService.kt` | CREATE | Lesen, eigenen Beitrag speichern/löschen, Moderation |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/RecipeTables.kt` | UPDATE | `MealRecipeNotesTable` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeNoteRepository.kt` | CREATE | Exposed-Implementierung |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepository.kt` | UPDATE | `delete` löscht Notizen explizit mit (wie Zutaten/Schritte) |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeApiMappers.kt` | UPDATE | `RecipeNote.toApi()`, `Recipe.toApi(notes)` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeRoutes.kt` | UPDATE | Rezept-Antworten mit `notes`; `recipeRoutes(recipes, notes)` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeNoteRoutes.kt` | CREATE | drei Notiz-Routen |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/MealsModule.kt` | UPDATE | Koin: Repository + Service |
| `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | UPDATE | `recipeRoutes(get(), get())`, `recipeNoteRoutes(get())` |
| `backend/meals/src/test/kotlin/de/familyplanner/meals/fakes/InMemoryRecipeNoteRepository.kt` | CREATE | Fake |
| `backend/meals/src/test/kotlin/de/familyplanner/meals/fakes/PlanFixture.kt` | UPDATE | `recipeNotes`-Service verdrahten |
| `backend/meals/src/test/kotlin/de/familyplanner/meals/recipe/RecipeNoteServiceTest.kt` | CREATE | Unit-Tests |
| `backend/meals/src/test/kotlin/de/familyplanner/meals/persistence/ExposedRecipeNoteRepositoryTest.kt` | CREATE | Persistenz + Kaskade |
| `backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeNoteApiTest.kt` | CREATE | Integration + Vertrag + Rechte |
| `docs/03-design/meals.md` | UPDATE | Abschnitt „Rezept-Notizen (Phase 8a)“, Kopfzeile „Abgedeckte Anforderungen“ |
| `docs/04-verification/traceability.md` | UPDATE | Zeilen REQ-MEAL-064–069 mit Testklassen, Status |
| `docs/01-requirements/meals.prd.md` | UPDATE | Phase 8: Status/Bericht 8a nach Umsetzung |

## NOT Building

- Keine App-Änderungen (Phase 8b) — außer dass `android` aus dem geänderten Vertrag weiter kompilieren muss.
- Kein eigener `GET …/notes`-Endpunkt (ADR-0019, Alternativen).
- Kein Bearbeiten fremder Beiträge, kein Verlauf, keine Antworten/Reaktionen.
- Keine Notizen in `RecipeSummary`/Rezeptliste und keine Anzahl in der Rezeptauswahl (Later).
- Keine Benachrichtigung bei neuen Notizen, kein Domain-Event.
- Keine Kopie der Notizen ins Gericht (`meal_dishes` bleibt unverändert).

---

## Step-by-Step Tasks

### Task 1: API-Vertrag (contract-first, ADR-0004)
- **ACTION**: `api/openapi.yaml` erweitern, bevor Code entsteht. Skill `contract-first` beachten: der Vertrag ist die
  einzige Quelle für Feldnamen, Nullbarkeit und Fehler.
- **IMPLEMENT**:
  - `info.version: 0.11.0`.
  - Schema `RecipeNote`: `required: [memberId, text, updatedAt]`; `memberId: {type: string, format: uuid}`,
    `text: {type: string, minLength: 1, maxLength: 500}`, `updatedAt: {type: string, format: date-time}`;
    description „Ein Beitrag je Mitglied und Rezept; Namen löst die App über die Mitgliederliste auf.“
  - Schema `RecipeNotes`: `required: [notes]`, `notes: {type: array, maxItems: 50, items: RecipeNote}`,
    description „Zuletzt geänderter Beitrag zuerst; bei gleicher Zeit nach memberId.“
  - `RecipeNotesResponse`: Envelope wie `RecipeResponse` (Z. 2063 ff.: `success`, `data` allOf+nullable, `error`).
  - `SaveRecipeNoteRequest`: `required: [text]`, `text: {type: string, maxLength: 500}` (kein `minLength` — leer/nur
    Leerzeichen soll der Server mit 400 und deutscher Meldung ablehnen, nicht der Vertragsvalidator).
  - `Recipe.required` um `notes` ergänzen, Property `notes: {type: array, maxItems: 50, items: RecipeNote}` mit
    description „additiv seit 0.11.0; POST liefert [], PUT/GET den aktuellen Stand“.
  - Neuer Parameter-Wiederverwendung: `RecipeId` + `MemberId` (existieren, Z. 1427/1447).
  - Pfad `/api/v1/meals/recipes/{recipeId}/notes/mine`:
    - `put` `operationId: saveMyRecipeNote`, Body `SaveRecipeNoteRequest`, `200 RecipeNotesResponse`,
      Fehler `400, 401, 404, 429`.
    - `delete` `operationId: deleteMyRecipeNote`, `200 RecipeNotesResponse` (auch wenn kein Beitrag existierte),
      Fehler `400, 401, 404, 429`.
  - Pfad `/api/v1/meals/recipes/{recipeId}/notes/{memberId}`:
    - `delete` `operationId: deleteRecipeNote`, summary „Beitrag eines Mitglieds löschen (eigener: alle; fremder: nur
      Eltern)“, `200 RecipeNotesResponse`, Fehler `400, 401, 403, 404, 429`.
  - Alle neuen Operationen `tags: [meals]`, Antworten mit vorhandenen `$ref: '#/components/responses/…'`.
- **MIRROR**: Rezept-Pfade Z. 480–575; Envelope `RecipeResponse` Z. 2063–2075.
- **GOTCHA**: Pfad-Reihenfolge — `notes/mine` vor `notes/{memberId}` definieren; in Ktor ist ein statisches Segment
  ohnehin stärker als ein Parameter, aber `mine` ist keine UUID: der Vertragsvalidator muss `mine` dem richtigen Pfad
  zuordnen. Der Generator mappt `format: uuid` auf `kotlin.String` (`api-contract/build.gradle.kts`), `date-time` auf
  `String` (`dateLibrary=string`).
- **VALIDATE**: `cd backend && ./gradlew :api-contract:openApiGenerate :api-contract:test` — Modelle `RecipeNote`,
  `RecipeNotes`, `RecipeNotesResponse`, `SaveRecipeNoteRequest` entstehen; `Recipe` hat `notes: List<RecipeNote>`.
  Danach kompiliert `RecipeApiMappers.kt` nicht mehr (fehlendes `notes`) — erwartet, Task 6 behebt das.

### Task 2: Flyway-Migration V15
- **ACTION**: `backend/meals/src/main/resources/db/migration/V15__meals_recipe_notes.sql` anlegen.
- **IMPLEMENT**:
  ```sql
  -- Phase 8: recipe notes (ADR-0019). One note per member and recipe; deleting the recipe deletes its notes.
  CREATE TABLE meal_recipe_notes (
    recipe_id TEXT NOT NULL REFERENCES meal_recipes(id) ON DELETE CASCADE,
    member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    text TEXT NOT NULL,
    updated_at INTEGER NOT NULL,
    PRIMARY KEY (recipe_id, member_id)
  );
  ```
- **MIRROR**: MIGRATION_PATTERN (V5).
- **GOTCHA**: Flyway-Versionen sind modulübergreifend global (V1 core, V2–V6 meals, V7 core, V8 tasks, V9 meals,
  V10–V13 gamification, V14 tasks). Vor dem Anlegen `find backend -path '*/src/main/resources/db/migration/V*'` prüfen
  — ist V15 inzwischen belegt, die nächste freie Nummer nehmen und ADR-0019 („derzeit V15“) nicht ändern müssen.
  Kein Index nötig: der Primärschlüssel beginnt mit `recipe_id`.
- **VALIDATE**: `ExposedRecipeNoteRepositoryTest` (Task 4) läuft gegen `DatabaseFactory.create`, die alle Migrationen
  ausführt.

### Task 3: Domäne und Regeln
- **ACTION**: `recipe/RecipeNote.kt` und `recipe/RecipeNoteRepository.kt` anlegen.
- **IMPLEMENT**:
  ```kotlin
  const val NOTE_TEXT_MAX = 500

  data class RecipeNote(val recipeId: RecipeId, val author: MemberId, val text: String, val updatedAt: Instant)

  /** Trims and requires 1..[NOTE_TEXT_MAX] characters. */
  fun validatedNoteText(value: String): String  // AppException.Validation("Notiz muss zwischen 1 und 500 Zeichen lang sein")

  /** Latest change first; ties by author id for a stable order. */
  fun List<RecipeNote>.newestFirst(): List<RecipeNote> =
      sortedWith(compareByDescending<RecipeNote> { it.updatedAt }.thenBy { it.author.value })

  /** Result of a note write that needs the recipe to exist. */
  enum class RecipeNoteOutcome { DONE, RECIPE_NOT_FOUND }

  interface RecipeNoteRepository {
      /** Notes of the recipe, unordered; null if the recipe does not exist. Read in one transaction. */
      suspend fun findByRecipe(recipeId: RecipeId): List<RecipeNote>?
      /** Inserts or replaces the author's note atomically with the recipe-exists check. */
      suspend fun upsert(note: RecipeNote): RecipeNoteOutcome
      /** Deletes the author's note if present (idempotent) atomically with the recipe-exists check. */
      suspend fun delete(recipeId: RecipeId, author: MemberId): RecipeNoteOutcome
  }
  ```
  `validatedNoteText` darf `validatedName(value, "Notiz", NOTE_TEXT_MAX)` aus `core.error` wiederverwenden (gleiche
  Regel, Meldung „Notiz muss zwischen 1 und 500 Zeichen lang sein“) — DRY.
- **MIRROR**: NAMING_CONVENTION; `RecipeSaveOutcome` in `Recipe.kt:27-28`.
- **GOTCHA**: Zeilenumbrüche im Text sind erlaubt (Freitext); nur außen trimmen. `length` zählt UTF-16-Einheiten —
  identisch zu `validatedName` und zur Vertrags-`maxLength`-Prüfung, also konsistent.
- **VALIDATE**: Unit-Tests in Task 5 (`REQ-MEAL-065 note text is trimmed …`, Grenzen 0/1/500/501).

### Task 4: Persistenz
- **ACTION**: `MealRecipeNotesTable` in `RecipeTables.kt`; `ExposedRecipeNoteRepository.kt`; `ExposedRecipeRepository.delete`
  ergänzen.
- **IMPLEMENT**:
  ```kotlin
  object MealRecipeNotesTable : Table("meal_recipe_notes") {
      val recipeId = varchar("recipe_id", ID_LENGTH)
      val memberId = varchar("member_id", ID_LENGTH)
      val text = varchar("text", NOTE_LENGTH)   // private const val NOTE_LENGTH = 500
      val updatedAt = long("updated_at")
      override val primaryKey = PrimaryKey(recipeId, memberId)
  }
  ```
  Repository: jede Methode in genau einer `dbQuery(db) { … }`; zuerst
  `MealRecipesTable.selectAll().where { MealRecipesTable.id eq recipeId.value }.any()` → sonst `null` bzw.
  `RECIPE_NOT_FOUND`. `upsert` per `MealRecipeNotesTable.upsert { … }` (Konflikt auf Primärschlüssel ersetzt Text und
  `updated_at`). `delete` per `deleteWhere { (recipeId eq …) and (memberId eq …) }`, Rückgabe `DONE` unabhängig von der
  Zeilenanzahl. In `ExposedRecipeRepository.delete` vor `deleteContent(id)` zusätzlich
  `MealRecipeNotesTable.deleteWhere { MealRecipeNotesTable.recipeId eq id.value }` (explizit wie Zutaten/Schritte; die
  FK-Kaskade ist die zweite Sicherung).
- **MIRROR**: REPOSITORY_PATTERN, UPSERT.
- **IMPORTS**: `org.jetbrains.exposed.v1.jdbc.upsert`, `…jdbc.deleteWhere`, `…jdbc.selectAll`, `…core.eq`, `…core.and`,
  `de.familyplanner.core.persistence.dbQuery`, `java.time.Instant`.
- **GOTCHA**: Das Fremd-Mitglied muss existieren (FK `members`) — im Service kommt der Autor immer aus dem Token, also
  existiert er. Beim Moderations-Löschen mit unbekannter `memberId` löscht `deleteWhere` einfach 0 Zeilen → `DONE`.
- **VALIDATE**: `ExposedRecipeNoteRepositoryTest` (echte SQLite, `@TempDir`):
  `REQ-MEAL-065 upsert creates and then replaces the member's single note`,
  `REQ-MEAL-064 notes of several members are read back`,
  `REQ-MEAL-065 upsert on unknown recipe reports RECIPE_NOT_FOUND`,
  `REQ-MEAL-066 delete is idempotent`,
  `REQ-MEAL-069 deleting the recipe deletes its notes`,
  `REQ-MEAL-069 updating the recipe keeps its notes` (über `ExposedRecipeRepository.updateIfNameFree`).

### Task 5: Service mit Rechteprüfung (ADR-0019)
- **ACTION**: `recipe/RecipeNoteService.kt` anlegen; Fake `InMemoryRecipeNoteRepository` (kennt das
  `InMemoryRecipeRepository`, um „Rezept existiert“ zu prüfen) und `PlanFixture.recipeNotes` ergänzen.
- **IMPLEMENT**:
  ```kotlin
  class RecipeNoteService(private val notes: RecipeNoteRepository, private val clock: Clock) {
      suspend fun list(recipeId: RecipeId): List<RecipeNote>          // null → NotFound("Rezept nicht gefunden"); newestFirst()
      suspend fun saveOwn(actor: Actor, recipeId: RecipeId, text: String): List<RecipeNote>
      suspend fun deleteOwn(actor: Actor, recipeId: RecipeId): List<RecipeNote>
      suspend fun delete(actor: Actor, recipeId: RecipeId, author: MemberId): List<RecipeNote>
  }
  ```
  - `saveOwn`: `validatedNoteText(text)` → `RecipeNote(recipeId, actor.id, text, clock.instant())` → `upsert`;
    `RECIPE_NOT_FOUND` → 404; Log `"Recipe note saved: recipe={} member={}"`; Rückgabe `list(recipeId)`.
  - `deleteOwn` = `delete(actor, recipeId, actor.id)`.
  - `delete`: **zuerst** `if (author != actor.id && !actor.isParent) throw AppException.Forbidden("Nur eigene Notizen
    oder Eltern")` (Reihenfolge 403 → 400 → 404 wie `docs/03-design/meals.md` „Reihenfolge der Prüfungen“), dann
    Repository-`delete`, `RECIPE_NOT_FOUND` → 404, Log `"Recipe note deleted: recipe={} member={} by={}"`.
  - Es gibt **keine** Methode, die einen Beitrag für einen anderen Autor als `actor.id` schreibt.
- **MIRROR**: SERVICE_PATTERN, ERROR_HANDLING, LOGGING_PATTERN.
- **IMPORTS**: `de.familyplanner.meals.plan.Actor`, `de.familyplanner.core.error.AppException`,
  `de.familyplanner.core.member.MemberId`, `org.slf4j.LoggerFactory`, `java.time.Clock`.
- **GOTCHA**: `Actor` liegt im Paket `plan` — das ist modulintern, keine Modulgrenze verletzt. Notiztext nicht loggen.
- **VALIDATE**: `RecipeNoteServiceTest` (Fakes über `PlanFixture`, `MutableClock`):
  `REQ-MEAL-065 child saves own note with author and time`,
  `REQ-MEAL-065 saving again replaces the note and updates the time`,
  `REQ-MEAL-065 blank or too long text is rejected` (0, nur Leerzeichen, 501 → `Validation`; 500 ok),
  `REQ-MEAL-064 notes are listed newest first`,
  `REQ-MEAL-064 unknown recipe is not found`,
  `REQ-MEAL-066 member deletes own note and deleting again succeeds`,
  `REQ-MEAL-067 child cannot delete another member's note` (`Forbidden`, Beitrag bleibt),
  `REQ-MEAL-068 parent deletes a child's note`,
  `REQ-MEAL-067 forbidden comes before not found` (Kind, fremde ID, unbekanntes Rezept → `Forbidden`).

### Task 6: Mapper und Routen
- **ACTION**: `RecipeApiMappers.kt`, `RecipeRoutes.kt` ändern; `RecipeNoteRoutes.kt` anlegen.
- **IMPLEMENT**:
  - `fun RecipeNote.toApi() = ApiRecipeNote(memberId = author.value, text = text, updatedAt = updatedAt.toString())`
  - `fun Recipe.toApi(notes: List<RecipeNote>) = ApiRecipe(…, notes = notes.map { it.toApi() })`
  - `fun List<RecipeNote>.toApiNotes() = ApiRecipeNotes(notes = map { it.toApi() })`
  - `recipeRoutes(recipes: RecipeService, notes: RecipeNoteService)`: GET → `recipes.get(id).toApi(notes.list(id))`;
    POST → `toApi(emptyList())`; PUT → `toApi(notes.list(id))`.
  - `fun Route.recipeNoteRoutes(notes: RecipeNoteService)` in `authenticate(AUTH_DEVICE)`:
    ```kotlin
    put("/api/v1/meals/recipes/{recipeId}/notes/mine") {
        val actor = call.principalOrThrow().toActor()
        val text = call.receive<SaveRecipeNoteRequest>().text
        call.respond(RecipeNotesResponse(success = true, data = notes.saveOwn(actor, call.recipeId(), text).toApiNotes()))
    }
    delete("/api/v1/meals/recipes/{recipeId}/notes/mine") { … notes.deleteOwn(actor, call.recipeId()) … }
    delete("/api/v1/meals/recipes/{recipeId}/notes/{memberId}") {
        … notes.delete(actor, call.recipeId(), MemberId(call.uuidParameter("memberId"))) …
    }
    ```
    `recipeId()`-Helfer aus `RecipeRoutes.kt` ist `private` → in `RecipeNoteRoutes.kt` eigenen privaten Helfer
    anlegen oder den vorhandenen auf `internal` heben (bevorzugt: `internal`, DRY).
- **MIRROR**: ROUTE_PATTERN.
- **IMPORTS**: `de.familyplanner.api.model.RecipeNotesResponse`, `…SaveRecipeNoteRequest`, `…RecipeNote as ApiRecipeNote`,
  `…RecipeNotes as ApiRecipeNotes`, `de.familyplanner.core.auth.*`, `io.ktor.server.routing.put/delete`.
- **GOTCHA**: Die Route mit `mine` muss vor `{memberId}` registriert werden **und** `uuidParameter("memberId")` würde
  `mine` sonst mit 400 ablehnen — Ktor wählt das statische Segment, ein Test sichert das ab. `MemberId` vergleicht
  per `value`: `uuidParameter` normalisiert auf Kleinbuchstaben; Mitglieds-IDs sind UUIDs in Kleinbuchstaben
  (`UUID.randomUUID().toString()`), Vergleich `author != actor.id` ist damit korrekt.
- **VALIDATE**: `./gradlew :meals:compileKotlin`.

### Task 7: Verdrahtung
- **ACTION**: `MealsModule.kt`: `single<RecipeNoteRepository> { ExposedRecipeNoteRepository(get()) }`,
  `single { RecipeNoteService(get(), clock) }`. `Application.kt`: `recipeRoutes(get<RecipeService>(), get<RecipeNoteService>())`,
  `recipeNoteRoutes(get<RecipeNoteService>())`.
- **MIRROR**: `MealsModule.kt:32-33`, `Application.kt:123`.
- **VALIDATE**: `./gradlew :app:compileKotlin`.

### Task 8: Integrations- und Vertragstests
- **ACTION**: `backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeNoteApiTest.kt` anlegen (Helfer
  `recipeJson`/`createRecipe` lokal wie in `MealsRecipeApiTest` oder dort `internal` machen und wiederverwenden).
- **IMPLEMENT** (jede Anfrage über `client.call(...)`, damit Vertrag geprüft wird):
  - `REQ-MEAL-064 everyone sees notes of all members in the recipe` — Elternteil und Kind speichern, Kind ruft
    `GET /recipes/{id}` auf → zwei Notizen, neueste zuerst, `memberId` passend.
  - `REQ-MEAL-064 new recipe has no notes` — POST-Antwort `notes == []`.
  - `REQ-MEAL-065 child writes and overwrites own note` — zweimal PUT → genau ein Beitrag mit neuem Text
    (`FIXED_NOW`/Uhr beachten: gleiche Zeit ist ok, es zählt „ein Beitrag“).
  - `REQ-MEAL-065 empty or too long note is rejected` — `"   "` → 400; 501 Zeichen → 400 mit
    `invalidRequestExpected = true`.
  - `REQ-MEAL-065 note on unknown recipe returns 404`.
  - `REQ-MEAL-066 member deletes own note twice without error` — 200, 200, Liste leer.
  - `REQ-MEAL-067 child cannot delete parent's note` — DELETE `notes/{parentId}` mit Kind-Token → 403; Beitrag bleibt.
    (`parentId` aus `GET /api/v1/members` oder aus dem `memberId` der Notiz.)
  - `REQ-MEAL-067 written note always belongs to the token's member` — Kind schreibt; Notiz hat `memberId == childId`;
    zusätzlich: ein Body mit fremdem Feld `{"text":"x","memberId":"<parentId>"}` ändert daran nichts
    (`invalidRequestExpected = true`, falls `additionalProperties` geprüft wird — sonst ohne).
  - `REQ-MEAL-068 parent deletes a child's note` — 200, Liste ohne Kind-Beitrag.
  - `REQ-MEAL-069 updating the recipe keeps notes, deleting it removes them` — PUT Rezept → `notes` unverändert;
    DELETE Rezept → 204; neues GET → 404; Gerichte aus dem Rezept unverändert (optional: über `dishOn`).
  - `REQ-MEAL-067 unauthenticated note requests are rejected` — ohne Token 401.
- **MIRROR**: TEST_STRUCTURE.
- **GOTCHA**: Der Kontraktvalidator prüft `date-time`; `Instant.toString()` liefert ISO-8601 mit `Z` — gültig.
  Die Rate-Limits der Testkonfiguration (`testConfig`) gelten auch hier; nicht mehr Anfragen pro Test als in
  `MealsRecipeApiTest` üblich.
- **VALIDATE**: `./gradlew :app:test --tests '*MealsRecipeNoteApiTest*' --tests '*MealsRecipeApiTest*'`.

### Task 9: Dokumentation (V-Modell)
- **ACTION**: `docs/03-design/meals.md` — neuer Abschnitt „## Rezept-Notizen (Phase 8a)“ nach „Rezepte & strukturierte
  Zutaten (Phase 5a)“, Kopfabsatz „Abgedeckte Anforderungen“ um REQ-MEAL-064–069 (Server-Anteil, Phase 8a; App: 8b)
  ergänzen. Inhalt: Begriffstabelle (`RecipeNote`), Regeltabelle (Text 1–500 nach Trim; ein Beitrag je
  `(recipe_id, member_id)`; Autor = Token; Löschen idempotent; fremd löschen nur Eltern → 403; Reihenfolge 403 → 400 →
  404; Rezept ändern behält, löschen entfernt Notizen; keine Kopie ins Gericht), DB-Tabelle, Unit-Testklassen.
  `docs/04-verification/traceability.md`: Zeilen REQ-MEAL-064–069 mit Unit/Integration-Klassen füllen, Status
  „umgesetzt (Backend; App: Phase 8b)“. `docs/01-requirements/meals.prd.md`: in der Phasentabelle Zeile 8 die Spalte
  „PRP Plan“ um „8a umgesetzt (Bericht: `.claude/PRPs/reports/rezept-notizen-backend-report.md`)“ ergänzen, Status
  `in-progress`; Plan nach `.claude/PRPs/plans/completed/` verschieben.
- **VALIDATE**: Links in der Traceability zeigen auf existierende Dateien.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `validatedNoteText` | `"  weniger Salz  "` | `"weniger Salz"` | – |
| `validatedNoteText` | `""`, `"   "`, 501 Zeichen | `AppException.Validation` | ja |
| `validatedNoteText` | genau 500 Zeichen | unverändert | ja (Grenze) |
| `saveOwn` zweimal | zwei Texte, Uhr dazwischen +1 min | ein Beitrag, neuer Text, neues `updatedAt` | ja |
| `newestFirst` | zwei Beiträge gleiche Zeit | sortiert nach `memberId` | ja |
| `delete` Kind → fremd | Kind, `author = parent` | `Forbidden`, nichts gelöscht | ja (Rechte) |
| `delete` Eltern → fremd | Elternteil, `author = child` | Liste ohne Kind-Beitrag | – |
| `delete` unbekanntes Rezept, eigener Autor | – | `NotFound` | ja |
| `deleteOwn` ohne Beitrag | – | leere/unveränderte Liste, kein Fehler | ja (idempotent) |

### Edge Cases Checklist
- [x] Empty input (leer, nur Leerzeichen)
- [x] Maximum size input (500 / 501)
- [x] Invalid types (keine UUID als `recipeId`/`memberId` → 400 via `uuidParameter`)
- [x] Concurrent access (Rezept parallel gelöscht: Existenzprüfung + Schreiben in einer Transaktion → 404 statt 500;
      gleiches Mitglied auf zwei Geräten → letzter gewinnt)
- [ ] Network failure — n/a (Server)
- [x] Permission denied (Kind löscht fremd → 403; ohne Token → 401)

---

## Validation Commands

### Static Analysis
```bash
cd backend && ./gradlew ktlintCheck detekt
```
EXPECT: keine Befunde

### Unit Tests
```bash
cd backend && ./gradlew :meals:test
```
EXPECT: alle grün, inkl. `RecipeNoteServiceTest`, `ExposedRecipeNoteRepositoryTest`

### Full Test Suite
```bash
cd backend && ./gradlew check koverVerify
```
EXPECT: keine Regressionen, Coverage ≥ 80 %

### Database Validation
```bash
find backend -path '*/src/main/resources/db/migration/V*' | sort -t V -k2 -n
```
EXPECT: `V15__meals_recipe_notes.sql` ist die einzige V15; Repository-Tests laufen alle Migrationen durch.

### Android-Kompatibilität des Vertrags
```bash
cd android && ./gradlew :core:api:assemble
```
EXPECT: generierter App-Client baut mit dem neuen Vertrag (die App nutzt `notes` erst in 8b; `ignoreUnknownKeys = true`
in `NetworkModule.kt:33` hält ältere Builds kompatibel).

### Manual Validation
- [ ] `FP_SETUP_TOKEN=local-setup-token-123 ./gradlew :app:run`, dann mit zwei Tokens (Eltern/Kind) per `curl`:
      PUT `notes/mine` (Kind) → GET Rezept zeigt Beitrag; DELETE `notes/{childId}` (Elternteil) → weg;
      DELETE `notes/{parentId}` (Kind) → 403.

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt; `api/openapi.yaml` zuerst geändert (eigener Commit oder erster Teil des Commits)
- [ ] Alle Validierungskommandos grün
- [ ] Tests mit REQ-IDs im Namen für REQ-MEAL-064–069 (Server-Anteil)
- [ ] Keine Route kann einen Beitrag für ein anderes Mitglied als das des Tokens schreiben (ADR-0019)
- [ ] Design-Doku und Traceability aktualisiert

## Completion Checklist
- [ ] Code folgt den gefundenen Mustern (Service/Repository/Routes/Mapper)
- [ ] Fehler nur über `AppException`, deutsche Meldungen
- [ ] Logging ohne Notiztext
- [ ] Tests in AAA-Struktur, REQ-ID im Namen
- [ ] Keine Magic Numbers (`NOTE_TEXT_MAX`, `NOTE_LENGTH`)
- [ ] Dateien < 400 Zeilen, Funktionen < 50 Zeilen
- [ ] Kein Scope über „NOT Building“ hinaus

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| V15 parallel von anderem Branch belegt | L | M | Vor dem Anlegen prüfen (Task 2), nächste freie Nummer |
| `mine` kollidiert mit `{memberId}` (Routing/Vertragsvalidator) | M | M | Statisches Segment zuerst; Integrationstest auf beide Pfade |
| FK-Fehler (500) bei parallel gelöschtem Rezept | L | M | Prüfung + Schreiben in einer Transaktion → 404 |
| Ältere App-Builds brechen am neuen Pflichtfeld `notes` | L | H | Additiv; App ignoriert unbekannte Felder (`ignoreUnknownKeys`) |

## Notes
- Umsetzung in einer neuen Session mit Sonnet (`/ecc:prp-implement .claude/PRPs/plans/rezept-notizen-backend.plan.md`).
- Phase 8b (App) kann starten, sobald der Vertrag aus Task 1 auf `main` ist; der vollständige Backend-Stand ist für die
  Geräte-Abnahme von 8b nötig.
- Branch-Vorschlag: `feat/recipe-notes-backend`; Commit-Typ `feat:` mit Hinweis „(MEAL phase 8a)“ wie frühere Phasen.

---

*Erstellt: 2026-12-05 aus `docs/01-requirements/meals.prd.md`, Phase 8a. Confidence: 8/10.*
