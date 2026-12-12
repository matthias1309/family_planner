# Plan: Kalender & Einplanen – Backend/API (LEIS Phase 2a)

## Summary
Eltern planen freigegebene Ideen als **Aktivitäten** ein (Modul `leisure`), verschieben und sagen sie ab. Ein neues
Feature-Modul `calendar` zeigt alle Termine: freie Termine der Eltern und Abbilder der Aktivitäten, die `leisure` über
quellen-neutrale Domänenereignisse in `core` veröffentlicht (ADR-0022). Eine Idee mit kommendem Termin ist nicht mehr
löschbar. Die App (Kalenderansicht, Einplanen-Dialog, Hinweise, Offline, „Als Nächstes“) folgt in Phase 2b.

## User Story
Als Elternteil möchte ich eine beliebte Idee als Termin einplanen, verschieben oder absagen und eigene Termine wie
„Oma kommt“ eintragen, damit alle in einem Familienkalender sehen, was ansteht.

## Problem → Solution
Ideen haben keine Termine, es gibt keinen Kalender → `leisure_activities` mit Einplanen/Ändern/Absagen,
Ereignisse `schedule.entry.published/withdrawn.v1`, Modul `calendar` mit freien Terminen und Abfrage per Zeitraum.

## Metadata
- **Complexity**: Large (neues Gradle-Modul, Erweiterung `leisure` und `core`, ≈ 30 neue Dateien)
- **Source PRD**: `docs/01-requirements/leisure.prd.md`
- **PRD Phase**: 2 „Kalender & Einplanen“ → Teil 2a Backend/API (2b App folgt)
- **Requirements**: REQ-LEIS-010, REQ-LEIS-011 (ohne Hinweis-Anzeige), REQ-LEIS-003 Kriterium 4 (Löschsperre),
  REQ-CAL-002, REQ-CAL-003; Datenbasis für REQ-CAL-001, -004, -005 und den Hinweis in REQ-LEIS-011 (Anzeige in 2b)
- **ADR**: [ADR-0022](../../../../docs/02-architecture/adr/0022-calendar-module-entry-sources.md) — in dieser Planung angelegt
- **Estimated Files**: ≈ 30 neu, ≈ 14 geändert

---

## UX Design

N/A — Backend/API. Kalenderliste, Monatsübersicht, Einplanen-Dialog, Hinweise, Offline-Stand und Karte auf „Heute“ baut
Phase 2b auf diesen Endpunkten.

### Interaction Changes (API)
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| `POST /api/v1/leisure/ideas/{ideaId}/activities` | – | Idee einplanen (Eltern) | 201 `Activity`; nur `APPROVED`-Ideen, sonst 409 |
| `GET /api/v1/leisure/activities` | – | Kommende Aktivitäten (alle Rollen) | `PLANNED` **und** `CANCELLED` mit Enddatum ≥ heute; Basis für „nächster Termin an der Idee“ und Hinweise (2b) |
| `PUT /api/v1/leisure/activities/{activityId}` | – | Verschieben / Teilnehmende ändern (Eltern) | nur `PLANNED`, sonst 409 |
| `POST /api/v1/leisure/activities/{activityId}/cancellation` | – | Absagen (Eltern) | `PLANNED` → `CANCELLED`; erneut → 409 |
| `DELETE /api/v1/leisure/ideas/{ideaId}` | löscht immer | 409, wenn ein kommender `PLANNED`-Termin existiert | REQ-LEIS-003 Kriterium 4; vergangene Termine werden mitgelöscht und aus dem Kalender entfernt |
| `PUT /api/v1/leisure/ideas/{ideaId}` | ändert Idee | zusätzlich: Titel/Symbol landen in allen `PLANNED`-Kalendereinträgen der Idee | Ereignis `published` je Aktivität |
| `GET /api/v1/calendar/entries?from=&to=` | – | Einträge im Zeitraum (alle Rollen) | Überlappung; ≤ 366 Tage |
| `GET /api/v1/calendar/entries/{entryId}` | – | Ein Eintrag | 404 |
| `POST /api/v1/calendar/entries` | – | Freien Termin anlegen (Eltern) | 201 |
| `PUT /api/v1/calendar/entries/{entryId}` | – | Freien Termin ändern (Eltern) | Eintrag einer Quelle → 409 |
| `DELETE /api/v1/calendar/entries/{entryId}` | – | Freien Termin löschen (Eltern) | 204; Eintrag einer Quelle → 409 |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/02-architecture/adr/0022-calendar-module-entry-sources.md` | all | **Die Architekturentscheidung dieser Phase** |
| P0 | `docs/01-requirements/leisure.prd.md` | „Fachliche Regeln“ (Einplanen, Kalender), REQ-LEIS-010/011, REQ-CAL-001–005 | Regeln, Abnahmekriterien |
| P0 | `docs/02-architecture/adr/0016-domain-events-outbox.md`, `0010-backend-feature-modules.md` | all | Outbox, neues Modul |
| P0 | `backend/core/src/main/kotlin/de/familyplanner/core/events/` (alle 4 Dateien) | all | Ereignistypen, Codec, `recordEvent`, Dispatcher |
| P0 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/` (alle Dateien) | all | Zu erweiterndes Modul; Stil für das neue Modul `calendar` |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedMealPlanRepository.kt` | 155–186 | `recordEvent` im selben `dbQuery` wie die Änderung |
| P0 | `backend/meals/src/main/kotlin/de/familyplanner/meals/plan/CookingConfirmationService.kt` | all | `EventNotifier.dispatchPending()` nach Commit, Fehler nur loggen |
| P1 | `backend/gamification/src/main/kotlin/de/familyplanner/gamification/ledger/PointsEventHandler.kt` | all | Idempotenter Abonnent, `null`-Ereignis ignorieren |
| P1 | `backend/gamification/src/test/kotlin/de/familyplanner/gamification/persistence/PointsSubscriptionTest.kt` | all | Abonnement-Integrationstest mit echtem Dispatcher, Cursor löschen = Neuzustellung |
| P1 | `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RequestParsing.kt` | all | `parseDate`/`parseTime`/`formatTime` → werden nach `core` verschoben (Task 2) |
| P1 | `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | 107–160 | Koin-Module, Abonnement vor erstem Request, Routen |
| P1 | `backend/app/src/test/kotlin/de/familyplanner/app/ApiTestSupport.kt` + `LeisureIdeasApiTest.kt` | all | `call(...)` mit Vertragsprüfung, `setupFamilyWithChild`, `addPairedChild`, `memberIdOf` |
| P2 | `api/openapi.yaml` | 1–30 (Tags), 1549–1725 (leisure-Pfade), 1755–1775 (Parameter), 2090–2130 (Datum/Uhrzeit), 3215–3339 (Schemas) | Vertragsstil |
| P2 | `docs/03-design/leisure.md`, `docs/04-verification/traceability.md` (Zeilen 80–85) | all | Doku-Format |

## External Documentation

No external research needed — feature uses established internal patterns (Ktor, Exposed v1 DSL, Flyway, Koin,
Outbox aus ADR-0016, `java.time`).

---

## Patterns to Mirror

### EVENT_TYPE + CODEC
```kotlin
// SOURCE: backend/core/src/main/kotlin/de/familyplanner/core/events/DomainEvents.kt:20-29
@Serializable
data class CookingConfirmed(
    val dishId: String,
    val memberId: String,
    val dishName: String,
    val date: String,
    val confirmedBy: String,
    val confirmedAt: Long,
) : DomainEvent
// SOURCE: backend/core/src/main/kotlin/de/familyplanner/core/events/DomainEventCodec.kt:7-28
const val COOKING_CONFIRMED = "cooking.confirmed.v1"
fun encode(event: DomainEvent) = when (event) { ...; is CookingConfirmed -> COOKING_CONFIRMED to json.encodeToString(event) }
fun decode(type: String, payload: String) = when (type) { ...; COOKING_CONFIRMED -> json.decodeFromString<CookingConfirmed>(payload); else -> null }
```
Payload nur aus Primitiven (`String`, `Long`, `List<String>`), Daten als `yyyy-MM-dd`, Uhrzeiten als `HH:mm`, Zeitpunkte
als Epoch-Millis.

### RECORD_IN_SAME_TRANSACTION
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/persistence/ExposedMealPlanRepository.kt:161-186
dbQuery(db) {
    val changed = MealDishesTable.update({ ... }) { ... }
    if (changed == 0) return@dbQuery cookOutcomeOf(id)
    val row = MealDishesTable.selectAll().where { MealDishesTable.id eq id.value }.single()
    recordEvent(CookingConfirmed(...), at)
    CookOutcome.CONFIRMED
}
```

### DISPATCH_AFTER_COMMIT
```kotlin
// SOURCE: backend/meals/src/main/kotlin/de/familyplanner/meals/plan/CookingConfirmationService.kt:44-55
private suspend fun notifySubscribers() {
    try {
        events.dispatchPending()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (@Suppress("TooGenericExceptionCaught") failure: Exception) {
        log.error("Event delivery failed", failure)
    }
}
```
Das ist die dritte Kopie dieses Blocks → in Task 3 als `EventNotifier.dispatchSafely()` nach `core` ziehen und in
`leisure` nutzen (`tasks`/`meals` bleiben unverändert, kein Umbau außerhalb des Auftrags).

### SUBSCRIBER (idempotent)
```kotlin
// SOURCE: backend/gamification/src/main/kotlin/de/familyplanner/gamification/ledger/PointsEventHandler.kt:24-49
suspend fun handle(stored: StoredEvent) {
    val credit = when (val event = stored.event) {
        is TaskAccepted -> ...
        is CookingConfirmed -> ...
        null -> return
    }
    book(stored.seq, credit)
}
// SOURCE: backend/gamification/src/main/kotlin/de/familyplanner/gamification/GamificationModule.kt:26
const val POINTS_SUBSCRIBER = "gamification.points"
// SOURCE: backend/app/src/main/kotlin/de/familyplanner/app/Application.kt:121-123
// Subscribe before the first request and before the catch-up delivery below (ADR-0016).
val pointsHandler = get<PointsEventHandler>()
get<DomainEventDispatcher>().subscribe(POINTS_SUBSCRIBER) { pointsHandler.handle(it) }
```
`when` über einen `sealed interface` braucht `else -> return` für fremde Typen (es gibt jetzt vier Typen).

### NAMING / VALIDATION / ACTOR
```kotlin
// SOURCE: backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/Idea.kt:8-17, 58-69
const val IDEA_TITLE_MAX = 40
@JvmInline value class IdeaId(val value: String)
fun validated(input: IdeaInput): IdeaInput {
    val title = validatedName(input.title, "Titel", IDEA_TITLE_MAX)
    val note = input.note?.trim()?.takeIf { it.isNotEmpty() }
    if (note != null && note.length > IDEA_NOTE_MAX) throw AppException.Validation("Notiz darf höchstens $IDEA_NOTE_MAX Zeichen lang sein")
    ...
}
// SOURCE: backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/IdeaApiMappers.kt:17
fun DevicePrincipal.toActor() = Actor(memberId, role)
```
Jedes Modul hat ein eigenes `Actor` (`leisure/idea/Actor.kt` kopieren nach `calendar/entry/Actor.kt`).

### ERROR_HANDLING
`AppException.Validation` → 400, `Forbidden` → 403 („Nur für Eltern“ als Standardtext), `NotFound` → 404, `Conflict` → 409
(`core/error/AppException.kt`). **Reihenfolge:** Rolle (403, in der Route per `call.requireParent()` **vor** dem Body) →
Eingabe (400) → Existenz (404) → Zustand (409). Deutsche Meldungen, englischer Code.

### LOGGING
```kotlin
// SOURCE: backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaService.kt:24,56
private val log = LoggerFactory.getLogger(IdeaService::class.java)
log.info("Idea created: {} by {} status {}", idea.id.value, actor.id.value, idea.status)
```
Je schreibender Aktion eine `info`-Zeile nur mit IDs (kein Titel, keine Notiz). Abonnent: `debug` bei Wiederholung.

### CONDITIONAL_UPDATE
```kotlin
// SOURCE: backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedIdeaRepository.kt:161-180
private fun JdbcTransaction.outcome(changed: Int, id: IdeaId): IdeaChange =
    when {
        changed > 0 -> IdeaChange.CHANGED
        statusOf(id) == null -> IdeaChange.NOT_FOUND
        else -> IdeaChange.WRONG_STATE
    }
```
`dbQuery` = eine Transaktion; Pool-Größe 1 + `SERIALIZABLE` → bedingte `UPDATE`s und „prüfen, dann löschen“ in einem
`dbQuery` sind race-frei.

### ROUTES
```kotlin
// SOURCE: backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/IdeaRoutes.kt:34-45, 71-77, 101-110
fun Route.ideaRoutes(ideas: IdeaService, reviews: IdeaReviewService, votes: IdeaVoteService) {
    authenticate(AUTH_DEVICE) { ideaCrudRoutes(ideas); reviewRoutes(reviews); voteRoutes(votes) }
}
post("/api/v1/leisure/ideas/{ideaId}/approval") {
    call.requireParent()
    val actor = call.actor()
    ...
}
private fun ApplicationCall.ideaId() = IdeaId(uuidParameter("ideaId"))
private suspend fun ApplicationCall.respondIdea(idea: Idea, status: HttpStatusCode = HttpStatusCode.OK) =
    respond(status, IdeaResponse(success = true, data = idea.toApi()))
```
Query-Parameter lesen wie `backend/tasks/src/main/kotlin/de/familyplanner/tasks/web/TaskRoutes.kt:150-160`
(`request.queryParameters["…"] ?: …`).

### TESTS
```kotlin
// SOURCE: backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/LeisureFixture.kt
class LeisureFixture(start: Instant = Instant.parse("2026-12-14T10:00:00Z")) {
    val clock = MutableClock(start)
    val members = InMemoryMemberRepository()
    val ideaRepository = InMemoryIdeaRepository()
    val ideas = IdeaService(ideaRepository, clock) { "idea-${++nextId}" }
    suspend fun parent(): Actor = Actor(members.create(aMember(role = Role.PARENT)).id, Role.PARENT)
}
// SOURCE: backend/gamification/src/test/kotlin/de/familyplanner/gamification/persistence/PointsSubscriptionTest.kt:41-80
db = DatabaseFactory.create(dir.resolve("t.db"), clock)
dispatcher = DomainEventDispatcher(db); dispatcher.subscribe(POINTS_SUBSCRIBER, handler::handle)
dispatcher.dispatchPending(); dbQuery(db) { EventCursorsTable.deleteAll() }; dispatcher.dispatchPending()   // Neuzustellung
// SOURCE: backend/app/src/test/kotlin/de/familyplanner/app/ApiTestSupport.kt:47-67
client.call(HttpMethod.Post, path, family.parentToken, body)   // validiert Request + Response gegen openapi.yaml
```
Testnamen mit REQ-ID: `` `REQ-LEIS-010 parent plans an approved idea`() ``. Fixture-Start `2026-12-14T10:00:00Z`
= Montag 11:00 in Berlin; „heute“ ist `2026-12-14`.

---

## Design Decisions (in dieser Phase getroffen)

Mit dem Nutzer geklärt (2026-12-12): **(a)** Startzeit optional, Endzeit optional (nur mit Startzeit). **(b)** Einplanen
auch für vergangene Daten erlaubt (Nachtragen für Phase 3). **(c)** Eine Idee darf mehrere kommende Termine haben.
**(d)** Freier Termin: Titel, Datum/Uhrzeit, Symbol optional (Standard 📅), Teilnehmende (Standard: alle — die App
wählt alle vor), Notiz optional ≤ 500.

| Thema | Entscheidung | Begründung |
|---|---|---|
| Besitz | Aktivität gehört `leisure` (`leisure_activities`), Kalender hält eine Kopie | ADR-0022 Nr. 2 |
| Ereignisse | `schedule.entry.published.v1` (voller Stand, Anlegen und jede Änderung), `schedule.entry.withdrawn.v1` | ADR-0022 Nr. 3; quellen-neutral |
| Schlüssel im Kalender | (`source`, `sourceId`) eindeutig; `source = "leisure"`, `sourceId` = Aktivitäts-ID, `targetType = "leisure.idea"`, `targetId` = Ideen-ID | Rücksprung zur Idee (REQ-CAL-001 Kriterium 3) |
| `Schedule` (in `core.time`) | `startDate`; `endDate?` (≥ `startDate`, gleich → `null`); `startTime?`; `endTime?` nur mit `startTime`; am selben Tag `endTime > startTime`; mehrtägig mit Uhrzeiten erlaubt (Sa 10:00 – So 18:00). Jahre 2000–2100 | REQ-LEIS-010; Antwort (a); eine Regel für beide Module |
| Zeitzone | `FAMILY_ZONE = Europe/Berlin` in `core.time`; „heute“ = `LocalDate.now(clock.withZone(FAMILY_ZONE))`. Keine Instants für Termine | ADR-0022 Nr. 5 |
| Vergangenheit | Einplanen und Verschieben in die Vergangenheit erlaubt | Antwort (b) |
| Mehrere Termine | beliebig viele `PLANNED` je Idee | Antwort (c) |
| Einplanbar | nur `APPROVED`-Ideen; sonst 409 „Nur freigegebene Ideen können eingeplant werden“ | REQ-LEIS-010 |
| Teilnehmende | `participantIds` Pflicht, 1–20, Duplikate entfernt, jede ID muss ein vorhandenes Mitglied sein (sonst 400 „Unbekanntes Mitglied“); Reihenfolge wie Mitgliederliste (`MemberRepository.findAll()`) | PRD „Standard: alle“ macht die App; Server prüft |
| Status Aktivität | `PLANNED`, `CANCELLED` (Phase 3 ergänzt `DONE`); Absage bleibt gespeichert (`cancelledAt`) | App braucht die Absage für Hinweise (REQ-LEIS-011, ADR-0013-Muster: Abgleich über Lesen) |
| Verschieben | `PUT` ersetzt Termin und Teilnehmende, nur `PLANNED` (bedingtes `UPDATE`), sonst 409 „Der Termin ist abgesagt“ | REQ-LEIS-011 |
| Absagen | nur `PLANNED` → `CANCELLED`, auch für vergangene Termine; erneut → 409 | REQ-LEIS-011 |
| „Kommend“ | `PLANNED` und `(endDate ?: startDate) >= heute` | Mehrtägige Termine laufen bis zum letzten Tag |
| Idee löschen | in **einem** `dbQuery`: kommender `PLANNED`-Termin → 409 „Die Idee hat einen eingeplanten Termin. Bitte erst absagen.“; sonst `withdrawn` für alle `PLANNED`-Aktivitäten (vergangene), dann Idee löschen (Aktivitäten per `ON DELETE CASCADE`) | REQ-LEIS-003 Kriterium 4; race-frei gegen gleichzeitiges Einplanen |
| Idee ändern (Eltern) | im selben `dbQuery` wie `updateContent`: `published` für jede `PLANNED`-Aktivität (neuer Titel/Symbol) | Kalender bleibt aktuell (ADR-0022 Konsequenzen) |
| `GET /leisure/activities` | alle Aktivitäten mit `(endDate ?: startDate) >= heute`, `PLANNED` und `CANCELLED`, inkl. `ideaTitle`/`ideaEmoji`; sortiert nach `startDate`, `startTime` (ganztägig zuerst), `id`. Sichtbar für alle Rollen (Termine gelten für die Familie) | „nächster Termin an der Idee“ (REQ-LEIS-004 Kriterium 3) und Hinweise rechnet die App (2b); Idea-Schema bleibt unverändert |
| Freier Termin | `title` 1–40, `emoji` optional 1–16 (leer → `📅`), `note?` ≤ 500, `Schedule`, `participantIds`; nur Eltern | Antwort (d) |
| Einträge fremder Quellen | `PUT`/`DELETE` → 409 „Dieser Termin wird an seiner Quelle geändert“ | REQ-CAL-002 Kriterium 4 |
| Zeitraum-Abfrage | `from`, `to` Pflicht (`yyyy-MM-dd`), `to >= from`, höchstens 366 Tage (sonst 400); Überlappung `startDate <= to AND last_date >= from`; Sortierung `startDate`, `startTime` (ganztägig zuerst), `title`, `id` | ADR-0022 Nr. 6 |
| Abonnent | Name `calendar.entries` (`CALENDAR_SUBSCRIBER`), `published` → Upsert, `withdrawn` → Delete, andere Typen ignorieren | ADR-0022 Nr. 4 |
| Teilnehmende im Kalender | Tabelle `calendar_entry_participants` mit FK auf `members` (`ON DELETE CASCADE`). Unbekannte IDs aus einem Ereignis werden **übersprungen** (geloggt `warn`), nicht abgelehnt — sonst blockiert ein gelöschtes Mitglied den Abonnenten für immer | ADR-0016: fehlschlagender Abonnent bleibt stehen |
| Migrationen | `V18__leisure_activities.sql`, `V19__calendar_entries.sql` (nächste freie Nummern nach V17) | ADR-0010 |
| Datums-Parser | `parseDate`, `parseTime`, `formatTime`, `MIN/MAX_SUPPORTED_YEAR` von `meals/web/RequestParsing.kt` nach `core/time/DateParsing.kt` verschieben (Verhalten unverändert); `parseUuid` bleibt in `meals` | DRY; Feature-Module dürfen sich nicht kennen (Muster `validatedHttpUrl` aus 1a) |
| Hinweise, Offline, „Als Nächstes“ | keine Server-Logik; App nutzt `GET /leisure/activities` bzw. `GET /calendar/entries?from=heute&to=heute+6` | ADR-0013, ADR-0018 |

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | 0.13.0 → 0.14.0; Tag `calendar`; Pfade, Parameter, Schemas; `deleteIdea` + 409 |
| `backend/settings.gradle.kts` | UPDATE | `":calendar"` |
| `backend/calendar/build.gradle.kts` | CREATE | Kopie von `backend/leisure/build.gradle.kts` |
| `backend/app/build.gradle.kts` | UPDATE | `implementation(project(":calendar"))`, `kover(project(":calendar"))` |
| `backend/core/src/main/kotlin/de/familyplanner/core/time/DateParsing.kt` | CREATE | aus `meals` verschoben |
| `backend/core/src/main/kotlin/de/familyplanner/core/time/Schedule.kt` | CREATE | `FAMILY_ZONE`, `Schedule`, `schedule(...)`, `lastDate`, `isUpcoming`, `today(clock)` |
| `backend/core/src/main/kotlin/de/familyplanner/core/member/Participants.kt` | CREATE | `validatedParticipants(ids, members)` |
| `backend/core/src/main/kotlin/de/familyplanner/core/events/DomainEvents.kt` | UPDATE | `ScheduledEntryPublished`, `ScheduledEntryWithdrawn` |
| `backend/core/src/main/kotlin/de/familyplanner/core/events/DomainEventCodec.kt` | UPDATE | zwei Typnamen |
| `backend/core/src/main/kotlin/de/familyplanner/core/events/DomainEventDispatcher.kt` | UPDATE | `EventNotifier.dispatchSafely()` |
| `backend/core/src/test/kotlin/de/familyplanner/core/time/ScheduleTest.kt` | CREATE | Regeln, Grenzen |
| `backend/core/src/test/kotlin/de/familyplanner/core/time/DateParsingTest.kt` | CREATE | verschobene Parser (falls `meals` keine eigenen Tests dafür hat: neu, sonst Tests mitverschieben) |
| `backend/core/src/test/kotlin/de/familyplanner/core/member/ParticipantsTest.kt` | CREATE | Teilnehmende |
| `backend/core/src/test/kotlin/de/familyplanner/core/events/DomainEventCodecTest.kt` | UPDATE | Round-Trip neue Typen |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/web/RequestParsing.kt` | UPDATE | Parser entfernt, `parseUuid` bleibt |
| `backend/meals/src/main/kotlin/de/familyplanner/meals/{web,persistence}/*.kt` (Nutzer von `parseDate`/`parseTime`/`formatTime`/`*_SUPPORTED_YEAR`) | UPDATE | Importe auf `de.familyplanner.core.time.*` |
| `backend/leisure/src/main/resources/db/migration/V18__leisure_activities.sql` | CREATE | `leisure_activities`, `leisure_activity_participants` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/Activity.kt` | CREATE | `ActivityId`, `ActivityStatus`, `Activity`, `ActivityInput` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/ActivityRepository.kt` | CREATE | Interface + `ActivityChange` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/ActivityService.kt` | CREATE | Einplanen, Liste, Verschieben, Absagen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/activity/ScheduleEvents.kt` | CREATE | `Activity` → `ScheduledEntryPublished`/`Withdrawn` (reine Funktionen) |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaRepository.kt` | UPDATE | `delete(id, today, at): IdeaDeletion` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/IdeaService.kt` | UPDATE | Löschsperre, Notifier nach Ändern/Löschen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/LeisureTables.kt` | UPDATE | zwei Tabellen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedActivityRepository.kt` | CREATE | Persistenz + `recordEvent` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ActivityRows.kt` | CREATE | Zeilen-Mapping, gemeinsame Abfragen (auch von `ExposedIdeaRepository` genutzt) |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/persistence/ExposedIdeaRepository.kt` | UPDATE | `updateContent` veröffentlicht, `delete` mit Sperre + `withdrawn` |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/ActivityRoutes.kt` | CREATE | Routen |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/web/ActivityApiMappers.kt` | CREATE | Domäne ↔ API |
| `backend/leisure/src/main/kotlin/de/familyplanner/leisure/LeisureModule.kt` | UPDATE | `ActivityRepository`, `ActivityService`, Notifier/Members an `IdeaService` |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/InMemoryActivityRepository.kt` | CREATE | Fake, zeichnet „veröffentlichte“ Ereignisse auf |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/InMemoryIdeaRepository.kt` | UPDATE | neue `delete`-Signatur, Zugriff auf Aktivitäten-Fake |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/fakes/LeisureFixture.kt` | UPDATE | `activities`, `notifier`, `approvedIdea()` |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/activity/ActivityServiceTest.kt` | CREATE | REQ-LEIS-010/011 |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/idea/IdeaServiceTest.kt` | UPDATE | REQ-LEIS-003 Löschsperre |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/persistence/ExposedActivityRepositoryTest.kt` | CREATE | Integration inkl. Ereignisse im Log |
| `backend/leisure/src/test/kotlin/de/familyplanner/leisure/persistence/ExposedIdeaRepositoryTest.kt` | UPDATE | Löschen mit/ohne kommenden Termin, Ereignisse |
| `backend/calendar/src/main/resources/db/migration/V19__calendar_entries.sql` | CREATE | `calendar_entries`, `calendar_entry_participants` |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/CalendarModule.kt` | CREATE | Koin, `CALENDAR_SUBSCRIBER` |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/entry/Actor.kt` | CREATE | `Actor` |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/entry/CalendarEntry.kt` | CREATE | Domäne, Grenzen, `validated`, Sortierung |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/entry/CalendarEntryRepository.kt` | CREATE | Interface |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/entry/CalendarService.kt` | CREATE | Zeitraum, Detail, freie Termine CRUD |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/entry/ScheduleEventHandler.kt` | CREATE | Abonnent |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/persistence/CalendarTables.kt` | CREATE | Exposed-Tabellen |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/persistence/ExposedCalendarEntryRepository.kt` | CREATE | Persistenz |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/web/CalendarRoutes.kt` | CREATE | Routen |
| `backend/calendar/src/main/kotlin/de/familyplanner/calendar/web/CalendarApiMappers.kt` | CREATE | Mapper |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/fakes/InMemoryCalendarEntryRepository.kt` | CREATE | Fake |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/fakes/CalendarFixture.kt` | CREATE | Fixture |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/entry/CalendarEntryTest.kt` | CREATE | Validierung, Sortierung, Überlappung |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/entry/CalendarServiceTest.kt` | CREATE | REQ-CAL-001/002 |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/entry/ScheduleEventHandlerTest.kt` | CREATE | REQ-CAL-003 |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/persistence/ExposedCalendarEntryRepositoryTest.kt` | CREATE | Integration |
| `backend/calendar/src/test/kotlin/de/familyplanner/calendar/persistence/CalendarSubscriptionTest.kt` | CREATE | echter Dispatcher, Neuzustellung |
| `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | UPDATE | `calendarModule`, Abonnement, Routen |
| `backend/app/src/test/kotlin/de/familyplanner/app/LeisureActivitiesApiTest.kt` | CREATE | API Einplanen/Verschieben/Absagen/Löschsperre |
| `backend/app/src/test/kotlin/de/familyplanner/app/CalendarApiTest.kt` | CREATE | API Kalender inkl. Ende-zu-Ende leisure → calendar |
| `backend/README.md` | UPDATE | Modul `calendar` in der Modulliste |
| `docs/03-design/calendar.md` | CREATE | Moduldesign `calendar` |
| `docs/03-design/leisure.md` | UPDATE | Abschnitt Aktivitäten, Löschsperre, Ereignisse |
| `docs/03-design/core.md` | UPDATE | `core.time`, neue Ereignisse, `dispatchSafely`, `validatedParticipants` |
| `docs/04-verification/traceability.md` | UPDATE | REQ-LEIS-010/011, REQ-CAL-001–005; REQ-LEIS-003 ergänzt |
| `docs/01-requirements/leisure.prd.md` | UPDATE | Phasenzeile 2 (2a umgesetzt + Bericht) nach Umsetzung |

## NOT Building

- App: Kalenderliste, Monatsübersicht, Einplanen-Dialog, Hinweise an Teilnehmende, Offline-Stand, Karte „Als Nächstes“,
  Umschalter *Ideen | Kalender* (Phase 2b)
- Tagebuch, „erledigt“, Status `DONE`, Zurücksetzen der 👍 (Phase 3)
- Wiederkehrende Termine, Zeitraster, Termine von Kindern, Kalender-Sync/iCal (PRD „What We're NOT Building“ / Later)
- Weitere Terminquellen (`meals`, `tasks`) — nur die Schnittstelle dafür
- Serverseitige Push-Hinweise (ADR-0013: App gleicht ab)
- Feld `nextActivity` am Schema `Idea` (App kombiniert mit `GET /leisure/activities`)
- Optimistische Sperre (`updatedAt`) für Verschieben (nur Eltern ändern; letzter Schreiber gewinnt)
- Umbau von `tasks`/`meals` auf `dispatchSafely()` oder `FAMILY_ZONE`

---

## Step-by-Step Tasks

### Task 1: API-Vertrag (contract-first, ADR-0004)
- **ACTION**: `api/openapi.yaml` erweitern, Version `0.13.0` → `0.14.0`.
- **IMPLEMENT**:
  - Tag `calendar` („Familienkalender“) nach `leisure` in die Tag-Liste.
  - Parameter: `ActivityId` (`activityId`, path, uuid), `CalendarEntryId` (`entryId`, path, uuid), `RangeFrom`/`RangeTo`
    (`from`/`to`, query, required, `format: date`).
  - Schemas (Muster `Idea`/`IdeaInput`, Envelopes wie `IdeaResponse`/`IdeaListResponse`):
    - `LocalTime`-Felder: `{ type: string, pattern: '^([01][0-9]|2[0-3]):[0-5][0-9]$', nullable: true }`;
      Datumsfelder `{ type: string, format: date }`.
    - `ActivityStatus` enum `[PLANNED, CANCELLED]`.
    - `ActivityInput` required `[startDate, participantIds]`: `startDate`, `startTime?`, `endDate?`, `endTime?`,
      `participantIds` (array uuid, `minItems: 1`, `maxItems: 20`). Beschreibung: „Ohne startTime ganztägig; endTime nur
      mit startTime; endDate gleich startDate wird als eintägig gespeichert.“
    - `Activity` required `[id, ideaId, ideaTitle, ideaEmoji, startDate, participantIds, status, createdAt, updatedAt]`
      + `startTime?`, `endDate?`, `endTime?`, `cancelledAt?` (date-time, nullable).
    - `ActivityResponse`, `ActivityListResponse`.
    - `CalendarEntryOrigin` required `[source, sourceId, targetType, targetId]`, alle `string`
      (`source` z. B. `leisure`, `targetType` z. B. `leisure.idea`; `maxLength: 40` bzw. 36).
    - `CalendarEntryInput` required `[title, startDate, participantIds]`: `title` 1–40, `emoji?` ≤ 16 (leer → 📅),
      `note?` ≤ 500, Zeitfelder wie `ActivityInput`, `participantIds` wie oben.
    - `CalendarEntry` required `[id, title, emoji, startDate, participantIds, createdAt, updatedAt]` + `note?`,
      `startTime?`, `endDate?`, `endTime?`, `origin` (`allOf` + `nullable: true`; `null` = freier Termin).
    - `CalendarEntryResponse`, `CalendarEntryListResponse`.
  - Pfade (Responses je nach Fall `400/401/403/404/409/429` wie bei den Ideen-Pfaden):
    - `POST /api/v1/leisure/ideas/{ideaId}/activities` (`planActivity`, 201 `ActivityResponse`; 400, 401, 403, 404, 409, 429)
    - `GET /api/v1/leisure/activities` (`listActivities`, 200 `ActivityListResponse`; 401, 429). Beschreibung: kommende
      Aktivitäten inkl. abgesagter, Enddatum ≥ heute (Europe/Berlin).
    - `PUT /api/v1/leisure/activities/{activityId}` (`rescheduleActivity`, 200; 400, 401, 403, 404, 409, 429)
    - `POST /api/v1/leisure/activities/{activityId}/cancellation` (`cancelActivity`, 200 `ActivityResponse`, kein Body;
      400, 401, 403, 404, 409, 429)
    - `DELETE /api/v1/leisure/ideas/{ideaId}`: `'409': { $ref: '#/components/responses/Conflict' }` ergänzen, Beschreibung
      „Nicht möglich, solange ein kommender Termin eingeplant ist“.
    - `GET /api/v1/calendar/entries` (`listCalendarEntries`, Parameter `from`, `to`; 200; 400, 401, 429)
    - `POST /api/v1/calendar/entries` (`createCalendarEntry`, 201; 400, 401, 403, 429)
    - `GET /api/v1/calendar/entries/{entryId}` (`getCalendarEntry`; 400, 401, 404, 429)
    - `PUT /api/v1/calendar/entries/{entryId}` (`updateCalendarEntry`; 400, 401, 403, 404, 409, 429)
    - `DELETE /api/v1/calendar/entries/{entryId}` (`deleteCalendarEntry`, 204; 400, 401, 403, 404, 409, 429)
- **MIRROR**: Ideen-Pfade und -Schemas (openapi.yaml 1549–1725, 3221–3339).
- **GOTCHA**: Der Generator (`backend/api-contract`) erzeugt Modelle aus den Schemas — nach dem Ändern
  `./gradlew :api-contract:build` laufen lassen und die generierten Namen (`ActivityInput`, `CalendarEntry`, …) prüfen;
  Namenskollision mit Domänenklassen wie bei `IdeaInput` per Import-Alias (`as ApiActivityInput`) auflösen.
  Android generiert ebenfalls aus der Datei — Android-Build (`./gradlew assembleDebug` in `android/`) muss grün bleiben.
- **VALIDATE**: `cd backend && ./gradlew :api-contract:build`; `cd android && ./gradlew assembleDebug`.

### Task 2: Datums-Parser nach `core` verschieben
- **ACTION**: `parseDate`, `parseTime`, `formatTime`, `MIN_SUPPORTED_YEAR`, `MAX_SUPPORTED_YEAR`, `TIME_FORMAT` aus
  `meals/web/RequestParsing.kt` 1:1 nach `core/src/main/kotlin/de/familyplanner/core/time/DateParsing.kt`
  (Paket `de.familyplanner.core.time`). `parseUuid` bleibt in `meals`.
- **IMPLEMENT**: In allen `meals`-Dateien, die die Funktionen/Konstanten nutzen (`grep -rn "parseDate\|parseTime\|formatTime\|SUPPORTED_YEAR" backend/meals/src`),
  Importe `de.familyplanner.core.time.parseDate` usw. ergänzen bzw. umstellen (bisher teils gleiches Paket ohne Import).
  Gibt es in `meals` Tests für die Parser, nach `core/src/test/.../time/DateParsingTest.kt` verschieben; sonst neu mit
  gültigem Datum, ungültigem Datum, Jahr 1999/2101, `"9:00"`/`"09:00:00"` abgelehnt, `formatTime(LocalTime.of(7,5)) == "07:05"`.
- **GOTCHA**: Verhalten unverändert lassen (Meldungstexte!) — `meals`-API-Tests prüfen sie teilweise.
- **VALIDATE**: `./gradlew :core:test :meals:test`.

### Task 3: `core` — Schedule, Teilnehmende, Ereignisse, `dispatchSafely`
- **ACTION**: Gemeinsame Bausteine für beide Module.
- **IMPLEMENT**:
  - `core/time/Schedule.kt`:
    ```kotlin
    val FAMILY_ZONE: ZoneId = ZoneId.of("Europe/Berlin")
    fun today(clock: Clock): LocalDate = LocalDate.now(clock.withZone(FAMILY_ZONE))

    /** Local calendar dates in FAMILY_ZONE; without startTime the entry lasts all day (ADR-0022). */
    data class Schedule(val startDate: LocalDate, val startTime: LocalTime?, val endDate: LocalDate?, val endTime: LocalTime?) {
        val lastDate: LocalDate get() = endDate ?: startDate
        fun touches(from: LocalDate, to: LocalDate) = !startDate.isAfter(to) && !lastDate.isBefore(from)
    }

    /** Parses and checks the raw API values; endDate equal to startDate is stored as null. */
    fun schedule(startDate: String, startTime: String?, endDate: String?, endTime: String?): Schedule
    ```
    Regeln (je `AppException.Validation`, deutsch): `parseDate`/`parseTime` (leere Zeit-Strings → `null`);
    `endDate < startDate` → „Das Enddatum liegt vor dem Startdatum“; `endTime` ohne `startTime` → „Eine Endzeit braucht
    eine Startzeit“; eintägig mit `endTime <= startTime` → „Die Endzeit liegt nicht nach der Startzeit“.
    Zusätzlich `fun Schedule.isUpcoming(today: LocalDate) = !lastDate.isBefore(today)` und ein Comparator
    `SCHEDULE_ORDER = compareBy<Schedule> { it.startDate }.thenBy(nullsFirst()) { it.startTime }`.
  - `core/member/Participants.kt`:
    ```kotlin
    const val PARTICIPANTS_MAX = 20
    /** Deduplicates [ids], requires 1..PARTICIPANTS_MAX known members and returns them in member-list order. */
    suspend fun validatedParticipants(ids: List<String>, members: MemberRepository): List<MemberId>
    ```
    Leer → „Mindestens eine Person muss teilnehmen“; unbekannte ID → „Unbekanntes Mitglied“; > 20 → „Zu viele Teilnehmende“.
  - `core/events/DomainEvents.kt`:
    ```kotlin
    /** A module publishes the full current state of one of its dated entries (ADR-0022); upsert by (source, sourceId). */
    @Serializable
    data class ScheduledEntryPublished(
        val source: String, val sourceId: String, val targetType: String, val targetId: String,
        val title: String, val emoji: String, val note: String? = null,
        val startDate: String, val startTime: String? = null, val endDate: String? = null, val endTime: String? = null,
        val participantIds: List<String>, val publishedAt: Long,
    ) : DomainEvent

    /** The entry no longer exists at its source (cancelled, source deleted). */
    @Serializable
    data class ScheduledEntryWithdrawn(val source: String, val sourceId: String, val withdrawnAt: Long) : DomainEvent
    ```
    Plus Mapper in `core/time/Schedule.kt` oder als Extension in `DomainEvents.kt`:
    `fun ScheduledEntryPublished.schedule(): Schedule` (direktes `LocalDate.parse`/`LocalTime.parse`, kein `Validation` —
    der Payload ist bereits geprüft) und `fun Schedule.toPayloadFields()` nach Bedarf (oder in den Modulen inline).
  - `DomainEventCodec`: `SCHEDULE_ENTRY_PUBLISHED = "schedule.entry.published.v1"`,
    `SCHEDULE_ENTRY_WITHDRAWN = "schedule.entry.withdrawn.v1"` in `encode`/`decode`.
  - `DomainEventDispatcher.kt`: 
    ```kotlin
    /** Delivery after a committed change must never fail the request; the event stays logged and is retried (ADR-0016). */
    suspend fun EventNotifier.dispatchSafely() { try { dispatchPending() } catch (c: CancellationException) { throw c } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { LoggerFactory.getLogger(EventNotifier::class.java).error("Event delivery failed", e) } }
    ```
- **MIRROR**: EVENT_TYPE + CODEC, DISPATCH_AFTER_COMMIT.
- **GOTCHA**: `kotlinx.serialization` schreibt Default-Werte nicht → `encodeDefaults` ist im Codec aus; beim Lesen
  greifen die Defaults. Round-Trip-Test mit allen optionalen Feldern `null` **und** gesetzt. Die `when` in
  `PointsEventHandler` ist über `stored.event` (nullable `DomainEvent`) — mit zwei neuen Subtypen wird sie nicht mehr
  vollständig: dort `else -> return` ergänzen (kleine, nötige Änderung in `gamification`; Test „unbekannter Typ“ deckt
  es ab, zusätzlich einen Test „Termin-Ereignis wird ignoriert“).
- **VALIDATE**: `ScheduleTest` (Enddatum vor Start, gleiches Datum → `null`, Endzeit ohne Start, Endzeit = Start,
  mehrtägig mit Zeiten ok, `touches` an beiden Rändern, Monats-/Jahreswechsel 2026-12-31 → 2027-01-01, `today` um
  23:30 UTC am 31.03. = 01.04. Berlin), `ParticipantsTest`, `DomainEventCodecTest`; `./gradlew :core:test :gamification:test`.

### Task 4: Migration `V18__leisure_activities.sql`
- **IMPLEMENT**:
  ```sql
  -- LEIS phase 2: planned activities of an idea; the calendar gets a copy via schedule.entry.* events (ADR-0022).
  CREATE TABLE leisure_activities (
    id TEXT PRIMARY KEY,
    idea_id TEXT NOT NULL REFERENCES leisure_ideas(id) ON DELETE CASCADE,
    start_date TEXT NOT NULL,
    start_time TEXT,
    end_date TEXT,
    end_time TEXT,
    last_date TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PLANNED','CANCELLED')),
    created_by TEXT REFERENCES members(id) ON DELETE SET NULL,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    cancelled_at INTEGER
  );
  CREATE INDEX idx_leisure_activities_idea ON leisure_activities(idea_id, status, last_date);
  CREATE INDEX idx_leisure_activities_last_date ON leisure_activities(last_date);

  CREATE TABLE leisure_activity_participants (
    activity_id TEXT NOT NULL REFERENCES leisure_activities(id) ON DELETE CASCADE,
    member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
    position INTEGER NOT NULL,
    PRIMARY KEY (activity_id, member_id)
  );
  ```
- **GOTCHA**: Die `CHECK`-Liste muss in Phase 3 per neuer Migration um `DONE` erweitert werden (SQLite: Tabelle neu
  anlegen) — im Moduldesign notieren. `last_date` = `end_date ?: start_date`, beim Schreiben immer mitsetzen
  (Text-Vergleich `yyyy-MM-dd` funktioniert, siehe `MIN/MAX_SUPPORTED_YEAR`).
- **VALIDATE**: `ExposedActivityRepositoryTest` startet `DatabaseFactory.create` → Flyway läuft durch.

### Task 5: `leisure` Domäne Aktivitäten
- **IMPLEMENT** `leisure/activity/Activity.kt`:
  ```kotlin
  @JvmInline value class ActivityId(val value: String)
  enum class ActivityStatus { PLANNED, CANCELLED }
  data class Activity(
      val id: ActivityId, val ideaId: IdeaId, val ideaTitle: String, val ideaEmoji: String,
      val schedule: Schedule, val participantIds: List<MemberId>, val status: ActivityStatus,
      val createdAt: Instant, val updatedAt: Instant, val cancelledAt: Instant?,
  )
  /** Raw API values; ActivityService checks them via core's schedule(...) and validatedParticipants(...). */
  data class ActivityInput(val startDate: String, val startTime: String?, val endDate: String?, val endTime: String?, val participantIds: List<String>)
  data class ActivityPlan(val schedule: Schedule, val participantIds: List<MemberId>)   // validated
  fun List<Activity>.chronological() = sortedWith(compareBy(SCHEDULE_ORDER) { it.schedule }.thenBy { it.id.value })
  ```
  `ActivityRepository.kt`:
  ```kotlin
  enum class ActivityChange { CHANGED, NOT_FOUND, WRONG_STATE }
  sealed interface PlanOutcome { data class Planned(val activity: Activity) : PlanOutcome; data object IdeaNotFound : PlanOutcome; data object IdeaNotApproved : PlanOutcome }
  interface ActivityRepository {
      /** Inserts the activity and records `published` in one transaction, only if the idea is APPROVED. */
      suspend fun plan(id: ActivityId, ideaId: IdeaId, plan: ActivityPlan, by: MemberId, at: Instant): PlanOutcome
      suspend fun findById(id: ActivityId): Activity?
      /** All activities whose last date is today or later, PLANNED and CANCELLED. */
      suspend fun findFrom(today: LocalDate): List<Activity>
      /** PLANNED only: replaces schedule and participants and records `published`. */
      suspend fun reschedule(id: ActivityId, plan: ActivityPlan, at: Instant): ActivityChange
      /** PLANNED -> CANCELLED and records `withdrawn`. */
      suspend fun cancel(id: ActivityId, at: Instant): ActivityChange
  }
  ```
  `ScheduleEvents.kt` (reine Funktionen, unit-testbar):
  ```kotlin
  const val LEISURE_SOURCE = "leisure"
  const val IDEA_TARGET = "leisure.idea"
  fun Activity.published(at: Instant) = ScheduledEntryPublished(LEISURE_SOURCE, id.value, IDEA_TARGET, ideaId.value, ideaTitle, ideaEmoji, null, schedule.startDate.toString(), schedule.startTime?.let(::formatTime), schedule.endDate?.toString(), schedule.endTime?.let(::formatTime), participantIds.map { it.value }, at.toEpochMilli())
  fun ActivityId.withdrawn(at: Instant) = ScheduledEntryWithdrawn(LEISURE_SOURCE, value, at.toEpochMilli())
  ```
- **MIRROR**: NAMING / VALIDATION, `IdeaRepository`/`IdeaChange`.
- **GOTCHA**: `Activity.ideaTitle`/`ideaEmoji` werden beim Lesen per Join aus `leisure_ideas` gefüllt, nicht gespeichert.
- **VALIDATE**: kompiliert; Tests in Task 7.

### Task 6: `leisure` Persistenz
- **IMPLEMENT**:
  - `LeisureTables.kt`: `LeisureActivitiesTable` (`leisure_activities`) und `LeisureActivityParticipantsTable`
    (Spalten wie Migration; Längen-Konstanten wiederverwenden, `DATE_LENGTH = 10`, `TIME_LENGTH = 5`).
  - `ActivityRows.kt` (`internal`, von beiden Repositories genutzt):
    `JdbcTransaction.activitiesWhere(condition: Op<Boolean>): List<Activity>` (Join `LeisureActivitiesTable innerJoin
    LeisureIdeasTable` auf `idea_id`, Teilnehmende je Aktivität per zweiter Abfrage gruppiert, nach `position`),
    `JdbcTransaction.writeParticipants(id, ids)` (delete + insert mit `position`),
    `JdbcTransaction.publishPlanned(ideaId, at)` (für alle `PLANNED` der Idee `recordEvent(activity.published(at), at)`),
    `JdbcTransaction.hasUpcoming(ideaId, today)`.
  - `ExposedActivityRepository(db)`:
    - `plan`: in einem `dbQuery`: Idee-Status lesen → `null` ⇒ `IdeaNotFound`, ≠ `APPROVED` ⇒ `IdeaNotApproved`;
      sonst `insert` + `writeParticipants` + `recordEvent(activity.published(at), at)` → `Planned(activity)` (frisch
      gelesen über `activitiesWhere`).
    - `reschedule`: bedingtes `update … WHERE id = ? AND status = 'PLANNED'` (Daten, `last_date`, `updated_at`), dann
      `writeParticipants`, `recordEvent(published)`; Ergebnis wie `outcome(...)`.
    - `cancel`: bedingtes `update … WHERE status = 'PLANNED'` → `CANCELLED`, `cancelled_at`, `updated_at`;
      `recordEvent(id.withdrawn(at), at)`.
    - `findFrom(today)`: `last_date >= today.toString()`, dann `.chronological()`.
  - `ExposedIdeaRepository`:
    - `updateContent`: nach erfolgreichem `update` `publishPlanned(id, at)` im selben `dbQuery`.
    - `delete(id, today, at): IdeaDeletion` (`enum class IdeaDeletion { DELETED, NOT_FOUND, HAS_UPCOMING }` in
      `IdeaRepository.kt`): Existenz prüfen → `hasUpcoming` ⇒ `HAS_UPCOMING`; sonst für alle `PLANNED`-Aktivitäten der
      Idee `recordEvent(id.withdrawn(at), at)`, dann Idee löschen (Cascade).
- **MIRROR**: RECORD_IN_SAME_TRANSACTION, CONDITIONAL_UPDATE.
- **GOTCHA**: `recordEvent` immer **innerhalb** des `dbQuery`-Blocks (sonst eigene Transaktion → Ereignis ohne Änderung
  möglich). Abgesagte Aktivitäten bei Ideenänderung **nicht** erneut veröffentlichen (Kalender hat sie gelöscht).
  Sortierung `startTime` mit `nullsFirst` im Kotlin-Code, nicht in SQL (SQLite sortiert `NULL` zwar zuerst, aber die
  Domänenfunktion ist die eine Wahrheit). detekt `TooManyFunctions`: Hilfsfunktionen in `ActivityRows.kt` halten.
- **VALIDATE**: `ExposedActivityRepositoryTest` (Task 7).

### Task 7: `leisure` Services, Routen, Verdrahtung, Tests
- **IMPLEMENT**:
  - `ActivityService(activities, members, events: EventNotifier, clock, newId)`:
    - `plan(actor, ideaId, input)`: `requireParent` (Service-seitig zusätzlich `if (!actor.isParent) Forbidden`), Eingabe
      prüfen (`schedule(...)`, `validatedParticipants`) → `activities.plan(...)`: `IdeaNotFound` → 404 „Idee nicht gefunden“,
      `IdeaNotApproved` → 409 „Nur freigegebene Ideen können eingeplant werden“; `log.info("Activity planned: {} idea {} by {}")`;
      `events.dispatchSafely()`.
    - `list(actor)`: `activities.findFrom(today(clock))`.
    - `reschedule(actor, id, input)`: Parent, Eingabe, `NOT_FOUND` → 404 „Termin nicht gefunden“, `WRONG_STATE` → 409
      „Der Termin ist abgesagt“; dispatch; gibt `findById` zurück.
    - `cancel(actor, id)`: Parent; `NOT_FOUND` → 404; `WRONG_STATE` → 409 „Der Termin ist bereits abgesagt“; dispatch.
  - `IdeaService`: Konstruktor um `events: EventNotifier` erweitern; `update` → nach Erfolg `events.dispatchSafely()`;
    `delete` → `ideas.delete(id, today(clock), clock.instant())`: `NOT_FOUND` → 404, `HAS_UPCOMING` → 409
    „Die Idee hat einen eingeplanten Termin. Bitte erst absagen.“; danach dispatch.
  - `ActivityRoutes.kt`: `fun Route.activityRoutes(activities: ActivityService)` in `authenticate(AUTH_DEVICE)`;
    schreibende Routen rufen `call.requireParent()` **vor** `receive` (403 vor 400). `activityId` via `uuidParameter`.
  - `ActivityApiMappers.kt`: `ApiActivityInput.toInput()`, `Activity.toApi()` (`formatTime` für Zeiten, Instants per
    `toString()`).
  - `LeisureModule.kt`: `single<ActivityRepository> { ExposedActivityRepository(get()) }`,
    `single { ActivityService(get(), get(), get(), clock) }`, `IdeaService(get(), get(), clock)` (Notifier aus `coreModule`).
  - `Application.kt`: `activityRoutes(get<ActivityService>())` nach `ideaRoutes`.
  - Fakes: `InMemoryActivityRepository` hält `activities` und `events: MutableList<DomainEvent>`; braucht Zugriff auf
    `InMemoryIdeaRepository` (Status, Titel) — Konstruktor-Parameter. `InMemoryIdeaRepository.delete` bekommt die neue
    Signatur und fragt den Aktivitäten-Fake (Setter/`lateinit` oder gemeinsamer Store, wie es sich sauber ergibt).
    `LeisureFixture`: `notifier = CountingEventNotifier`-Pendant (`EventNotifier { dispatches++ }`), `activities`,
    `suspend fun approvedIdea(): Idea` (Elternidee).
- **TESTS** (`ActivityServiceTest`, Namen mit REQ-ID):
  - `REQ-LEIS-010 parent plans an approved idea for saturday 14:00 with everyone` → Aktivität `PLANNED`, ein `published`-Ereignis, Notifier 1×.
  - `REQ-LEIS-010 weekend plan spans saturday to sunday all day` (`endDate` gesetzt, `startTime` null).
  - `REQ-LEIS-010 end date before start date is rejected` (400).
  - `REQ-LEIS-010 child cannot plan` (403). `… pending idea cannot be planned` (409). `… unknown idea` (404).
  - `REQ-LEIS-010 past date may be planned` (Antwort b). `… idea may have several upcoming activities` (Antwort c).
  - `REQ-LEIS-010 unknown participant is rejected`.
  - `REQ-LEIS-011 parent moves activity to sunday` → neues Datum, zweites `published`.
  - `REQ-LEIS-011 parent cancels activity` → `CANCELLED`, `withdrawn`; Idee mit 👍 unverändert; zweites Absagen 409; Verschieben nach Absage 409.
  - `REQ-LEIS-011 list shows upcoming planned and cancelled activities but not past ones`.
  - `IdeaServiceTest`: `REQ-LEIS-003 idea with upcoming activity cannot be deleted` (409), `… after cancelling it can be deleted`,
    `… idea with only past activities is deleted and its entries withdrawn`, `REQ-CAL-003 renamed idea republishes its planned activities`.
  - `ExposedActivityRepositoryTest` (`@TempDir`, echte DB): Einplanen schreibt Zeile + Teilnehmende + genau ein Ereignis
    `schedule.entry.published.v1` in `core_domain_events` (über `DomainEventDispatcher` + Test-Abonnent einsammeln);
    bedingtes Verschieben/Absagen; `findFrom` an der Grenze `last_date == today`; mehrtägig sichtbar bis zum letzten Tag.
  - `ExposedIdeaRepositoryTest`: `HAS_UPCOMING`, `DELETED` mit `withdrawn` je vergangener `PLANNED`-Aktivität,
    Aktivitäten per Cascade weg.
- **VALIDATE**: `./gradlew :leisure:test`.

### Task 8: Migration `V19__calendar_entries.sql` + Modul `calendar` (Gerüst)
- **IMPLEMENT**:
  - `backend/settings.gradle.kts`: `":calendar"` vor `":app"` in `include(...)`.
  - `backend/calendar/build.gradle.kts`: Inhalt wie `backend/leisure/build.gradle.kts`.
  - `backend/app/build.gradle.kts`: `implementation(project(":calendar"))`, `kover(project(":calendar"))` neben `leisure`.
  - Migration:
    ```sql
    -- CAL: calendar entries. Free entries have no source; entries of other modules are copies keyed by (source, source_id)
    -- and kept in sync via schedule.entry.* events (ADR-0022).
    CREATE TABLE calendar_entries (
      id TEXT PRIMARY KEY,
      title TEXT NOT NULL,
      emoji TEXT NOT NULL,
      note TEXT,
      start_date TEXT NOT NULL,
      start_time TEXT,
      end_date TEXT,
      end_time TEXT,
      last_date TEXT NOT NULL,
      source TEXT,
      source_id TEXT,
      target_type TEXT,
      target_id TEXT,
      created_by TEXT REFERENCES members(id) ON DELETE SET NULL,
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL,
      CHECK ((source IS NULL) = (source_id IS NULL))
    );
    CREATE UNIQUE INDEX uq_calendar_entries_source ON calendar_entries(source, source_id) WHERE source IS NOT NULL;
    CREATE INDEX idx_calendar_entries_range ON calendar_entries(start_date, last_date);

    CREATE TABLE calendar_entry_participants (
      entry_id TEXT NOT NULL REFERENCES calendar_entries(id) ON DELETE CASCADE,
      member_id TEXT NOT NULL REFERENCES members(id) ON DELETE CASCADE,
      position INTEGER NOT NULL,
      PRIMARY KEY (entry_id, member_id)
    );
    ```
  - `CalendarModule.kt`: `const val CALENDAR_SUBSCRIBER = "calendar.entries"`; `fun calendarModule(clock: Clock)` mit
    `CalendarEntryRepository`, `CalendarService(get(), get(), clock)`, `ScheduleEventHandler(get(), get(), clock)`.
- **GOTCHA**: Partieller Unique-Index ist in SQLite erlaubt; Exposed kennt ihn nicht — Upsert daher per
  „suchen nach (source, source_id) → update oder insert“ im selben `dbQuery`, nicht per Exposed-`upsert`.
- **VALIDATE**: `./gradlew :calendar:compileKotlin`.

### Task 9: `calendar` Domäne, Service, Abonnent
- **IMPLEMENT**:
  - `entry/CalendarEntry.kt`:
    ```kotlin
    const val ENTRY_TITLE_MAX = 40; const val ENTRY_EMOJI_MAX = 16; const val ENTRY_NOTE_MAX = 500
    const val DEFAULT_ENTRY_EMOJI = "📅"; const val RANGE_DAYS_MAX = 366L
    @JvmInline value class CalendarEntryId(val value: String)
    data class EntryOrigin(val source: String, val sourceId: String, val targetType: String, val targetId: String)
    data class CalendarEntry(val id: CalendarEntryId, val title: String, val emoji: String, val note: String?,
        val schedule: Schedule, val participantIds: List<MemberId>, val origin: EntryOrigin?, val createdAt: Instant, val updatedAt: Instant) {
        val isFree: Boolean get() = origin == null
    }
    data class CalendarEntryInput(val title: String, val emoji: String?, val note: String?, val startDate: String,
        val startTime: String?, val endDate: String?, val endTime: String?, val participantIds: List<String>)
    data class EntryContent(val title: String, val emoji: String, val note: String?, val schedule: Schedule, val participantIds: List<MemberId>)
    fun List<CalendarEntry>.byStart() = sortedWith(compareBy(SCHEDULE_ORDER) { it.schedule }.thenBy { it.title }.thenBy { it.id.value })
    fun dateRange(from: LocalDate, to: LocalDate)  // to < from → 400 „Ungültiger Zeitraum“; > 366 Tage → 400 „Zeitraum zu lang“
    ```
  - `CalendarEntryRepository`: `findTouching(from, to)`, `findById`, `create(entry)`, `updateFree(id, content, at): EntryChange`
    (`WHERE source IS NULL`), `deleteFree(id): EntryChange`, `upsertFromSource(origin, content, at, newId): Unit`,
    `deleteFromSource(source, sourceId): Unit`. `enum class EntryChange { CHANGED, NOT_FOUND, FROM_SOURCE }`.
  - `CalendarService(entries, members, clock, newId)`: `list(from, to)` (Strings parsen via `parseDate`, `dateRange`),
    `get(id)` 404 „Termin nicht gefunden“, `create(actor, input)` (Parent → 403; `validated` inkl. `schedule(...)`,
    `validatedParticipants`, Emoji leer → `DEFAULT_ENTRY_EMOJI`), `update(actor, id, input)` (`FROM_SOURCE` → 409
    „Dieser Termin wird an seiner Quelle geändert“), `delete(actor, id)` (dito). `log.info` je Aktion.
  - `ScheduleEventHandler(entries, members, newId)`:
    ```kotlin
    suspend fun handle(stored: StoredEvent) {
        when (val event = stored.event) {
            is ScheduledEntryPublished -> upsert(stored.seq, event)
            is ScheduledEntryWithdrawn -> entries.deleteFromSource(event.source, event.sourceId)
            else -> return
        }
    }
    ```
    `upsert`: Teilnehmende auf vorhandene Mitglieder filtern (`members.findAll()`), fehlende mit `log.warn("Skipping unknown participant … seq {}")`
    überspringen; `schedule()` aus dem Payload; `updatedAt = Instant.ofEpochMilli(publishedAt)`.
- **MIRROR**: SUBSCRIBER, NAMING / VALIDATION, ERROR_HANDLING.
- **GOTCHA**: Kein `AppException` im Abonnenten werfen — ein Fehler blockiert den Cursor (ADR-0016). Nur echte
  Infrastrukturfehler dürfen durchschlagen (Wiederholung beim nächsten Request).
- **VALIDATE**: Tests in Task 11.

### Task 10: `calendar` Persistenz, Routen, Verdrahtung
- **IMPLEMENT**:
  - `CalendarTables.kt` analog `LeisureTables.kt`.
  - `ExposedCalendarEntryRepository(db)`: `findTouching` = `start_date <= to AND last_date >= from`, Teilnehmende per
    zweiter Abfrage gruppiert, dann `byStart()`; `updateFree`/`deleteFree` bedingt auf `source IS NULL`, bei 0 Zeilen
    `NOT_FOUND` oder `FROM_SOURCE` je nach Existenz; `upsertFromSource`/`deleteFromSource` je ein `dbQuery`.
  - `CalendarRoutes.kt`: `fun Route.calendarRoutes(calendar: CalendarService)`; `GET /api/v1/calendar/entries` liest
    `from`/`to` aus `request.queryParameters` (fehlend → 400 „Parameter 'from' fehlt“); schreibende Routen
    `call.requireParent()` vor `receive`; `entryId` via `uuidParameter`.
  - `CalendarApiMappers.kt`: `DevicePrincipal.toActor()`, `ApiCalendarEntryInput.toInput()`, `CalendarEntry.toApi()`
    (`origin` → `CalendarEntryOrigin` oder `null`).
  - `Application.kt`: `calendarModule(clock)` in `modules(...)`; direkt nach dem Punkte-Abonnement
    `val calendarHandler = get<ScheduleEventHandler>(); get<DomainEventDispatcher>().subscribe(CALENDAR_SUBSCRIBER) { calendarHandler.handle(it) }`;
    `calendarRoutes(get<CalendarService>())` in `routing`.
- **GOTCHA**: Das Abonnement muss **vor** `ApplicationStarted`-Nachholen registriert sein, sonst holt der Kalender
  frühere Ereignisse erst beim nächsten Request nach. Im `testApplication` laufen die Abonnenten synchron nach dem
  schreibenden Request → API-Tests können direkt danach `GET /calendar/entries` prüfen.
- **VALIDATE**: `./gradlew :calendar:test :app:test`.

### Task 11: Tests `calendar` + API-Tests
- **TESTS**:
  - `CalendarEntryTest`: Titel 0/41 Zeichen → 400; Emoji leer → 📅; Notiz 501 → 400; `dateRange` 366 ok / 367 → 400 /
    `to < from` → 400; `byStart`: ganztägig vor 09:00 am selben Tag, Monatsgrenze, Titel als Gleichstand.
  - `CalendarServiceTest`: `REQ-CAL-002 parent adds free entry Oma kommt on friday all day`, `… child cannot add entry`
    (403), `… parent edits and deletes free entry`, `… entry from leisure cannot be changed here` (409 bei `update` und
    `delete`), `REQ-CAL-001 list returns entries touching the range sorted by start` (mehrtägiger Eintrag, der vor
    `from` beginnt, ist enthalten; einer, der nach `to` beginnt, nicht).
  - `ScheduleEventHandlerTest`: `REQ-CAL-003 published event creates an entry with origin`, `… same event twice creates
    one entry`, `… later published event updates the entry`, `… withdrawn removes the entry`, `… withdrawn for unknown
    entry is a no-op`, `… unknown participant is skipped`, `unknown event type is ignored`.
  - `ExposedCalendarEntryRepositoryTest`: Überlappungsabfrage an den Rändern, Upsert über (source, sourceId), bedingtes
    Ändern/Löschen freier Einträge, Teilnehmende-Reihenfolge, Cascade beim Löschen eines Mitglieds.
  - `CalendarSubscriptionTest` (Muster `PointsSubscriptionTest`): `recordEvent(published)`, `recordEvent(withdrawn)`
    für zweiten Termin; `dispatchPending()` zweimal und nach `EventCursorsTable.deleteAll()` erneut → Endstand gleich, kein Duplikat.
  - `LeisureActivitiesApiTest` (`app`): Einplanen 201 + Vertragsprüfung; Kind → 403 (vor 400 bei leerem Body); Enddatum
    vor Start → 400; ungültige Uhrzeit `"9:00"` → 400 (mit `invalidRequestExpected = true`); wartende Idee → 409;
    Verschieben, Absagen, doppeltes Absagen 409; `GET /leisure/activities` enthält abgesagte kommende; Idee mit kommendem
    Termin löschen → 409, nach Absage 204.
  - `CalendarApiTest` (`app`): freie Termine CRUD mit Rollen; `GET` ohne `from` → 400; **Ende-zu-Ende**
    `REQ-CAL-003 planned activity appears in the calendar, moves and disappears`: Elternidee anlegen → einplanen →
    `GET /calendar/entries?from=…&to=…` zeigt Eintrag mit `origin.targetType == "leisure.idea"` und `targetId == ideaId`;
    verschieben → neues Datum; Idee umbenennen → neuer Titel; absagen → weg; `PUT`/`DELETE` auf den Quell-Eintrag → 409.
  - `REQ-CAL-005 entries of the next 7 days` (Datenbasis): `from = heute`, `to = heute + 6` liefert nur diese Termine.
- **VALIDATE**: `./gradlew test`.

### Task 12: Dokumentation
- **IMPLEMENT**:
  - `docs/03-design/calendar.md` (Struktur wie `leisure.md`): abgedeckte Anforderungen, Begriffe (`CalendarEntry`,
    `EntryOrigin`, `Schedule`), Regeln (freie Termine nur Eltern, Quell-Einträge schreibgeschützt), Ereignisse und
    Abonnent `calendar.entries`, API-Übersicht, Tabellen, Teststrategie.
  - `docs/03-design/leisure.md`: Abschnitt „Aktivitäten (Phase 2a)“ — Zustände `PLANNED → CANCELLED`, Regeln aus den
    Design Decisions, Löschsperre, veröffentlichte Ereignisse, Hinweis „Phase 3 ergänzt `DONE` per neuer Migration“.
  - `docs/03-design/core.md`: `core.time` (`FAMILY_ZONE`, `Schedule`, Parser), `validatedParticipants`, neue
    Ereignistypen, `dispatchSafely`.
  - `docs/04-verification/traceability.md`: Zeilen REQ-LEIS-010, -011, REQ-CAL-001 bis -005 (Unit/Integration aus diesem
    Plan, App-Spalten „Phase 2b“, Status „Backend umgesetzt“); REQ-LEIS-003 um `IdeaServiceTest` Löschsperre ergänzen.
  - `backend/README.md`: Modul `calendar` aufnehmen.
  - `docs/01-requirements/leisure.prd.md` (nach Umsetzung, durch `/prp-implement`): Phasenzeile 2 auf 2a umgesetzt +
    Berichtspfad.
- **VALIDATE**: Links in den Docs zeigen auf existierende Dateien (`grep -o '](.*\.md)'` gegen `ls`).

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `ScheduleTest` | `endDate < startDate` | 400 | ja |
| `ScheduleTest` | `startDate == endDate` | `endDate == null` | ja |
| `ScheduleTest` | `endTime` ohne `startTime` | 400 | ja |
| `ScheduleTest` | Sa 10:00 – So 09:00 | gültig (mehrtägig) | ja |
| `ScheduleTest` | `today` um 2026-03-28T23:30Z | 2026-03-29 (Berlin, Sommerzeitbeginn) | ja |
| `ParticipantsTest` | `[a, a, b]` | `[a, b]` in Mitgliederreihenfolge | ja |
| `ActivityServiceTest` | Kind plant ein | 403 | – |
| `ActivityServiceTest` | Absage nach Absage | 409 | ja |
| `IdeaServiceTest` | Löschen mit Termin heute (ganztägig) | 409 | ja |
| `IdeaServiceTest` | Löschen mit Termin gestern | 204, `withdrawn` | ja |
| `ScheduleEventHandlerTest` | `published` zweimal | ein Eintrag | ja |
| `CalendarEntryTest` | Zeitraum 367 Tage | 400 | ja |

### Edge Cases Checklist
- [x] Leere Eingaben (Titel, Teilnehmende)
- [x] Maximalgrößen (Titel 40, Notiz 500, 20 Teilnehmende, 366 Tage)
- [x] Ungültige Typen (Datum `2026-02-30`, Uhrzeit `24:00`/`9:00`, UUIDs)
- [x] Nebenläufigkeit (Einplanen vs. Löschen in einer Transaktion; doppelte Zustellung)
- [ ] Netzwerkfehler — N/A (Backend; Offline in 2b)
- [x] Rechte (Kind → 403 bei allen schreibenden Kalender-/Aktivitäts-Endpunkten)

---

## Validation Commands

### Static Analysis
```bash
cd backend && ./gradlew ktlintCheck detekt
```
EXPECT: keine Funde

### Unit + Integration Tests
```bash
cd backend && ./gradlew :core:test :leisure:test :calendar:test :gamification:test :meals:test
```
EXPECT: alle grün

### Full Test Suite + Coverage
```bash
cd backend && ./gradlew build koverVerify
```
EXPECT: grün, Abdeckung ≥ 80 %

### Android-Build (Modelle aus openapi.yaml)
```bash
cd android && ./gradlew assembleDebug
```
EXPECT: grün (neue Modelle werden generiert, noch nicht genutzt)

### Database Validation
```bash
cd backend && ./gradlew :app:run --args="…"   # oder: Serverstart auf leerer DB wie im Bericht 1a
```
EXPECT: 19 Migrationen erfolgreich; bei vorhandener Testinstanz-Kopie auch dort (nur neue Tabellen)

### Manual Validation
- [ ] Mit `curl` gegen lokalen Server: Idee anlegen → einplanen → `GET /calendar/entries?from=…&to=…` zeigt Eintrag
- [ ] Verschieben → Kalender zeigt neues Datum; Absagen → Eintrag weg, `GET /leisure/activities` zeigt `CANCELLED`
- [ ] Idee mit kommendem Termin löschen → 409

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt
- [ ] Alle Validierungsbefehle grün
- [ ] Tests mit REQ-IDs geschrieben, Abdeckung ≥ 80 %
- [ ] OpenAPI 0.14.0 beschreibt alle neuen Endpunkte; API-Tests prüfen gegen den Vertrag
- [ ] Kein Import zwischen `leisure` und `calendar` (nur `core`)
- [ ] Moduldesign und Traceability aktualisiert

## Completion Checklist
- [ ] Code folgt den gefundenen Mustern (Actor je Modul, bedingte Updates, `recordEvent` im selben `dbQuery`)
- [ ] Fehlerbehandlung in der Reihenfolge Rolle → Eingabe → Existenz → Zustand
- [ ] Logging nur mit IDs
- [ ] Keine hartkodierten Werte (Konstanten für Grenzen, Quelle, Ziel, Abonnent)
- [ ] Keine Erweiterungen über den Umfang hinaus (siehe NOT Building)
- [ ] Selbsttragend — keine Rückfragen nötig

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Abonnent bleibt an einem Ereignis hängen (z. B. gelöschtes Mitglied) | M | Kalender veraltet dauerhaft | Unbekannte Teilnehmende überspringen, keine `AppException` im Handler; Test |
| Verschieben der Parser bricht `meals` | L | Regression | Verhalten 1:1, `:meals:test` + API-Tests |
| `when` über `DomainEvent` in `gamification` nicht mehr vollständig | H (Compilerfehler) | Build rot | `else -> return` + Test (Task 3) |
| Kalender und Idee laufen auseinander (Titeländerung, Absage) | M | Falsche Anzeige | Ereignisse im selben `dbQuery`; Ende-zu-Ende-API-Test |
| Exposed kennt partiellen Unique-Index nicht | M | doppelte Einträge bei Upsert | Upsert per Suchen+Update/Insert im selben `dbQuery`; Doppelzustellungs-Test |
| Phase 3 braucht `DONE` in der `CHECK`-Liste | H | Migrationsaufwand später | im Moduldesign notiert; SQLite-Tabellen-Neuaufbau in Phase 3 |

## Notes
- Produktfragen am 2026-12-12 mit dem Nutzer geklärt (siehe Design Decisions a–d).
- Selbst entschieden (im Plan begründet): vergangene Termine einer gelöschten Idee verschwinden aus dem Kalender;
  `GET /leisure/activities` statt Feld `nextActivity` an der Idee; Verschieben ohne optimistische Sperre.
- PRD-Architekturnotiz nannte `leisure.activity.planned/rescheduled/cancelled.v1` als Beispiel; ADR-0022 ersetzt das durch
  quellen-neutrale `schedule.entry.*`-Ereignisse.
- Umsetzung in einer **neuen Session** (Sonnet): `/ecc:prp-implement .claude/PRPs/plans/kalender-einplanen-backend.plan.md`.
