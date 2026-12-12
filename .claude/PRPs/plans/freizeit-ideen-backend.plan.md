# Plan: Ideen & Mitreden – Backend/API (LEIS Phase 1a)

## Summary
Neues Feature-Modul `leisure` (Backend) mit Freizeit-Ideen: Alle Familienmitglieder legen Ideen an; Ideen der Eltern sind
sofort für alle sichtbar, Ideen der Kinder warten auf Freigabe durch die Eltern (freigeben oder mit Begründung ablehnen).
Sichtbare Ideen kann jedes Mitglied mit einem 👍 unterstützen; die Liste sortiert sich danach und zeigt, wer 👍 gegeben hat.
Bearbeiten/Löschen nach Autor- und Rollenregeln. Die App folgt in Phase 1b (inkl. Hinweise REQ-LEIS-006 und Navigations-ADR).

## User Story
Als Kind möchte ich Freizeitideen vorschlagen und Ideen anderer mit 👍 unterstützen, damit meine Eltern wissen, worauf ich
Lust habe; als Elternteil möchte ich Ideen der Kinder vor der Veröffentlichung prüfen und selbst Ideen einbringen.

## Problem → Solution
Es gibt keinen Ort, an dem die Familie Freizeitideen sammelt und zeigt, was ihr gefällt → Modul `leisure` mit Ideen,
Freigabe-Workflow und 👍, über die REST-API nutzbar.

## Metadata
- **Complexity**: Large (neues Gradle-Modul, ≈ 25 Dateien, folgt durchgehend bestehenden Mustern)
- **Source PRD**: `docs/01-requirements/leisure.prd.md`
- **PRD Phase**: 1 „Ideen & Mitreden“ → Teil 1a Backend/API (1b App folgt)
- **Requirements**: REQ-LEIS-001, -002, -003, -004 (Server-Anteil), -005; REQ-LEIS-006 nur Datenbasis (Hinweise baut 1b)
- **Estimated Files**: ≈ 19 neu, ≈ 9 geändert

---

## UX Design

N/A — Backend/API. Ideenliste, Formular, Freigabe-Bereich und Hinweise baut Phase 1b auf diesen Endpunkten.

### Interaction Changes (API)
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| `GET /api/v1/leisure/ideas` | – | Sichtbare Ideen (alle Rollen) | freigegebene nach 👍; Kind sieht zusätzlich eigene wartende/abgelehnte, Eltern alle |
| `POST /api/v1/leisure/ideas` | – | Idee anlegen (alle) | 201; Eltern → `APPROVED`, Kind → `PENDING` |
| `GET /api/v1/leisure/ideas/{ideaId}` | – | Eine Idee | für den Aufrufer unsichtbar → 404 |
| `PUT /api/v1/leisure/ideas/{ideaId}` | – | Idee ändern | Eltern: jede; Kind: eigene wartende/abgelehnte (abgelehnt → wieder `PENDING`) |
| `DELETE /api/v1/leisure/ideas/{ideaId}` | – | Idee löschen | Autor oder Eltern; 204; 👍 werden mitgelöscht |
| `POST /api/v1/leisure/ideas/{ideaId}/approval` | – | Freigeben (Eltern) | nur aus `PENDING`, sonst 409 |
| `POST /api/v1/leisure/ideas/{ideaId}/rejection` | – | Ablehnen mit Begründung (Eltern) | Pflicht-Body, nur aus `PENDING` |
| `PUT /api/v1/leisure/ideas/{ideaId}/votes/mine` | – | 👍 geben (alle) | idempotent; nur `APPROVED`, sonst 409 |
| `DELETE /api/v1/leisure/ideas/{ideaId}/votes/mine` | – | 👍 zurücknehmen | idempotent |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/01-requirements/leisure.prd.md` | „Fachliche Regeln“ + REQ-LEIS-001–006 | Regeln, Rechte, Abnahmekriterien |
| P0 | `docs/02-architecture/adr/0010-backend-feature-modules.md` | all | Konventionen für ein **neues** Feature-Modul (Gradle, Koin, Pfade, Migrationen, Präfix) |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/catalog/` (`CatalogTask.kt`, `CatalogService.kt`) | all | Validierung, Service-Stil, 404/409 |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/persistence/ExposedCatalogRepository.kt` + `TasksTables.kt` | all | Exposed-v1-DSL, bedingtes `update`, Tabellen-Objekte |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNoteService.kt` + `web/RecipeNoteRoutes.kt` | all | Autor = Token-Mitglied, `…/mine`-Routen, Eltern dürfen Fremdes löschen |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/persistence/ExposedTaskCardRepository.kt` | 77–119 | Bedingter Statuswechsel `UPDATE … WHERE status IN`, `TransitionOutcome` |
| P1 | `backend/gamification/src/main/kotlin/de/familyplanner/gamification/rewards/RedemptionService.kt` | all | Freigabe/Ablehnung mit Pflicht-Begründung, Konflikt bei doppelter Entscheidung |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeRules.kt` | 1–55 | `validatedSourceUrl` → wird nach `core` verschoben (Task 3) |
| P1 | `backend/tasks/src/test/kotlin/de/familyplanner/tasks/fakes/TasksFixture.kt` + `InMemoryTaskRepositories.kt` | all | Fixture- und Fake-Stil |
| P1 | `backend/tasks/src/test/kotlin/de/familyplanner/tasks/persistence/ExposedCatalogRepositoryTest.kt` | all | Integrationstest mit `@TempDir` + `DatabaseFactory.create` |
| P1 | `backend/app/src/test/kotlin/de/familyplanner/app/ApiTestSupport.kt` + `MealsRecipeNoteApiTest.kt` | all | `call(...)` mit Vertragsprüfung, `setupFamilyWithChild`, `addPairedChild`, `memberIdOf` |
| P2 | `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | 100–135 | Koin-Module + Routen verdrahten |
| P2 | `backend/app/build.gradle.kts`, `backend/settings.gradle.kts`, `backend/tasks/build.gradle.kts` | all | Modul einbinden, Kover-Aggregation |
| P2 | `api/openapi.yaml` | 10–17 (Tags), 823–900 (Katalog-Pfade), 1554–1610 (Parameter), 2436–2560 (Schemas/Envelopes) | Stil für Pfade, Parameter, Schemas, Envelope |

## External Documentation

No external research needed — feature uses established internal patterns (Ktor, Exposed v1 DSL, Flyway, Koin wie in `tasks`/`gamification`/`meals`).

---

## Patterns to Mirror

### NAMING_CONVENTION / VALIDATION
```kotlin
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/catalog/CatalogTask.kt:6-44
const val TASK_TITLE_MAX = 40
const val TASK_EMOJI_MAX = 16

@JvmInline
value class CatalogTaskId(
    val value: String,
)

/** Trims the title, turns a blank emoji into `null` and checks all limits. */
fun validated(input: CatalogTaskInput): CatalogTaskInput {
    val title = validatedName(input.title, "Titel", TASK_TITLE_MAX)
    val emoji = input.emoji?.trim()?.takeIf { it.isNotEmpty() }
    if (emoji != null && emoji.length > TASK_EMOJI_MAX) throw AppException.Validation("Symbol ist zu lang")
    ...
}
```
Pakete nach Fachbegriff: `de.familyplanner.leisure.idea` (Domäne, Repository-Interface, Service),
`…leisure.persistence`, `…leisure.web`. Englische Code-Namen, deutsche Fehlermeldungen.

### ACTOR (jedes Modul hat ein eigenes)
```kotlin
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/board/TaskCard.kt:23-29
/** Who performs a write. */
data class Actor(
    val id: MemberId,
    val role: Role,
) {
    val isParent: Boolean get() = role == Role.PARENT
}
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/web/TaskApiMappers.kt:14
fun DevicePrincipal.toActor() = Actor(memberId, role)
```

### ERROR_HANDLING
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeNoteService.kt:38-47
if (author != actor.id && !actor.isParent) throw AppException.Forbidden(FOREIGN_NOTE_FORBIDDEN)
if (notes.delete(recipeId, author) == RecipeNoteOutcome.RECIPE_NOT_FOUND) throw AppException.NotFound(RECIPE_NOT_FOUND)
log.info("Recipe note deleted: recipe={} member={} by={}", recipeId.value, author.value, actor.id.value)
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/catalog/CatalogService.kt:32-34
val existing = catalog.findById(id) ?: throw AppException.NotFound(TASK_NOT_FOUND)
if (existing.archived || !catalog.update(task, clock.instant())) throw AppException.Conflict(ARCHIVED)
```
`AppException.Validation` → 400, `Forbidden` → 403 (Standardtext „Nur für Eltern“), `NotFound` → 404, `Conflict` → 409
(`core/error/AppException.kt`; Mapping in `app/plugins/StatusPages.kt`).
**Reihenfolge in diesem Modul:** Rolle (403, nur für reine Eltern-Aktionen) → Eingabe (400) → Existenz **und Sichtbarkeit**
(404: eine für den Aufrufer unsichtbare Idee gilt als nicht vorhanden, damit Kinder fremde wartende/abgelehnte Ideen nicht
erraten) → Recht an der Idee (403) → Zustand (409).

### LOGGING_PATTERN
```kotlin
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/catalog/CatalogService.kt:15,24
private val log = LoggerFactory.getLogger(CatalogService::class.java)
log.info("Catalog task created: {}", task.id.value)
```
Je schreibender Aktion eine `info`-Zeile mit IDs, **ohne** Freitext (keine Titel, Notizen, Links, Begründungen).

### REPOSITORY_PATTERN (bedingter Wechsel)
```kotlin
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/persistence/ExposedTaskCardRepository.kt:77-109
dbQuery(db) {
    val changed =
        TaskCardsTable.update(
            { (TaskCardsTable.id eq id.value) and (TaskCardsTable.status inList transition.from().map { it.name }) },
        ) { ... }
    if (changed == 0) return@dbQuery if (row(id) != null) TransitionOutcome.WRONG_STATUS else TransitionOutcome.NOT_FOUND
    ...
    TransitionOutcome.CHANGED
}
```
`dbQuery` (`core/persistence/Transactions.kt`) öffnet genau eine Transaktion; Pool-Größe 1 + `SERIALIZABLE`
(`DatabaseFactory`) serialisiert alle Transaktionen → bedingte `UPDATE`s sind race-frei (Freigabe vs. Kind ändert).

### ROUTE_PATTERN
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/web/RecipeNoteRoutes.kt:20-39
fun Route.recipeNoteRoutes(notes: RecipeNoteService) {
    authenticate(AUTH_DEVICE) {
        put("/api/v1/meals/recipes/{recipeId}/notes/mine") {
            val actor = call.principalOrThrow().toActor()
            val text = call.receive<SaveRecipeNoteRequest>().text
            call.respondNotes(notes.saveOwn(actor, call.recipeId(), text))
        }
        ...
    }
}
private suspend fun ApplicationCall.respondNotes(notes: List<RecipeNote>) =
    respond(RecipeNotesResponse(success = true, data = notes.toApiNotes()))
```
Pfad-IDs immer über `call.uuidParameter("ideaId")` (`core/auth/RoleGuard.kt`, ungültige UUID → 400 vor DB-Zugriff).

### TEST_STRUCTURE
```kotlin
// SOURCE: backend/tasks/src/test/kotlin/de/familyplanner/tasks/fakes/TasksFixture.kt
class TasksFixture(start: Instant = Instant.parse("2026-10-24T10:00:00Z")) {
    val clock = MutableClock(start)
    val members = InMemoryMemberRepository()
    val catalog = CatalogService(catalogRepository, clock) { "catalog-${++nextCatalogId}" }
    suspend fun parent(): Actor = Actor(members.create(aMember(role = Role.PARENT)).id, Role.PARENT)
    suspend fun child(name: String = "Kind-${++nextChild}"): Actor = Actor(members.create(aMember(name = name, role = Role.CHILD)).id, Role.CHILD)
}
// SOURCE: backend/tasks/src/test/kotlin/de/familyplanner/tasks/persistence/ExposedCatalogRepositoryTest.kt:18-28
@TempDir lateinit var dir: Path
@BeforeTest fun setUp() { repository = ExposedCatalogRepository(DatabaseFactory.create(dir.resolve("t.db"), MutableClock(now))) }
// SOURCE: backend/app/src/test/kotlin/de/familyplanner/app/MealsRecipeNoteApiTest.kt:24-60
private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }
val family = setupFamilyWithChild()
client.call(HttpMethod.Get, "$RECIPES/$id", family.childToken)   // validiert Request + Response gegen openapi.yaml
```
Testnamen mit REQ-ID: `` `REQ-LEIS-001 parent idea is visible to everyone at once`() `` (CLAUDE.md).

---

## Design Decisions (in dieser Phase getroffen)

| Thema | Entscheidung | Begründung |
|---|---|---|
| Modul | neues Gradle-Modul `backend/leisure`, Paket `de.familyplanner.leisure`, Tag `leisure`, Pfade `/api/v1/leisure/…`, Tabellen-Präfix `leisure_` | ADR-0010; Kalender (Phase 2) wird ein eigenes Modul `calendar` |
| Titel / Symbol | Titel 1–40 Zeichen; Symbol **Pflicht**, 1–16 Zeichen nach Trim | PRD: Titel + Symbol Pflicht; Grenzen wie Katalogaufgaben/Belohnungen |
| Notiz | optional, ≤ 500 Zeichen nach Trim, leer → `null` | PRD |
| Link | optional, ≤ 500, nur `http`/`https` mit Host, leer → `null`; Prüfung als `validatedHttpUrl` nach `core` verschoben und von `meals` mitgenutzt | DRY: dieselbe Regel wie `validatedSourceUrl`; Feature-Module dürfen sich nicht kennen |
| Ort / Kosten / Dauer | optionale Enums `IdeaSetting {INDOOR, OUTDOOR, EITHER}`, `IdeaCost {FREE, LOW, HIGH}` (kostenlos/€/€€), `IdeaDuration {SHORT, HALF_DAY, FULL_DAY, WEEKEND}` (1–2 h/halber Tag/ganzer Tag/Wochenende) | PRD-Angaben; feste Werte sind filterbar |
| Status | `PENDING`, `APPROVED`, `REJECTED`; Eltern-Idee entsteht `APPROVED`, Kind-Idee `PENDING` | PRD „Sichtbarkeit“ |
| Sichtbarkeit | `APPROVED` → alle; `PENDING`/`REJECTED` → Autor und Eltern; unsichtbar ⇒ 404 | PRD; kein Erraten fremder Ideen |
| Freigeben / Ablehnen | nur Eltern, nur aus `PENDING` (bedingtes `UPDATE`), sonst 409 „Die Idee ist bereits entschieden“; Ablehnung mit Pflicht-Begründung 1–200 | REQ-LEIS-002; Muster Einlösung/Abnahme |
| Ändern (Eltern) | jede Idee in jedem Status; Status bleibt | REQ-LEIS-003 Kriterium 3 |
| Ändern (Kind) | nur eigene Idee in `PENDING`/`REJECTED` (bedingtes `UPDATE … WHERE author = ? AND status IN (…)`); `REJECTED` → `PENDING`, Begründung und Entscheidung werden geleert; eigene `APPROVED` → 409 „Freigegebene Ideen ändern nur Eltern“; fremde (sichtbare) → 403 | REQ-LEIS-003; race-frei gegen gleichzeitige Freigabe |
| Löschen | Autor oder Eltern, in jedem Status; 👍 per `ON DELETE CASCADE`; fremde sichtbare Idee als Kind → 403 | REQ-LEIS-003. Kriterium „eingeplanter Termin → 409“ kommt mit Phase 2 (es gibt noch keine Termine) |
| 👍 | Tabelle `leisure_idea_votes` (PK `idea_id, member_id`); geben/zurücknehmen idempotent über `…/votes/mine`; nur `APPROVED`, sonst 409 „Nur freigegebene Ideen können unterstützt werden“; Antwort = aktuelle Idee | REQ-LEIS-005; Muster `notes/mine` |
| 👍 im Modell | `voterIds` (Liste der Mitglieds-IDs, nach Zeitpunkt der Stimme); Anzahl = Größe | PRD: alle sehen, wer 👍 gegeben hat; Namen löst die App über die Mitgliederliste auf |
| Sortierung | `APPROVED` zuerst nach Anzahl 👍 absteigend, dann `createdAt` absteigend, dann `id`; danach `PENDING`, dann `REJECTED` (je neueste zuerst) | PRD; App gruppiert „Warten auf Freigabe“ nach `status` |
| Filter | **in der App** (Phase 1b), kein Query-Parameter | Fünf Nutzer, wenige Dutzend Ideen; KISS |
| Hinweise (REQ-LEIS-006) | kein Push im Backend; App gleicht `GET /ideas` ab (Eltern: neue `PENDING`; Kind: Statuswechsel eigener Ideen über `status`, `decidedAt`) | ADR-0013-Muster wie Belohnungen |
| Punkte | keine (PRD) | keine Ereignisse an `gamification`, keine Outbox-Einträge in dieser Phase |

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | Version 0.12.0 → 0.13.0; Tag `leisure`, Pfade, Parameter, Schemas (API-first, ADR-0004) |
| `backend/settings.gradle.kts` | UPDATE | `":leisure"` aufnehmen |
| `backend/leisure/build.gradle.kts` | CREATE | wie `backend/tasks/build.gradle.kts` |
| `backend/app/build.gradle.kts` | UPDATE | `implementation(project(":leisure"))`, `kover(project(":leisure"))` |
| `backend/core/src/main/kotlin/de/familyplanner/core/error/Validation.kt` | UPDATE | `validatedHttpUrl(value, max, message)` |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/recipe/RecipeRules.kt` | UPDATE | `validatedSourceUrl` delegiert an `validatedHttpUrl` (Verhalten unverändert) |
| `backend/core/src/test/kotlin/de/familyplanner/core/error/ValidationTest.kt` | CREATE | Tests für `validatedHttpUrl` |
| `backend/leisure/src/main/resources/db/migration/V17__leisure_ideas.sql` | CREATE | Tabellen `leisure_ideas`, `leisure_idea_votes` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/LeisureModule.kt` | CREATE | Koin `leisureModule(clock)` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/Idea.kt` | CREATE | IDs, Enums, `Idea`, `IdeaInput`, Grenzen, `validated`, `isVisibleTo`, `byPopularity` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/Actor.kt` | CREATE | `Actor` des Moduls |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaRepository.kt` | CREATE | Interface + `IdeaChange`-Outcome |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaService.kt` | CREATE | Anlegen, Liste, Detail, Ändern, Löschen (REQ-LEIS-001/003/004) |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaReviewService.kt` | CREATE | Freigeben, Ablehnen (REQ-LEIS-002) |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaVoteService.kt` | CREATE | 👍 geben/zurücknehmen (REQ-LEIS-005) |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/LeisureTables.kt` | CREATE | Exposed-Tabellen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedIdeaRepository.kt` | CREATE | Persistenz inkl. bedingter Wechsel und 👍 |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/IdeaRoutes.kt` | CREATE | Routen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/IdeaApiMappers.kt` | CREATE | `toActor`, Domäne ↔ API |
| `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | UPDATE | `leisureModule(clock)` + `ideaRoutes(...)` |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/InMemoryIdeaRepository.kt` | CREATE | Fake |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/LeisureFixture.kt` | CREATE | Fixture |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/idea/IdeaTest.kt` | CREATE | Validierung, Sichtbarkeit, Sortierung |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/idea/IdeaServiceTest.kt` | CREATE | REQ-LEIS-001/003/004 |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/idea/IdeaReviewServiceTest.kt` | CREATE | REQ-LEIS-002 |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/idea/IdeaVoteServiceTest.kt` | CREATE | REQ-LEIS-005 |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/persistence/ExposedIdeaRepositoryTest.kt` | CREATE | Integration |
| `backend/app/src/test/kotlin/de/familyplanner/app/LeisureIdeasApiTest.kt` | CREATE | API inkl. Vertragsprüfung |
| `docs/03-design/leisure.md` | CREATE | Moduldesign |
| `docs/04-verification/traceability.md` | UPDATE | Zeilen REQ-LEIS-001–006 |
| `docs/01-requirements/leisure.prd.md` | UPDATE | Phase 1: Status/Plan-Spalte |

## NOT Building

- App-Bildschirme, Filter-UI, Hinweise/Benachrichtigungen, lokaler Stand, Navigations-ADR (Phase 1b)
- Termine, Einplanen, „Idee mit Termin nicht löschbar“ (Phase 2), Kalender-Modul
- Tagebuch, Zurücksetzen der 👍 nach „erledigt“ (Phase 3)
- Punkte jeder Art; Domänenereignisse/Outbox-Einträge
- Server-seitige Filter-/Such-Parameter, Paging (Datenmenge klein)
- Rückgängigmachen einer Freigabe/Ablehnung; Kommentare/Chat zu Ideen; mehrere 👍 je Person oder Rangfolgen
- Bilder an Ideen

---

## Step-by-Step Tasks

### Task 1: OpenAPI-Vertrag (API-first)
- **ACTION**: `api/openapi.yaml` erweitern, `info.version` → `0.13.0`, Tag `leisure` nach `gamification` einfügen.
- **IMPLEMENT**:
  - Parameter (unter `components.parameters`): `IdeaId` (`ideaId`, path, required, `uuid`).
  - Schemas:
    - `IdeaStatus` enum `[PENDING, APPROVED, REJECTED]`
    - `IdeaSetting` enum `[INDOOR, OUTDOOR, EITHER]`, `IdeaCost` enum `[FREE, LOW, HIGH]`, `IdeaDuration` enum `[SHORT, HALF_DAY, FULL_DAY, WEEKEND]` – jeweils mit `description` der deutschen Bedeutung
    - `Idea` `{id uuid, title 1–40, emoji 1–16, note? nullable maxLength 500, link? nullable maxLength 500, setting? allOf IdeaSetting nullable, cost? …, duration? …, status IdeaStatus, rejectionReason? nullable maxLength 200, authorId uuid, voterIds array of uuid, createdAt date-time, updatedAt date-time, decidedAt? date-time nullable}` – required `id,title,emoji,status,authorId,voterIds,createdAt,updatedAt`; `description` an `voterIds`: „Mitglieder mit 👍, älteste Stimme zuerst“
    - `IdeaInput` `{title 1–40, emoji 1–16, note? nullable maxLength 500, link? nullable maxLength 500, setting?, cost?, duration?}` – required `title,emoji`; `description`: „Ändern ersetzt alle Felder; fehlende optionale Felder werden geleert.“
    - `RejectIdeaRequest` `{reason 1–200}` – required `reason`
    - Envelopes wie `CatalogTaskResponse`/`CatalogTaskListResponse`: `IdeaResponse`, `IdeaListResponse` (Liste heißt `data`)
  - Pfade (Tag `leisure`, alle mit `'401'`, `'429'`):
    - `/api/v1/leisure/ideas`: `get` `listIdeas` → 200 `IdeaListResponse` (description: Sichtbarkeit + Sortierung aus „Design Decisions“); `post` `createIdea` (Body `IdeaInput`) → 201 `IdeaResponse` (400)
    - `/api/v1/leisure/ideas/{ideaId}`: `get` `getIdea` → 200 (400, 404); `put` `updateIdea` → 200 (400, 403, 404, 409); `delete` `deleteIdea` → 204 (400, 403, 404)
    - `/api/v1/leisure/ideas/{ideaId}/approval`: `post` `approveIdea` (Eltern, kein Body) → 200 `IdeaResponse` (400, 403, 404, 409)
    - `/api/v1/leisure/ideas/{ideaId}/rejection`: `post` `rejectIdea` (Eltern, Body `RejectIdeaRequest` required) → 200 (400, 403, 404, 409)
    - `/api/v1/leisure/ideas/{ideaId}/votes/mine`: `put` `voteIdea` (kein Body) → 200 `IdeaResponse` (400, 404, 409); `delete` `unvoteIdea` → 200 `IdeaResponse` (400, 404)
- **MIRROR**: Pfade `/api/v1/tasks/catalog*` (Zeilen 823–900), `RejectTaskRequest`, `CatalogTask*`-Schemas, Recipe-Notes-Pfade `…/notes/mine`.
- **GOTCHA**:
  - Liste im Envelope heißt `data` (Array) — nie `entries` (Generator benennt sonst um, siehe `docs/03-design/gamification.md`).
  - Optionale Enums als `allOf: [$ref] + nullable: true` (wie `data`-Felder der Envelopes), sonst erzeugt der Generator kein nullbares Feld.
  - Der Android-Client generiert aus derselben Datei → `cd android && ./gradlew assembleDebug` muss grün bleiben.
- **VALIDATE**: `cd backend && ./gradlew :app:compileKotlin` (generierte Klassen `Idea`, `IdeaInput`, `IdeaStatus`, `IdeaSetting`, `IdeaCost`, `IdeaDuration`, `RejectIdeaRequest`, `IdeaResponse`, `IdeaListResponse` vorhanden).

### Task 2: Gradle-Modul anlegen
- **ACTION**: `backend/leisure/build.gradle.kts` (Kopie von `backend/tasks/build.gradle.kts`), `settings.gradle.kts` → `include(":api-contract", ":core", ":meals", ":tasks", ":gamification", ":leisure", ":app")`, `app/build.gradle.kts` → `implementation(project(":leisure"))` und `kover(project(":leisure"))`.
- **IMPLEMENT**:
```kotlin
plugins {
    id("familyplanner.kotlin-jvm")
}

dependencies {
    implementation(project(":core"))
    implementation(libs.koin.ktor)
    implementation(libs.logback)

    testImplementation(testFixtures(project(":core")))
}
```
- **GOTCHA**: API-Modelle (`de.familyplanner.api.model.*`) kommen über `core` (`api(project(":api-contract"))`) – keine eigene Abhängigkeit nötig. Keine Abhängigkeit auf andere Feature-Module (ADR-0001).
- **VALIDATE**: `cd backend && ./gradlew :leisure:compileKotlin`.

### Task 3: `validatedHttpUrl` nach `core` verschieben (DRY)
- **ACTION**: In `core/error/Validation.kt` ergänzen, `meals/recipe/RecipeRules.kt` darauf umstellen, Test in `core`.
- **IMPLEMENT**:
```kotlin
/** Trims [value]; blank → null. Otherwise requires ≤ [max] chars and an http(s) URL with host; fails with [message]. */
fun validatedHttpUrl(value: String?, max: Int, message: String): String? {
    val url = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (url.length > max) throw AppException.Validation(message)
    val uri = runCatching { URI(url) }.getOrNull()
    val valid = uri != null && uri.scheme?.lowercase(Locale.ROOT) in setOf("http", "https") && !uri.host.isNullOrEmpty()
    if (!valid) throw AppException.Validation(message)
    return url
}
// RecipeRules.kt
fun validatedSourceUrl(value: String?): String? = validatedHttpUrl(value, SOURCE_URL_MAX, INVALID_SOURCE_URL)
```
- **MIRROR**: bestehender Code in `RecipeRules.kt:28-34` (1:1 verschoben).
- **GOTCHA**: Verhalten für `meals` exakt gleich lassen (Meldung „Ungültige Quell-URL“); bestehende Meals-Tests müssen unverändert grün sein. Ungenutzte Importe (`URI`, `Locale`) in `RecipeRules.kt` entfernen (ktlint).
- **VALIDATE**: `./gradlew :core:test :meals:test` – neuer `ValidationTest`: leer → null, `ftp://x` → 400, `https://` ohne Host → 400, 501 Zeichen → 400, `https://example.org/a` → unverändert, Leerzeichen getrimmt.

### Task 4: Migration V17
- **ACTION**: `backend/leisure/src/main/resources/db/migration/V17__leisure_ideas.sql`.
- **IMPLEMENT**:
```sql
-- LEIS phase 1: leisure ideas. Parents' ideas start APPROVED, children's ideas PENDING until a parent decides.
CREATE TABLE leisure_ideas (
  id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  emoji TEXT NOT NULL,
  note TEXT,
  link TEXT,
  setting TEXT CHECK (setting IN ('INDOOR','OUTDOOR','EITHER')),
  cost TEXT CHECK (cost IN ('FREE','LOW','HIGH')),
  duration TEXT CHECK (duration IN ('SHORT','HALF_DAY','FULL_DAY','WEEKEND')),
  status TEXT NOT NULL CHECK (status IN ('PENDING','APPROVED','REJECTED')),
  rejection_reason TEXT,
  author_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  decided_by TEXT REFERENCES members(id) ON DELETE SET NULL,
  decided_at INTEGER,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX idx_leisure_ideas_status ON leisure_ideas(status, created_at);

-- One thumbs-up per member and idea; removed together with the idea.
CREATE TABLE leisure_idea_votes (
  idea_id TEXT NOT NULL REFERENCES leisure_ideas(id) ON DELETE CASCADE,
  member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
  voted_at INTEGER NOT NULL,
  PRIMARY KEY (idea_id, member_id)
);
```
- **MIRROR**: `V8__tasks.sql`, `V12__gamification_rewards.sql` (Kommentarstil, `INTEGER` Epoch-Millis, FK auf `members`).
- **GOTCHA**: Versionen sind modulübergreifend global (ADR-0010) – höchste ist `V16__meals_recipe_images.sql`; `V17` ist frei. Vor dem Merge prüfen, dass kein paralleler Branch `V17` belegt. Migration nach Deploy nie ändern.
- **VALIDATE**: Integrationstest (Task 9) startet `DatabaseFactory.create` → Flyway läuft V1–V17.

### Task 5: Domäne
- **ACTION**: `idea/Actor.kt`, `idea/Idea.kt`.
- **IMPLEMENT**:
```kotlin
// Idea.kt
const val IDEA_TITLE_MAX = 40
const val IDEA_EMOJI_MAX = 16
const val IDEA_NOTE_MAX = 500
const val IDEA_LINK_MAX = 500
const val IDEA_REJECTION_REASON_MAX = 200

@JvmInline value class IdeaId(val value: String)

enum class IdeaStatus { PENDING, APPROVED, REJECTED }
enum class IdeaSetting { INDOOR, OUTDOOR, EITHER }
enum class IdeaCost { FREE, LOW, HIGH }
enum class IdeaDuration { SHORT, HALF_DAY, FULL_DAY, WEEKEND }

/** A leisure idea (REQ-LEIS-001); [voterIds] = members who gave a thumbs-up, oldest vote first. */
data class Idea(
    val id: IdeaId,
    val title: String,
    val emoji: String,
    val note: String?,
    val link: String?,
    val setting: IdeaSetting?,
    val cost: IdeaCost?,
    val duration: IdeaDuration?,
    val status: IdeaStatus,
    val rejectionReason: String?,
    val authorId: MemberId,
    val voterIds: List<MemberId>,
    val createdAt: Instant,
    val updatedAt: Instant,
    val decidedAt: Instant?,
)

/** What a caller wants to store; [validated] trims and checks it. */
data class IdeaInput(
    val title: String,
    val emoji: String,
    val note: String? = null,
    val link: String? = null,
    val setting: IdeaSetting? = null,
    val cost: IdeaCost? = null,
    val duration: IdeaDuration? = null,
)

/** Trims all texts, turns blank optional texts into null and checks all limits. */
fun validated(input: IdeaInput): IdeaInput {
    val title = validatedName(input.title, "Titel", IDEA_TITLE_MAX)
    val emoji = validatedName(input.emoji, "Symbol", IDEA_EMOJI_MAX)
    val note = input.note?.trim()?.takeIf { it.isNotEmpty() }
    if (note != null && note.length > IDEA_NOTE_MAX) throw AppException.Validation("Notiz darf höchstens $IDEA_NOTE_MAX Zeichen lang sein")
    val link = validatedHttpUrl(input.link, IDEA_LINK_MAX, "Ungültiger Link")
    return input.copy(title = title, emoji = emoji, note = note, link = link)
}

/** Approved ideas are public; pending and rejected ones only for their author and parents. */
fun Idea.isVisibleTo(actor: Actor): Boolean = status == IdeaStatus.APPROVED || actor.isParent || authorId == actor.id

/** Approved by votes (desc), then newest; then pending, then rejected (newest first). Ties by id. */
fun List<Idea>.byPopularity(): List<Idea> =
    sortedWith(
        compareBy<Idea> { it.status.ordinalForList() }
            .thenByDescending { if (it.status == IdeaStatus.APPROVED) it.voterIds.size else 0 }
            .thenByDescending { it.createdAt }
            .thenBy { it.id.value },
    )

private fun IdeaStatus.ordinalForList() = when (this) { IdeaStatus.APPROVED -> 0; IdeaStatus.PENDING -> 1; IdeaStatus.REJECTED -> 2 }
```
`Actor.kt`: wie `tasks/board/TaskCard.kt:23-29` (eigene Klasse im Paket `de.familyplanner.leisure.idea`).
- **MIRROR**: NAMING_CONVENTION / VALIDATION, ACTOR.
- **GOTCHA**: `validatedName` liefert für das Symbol die Meldung „Symbol muss zwischen 1 und 16 Zeichen lang sein“ – gewollt (Pflichtfeld). Emoji-Länge zählt UTF-16-Einheiten wie bei Katalogaufgaben (Familien-Emoji können > 2 sein; 16 reicht). Keine Mutation: `copy`. Nicht `IdeaStatus.ordinal` nutzen (Reihenfolge der Enum-Deklaration ≠ Listenreihenfolge).
- **VALIDATE**: `IdeaTest` (Task 8) grün.

### Task 6: Repository-Interface
- **ACTION**: `idea/IdeaRepository.kt`.
- **IMPLEMENT**:
```kotlin
/** Result of a conditional write on one idea. */
enum class IdeaChange { CHANGED, NOT_FOUND, WRONG_STATE }

interface IdeaRepository {
    /** All ideas with their voters, unsorted. */
    suspend fun findAll(): List<Idea>
    suspend fun findById(id: IdeaId): Idea?
    suspend fun create(idea: Idea)

    /** Parent edit: replaces the content fields in any status; status, author and votes stay. */
    suspend fun updateContent(id: IdeaId, input: IdeaInput, at: Instant): IdeaChange

    /**
     * Child edit, atomic: only if [author] wrote it and it is PENDING or REJECTED. Replaces the content, sets PENDING and
     * clears rejection reason, decided_by and decided_at. WRONG_STATE = not the author's or already APPROVED.
     */
    suspend fun resubmit(id: IdeaId, author: MemberId, input: IdeaInput, at: Instant): IdeaChange

    /** PENDING -> APPROVED or REJECTED (with [reason]); WRONG_STATE if no longer pending. */
    suspend fun decide(id: IdeaId, approve: Boolean, reason: String?, by: MemberId, at: Instant): IdeaChange

    /** Deletes the idea and (cascade) its votes; false if unknown. */
    suspend fun delete(id: IdeaId): Boolean

    /** Adds the member's vote if the idea is APPROVED (idempotent); WRONG_STATE if not approved. */
    suspend fun addVote(id: IdeaId, memberId: MemberId, at: Instant): IdeaChange

    /** Removes the member's vote if present (idempotent); NOT_FOUND only if the idea is unknown. */
    suspend fun removeVote(id: IdeaId, memberId: MemberId): IdeaChange
}
```
- **MIRROR**: `CatalogRepository`, `TaskCardRepository.transition` (KDoc beschreibt Atomarität).
- **GOTCHA**: IDs erzeugt der Service (`newId`), nicht das Repository (deterministische Tests).
- **VALIDATE**: kompiliert.

### Task 7: Services
- **ACTION**: `IdeaService.kt`, `IdeaReviewService.kt`, `IdeaVoteService.kt` (drei Klassen halten detekt `TooManyFunctions` ≤ 15 und Dateien klein).
- **IMPLEMENT**:
```kotlin
private const val IDEA_NOT_FOUND = "Idee nicht gefunden"

class IdeaService(
    private val ideas: IdeaRepository,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    suspend fun list(actor: Actor): List<Idea> = ideas.findAll().filter { it.isVisibleTo(actor) }.byPopularity()

    /** Visible idea or 404 (invisible counts as unknown). */
    suspend fun get(actor: Actor, id: IdeaId): Idea =
        ideas.findById(id)?.takeIf { it.isVisibleTo(actor) } ?: throw AppException.NotFound(IDEA_NOT_FOUND)

    suspend fun create(actor: Actor, input: IdeaInput): Idea
    //   validated(input); now = clock.instant(); status = if (actor.isParent) APPROVED else PENDING
    //   Idea(id = IdeaId(newId()), ..., authorId = actor.id, voterIds = emptyList(), createdAt = now, updatedAt = now, decidedAt = null)
    //   log.info("Idea created: {} by {} status {}", id, actor.id, status)

    suspend fun update(actor: Actor, id: IdeaId, input: IdeaInput): Idea
    //   val clean = validated(input); val existing = get(actor, id)
    //   if (actor.isParent) outcome = ideas.updateContent(id, clean, now)
    //   else { if (existing.authorId != actor.id) throw Forbidden(FOREIGN_IDEA); outcome = ideas.resubmit(id, actor.id, clean, now) }
    //   NOT_FOUND -> NotFound; WRONG_STATE -> Conflict("Freigegebene Ideen ändern nur Eltern")
    //   log.info("Idea updated: {} by {}", ...); return get(actor, id)

    suspend fun delete(actor: Actor, id: IdeaId)
    //   val existing = get(actor, id); if (!actor.isParent && existing.authorId != actor.id) throw Forbidden(FOREIGN_IDEA)
    //   if (!ideas.delete(id)) throw NotFound; log.info("Idea deleted: {} by {}", ...)

    private companion object { const val FOREIGN_IDEA = "Nur eigene Ideen oder Eltern" }
}

class IdeaReviewService(private val ideas: IdeaRepository, private val clock: Clock) {
    suspend fun approve(actor: Actor, id: IdeaId): Idea = decide(actor, id, approve = true, reason = null)
    suspend fun reject(actor: Actor, id: IdeaId, reason: String): Idea =
        decide(actor, id, approve = false, reason = validatedName(reason, "Begründung", IDEA_REJECTION_REASON_MAX))
    // Hinweis: Rollenprüfung VOR der Begründungsprüfung → reject() prüft actor.isParent zuerst, dann validatedName.
    private suspend fun decide(...): Idea
    //   !actor.isParent -> Forbidden(); NOT_FOUND -> NotFound(IDEA_NOT_FOUND); WRONG_STATE -> Conflict("Die Idee ist bereits entschieden")
    //   log.info("Idea approved|rejected: {} by {}", ...); return ideas.findById(id) ?: throw NotFound
}

class IdeaVoteService(private val ideas: IdeaRepository, private val clock: Clock) {
    suspend fun vote(actor: Actor, id: IdeaId): Idea
    //   visible check (404 wie IdeaService.get); addVote: NOT_FOUND -> NotFound; WRONG_STATE -> Conflict("Nur freigegebene Ideen können unterstützt werden")
    suspend fun unvote(actor: Actor, id: IdeaId): Idea
    //   visible check; removeVote: NOT_FOUND -> NotFound
}
```
Sichtbarkeitsprüfung in allen drei Services gleich: gemeinsame `internal suspend fun IdeaRepository.visibleOrThrow(actor, id): Idea` in `IdeaService.kt` (eine Stelle, DRY).
- **MIRROR**: SERVICE/ERROR_HANDLING (`RecipeNoteService`, `CatalogService`, `RedemptionService.reject`).
- **GOTCHA**:
  - Reihenfolge Ablehnen: 403 (Kind) vor 400 (leere Begründung) – Test dafür.
  - Kind ändert eigene Idee, während ein Elternteil sie gerade freigibt: `resubmit` ist bedingt → `WRONG_STATE` → 409, keine stille Rücksetzung einer Freigabe.
  - Ein Elternteil darf auch eine **wartende** Kinder-Idee inhaltlich ändern; der Status bleibt `PENDING`.
  - Nach jedem Schreiben die Idee frisch lesen und zurückgeben (`voterIds` aktuell), wie `RedemptionService`.
  - `log` nie mit Titel/Notiz/Link/Begründung.
- **VALIDATE**: Unit-Tests (Task 8) grün.

### Task 8: Unit-Tests (TDD – vor Task 7/9 schreiben)
- **ACTION**: `fakes/InMemoryIdeaRepository.kt`, `fakes/LeisureFixture.kt`, `idea/IdeaTest.kt`, `idea/IdeaServiceTest.kt`, `idea/IdeaReviewServiceTest.kt`, `idea/IdeaVoteServiceTest.kt`.
- **IMPLEMENT**:
  - `InMemoryIdeaRepository`: `MutableMap<IdeaId, Idea>`, Stimmen als `voterIds` (Liste, Reihenfolge der Stimmabgabe); bedingte Methoden mit denselben Regeln wie das Interface-KDoc. Unveränderlich arbeiten (`copy`).
  - `LeisureFixture(start = Instant.parse("2026-12-14T10:00:00Z"))`: `clock = MutableClock(start)`, `members = InMemoryMemberRepository()`, `ideaRepository`, `ideas = IdeaService(ideaRepository, clock) { "idea-${++nextId}" }`, `reviews`, `votes`, `parent()`, `child(name)`, `idea(actor, title = "Idee ${n}", emoji = "🎈")`.
  - `IdeaTest`: `REQ-LEIS-001 title and emoji are trimmed and blank optional texts become null`, `REQ-LEIS-001 missing emoji, title over 40 or note over 500 are rejected`, `REQ-LEIS-001 link must be http or https`, `REQ-LEIS-002 pending idea is visible to author and parents only`, `REQ-LEIS-004 approved ideas sort by votes then newest, pending and rejected after`.
  - `IdeaServiceTest`: `REQ-LEIS-001 parent idea is visible to everyone at once`, `REQ-LEIS-001 child idea waits for approval and is hidden from siblings`, `REQ-LEIS-001 invalid input is rejected and nothing is stored`, `REQ-LEIS-003 child edits own rejected idea and it waits again without reason`, `REQ-LEIS-003 child cannot edit own approved idea (409)`, `REQ-LEIS-003 child cannot edit or delete sibling's approved idea (403)`, `REQ-LEIS-003 sibling's pending idea is not found for a child (404)`, `REQ-LEIS-003 parent edits and deletes any idea and status stays`, `REQ-LEIS-003 author deletes own idea in any status`, `REQ-LEIS-003 deleting removes the votes`, `REQ-LEIS-004 list shows voters and sorts by votes`, `REQ-LEIS-004 parent sees pending ideas of all children`, `REQ-LEIS-004 child sees own rejected idea with reason`.
  - `IdeaReviewServiceTest`: `REQ-LEIS-002 parent approves and siblings see the idea`, `REQ-LEIS-002 parent rejects with reason and only the author sees it`, `REQ-LEIS-002 child cannot approve or reject (403 before 400)`, `REQ-LEIS-002 reject without reason is rejected (400)`, `REQ-LEIS-002 deciding twice is a conflict (409)`, `REQ-LEIS-002 unknown idea 404`, `REQ-LEIS-006 decision sets decidedAt for the child's sync`.
  - `IdeaVoteServiceTest`: `REQ-LEIS-005 vote adds member once and twice is idempotent`, `REQ-LEIS-005 unvote removes vote and twice is idempotent`, `REQ-LEIS-005 pending idea cannot be voted (409)`, `REQ-LEIS-005 child cannot vote invisible idea (404)`, `REQ-LEIS-005 voters are listed in vote order`.
- **MIRROR**: TEST_STRUCTURE; `runTest` aus `kotlinx.coroutines.test`; Assertions aus `kotlin.test`; AAA.
- **GOTCHA**: `assertFailsWith<AppException.Conflict>` usw.; für „nichts gespeichert“ nach Fehler `fixture.ideaRepository.findAll()` prüfen.
- **VALIDATE**: `./gradlew :leisure:test` – zuerst rot (RED), nach Task 7 grün.

### Task 9: Exposed-Tabellen + Repository + Integrationstest
- **ACTION**: `persistence/LeisureTables.kt`, `persistence/ExposedIdeaRepository.kt`, `persistence/ExposedIdeaRepositoryTest.kt` (Test zuerst).
- **IMPLEMENT**:
  - `LeisureIdeasTable : Table("leisure_ideas")` mit allen Spalten (`varchar` + private Längen-Konstanten `ID_LENGTH = 36`, `TITLE_LENGTH = 40`, `EMOJI_LENGTH = 16`, `NOTE_LENGTH = 500`, `LINK_LENGTH = 500`, `ENUM_LENGTH = 10`, `REASON_LENGTH = 200`; Zeiten als `long`), `LeisureIdeaVotesTable : Table("leisure_idea_votes")` mit `PrimaryKey(ideaId, memberId)`.
  - `findAll`: Ideen per `selectAll()`, Stimmen per **einer** zweiten Abfrage `LeisureIdeaVotesTable.selectAll().orderBy(votedAt to ASC, memberId to ASC)` und `groupBy { ideaId }` – kein N+1. `findById` analog mit `where`.
  - `updateContent`: `update({ id eq … }) { title, emoji, note, link, setting, cost, duration, updatedAt }` → `0` ⇒ `NOT_FOUND`.
  - `resubmit`: `update({ (id eq …) and (authorId eq author) and (status inList listOf("PENDING","REJECTED")) }) { Inhalt, status = PENDING, rejectionReason = null, decidedBy = null, decidedAt = null, updatedAt }`; `0` ⇒ Zeile vorhanden ? `WRONG_STATE` : `NOT_FOUND`.
  - `decide`: `update({ (id eq …) and (status eq "PENDING") }) { status, rejectionReason = reason, decidedBy, decidedAt, updatedAt }`; `0` ⇒ wie oben.
  - `delete`: `deleteWhere { id eq … } > 0` (Stimmen per `ON DELETE CASCADE`; `foreign_keys=true` ist in `DatabaseFactory` gesetzt).
  - `addVote`: in **einer** `dbQuery`: Status lesen → `null` ⇒ `NOT_FOUND`; `!= APPROVED` ⇒ `WRONG_STATE`; sonst `insertIgnore { ideaId, memberId, votedAt }` ⇒ `CHANGED`.
  - `removeVote`: Idee existiert? sonst `NOT_FOUND`; `deleteWhere { (ideaId eq …) and (memberId eq …) }` ⇒ `CHANGED`.
  - Enums lesen per `IdeaStatus.valueOf(row[status])`, nullable Enums per `row[setting]?.let(IdeaSetting::valueOf)`.
  - Test (echte SQLite in `@TempDir`, Mitglieder via `ExposedMemberRepository(db).create(aMember(role = …))`): Anlegen/Lesen mit allen Feldern, `resubmit` setzt `PENDING` und leert Begründung, `resubmit` auf `APPROVED` ⇒ `WRONG_STATE`, `resubmit` durch Nicht-Autor ⇒ `WRONG_STATE`, `decide` zweimal ⇒ zweites `WRONG_STATE`, `addVote` doppelt ⇒ eine Zeile, `addVote` auf `PENDING` ⇒ `WRONG_STATE`, `delete` löscht Stimmen (Cascade), Mitglied löschen löscht seine Ideen und Stimmen, `CHECK` auf `status`/`setting` greift bei direktem Insert, Stimmen-Reihenfolge nach `voted_at`.
- **MIRROR**: REPOSITORY_PATTERN; `ExposedCatalogRepository`, `ExposedCatalogRepositoryTest`, `ExposedRewardRepositoryTest`.
- **GOTCHA**:
  - Exposed v1-Importe: `org.jetbrains.exposed.v1.core.{ResultRow, SortOrder, and, eq, inList}`, `org.jetbrains.exposed.v1.jdbc.{Database, insert, insertIgnore, update, selectAll, deleteWhere}`.
  - `insertIgnore` nur für die idempotente Stimme; Ideen mit `insert` (Fehler dürfen nicht verschluckt werden).
  - Mitglied löschen: In `core` gibt es keine Löschfunktion → im Test per `dbQuery(db) { MembersTable.deleteWhere { MembersTable.id eq … } }` (`de.familyplanner.core.persistence.MembersTable` ist öffentlich).
  - detekt `LongMethod` (≤ 60 Zeilen): Mapping in `private fun ResultRow.toIdea(voters: List<MemberId>)`, Status-Lookup in `private fun JdbcTransaction.statusOf(id)`.
- **VALIDATE**: `./gradlew :leisure:test`.

### Task 10: Koin, Routen, Mapper, App
- **ACTION**: `LeisureModule.kt`, `web/IdeaApiMappers.kt`, `web/IdeaRoutes.kt`, `Application.kt`.
- **IMPLEMENT**:
  - Koin:
```kotlin
/** `Database` comes from `coreModule`. */
fun leisureModule(clock: Clock) =
    module {
        single<IdeaRepository> { ExposedIdeaRepository(get()) }
        single { IdeaService(get(), clock) }
        single { IdeaReviewService(get(), clock) }
        single { IdeaVoteService(get(), clock) }
    }
```
  - Mapper: `fun DevicePrincipal.toActor() = Actor(memberId, role)`; `IdeaInput`-API → Domäne (Enums per `ApiIdeaSetting.name` → `IdeaSetting.valueOf`), `Idea.toApi()` (`createdAt.toString()`, `decidedAt?.toString()`, `voterIds.map { it.value }`). Generierte Modelle mit Alias importieren, wo Namen kollidieren (`import de.familyplanner.api.model.Idea as ApiIdea`, `…IdeaInput as ApiIdeaInput`, `…IdeaStatus as ApiIdeaStatus` usw.), Muster `ApiCatalogTaskInput` in `TaskRoutes.kt`.
  - Routen `fun Route.ideaRoutes(ideas: IdeaService, reviews: IdeaReviewService, votes: IdeaVoteService)` in `authenticate(AUTH_DEVICE) { … }`, aufgeteilt in `private fun Route.ideaCrudRoutes(...)`, `reviewRoutes(...)`, `voteRoutes(...)`; Hilfen `private fun ApplicationCall.ideaId() = IdeaId(uuidParameter("ideaId"))` und `private suspend fun ApplicationCall.respondIdea(idea: Idea, status: HttpStatusCode = HttpStatusCode.OK)`.
    - `GET /api/v1/leisure/ideas` → `IdeaListResponse(success = true, data = ideas.list(actor).map { it.toApi() })`
    - `POST` → 201; `GET/PUT {id}` → 200; `DELETE {id}` → 204
    - `POST {id}/approval` (kein Body), `POST {id}/rejection` (`call.receive<RejectIdeaRequest>().reason`)
    - `PUT|DELETE {id}/votes/mine` → 200 mit Idee
  - `Application.kt`: `leisureModule(clock)` in `modules(...)` ergänzen; `ideaRoutes(get<IdeaService>(), get<IdeaReviewService>(), get<IdeaVoteService>())` nach `avatarRoutes(...)`.
- **MIRROR**: ROUTE_PATTERN (`RecipeNoteRoutes`, `TaskRoutes`), `GamificationApiMappers.kt`.
- **GOTCHA**: Rollenprüfung nur im Service (`Actor`), **nicht** `call.requireParent()` in den Routen – sonst stimmt die Reihenfolge 404/403 nicht mit dem Service überein. Fehlender/ungültiger Body → 400 über bestehende Status-Pages; kein `!!` (detekt). Die Zeile `modules(...)` in `Application.kt` ist schon lang → umbrechen (max. 140 Zeichen).
- **VALIDATE**: `./gradlew :app:compileKotlin`, Task 11 grün.

### Task 11: API-Test mit Vertragsprüfung
- **ACTION**: `backend/app/src/test/kotlin/de/familyplanner/app/LeisureIdeasApiTest.kt`.
- **IMPLEMENT**: `REQ-LEIS-001 parent creates idea and child sees it immediately`, `REQ-LEIS-001 child idea is pending and hidden from sibling`, `REQ-LEIS-001 invalid title or link is 400`, `REQ-LEIS-002 parent approves, sibling sees idea`, `REQ-LEIS-002 parent rejects with reason, child sees reason, sibling gets 404`, `REQ-LEIS-002 child approving is 403, second decision 409, reject without body 400`, `REQ-LEIS-003 child resubmits rejected idea, edit of approved is 409`, `REQ-LEIS-003 parent deletes child's idea 204`, `REQ-LEIS-004 list is sorted by votes and shows voter ids`, `REQ-LEIS-005 vote and unvote are idempotent, pending idea vote is 409`, `REQ-LEIS-003 invalid idea id is 400`. Geschwisterkind über `client.addPairedChild(family.parentToken, "Ben")`.
- **MIRROR**: `MealsRecipeNoteApiTest` (`start()`, `client.call(...)`, `json.decodeFromString<IdeaResponse>(bodyAsText())`), `setupFamilyWithChild`, `memberIdOf`.
- **GOTCHA**: `call(...)` validiert Request **und** Response gegen `openapi.yaml`; für bewusst ungültige Requests `invalidRequestExpected = true` setzen (Muster: `grep -n invalidRequestExpected backend/app/src/test`). `FIXED_NOW` ist ein fester Zeitpunkt → bei Sortierung nach `createdAt` gleiche Zeiten beachten (Tie-Break per `id`; im Test daher über 👍-Anzahl sortieren lassen, nicht über Zeit).
- **VALIDATE**: `./gradlew :app:test`.

### Task 12: Dokumentation
- **ACTION**: Design-Doc, Traceability, PRD.
- **IMPLEMENT**:
  - `docs/03-design/leisure.md` (Aufbau wie `docs/03-design/tasks.md`): Abgedeckte Anforderungen (REQ-LEIS-001–005, -006 Datenbasis), Domänenmodell & Regeln (Tabelle der Begriffe), Zustände `PENDING → APPROVED | REJECTED`, `REJECTED → PENDING` (nur Autor-Kind durch Ändern), Rechte-Matrix (Rolle × Aktion × Status), Sichtbarkeit/404-Regel, Sortierung, Endpunkte (Verweis `api/openapi.yaml`), Tabellen V17, Eingabegrenzen, Testfälle; Hinweis: keine Ereignisse in Phase 1, Kopplung an `calendar` folgt in Phase 2 (ADR-0016).
  - `docs/04-verification/traceability.md`: Zeilen REQ-LEIS-001 bis -006 (Unit/Integration wie oben; REQ-LEIS-006: „Datenbasis Backend 1a, Hinweise App 1b“), Status „Backend umgesetzt (1a), App folgt (1b)“.
  - `docs/01-requirements/leisure.prd.md`: Phase 1 Status `in-progress`, Spalte „PRP Plan“ → „1a: `.claude/PRPs/plans/freizeit-ideen-backend.plan.md`; 1b: offen“ (nach Umsetzung: Bericht ergänzen).
- **VALIDATE**: Links auflösbar, Spaltenzahl der Tabellen stimmt.

---

## Testing Strategy

### Unit Tests
| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| Eltern-Idee | Elternteil legt an | `APPROVED`, alle sehen sie | nein |
| Kind-Idee | Kind legt an | `PENDING`, Geschwister: nicht in Liste, `get` → 404 | ja |
| Abgelehnt ändern | Kind ändert eigene `REJECTED` | `PENDING`, `rejectionReason = null`, `decidedAt = null` | ja |
| Freigegeben ändern | Kind ändert eigene `APPROVED` | 409 | ja |
| Freigabe-Rennen | Kind `resubmit` nach Freigabe | 409, Freigabe bleibt | ja |
| Doppelte Entscheidung | approve, dann reject | 409, Status `APPROVED` | ja |
| 👍 doppelt | vote, vote | eine Stimme | ja |
| 👍 auf wartende Idee | vote auf `PENDING` | 409 | ja |
| Löschen mit 👍 | delete | Idee und Stimmen weg | ja |
| Sortierung | 3/1/0 👍, gleiche Zeit | Reihenfolge 3, 1, 0; Tie-Break `createdAt`, dann `id` | ja |
| Symbol leer | `"  "` | 400 | ja |
| Link | `ftp://…`, `https://` ohne Host | 400 | ja |

### Edge Cases Checklist
- [x] Leere/zu lange Titel, Symbol, Notiz, Link, Begründung
- [x] Ungültige Enum-Werte (400 über Deserialisierung, API-Test)
- [x] Parallele Freigabe/Änderung (bedingtes `UPDATE`, serialisierte Transaktionen)
- [x] Rechte: Kind/Geschwister/Eltern je Endpunkt
- [x] Unsichtbare Ideen → 404, ungültige UUID → 400
- [x] Idempotenz bei 👍

---

## Validation Commands

### Static Analysis
```bash
cd backend && ./gradlew ktlintCheck detekt
```
EXPECT: keine Funde

### Unit + Integration Tests
```bash
cd backend && ./gradlew :core:test :meals:test :leisure:test :app:test
```
EXPECT: alle grün

### Full Test Suite (wie CI)
```bash
cd backend && ./gradlew check koverVerify && ./gradlew :app:buildFatJar
```
EXPECT: grün, Kover ≥ 80 %, Fat-JAR baut

### Android-Client bleibt baubar (generierter Vertrag)
```bash
cd android && ./gradlew assembleDebug
```
EXPECT: grün (nur neue Modelle)

### Database Validation
```bash
cd backend && FP_SETUP_TOKEN=test-setup-token-123456 FP_DB_PATH=/tmp/fp-leisure.db FP_TLS_ENABLED=false ./gradlew :app:run
sqlite3 /tmp/fp-leisure.db "select version, success from flyway_schema_history order by installed_rank"
```
EXPECT: V1–V17 erfolgreich, Tabellen `leisure_ideas`, `leisure_idea_votes` vorhanden. Zusätzlich auf einer **Kopie** der
Testinstanz-DB starten: Migration läuft, bestehende Daten unverändert.

### Manual Validation (lokal gegen `:app:run`, curl)
- [ ] Familie einrichten, zwei Kinder koppeln (wie `deploy/README.md`)
- [ ] Eltern legen „🧗 Kletterhalle“ (`HALF_DAY`) an → beide Kinder sehen sie sofort
- [ ] Kind 1 legt „🍦 Eis essen“ an → Kind 1 sieht `PENDING`, Kind 2 sieht sie nicht (`GET {id}` → 404), Eltern sehen sie
- [ ] Eltern lehnen mit „Erst im Sommer“ ab → Kind 1 sieht Begründung; Kind 1 ändert → wieder `PENDING`; Eltern geben frei
- [ ] Kind 2 und Eltern geben 👍 auf „Eis essen“ → Liste: „Eis essen“ (2) vor „Kletterhalle“ (0), `voterIds` stimmen
- [ ] Kind 1 will „Eis essen“ (jetzt freigegeben) ändern → 409; Eltern ändern → 200
- [ ] Kind 1 löscht „Eis essen“ → 204, Stimmen weg

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt, Validation Commands grün
- [ ] Tests mit REQ-ID im Namen, Traceability gepflegt
- [ ] OpenAPI 0.13.0 und Implementierung stimmen überein (API-Tests mit Vertragsprüfung)
- [ ] Freigabe, Ändern durch Kind und 👍 sind race-frei (bedingte Updates, Integrationstests)
- [ ] `meals` unverändert grün nach Verschieben von `validatedHttpUrl`
- [ ] Android-Build bleibt grün

## Completion Checklist
- [ ] Neues Modul folgt ADR-0010 (Paket, Koin, Pfade, Migration, Präfix, testFixtures)
- [ ] Fehler: 400/403/404/409 wie Bestand, deutsche Meldungen; unsichtbar = 404
- [ ] Logging: `info` je Schreibaktion, keine Freitexte im Log
- [ ] Keine hartkodierten Grenzen außerhalb der Konstanten
- [ ] Design-Doc, Traceability, PRD aktualisiert
- [ ] Keine Scope-Erweiterung (siehe NOT Building)

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Kind sieht fremde wartende/abgelehnte Ideen | L | M | `isVisibleTo` an einer Stelle, Unit- + API-Tests mit Geschwisterkind |
| Kind-Änderung setzt eine Freigabe still zurück | L | M | `resubmit` bedingt auf Autor + Status, Integrationstest |
| Migrationsnummer kollidiert mit parallelem Branch | L | M | vor Merge prüfen (ADR-0010-Regel: später gemergte umbenennen) |
| Generator erzeugt unpassende Typen für nullable Enums | M | L | `allOf` + `nullable`, `assembleDebug` als Validierung |
| Verschieben von `validatedHttpUrl` ändert `meals`-Verhalten | L | M | 1:1-Verschiebung, Meals-Tests unverändert grün |
| detekt-Grenzen (`TooManyFunctions`, `LongMethod`) | M | L | drei Services, Routen in Teilfunktionen, Mapping-Helfer |

## Notes
- REQ-LEIS-004 Kriterium „nächster Termin an der Idee“ folgt mit Phase 2; REQ-LEIS-003 Kriterium „Idee mit Termin nicht löschbar (409)“ ebenso.
- REQ-LEIS-006 (Hinweise) entsteht in 1b über den App-Abgleich (ADR-0013); das Backend liefert dafür `status`, `authorId`, `decidedAt` in `GET /ideas`.
- Filter (drinnen/draußen, Kosten, Dauer) setzt die App auf der geladenen Liste um (1b).
- Kein neues ADR: Modul folgt ADR-0010; Navigations-ADR (ADR-0014-Regel „neuer Hauptbereich nur per ADR“) gehört zu 1b.
- Umsetzung in einer neuen Session (Standard: Sonnet): `/ecc:prp-implement .claude/PRPs/plans/freizeit-ideen-backend.plan.md`.
