# Plan: Aufgaben-Notiz – App (TASK Phase 7)

## Summary
Die Android-App nutzt die Notiz-API aus Phase 6: Eltern geben beim Zuweisen je ausgewählter Aufgabe eine kurze Notiz mit und
ändern oder entfernen sie an der Karte. Board, Verlauf und „Heute“ zeigen sie (offline aus dem Cache), Hinweise und
Fristerinnerung enthalten sie. Keine Backend- oder API-Änderung.

## User Story
Als Elternteil möchte ich einer zugewiesenen Aufgabe eine kurze Notiz mitgeben, damit das Kind schon in der Benachrichtigung
und auf der Karte sieht, dass diesmal eine Kleinigkeit dazukommt.

## Problem → Solution
Das Backend kennt die Notiz (PR 85), die App ignoriert `note` → App liest, zeigt, speichert und bearbeitet sie und nimmt sie in
Hinweise und Erinnerung auf.

## Metadata
- **Complexity**: Medium–Large (viele kleine Änderungen, keine neuen Konzepte)
- **Source PRD**: `docs/01-requirements/tasks.prd.md`
- **PRD Phase**: 7 – Notiz App (REQ-TASK-029, REQ-TASK-032)
- **Estimated Files**: ~42 (4 neu + 20 geändert Produktion, 15 Tests, 4 Doku/Version)

Pfadkürzel in diesem Plan:
- `MAIN` = `android/feature/tasks/src/main/kotlin/de/familyplanner/android/feature/tasks`
- `TEST` = `android/feature/tasks/src/test/kotlin/de/familyplanner/android/feature/tasks`
- Paket-Präfix `…tasks` = `de.familyplanner.android.feature.tasks`

---

## UX Design

### Before
```
Zuweisen (Eltern)            Karte (alle)                     Hinweis (Kind)
┌───────────────────┐        ┌ 🛁 Bad putzen        3 P. ┐    Neue Aufgabe: Bad putzen
│ ☑ 🛁 Bad putzen   │        │ Frist: Sa. 01.11. 18:00   │    Erledige sie, wann es passt.
│ ☑ Müll            │        │                [Erledigt] │
│ [Zuweisen (2)]    │        └───────────────────────────┘
└───────────────────┘
```

### After
```
Zuweisen (Eltern)                        Karte (alle, jeder Status)
┌──────────────────────────────────┐     ┌ 🛁 Bad putzen                 3 P. ┐
│ ☑ 🛁 Bad putzen            3 P.  │     │ Notiz: Staub auch die Heizung ab   │ (voller Text)
│   ┌ Notiz zu „Bad putzen“ (opt.)┐│     │ Zurückgewiesen: „Ecken fehlen“     │ (rot)
│   │ Staub auch die Heizung ab   ││     │ Frist: Sa. 01.11. 18:00            │
│   └ 25/200 ─────────────────────┘│     │                         [Erledigt] │
│ ☐ Müll                     1 P.  │     └────────────────────────────────────┘
│ [Zuweisen (1)]                   │     Eltern ⋮: Direkt abnehmen · Frist ändern · Notiz ändern · Entfernen
└──────────────────────────────────┘
Dialog „Notiz ändern“                    „Heute“ (Kind)
┌──────────────────────────────────┐     Bad putzen · bis Sa. 01.11. 18:00
│ Notiz zu „Bad putzen“            │     Notiz: Staub auch die Heizung ab   (max. 2 Zeilen, …)
│ [Staub auch die Heizung ab     ] │
│ 25/200                           │     Hinweise (Kind)
│ [Notiz entfernen] [Abbrechen]    │     Neue Aufgabe: Bad putzen / Notiz: Staub auch die Heizung ab
│                      [Speichern] │     Neue Notiz: Bad putzen   / Staub auch die Heizung ab
└──────────────────────────────────┘     Frist bald: Bad putzen   / Bis … erledigen. ⏎ Notiz: …
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Zuweisen | Häkchen je Aufgabe | + Notizfeld unter jeder **angehakten** Aufgabe, Zähler n/200 | Startet immer leer (neues ViewModel je Aufruf) |
| Karte (Eltern, TODO/REVIEW, nicht selbst genommen) | Menü | + „Notiz ändern“ → Dialog (auch zum Ergänzen) | Offline ausgeblendet wie alle Aktionen |
| Karte (alle) | – | Zeile „Notiz: …“, ungekürzt, in jedem Status | Begründung bleibt rot mit „Zurückgewiesen: „…““ |
| Verlauf | „erledigt am …“ | + Zeile „Notiz: …“ | |
| „Heute“ (Kind) | Titel mit Frist | + Notiz darunter, höchstens 2 Zeilen | Weiter nur die ersten 3 offenen Karten |
| Hinweis „Neue Aufgabe“ | Standardtext | mit Notiz: „Notiz: …“ statt Standardtext | ohne Notiz unverändert |
| Neuer Hinweis | – | „Neue Notiz: Bad putzen“ + Text | nur Kind, eigene Karte in TODO, Notiz neu/geändert |
| Fristerinnerung | „Bis … erledigen.“ | + zweite Zeile „Notiz: …“ | aus dem Cache |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `MAIN/domain/board/{Models,BoardRules,UseCases,Ports,TaskLimits}.kt` | all | Werden erweitert |
| P0 | `MAIN/domain/notice/NoticeRules.kt`, `TaskNotice.kt` | all | Hinweisregeln |
| P0 | `MAIN/data/TaskDueDateApi.kt`, `RemoteTaskRepository.kt`, `Mappers.kt`, `StoredBoard.kt` | all | Muster für explizites `null`, Abbildung, Cache |
| P0 | `MAIN/ui/board/BoardViewModel.kt` | 46–255 | State/Events/`perform`/`change` |
| P0 | `MAIN/ui/assign/{AssignViewModel,AssignScreen}.kt` | all | Notizfeld je Aufgabe |
| P1 | `MAIN/ui/board/{TaskCardItem,BoardScreen,RejectDialog}.kt`, `MAIN/ui/due/DueDateDialogs.kt` | all | Karten-UI, Dialogmuster |
| P1 | `MAIN/data/AndroidTaskNotifier.kt`, `MAIN/domain/reminder/TaskReminderUseCases.kt`, `MAIN/domain/board/DueDates.kt` | all | Texte, Erinnerung |
| P1 | `MAIN/ui/{Labels.kt,today/*,history/HistoryScreen.kt}`, `MAIN/TasksModule.kt` | all | Anzeige, Koin |
| P1 | `TEST/fakes/Fakes.kt`, `android/app/src/test/kotlin/de/familyplanner/android/app/AppTaskFakes.kt` | all | Beide Fakes implementieren `TaskRepository` |
| P2 | `docs/03-design/tasks.md` | ab „App-Seite (Phase 3)“ | Moduldesign, wird ergänzt |
| P2 | `api/openapi.yaml` | 1074–1100, 2996–3042 | Vertrag (nur lesen) |

## External Documentation
Keine externe Recherche nötig – das Feature nutzt nur etablierte interne Muster.

## API-Vertrag (fertig, nicht ändern)

- Lesen: `TaskCard.note: String?` (Board, Verlauf, alle Karten-Antworten).
- Zuweisen: `POST /api/v1/tasks/cards` mit optional `notes: [{catalogTaskId, note}]`. Eine `catalogTaskId`, die nicht in
  `catalogTaskIds` steht oder doppelt ist → **400, dann entsteht keine einzige Karte**.
- Ändern: `PUT /api/v1/tasks/cards/{cardId}/note`, Body `{"note": "…"}` oder `{"note": null}`; `{}` → 400; Kind → 403;
  `DONE` oder selbst genommen → 409. Antwort 200 mit der Karte.
- Der Server trimmt (`String.trim()`) und prüft danach `length ≤ 200` in UTF-16-Einheiten – dieselbe Zählung wie Kotlins
  `String.length` in der App. Zeilenumbrüche sind erlaubt.

Generierte Klassen (Paket `de.familyplanner.api.model`, mit `:core:api:openApiGenerate` geprüft):
```kotlin
data class AssignTasksRequest(val memberId: String, val catalogTaskIds: List<String>, val dueAt: String? = null, val notes: List<TaskNote>? = null)
data class TaskNote(val catalogTaskId: String, val note: String)
data class TaskCard(/* … */, val selfAssigned: Boolean? = false, val note: String? = null)
```

---

## Patterns to Mirror

### USE_CASE + CACHE (Validierung vor dem Server, Cache mitführen)
```kotlin
// SOURCE: MAIN/domain/board/UseCases.kt:91-107
/** Setzt, ändert oder entfernt (`null`) die Frist einer Karte (REQ-TASK-026). */
class SetDueDateUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
    private val clock: Clock = Clock.system(BerlinZone),
) {
    suspend operator fun invoke(
        cardId: String,
        dueAt: Instant?,
    ): ApiResult<TaskCard> {
        validateDueAt(dueAt, clock.instant())?.let { return ApiResult.Failure(it) }
        return repository.setDueDate(cardId, dueAt).also { result ->
            if (result is ApiResult.Success) updateCache(sessions, cache) { it.replacing(result.data) }
        }
    }
}
```

### ERROR_HANDLING (Validierungsregel liefert `null` = gültig)
```kotlin
// SOURCE: MAIN/domain/board/DueDates.kt:21-25
/** `null` = gültig; die Frist muss in der Zukunft liegen (der Server prüft ebenso). */
fun validateDueAt(
    dueAt: Instant?,
    now: Instant,
): AppError.Validation? = if (dueAt != null && !dueAt.isAfter(now)) AppError.Validation("Die Frist muss in der Zukunft liegen") else null
```

### EXPLICIT_NULL_BODY
```kotlin
// SOURCE: MAIN/data/TaskDueDateApi.kt:13-25
/**
 * Eigener Endpunkt, weil `explicitNulls = false` ein `dueAt: null` der generierten Klasse wegließe –
 * der Server verlangt den Schlüssel (`{}` ergibt 400).
 */
interface TaskDueDateApi {
    @PUT("api/v1/tasks/cards/{cardId}/due-date")
    suspend fun setTaskDueDate(
        @Path("cardId") cardId: String,
        @Body body: JsonObject,
    ): Response<TaskCardResponse>
}

internal fun dueDateBody(dueAt: Instant?): JsonObject = buildJsonObject { put("dueAt", dueAt?.toString()) }
```

### REPOSITORY_PATTERN
```kotlin
// SOURCE: MAIN/data/RemoteTaskRepository.kt:39-42
override suspend fun setDueDate(
    cardId: String,
    dueAt: Instant?,
): ApiResult<TaskCard> = apiCall(json, { dueDates.setTaskDueDate(cardId, dueDateBody(dueAt)) }) { it.data?.toDomain() }
```

### DETEKT_SUPPRESS (Schnittstelle mit elf Funktionen)
```kotlin
// SOURCE: android/feature/gamification/src/main/kotlin/de/familyplanner/android/feature/gamification/domain/Ports.kt:41-43
// Spiegelt die elf Endpunkte für Belohnungen, Einlösungen und Sparziel; Aufteilen würde nur Adapter und Fakes verdoppeln.
@Suppress("TooManyFunctions")
interface RewardRepository {
```

### TEXT_FIELD mit Zähler
```kotlin
// SOURCE: MAIN/ui/board/RejectDialog.kt:33-40
OutlinedTextField(
    value = reason,
    onValueChange = onReasonChange,
    label = { Text(stringResource(R.string.tasks_reject_reason)) },
    minLines = REASON_MIN_LINES,
    supportingText = { Text("${reason.length}/${TaskLimits.REASON_MAX}") },
    modifier = Modifier.fillMaxWidth(),
)
```

### DIALOG mit „entfernen“ neben „Abbrechen“
```kotlin
// SOURCE: MAIN/ui/due/DueDateDialogs.kt:98-101
dismissButton = {
    if (allowRemove) TextButton(onClick = onRemove) { Text(stringResource(R.string.tasks_due_remove)) }
    TextButton(onClick = onDismiss) { Text(stringResource(UiR.string.action_cancel)) }
},
```

### LOGGING_PATTERN
Diese Phase braucht kein neues Logging. Cache-Fehler protokolliert `DataStoreBoardCache` bereits mit `Log.w(TAG, …)`
(`MAIN/data/DataStoreBoardCache.kt:28`). Notiztexte nie loggen (persönliche Inhalte).

### TEST_STRUCTURE
```kotlin
// SOURCE: TEST/data/RemoteTaskRepositoryTest.kt:172-182
@Test
fun `REQ-TASK-026 removing the due date sends explicit null`() =
    runTest {
        enqueue(200, ok(cardJson()))

        repository.setDueDate("t-1", null)

        val request = server.takeRequest()
        assertEquals("PUT /api/v1/tasks/cards/t-1/due-date", "${request.method} ${request.url.encodedPath}")
        assertEquals("""{"dueAt":null}""", request.body?.utf8())
    }
```
Handgeschriebene Fakes statt Mock-Bibliothek; Testnamen englisch mit REQ-ID; Compose-Tests mit `RobolectricTestRunner` und
`createComposeRule()`; Listen-Einträge außerhalb des Bildschirms mit `compose.scrollTo(text)` (`TEST/ui/TestSupport.kt:21`).

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `MAIN/domain/board/Notes.kt` | CREATE | Regeln: normalisieren, prüfen, Eingabe begrenzen |
| `MAIN/domain/board/{Models,TaskLimits,BoardRules,Ports,UseCases,DueDates}.kt` | UPDATE | Feld, Grenze, Aktion, Port, Use Cases, Erinnerung |
| `MAIN/domain/notice/{TaskNotice,NoticeRules}.kt` | UPDATE | Notiz in Hinweisen, neuer Hinweis |
| `MAIN/domain/reminder/TaskReminderUseCases.kt` | UPDATE | Notiz in der Erinnerung |
| `MAIN/data/TaskNoteApi.kt` | CREATE | `PUT …/note` mit explizitem `null` |
| `MAIN/data/{RemoteTaskRepository,Mappers,StoredBoard,AndroidTaskNotifier}.kt` | UPDATE | Senden, lesen, Cache, Texte |
| `MAIN/ui/note/NoteField.kt`, `MAIN/ui/note/NoteDialog.kt` | CREATE | Gemeinsames Feld, Dialog an der Karte |
| `MAIN/ui/Labels.kt`, `MAIN/ui/board/{BoardViewModel,BoardScreen,TaskCardItem}.kt` | UPDATE | Aktion, Dialog, Anzeige |
| `MAIN/ui/assign/{AssignViewModel,AssignScreen}.kt` | UPDATE | Notizfeld je Aufgabe |
| `MAIN/ui/today/{TodayTasksViewModel,TodayTasksCard}.kt`, `MAIN/ui/history/HistoryScreen.kt` | UPDATE | Anzeige |
| `MAIN/TasksModule.kt`, `android/feature/tasks/src/main/res/values/strings.xml` | UPDATE | Koin, Texte |
| `TEST/domain/NotesTest.kt` | CREATE | Regeln |
| `TEST/fakes/Fakes.kt`, `android/app/src/test/…/app/{AppTaskFakes,AppNavHostTest}.kt` | UPDATE | Port- und Konstruktor-Signaturen (sonst kompiliert `app` nicht) |
| `TEST/domain/{BoardRulesTest,UseCasesTest,NoticeRulesTest,SyncTaskNoticesUseCaseTest,TaskReminderUseCasesTest}.kt` | UPDATE | Unit-Tests |
| `TEST/data/{RemoteTaskRepositoryTest,DataStoreBoardCacheTest,AndroidTaskNotifierTest}.kt` | UPDATE | Integration |
| `TEST/ui/{BoardViewModelTest,BoardScreenTest,FlowViewModelsTest,TaskScreensTest,TodayTasksTest}.kt` | UPDATE | UI |
| `android/app/build.gradle.kts` | UPDATE | Version (App-Phasen erhöhen sie jeweils) |
| `docs/03-design/tasks.md`, `docs/04-verification/traceability.md`, `android/README.md` | UPDATE | Design, Nachweis, Abnahme-Checkliste |

## NOT Building

- Änderungen an `api/openapi.yaml` oder `backend/`.
- Notiz an der Katalogaufgabe, Vorschläge aus früheren Notizen, Antworten der Kinder, Änderungsverlauf.
- Notizfeld im Pool (selbst genommene Karten haben keine Notiz).
- Mehr als 3 Titel auf „Heute“; eine Notiz an der vierten offenen Karte steht nur auf dem Board.
- Notiz in Hinweisen an Eltern oder im Hinweis „abgenommen“.
- Hinweis bei entfernter Notiz oder bei Karten außerhalb von TODO.
- Umbau der Regel „Wer das Board geladen hat, bekommt dazu keinen Hinweis mehr“.

---

## Step-by-Step Tasks

TDD je Task: Tests aus „Testing Strategy“ zuerst schreiben, fehlschlagen sehen, dann implementieren. **Zwei Gruppen
kompilieren nur gemeinsam:** Tasks 3–5 (Port, Repository, Fakes) und Tasks 6–7 (neuer Hinweistyp, erschöpfendes `when` im
Notifier). Ihre Tests laufen erst am Ende der Gruppe. Die Codeausschnitte sind teils verdichtet (Datenklassen in einer Zeile);
vor `ktlintCheck` einmal `./gradlew ktlintFormat` ausführen.

### Task 0: Vorbedingung prüfen
- **ACTION**: Neuer Branch von aktuellem `main`, z. B. `feat/aufgaben-notiz-app`.
- **VALIDATE**: `grep -n "operationId: setTaskNote" api/openapi.yaml` liefert einen Treffer. Ohne Android-SDK in
  `local.properties` allen Gradle-Aufrufen `ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

### Task 1: Notizregeln und Modell
- **ACTION**: `Notes.kt` anlegen, `TaskCard`, `TaskLimits` und `strings.xml` erweitern.
- **IMPLEMENT**:
```kotlin
// TaskLimits.kt, nach REASON_MAX
const val NOTE_MAX = 200

// Models.kt, letztes Feld von TaskCard (nach selfAssigned)
val note: String? = null,

// Notes.kt
package de.familyplanner.android.feature.tasks.domain.board

import de.familyplanner.android.core.data.AppError

/** Getrimmt; leer oder nur Leerzeichen = keine Notiz (REQ-TASK-029), wie auf dem Server. */
fun normalizedNote(note: String?): String? = note?.trim()?.takeIf { it.isNotEmpty() }

/** `null` = gültig; gezählt werden UTF-16-Einheiten wie auf dem Server. Erwartet eine normalisierte Notiz. */
fun validateNote(note: String?): AppError.Validation? =
    if (note != null && note.length > TaskLimits.NOTE_MAX) {
        AppError.Validation("Notiz darf höchstens ${TaskLimits.NOTE_MAX} Zeichen lang sein")
    } else {
        null
    }

/** Begrenzt die Eingabe, ohne ein Emoji in der Mitte seines Zeichenpaars abzuschneiden. */
fun limitNoteInput(value: String): String {
    val limited = value.take(TaskLimits.NOTE_MAX)
    return if (limited.length < value.length && limited.last().isHighSurrogate()) limited.dropLast(1) else limited
}

/** Nur ausgefüllte Notizen zu ausgewählten Aufgaben; der Server lehnt sonst die ganze Zuweisung ab (400). */
internal fun notesFor(
    catalogTaskIds: List<String>,
    notes: Map<String, String>,
): Map<String, String> =
    catalogTaskIds.mapNotNull { id -> normalizedNote(notes[id])?.let { id to it } }.toMap()
```
- **MIRROR**: ERROR_HANDLING
  Alle neuen Texte gleich hier in `strings.xml` (spätere Tasks verweisen darauf):
```xml
<string name="tasks_card_note">Notiz: %1$s</string>
<string name="tasks_action_set_note">Notiz ändern</string>
<string name="tasks_note_field">Notiz zu „%1$s“ (optional)</string>
<string name="tasks_note_title">Notiz zu „%1$s“</string>
<string name="tasks_note_label">Notiz</string>
<string name="tasks_note_remove">Notiz entfernen</string>
<string name="tasks_notice_note_title">Neue Notiz: %1$s</string>
```
- **GOTCHA**: `note` **muss** das letzte Feld sein: `Mappers`, `StoredBoard`, `Fakes.card()` und `AppTaskFakes.taskCard()`
  rufen den Konstruktor positionell auf. Ein halbes Zeichenpaar würde beim Senden zu „?“.
- **VALIDATE**: `NotesTest` grün.

### Task 2: Aktion „Notiz ändern“
- **ACTION**: `CardAction` um `SET_NOTE` erweitern, `parentCardActions` und alle erschöpfenden `when` anpassen.
- **IMPLEMENT**:
```kotlin
// BoardRules.kt:5
enum class CardAction { REPORT, WITHDRAW, ACCEPT, REJECT, ACCEPT_DIRECTLY, SET_DUE_DATE, SET_NOTE, REMOVE, PUT_BACK }

/** Frist und Notiz gibt es nicht für selbst genommene Karten (REQ-TASK-028/029). */
private fun parentCardActions(card: TaskCard): List<CardAction> =
    if (card.selfAssigned) listOf(CardAction.REMOVE) else listOf(CardAction.SET_DUE_DATE, CardAction.SET_NOTE, CardAction.REMOVE)

// UseCases.kt, MoveCardUseCase nach Zeile 64
CardAction.SET_NOTE -> throw IllegalArgumentException("SET_NOTE läuft über SetNoteUseCase")

// Labels.kt
CardAction.SET_NOTE -> R.string.tasks_action_set_note
```
- **GOTCHA**: `isSecondary` (`Labels.kt:21`) schließt nur die Hauptaktionen aus, `SET_NOTE` landet also von selbst im Menü. Zwei
  bestehende Tests vergleichen exakte Listen (`BoardRulesTest`, „parent sees accept, reject and remove …“ und „parent can
  accept a todo card directly …“): `SET_NOTE` zwischen `SET_DUE_DATE` und `REMOVE` ergänzen.
- **VALIDATE**: `BoardRulesTest` grün; Kinder, `DONE`, selbst genommen und offline ohne `SET_NOTE`.

### Task 3: Port und Use Cases
- **ACTION**: `TaskRepository.setNote` und Notizen in `assign`; `SetNoteUseCase`; `AssignTasksUseCase` erweitern.
- **IMPLEMENT**:
```kotlin
// Ports.kt
// Spiegelt die elf Endpunkte für Karten und Board; Aufteilen würde nur Adapter und Fakes verdoppeln.
@Suppress("TooManyFunctions")
interface TaskRepository {
    /** [notes]: Notiz je Katalogaufgabe, nur für IDs aus [catalogTaskIds] (REQ-TASK-029). */
    suspend fun assign(
        memberId: String,
        catalogTaskIds: List<String>,
        dueAt: Instant?,
        notes: Map<String, String>,
    ): ApiResult<List<TaskCard>>

    /** `null` entfernt die Notiz (REQ-TASK-029). */
    suspend fun setNote(
        cardId: String,
        note: String?,
    ): ApiResult<TaskCard>
    // übrige Funktionen unverändert
}

// UseCases.kt
/** Setzt, ändert oder entfernt (leer oder `null`) die Notiz einer Karte (REQ-TASK-029). */
class SetNoteUseCase(
    private val repository: TaskRepository,
    private val cache: BoardCache,
    private val sessions: SessionStore,
) {
    suspend operator fun invoke(
        cardId: String,
        note: String?,
    ): ApiResult<TaskCard> {
        val normalized = normalizedNote(note)
        validateNote(normalized)?.let { return ApiResult.Failure(it) }
        return repository.setNote(cardId, normalized).also { result ->
            if (result is ApiResult.Success) updateCache(sessions, cache) { it.replacing(result.data) }
        }
    }
}

// AssignTasksUseCase: neuer letzter Parameter
suspend operator fun invoke(
    memberId: String?,
    catalogTaskIds: List<String>,
    dueAt: Instant? = null,
    notes: Map<String, String> = emptyMap(),
): ApiResult<List<TaskCard>> {
    val sent = notesFor(catalogTaskIds, notes)
    return when {
        memberId == null -> validationFailure("Bitte ein Kind wählen")
        catalogTaskIds.isEmpty() -> validationFailure("Bitte mindestens eine Aufgabe wählen")
        catalogTaskIds.size > TaskLimits.ASSIGN_MAX -> validationFailure("Höchstens ${TaskLimits.ASSIGN_MAX} Aufgaben auf einmal")
        else ->
            (validateDueAt(dueAt, clock.instant()) ?: sent.values.firstNotNullOfOrNull(::validateNote))?.let { ApiResult.Failure(it) }
                ?: repository.assign(memberId, catalogTaskIds, dueAt, sent)
    }
}
```
- **MIRROR**: USE_CASE + CACHE, DETEKT_SUPPRESS
- **GOTCHA**: Die Schnittstelle hat heute 10 Funktionen; detekt meldet ab 11 (`thresholdInInterfaces`, Standardwert) →
  `@Suppress` nötig. `RemoteTaskRepository` kommt auf 12, die Klassengrenze ist 15.
- **VALIDATE**: erst nach Task 5 ausführbar.

### Task 4: Datenschicht und Cache
- **ACTION**: `TaskNoteApi.kt` anlegen; Repository, Mapper, `StoredCard` erweitern; Koin verdrahten.
- **IMPLEMENT**:
```kotlin
// TaskNoteApi.kt
/**
 * Eigener Endpunkt, weil `explicitNulls = false` ein `note: null` der generierten Klasse wegließe –
 * der Server verlangt den Schlüssel (`{}` ergibt 400).
 */
interface TaskNoteApi {
    @PUT("api/v1/tasks/cards/{cardId}/note")
    suspend fun setTaskNote(
        @Path("cardId") cardId: String,
        @Body body: JsonObject,
    ): Response<TaskCardResponse>
}

internal fun noteBody(note: String?): JsonObject = buildJsonObject { put("note", note) }

// RemoteTaskRepository.kt – Konstruktor: tasks, dueDates, noteApi: TaskNoteApi, json
override suspend fun assign(
    memberId: String,
    catalogTaskIds: List<String>,
    dueAt: Instant?,
    notes: Map<String, String>,
): ApiResult<List<TaskCard>> {
    val request =
        AssignTasksRequest(
            memberId = memberId,
            catalogTaskIds = catalogTaskIds,
            dueAt = dueAt?.toString(),
            // Ohne Notizen fehlt der Schlüssel, die Anfrage sieht dann aus wie bisher.
            notes = notes.map { (id, note) -> TaskNote(catalogTaskId = id, note = note) }.takeIf { it.isNotEmpty() },
        )
    return apiCall(json, { tasks.assignTasks(request) }) { response -> response.data?.cards() }
}

/** Der Server verlangt den Schlüssel `note`; `null` heißt „Notiz entfernen“. */
override suspend fun setNote(
    cardId: String,
    note: String?,
): ApiResult<TaskCard> = apiCall(json, { noteApi.setTaskNote(cardId, noteBody(note)) }) { it.data?.toDomain() }

// Mappers.kt:43 – letztes Argument nach `selfAssigned == true`
note,

// StoredBoard.kt – letztes Feld von StoredCard, letztes Argument in beiden Abbildungen
val note: String? = null,

// TasksModule.kt:54-55
single { get<Retrofit>().create(TaskNoteApi::class.java) }
single<TaskRepository> { RemoteTaskRepository(get(), get(), get(), get()) }
// nach Zeile 73
factory { SetNoteUseCase(get(), get(), get()) }
```
- **IMPORTS**: `TaskNoteApi.kt` wie `TaskDueDateApi.kt:3-10` (ohne `Instant`); Repository `de.familyplanner.api.model.TaskNote`.
- **MIRROR**: EXPLICIT_NULL_BODY, REPOSITORY_PATTERN
- **GOTCHA**: `CACHE_VERSION` bleibt **1**: Eine Erhöhung würde Offline-Board und Hinweis-Basislinie verwerfen. Das
  API-Feld heißt `noteApi`, weil `assign` schon einen Parameter `notes` hat. `RemoteTaskRepositoryTest.setUp()` braucht das
  neue Argument `retrofit.create(TaskNoteApi::class.java)`.
- **VALIDATE**: erst nach Task 5 ausführbar.

### Task 5: Fakes anpassen
- **ACTION**: `TEST/fakes/Fakes.kt` und `AppTaskFakes.kt` an den Port anpassen.
- **IMPLEMENT**:
```kotlin
// Fakes.kt: card(...) bekommt `note: String? = null` als letzten Parameter und reicht ihn als letztes Argument durch.
// FakeTaskRepository:
var noteResult: ((String, String?) -> ApiResult<TaskCard>)? = null
val assignedNotes = mutableListOf<Map<String, String>>()
val noteChanges = mutableListOf<Pair<String, String?>>()

// in assign(…, notes: Map<String, String>): assignedNotes += notes
override suspend fun setNote(
    cardId: String,
    note: String?,
): ApiResult<TaskCard> {
    noteChanges += cardId to note
    return noteResult?.invoke(cardId, note) ?: ApiResult.Success(card(cardId, note = note))
}

// AppTaskFakes.StaticTaskRepository: `notes`-Parameter in assign; setNote(...) = unsupported
```
- **GOTCHA**: `AppTaskFakes.kt` liegt im Modul `app` und fällt nur beim Gesamttest auf.
- **VALIDATE**: `cd android && ./gradlew :feature:tasks:compileDebugUnitTestKotlin :app:compileDebugUnitTestKotlin`,
  dann `UseCasesTest`, `RemoteTaskRepositoryTest`, `DataStoreBoardCacheTest`, `TasksModuleTest` grün.

### Task 6: Hinweise (REQ-TASK-032)
- **ACTION**: `TaskNotice` und `childNotice` erweitern.
- **IMPLEMENT**:
```kotlin
// TaskNotice.kt
data class Assigned(override val cardId: String, val title: String, val note: String? = null) : TaskNotice
/** [note]: nur gesetzt, wenn sie sich zugleich geändert hat. */
data class Rejected(override val cardId: String, val title: String, val reason: String?, val note: String? = null) : TaskNotice
/** Notiz an einer Karte in TODO ergänzt oder geändert (REQ-TASK-032). */
data class NoteChanged(override val cardId: String, val title: String, val note: String) : TaskNotice

// NoticeRules.kt
private fun childNotice(
    before: TaskCard?,
    now: TaskCard,
): TaskNotice? {
    if (before == null) {
        return TaskNotice.Assigned(now.id, now.title, now.note).takeIf { now.status == TaskStatus.TODO && !now.selfAssigned }
    }
    val changedNote = now.note?.takeIf { it != before.note }
    return when {
        before.status != TaskStatus.DONE && now.status == TaskStatus.DONE -> TaskNotice.Accepted(now.id, now.title, now.points)
        before.status == TaskStatus.REVIEW && now.status == TaskStatus.TODO ->
            TaskNotice.Rejected(now.id, now.title, now.rejectionReason, changedNote)
        now.status == TaskStatus.TODO && changedNote != null -> TaskNotice.NoteChanged(now.id, now.title, changedNote)
        else -> null
    }
}
```
- **GOTCHA**: Alle Hinweise einer Karte teilen sich **eine** Benachrichtigungs-ID (`AndroidTaskNotifier.kt:47`). Zwei Hinweise in
  einem Abgleich würden sich überschreiben, darum trägt `Rejected` die geänderte Notiz mit. Nach dem App-Update fehlt `note` im
  alten Cache: Gibt es auf dem Server schon Notizen, kommt je TODO-Karte einmal „Neue Notiz“ – gewollt, das Kind kennt sie noch nicht.
- **VALIDATE**: erst nach Task 7 ausführbar (`AndroidTaskNotifier` braucht den Zweig für `NoteChanged`).

### Task 7: Erinnerung und Benachrichtigungstexte
- **ACTION**: `TaskReminder.note`, Texte in `AndroidTaskNotifier` (Strings aus Task 1).
- **IMPLEMENT**:
```kotlin
// TaskReminder: letztes Feld
val note: String? = null,
// ShowTaskReminderUseCase:48
if (due) notifier.remind(TaskReminder(card.id, card.title, dueAt, now, card.note))
// DueDates.kt:42 – ebenfalls card.note als letztes Argument; auf mehrere Zeilen umbrechen (max. 140 Zeichen)

// AndroidTaskNotifier.announce
is TaskNotice.Assigned ->
    context.getString(R.string.tasks_notice_assigned_title, notice.title) to
        (notice.note?.let(::noteLine) ?: context.getString(R.string.tasks_notice_assigned_text))
is TaskNotice.Rejected ->
    context.getString(R.string.tasks_notice_rejected_title, notice.title) to
        withNote(notice.reason ?: context.getString(R.string.tasks_notice_rejected_text), notice.note)
is TaskNotice.NoteChanged -> context.getString(R.string.tasks_notice_note_title, notice.title) to notice.note
// remind
withNote(context.getString(R.string.tasks_reminder_text, formatWeekdayDateTime(reminder.dueAt)), reminder.note),

private fun noteLine(note: String): String = context.getString(R.string.tasks_card_note, note)

private fun withNote(
    text: String,
    note: String?,
): String = if (note == null) text else "$text\n${noteLine(note)}"
```
- **GOTCHA**: Die Notiz **nicht** in die Alarm-Extras (`AlarmTaskReminderScheduler`) legen. Der Use Case liest sie beim Auslösen
  aus dem Cache, nur so gilt die „zuletzt abgeglichene Fassung“. `BigTextStyle` ist schon gesetzt, lange Notizen klappen auf.
- **VALIDATE**: `NoticeRulesTest`, `SyncTaskNoticesUseCaseTest`, `AndroidTaskNotifierTest`, `TaskReminderUseCasesTest` grün; Texte ohne Notiz unverändert.

### Task 8: Notizfeld und Dialog
- **ACTION**: `NoteField.kt` und `NoteDialog.kt` in `MAIN/ui/note/`.
- **IMPLEMENT**:
```kotlin
// NoteField.kt
private const val NOTE_MAX_LINES = 4

/** Notizfeld mit Zeichenzähler; zählt wie der Server (UTF-16) und nimmt nie mehr als erlaubt an (REQ-TASK-029). */
@Composable
fun NoteField(
    note: String,
    onNoteChange: (String) -> Unit,
    label: String,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = note,
        onValueChange = { onNoteChange(limitNoteInput(it)) },
        label = { Text(label) },
        enabled = enabled,
        maxLines = NOTE_MAX_LINES,
        supportingText = { Text("${note.length}/${TaskLimits.NOTE_MAX}") },
        modifier = Modifier.fillMaxWidth(),
    )
}

// NoteDialog.kt
/** Notiz an der Karte ergänzen, ändern oder entfernen; [onConfirm] mit `null` entfernt sie (REQ-TASK-029). */
@Composable
fun NoteDialog(
    title: String,
    initial: String?,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var note by rememberSaveable { mutableStateOf(initial.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tasks_note_title, title)) },
        text = { NoteField(note, { note = it }, stringResource(R.string.tasks_note_label)) },
        confirmButton = {
            TextButton(onClick = { onConfirm(normalizedNote(note)) }, enabled = normalizedNote(note) != initial) {
                Text(stringResource(R.string.tasks_save))
            }
        },
        dismissButton = {
            if (initial != null) TextButton(onClick = { onConfirm(null) }) { Text(stringResource(R.string.tasks_note_remove)) }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tasks_cancel)) }
        },
    )
}
```
- **MIRROR**: TEXT_FIELD, DIALOG
- **GOTCHA**: Der Entwurf lebt bewusst im Dialog (wie der gewählte Tag in `DueDatePickerDialog`), nicht im `BoardUiState`: Das spart
  ein Ereignis (siehe Task 9) und übersteht Drehung und Neuladen.
- **VALIDATE**: über `BoardScreenTest` (Task 9).

### Task 9: Board – Aktion, Dialog, Anzeige
- **ACTION**: `BoardViewModel`, `BoardScreen.BoardDialogs`, `TaskCardItem`.
- **IMPLEMENT**:
```kotlin
// BoardUiState nach editingDue
val editingNote: TaskCard? = null,
// BoardEvent nach ConfirmDueDate
data class ConfirmNote(val note: String?) : BoardEvent
// Konstruktor: private val setNote: SetNoteUseCase nach setDueDate (vor clock)
// onEvent
is BoardEvent.ConfirmNote -> _state.value.editingNote?.let { perform(it, CardAction.SET_NOTE, note = event.note) }
// DismissDialog und perform: zusätzlich editingNote = null
// act
CardAction.SET_NOTE -> _state.update { it.copy(editingNote = card, actionError = null) }
// perform und change: zusätzlicher Parameter note: String? (in perform mit Standard null)
CardAction.SET_NOTE -> setNote(card.id, note).map { updated -> { lanes: List<TaskLane> -> lanes.replacing(updated) } }

// BoardScreen.BoardDialogs, nach editingDue
state.editingNote?.let { card ->
    NoteDialog(
        title = card.title,
        initial = card.note,
        onConfirm = { onEvent(BoardEvent.ConfirmNote(it)) },
        onDismiss = { onEvent(BoardEvent.DismissDialog) },
    )
}

// TaskCardItem, zwischen Titelzeile und CardMeta (Zeile 60)
card.note?.let { Text(stringResource(R.string.tasks_card_note, it)) }

// TasksModule.kt:74 – ein get() mehr
viewModel { BoardViewModel(get(), get(), get(), get(), get(), get()) }
```
- **GOTCHA**: `onEvent` liegt nach detekt-Zählung bei etwa 12 (Zweige + `let`), die Grenze ist 15. Ein Ereignis passt, ein zweites
  („Text geändert“) nicht mehr. Meldet detekt trotzdem `CyclomaticComplexMethod`, die Dialog-Bestätigungen in eine private
  Funktion `confirm(event)` auslagern, nicht unterdrücken. **Kein** `maxLines` auf der Karte: Der ganze Text muss ohne Tipp
  sichtbar sein. 409/404 laden das Board schon über `perform` neu.
- **VALIDATE**: `BoardViewModelTest`, `BoardScreenTest`, `TasksModuleTest` grün. In `BoardViewModelTest.viewModel()` das neue
  Argument `SetNoteUseCase(repository, cache, sessions)` ergänzen, ebenso in `android/app/src/test/…/app/AppNavHostTest.kt`
  (baut `BoardViewModel` selbst). Danach `./gradlew :app:testDebugUnitTest --tests '*AppNavHostTest'`.

### Task 10: Zuweisen
- **ACTION**: Notizen im `AssignUiState`, Feld unter angehakten Aufgaben.
- **IMPLEMENT**:
```kotlin
// AssignUiState
val notes: Map<String, String> = emptyMap(),
// AssignEvent
data class NoteChanged(val catalogTaskId: String, val note: String) : AssignEvent
// onEvent
is AssignEvent.NoteChanged ->
    _state.update { it.copy(notes = it.notes + (event.catalogTaskId to event.note), submitError = null) }
// submit
assign(current.memberId, current.selected.toList(), current.dueAt, current.notes)

// AssignScreen, items(...)
items(state.catalog, key = { it.id }) { task ->
    val checked = task.id in state.selected
    Column {
        CatalogRow(task, checked) { onEvent(AssignEvent.Toggle(task.id)) }
        if (checked) {
            NoteField(
                note = state.notes[task.id].orEmpty(),
                onNoteChange = { onEvent(AssignEvent.NoteChanged(task.id, it)) },
                label = stringResource(R.string.tasks_note_field, task.title),
                enabled = !state.isBusy,
            )
        }
    }
}
```
- **GOTCHA**: Häkchen entfernen behält den Text im Zustand (versehentliches Abwählen verliert nichts). `notesFor` (Task 1)
  sendet nur Notizen ausgewählter Aufgaben. Das Feld steht **außerhalb** der anklickbaren `Row`, sonst löst ein Tipp das Häkchen aus.
  `TaskScreensTest` „assign screen shows checks, counter and submits“ hat zwei gewählte Aufgaben: Die Felder schieben
  „Zuweisen (2)“ evtl. aus dem Sichtbereich → `compose.scrollTo("Zuweisen (2)")`, danach für die übrigen Klicks
  ebenfalls `scrollTo`.
- **VALIDATE**: `FlowViewModelsTest`, `TaskScreensTest` grün.

### Task 11: „Heute“ und Verlauf
- **ACTION**: `TodayTitle.note`, Anzeige in `ChildSummary` und `HistoryScreen`.
- **IMPLEMENT**:
```kotlin
// TodayTitle: letztes Feld `val note: String? = null`
// TodayTasksViewModel:76
titles = open.take(TaskLimits.TODAY_TITLES).map { TodayTitle(it.title, it.dueAt, it.isOverdue(now), it.note) },

// TodayTasksCard, oben in der Datei neben CardPadding
private const val TODAY_NOTE_LINES = 2

// TodayTasksCard, in der forEach-Schleife nach dem Titel
title.note?.let {
    Text(
        stringResource(R.string.tasks_card_note, it),
        style = MaterialTheme.typography.bodySmall,
        maxLines = TODAY_NOTE_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

// HistoryScreen
supportingContent = {
    Column {
        Text(stringResource(R.string.tasks_history_done, card.doneAt?.let(::formatDateTime).orEmpty()))
        card.note?.let { Text(stringResource(R.string.tasks_card_note, it)) }
    }
},
```
- **IMPORTS**: `androidx.compose.ui.text.style.TextOverflow`; Verlauf `androidx.compose.foundation.layout.Column`.
- **GOTCHA**: Titel und Notiz eines Eintrags zusammen in eine `Column` setzen, sonst trennt sie der 8-dp-Abstand der Karte.
- **VALIDATE**: `TodayTasksTest`, `TaskScreensTest` grün.

### Task 12: Version und Dokumentation
- **ACTION**: Version erhöhen, Doku nachziehen.
- **IMPLEMENT**:
  - `android/app/build.gradle.kts:35-36`: `versionCode` 16 → 17, `versionName` 0.15.0 → 0.16.0 (vorher prüfen, ob `main` schon weiter ist).
  - `docs/03-design/tasks.md`: Einleitung („App-Seite folgt …“) anpassen; neuer Abschnitt „App-Seite (Phase 7): Notiz“ mit Aktion
    `SET_NOTE`, `TaskNoteApi` (explizites `null`), Cache-Feld ohne Versionssprung, UTF-16-Zähler, Hinweisregeln samt `Rejected` mit
    geänderter Notiz, Erinnerung aus dem Cache, Testfälle; Hinweistabelle um „TODO → TODO, Notiz neu/geändert → ‚Neue Notiz: …‘“ ergänzen.
  - `docs/04-verification/traceability.md:65,81`: App-Tests eintragen, Status 029 „umgesetzt“, 032 „umgesetzt (App)“; Geräte-Abnahme offen.
  - `android/README.md`: „Abnahme-Checkliste TASK Phase 7“ nach der von Phase 5, Inhalt siehe „Manual Validation“.
- **VALIDATE**: `git diff --stat` zeigt nichts unter `backend/` oder `api/`.

### Task 13: Gesamtprüfung und Review
- **ACTION**: Volle Prüfung (unten), dann `ecc:kotlin-reviewer` auf den Diff; CRITICAL/HIGH beheben.
- **VALIDATE**: alle Befehle grün. Vor Commit, Push und PR nachfragen.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `NotesTest` normalisieren | `null`, `""`, `"  \n"`, `" a "` | `null`, `null`, `null`, `"a"` | ja |
| `NotesTest` Länge | 200 / 201 Zeichen; 100 / 101 Emoji à 2 Einheiten | gültig / Fehler; gültig / Fehler | ja |
| `NotesTest` Eingabe begrenzen | 199 × „a“ + „🛁“; 201 × „a“; 200 × „a“ | 199 Zeichen; 200; unverändert | ja |
| `NotesTest` `notesFor` | Notizen für k-1 (Text), k-2 (leer), k-9 (nicht gewählt) | nur k-1 | ja |
| `BoardRulesTest` | Eltern TODO/REVIEW; DONE; selbst genommen; Kind; offline | `SET_NOTE` nur in den ersten beiden | ja |
| `UseCasesTest` SetNote | Text, dann `"  "` | Repository erhält Text, dann `null`; Cache-Karte folgt | ja |
| `UseCasesTest` SetNote zu lang / Fehler | 201 Zeichen; 409 | kein Aufruf; Cache unverändert | ja |
| `UseCasesTest` Assign | zwei Aufgaben, Notiz nur bei einer | `assignedNotes == [{k-1: …}]`; 201 Zeichen → kein Aufruf | |
| `NoticeRulesTest` neu mit Notiz | Karte neu, TODO, Notiz | `Assigned(…, note)` | |
| `NoticeRulesTest` ergänzt/geändert | TODO→TODO, `null`→„a“, „a“→„b“ | `NoteChanged` | |
| `NoticeRulesTest` kein Hinweis | entfernt; unverändert; REVIEW→REVIEW geändert; TODO→REVIEW geändert; Geschwisterkarte; Eltern | leer (Eltern nur `Reported`) | ja |
| `NoticeRulesTest` zurückgewiesen + Notiz geändert | REVIEW→TODO | genau ein `Rejected` mit Notiz; ohne Änderung `note == null` | ja |
| `SyncTaskNoticesUseCaseTest` | Notiz geändert, zweimal abgleichen | ein Hinweis; Cache enthält neue Notiz | ja |
| `TaskReminderUseCasesTest` | Notiz im Cache nach dem Einplanen geändert | Erinnerung mit neuer Fassung; ohne Notiz `null` | ja |
| `BoardViewModelTest` | Act(SET_NOTE) → `editingNote`; ConfirmNote(Text / `null`); Dismiss; 409 | Aufruf, Karte aktualisiert, Dialog zu; bei 409 Neuladen | ja |
| `FlowViewModelsTest` | Notiz eingeben, abwählen, absenden; neues ViewModel | nichts gesendet; `notes` leer („nächste Zuweisung ohne Notiz“) | ja |

### Integration Tests

| Test | Erwartung |
|---|---|
| `RemoteTaskRepositoryTest` setNote(Text / `null`) | `PUT /api/v1/tasks/cards/t-1/note`, Body `{"note":"…"}` bzw. exakt `{"note":null}` |
| `RemoteTaskRepositoryTest` assign | mit Notiz `"notes":[{"catalogTaskId":"k-1","note":"…"}]`; mit leerer Map kein `notes` im Body |
| `RemoteTaskRepositoryTest` lesen | `note` aus Board und Verlauf; fehlend → `null` |
| `DataStoreBoardCacheTest` | Notiz übersteht Schreiben/Lesen; Datei der Version 1 ohne `note` bleibt lesbar |
| `AndroidTaskNotifierTest` | Texte aller vier Fälle mit Notiz; bestehende Tests ohne Notiz bleiben unverändert grün |
| `BoardScreenTest` | Notiz sichtbar für Kind, in der Geschwister-Spur und offline; Notiz und Begründung als zwei Texte; Menü „Notiz ändern“; Dialog vorbelegt, „Notiz entfernen“ → `ConfirmNote(null)`, ohne Notiz kein „Notiz entfernen“ |
| `TaskScreensTest` | Feld nur unter angehakter Aufgabe, Zähler „0/200“, Eingabe → `NoteChanged`; Verlauf zeigt Notiz |
| `TodayTasksTest` | Notiz unter dem Titel; ohne Notiz kein „Notiz:“ |

### Edge Cases Checklist
- [ ] Leere Eingabe / nur Leerzeichen
- [ ] Genau 200 Zeichen, Emoji an der Grenze, Zeilenumbrüche
- [ ] Notiz getippt und Aufgabe abgewählt
- [ ] Karte inzwischen abgenommen (409) oder entfernt (404) → Meldung und Neuladen
- [ ] Offline: Notiz lesbar, Aktion ausgeblendet
- [ ] Zurückweisung und Notizänderung im selben Abgleich
- [ ] Alter Cache nach App-Update

---

## Validation Commands

Ohne `sdk.dir` in `local.properties` jeweils `ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

### Static Analysis
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug
```
EXPECT: keine Befunde

### Unit Tests
```bash
cd android && ./gradlew :feature:tasks:testDebugUnitTest
```
EXPECT: alle grün

### Full Test Suite (wie die CI, `.github/workflows/android.yml:43`)
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: keine Regressionen, Coverage ≥ 80 %. Läuft länger als 2 Minuten → im Hintergrund starten.

### Database / Browser Validation
Entfällt (keine Migration, keine Weboberfläche).

### Manual Validation (Eltern- und Kind-Testhandy gegen die Testinstanz, ADR-0015; Backend mit Phase 6 deployt)
- [ ] Eltern: „Bad putzen“ und „Müll rausbringen“ anhaken, nur bei „Bad putzen“ Notiz eingeben, zuweisen → nur diese Karte hat eine Notiz
- [ ] Tastatur verdeckt das Notizfeld nicht, auch nicht bei der letzten Aufgabe der Liste
- [ ] Kind (App geschlossen, nächster Abgleich ≤ 30 min): Hinweis „Neue Aufgabe: Bad putzen“ mit Notiz; „Heute“ und Karte zeigen sie
- [ ] „Bad putzen“ erneut zuweisen → Notizfeld leer, neue Karte ohne Notiz
- [ ] Eltern ändern die Notiz → Kind bekommt „Neue Notiz: …“; Notiz entfernen → kein Hinweis, Karte ohne Notiz
- [ ] Karte melden, mit Begründung zurückweisen → Kind sieht Notiz und Begründung getrennt
- [ ] Abgenommene Karte: Menü ohne „Notiz ändern“; Notiz in „Erledigt“ und im Verlauf lesbar
- [ ] Selbst genommene Karte: Eltern sehen kein „Notiz ändern“; Kind hat die Aktion nirgends
- [ ] WLAN aus: Notiz auf dem Board lesbar, auch in der Spur des Geschwisters
- [ ] Aufgabe mit Frist in ~2,5 h und Notiz → „Frist bald: …“ enthält die Notiz

Verdeckt die Tastatur ein Feld: `Modifier.imePadding()` an der `LazyColumn` in `AssignScreen`. Bisher nutzt die App das nirgends,
deshalb erst nach dem Befund am Gerät.

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt, alle Validierungsbefehle grün
- [ ] Jedes App-Abnahmekriterium von REQ-TASK-029 und REQ-TASK-032 hat einen Test mit REQ-ID im Namen
- [ ] Hinweise, Erinnerung und Anfragen ohne Notiz sind unverändert
- [ ] Keine Änderung unter `backend/` und `api/`
- [ ] Geräte-Abnahme durch den Anwender

## Completion Checklist
- [ ] Muster der Frist übernommen (Use Case, eigener Endpunkt, Dialog)
- [ ] Texte nur in `strings.xml` (Validierungsmeldungen wie bisher im Domänencode)
- [ ] Keine Magic Numbers (`TaskLimits.NOTE_MAX`)
- [ ] Unveränderliche Zustände (`copy`), Dateien < 400 Zeilen, Funktionen < 50 Zeilen
- [ ] Notiztexte werden nicht geloggt
- [ ] Kein Scope über „NOT Building“ hinaus

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Kind öffnet die App vor dem Abgleich: Der Cache kennt die Notiz schon, es kommt kein Hinweis | M | L | Dokumentierte bestehende Regel (`tasks.md`, Hinweise); Notiz steht auf Board und Karte |
| Notiz an der vierten offenen Karte fehlt auf „Heute“ | M | L | Bewusst (3 Titel); Hinweis und Board zeigen sie |
| Notiz einer abgewählten Aufgabe lässt die ganze Zuweisung scheitern | L | H | `notesFor` + Tests in Domäne und ViewModel |
| detekt-Grenzen (Schnittstelle, `onEvent`) | M | L | Task 3 und 9 beschreiben den Umgang |
| Bestehende UI-Tests finden Knöpfe nicht mehr | M | L | `scrollTo` (Task 10) |
| Netzfehler beim Speichern: Der Dialog ist zu, der Text weg | L | L | Wie beim Zurückweisen; Fehler steht auf dem Board |

## Notes
- Umsetzung in einer **neuen Session** mit Sonnet: `/ecc:prp-implement .claude/PRPs/plans/aufgaben-notiz-app.plan.md`.
- Entscheidungen: ein Menüpunkt „Notiz ändern“ für Ergänzen und Ändern (wie „Frist ändern“); eigener Endpunkt statt Umbau von
  `TaskDueDateApi`; die Notiz ersetzt im Hinweis „Neue Aufgabe“ den Standardtext, damit sie auch eingeklappt sichtbar ist.
- Kein neues ADR nötig (PRD, „Architecture Notes“).

---

*Erstellt: 2026-12-22 aus `docs/01-requirements/tasks.prd.md`, Phase 7. Confidence: 9/10.*
