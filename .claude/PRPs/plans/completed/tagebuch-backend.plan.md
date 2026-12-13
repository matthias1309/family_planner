# Plan: Tagebuch — Backend/API (LEIS Phase 3a)

## Summary
Eltern markieren einen stattgefundenen Termin als erledigt und bestätigen die Teilnehmenden; daraus entsteht ein
Tagebucheintrag, und die 👍 der Idee werden zurückgesetzt. Alle Mitglieder bewerten Einträge (😍/🙂/😐/👎 + Satz) und
blättern im Tagebuch; Eltern können einen Eintrag löschen. Ohne Fotos — die kommen als Teil 3c nach ADR-0023.

## User Story
Als Familie möchten wir stattgefundene Aktivitäten festhalten und bewerten, damit wir sehen, was wir erlebt haben und
was gut ankam — und die Eltern die Hypothese des PRD messen können.

## Problem → Solution
Termine verschwinden nach ihrem letzten Tag aus `GET /activities`; es gibt keinen „erledigt“-Zustand, keine Bewertung,
kein Archiv → Paket `diary` im Modul `leisure` mit Erledigen, offenen Terminen, Tagebuchliste/-detail, Bewertung und
Löschen; `Activity` meldet ihren Tagebucheintrag (`diaryEntryId`).

## Metadata
- **Complexity**: Large (≈ 20 Dateien, neues Paket, Migration, API)
- **Source PRD**: `docs/01-requirements/leisure.prd.md`
- **PRD Phase**: 3 Tagebuch — Teil 3a Backend/API (REQ-LEIS-020, -021, -023; REQ-LEIS-022 Fotos ist Teil 3c)
- **Estimated Files**: 11 neu, 12 geändert

---

## UX Design

N/A — Backend/API. Die App folgt in 3b (eigener Plan). Für 3b relevant: offene Termine (`GET …/activities/due`) für
Eltern, Tagebuchliste neueste zuerst, „Nochmal machen“ über `ideaId` (null = Idee gelöscht → kein Knopf).

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| `POST /api/v1/leisure/activities/{activityId}/completion` | – | Eltern erledigen einen Termin (201 `DiaryEntry`) | REQ-LEIS-020 |
| `GET /api/v1/leisure/activities/due` | – | Vergangene/heutige `PLANNED`-Termine ohne Eintrag | Nachtragen (PRD Phase 3/4) |
| `GET /api/v1/leisure/diary`, `GET …/diary/{entryId}` | – | Tagebuch für alle | REQ-LEIS-023 |
| `PUT /api/v1/leisure/diary/{entryId}/ratings/mine` | – | Bewertung setzen/ersetzen | REQ-LEIS-021 |
| `DELETE /api/v1/leisure/diary/{entryId}` | – | Eltern löschen Eintrag, Termin wieder offen | PRD-Entscheidung 2026-12-13 |
| `Activity` | ohne Tagebuchbezug | `diaryEntryId` (nullable, additiv) | alte Apps ignorieren das Feld |
| Verschieben/Absagen | nur `PLANNED` | zusätzlich `409`, wenn erledigt | |
| Idee löschen | `409` bei kommendem `PLANNED` | erledigte Termine sperren nicht mehr; Einträge bleiben | |

---

## Product Decisions (2026-12-13, vom Anwender)

| Frage | Entscheidung |
|---|---|
| Fotos | eigener Teil 3c; 3a/3b ohne Fotos |
| Speicherort Fotos | Dateien `data/leisure-photos/`, Metadaten in SQLite (ADR-0023) — in 3a nur Datenmodell vorbereiten |
| Foto-Limit | 20 je Eintrag (3c) |
| Wer bewertet | alle Mitglieder, auch wer nicht dabei war |
| Idee gelöscht | Tagebucheintrag bleibt (Titel/Symbol/Datum kopiert), `ideaId` wird `null` |
| Rücknahme | Eltern löschen einen Eintrag; Termin ist wieder offen; zurückgesetzte 👍 kommen nicht zurück |

Vom Planer festgelegt (im Moduldesign dokumentieren):

- **Erledigen erlaubt**, wenn `startDate ≤ heute` (`Europe/Berlin`) — ein Wochenendausflug kann ab Samstag erledigt werden.
- **Teilnehmende beim Erledigen** frei wählbar (1–20 vorhandene Mitglieder, `validatedParticipants`), nicht auf die
  eingeplanten beschränkt. Die Kalenderkopie behält die eingeplanten; **kein** Ereignis beim Erledigen.
- **„Erledigt“ ist abgeleitet**, kein neuer Status in der DB: Eine Aktivität ist erledigt, wenn ein Tagebucheintrag mit
  ihrer `activity_id` existiert. Grund: Eine `CHECK`-Erweiterung bräuchte in SQLite einen Tabellen-Neubau von
  `leisure_activities`; mit `foreign_keys=true` auf jeder Verbindung (Hikari-Property, Flyway läuft in einer
  Transaktion, dort ist `PRAGMA foreign_keys` wirkungslos) würde `DROP TABLE` alle Teilnehmenden per `ON DELETE CASCADE`
  löschen. Das Moduldesign (`leisure.md`, Abschnitt Aktivitäten: „Phase 3 ergänzt `DONE`“) wird entsprechend korrigiert.
  `ActivityStatus` bleibt `PLANNED | CANCELLED`; die API meldet `diaryEntryId`.
- **Bewertung:** `mood` ∈ `LOVED` 😍, `LIKED` 🙂, `OKAY` 😐, `DISLIKED` 👎; `comment` getrimmt, leer → `null`, ≤ 200.
  Kein Zurücknehmen (REQ verlangt nur Ändern).
- **Sortierung Tagebuch:** `startDate` absteigend, dann `completedAt` absteigend, dann `id`.
  Bewertungen: `ratedAt` aufsteigend, dann `memberId`. Teilnehmende: Reihenfolge der Mitgliederliste (wie bisher).
- **Rechte:** Erledigen, offene Termine, Eintrag löschen nur Eltern (`403` vor `400`); Lesen und Bewerten alle.
  Prüfreihenfolge wie im Modul: Rolle (`403`), Eingabe (`400`), Existenz (`404`), Zustand (`409`).

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/ActivityService.kt` | 1-102 | Service-Muster: Rolle → Eingabe → Repo-Outcome, Logging, Fehlermeldungen als Konstanten |
| P0 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedActivityRepository.kt` | 1-113 | Check-then-write in einem `dbQuery` (Pool 1 = serialisiert), Outcome-Typen |
| P0 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ActivityRows.kt` | 1-116 | `activitiesWhere` (Join Idee + Teilnehmende), `writeParticipants`, `hasUpcoming`, `plannedOf` |
| P0 | `backend/leisure/src/main/resources/db/migration/V18__leisure_activities.sql` | all | Migrationsstil, FKs, `CHECK`, Indizes |
| P0 | `api/openapi.yaml` | 1694-1815, 3546-3612, 2021-2050 | Leisure-Pfade, `Activity`-Schemas, Envelope, Standard-Responses |
| P1 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/ActivityRoutes.kt` | 1-55 | Routen, `requireParent()` vor `receive`, `uuidParameter` |
| P1 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/ActivityApiMappers.kt` | 1-34 | Mapper Domain ↔ generierte API-Modelle |
| P1 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedIdeaRepository.kt` | 130-177 | Löschen der Idee (zieht `PLANNED` zurück), Stimmen-Tabelle |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedRecipeNoteRepository.kt` | 37-47 | `upsert` „eine Zeile je Mitglied“ — Vorbild für Bewertungen |
| P1 | `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/LeisureFixture.kt`, `InMemoryActivityRepository.kt`, `InMemoryIdeaRepository.kt` | all | Fakes für Unit-Tests, Kopplung Idee ↔ Aktivität im Fake |
| P1 | `backend/leisure/src/test/kotlin/de/familyplanner/leisure/activity/ActivityServiceTest.kt` | 1-80 | Teststil, REQ-Namen, Fixture-Uhr Mo 2026-12-14 |
| P1 | `backend/leisure/src/test/kotlin/de/familyplanner/leisure/persistence/ExposedActivityRepositoryTest.kt` | 1-70 | Repo-Test mit echter SQLite in `@TempDir`, Event-Dispatcher |
| P1 | `backend/app/src/test/kotlin/de/familyplanner/app/LeisureActivitiesApiTest.kt` + `ApiTestSupport.kt` | all / 27-90 | API-Tests mit Vertragsprüfung, `FIXED_NOW` = Mi 2026-10-14 |
| P2 | `backend/core/src/main/kotlin/de/familyplanner/core/time/Schedule.kt`, `core/member/Participants.kt` | all | `today(clock)`, `Schedule`, `validatedParticipants` |
| P2 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/LeisureModule.kt`, `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | 1-23 / 120-160 | Koin-Wiring und Routing |
| P2 | `docs/03-design/leisure.md`, `docs/02-architecture/adr/0023-diary-photo-storage.md` | all | Regeln, Fotos später |

## External Documentation

No external research needed — feature uses established internal patterns (Exposed v1 `upsert`, `insert`, left join;
Ktor routes; Atlassian OpenAPI validator in the API tests).

---

## Patterns to Mirror

### NAMING_CONVENTION
```kotlin
// SOURCE: leisure/activity/Activity.kt:9-28
@JvmInline
value class ActivityId(val value: String)

enum class ActivityStatus { PLANNED, CANCELLED }

data class Activity(val id: ActivityId, val ideaId: IdeaId, /* … */ val cancelledAt: Instant?)
```
Neu analog: `DiaryEntryId`, `DiaryEntry`, `DiaryRating`, `Mood`, Paket `de.familyplanner.leisure.diary`.
Tabellen-Präfix `leisure_diary_…`, Kotlin-Objekte `LeisureDiaryEntriesTable` usw.

### ERROR_HANDLING
```kotlin
// SOURCE: leisure/activity/ActivityService.kt:30-47, 85-101
requireParent(actor)
val plan = checked(input)
val outcome = activities.plan(ActivityId(newId()), ideaId, plan, actor.id, clock.instant())
val activity = when (outcome) {
    is PlanOutcome.Planned -> outcome.activity
    PlanOutcome.IdeaNotFound -> throw AppException.NotFound(IDEA_NOT_FOUND)
    PlanOutcome.IdeaNotApproved -> throw AppException.Conflict(IDEA_NOT_APPROVED)
}
// …
private companion object {
    const val NOT_FOUND = "Termin nicht gefunden"
}
```
`AppException.Forbidden/Validation/NotFound/Conflict` werden zentral auf 403/400/404/409 mit Envelope abgebildet.
Exhaustive `when` ohne `else` auf sealed/enum.

### LOGGING_PATTERN
```kotlin
// SOURCE: leisure/activity/ActivityService.kt:25,44
private val log = LoggerFactory.getLogger(ActivityService::class.java)
log.info("Activity planned: {} idea {} by {}", activity.id.value, ideaId.value, actor.id.value)
```
Nur IDs loggen, keine Kommentartexte der Bewertungen.

### REPOSITORY_PATTERN
```kotlin
// SOURCE: leisure/persistence/ExposedActivityRepository.kt:29-58
/** `dbQuery` transactions are serialised (pool size 1), so check-then-write inside one block is race-free. */
class ExposedActivityRepository(private val db: Database) : ActivityRepository {
    override suspend fun plan(…): PlanOutcome =
        dbQuery(db) {
            val idea = LeisureIdeasTable.selectAll().where { LeisureIdeasTable.id eq ideaId.value }.firstOrNull()
                ?: return@dbQuery PlanOutcome.IdeaNotFound
            if (idea[LeisureIdeasTable.status] != IdeaStatus.APPROVED.name) return@dbQuery PlanOutcome.IdeaNotApproved
            LeisureActivitiesTable.insert { … }
            writeParticipants(id, plan.participantIds)
            …
        }
```
```kotlin
// SOURCE: meals/persistence/ExposedRecipeNoteRepository.kt:37-47 (upsert, one row per member)
MealRecipeNotesTable.upsert {
    it[recipeId] = note.recipeId.value
    it[memberId] = note.author.value
    it[text] = note.text
    it[updatedAt] = note.updatedAt.toEpochMilli()
}
```

### SERVICE_PATTERN
```kotlin
// SOURCE: leisure/activity/ActivityService.kt:18-24
class ActivityService(
    private val activities: ActivityRepository,
    private val members: MemberRepository,
    private val events: EventNotifier,
    private val clock: Clock,
    private val newId: () -> String = { UUID.randomUUID().toString() },
)
```
`DiaryService` ohne `EventNotifier` (kein Ereignis).

### ROUTES_PATTERN
```kotlin
// SOURCE: leisure/web/ActivityRoutes.kt:25-48
fun Route.activityRoutes(activities: ActivityService) {
    authenticate(AUTH_DEVICE) {
        post("/api/v1/leisure/ideas/{ideaId}/activities") {
            call.requireParent()                       // 403 before the body is read
            val actor = call.principalOrThrow().toActor()
            val ideaId = IdeaId(call.uuidParameter("ideaId"))
            val activity = activities.plan(actor, ideaId, call.receive<ApiActivityInput>().toInput())
            call.respondActivity(activity, HttpStatusCode.Created)
        }
    }
}
```
`toActor()` kommt aus `web/IdeaApiMappers.kt:17`. Löschen antwortet `204` (`IdeaRoutes.kt:64-67`).

### TEST_STRUCTURE
```kotlin
// SOURCE: leisure/activity/ActivityServiceTest.kt:21-60
/** The fixture clock stands on Monday 2026-12-14. */
class ActivityServiceTest {
    private val fixture = LeisureFixture()
    @Test
    fun `REQ-LEIS-010 parent plans an approved idea for saturday 14 00 with everyone`() =
        runTest {
            val family = family()
            val activity = service.plan(family.parent, family.idea.id, family.input())
            assertEquals(ActivityStatus.PLANNED, activity.status)
        }
}
```
```kotlin
// SOURCE: app/LeisureActivitiesApiTest.kt:22-70 — API tests validate request + response against openapi.yaml
private fun ApplicationTestBuilder.start() = application { module(testConfig(dir), FIXED_NOW) }
val response = client.plan(family.parentToken, ideaId, input(family.childId))
assertEquals(HttpStatusCode.Created, response.status)
```
Bei absichtlich ungültigen Requests `invalidRequestExpected = true` setzen.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | 6 Operationen, Schemas `DiaryEntry`, `DiaryRating`, `Mood`, Requests/Responses, `Activity.diaryEntryId`, Parameter `DiaryEntryId`, Version `0.15.0` |
| `backend/leisure/src/main/resources/db/migration/V20__leisure_diary.sql` | CREATE | Tabellen Einträge, Teilnehmende, Bewertungen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/diary/DiaryEntry.kt` | CREATE | Domäne + reine Regel `completionBlocker` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/diary/DiaryRepository.kt` | CREATE | Interface + `CompletionOutcome` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/diary/DiaryService.kt` | CREATE | Erledigen, Liste, Detail, Bewerten, Löschen, offene Termine |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/DiaryTables.kt` | CREATE | Exposed-Tabellen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/DiaryRows.kt` | CREATE | `entriesWhere`, Mapping |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedDiaryRepository.kt` | CREATE | Implementierung |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/DiaryRoutes.kt` | CREATE | Routen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/DiaryApiMappers.kt` | CREATE | Mapper |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/Activity.kt` | UPDATE | `diaryEntryId`, `isCompleted` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/ActivityRepository.kt` | UPDATE | `ActivityChange.COMPLETED`, `findDue(today)` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/ActivityService.kt` | UPDATE | `COMPLETED` → 409, `due()` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ActivityRows.kt` | UPDATE | Left Join auf Einträge, `hasUpcoming` ohne erledigte |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedActivityRepository.kt` | UPDATE | `updatePlanned` sperrt erledigte, `findDue` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/ActivityRoutes.kt`, `ActivityApiMappers.kt` | UPDATE | `GET …/activities/due`, `diaryEntryId` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/LeisureModule.kt` | UPDATE | Koin |
| `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | UPDATE | `diaryRoutes(get<DiaryService>())` |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/InMemoryDiaryRepository.kt` | CREATE | Fake |
| `backend/leisure/src/test/kotlin/…/fakes/InMemoryActivityRepository.kt`, `InMemoryIdeaRepository.kt`, `LeisureFixture.kt` | UPDATE | Kopplung an Fake-Tagebuch |
| Tests (`DiaryEntryTest`, `DiaryServiceTest`, `ExposedDiaryRepositoryTest`, `LeisureDiaryApiTest`; Ergänzungen in `ActivityServiceTest`, `ExposedActivityRepositoryTest`, `LeisureActivitiesApiTest`) | CREATE/UPDATE | TDD |
| `docs/03-design/leisure.md`, `docs/04-verification/traceability.md` | UPDATE | Moduldesign 3a, Zuordnung REQ ↔ Tests |

## NOT Building

- Fotos, Titelfoto, Foto-Tabelle `leisure_diary_photos`, Dateiablage, Startup-Abgleich — Teil 3c (ADR-0023).
- App-Code (`android/`) — Teil 3b.
- Domänenereignis beim Erledigen/Löschen eines Eintrags; Änderung der Kalenderkopie (Teilnehmende bleiben die eingeplanten).
- Neuer DB-Status `DONE` / Neubau von `leisure_activities`.
- Bewertung zurücknehmen, Einträge bearbeiten (Teilnehmende/Datum nachträglich ändern), Paging des Tagebuchs.
- Punkte für Bewertungen (PRD: keine Punkte); Hinweise/Benachrichtigungen zu neuen Einträgen (ggf. 3b über Abgleich).
- Auswertung der Success Metrics (Phase 4).

---

## Step-by-Step Tasks

Reihenfolge = TDD: zuerst Vertrag, dann je Schicht Test (RED) → Implementierung (GREEN). Testnamen beginnen mit der REQ-ID.

### Task 1: API-Vertrag (contract-first, ADR-0004)
- **ACTION**: `api/openapi.yaml` erweitern, `info.version` → `0.15.0`.
- **IMPLEMENT**:
  - Parameter `DiaryEntryId` (`entryId`, path, uuid) neben `ActivityId` (Zeile ~1949).
  - Paths (Tag `leisure`, nach `/activities/{activityId}/cancellation`):
    - `/api/v1/leisure/activities/due` `get` `listDueActivities` — „Offene Termine: eingeplant, Beginn heute oder früher,
      noch nicht erledigt (nur Eltern)“; 200 `ActivityListResponse`, 401, 403, 429.
    - `/api/v1/leisure/activities/{activityId}/completion` `post` `completeActivity` — Body `CompleteActivityRequest`;
      201 `DiaryEntryResponse`; 400, 401, 403, 404, 409 („abgesagt, liegt in der Zukunft oder schon erledigt“), 429.
    - `/api/v1/leisure/diary` `get` `listDiaryEntries` — 200 `DiaryEntryListResponse`; 401, 429.
    - `/api/v1/leisure/diary/{entryId}` `get` `getDiaryEntry` (200/400/401/404/429) und `delete` `deleteDiaryEntry`
      (nur Eltern; 204, 400, 401, 403, 404, 429).
    - `/api/v1/leisure/diary/{entryId}/ratings/mine` `put` `rateDiaryEntry` — Body `RateDiaryEntryRequest`; 200
      `DiaryEntryResponse`; 400, 401, 404, 429.
  - Schemas (nach `ActivityListResponse`):
    - `Activity`: Property `diaryEntryId: { type: string, format: uuid, nullable: true, description: Tagebucheintrag, wenn erledigt }` (nicht in `required`).
    - `Mood`: `enum: [LOVED, LIKED, OKAY, DISLIKED]`, Beschreibung „😍 🙂 😐 👎“.
    - `CompleteActivityRequest`: `required: [participantIds]`, `participantIds` wie `ActivityInput` (1–20 uuid).
    - `RateDiaryEntryRequest`: `required: [mood]`, `mood` ($ref), `comment: { type: string, maxLength: 200, nullable: true }`.
    - `DiaryRating`: `required: [memberId, mood, ratedAt]`, `memberId` uuid, `mood`, `comment` (nullable, ≤ 200), `ratedAt` date-time.
    - `DiaryEntry`: `required: [id, title, emoji, startDate, participantIds, ratings, completedAt]`; `id` uuid;
      `activityId` (uuid, nullable — Termin gelöscht); `ideaId` (uuid, nullable — Idee gelöscht, kein „Nochmal machen“);
      `title` (1–40), `emoji` (1–16), `startDate`, `startTime`, `endDate`, `endTime` wie `Activity`; `participantIds`
      (Reihenfolge der Mitgliederliste); `ratings` (Array `DiaryRating`, älteste zuerst); `completedBy` (uuid, nullable);
      `completedAt` date-time.
    - `DiaryEntryResponse`, `DiaryEntryListResponse`: Envelope exakt wie `ActivityResponse`/`ActivityListResponse`.
- **MIRROR**: Paths 1731-1815, Schemas 3546-3612.
- **GOTCHA**: `…/activities/due` (GET) und `…/activities/{activityId}` (nur PUT) kollidieren nicht; der Atlassian-Validator
  bevorzugt den festen Pfad. Falls die Vertragsprüfung `due` doch als `{activityId}` (uuid) wertet: Endpunkt auf
  `GET /api/v1/leisure/diary/due` legen und Vertrag + Routen anpassen. Generierte Modelle heißen wie die Schemas
  (`de.familyplanner.api.model.DiaryEntry` …); Kollisionen mit Domänennamen per Import-Alias (`as ApiDiaryEntry`).
- **VALIDATE**: `cd backend && ./gradlew :api-contract:build` (Modelle generieren), danach kompiliert `:leisure` noch.

### Task 2: Migration `V20__leisure_diary.sql`
- **ACTION**: Datei in `backend/leisure/src/main/resources/db/migration/` anlegen (V20 ist die nächste freie Nummer, V19 = calendar).
- **IMPLEMENT**:
  ```sql
  -- LEIS phase 3a: diary entries of completed activities (REQ-LEIS-020–023). Title, symbol and dates are copied, so an
  -- entry survives the deletion of its idea or activity; photos follow in phase 3c (ADR-0023).
  CREATE TABLE leisure_diary_entries (
    id TEXT PRIMARY KEY,
    activity_id TEXT UNIQUE REFERENCES leisure_activities(id) ON DELETE SET NULL,
    idea_id TEXT REFERENCES leisure_ideas(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    emoji TEXT NOT NULL,
    start_date TEXT NOT NULL,
    start_time TEXT,
    end_date TEXT,
    end_time TEXT,
    completed_by TEXT REFERENCES members(id) ON DELETE SET NULL,
    completed_at INTEGER NOT NULL
  );
  CREATE INDEX idx_leisure_diary_entries_start ON leisure_diary_entries(start_date);

  CREATE TABLE leisure_diary_participants (
    entry_id TEXT NOT NULL REFERENCES leisure_diary_entries(id) ON DELETE CASCADE,
    member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    PRIMARY KEY (entry_id, member_id)
  );

  CREATE TABLE leisure_diary_ratings (
    entry_id TEXT NOT NULL REFERENCES leisure_diary_entries(id) ON DELETE CASCADE,
    member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    mood TEXT NOT NULL CHECK (mood IN ('LOVED','LIKED','OKAY','DISLIKED')),
    comment TEXT,
    rated_at INTEGER NOT NULL,
    PRIMARY KEY (entry_id, member_id)
  );
  ```
- **MIRROR**: `V18__leisure_activities.sql`.
- **GOTCHA**: `UNIQUE` auf `activity_id` erlaubt in SQLite mehrere `NULL` (Einträge gelöschter Termine) und verhindert
  einen zweiten Eintrag je Termin. Idee löschen → `CASCADE` löscht Aktivitäten → deren Löschung setzt
  `activity_id = NULL` (FK-Aktionen greifen auch bei kaskadierten Löschungen) und `idea_id = NULL`. Kein Tabellen-Neubau
  bestehender Tabellen (siehe Product Decisions).
- **VALIDATE**: `ExposedDiaryRepositoryTest` (Task 6) startet `DatabaseFactory.create` → Flyway wendet V20 an.

### Task 3: Domäne `diary`
- **ACTION**: `diary/DiaryEntry.kt`, `diary/DiaryRepository.kt`; `Activity` erweitern.
- **IMPLEMENT**:
  - `activity/Activity.kt`: `val diaryEntryId: DiaryEntryId? = null` (letzter Parameter mit Default, damit bestehende
    Konstruktoraufrufe in Tests nicht brechen), `val isCompleted: Boolean get() = diaryEntryId != null`.
  - `diary/DiaryEntry.kt`:
    ```kotlin
    @JvmInline value class DiaryEntryId(val value: String)
    enum class Mood { LOVED, LIKED, OKAY, DISLIKED }
    data class DiaryRating(val memberId: MemberId, val mood: Mood, val comment: String?, val ratedAt: Instant)
    data class DiaryEntry(
        val id: DiaryEntryId, val activityId: ActivityId?, val ideaId: IdeaId?,
        val title: String, val emoji: String, val schedule: Schedule,
        val participantIds: List<MemberId>, val ratings: List<DiaryRating>,
        val completedBy: MemberId?, val completedAt: Instant,
    )
    /** Why [this] cannot be completed on [today], or null (REQ-LEIS-020). */
    fun Activity.completionBlocker(today: LocalDate): CompletionOutcome? = when {
        status == ActivityStatus.CANCELLED -> CompletionOutcome.Cancelled
        isCompleted -> CompletionOutcome.AlreadyCompleted
        schedule.startDate.isAfter(today) -> CompletionOutcome.NotYetHappened
        else -> null
    }
    fun List<DiaryEntry>.newestFirst(): List<DiaryEntry> =
        sortedWith(compareByDescending<DiaryEntry> { it.schedule.startDate }
            .thenByDescending { it.completedAt }.thenBy { it.id.value })
    const val COMMENT_MAX = 200
    /** Trimmed comment, blank -> null; longer than [COMMENT_MAX] -> AppException.Validation. */
    fun normalizedComment(raw: String?): String?
    ```
    Bewertungen sortiert `ratedAt` aufsteigend, dann `memberId` (im Repository).
  - `diary/DiaryRepository.kt`:
    ```kotlin
    sealed interface CompletionOutcome {
        data class Completed(val entry: DiaryEntry) : CompletionOutcome
        data object ActivityNotFound : CompletionOutcome
        data object Cancelled : CompletionOutcome
        data object NotYetHappened : CompletionOutcome
        data object AlreadyCompleted : CompletionOutcome
    }
    interface DiaryRepository {
        /** Copies title, symbol and dates of the activity, stores [participants], clears the idea's votes — one transaction. */
        suspend fun complete(id: DiaryEntryId, activityId: ActivityId, participants: List<MemberId>, by: MemberId, at: Instant, today: LocalDate): CompletionOutcome
        suspend fun findAll(): List<DiaryEntry>          // unsorted; service sorts
        suspend fun findById(id: DiaryEntryId): DiaryEntry?
        /** Inserts or replaces the member's rating; false if the entry does not exist. */
        suspend fun rate(id: DiaryEntryId, rating: DiaryRating): Boolean
        /** False if the entry does not exist. The activity becomes open again. */
        suspend fun delete(id: DiaryEntryId): Boolean
    }
    ```
- **MIRROR**: `Activity.kt`, `ActivityRepository.kt` (`PlanOutcome`).
- **IMPORTS**: `de.familyplanner.core.member.MemberId`, `de.familyplanner.core.time.Schedule`, `de.familyplanner.leisure.activity.*`, `de.familyplanner.leisure.idea.IdeaId`, `java.time.Instant`, `java.time.LocalDate`.
- **GOTCHA**: `CompletionOutcome` liegt in `DiaryRepository.kt`, wird aber von `completionBlocker` zurückgegeben — beides im Paket `diary`, kein Zyklus über Module.
- **VALIDATE**: `DiaryEntryTest` (Task 4) grün.

### Task 4: Unit-Tests Domäne (RED → GREEN mit Task 3)
- **ACTION**: `backend/leisure/src/test/kotlin/de/familyplanner/leisure/diary/DiaryEntryTest.kt`.
- **IMPLEMENT**: Tests für `completionBlocker` (heute ok, gestern ok, morgen `NotYetHappened`, mehrtägig mit Start heute
  ok, abgesagt `Cancelled`, erledigt `AlreadyCompleted`; abgesagt hat Vorrang vor Zukunft), `newestFirst`, `normalizedComment`
  (trim, leer → null, 200 ok, 201 → Validation).
- **MIRROR**: TEST_STRUCTURE; Aktivitäten direkt per Konstruktor bauen (`Activity(…)`, Schedule aus `LocalDate`).
- **VALIDATE**: `./gradlew :leisure:test --tests '*DiaryEntryTest'`.

### Task 5: Aktivitäten an „erledigt“ anpassen
- **ACTION**: `ActivityRepository`, `ActivityRows`, `ExposedActivityRepository`, `ActivityService`, Fakes.
- **IMPLEMENT**:
  - `ActivityChange`: `CHANGED, NOT_FOUND, WRONG_STATE, COMPLETED`.
  - `ActivityRepository.findDue(today: LocalDate): List<Activity>` — `PLANNED`, `startDate ≤ today`, ohne Eintrag, unsortiert.
  - `ActivityRows.activitiesWhere`: Left Join
    `.join(LeisureDiaryEntriesTable, JoinType.LEFT, LeisureActivitiesTable.id, LeisureDiaryEntriesTable.activityId)`
    und `diaryEntryId = row.getOrNull(LeisureDiaryEntriesTable.id)?.let(::DiaryEntryId)` in `toActivity`.
  - `hasUpcoming`: zusätzlich nur Aktivitäten **ohne** Eintrag zählen — gleicher Left Join plus
    `LeisureDiaryEntriesTable.id.isNull()`. (Kein `notInSubQuery`: eine `NULL`-`activity_id` in der Unterabfrage macht
    `NOT IN` für alle Zeilen unbekannt.)
  - `ExposedActivityRepository.updatePlanned`: vor dem Update prüfen, ob ein Eintrag mit dieser `activity_id` existiert →
    `ActivityChange.COMPLETED` ohne Schreiben (gilt für `reschedule` und `cancel`). Reihenfolge: nicht gefunden →
    `NOT_FOUND`, erledigt → `COMPLETED`, nicht `PLANNED` → `WRONG_STATE`.
  - `findDue`: `activitiesWhere((status eq PLANNED) and (startDate lessEq today.toString()) and LeisureDiaryEntriesTable.id.isNull())`
    — ISO-Datumsstrings sind lexikografisch sortierbar (wie `lastDate greaterEq` in `findFrom`).
  - `ActivityService`: `requireChanged` behandelt `COMPLETED -> Conflict(COMPLETED_LOCKED)` mit
    `const val COMPLETED_LOCKED = "Der Termin ist bereits erledigt"`; neue Methode
    `suspend fun due(actor: Actor): List<Activity>` (Eltern, sonst 403) = `activities.findDue(today(clock)).chronological()`.
  - Idee löschen bleibt unverändert: `plannedOf` umfasst auch erledigte (Status `PLANNED`) und zieht sie aus dem Kalender
    zurück; die Einträge bleiben durch `SET NULL`.
  - Fakes: `InMemoryActivityRepository` bekommt `var diary: InMemoryDiaryRepository? = null`; `withCurrentIdea()` setzt
    `diaryEntryId = diary?.entryOf(id)`; `changePlanned` liefert `COMPLETED`, wenn ein Eintrag existiert; `hasUpcoming`
    ignoriert erledigte; `findDue` analog; `removeWithIdea` ruft `diary?.detach(ideaId, activityIds)` (setzt `ideaId`/`activityId` auf `null`).
- **MIRROR**: REPOSITORY_PATTERN, ERROR_HANDLING.
- **IMPORTS**: `org.jetbrains.exposed.v1.core.JoinType`, `org.jetbrains.exposed.v1.core.isNull`, `org.jetbrains.exposed.v1.core.lessEq`.
- **GOTCHA**: `activitiesWhere` wird auch von `plannedOf`/`publishPlanned` genutzt — der Left Join darf keine Zeilen
  verdoppeln (`activity_id` ist `UNIQUE`, also höchstens ein Treffer). Die Kalender-Republikation bei Ideenänderung
  betrifft weiter auch erledigte Termine (gewollt: Titel im Kalender aktuell).
- **VALIDATE**: neue Tests in `ActivityServiceTest` (`REQ-LEIS-020 completed activity cannot be moved or cancelled`,
  `REQ-LEIS-020 due lists past planned activities without entry for parents only`) und in
  `ExposedActivityRepositoryTest` (`findDue`, `diaryEntryId` gesetzt, `hasUpcoming` ignoriert erledigte). Alle bestehenden Aktivitätstests grün.

### Task 6: Persistenz `ExposedDiaryRepository`
- **ACTION**: `persistence/DiaryTables.kt`, `persistence/DiaryRows.kt`, `persistence/ExposedDiaryRepository.kt` + Test.
- **IMPLEMENT**:
  - Tabellenobjekte `LeisureDiaryEntriesTable("leisure_diary_entries")`, `LeisureDiaryParticipantsTable`,
    `LeisureDiaryRatingsTable` mit Spalten aus Task 2 (Längen wie `LeisureTables.kt`; `comment` varchar 200, `mood` varchar 10).
    Konstanten wie in `LeisureTables.kt` (dort `private` — eigene `private const val` in `DiaryTables.kt` oder die
    bestehenden auf `internal` heben; Letzteres bevorzugt, DRY).
  - `DiaryRows.kt`: `internal fun JdbcTransaction.entriesWhere(condition: Op<Boolean>?): List<DiaryEntry>` — Einträge,
    Teilnehmende (`position` ASC) und Bewertungen (`rated_at` ASC, `member_id` ASC) je ein Query mit `inList`, gruppiert
    (Muster `activitiesWhere`, kein N+1).
  - `complete(...)` in einem `dbQuery`: `activitiesWhere(LeisureActivitiesTable.id eq activityId.value).firstOrNull()`
    ?: `ActivityNotFound`; `activity.completionBlocker(today)?.let { return@dbQuery it }`; Insert Eintrag (Kopie von
    `ideaTitle`, `ideaEmoji`, Schedule-Spalten, `idea_id`, `activity_id`, `completed_by`, `completed_at`); Teilnehmende;
    `LeisureIdeaVotesTable.deleteWhere { ideaId eq activity.ideaId.value }`; `Completed(entriesWhere(id).single())`.
  - `rate`: Existenz prüfen → `false`; sonst `LeisureDiaryRatingsTable.upsert { … }`.
  - `delete`: `deleteWhere { id eq … } > 0` (Kaskade entfernt Teilnehmende und Bewertungen).
  - Schedule-Spalten schreiben/lesen wie `setSchedule`/`toActivity` in `ActivityRows.kt` (ggf. kleinen Helfer
    `scheduleOf(start, startTime, end, endTime)` extrahieren und beide nutzen lassen).
- **MIRROR**: REPOSITORY_PATTERN (`ExposedActivityRepository.plan`), upsert aus `ExposedRecipeNoteRepository`.
- **IMPORTS**: `org.jetbrains.exposed.v1.jdbc.upsert`, `deleteWhere`, `insert`, `selectAll`; `de.familyplanner.core.persistence.dbQuery`.
- **GOTCHA**: Kein Domänenereignis aufzeichnen. Zeitstempel als Epoch-Millis. `dbQuery`-Pool = 1, also ist
  „prüfen, dann schreiben“ sicher; der `UNIQUE`-Index ist die zweite Absicherung gegen Doppel-Einträge.
- **VALIDATE**: `ExposedDiaryRepositoryTest` (Muster `ExposedActivityRepositoryTest`, echte SQLite in `@TempDir`):
  - `REQ-LEIS-020 completing copies the activity, stores participants and clears the idea's votes`
  - `REQ-LEIS-020 second completion is AlreadyCompleted and a future activity NotYetHappened, cancelled Cancelled`
  - `REQ-LEIS-020 deleting the entry reopens the activity` (Activity.diaryEntryId wieder null, `findDue` listet sie)
  - `REQ-LEIS-021 rating twice replaces the first; ratings ordered by time`
  - `REQ-LEIS-023 entry survives deletion of its idea with ideaId and activityId null` (Idee via `ExposedIdeaRepository.delete`)
  - Mitglied löschen entfernt seine Bewertung und Teilnahme, Eintrag bleibt; `completed_by` wird `null`.

### Task 7: `DiaryService` + Unit-Tests
- **ACTION**: `diary/DiaryService.kt`, Fake `InMemoryDiaryRepository`, `LeisureFixture` erweitern, `DiaryServiceTest`.
- **IMPLEMENT**:
  ```kotlin
  /** Diary of completed activities (REQ-LEIS-020, -021, -023). Order of checks: role, input, existence, state. */
  class DiaryService(
      private val diary: DiaryRepository,
      private val members: MemberRepository,
      private val clock: Clock,
      private val newId: () -> String = { UUID.randomUUID().toString() },
  ) {
      suspend fun complete(actor: Actor, activityId: ActivityId, participantIds: List<String>): DiaryEntry  // parent; validatedParticipants; outcome -> 404/409
      suspend fun list(): List<DiaryEntry> = diary.findAll().newestFirst()
      suspend fun get(id: DiaryEntryId): DiaryEntry                                                      // 404
      suspend fun rate(actor: Actor, id: DiaryEntryId, mood: Mood, comment: String?): DiaryEntry          // normalizedComment; false -> 404
      suspend fun delete(actor: Actor, id: DiaryEntryId)                                                  // parent; false -> 404
  }
  ```
  Meldungen: `"Termin nicht gefunden"`, `"Ein abgesagter Termin kann nicht erledigt werden"`,
  `"Der Termin hat noch nicht stattgefunden"`, `"Der Termin ist bereits erledigt"`, `"Tagebucheintrag nicht gefunden"`,
  `"Nur für Eltern"`. Logs: `Diary entry created: {} activity {} by {}`, `Diary entry rated: {} by {}`, `Diary entry deleted: {} by {}`.
  `InMemoryDiaryRepository(activities: InMemoryActivityRepository, ideas: InMemoryIdeaRepository)` setzt im `init`
  `activities.diary = this`; `complete` nutzt `activities.findById` + `completionBlocker` und leert die Stimmen über
  eine neue Fake-Methode `ideas.clearVotes(ideaId)`; `entryOf(activityId)`, `detach(...)` für Task 5.
- **MIRROR**: SERVICE_PATTERN, ERROR_HANDLING, LOGGING_PATTERN.
- **GOTCHA**: `requireParent` vor `validatedParticipants` (403 vor 400). Kommentar nicht loggen. `ActivityService` und
  `DiaryService` bleiben getrennt; `ActivityService.due` liegt bei den Aktivitäten, weil es Aktivitäten liefert.
- **VALIDATE**: `DiaryServiceTest` (Fixture-Uhr Mo 2026-12-14):
  - `REQ-LEIS-020 parent completes a past activity, the entry exists and the idea's votes are reset`
  - `REQ-LEIS-020 completing a future activity is rejected with 409` / `… twice is 409` / `… cancelled is 409` / `unknown 404`
  - `REQ-LEIS-020 children cannot complete (403) even with invalid participants` / `empty participants 400`
  - `REQ-LEIS-020 participants may differ from the planned ones`
  - `REQ-LEIS-021 a child rates LOVED with a sentence and everyone sees it with member id`
  - `REQ-LEIS-021 rating again replaces the rating` / `non-participant may rate` / `comment over 200 is 400` / `blank comment stored as null`
  - `REQ-LEIS-023 list is newest first` / `entry stays after its idea is deleted, without ideaId`
  - `REQ-LEIS-020 parent deletes an entry and the activity is due again; child gets 403`

### Task 8: Web-Schicht und Wiring
- **ACTION**: `web/DiaryRoutes.kt`, `web/DiaryApiMappers.kt`; `ActivityRoutes.kt`, `ActivityApiMappers.kt`, `LeisureModule.kt`, `Application.kt`.
- **IMPLEMENT**:
  - `fun Route.diaryRoutes(diary: DiaryService)` in `authenticate(AUTH_DEVICE)`:
    - `post("/api/v1/leisure/activities/{activityId}/completion")` → `requireParent()`, `receive<CompleteActivityRequest>()`, `201`.
    - `get("/api/v1/leisure/diary")`, `get("/api/v1/leisure/diary/{entryId}")`.
    - `put("/api/v1/leisure/diary/{entryId}/ratings/mine")` → `receive<RateDiaryEntryRequest>()`, `Mood.valueOf(request.mood.name)`.
    - `delete("/api/v1/leisure/diary/{entryId}")` → `requireParent()`, `204`.
  - `activityRoutes`: `get("/api/v1/leisure/activities/due") { call.requireParent(); … activities.due(actor) }` —
    **vor** den `{activityId}`-Routen registrieren (Lesbarkeit; Ktor bevorzugt ohnehin konstante Segmente).
  - `Activity.toApi()`: `diaryEntryId = diaryEntryId?.value`.
  - `DiaryEntry.toApi()`: Zeiten als `Instant.toString()`, Daten `LocalDate.toString()`, Uhrzeiten `formatTime`.
  - `LeisureModule`: `single<DiaryRepository> { ExposedDiaryRepository(get()) }`, `single { DiaryService(get(), get(), clock) }`.
  - `Application.kt`: Import `de.familyplanner.leisure.diary.DiaryService`, `de.familyplanner.leisure.web.diaryRoutes`;
    `diaryRoutes(get<DiaryService>())` nach `activityRoutes`.
- **MIRROR**: ROUTES_PATTERN, `ActivityApiMappers.kt`.
- **GOTCHA**: Ungültige `mood`-Werte scheitern schon beim Deserialisieren → 400 über das bestehende Fehler-Plugin (in
  API-Tests `invalidRequestExpected = true`). `uuidParameter("entryId")` liefert 400 bei ungültiger UUID.
  Das globale Rate-Limit gilt automatisch.
- **VALIDATE**: `./gradlew :app:test --tests '*LeisureDiaryApiTest' --tests '*LeisureActivitiesApiTest'`.

### Task 9: API-Tests
- **ACTION**: `backend/app/src/test/kotlin/de/familyplanner/app/LeisureDiaryApiTest.kt`; Ergänzung in `LeisureActivitiesApiTest`.
- **IMPLEMENT** (Uhr `FIXED_NOW` = Mi 2026-10-14; Termine in der Vergangenheit sind erlaubt):
  - `REQ-LEIS-020 parent completes a past activity, the entry is in the diary and the idea has no votes` (Kind gibt vorher 👍)
  - `REQ-LEIS-020 future 409, second completion 409, child 403, unknown 404, empty participants 400`
  - `REQ-LEIS-020 due lists the past activity until it is completed; child gets 403`
  - `REQ-LEIS-020 completed activity reports diaryEntryId and cannot be cancelled (409)`
  - `REQ-LEIS-021 child rates, parent sees the rating; rating again replaces it; invalid mood 400`
  - `REQ-LEIS-023 diary lists entries newest first; entry stays after idea deletion with ideaId null`
  - `REQ-LEIS-020 parent deletes an entry (204), child 403, entry then 404 and activity due again`
- **MIRROR**: TEST_STRUCTURE (API), Hilfsfunktionen `idea`, `plan`, `input` aus `LeisureActivitiesApiTest` (bei Bedarf in
  `ApiTestSupport.kt` heben statt kopieren).
- **VALIDATE**: alle Requests/Responses bestehen die Vertragsprüfung.

### Task 10: Dokumentation
- **ACTION**: `docs/03-design/leisure.md`, `docs/04-verification/traceability.md`, PRD-Phasentabelle.
- **IMPLEMENT**:
  - `leisure.md`: Anforderungen-Absatz um REQ-LEIS-020, -021, -023 (Phase 3a) ergänzen; Abschnitt Aktivitäten:
    „Phase 3 ergänzt `DONE`…“ ersetzen durch „Erledigt ist abgeleitet (Eintrag mit `activity_id`), kein DB-Status — Grund
    siehe Tagebuch“; Tabellenzeilen Verschieben/Absagen (`409` wenn erledigt) und Löschsperre (erledigte zählen nicht).
    Neuer Abschnitt **„Tagebuch (Phase 3a)“** mit den Regeln aus „Product Decisions“ (Erledigen, Kopie, Teilnehmende,
    Bewertung, Sortierung, Rechte, Löschen, Idee gelöscht, kein Ereignis), Schnittstellen-Liste um die neuen Endpunkte,
    DB-Tabellen um `V20__leisure_diary.sql`, Tests-Liste um die neuen Klassen; Verweis auf ADR-0023 für 3c.
  - `traceability.md`: Zeilen REQ-LEIS-020, -021, -023 nach REQ-LEIS-011 einfügen (Design: leisure, ADR-0023 bei 020/023;
    Unit/Integration: die Testklassen oben; E2E: „manuell: Abnahme LEIS Phase 3b“; Status „umgesetzt (Backend)“).
    REQ-LEIS-022: Zeile mit Status „geplant (Teil 3c)“, Design ADR-0023.
  - PRD-Phasentabelle: Spalte PRP Plan bei Phase 3 auf „3a umgesetzt: `.claude/PRPs/plans/completed/tagebuch-backend.plan.md`,
    Bericht `.claude/PRPs/reports/tagebuch-backend-report.md`“ (Status bleibt `in-progress`, bis 3b und 3c fertig sind).
- **VALIDATE**: Links prüfen (`grep -n "0023" docs -r`), keine toten relativen Pfade.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `completionBlocker` | Start = heute / gestern / morgen | null / null / `NotYetHappened` | ja (Grenze heute) |
| `completionBlocker` | mehrtägig Sa–So, heute Sa | null | ja |
| `completionBlocker` | abgesagt + Zukunft | `Cancelled` | ja (Vorrang) |
| `normalizedComment` | `"  "`, 200 Zeichen, 201 Zeichen | null, ok, Validation | ja |
| `DiaryService.complete` | Kind | 403 vor 400 | ja |
| `DiaryService.complete` | Teilnehmende ≠ eingeplante | Eintrag mit bestätigten | nein |
| `DiaryService.rate` | zweimal | eine Bewertung, neuer Inhalt | nein |
| `ActivityService.reschedule/cancel` | erledigter Termin | 409 „bereits erledigt“ | ja |
| `ActivityService.due` | vergangener + heutiger + zukünftiger + erledigter + abgesagter | nur vergangener + heutiger | ja |
| `newestFirst` | gleiche Startdaten | nach `completedAt` absteigend | ja |

### Edge Cases Checklist
- [x] Leere Teilnehmendenliste → 400
- [x] 21 Teilnehmende / unbekanntes Mitglied → 400 (`validatedParticipants`)
- [x] Ungültige `mood` / Kommentar > 200 → 400
- [x] Doppeltes Erledigen (auch gleichzeitig: Pool 1 + `UNIQUE`) → 409
- [x] Idee gelöscht → Eintrag bleibt, `ideaId`/`activityId` null; Kalender zieht Termin zurück
- [x] Mitglied gelöscht → Bewertung/Teilnahme weg, Eintrag bleibt
- [x] Eintrag gelöscht → Termin wieder offen, 👍 bleiben leer
- [x] Kind: Erledigen/Löschen/offene Termine → 403
- N/A Netzwerkfehler (Backend)

---

## Validation Commands

### Static Analysis
```bash
cd backend && ./gradlew ktlintCheck detekt
```
EXPECT: keine Befunde (Funktionen < 50 Zeilen, keine Magic Numbers — Grenzen als `const val`).

### Unit Tests
```bash
cd backend && ./gradlew :leisure:test
```
EXPECT: alle grün, inkl. bestehender Ideen-/Aktivitätstests.

### Full Test Suite
```bash
cd backend && ./gradlew check koverVerify
```
EXPECT: keine Regression, Coverage-Schwelle gehalten (wie CI `.github/workflows/backend.yml`).

### Database Validation
```bash
cd backend && ./gradlew :leisure:test --tests '*ExposedDiaryRepositoryTest'
```
EXPECT: Flyway wendet `V20__leisure_diary.sql` an; FK-Aktionen (SET NULL/CASCADE) wie getestet.

### Manual Validation
- [ ] `cd backend && ./gradlew :app:run` (oder Testinstanz, ADR-0015), mit Eltern-Token: Idee anlegen, in der Vergangenheit
      einplanen, `GET /activities/due` zeigt sie, `POST …/completion` → 201, `GET /diary` zeigt den Eintrag,
      `GET /ideas/{id}` hat keine 👍 mehr, `PUT …/ratings/mine` als Kind, `DELETE /diary/{id}` als Elternteil → Termin wieder in `due`.
- [ ] Ältere App (2b) gegen das neue Backend: Ideen/Termine/Kalender funktionieren unverändert (`diaryEntryId` wird ignoriert).

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt
- [ ] Alle Validierungsbefehle grün
- [ ] Tests mit REQ-ID im Namen, Vertragsprüfung in allen API-Tests
- [ ] Keine Lint-/Detekt-Befunde
- [ ] OpenAPI `0.15.0`, nur additive Änderungen an bestehenden Schemas
- [ ] Moduldesign und Traceability aktualisiert

## Completion Checklist
- [ ] Code folgt den gefundenen Mustern (Outcome-Typen, `dbQuery`, Mapper, Routen)
- [ ] Fehlerbehandlung über `AppException`, Prüfreihenfolge Rolle → Eingabe → Existenz → Zustand
- [ ] Logging nur mit IDs
- [ ] Keine hartcodierten Grenzen außerhalb von `const val`
- [ ] Kein Foto-Code, kein App-Code
- [ ] Self-contained — keine Rückfragen nötig

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Left Join in `activitiesWhere` verändert bestehende Abfragen | M | M | `activity_id UNIQUE` → höchstens ein Treffer; bestehende Aktivitätstests müssen unverändert grün sein |
| Vertragsprüfung wertet `/activities/due` als `{activityId}` | L | L | Fallback `GET /api/v1/leisure/diary/due` (Task 1 GOTCHA) |
| FK-Aktion `SET NULL` bei kaskadiertem Löschen der Idee greift nicht wie erwartet | L | H | Expliziter Repo-Test (Task 6); bei Fehlschlag in `ExposedIdeaRepository.delete` vor dem Löschen `activity_id`/`idea_id` der Einträge selbst auf `NULL` setzen |
| Kotlin-Namenskollision generierter Modelle (`DiaryEntry`, `Mood`) mit Domäne | H | L | Import-Alias wie `ApiActivity` |
| Datei-/Funktionslängen (Detekt) in `ExposedDiaryRepository` | M | L | Hilfsfunktionen nach `DiaryRows.kt` |

## Notes
- Teil 3b (App) braucht: offene Termine für Eltern mit „Erledigt“-Dialog (Teilnehmende vorbelegt mit den eingeplanten),
  Tagebuchliste/-detail, Bewertung, Löschen (Eltern), „Nochmal machen“ → Idee (`ideaId`), evtl. Hinweis „neuer
  Tagebucheintrag“ über Abgleich (ADR-0013). Teil 3c: ADR-0023 umsetzen.
- Phase 4 (Testbetrieb) läuft parallel; frühere Aktivitäten trägt ein Elternteil nach (in der Vergangenheit einplanen → erledigen).
- Umsetzung in einer **neuen Session** (Sonnet): `/ecc:prp-implement .claude/PRPs/plans/tagebuch-backend.plan.md`.
