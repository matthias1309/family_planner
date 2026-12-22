# Plan: Aufgaben-Notiz – Backend/API (TASK Phase 6)

## Summary
Eine von Eltern zugewiesene Karte kann eine kurze Notiz (`note`, max. 200 Zeichen) tragen. Eltern geben sie beim
Zuweisen je Aufgabe mit und können sie bis zur Abnahme über einen neuen Endpunkt ändern oder entfernen; Board und
Verlauf liefern sie an alle aus. Alles additiv in `api/openapi.yaml`, damit die heutige Familien-App weiterläuft.

## User Story
Als Elternteil möchte ich einer zugewiesenen Aufgabe eine kurze Notiz mitgeben („Staub auch die Heizung ab“), damit das
Kind sieht, dass diesmal eine Kleinigkeit dazukommt.

## Problem → Solution
Einmalige Zusätze gehen heute nur mündlich oder als eigene Katalogaufgabe → optionales Textfeld an der Karte, nie am
Katalog; die nächste Zuweisung beginnt deshalb automatisch ohne Notiz.

## Metadata
- **Complexity**: Medium (kleine Änderung nach vorhandenem Muster `dueAt`, aber durch alle Schichten)
- **Source PRD**: `docs/01-requirements/tasks.prd.md`
- **PRD Phase**: 6 – Notiz Backend/API (REQ-TASK-029)
- **Estimated Files**: ~22 (Vertrag, Migration, 12 Produktionsdateien, 5 Testdateien, 3 Dokumente)

---

## UX Design
N/A — Backend/API. Die App-Seite folgt in Phase 7 (REQ-TASK-029 Anzeige, REQ-TASK-032 Hinweise und Erinnerung).

### Interaction Changes (API)
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| `POST /api/v1/tasks/cards` | `{memberId, catalogTaskIds, dueAt?}` | + optional `notes: [{catalogTaskId, note}]` | Eltern; `catalogTaskIds` unverändert |
| `PUT /api/v1/tasks/cards/{cardId}/note` | – | NEU: Body `{note: string \| null}` → 200 `TaskCardResponse` | Eltern; `DONE` oder selbst genommen → 409 |
| `TaskCard` (Board, Verlauf, alle Karten-Antworten) | … | + `note?` | nicht `required` |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/board/BoardService.kt` | 26–50, 99–111 | `assign` und `setDueAt` sind die Vorlage |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/board/BoardRules.kt` | 10–12, 61–89 | `validatedReason`, `newCard` |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/board/PoolService.kt` | all | Muster für einen kleinen eigenen Service |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/persistence/ExposedTaskCardRepository.kt` | 35–53, 119–154, 178–193 | Spalte schreiben/lesen, bedingtes Update |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/web/DueDateParsing.kt` | all | Schlüssel muss im Body stehen, nur explizites `null` löscht |
| P0 | `backend/tasks/src/main/kotlin/de/familyplanner/tasks/web/TaskRoutes.kt` | 42–53, 79–105 | Routen, Rollenprüfung |
| P1 | `api/openapi.yaml` | 904–925, 1048–1072, 2968–3009 | Pfade und Schemas |
| P1 | `backend/tasks/src/test/kotlin/de/familyplanner/tasks/fakes/*.kt` | all | Fakes müssen mitwachsen |
| P1 | `backend/tasks/src/test/kotlin/de/familyplanner/tasks/board/BoardServiceTest.kt` | 19–55, 308–362 | Unit-Testmuster |
| P1 | `backend/tasks/src/test/kotlin/de/familyplanner/tasks/persistence/ExposedTaskCardRepositoryTest.kt` | 33–85, 249–285 | Repository-Testmuster |
| P1 | `backend/app/src/test/kotlin/de/familyplanner/app/TasksBoardApiTest.kt` | 26–71, 266–330 | API-Tests mit Vertragsprüfung |
| P2 | `docs/03-design/tasks.md`, `docs/04-verification/traceability.md` | all | werden aktualisiert |

## External Documentation
Keine externe Recherche nötig — nur bestehende interne Muster (Ktor, Exposed v1, Flyway, kotlinx.serialization).

---

## Fachregeln (Referenz für alle Tasks)

- `note` gehört zur **Karte**, nie zur Katalogaufgabe. Text wird getrimmt; leer oder nur Leerzeichen = keine Notiz
  (`null`); sonst 1–`NOTE_MAX` = 200 Zeichen, länger → `400`. Zeilenumbrüche im Text sind erlaubt.
- **Zuweisen:** Die Notizen stehen in `notes`, je Eintrag eine `catalogTaskId` aus `catalogTaskIds`.
  - Aufgabe ohne Eintrag → Karte ohne Notiz.
  - `catalogTaskId`, die nicht in `catalogTaskIds` steht → `400 "Notiz passt zu keiner ausgewählten Aufgabe"`.
  - Dieselbe `catalogTaskId` zweimal in `notes` → `400 "Je Aufgabe ist nur eine Notiz möglich"`.
  - Steht eine Katalog-ID mehrfach in `catalogTaskIds`, gilt die Notiz für alle ihre Karten aus diesem Aufruf
    (die App kann das nicht erzeugen; der Server verhält sich nur eindeutig).
  - Jeder Fehler verwirft den ganzen Aufruf; es entsteht keine Karte.
- **Ändern/Entfernen:** nur Eltern (Kind → `403`), Karte in `TODO` oder `REVIEW`. `DONE` → `409 "Erledigte Aufgaben
  können nicht mehr geändert werden"`. Selbst genommene Karte → `409 "Selbst genommene Aufgaben haben keine Notiz"`.
  Unbekannte Karte → `404`. Body ohne Schlüssel `note` → `400 "Notiz fehlt"`; Wert kein String → `400 "Ungültige Notiz"`.
- Statusübergänge fassen `note` nie an. Beim Zurückweisen bleibt sie neben `rejectionReason` stehen.
- Alle angemeldeten Mitglieder lesen die Notiz über Board und Verlauf. Das Ereignis `task.accepted.v1` bleibt unverändert.

---

## Patterns to Mirror

### NAMING / KONSTANTEN
```kotlin
// SOURCE: backend/tasks/src/main/kotlin/de/familyplanner/tasks/board/TaskCard.kt:12-14
const val ASSIGN_MAX = 20
const val REASON_MAX = 200
const val DUE_DATE_MAX_DAYS = 365L
```

### VALIDIERUNG
```kotlin
// SOURCE: BoardRules.kt:10-12 — validatedName kommt aus de.familyplanner.core.error, trimmt und wirft AppException.Validation
/** Blank reasons count as none; otherwise 1..[REASON_MAX] characters. */
internal fun validatedReason(reason: String?): String? =
    reason?.takeIf { it.isNotBlank() }?.let { validatedName(it, "Begründung", REASON_MAX) }
```

### ERROR_HANDLING (Outcome → HTTP) und LOGGING
```kotlin
// SOURCE: BoardService.kt:105-110
when (cards.setDueAt(id, due)) {
    TransitionOutcome.CHANGED -> log.info("Task card due date set: {}", id.value)
    TransitionOutcome.NOT_FOUND -> throw AppException.NotFound(CARD_NOT_FOUND)
    TransitionOutcome.WRONG_STATUS -> throw AppException.Conflict("Erledigte Aufgaben können nicht mehr geändert werden")
}
return requireCard(id)
```
Fehlertexte deutsch. Nur IDs loggen, **nie den Notiztext**. `Validation` → 400, `Forbidden` → 403, `NotFound` → 404, `Conflict` → 409.

### REPOSITORY (bedingtes Update, atomar)
```kotlin
// SOURCE: ExposedTaskCardRepository.kt:119-129
dbQuery(db) {
    val changed =
        TaskCardsTable.update({ (TaskCardsTable.id eq id.value) and (TaskCardsTable.status neq TaskStatus.DONE.name) }) {
            it[TaskCardsTable.dueAt] = dueAt?.toEpochMilli()
        }
    outcome(changed, id)
}
```

### BODY-PARSING (Schlüssel Pflicht, `null` löscht)
```kotlin
// SOURCE: DueDateParsing.kt:15-21
internal fun dueAtOf(body: JsonObject): Instant? =
    when (val value = body["dueAt"]) {
        null -> throw AppException.Validation("Frist fehlt")
        is JsonNull -> null
        is JsonPrimitive -> parseDueAt(value.content)
        else -> throw AppException.Validation("Ungültige Frist")
    }
```

### ROUTE
```kotlin
// SOURCE: TaskRoutes.kt:101-104
put("/api/v1/tasks/cards/{cardId}/due-date") {
    call.requireParent()
    call.respondCard(board.setDueAt(call.cardId(), dueAtOf(call.receive<JsonObject>())))
}
```

### TEST_STRUCTURE (Unit, Fakes)
```kotlin
// SOURCE: BoardServiceTest.kt:335-344
@Test
fun `REQ-TASK-026 parent changes and clears the due date`() =
    runTest {
        val card = assignWithDue(fixture.child(), due(5))

        assertEquals(due(9), board.setDueAt(card.id, due(9)).dueAt)
        assertNull(board.setDueAt(card.id, null).dueAt)
        assertFailsWith<AppException.NotFound> { board.setDueAt(TaskCardId("missing"), due(1)) }
    }
```

### TEST_STRUCTURE (API, Vertragsprüfung)
```kotlin
// SOURCE: TasksBoardApiTest.kt:286-291
private suspend fun HttpClient.setDue(
    token: String,
    card: TaskCard,
    body: String,
    invalidRequestExpected: Boolean = false,
) = call(HttpMethod.Put, "$TASKS/cards/${card.id}/due-date", token, body, invalidRequestExpected = invalidRequestExpected)
```
`call(...)` prüft Request **und** Response gegen `openapi.yaml`. Verletzt ein Request absichtlich das Schema
(`{}`, 201 Zeichen, Zahl statt Text), muss `invalidRequestExpected = true` gesetzt sein; bei schemagültigen, aber
fachlich falschen Requests (fremde `catalogTaskId`) nicht.

---

## Files to Change

Basis: `T` = `backend/tasks/src/main/kotlin/de/familyplanner/tasks`, `TT` = `backend/tasks/src/test/kotlin/de/familyplanner/tasks`.

| File | Action | Justification |
|---|---|---|
| `api/openapi.yaml` | UPDATE | `TaskCard.note`, `AssignTasksRequest.notes`, Schemas `TaskNote`, `SetNoteRequest`, Pfad `…/note` |
| `backend/tasks/src/main/resources/db/migration/V21__tasks_note.sql` | CREATE | Spalte `task_cards.note` |
| `T/persistence/TasksTables.kt` | UPDATE | Spalte |
| `T/board/TaskCard.kt` | UPDATE | Feld `note`, `NOTE_MAX` |
| `T/board/Notes.kt` | CREATE | `CardNote`, `validatedNote`, `notesByTask` |
| `T/board/TaskCardRepository.kt` | UPDATE | `setNote` |
| `T/persistence/ExposedTaskCardRepository.kt` | UPDATE | schreiben, lesen, `setNote` |
| `T/board/BoardRules.kt` | UPDATE | `requireRemoved` → `requireApplied` |
| `T/board/BoardService.kt` | UPDATE | `assign(…, notes)`, `CARD_FROZEN`, `requireApplied` |
| `T/board/NoteService.kt` | CREATE | Notiz ändern/entfernen |
| `T/web/NoteParsing.kt` | CREATE | `noteOf(body)` |
| `T/web/TaskApiMappers.kt` | UPDATE | `note` ausgeben, `TaskNote.toCardNote()` |
| `T/web/TaskRoutes.kt` | UPDATE | `notes` beim Zuweisen, `noteRoutes` |
| `T/TasksModule.kt` | UPDATE | `NoteService` registrieren |
| `backend/app/src/main/kotlin/de/familyplanner/app/Application.kt` | UPDATE | Zeile 154: `NoteService` übergeben, Import |
| `TT/fakes/InMemoryTaskRepositories.kt`, `TT/fakes/TasksFixture.kt` | UPDATE | `setNote`, `notes`-Service |
| `TT/board/NotesTest.kt` | CREATE | Regeln, Zuweisen, Ändern, Übergänge |
| `TT/persistence/ExposedTaskCardRepositoryTest.kt` | UPDATE | Roundtrip, bedingtes Update, Übergänge |
| `backend/app/src/test/kotlin/de/familyplanner/app/TasksNoteApiTest.kt` | CREATE | Endpunkte mit Vertragsprüfung |
| `docs/03-design/tasks.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/tasks.prd.md` | UPDATE | Design, Nachweise, Phasenstatus |

## NOT Building
- Keine App-Änderung (Phase 7); Android muss nur weiter bauen, weil es dieselben Modelle generiert.
- Keine Benachrichtigung vom Server (REQ-TASK-032 läuft über den App-Abgleich, ADR-0013).
- Keine Notiz am Katalog, keine Notiz auf selbst genommenen Karten, keine Antworten, kein Änderungsverlauf, kein `noteChangedAt`.
- Keine Erweiterung von `task.accepted.v1`, keine Änderung an Pool, Punkten oder Sortierung.

---

## Step-by-Step Tasks

Reihenfolge je Task: Test zuerst (RED), dann Implementierung (GREEN), wie in `.claude/rules/ecc/common/testing.md`.

### Task 1: OpenAPI erweitern (contract-first, ADR-0004)
- **ACTION**: `api/openapi.yaml` additiv ändern (Skill `contract-first`).
- **IMPLEMENT**:
  - `TaskCard.properties`, nach `selfAssigned`: `note: { type: string, maxLength: 200, nullable: true }`.
  - `AssignTasksRequest.properties`, **nach** `dueAt`:
    ```yaml
        notes:
          type: array
          maxItems: 20
          description: Optionale Notiz je Aufgabe; jede catalogTaskId muss in catalogTaskIds stehen und darf nur einmal vorkommen.
          items: { $ref: '#/components/schemas/TaskNote' }
    ```
  - Neue Schemas nach `AssignTasksRequest`:
    ```yaml
    TaskNote:
      type: object
      required: [catalogTaskId, note]
      properties:
        catalogTaskId: { type: string, format: uuid }
        note: { type: string, maxLength: 200, description: 'Leer oder nur Leerzeichen = keine Notiz.' }

    SetNoteRequest:
      type: object
      required: [note]
      properties:
        note: { type: string, maxLength: 200, nullable: true }
    ```
  - Pfad `/api/v1/tasks/cards/{cardId}/note` direkt nach `…/due-date`: `put`, `operationId: setTaskNote`, `tags: [tasks]`,
    `summary: Notiz einer Karte setzen, ändern oder entfernen (nur Eltern)`,
    `description: note=null oder leer entfernt die Notiz. Erledigte (DONE) und selbst genommene Karten sind nicht änderbar.`,
    Parameter `CardId`, Body `SetNoteRequest` (required), Antworten wie bei `due-date` (200, 400, 401, 403, 404, 409, 429).
  - `description` von `POST /cards` ergänzen: „Notizen gelten nur für die Karten dieses Aufrufs.“
- **MIRROR**: `setTaskDueDate` (Zeilen 1048–1072).
- **GOTCHA**: `note` und `notes` **nicht** `required`. `notes` muss die letzte Eigenschaft von `AssignTasksRequest` sein:
  Android ruft den generierten Konstruktor positional auf (`RemoteTaskRepository.kt:34`,
  `AssignTasksRequest(memberId, catalogTaskIds, dueAt?.toString())`). Texte mit `: ` in YAML quoten (brach in Phase 4 den Generator).
- **VALIDATE**: `cd backend && ./gradlew :api-contract:build`

### Task 2: Migration, Tabelle, Domänenfeld
- **ACTION**: Spalte und Feld ergänzen.
- **IMPLEMENT**:
  ```sql
  -- TASK phase 6: optional one-off note on an assigned card (REQ-TASK-029); belongs to the card, not to the catalog task.
  ALTER TABLE task_cards ADD COLUMN note TEXT;
  ```
  - `TasksTables.kt`: `val note = varchar("note", NOTE_LENGTH).nullable()` in `TaskCardsTable`, `private const val NOTE_LENGTH = 200`.
  - `TaskCard.kt`: `const val NOTE_MAX = 200`; letztes Feld der Data Class:
    ```kotlin
    /** One-off hint from the parents for this card only (REQ-TASK-029). */
    val note: String? = null,
    ```
  - `ExposedTaskCardRepository`: in `createAll` `this[TaskCardsTable.note] = card.note`, in `toCard()` `note = this[TaskCardsTable.note]`.
- **GOTCHA**: Flyway-Versionen sind global über alle Module; höchste ist `V20` (leisure). Vor dem Anlegen mit
  `find backend -name 'V*.sql' -not -path '*/build/*'` prüfen, ob `V21` noch frei ist, sonst die nächste freie Nummer nehmen.
- **VALIDATE**: `ExposedTaskCardRepositoryTest`: `REQ-TASK-029 note round-trips` (Karte mit und ohne Notiz).

### Task 3: Notiz-Regeln als reine Funktionen
- **ACTION**: `board/Notes.kt` anlegen.
- **IMPLEMENT**:
  ```kotlin
  package de.familyplanner.tasks.board

  import de.familyplanner.core.error.AppException
  import de.familyplanner.core.error.validatedName
  import de.familyplanner.tasks.catalog.CatalogTaskId

  /** A note for the card(s) created from [catalogTaskId] in one assignment. */
  data class CardNote(
      val catalogTaskId: CatalogTaskId,
      val note: String,
  )

  /** Blank notes count as none; otherwise 1..[NOTE_MAX] characters (REQ-TASK-029). */
  internal fun validatedNote(note: String?): String? = note?.takeIf { it.isNotBlank() }?.let { validatedName(it, "Notiz", NOTE_MAX) }

  /** Validated notes by catalog task; each must refer to one of [assigned] and appear only once. */
  internal fun notesByTask(
      notes: List<CardNote>,
      assigned: List<CatalogTaskId>,
  ): Map<CatalogTaskId, String?> {
      if (notes.any { it.catalogTaskId !in assigned }) throw AppException.Validation("Notiz passt zu keiner ausgewählten Aufgabe")
      if (notes.distinctBy { it.catalogTaskId }.size != notes.size) throw AppException.Validation("Je Aufgabe ist nur eine Notiz möglich")
      return notes.associate { it.catalogTaskId to validatedNote(it.note) }
  }
  ```
- **MIRROR**: `validatedReason`, `DueDates.kt` (eigene Datei je Regelgruppe).
- **VALIDATE**: `NotesTest`, Fälle mit „Task 3“ in der Testing Strategy (rufen die Funktionen direkt auf).

### Task 4: Zuweisen mit Notizen
- **ACTION**: `BoardService.assign` erweitern.
- **IMPLEMENT**: Parameter `notes: List<CardNote> = emptyList()` als letzten ergänzen, und:
  ```kotlin
  val due = validatedDueAt(dueAt, now)
  val noteOf = notesByTask(notes, catalogTaskIds)
  val created =
      catalogTaskIds.map { taskId ->
          newCard(TaskCardId(newId()), memberId, availableTask(available, taskId), now, due).copy(note = noteOf[taskId])
      }
  ```
- **GOTCHA**: `newCard` **keinen** achten Parameter geben: detekt `LongParameterList` (`functionThreshold: 8`) schlägt
  ab 8 an, `newCard` hat schon 7. Deshalb `.copy(note = …)`. Alle Prüfungen laufen vor `cards.createAll`.
- **VALIDATE**: `NotesTest`, Fälle mit „Task 4“; bestehende `REQ-TASK-020`/`-026`-Tests bleiben unverändert grün.

### Task 5: Repository `setNote`
- **ACTION**: Interface, Exposed und Fake ergänzen.
- **IMPLEMENT**:
  ```kotlin
  /** Sets or clears the note unless the card is DONE or self-assigned ([TransitionOutcome.WRONG_STATUS]). */
  suspend fun setNote(
      id: TaskCardId,
      note: String?,
  ): TransitionOutcome
  ```
  Exposed: wie `setDueAt`, Bedingung zusätzlich `and (TaskCardsTable.selfAssigned eq false)`, `it[TaskCardsTable.note] = note`, dann `outcome(changed, id)`.
  Fake:
  ```kotlin
  val card = cards[id] ?: return TransitionOutcome.NOT_FOUND
  if (card.status == TaskStatus.DONE || card.selfAssigned) return TransitionOutcome.WRONG_STATUS
  cards[id] = card.copy(note = note)
  return TransitionOutcome.CHANGED
  ```
- **GOTCHA**: `transition(...)` nicht anfassen; die Notiz überlebt Übergänge von selbst.
- **VALIDATE**: `ExposedTaskCardRepositoryTest`: `REQ-TASK-029 setNote sets and clears unless the card is done or self-assigned`
  (auch `NOT_FOUND`), `REQ-TASK-029 transitions leave the note alone` (REPORT, REJECT mit Grund, REPORT, ACCEPT).

### Task 6: NoteService
- **ACTION**: `board/NoteService.kt` anlegen, in `TasksModule` registrieren (`single { NoteService(get()) }`), in `TasksFixture`
  `val notes = NoteService(cardRepository)`.
- **IMPLEMENT**:
  ```kotlin
  /** Parents change the note of an assigned card until it is accepted (REQ-TASK-029). */
  class NoteService(
      private val cards: TaskCardRepository,
  ) {
      private val log = LoggerFactory.getLogger(NoteService::class.java)

      /** Sets, changes or (with `null` or blank) clears the note. */
      suspend fun setNote(
          id: TaskCardId,
          note: String?,
      ): TaskCard {
          val valid = validatedNote(note)
          if (requireCard(id).selfAssigned) throw AppException.Conflict("Selbst genommene Aufgaben haben keine Notiz")
          requireApplied(cards.setNote(id, valid), CARD_FROZEN)
          log.info("Task card note changed: {}", id.value)
          return requireCard(id)
      }

      private suspend fun requireCard(id: TaskCardId): TaskCard = cards.findById(id) ?: throw AppException.NotFound(CARD_NOT_FOUND)
  }
  ```
  In `BoardService.kt` neben `CARD_NOT_FOUND`: `internal const val CARD_FROZEN = "Erledigte Aufgaben können nicht mehr geändert werden"`
  und in `setDueAt` statt des Literals verwenden.
  In `BoardRules.kt:39-49` `requireRemoved` in `requireApplied` umbenennen (gleiches Mapping, nicht mehr nur fürs
  Entfernen), KDoc anpassen („Maps the [outcome] of a conditional write …“) und die zwei Aufrufe in `BoardService.remove` nachziehen.
- **IMPORTS**: `de.familyplanner.core.error.AppException`, `org.slf4j.LoggerFactory`.
- **GOTCHA**: Nicht in `BoardService` einbauen: Die Klasse hat 14 Funktionen, detekt `TooManyFunctions` (1.23.8) meldet ab 15.
  Das Outcome nicht per `when` in `setNote` auflösen: Mit drei `throw` verletzt die Funktion `ThrowsCount` (max. 2).
- **VALIDATE**: `NotesTest`, Fälle mit „Task 6“; `./gradlew :tasks:detekt`.

### Task 7: Web-Schicht
- **ACTION**: Parsing, Mapper, Routen, Verdrahtung.
- **IMPLEMENT**:
  - `web/NoteParsing.kt`:
    ```kotlin
    /** Reads `note` of a note body. The key must be present, so `{}` never clears a note; explicit `null` does. */
    internal fun noteOf(body: JsonObject): String? {
        val value = body["note"] ?: throw AppException.Validation("Notiz fehlt")
        if (value is JsonNull) return null
        if (value !is JsonPrimitive || !value.isString) throw AppException.Validation("Ungültige Notiz")
        return value.content
    }
    ```
    Imports: `AppException`, `kotlinx.serialization.json.{JsonNull, JsonObject, JsonPrimitive}`.
  - `TaskApiMappers.kt`: `note = note` in `TaskCard.toApi()`; dazu
    `fun ApiTaskNote.toCardNote() = CardNote(CatalogTaskId(catalogTaskId), note)`
    mit `import de.familyplanner.api.model.TaskNote as ApiTaskNote`, `CardNote`, `CatalogTaskId`.
  - `TaskRoutes.kt`, `POST /cards`:
    `board.assign(MemberId(request.memberId), ids, parseDueAt(request.dueAt), request.notes.orEmpty().map { it.toCardNote() })`.
  - `taskRoutes(catalog, board, pool, notes: NoteService)` ruft zusätzlich `noteRoutes(notes)`:
    ```kotlin
    private fun Route.noteRoutes(notes: NoteService) {
        put("/api/v1/tasks/cards/{cardId}/note") {
            call.requireParent()
            call.respondCard(notes.setNote(call.cardId(), noteOf(call.receive<JsonObject>())))
        }
    }
    ```
  - `Application.kt:154`: viertes Argument `get<NoteService>()`, Import `de.familyplanner.tasks.board.NoteService`.
- **GOTCHA**: Den Body als `JsonObject` lesen, nicht als `SetNoteRequest`: Mit `explicitNulls = false` würde `{}` sonst still
  als `null` gelesen und die Notiz löschen. `JsonNull` ist selbst ein `JsonPrimitive`, also zuerst prüfen. Dieselbe
  Einstellung lässt `note: null` in Antworten weg; das ist mit dem Vertrag vereinbar.
- **VALIDATE**: `./gradlew :app:compileKotlin`

### Task 8: API-Tests
- **ACTION**: `TasksNoteApiTest.kt` in `backend/app/src/test/kotlin/de/familyplanner/app` anlegen.
- **IMPLEMENT**: Aufbau (`dir`, `start()`, Hilfen `catalogTask`, `board`, `card()`, `act`) wie `TasksBoardApiTest`; die Hilfen sind dort
  `private`, daher die benötigten in der neuen Klasse anlegen. Testfälle siehe Testing Strategy.
- **GOTCHA**: `TasksBoardApiTest` nicht weiter füllen (detekt `LargeClass`/`TooManyFunctions`). Zwei Katalogaufgaben brauchen
  keine unterschiedlichen Titel, zur Lesbarkeit trotzdem vergeben.
- **VALIDATE**: `./gradlew :app:test --tests 'de.familyplanner.app.Tasks*'`

### Task 9: Dokumentation
- **ACTION**: Nach grünen Tests aktualisieren.
- **IMPLEMENT**:
  - `docs/03-design/tasks.md`: REQ-TASK-029 (Phase 6) bei „Abgedeckte Anforderungen“; Zeile „Notiz (`note`)“ in der
    Begriffstabelle; Endpunkt `PUT …/note` und `notes` beim Zuweisen; Migration `V21`; Grenze „Notiz ≤ 200“; Testfälle.
  - `docs/04-verification/traceability.md`: Zeile REQ-TASK-029 mit `NotesTest`, `ExposedTaskCardRepositoryTest`,
    `TasksNoteApiTest`; Status „umgesetzt (Backend; App in Phase 7)“. REQ-TASK-032 bleibt „geplant“.
  - `docs/01-requirements/tasks.prd.md`: Phase 6 auf `complete`, Plan- und Berichtspfad; Plan nach `plans/completed/` verschieben.
- **VALIDATE**: `git diff --check`; Links stimmen.

---

## Testing Strategy

### Unit Tests (`NotesTest`, alle mit Präfix `REQ-TASK-029`)

Die Fälle entstehen im genannten Task; vorher kompilieren sie nicht.

| Task | Test | Input | Expected Output |
|---|---|---|---|
| 3 | blank note counts as none, text is trimmed | `null`, `"   "`, `" Heizung "` | `null`, `null`, `"Heizung"` |
| 3 | 200 characters pass, 201 are rejected | `"x".repeat(200)` / `201` | ok / `Validation` |
| 3 | note for a task that is not assigned is rejected | fremde ID | `Validation` |
| 3 | two notes for one task are rejected | gleiche ID doppelt | `Validation` |
| 4 | note lands only on its own card | zwei Aufgaben, Notiz nur für die erste | erste Karte mit Notiz, zweite `null` |
| 4 | next assignment starts without a note (Kernwunsch) | Aufgabe mit Notiz, dann erneut ohne `notes` | zweite Karte `null`, erste unverändert |
| 4 | assigning without notes leaves them empty | kein `notes` | `null` |
| 4 | an invalid note creates no card | 201 Zeichen bei einer von zwei Aufgaben | `Validation`, keine Karte |
| 4 | task assigned twice puts the note on both cards | `[a, a]` + eine Notiz | beide Karten mit Notiz |
| 6 | parent adds, changes and clears the note | `setNote` Text, Text, `null`, `"  "` | jeweils neuer Stand, zuletzt `null` |
| 6 | note of a reported card can still change | Karte in `REVIEW` | geändert |
| 6 | note of a done card cannot change | Karte in `DONE` | `Conflict`, Text bleibt |
| 6 | self-assigned card takes no note | Pool-Karte | `Conflict` |
| 6 | unknown card is not found | `"missing"` | `NotFound` |
| 6 | rejection keeps the note next to the reason | melden, zurückweisen mit Grund | Notiz und Grund vorhanden |

### API-Tests (`TasksNoteApiTest`)

| Test | Prüft |
|---|---|
| parent assigns with a note and everyone sees it | 201; Board mit Eltern-, Kind-Token zeigt `note`; zweite Karte ohne |
| parent changes and clears the note | 200, neuer Text; `{"note":null}` → `note` ist `null` |
| missing key does not clear the note | `{}` → 400 (`invalidRequestExpected`), Notiz danach noch da |
| too long or non-text note is rejected | 201 Zeichen und `{"note":5}` → 400 (`invalidRequestExpected`), beim Zuweisen und Ändern |
| note for a task outside the call is rejected | 400, Board bleibt leer |
| child cannot change a note | Kind-Token → 403 |
| done card keeps its note in the history | nach `acceptance`: `PUT` → 409, Verlauf enthält `note` |
| self-assigned card gets 409, unknown card 404 | Katalogaufgabe mit `childSelectable: true`, `POST /pool/{id}/cards` als Kind |

### Edge Cases Checklist
- [ ] Leere Eingabe und nur Leerzeichen
- [ ] Genau 200 und 201 Zeichen
- [ ] Falscher Typ, fehlender Schlüssel
- [ ] Gleichzeitige Abnahme: bedingtes `UPDATE` verhindert Änderungen an `DONE`
- [ ] Kind ohne Berechtigung
- [ ] Alte App: Zuweisen ohne `notes`

---

## Validation Commands

### Static Analysis
```bash
cd backend && ./gradlew ktlintCheck detekt
```
EXPECT: keine Befunde (`./gradlew ktlintFormat` behebt Formatierung)

### Unit Tests
```bash
cd backend && ./gradlew :tasks:test
```
EXPECT: alle grün

### Full Test Suite (wie CI)
```bash
cd backend && ./gradlew check koverVerify
```
EXPECT: keine Regression, Abdeckung ≥ 80 %

### Android gegen den neuen Vertrag
```bash
cd android && ./gradlew :feature:tasks:testDebugUnitTest compileDebugUnitTestKotlin
```
EXPECT: baut und testet ohne Codeänderung in `android/`

### Manual Validation (Testinstanz, Port 8097, nach Deploy)
- [ ] Aktuelle App weist eine Aufgabe zu, meldet und nimmt ab, wie bisher.
- [ ] Bestehende Karten sind nach der Migration noch auf dem Board.

---

## Acceptance Criteria
- [ ] Serverseitige Abnahmekriterien von REQ-TASK-029 sind durch Tests mit REQ-ID belegt
- [ ] Alle Validierungsbefehle laufen durch
- [ ] Vertrag nur additiv geändert; Android baut unverändert

## Completion Checklist
- [ ] Muster `dueAt` durchgängig gespiegelt
- [ ] Kein Notiztext in Logs
- [ ] `/ecc:code-review` ohne offene CRITICAL/HIGH-Befunde
- [ ] Bericht unter `.claude/PRPs/reports/aufgaben-notiz-backend-report.md`
- [ ] Umsetzung auf eigenem Branch, z. B. `feat/aufgaben-notiz-backend`

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Neues Request-Feld bricht den positionalen Android-Aufruf | M | M | `notes` als letzte Eigenschaft, Android-Tests in der Validierung |
| `{}` löscht die Notiz still | M | M | Body als `JsonObject`, eigener API-Test |
| `V21` wird parallel von einem anderen Feature belegt | L | M | vor dem Anlegen prüfen (Task 2) |
| detekt-Grenzen (Funktionen, Parameter) | M | L | `NoteService` und `.copy(note = …)` statt Erweiterung bestehender Stellen |

## Notes
- **Warum `notes` als Liste statt `catalogTaskIds` als Objekte:** Das bestehende Feld bleibt gültig, die alte App braucht keine Änderung.
- **Unterschied zur Frist:** `PUT …/due-date` erlaubt der Server auch auf selbst genommenen Karten; bei der Notiz verlangt REQ-TASK-029 ausdrücklich `409`.
- **Kein Zeitstempel für Notizänderungen:** Phase 7 erkennt Änderungen durch Vergleich des letzten mit dem neuen Stand (`taskNotices`).
- **Kein ADR nötig:** keine neue Architekturentscheidung.
