# Plan: Rezeptbilder — Backend/API (Phase 10a)

## Summary
Der Pi speichert je Rezept höchstens ein Bild (JPEG ≤ 1 MB) als BLOB in SQLite und liefert es an alle Mitglieder aus.
Hochladen/Ersetzen und Löschen dürfen nur Eltern. `imageId` (neu bei jeder Änderung) kommt additiv in
`RecipeSummary`, `Recipe` und — als `recipeImageId` — in `Dish`, damit die App versioniert und dauerhaft cachen kann.
Bildabrufe bekommen ein eigenes Rate-Limit. Keine Bildverarbeitung und keine externen Abrufe auf dem Pi (ADR-0020).

## User Story
Als Elternteil möchte ich zu einem Rezept ein Bild auf dem Pi ablegen, ersetzen oder löschen, damit alle
Familienmitglieder das Rezept in Auswahl, Liste, Rezeptansicht und Wochenplan wiedererkennen.

## Problem → Solution
Rezepte haben kein Bild; ADR-0012 schloss Bilder aus → Bild-Ressource `…/recipes/{recipeId}/image` (GET/PUT/DELETE),
Tabelle `meal_recipe_images`, additive `imageId`-Felder, Cache-Header, eigenes Rate-Limit.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 10a — Rezeptbilder Backend/API (REQ-MEAL-070–080, Server-Anteil: 073, 076, 077, 080; ADR-0020)
- **Estimated Files**: ~16

---

## UX Design

N/A — interne/API-Änderung. Die App-Oberfläche folgt in 10b/10c.

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| `GET /api/v1/meals/recipes` | `{id,name,servings}` | + `imageId` (nullable) | additiv |
| `GET/POST/PUT /recipes/{id}` | ohne Bildinfo | + `imageId` (nullable) | POST liefert immer `null` |
| Wochenplan `Dish` | `recipeId`, `servings` | + `recipeImageId` (nullable) | aktuelles Bild des Rezepts |
| `PUT /recipes/{id}/image` | – | JPEG-Body, nur Eltern, `200 {imageId}` | ersetzt |
| `GET /recipes/{id}/image` | – | `image/jpeg`, `404` ohne Bild | alle Mitglieder, eigenes Rate-Limit |
| `DELETE /recipes/{id}/image` | – | `204`, idempotent, nur Eltern | |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/02-architecture/adr/0020-recipe-images.md` | all | Entscheidung, Grenzen (1 MB, JPEG, BLOB, Cache, Rate-Limit) |
| P0 | `api/openapi.yaml` | 480–640, 2000–2128 | Rezept-Pfade, `Dish`, `Recipe`, `RecipeSummary`, Envelopes |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeNoteRoutes.kt` | all | Muster: eigene Routen-Datei je Unterressource |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNoteService.kt` | all | Service-Muster (NotFound, Forbidden, Logging) |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeNoteRepository.kt` | all | Repository-Muster mit `recipeExists` + Outcome-Enum |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepository.kt` | 28–43, 84–90 | Summaries, `delete` (löscht Notizen explizit) |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedMealPlanRepository.kt` | 40–64, 255–305 | Gerichte laden, `ingredientsOf`, `toRecipeRef` |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeApiMappers.kt`, `PlanApiMappers.kt` | all | Domäne → API |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/plan/Plan.kt` | 15–45 | `RecipeRef`, `Dish` |
| P1 | `backend/app/src/main/kotlin/de/familyplanner/app/plugins/RateLimiting.kt`, `AppConfig.kt` | all / 10–18 | globales und benanntes Limit |
| P1 | `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | 110–130 | Routen-Verdrahtung |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/MealsModule.kt` | 30–40 | Koin-Verdrahtung |
| P1 | `backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeNoteApiTest.kt`, `ApiTestSupport.kt`, `ContractValidator.kt` | all | API-Test-Muster, Vertragsprüfung (nur JSON!) |
| P2 | `backend/meals/src/main/resources/db/migration/V15__meals_recipe_notes.sql` | all | Migrationsmuster |
| P2 | `.claude/PRPs/plans/completed/rezept-notizen-backend.plan.md` | Tasks 1, 8, 9 | Vorgänger mit gleichem Aufbau |

## External Documentation

| Topic | Source | Key Takeaway |
|---|---|---|
| Ktor Rate-Limit | https://ktor.io/docs/server-rate-limit.html | `rateLimit(RateLimitName(...)) { route }` für benannte Limits; `requestWeight { call, key -> Int }` in der Provider-Konfiguration — Gewicht `0` nimmt Bildabrufe aus dem globalen Limit. Beim Umsetzen gegen Ktor 3.6 prüfen. |
| Ktor Request-Body | https://ktor.io/docs/server-requests.html#raw | `call.receiveChannel()` + `readRemaining(max)` (kotlinx-io) liest begrenzt; nie `receive<ByteArray>()` ohne Grenze |
| Ktor Antworten | https://ktor.io/docs/server-responses.html | `call.respondBytes(bytes, ContentType.Image.JPEG)` |
| SQLite BLOB | https://www.sqlite.org/intern-v-extern-blob.html | BLOBs < ~100 KB–1 MB in der DB sind gleich schnell oder schneller als Dateien |
| Exposed BLOB | Exposed 1.x `blob("content")` → `ExposedBlob(bytes)` / `.bytes` | Spaltentyp `BLOB` |

---

## Patterns to Mirror

### NAMING_CONVENTION / ROUTES
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeNoteRoutes.kt:20-36
```kotlin
fun Route.recipeNoteRoutes(notes: RecipeNoteService) {
    authenticate(AUTH_DEVICE) {
        put("/api/v1/meals/recipes/{recipeId}/notes/mine") {
            val actor = call.principalOrThrow().toActor()
            val text = call.receive<SaveRecipeNoteRequest>().text
            call.respondNotes(notes.saveOwn(actor, call.recipeId(), text))
        }
```
Eltern-only-Routen nutzen `call.requireParent()` (`RecipeRoutes.kt:36,45,51`); `call.recipeId()` ist `internal` in
`RecipeRoutes.kt:58`.

### ERROR_HANDLING / SERVICE_PATTERN
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNoteService.kt:9-31
```kotlin
private const val RECIPE_NOT_FOUND = "Rezept nicht gefunden"
...
    suspend fun saveOwn(actor: Actor, recipeId: RecipeId, text: String): List<RecipeNote> {
        val note = RecipeNote(recipeId, actor.id, validatedNoteText(text), clock.instant())
        if (notes.upsert(note) == RecipeNoteOutcome.RECIPE_NOT_FOUND) throw AppException.NotFound(RECIPE_NOT_FOUND)
        log.info("Recipe note saved: recipe={} member={}", recipeId.value, actor.id.value)
        return list(recipeId)
    }
```
`AppException.Validation(msg)` → 400, `Forbidden` → 403, `NotFound` → 404 (`core/error/AppException.kt`); Meldungen deutsch.

### LOGGING_PATTERN
`LoggerFactory.getLogger(X::class.java)`, `log.info("Recipe note deleted: recipe={} member={} by={}", …)` — IDs, nie Inhalte.
Für Bilder: `log.info("Recipe image saved: recipe={} bytes={}", …)`.

### REPOSITORY_PATTERN
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeNoteRepository.kt:37-62
```kotlin
    override suspend fun upsert(note: RecipeNote): RecipeNoteOutcome =
        dbQuery(db) {
            if (!recipeExists(note.recipeId)) return@dbQuery RecipeNoteOutcome.RECIPE_NOT_FOUND
            MealRecipeNotesTable.upsert { ... }
            RecipeNoteOutcome.DONE
        }
    private fun JdbcTransaction.recipeExists(recipeId: RecipeId): Boolean =
        MealRecipesTable.selectAll().where { MealRecipesTable.id eq recipeId.value }.any()
```

### TABLE / MIGRATION
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/RecipeTables.kt:36-43 und V15
```kotlin
object MealRecipeNotesTable : Table("meal_recipe_notes") {
    val recipeId = varchar("recipe_id", ID_LENGTH)
    ...
    override val primaryKey = PrimaryKey(recipeId, memberId)
}
```

### MAPPER
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeApiMappers.kt:21-33,
// backend/meals/src/main/kotlin/de/familyplanner/meals/web/PlanApiMappers.kt:16-31
```kotlin
fun RecipeSummary.toApi() = ApiRecipeSummary(id = id.value, name = name, servings = servings)
...
        recipeId = recipe?.recipeId?.value,
        servings = recipe?.servings,
```

### TEST_STRUCTURE
// SOURCE: backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeNoteApiTest.kt:24-60
```kotlin
class MealsRecipeNoteApiTest {
    @TempDir lateinit var dir: Path
    private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }
    @Test
    fun `REQ-MEAL-064 everyone sees notes of all members in the recipe`() =
        testApplication {
            start()
            val family = setupFamilyWithChild()
            val id = client.createRecipeId(family.parentToken)
```
`client.call(method, path, token, body, validateContract, invalidRequestExpected)` (`ApiTestSupport.kt:47`) setzt immer
`application/json` und prüft per `ContractValidator` (Atlassian, Body als Text). Unit-Tests im Modul nutzen Fakes
(`meals/src/test/.../fakes/InMemoryRecipeNoteRepository.kt`) und `ExposedRecipeNoteRepositoryTest` gegen
`DatabaseFactory.create` (alle Migrationen).

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | Pfad `…/image`, `RecipeImage`-Schemas, `imageId`/`recipeImageId`, Version 0.12.0 |
| `backend/meals/src/main/resources/db/migration/V16__meals_recipe_images.sql` | CREATE | Tabelle (nächste freie Nummer prüfen) |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeImage.kt` | CREATE | `RecipeImageId`, `RecipeImage`, `RecipeImageOutcome`, Regeln (`validatedJpeg`) |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeImageRepository.kt` | CREATE | Interface |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeImageService.kt` | CREATE | Rechte, Prüfung, neue ID, Logging |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/RecipeTables.kt` | UPDATE | `MealRecipeImagesTable` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeImageRepository.kt` | CREATE | Persistenz |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeRepository.kt` | UPDATE | Summaries/Recipe mit `imageId`; `delete` entfernt Bild |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/Recipe.kt` | UPDATE | `imageId: RecipeImageId?` in `Recipe`/`RecipeSummary` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/plan/Plan.kt` | UPDATE | `RecipeRef.imageId` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedMealPlanRepository.kt` | UPDATE | Bild-IDs der Rezepte nachladen |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeImageRoutes.kt` | CREATE | GET/PUT/DELETE |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeApiMappers.kt`, `PlanApiMappers.kt` | UPDATE | neue Felder |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/MealsModule.kt`, `backend/app/.../Application.kt` | UPDATE | Verdrahtung |
| `backend/app/src/main/kotlin/de/familyplanner/app/plugins/RateLimiting.kt`, `AppConfig.kt` | UPDATE | Bild-Limit |
| Tests: `meals/src/test/.../recipe/RecipeImageServiceTest.kt`, `.../persistence/ExposedRecipeImageRepositoryTest.kt`, `.../fakes/InMemoryRecipeImageRepository.kt`, `app/src/test/.../MealsRecipeImageApiTest.kt` | CREATE | TDD |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/meals.prd.md`, `deploy/README.md` | UPDATE | V-Modell, Betrieb |

## NOT Building

- Keine Bildverarbeitung auf dem Pi (kein Skalieren, kein Vorschaubild, kein Neukodieren, kein ImageIO).
- Kein Abruf externer URLs durch das Backend; keine `imageUrl` im Vertrag.
- Kein Merken von Fehlversuchen beim Nachholen (REQ-MEAL-079).
- Keine Bilder im `SaveRecipeRequest` (kein base64 in JSON).
- Keine App-Änderungen (10b/10c).

---

## Step-by-Step Tasks

### Task 1: API-Vertrag (Skill `contract-first`, ADR-0004)
- **ACTION**: `api/openapi.yaml` zuerst ändern.
- **IMPLEMENT**:
  - `info.version: 0.12.0`.
  - Schema `RecipeImage`: `required: [imageId]`, `imageId: {type: string, format: uuid}`; `RecipeImageResponse` als
    Envelope wie `RecipeNotesResponse` (`success`, `data` allOf+nullable, `error`).
  - `RecipeSummary.properties.imageId` und `Recipe.properties.imageId`: `{type: string, format: uuid, nullable: true,
    description: 'Additiv seit 0.12.0; wechselt bei jedem Ersetzen (Cache-Schlüssel), null ohne Bild'}` — **nicht** in
    `required` (ältere Server/Clients). `Dish.properties.recipeImageId` gleich, description „Bild des Rezepts, aus dem
    das Gericht stammt (nicht kopiert)“.
  - Pfad `/api/v1/meals/recipes/{recipeId}/image`:
    - `get` `operationId: getRecipeImage`, Parameter `RecipeId` + optional Query `v` (`type: string, maxLength: 36`,
      description „Cache-Schlüssel (imageId); wird ignoriert“), `200` mit `content: image/jpeg: schema: {type: string,
      format: binary}` und Headern `Cache-Control`, `ETag`; Fehler `400, 401, 404, 429`.
    - `put` `operationId: saveRecipeImage`, summary „Bild setzen oder ersetzen (nur Eltern, JPEG ≤ 1 MB)“,
      `requestBody: required, content: image/jpeg: schema: {type: string, format: binary}`, `200 RecipeImageResponse`,
      Fehler `400, 401, 403, 404, 429`.
    - `delete` `operationId: deleteRecipeImage`, `204` (auch ohne Bild), Fehler `400, 401, 403, 404, 429`.
  - `tags: [meals]`, Fehler über vorhandene `$ref: '#/components/responses/…'`.
- **MIRROR**: Notiz-Pfade Z. 576–640; Envelope `RecipeNotesResponse` Z. 2087–2099.
- **GOTCHA**: Der Generator (`backend/api-contract`, `dateLibrary=string`, uuid → `String`) erzeugt für `format: binary`
  ggf. `java.io.File`/`ByteArray`-Typen oder überspringt Body-Operationen — Server nutzt nur die Modelle, die Routen
  sind handgeschrieben; Android-Generator (`android/core/api`) erzeugt für Retrofit `okhttp3.RequestBody`/`ResponseBody`
  — Task 10 prüft, dass beide Generatoren bauen. Wenn der Android-Generator `image/jpeg` nicht sauber erzeugt, bleibt
  der Vertrag trotzdem maßgeblich; 10b ruft dann über eine handgeschriebene Retrofit-Methode auf (dort dokumentieren).
- **VALIDATE**: `cd backend && ./gradlew :api-contract:openApiGenerate :api-contract:test` — Modelle `RecipeImage`,
  `RecipeImageResponse`; `RecipeSummary`, `Recipe`, `Dish` haben das neue nullable Feld.

### Task 2: Flyway-Migration
- **ACTION**: `backend/meals/src/main/resources/db/migration/V16__meals_recipe_images.sql`.
- **IMPLEMENT**:
  ```sql
  -- Phase 10: recipe images (ADR-0020). One JPEG per recipe, stored in the database so backups include it.
  CREATE TABLE meal_recipe_images (
    recipe_id TEXT PRIMARY KEY REFERENCES meal_recipes(id) ON DELETE CASCADE,
    image_id TEXT NOT NULL,
    content BLOB NOT NULL,
    size_bytes INTEGER NOT NULL CHECK (size_bytes BETWEEN 1 AND 1048576),
    updated_at INTEGER NOT NULL
  );
  ```
- **GOTCHA**: Versionen sind modulübergreifend global (V1 core … V15 meals). Vorher
  `find backend -path '*/db/migration/V*' | sort -V` — ist V16 belegt, nächste freie Nummer nehmen und ADR-0020
  („derzeit V16“) unverändert lassen.
- **VALIDATE**: Repository-Test (Task 4) führt alle Migrationen aus.

### Task 3: Domäne und Regeln (RED → GREEN)
- **ACTION**: `recipe/RecipeImage.kt`, `recipe/RecipeImageRepository.kt`.
- **IMPLEMENT**:
  ```kotlin
  @JvmInline value class RecipeImageId(val value: String)
  /** Stored JPEG of a recipe (ADR-0020); [content] is never logged. */
  class RecipeImage(val recipeId: RecipeId, val imageId: RecipeImageId, val content: ByteArray, val updatedAt: Instant)
  enum class RecipeImageOutcome { DONE, RECIPE_NOT_FOUND }
  const val RECIPE_IMAGE_BYTES_MAX = 1_048_576
  private val JPEG_SIGNATURE = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
  /** Rejects empty, oversized or non-JPEG bodies; returns the bytes unchanged. */
  fun validatedJpeg(bytes: ByteArray): ByteArray
  ```
  `RecipeImage` bewusst **keine** `data class` (ByteArray-`equals`); Fehlermeldungen: „Bild fehlt“, „Bild ist größer
  als 1 MB“, „Nur JPEG-Bilder“.
  Repository:
  ```kotlin
  interface RecipeImageRepository {
      /** null if the recipe has no image or does not exist. */
      suspend fun find(recipeId: RecipeId): RecipeImage?
      suspend fun save(image: RecipeImage): RecipeImageOutcome          // upsert + recipe-exists check, one transaction
      suspend fun delete(recipeId: RecipeId): RecipeImageOutcome        // idempotent
  }
  ```
  `Recipe`/`RecipeSummary` (`recipe/Recipe.kt`) bekommen `val imageId: RecipeImageId? = null` (Default hält bestehende
  Konstruktoraufrufe in Tests gültig); `RecipeRef` (`plan/Plan.kt`) ebenso `val imageId: RecipeImageId? = null`.
- **MIRROR**: `RecipeNote.kt`/`RecipeRules.kt` (Validierungsfunktionen mit `AppException.Validation`).
- **VALIDATE**: `RecipeImageRulesTest` — leer, 1 MB + 1 Byte, PNG-Signatur → Validation; minimale JPEG-Bytes
  (`FF D8 FF E0 …`) und genau 1 MB → ok.

### Task 4: Persistenz
- **ACTION**: `MealRecipeImagesTable` in `RecipeTables.kt`; `ExposedRecipeImageRepository.kt`.
- **IMPLEMENT**: Tabelle `recipeId` (PK), `imageId = varchar("image_id", ID_LENGTH)`, `content = blob("content")`,
  `sizeBytes = integer("size_bytes")`, `updatedAt = long("updated_at")`. Repository wie
  `ExposedRecipeNoteRepository` (`recipeExists` im selben `dbQuery`, `upsert`, `deleteWhere`). Lesen: `ExposedBlob.bytes`.
  `ExposedRecipeRepository`:
  - `findAllSummaries()` und `findById()` lesen die `imageId` per `leftJoin` auf `MealRecipeImagesTable`
    (nur Spalte `image_id` selektieren, **nie** `content` — Liste darf keine BLOBs laden).
  - `delete()` löscht zusätzlich `MealRecipeImagesTable.deleteWhere { recipeId eq id.value }` (wie Notizen Z. 87;
    CASCADE ist nur die zweite Sicherung).
  `ExposedMealPlanRepository`: Hilfsfunktion `imageIdsOf(recipeIds: List<String>): Map<String, String>` (Muster
  `ingredientsOf`, Z. 257) — nur `recipe_id, image_id`; `toDish(...)` bekommt die Map und setzt `RecipeRef.imageId`.
- **GOTCHA**: `selectAll()` auf einem Join lädt alle Spalten — für Summaries `select(MealRecipesTable.columns +
  MealRecipeImagesTable.imageId)` verwenden. Heap: 50 BLOBs à 200 KB in einer Liste wären 10 MB pro Anfrage.
- **VALIDATE**: `ExposedRecipeImageRepositoryTest`: save → find gleiche Bytes und ID; save ersetzt (eine Zeile);
  unbekanntes Rezept → `RECIPE_NOT_FOUND`; delete idempotent; Rezept löschen → Bild weg (`REQ-MEAL-076 …`);
  `ExposedRecipeRepositoryTest` ergänzt: Summary mit/ohne `imageId`; Plan-Repository: Gericht aus Rezept mit Bild hat
  `recipe.imageId` (`REQ-MEAL-073 …`).

### Task 5: Service mit Rechteprüfung
- **ACTION**: `recipe/RecipeImageService.kt`.
- **IMPLEMENT**:
  ```kotlin
  class RecipeImageService(private val images: RecipeImageRepository, private val clock: Clock, private val newId: () -> String = { UUID.randomUUID().toString() }) {
      suspend fun get(recipeId: RecipeId): RecipeImage = images.find(recipeId) ?: throw AppException.NotFound(IMAGE_NOT_FOUND)
      suspend fun save(actor: Actor, recipeId: RecipeId, bytes: ByteArray): RecipeImageId  // requireParent-Logik: !actor.isParent → Forbidden
      suspend fun delete(actor: Actor, recipeId: RecipeId)
  }
  ```
  Reihenfolge der Prüfungen: 403 (Kind) → 400 (Inhalt) → 404 (Rezept). Meldungen „Kein Bild vorhanden“, „Rezept nicht
  gefunden“, Forbidden-Default „Nur für Eltern“. Log `Recipe image saved: recipe={} image={} bytes={}` /
  `Recipe image deleted: recipe={} by={}`.
- **MIRROR**: SERVICE_PATTERN; Rechte wie `RecipeNoteService.delete` (`actor.isParent`).
- **VALIDATE**: `RecipeImageServiceTest` mit `InMemoryRecipeImageRepository` (Fake mit `knownRecipes`-Set):
  `REQ-MEAL-076 parent sets and replaces image with new id`, `REQ-MEAL-076 child cannot set or delete image`,
  `REQ-MEAL-077 oversized or non-jpeg image is rejected and old image stays`, `REQ-MEAL-076 delete twice is fine`,
  `unknown recipe returns not found`.

### Task 6: Routen
- **ACTION**: `web/RecipeImageRoutes.kt`, Mapper ergänzen.
- **IMPLEMENT**:
  - `GET`: `call.principalOrThrow()`; Bild holen; Header `Cache-Control: private, max-age=31536000, immutable`,
    `ETag: "<imageId>"`, `X-Content-Type-Options: nosniff`; `call.respondBytes(image.content, ContentType.Image.JPEG)`.
    Optional: `If-None-Match` == ETag → `304` (klein, aber nur wenn trivial; sonst weglassen — Cache-Key reicht).
  - `PUT`: `actor = call.principalOrThrow().toActor()`; Content-Type muss `image/jpeg` sein, sonst Validation
    („Nur JPEG-Bilder“); Body begrenzt lesen:
    `call.receiveChannel().readRemaining(RECIPE_IMAGE_BYTES_MAX + 1L).readByteArray()` — mehr als Max → Validation.
    Antwort `RecipeImageResponse(success = true, data = RecipeImage(imageId = id.value))` (API-Modell per Alias).
  - `DELETE`: `call.respond(HttpStatusCode.NoContent)`.
  - Mapper: `RecipeSummary.toApi()` / `Recipe.toApi(notes)` mit `imageId = imageId?.value`;
    `Dish.toApi()` mit `recipeImageId = recipe?.imageId?.value`.
  - GET-Route in `rateLimit(RateLimitName(RECIPE_IMAGE_RATE_LIMIT)) { … }` legen (Konstante in `core` oder `meals.web`,
    vom App-Modul referenziert — gleiches Vorgehen wie `PAIRING_RATE_LIMIT`, dort nachsehen, wo es definiert ist).
- **GOTCHA**: Kontrolle, dass `ContentNegotiation` den `PUT` mit `image/jpeg` nicht abweist (kein `receive<T>()`
  benutzen). Kein Logging des Bodys. `readRemaining`-Import aus `io.ktor.utils.io` (Ktor 3, kotlinx-io `Source`).
- **VALIDATE**: `./gradlew :meals:compileKotlin`.

### Task 7: Rate-Limit
- **ACTION**: `AppConfig.kt` `RateLimits.recipeImagesPerMinute = DEFAULT_RECIPE_IMAGES_PER_MINUTE (600)`;
  `RateLimiting.kt`: `register(RateLimitName(RECIPE_IMAGE_RATE_LIMIT)) { rateLimiter(limit = …, 1.minutes); requestKey
  { it.request.origin.remoteHost } }` und im `global { requestWeight { call, _ -> if (call.isRecipeImageRead()) 0 else 1 } }`.
  `isRecipeImageRead`: `GET` und Pfad passt auf `/api/v1/meals/recipes/<uuid>/image`.
- **GOTCHA**: API von `requestWeight` gegen Ktor 3.6 prüfen. Gibt es sie nicht, Alternative im Plan-Bericht
  dokumentieren (z. B. globales Limit per Key-Funktion trennen) — Ziel: 60 Bildabrufe in einer Minute erzeugen kein 429.
  Optional Env `FP_RATE_LIMIT_RECIPE_IMAGES` wie bestehende Limits, falls `AppConfig` Env-Overrides für Limits liest.
- **VALIDATE**: API-Test `REQ-MEAL-080 many image reads do not hit the global rate limit` mit kleiner Testkonfiguration
  (z. B. global 5/min, Bilder 50/min): 10 Bild-GETs → alle 200, danach normale Anfragen noch möglich.

### Task 8: Verdrahtung
- **ACTION**: `MealsModule.kt`: `single<RecipeImageRepository> { ExposedRecipeImageRepository(get()) }`,
  `single { RecipeImageService(get(), clock) }`; `Application.kt`: `recipeImageRoutes(get<RecipeImageService>())`
  neben `recipeNoteRoutes`.
- **VALIDATE**: `./gradlew :app:compileKotlin`.

### Task 9: Integrationstests
- **ACTION**: `backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeImageApiTest.kt`.
- **IMPLEMENT**: Helfer `uploadImage(token, recipeId, bytes, contentType = ContentType.Image.JPEG)` per
  `client.request { method = Put; bearerAuth; contentType; setBody(bytes) }` (eigener Helfer, da `call` nur JSON kann);
  für JSON-Antworten anschließend `contract.assertValid(...)` mit `requestBody = null` aufrufen, Bild-Antworten nicht
  per Vertragsvalidator prüfen (Body als Text). Testbild: Bytes aus `byteArrayOf(0xFF, 0xD8, 0xFF, 0xE0) + ByteArray(1000)`.
  Tests:
  - `REQ-MEAL-076 parent uploads image and everyone can read it` (Kind-GET → 200, `image/jpeg`, gleiche Bytes,
    `Cache-Control` enthält `immutable`).
  - `REQ-MEAL-076 replacing changes imageId in recipe and list` (GET Rezept + Liste zeigen neue ID).
  - `REQ-MEAL-076 child cannot upload or delete` (403, Bild bleibt).
  - `REQ-MEAL-077 oversized, empty, png and wrong content type are rejected` (400, Bild bleibt).
  - `REQ-MEAL-076 delete removes image and is idempotent` (204, 204, GET → 404, `imageId == null`).
  - `REQ-MEAL-073 dish from recipe carries recipeImageId` (Gericht mit `recipeId` planen, Wochenplan-GET).
  - `REQ-MEAL-073 deleting the recipe removes its image` (GET Bild → 404).
  - `unknown recipe returns 404`, `unauthenticated requests are rejected` (401).
  - Rate-Limit-Test aus Task 7.
- **MIRROR**: TEST_STRUCTURE (`MealsRecipeNoteApiTest`).
- **VALIDATE**: `./gradlew :app:test --tests '*MealsRecipeImageApiTest*' --tests '*MealsRecipeApiTest*' --tests '*MealsPlanApiTest*'`.

### Task 10: Vertrag in der App bauen
- **ACTION**: `cd android && ./gradlew :core:api:assemble` — generierter Client baut. Wenn `image/jpeg`-Operationen
  unbrauchbare Signaturen bekommen, im Bericht festhalten (10b umgeht es mit eigener Retrofit-Schnittstelle);
  App-Code wird hier **nicht** geändert.

### Task 11: Dokumentation (V-Modell) und Betrieb
- **ACTION**:
  - `docs/03-design/meals.md`: Abschnitt „## Rezeptbilder (Phase 10a)“ — Begriffe (`RecipeImage`, `imageId`),
    Regeln (JPEG-Signatur, ≤ 1 MB, nur Eltern schreiben, Prüfreihenfolge 403 → 400 → 404, DELETE idempotent, Bild am
    Rezept, Rezept löschen löscht Bild, keine BLOBs in Listen), Tabelle, Cache-Header, Rate-Limit, Testklassen.
  - `docs/04-verification/traceability.md`: Zeilen REQ-MEAL-070–080 anlegen (Muster Z. 30–35); Server-Anteil
    eintragen, Rest „App: Phase 10b/10c“.
  - `deploy/README.md` „Betrieb“: Bilder liegen in der SQLite-DB und sind in `data/backups/` enthalten (ADR-0020).
  - `docs/01-requirements/meals.prd.md`: Phase 10 → `in-progress`, 10a „umgesetzt (Bericht: …)“; Plan nach
    `.claude/PRPs/plans/completed/` verschieben.
- **VALIDATE**: Links zeigen auf existierende Dateien.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `validatedJpeg` | leer | Validation „Bild fehlt“ | ja |
| `validatedJpeg` | 1 048 577 Bytes JPEG | Validation | ja |
| `validatedJpeg` | PNG-Signatur `89 50 4E 47` | Validation „Nur JPEG-Bilder“ | ja |
| `RecipeImageService.save` | Kind | Forbidden | ja |
| `RecipeImageService.save` | Elternteil, zweimal | zwei verschiedene IDs, `find` liefert die zweite | |
| `RecipeImageService.delete` | ohne Bild | kein Fehler | ja |
| Repository | Rezept löschen | Bild weg | |
| Summaries | Rezepte mit/ohne Bild | `imageId` gesetzt/null, kein BLOB gelesen | |

### Edge Cases Checklist
- [x] Leerer Body
- [x] Body > 1 MB (begrenztes Lesen, kein OOM)
- [x] Falscher Content-Type / falsche Signatur
- [x] Gleichzeitiges Ersetzen (Upsert, letzter gewinnt)
- [x] Kind → 403
- [x] Rezept unbekannt → 404, Rezept gelöscht → Bild weg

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
EXPECT: alle grün, inkl. `RecipeImageServiceTest`, `ExposedRecipeImageRepositoryTest`

### Full Test Suite
```bash
cd backend && ./gradlew check koverVerify
```
EXPECT: keine Regressionen, Coverage ≥ 80 %

### Database Validation
```bash
find backend -path '*/src/main/resources/db/migration/V*' | sort -V
```
EXPECT: genau eine Migration mit der neuen Nummer.

### Android-Kompatibilität des Vertrags
```bash
cd android && ./gradlew :core:api:assemble
```
EXPECT: baut; neue Felder sind nullable (`ignoreUnknownKeys = true` in `NetworkModule.kt` hält alte Apps kompatibel).

### Manual Validation
- [ ] `FP_SETUP_TOKEN=local-setup-token-123 ./gradlew :app:run`, dann per `curl` mit Eltern-/Kind-Token:
      `curl -k -X PUT -H 'Content-Type: image/jpeg' --data-binary @test.jpg …/recipes/<id>/image` → 200;
      GET als Kind → Bild; PUT als Kind → 403; DELETE → 204; Rezeptliste zeigt `imageId`.
- [ ] Nach Deploy: `ls -lh data/family-planner.db` wächst um die Bildgrößen; Backup vor der Migration liegt in `data/backups/`.

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt, Vertrag zuerst
- [ ] Alle Validierungsbefehle grün
- [ ] Tests mit REQ-ID im Namen
- [ ] Kein Bild-BLOB in Listen-/Plan-Abfragen
- [ ] Kind kann über die API kein Bild setzen/löschen

## Completion Checklist
- [ ] Muster aus Notizen (Routen-Datei, Service, Repository, Outcome-Enum) übernommen
- [ ] Fehler über `AppException`, deutsche Meldungen
- [ ] Logging nur mit IDs/Größen
- [ ] Konstanten statt magischer Zahlen (1 MB, 600/min, max-age)
- [ ] Doku (Design, Traceability, deploy/README, PRD) aktualisiert

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| `requestWeight` gibt es in Ktor 3.6 nicht wie erwartet | M | M | Doku prüfen; Alternative im Bericht; Test sichert Ziel ab |
| OpenAPI-Generator erzeugt für `image/jpeg` unpassenden Code | M | L | Server nutzt nur Modelle; App nutzt notfalls eigene Retrofit-Methode (10b) |
| Unbegrenztes Einlesen des Bodys | L | H | `readRemaining(max + 1)` und Test mit 1 MB + 1 Byte |
| Liste lädt BLOBs mit | M | M | Explizite Spaltenauswahl; Review |

## Notes
- Die `imageId` ist bewusst eine neue UUID je Upload (nicht der Hash), damit „Ersetzen mit identischem Bild“ trotzdem
  sicher neu geladen wird und der Server nichts hashen muss.
- 10b und 10c dürfen erst starten, wenn `api/openapi.yaml` aus 10a gemergt ist.
