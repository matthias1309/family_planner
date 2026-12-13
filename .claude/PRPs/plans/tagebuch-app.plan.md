# Plan: Tagebuch in der App (LEIS Phase 3b, ohne Fotos)

## Summary
Die App bekommt im Hauptbereich „Freizeit“ einen dritten Reiter *Tagebuch*: Eltern sehen oben die offenen Termine und
markieren sie über einen Dialog (Teilnehmende mit den Eingeplanten vorbelegt) als erledigt; alle sehen die Einträge
neueste zuerst, öffnen einen Eintrag, bewerten ihn mit Namen und kommen über „Nochmal machen“ zur Idee. Eltern löschen
Einträge. Nebenbei: erledigte Termine bieten an der Idee kein Verschieben/Absagen mehr an, und der Termin-Abgleich meldet
einen erledigten Termin nicht mehr als „abgesagt“, wenn die Idee danach gelöscht wird.

## User Story
Als Familienmitglied möchte ich gemeinsame Aktivitäten im Tagebuch sehen und bewerten (und als Elternteil stattgefundene
Termine abhaken), damit wir festhalten, was wir erlebt haben und was gut ankam.

## Problem → Solution
Backend 3a (API 0.15.0) kann erledigen, bewerten, Tagebuch liefern und löschen; die App nutzt nichts davon, zeigt an
erledigten Terminen weiter „Verschieben/Absagen“ und meldet nach dem Löschen der Idee fälschlich „abgesagt“ →
App deckt REQ-LEIS-020, -021, -023 ab; Fehlmeldung und falsche Knöpfe sind behoben.

## Metadata
- **Complexity**: Large
- **Source PRD**: `docs/01-requirements/leisure.prd.md`
- **PRD Phase**: 3 Tagebuch — Teil 3b (App, ohne Fotos)
- **Estimated Files**: ~22 neu/geändert in `main`, ~10 Testdateien, 4 Doku-Dateien
- **Module**: `android/feature/leisure`, kleiner Umbau in `android/core/ui`; **keine** API-/Backend-Änderung

---

## Entscheidungen aus der Planung (mit dem Nutzer bestätigt, 2026-12-13)

1. **Dritter Reiter *Ideen | Kalender | Tagebuch*** im Bereich „Freizeit“. ADR-0021 Nr. 2 legt nur *Ideen | Kalender*
   fest → **neues ADR-0024** (ergänzt ADR-0021, Task 1). Alternativen: Tagebuch als Unterseite der Ideenliste
   (schlecht auffindbar für Kinder) oder auf „Heute“ (widerspricht ADR-0021 Nr. 2).
2. **Offene Termine oben im Reiter *Tagebuch*** (nur Eltern, Abschnitt „Zum Abhaken“), nicht an der Idee. Kein
   „Erledigt“-Knopf auf der Ideen-Detailseite (YAGNI; die offene Liste reicht und zeigt auch Wochen alte Termine).
3. **Nach dem Erledigen** bleibt man in der Liste; beide Listen werden neu geladen. Kein automatisches Öffnen des neuen
   Eintrags.
4. **Fehlmeldung „abgesagt“**: zweistufig — (a) der Abgleich-Stand merkt sich `isCompleted` je Termin, ein
   verschwundener erledigter Termin wird nicht gemeldet; (b) Rückfall, wenn das Gerät `diaryEntryId` nie gesehen hat:
   nur wenn ein Kandidat für „abgesagt“ existiert, lädt der Abgleich `GET /diary` und nimmt Termine aus, zu denen es
   einen Eintrag mit `activityId == null`, gleichem Titel, Symbol und Termin gibt. Scheitert dieser Abruf, gilt der
   Abgleich als `UNREACHABLE` und schreibt keinen neuen Stand (nächster Lauf versucht es erneut).
5. **Erledigte Termine an der Idee**: weiter angezeigt mit „✓ Erledigt“, ohne Verschieben/Absagen; in der Ideenliste
   zählen sie nicht als „nächster Termin“.
6. Tagebuch nur online (wie Ideen), kein Offline-Cache, keine Benachrichtigungen, keine Zahl an der Leiste.

---

## UX Design

### Before
```
Freizeit  [ Ideen | Kalender ]
Idee „🧗 Kletterhalle“ › Termine:
  Sa 12.12. ganztägig · Dabei: Anna, Ben   [Verschieben] [Absagen]   ← auch wenn schon erledigt
(kein Tagebuch, kein Erledigen)
```

### After
```
Freizeit  [ Ideen | Kalender | Tagebuch ]

Reiter Tagebuch (Eltern)                   Reiter Tagebuch (Kind)
┌──────────────────────────────────┐       ┌──────────────────────────┐
│ Zum Abhaken                      │       │ 🧗 Kletterhalle          │
│ 🧗 Kletterhalle · Sa 12.12.      │       │ Sa 12.12. · 😍 2  🙂 1   │
│                     [Erledigt]   │       │ 🏊 Schwimmbad            │
│ ──────────────────────────────── │       │ So 29.11. · noch keine   │
│ 🏊 Schwimmbad                    │       │   Bewertung              │
│ So 29.11. · 😍 2  🙂 1           │       └──────────────────────────┘
└──────────────────────────────────┘

Dialog „🧗 Kletterhalle erledigt?“          Eintrag
┌──────────────────────────────────┐       ┌──────────────────────────────────┐
│ Wer war dabei?                   │       │ ‹ Zurück                         │
│ (Anna✓) (Ben✓) (Lea) [Alle]      │       │ 🧗 Kletterhalle                  │
│            [Abbrechen] [Erledigt]│       │ Sa 12.12. ganztägig              │
└──────────────────────────────────┘       │ Dabei: Anna, Ben                 │
                                           │ Bewertungen                      │
Idee › Termine                             │ 😍 Anna: Nächstes Mal länger!    │
  Sa 12.12. · Dabei: Anna, Ben ✓ Erledigt  │ 🙂 Ben                           │
  (keine Knöpfe)                           │ Deine Bewertung                  │
                                           │ (😍)(🙂)(😐)(👎)  [Satz …] [Speichern]
                                           │ [Nochmal machen]  (nur mit ideaId)
                                           │ [Eintrag löschen] (nur Eltern)   │
                                           └──────────────────────────────────┘
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Umschalter Freizeit | Ideen \| Kalender | Ideen \| Kalender \| Tagebuch | ADR-0024; gewählter Reiter überlebt Unterseiten (`LeisureSections`) |
| Offene Termine | – | Eltern: Abschnitt „Zum Abhaken“ mit „Erledigt“ | `GET /activities/due`; Kinder rufen es nicht auf (403) |
| Erledigt-Dialog | – | Chips der Mitglieder, vorbelegt mit `participantIds` des Termins, „Alle“ | 1–20 Personen; 409 → Meldung + Neuladen |
| Tagebuchliste | – | neueste zuerst (Server-Reihenfolge), Datum, Bewertungsübersicht | leer: „Noch nichts erlebt …“ |
| Eintrag | – | Teilnehmende, Bewertungen mit Namen, eigene Bewertung, Nochmal machen, Löschen | 404 → „Eintrag gibt es nicht mehr“ |
| Nochmal machen | – | öffnet `IdeaDetailRoute(ideaId)` | nur bei `ideaId != null` |
| Idee › Termine | Verschieben/Absagen bei jedem Termin | bei erledigten nur „✓ Erledigt“ | Server lehnt sonst mit 409 ab |
| Hinweis „Abgesagt“ | auch für erledigte, deren Idee gelöscht wurde | nicht mehr | Entscheidung 4 |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/03-design/leisure.md` | „Tagebuch (Phase 3a)“, „App“, „Termine an der Idee“ | Regeln, offene Punkte für 3b |
| P0 | `api/openapi.yaml` | 1818–1930, 3690–3815 | Endpunkte und Schemas Tagebuch (`DiaryEntry`, `Mood`, `CompleteActivityRequest`, `RateDiaryEntryRequest`), `Activity.diaryEntryId` |
| P0 | `android/feature/leisure/src/main/kotlin/de/familyplanner/android/feature/leisure/domain/activity/notice/ActivityNoticeRules.kt` | all | Zu korrigierende Regel |
| P0 | `…/leisure/domain/activity/notice/SyncActivityNoticesUseCase.kt` | all | Mutex, `recordOwn`, Ausgang `IdeaSyncOutcome` |
| P0 | `…/leisure/ui/detail/IdeaDetailViewModel.kt` | all | ViewModel-Muster (`act`, `fail`, `isBusy`, Dialog-Zustand) |
| P0 | `…/leisure/ui/list/IdeaListScreen.kt` + `IdeaListViewModel.kt` | all | Liste mit `PullToRefreshBox`, `LifecycleEventEffect(ON_RESUME)` |
| P1 | `…/leisure/data/RemoteActivityRepository.kt`, `ActivityMappers.kt`, `RemoteIdeaRepository.kt`, `Parsing.kt` | all | Remote-Muster, `apiCall`, `apiCallNoContent`, `mapAllOrNull` |
| P1 | `…/leisure/data/StoredActivityNotices.kt` | all | Dateiformat Abgleich-Stand |
| P1 | `…/leisure/domain/activity/Models.kt`, `domain/UseCases.kt` | all | `nextActivities`, `plannedFor`, `LoadIdeaUseCase` |
| P1 | `…/leisure/ui/detail/ActivitySection.kt` | all | Termin-Knöpfe an der Idee |
| P1 | `…/leisure/ui/home/LeisureHome.kt`, `LeisureSections.kt`, `LeisureNavigation.kt`, `LeisureModule.kt` | all | Reiter, Routen, Koin |
| P1 | `android/core/ui/src/main/kotlin/de/familyplanner/android/core/ui/schedule/ScheduleFields.kt` | 88–117 | private `Participants` → wird öffentlich herausgelöst |
| P1 | `android/core/ui/.../components/Components.kt` | 15–60 | `SubmitButton`, `ErrorText`, `ConfirmDialog` |
| P2 | `android/feature/leisure/src/test/kotlin/.../fakes/ActivityFakes.kt`, `fakes/Fakes.kt` | all | Fakes, `today` (Sa 12.12.2026), `memberNames`, Sessions |
| P2 | `…/test/.../ui/ActivityScreensTest.kt`, `ui/ViewModelsTest.kt`, `data/RemoteActivityRepositoryTest.kt`, `domain/activity/ActivityNoticeRulesTest.kt` | Anfang | Teststruktur |
| P2 | `docs/02-architecture/adr/0021-leisure-main-area.md` | all | Vorlage/Bezug für ADR-0024 |

## External Documentation
No external research needed — feature uses established internal patterns (Compose Material 3, Koin, Retrofit-Client aus
OpenAPI, kotlinx.serialization, Robolectric).

---

## Patterns to Mirror

### NAMING_CONVENTION
```kotlin
// SOURCE: leisure/domain/activity/UseCases.kt:16-27 — Use Case mit operator invoke, Validierung vor dem Aufruf
class PlanActivityUseCase(
    private val repository: ActivityRepository,
    private val sync: SyncActivityNoticesUseCase,
) {
    suspend operator fun invoke(ideaId: String, draft: ScheduleDraft): ApiResult<Activity> {
        validateSchedule(draft)?.let { return ApiResult.Failure(it) }
        return sync.recording { repository.plan(ideaId, draft) }
    }
}
```
Pakete je Thema: `domain/activity`, `domain/activity/notice` → neu `domain/diary`, `ui/diary`. Tests heißen
`` `REQ-LEIS-0xx …`() ``. Strings `leisure_diary_*`.

### ERROR_HANDLING
```kotlin
// SOURCE: leisure/ui/detail/IdeaDetailViewModel.kt:187-224 — eine Aktion zugleich; 409/404 → neu laden
private fun <T> act(call: suspend () -> ApiResult<T>, onSuccess: (T) -> Unit, onFailure: (AppError) -> Unit) {
    if (_state.value.isBusy) return
    _state.update { it.copy(isBusy = true, error = null, ...) }
    viewModelScope.launch {
        val result = call()
        _state.update { it.copy(isBusy = false) }
        when (result) {
            is ApiResult.Success -> onSuccess(result.data)
            is ApiResult.Failure -> onFailure(result.error)
        }
    }
}
private fun fail(error: AppError) {
    if (error is AppError.Conflict || error is AppError.NotFound) refresh()
    _state.update { it.copy(error = error) }
}
```
UI zeigt Fehler mit `ErrorText(state.error)` (Text aus `AppError.message()`, Validierungs-/Konflikttexte vom Server).

### LOGGING_PATTERN
Kein Logging in `feature:leisure` (keine `Log.*`-Aufrufe). Fehler gehen als `AppError` in den UI-Zustand. Beibehalten.

### REPOSITORY_PATTERN
```kotlin
// SOURCE: leisure/data/RemoteActivityRepository.kt:13-34
class RemoteActivityRepository(private val api: LeisureApi, private val json: Json) : ActivityRepository {
    override suspend fun list(): ApiResult<List<Activity>> =
        apiCall(json, { api.listActivities() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }
    override suspend fun cancel(activityId: String) = activity { api.cancelActivity(activityId) }
    private suspend fun activity(call: suspend () -> Response<ActivityResponse>): ApiResult<Activity> =
        apiCall(json, call) { it.data?.toDomain() }
}
// SOURCE: leisure/data/RemoteIdeaRepository.kt — 204:
override suspend fun delete(ideaId: String): ApiResult<Unit> = apiCallNoContent(json) { api.deleteIdea(ideaId) }
```
```kotlin
// SOURCE: leisure/data/ActivityMappers.kt:11-16 — unlesbar = null (Serverfehler statt halber Liste)
internal fun ApiActivity.toDomain(): Activity? {
    val schedule = parseSchedule(startDate, startTime, endDate, endTime) ?: return null
    val parsedStatus = ActivityStatus.entries.firstOrNull { it.name == status.name } ?: return null
    return Activity(id, ideaId, ideaTitle, ideaEmoji, schedule, participantIds, parsedStatus)
}
```

### SERVICE_PATTERN (parallel laden, Teilfehler tolerieren)
```kotlin
// SOURCE: leisure/domain/UseCases.kt:12-50
private suspend fun MemberDirectory.namesOrEmpty(): Map<String, String> = (names() as? ApiResult.Success)?.data.orEmpty()
class LoadIdeaUseCase(...) {
    suspend operator fun invoke(ideaId: String): ApiResult<IdeaDetail> = coroutineScope {
        val idea = async { repository.get(ideaId) }
        val names = async { members.namesOrEmpty() }
        val planned = async { activities.list() }
        ...
        idea.await().map { IdeaDetail(it, loadedNames, own, error) }
    }
}
```

### BACKGROUND_SYNC (Abgleich-Stand)
```kotlin
// SOURCE: leisure/domain/activity/notice/SyncActivityNoticesUseCase.kt:32-46
suspend operator fun invoke(): IdeaSyncOutcome = mutex.withLock {
    val session = sessions.awaitSession() ?: return@withLock signOut()
    val current = when (val result = repository.list()) {
        is ApiResult.Success -> result.data
        is ApiResult.Failure -> return@withLock if (result.error == AppError.Unauthorized) signOut() else IdeaSyncOutcome.UNREACHABLE
    }
    val previous = store.read(session.memberId)
    activityNotices(session.memberId, previous, current, LocalDate.now(clock)).forEach(notifier::announce)
    ...
}
```

### TEST_STRUCTURE
```kotlin
// SOURCE: test/.../domain/activity/ActivityNoticeRulesTest.kt:13-40 — reine Regeltests mit Bausteinen aus fakes
class ActivityNoticeRulesTest {
    private val planned = activity("x")
    private fun kinds(previous: ActivitySnapshot?, vararg current: Activity) =
        activityNotices("c-1", previous, current.toList(), today).map { it.kind }
    @Test
    fun `REQ-LEIS-011 the first run reports nothing`() { assertEquals(emptyList(), kinds(null, planned)) }
}
// SOURCE: test/.../ui/ActivityScreensTest.kt:58-70 — Compose-Tests mit Robolectric
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class ActivityScreensTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val mainDispatcher = MainDispatcherRule()
}
// SOURCE: test/.../data/RemoteActivityRepositoryTest.kt:26-56 — MockWebServer + createRetrofit + LeisureApi
```

---

## Files to Change

Präfix `L` = `android/feature/leisure/src/main/kotlin/de/familyplanner/android/feature/leisure`,
`T` = `android/feature/leisure/src/test/kotlin/de/familyplanner/android/feature/leisure`.

| File | Action | Justification |
|---|---|---|
| `docs/02-architecture/adr/0024-leisure-diary-tab.md` | CREATE | Dritter Reiter (ergänzt ADR-0021 Nr. 2) |
| `android/core/ui/.../schedule/ParticipantChips.kt` | CREATE | Chips + „Alle“ aus `ScheduleFields` herausgelöst, für Erledigt-Dialog |
| `android/core/ui/.../schedule/ScheduleFields.kt` | UPDATE | nutzt `ParticipantChips` |
| `L/domain/activity/Models.kt` | UPDATE | `Activity.diaryEntryId`, `isCompleted`; `nextActivities` ohne erledigte |
| `L/domain/activity/Ports.kt` | UPDATE | `ActivityRepository.due()` |
| `L/data/ActivityMappers.kt` | UPDATE | `diaryEntryId` mappen |
| `L/data/RemoteActivityRepository.kt` | UPDATE | `due()` → `api.listDueActivities()` |
| `L/domain/activity/notice/ActivityNotice.kt` | UPDATE | `KnownActivity.isCompleted` |
| `L/domain/activity/notice/ActivityNoticeRules.kt` | UPDATE | erledigte nicht melden; Rückfall per Tagebuch |
| `L/domain/activity/notice/SyncActivityNoticesUseCase.kt` | UPDATE | Tagebuch nur bei Kandidaten laden; `recordCompleted` |
| `L/data/StoredActivityNotices.kt` | UPDATE | Feld `isCompleted` (Standard `false`, alte Dateien lesbar) |
| `L/domain/diary/Models.kt` | CREATE | `DiaryEntry`, `DiaryRating`, `Mood`, `DiaryBoard`, `DiaryEntryDetail` |
| `L/domain/diary/Ports.kt` | CREATE | `DiaryRepository` |
| `L/domain/diary/DiaryRules.kt` | CREATE | Bewertungsübersicht, eigene Bewertung, Abgleich-Treffer, Validierung |
| `L/domain/diary/UseCases.kt` | CREATE | Laden, Erledigen, Bewerten, Löschen |
| `L/domain/LeisureLimits.kt` | UPDATE | `RATING_COMMENT_MAX = 200` |
| `L/data/DiaryMappers.kt` | CREATE | API ↔ Domäne |
| `L/data/RemoteDiaryRepository.kt` | CREATE | Remote-Zugriff |
| `L/ui/diary/DiaryViewModel.kt` | CREATE | Liste + offene Termine + Erledigt-Dialog |
| `L/ui/diary/DiaryScreen.kt` | CREATE | Reiter *Tagebuch* |
| `L/ui/diary/CompleteActivityDialog.kt` | CREATE | Dialog mit Teilnehmenden |
| `L/ui/diary/DiaryEntryViewModel.kt` | CREATE | Eintrag, Bewerten, Löschen |
| `L/ui/diary/DiaryEntryScreen.kt` | CREATE | Eintragsseite |
| `L/ui/diary/RatingPicker.kt` | CREATE | 4 Stimmungen + Satz + Speichern |
| `L/ui/diary/MoodLabels.kt` | CREATE | `Mood.emoji`, Übersichtstext |
| `L/ui/detail/ActivitySection.kt` | UPDATE | erledigte ohne Knöpfe, „✓ Erledigt“ |
| `L/ui/home/LeisureHome.kt` | UPDATE | dritter Slot `diary` |
| `L/LeisureSections.kt` | UPDATE | `LeisureSection.DIARY` |
| `L/LeisureNavigation.kt` | UPDATE | `DiaryEntryRoute`, Tagebuch im Home, „Nochmal machen“ |
| `L/LeisureModule.kt` | UPDATE | Koin |
| `android/feature/leisure/src/main/res/values/strings.xml` | UPDATE | Texte |
| `T/fakes/DiaryFakes.kt` | CREATE | `FakeDiaryRepository`, `diaryEntry(...)` |
| `T/fakes/ActivityFakes.kt` | UPDATE | `activity(..., diaryEntryId)`, `due()` im Fake |
| `T/domain/diary/DiaryRulesTest.kt`, `T/domain/diary/DiaryUseCasesTest.kt` | CREATE | Unit |
| `T/data/RemoteDiaryRepositoryTest.kt` | CREATE | Mapping/HTTP |
| `T/ui/DiaryViewModelsTest.kt`, `T/ui/DiaryScreensTest.kt` | CREATE | VM + Compose |
| `T/domain/activity/ActivityNoticeRulesTest.kt`, `SyncActivityNoticesUseCaseTest.kt`, `ActivityRulesTest.kt` | UPDATE | Regressionen |
| `T/data/RemoteActivityRepositoryTest.kt`, `T/data/DataStoreActivityNoticeStoreTest.kt` | UPDATE | `diaryEntryId`, `due`, altes Dateiformat |
| `T/ui/ActivityScreensTest.kt`, `T/ui/ViewModelsTest.kt`, `T/ui/ActivityEditViewModelTest.kt`, `T/domain/activity/ActivityUseCasesTest.kt`, `T/LeisureModuleTest.kt` | UPDATE | neuer Konstruktor-Parameter, Reiter, Koin |
| `docs/03-design/leisure.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/leisure.prd.md` | UPDATE | Doku |

## NOT Building

- Fotos, Titelfoto, Upload (Teil 3c, ADR-0023)
- „Erledigt“-Knopf auf der Ideen-Detailseite oder im Kalender
- Benachrichtigungen zum Tagebuch (neue Einträge, Bewertungen), Zahl offener Termine an der Leiste
- Offline-Cache des Tagebuchs
- Bewertung zurücknehmen (Backend kennt es nicht)
- Änderungen an `feature:calendar`, an `app` (außer was Tests erzwingen) oder an Backend/API
- Teilnehmende eines Eintrags nachträglich ändern

---

## Step-by-Step Tasks

### Task 1: ADR-0024 „Reiter Tagebuch in Freizeit“
- **ACTION**: `docs/02-architecture/adr/0024-leisure-diary-tab.md` anlegen (Format wie ADR-0021: Status, Datum
  2026-12-13, Kontext, Entscheidung, Alternativen, Konsequenzen).
- **IMPLEMENT**: Entscheidung = Entscheidungen 1, 2, 6 oben. Konsequenz: drei Segmente auf kleinen Handys → kurze Labels
  („Ideen“, „Kalender“, „Tagebuch“), Abnahme auf den Testhandys. In ADR-0021 unter „Konsequenzen“ einen Satz
  „Ergänzt durch ADR-0024 (Reiter Tagebuch)“ ergänzen.
- **MIRROR**: ADR-0021.
- **GOTCHA**: Vor dem Code schreiben (CLAUDE.md: vor Abweichungen ADR). Platzierung ist bestätigt.
- **VALIDATE**: Link aus ADR-0021 und `leisure.md` funktioniert.

### Task 2: `ParticipantChips` in `core:ui`
- **ACTION**: Private `Participants` aus `ScheduleFields.kt` (Z. 88–117) als öffentliche Composable in
  `schedule/ParticipantChips.kt` herauslösen.
- **IMPLEMENT**:
  ```kotlin
  @OptIn(ExperimentalLayoutApi::class)
  @Composable
  fun ParticipantChips(
      selectedIds: List<String>,
      members: List<Pair<String, String>>,
      onChange: (List<String>) -> Unit,
      enabled: Boolean = true,
      label: String = stringResource(R.string.schedule_participants),
  )
  ```
  Inhalt wie bisher (Label, `FlowRow` mit `FilterChip`, `TextButton` „Alle“). Auswahl in Reihenfolge der Mitgliederliste
  zurückgeben: `members.map { it.first }.filter { it in newSet }` (Server erwartet beliebige Reihenfolge, so bleibt sie
  stabil). `ScheduleFields` ruft `ParticipantChips(draft.participantIds, members, { onChange(draft.copy(participantIds = it)) }, enabled)`.
- **MIRROR**: bestehender Code 1:1.
- **GOTCHA**: Bisher wurde ein Klick hinten angehängt (`participantIds + id`); die geordnete Rückgabe ändert nur die
  Reihenfolge — prüfen, dass kein bestehender Test auf die Reihenfolge prüft (`:core:ui`, `:feature:calendar`,
  `:feature:leisure` Tests laufen lassen).
- **VALIDATE**: `./gradlew :core:ui:testDebugUnitTest :feature:calendar:testDebugUnitTest :feature:leisure:testDebugUnitTest`.

### Task 3: Termine kennen „erledigt“ (Domäne + Daten)
- **ACTION**: `Activity` um `diaryEntryId: String? = null` und `val isCompleted get() = diaryEntryId != null` erweitern
  (Default ans Ende, damit bestehende Konstruktoraufrufe kompilieren). `ActivityRepository.due(): ApiResult<List<Activity>>`
  ergänzen.
- **IMPLEMENT**:
  - `ActivityMappers.toDomain()`: `diaryEntryId = diaryEntryId` mitgeben.
  - `RemoteActivityRepository.due() = apiCall(json, { api.listDueActivities() }) { r -> r.data?.mapAllOrNull { it.toDomain() } }`.
  - `Models.kt`: `nextActivities` filtert zusätzlich `!it.isCompleted` (eigener privater Filter, `plannedFor` bleibt mit
    erledigten, damit das Detail sie zeigt).
  - Fakes: `activity(..., diaryEntryId: String? = null)`; `FakeActivityRepository.due` mit `var due: List<Activity>`,
    `var dueFailure: AppError?`, `calls += "due"`.
- **MIRROR**: REPOSITORY_PATTERN.
- **GOTCHA**: Generierter Client heißt nach `operationId` → `listDueActivities()`; Modelle aus `de.familyplanner.api.model`.
  Den generierten Code nach Build in `android/api-client/build/...` (bzw. dem Ort, den `ActivityMappers` importiert)
  kurz ansehen, falls ein Name abweicht.
- **VALIDATE**: `RemoteActivityRepositoryTest`: `diaryEntryId` wird übernommen; `due()` ruft `GET /api/v1/leisure/activities/due`;
  `ActivityRulesTest`: `REQ-LEIS-020 a completed activity is not the next date of its idea`.

### Task 4: Erledigte Termine an der Idee ohne Verschieben/Absagen (REQ-LEIS-020)
- **ACTION**: `ActivitySection.kt` anpassen.
- **IMPLEMENT**: Für `activity.isCompleted`: Zeile `"${formatSchedule(...)} · ${participants(...)} · ${stringResource(R.string.leisure_activity_completed)}"`
  („✓ Erledigt“) und **keine** Knöpfe-Zeile, auch für Eltern. „Einplanen“-Knopf unverändert.
- **MIRROR**: bestehende Bedingung `if (state.isParent)` → `if (state.isParent && !activity.isCompleted)`.
- **GOTCHA**: `LoadIdeaUseCase` nicht ändern — `plannedFor` liefert erledigte weiter.
- **VALIDATE**: `ActivityScreensTest`: `REQ-LEIS-020 a completed date offers no reschedule or cancel` (Eltern-Zustand,
  erledigter Termin → Texte „Verschieben“/„Absagen“ nicht vorhanden, „✓ Erledigt“ sichtbar).

### Task 5: Tagebuch-Domäne
- **ACTION**: Paket `domain/diary` anlegen.
- **IMPLEMENT** (`Models.kt`):
  ```kotlin
  enum class Mood { LOVED, LIKED, OKAY, DISLIKED }   // Reihenfolge = Anzeige 😍 🙂 😐 👎
  data class DiaryRating(val memberId: String, val mood: Mood, val comment: String?)
  data class DiaryEntry(
      val id: String, val activityId: String?, val ideaId: String?,
      val title: String, val emoji: String, val schedule: Schedule,
      val participantIds: List<String>, val ratings: List<DiaryRating>,
  ) { val canRepeat: Boolean get() = ideaId != null }
  /** [due] nur für Eltern; [dueError] getrennt, damit das Tagebuch trotzdem erscheint. */
  data class DiaryBoard(val entries: List<DiaryEntry>, val due: List<Activity>, val dueError: AppError?, val members: List<Pair<String, String>>)
  data class DiaryEntryDetail(val entry: DiaryEntry, val names: Map<String, String>)
  ```
  `Ports.kt`:
  ```kotlin
  interface DiaryRepository {
      suspend fun list(): ApiResult<List<DiaryEntry>>
      suspend fun get(entryId: String): ApiResult<DiaryEntry>
      suspend fun complete(activityId: String, participantIds: List<String>): ApiResult<DiaryEntry>
      suspend fun rate(entryId: String, mood: Mood, comment: String?): ApiResult<DiaryEntry>
      suspend fun delete(entryId: String): ApiResult<Unit>
  }
  ```
  `DiaryRules.kt`:
  - `fun moodCounts(ratings: List<DiaryRating>): List<Pair<Mood, Int>>` — nur Stimmungen mit Anzahl > 0, Reihenfolge `Mood.entries`.
  - `fun DiaryEntry.ratingOf(memberId: String): DiaryRating?`
  - `fun validateRating(mood: Mood?, comment: String): AppError.Validation?` — `null`-Stimmung → „Bitte wähle eine
    Bewertung“; `comment.trim().length > LeisureLimits.RATING_COMMENT_MAX` → „Der Satz darf höchstens 200 Zeichen haben“.
  - `fun validateCompletion(participantIds: List<String>): AppError.Validation?` — leer → „Mindestens eine Person muss
    teilnehmen“, > `ScheduleLimits.PARTICIPANTS_MAX` → „Höchstens 20 Personen …“ (Texte wie `validateSchedule`).
  - `fun DiaryEntry.recordsVanished(known: KnownActivity): Boolean = activityId == null && title == known.title && emoji == known.emoji && schedule == known.schedule`.
  `LeisureLimits`: `const val RATING_COMMENT_MAX = 200`.
- **MIRROR**: `domain/activity/Models.kt`, `domain/Validation.kt` (Validierungstexte deutsch, wie Backend).
- **GOTCHA**: `Activity` und `Schedule` aus `domain.activity` bzw. `core.ui.schedule` importieren; keine Abhängigkeit
  auf andere Feature-Module.
- **VALIDATE**: `DiaryRulesTest` (siehe Testing Strategy).

### Task 6: Tagebuch-Daten
- **ACTION**: `data/DiaryMappers.kt`, `data/RemoteDiaryRepository.kt`.
- **IMPLEMENT**:
  ```kotlin
  internal fun ApiDiaryEntry.toDomain(): DiaryEntry? {
      val schedule = parseSchedule(startDate, startTime, endDate, endTime) ?: return null
      val parsed = ratings.mapAllOrNull { it.toDomain() } ?: return null
      return DiaryEntry(id, activityId, ideaId, title, emoji, schedule, participantIds, parsed)
  }
  private fun ApiDiaryRating.toDomain(): DiaryRating? =
      Mood.entries.firstOrNull { it.name == mood.name }?.let { DiaryRating(memberId, it, comment) }
  ```
  Repository: `list` → `api.listDiaryEntries()`, `get` → `api.getDiaryEntry(id)`, `complete` →
  `api.completeActivity(activityId, CompleteActivityRequest(participantIds))`, `rate` →
  `api.rateDiaryEntry(id, RateDiaryEntryRequest(mood = ApiMood.valueOf(mood.name), comment = comment))`, `delete` →
  `apiCallNoContent(json) { api.deleteDiaryEntry(id) }`. Hilfsfunktion `entry(call)` wie `activity(call)`.
- **MIRROR**: REPOSITORY_PATTERN, Import-Alias `import de.familyplanner.api.model.DiaryEntry as ApiDiaryEntry`.
- **GOTCHA**: Enum-Konstanten des generierten `Mood` können anders heißen (z. B. `LOVED` vs. `Loved`) — wie bei
  `ActivityStatus` über `name` vergleichen bzw. per `entries.first { it.name == … }` zurückmappen statt `valueOf`, falls
  die Namen abweichen. `completeActivity` liefert 201 — `apiCall` akzeptiert jedes 2xx (prüfen in `core/data/ApiCall.kt`).
- **VALIDATE**: `RemoteDiaryRepositoryTest`: Liste mit Bewertung gemappt; unbekannte Stimmung → `AppError.Server`
  (Verhalten wie bei unlesbarer Aktivität, siehe bestehender Test in `RemoteActivityRepositoryTest`); Erledigen schickt
  `{"participantIds":[…]}` an `POST …/activities/x/completion`; Bewerten schickt `mood`/`comment` per `PUT …/ratings/mine`;
  Löschen 204 → `Success(Unit)`; 409 → `AppError.Conflict`.

### Task 7: Tagebuch-Use-Cases
- **ACTION**: `domain/diary/UseCases.kt`.
- **IMPLEMENT**:
  - `LoadDiaryUseCase(diary, activities, members)`: `suspend operator fun invoke(isParent: Boolean): ApiResult<DiaryBoard>` —
    parallel `diary.list()`, `members.members()` (Fehler → leere Liste), und nur bei `isParent` `activities.due()`
    (Fehler → `dueError`, `due = emptyList()`). Ergebnis scheitert nur, wenn `diary.list()` scheitert.
  - `LoadDiaryEntryUseCase(diary, members)`: `invoke(entryId)` → `DiaryEntryDetail(entry, namesOrEmpty)`.
  - `CompleteActivityUseCase(diary, sync: SyncActivityNoticesUseCase)`: validiert mit `validateCompletion`, ruft
    `diary.complete`, bei Erfolg `sync.recordCompleted(activityId)` (Task 9), alles in `withContext(NonCancellable)` wie
    `recording`.
  - `RateDiaryEntryUseCase(diary)`: `invoke(entryId, mood: Mood?, comment: String)` → `validateRating`, dann
    `diary.rate(entryId, mood, comment.trim().ifEmpty { null })`.
  - `DeleteDiaryEntryUseCase(diary)`: `invoke(entryId) = diary.delete(entryId)`.
  - Die privaten Helfer `namesOrEmpty`/`membersOrEmpty` nicht duplizieren: `namesOrEmpty` aus `domain/UseCases.kt` nach
    `internal` heben (oder `MemberDirectory`-Erweiterung in `Ports.kt`) und wiederverwenden.
- **MIRROR**: SERVICE_PATTERN, `PlanActivityUseCase`.
- **GOTCHA**: Kinder rufen `due()` nie auf (Server antwortet 403).
- **VALIDATE**: `DiaryUseCasesTest`: Kind → kein `due`-Aufruf; `due` scheitert → Board mit `dueError`; leere
  Teilnehmende → `Validation` ohne Server-Aufruf; Satz nur Leerzeichen → `comment = null`; 201 → `recordCompleted`
  aufgerufen (Abgleich-Stand enthält `isCompleted = true`).

### Task 8: Abgleich-Stand kennt „erledigt“ (Dateiformat)
- **ACTION**: `KnownActivity(title, emoji, schedule, isParticipant, isCompleted: Boolean = false)`;
  `StoredKnownActivity.isCompleted: Boolean = false`; Hin- und Rückweg in `StoredActivityNotices.kt`.
- **IMPLEMENT**: `toStored`: `isCompleted = known.isCompleted`; `toDomain`: `KnownActivity(..., stored.isParticipant, stored.isCompleted)`.
  `ACTIVITY_NOTICE_STORE_VERSION` bleibt 1 (rückwärtskompatibel durch Standardwert, JSON hat `ignoreUnknownKeys`).
- **MIRROR**: bestehende Felder mit Default (`startTime: String? = null`).
- **GOTCHA**: `Activity.known(memberId)` in `SyncActivityNoticesUseCase` muss `isCompleted` mitgeben.
- **VALIDATE**: `DataStoreActivityNoticeStoreTest`: `REQ-LEIS-011 a store file without isCompleted is still read`
  (JSON-String ohne Feld → `isCompleted == false`); Rundreise mit `true`.

### Task 9: Keine Meldung „abgesagt“ für erledigte Termine (offener Punkt aus 3a)
- **ACTION**: `ActivityNoticeRules.kt` und `SyncActivityNoticesUseCase.kt` ändern.
- **IMPLEMENT** (Regeln):
  ```kotlin
  /** Bekannte, kommende Termine mit mir, die fehlen: Kandidaten für „abgesagt“. Erledigte zählen nicht. */
  fun vanishedActivities(memberId: String, previous: ActivitySnapshot?, current: List<Activity>, today: LocalDate): Map<String, KnownActivity>

  fun activityNotices(
      memberId: String,
      previous: ActivitySnapshot?,
      current: List<Activity>,
      today: LocalDate,
      completedElsewhere: Set<String> = emptySet(),   // ids verschwundener Termine mit Tagebucheintrag
  ): List<ActivityNotice>
  ```
  `vanished` = `vanishedActivities(...)` minus `completedElsewhere`; Filter dort zusätzlich `!known.isCompleted`.
  In `noticeFor`: `activity.isCompleted -> null` als erste Bedingung (ein erledigter Termin erzeugt nie eine Meldung).
  (`memberId` wird von `vanishedActivities` nicht gebraucht, wenn `isParticipant` reicht — dann weglassen.)
  **Use Case**:
  - Konstruktor `SyncActivityNoticesUseCase(sessions, repository, store, notifier, diary: DiaryRepository, clock = …)`.
  - Nach `previous = store.read(...)`: `val candidates = vanishedActivities(...)`. Ist `candidates` leer →
    `completedElsewhere = emptySet()`. Sonst `diary.list()`: Erfolg → `candidates.filter { (_, known) -> entries.any { it.recordsVanished(known) } }.keys`;
    `Unauthorized` → `signOut()`; sonstiger Fehler → `return@withLock IdeaSyncOutcome.UNREACHABLE` (Stand **nicht**
    schreiben).
  - Stand schreiben wie bisher (nur `PLANNED`), jetzt mit `isCompleted`.
  - Neue Methode `suspend fun recordCompleted(activityId: String)` unter dem Mutex: liest Stand, setzt beim Eintrag
    `isCompleted = true`, schreibt zurück; ohne Stand/Session nichts.
- **MIRROR**: BACKGROUND_SYNC, `recordOwn`.
- **GOTCHA**: Alle Konstruktionen von `SyncActivityNoticesUseCase` in Tests anpassen (`ViewModelsTest:64`,
  `ActivityEditViewModelTest:45`, `ActivityScreensTest:188`, `SyncActivityNoticesUseCaseTest:31`,
  `ActivityUseCasesTest:32`) — `FakeDiaryRepository()` übergeben, `clock` benannt (`clock = clock`). Koin:
  `single { SyncActivityNoticesUseCase(get(), get(), get(), get(), get()) }`.
  Ein Tagebucheintrag zu einem noch gelisteten Termin (Idee nicht gelöscht) hat `activityId != null` und passt daher nie
  auf einen verschwundenen — gewollt.
- **VALIDATE**:
  - `ActivityNoticeRulesTest`: `REQ-LEIS-020 a vanished completed date is not reported as cancelled` (Stand mit
    `isCompleted = true`, aktuelle Liste leer → keine Meldung); `REQ-LEIS-020 a completed date never causes a notice`
    (unbekannter erledigter Termin heute → keine `PLANNED`-Meldung); bestehender Test „vanished upcoming → CANCELLED“
    bleibt grün; `completedElsewhere` nimmt Kandidaten aus.
  - `SyncActivityNoticesUseCaseTest`: ohne Kandidaten kein `diary.list()`; Kandidat + passender Eintrag
    (`activityId = null`, gleicher Titel/Symbol/Termin) → keine Meldung; Kandidat + Tagebuch scheitert →
    `UNREACHABLE`, Stand unverändert, beim nächsten erfolgreichen Lauf korrekt; `recordCompleted` setzt `isCompleted`.

### Task 10: Reiter *Tagebuch* — ViewModel
- **ACTION**: `ui/diary/DiaryViewModel.kt`.
- **IMPLEMENT**:
  ```kotlin
  data class CompletionDraft(val activity: Activity, val participantIds: List<String>, val error: AppError? = null)
  data class DiaryUiState(
      val board: DiaryBoard? = null,
      val isParent: Boolean = false,
      val isLoading: Boolean = true,
      val error: AppError? = null,
      val isBusy: Boolean = false,
      val completing: CompletionDraft? = null,
  )
  sealed interface DiaryEvent {
      data object Refresh : DiaryEvent
      data class StartComplete(val activity: Activity) : DiaryEvent      // vorbelegt mit activity.participantIds
      data class CompletionParticipantsChanged(val ids: List<String>) : DiaryEvent
      data object ConfirmComplete : DiaryEvent
      data object DismissDialog : DiaryEvent
  }
  class DiaryViewModel(sessions: SessionStore, load: LoadDiaryUseCase, complete: CompleteActivityUseCase) : ViewModel()
  ```
  `refresh` wie `IdeaListViewModel` (loadJob abbrechen, Rolle aus `sessions.current`). `ConfirmComplete` über `act`:
  Erfolg → `completing = null`, `refresh()`; `Validation` → Fehler in den Dialog (`completing.copy(error = …)`);
  `Conflict`/`NotFound` → Dialog zu, `error` setzen, `refresh()` (Termin wurde inzwischen erledigt/abgesagt).
  Vorbelegung: `activity.participantIds.filter { id -> members leer || id in memberIds }` — ein inzwischen gelöschtes
  Mitglied nicht vorschlagen.
- **MIRROR**: ERROR_HANDLING, `IdeaDetailViewModel` (Dialog-Zustand + `DismissDialog`).
- **GOTCHA**: Doppeltipp auf „Erledigt“ — `isBusy` sperrt; 409 beim zweiten Tipp auf einem zweiten Gerät ist erwartbar.
- **VALIDATE**: `DiaryViewModelsTest` (Testing Strategy).

### Task 11: Reiter *Tagebuch* — Screen und Erledigt-Dialog
- **ACTION**: `ui/diary/DiaryScreen.kt`, `ui/diary/CompleteActivityDialog.kt`, `ui/diary/MoodLabels.kt`.
- **IMPLEMENT**:
  - `DiaryRoute(onOpen: (entryId: String) -> Unit, viewModel = koinViewModel())` mit
    `LifecycleEventEffect(ON_RESUME) { Refresh }`; `DiaryScreen(state, onEvent, onOpen)` mit `PullToRefreshBox` +
    `LazyColumn` (Padding 24.dp, `spacedBy(8.dp)`) wie `IdeaListScreen`.
  - Eltern: Überschrift „Zum Abhaken“ (nur wenn `due` nicht leer), je Termin Zeile
    `ideaLabel(emoji, title) · formatSchedule(schedule)` + `Button("Erledigt")` → `StartComplete`. `dueError` → Text
    „Offene Termine konnten nicht geladen werden.“.
  - Einträge: Karte/Zeile klickbar (`onOpen(entry.id)`), Zeile 1 `ideaLabel`, Zeile 2 `formatSchedule(schedule)` +
    `moodSummary(moodCounts(ratings))` („😍 2  🙂 1“) bzw. „Noch keine Bewertung“.
  - Leer (keine Einträge, keine offenen): „Noch nichts im Tagebuch — erledigte Aktivitäten erscheinen hier.“
  - `CompleteActivityDialog(draft, members, onEvent)`: `AlertDialog`, Titel „%1$s erledigt?“ (`ideaLabel`), Text
    `formatSchedule`, darunter `ParticipantChips(draft.participantIds, members, { onEvent(CompletionParticipantsChanged(it)) }, label = "Wer war dabei?")`,
    `ErrorText(draft.error)`, Bestätigen „Erledigt“ (deaktiviert bei leerer Auswahl oder `isBusy`), Abbrechen.
  - `Mood.emoji()`: LOVED 😍, LIKED 🙂, OKAY 😐, DISLIKED 👎 (plain Kotlin, kein String-Resource — wie `ideaLabel`).
- **MIRROR**: `IdeaListScreen`, `CancelActivityDialog`/`ConfirmDialog`.
- **GOTCHA**: Dialog nur, wenn `state.completing != null`; `members` aus `state.board?.members`.
- **VALIDATE**: `DiaryScreensTest` (Testing Strategy).

### Task 12: Eintragsseite — ViewModel
- **ACTION**: `ui/diary/DiaryEntryViewModel.kt`.
- **IMPLEMENT**:
  ```kotlin
  data class DiaryEntryArgs(val entryId: String)
  data class DiaryEntryUiState(
      val detail: DiaryEntryDetail? = null,
      val memberId: String = "",
      val isParent: Boolean = false,
      val isLoading: Boolean = true,
      val error: AppError? = null,
      val isBusy: Boolean = false,
      val mood: Mood? = null,          // Formular, vorbelegt mit eigener Bewertung
      val comment: String = "",
      val ratingError: AppError? = null,
      val isConfirmingDelete: Boolean = false,
      val isDeleted: Boolean = false,
  )
  sealed interface DiaryEntryEvent {
      data object Refresh; data class MoodSelected(val mood: Mood); data class CommentChanged(val text: String)
      data object SaveRating; data object AskDelete; data object ConfirmDelete; data object DismissDialog
  }
  class DiaryEntryViewModel(args, sessions, load: LoadDiaryEntryUseCase, rate: RateDiaryEntryUseCase, delete: DeleteDiaryEntryUseCase)
  ```
  Nach dem Laden Formular aus `entry.ratingOf(memberId)` vorbelegen — **nur**, wenn der Nutzer noch nichts geändert hat
  (Flag `isRatingDirty`, sonst überschreibt ein Neuladen die Eingabe). `CommentChanged`: `text.takeWhole(LeisureLimits.RATING_COMMENT_MAX)`
  (`core.ui.takeWhole`). `SaveRating` über `act`: Erfolg → `detail = detail.copy(entry = result)`, Formular aus Antwort,
  Dirty-Flag zurück; `Validation` → `ratingError`; `NotFound` → `error = NotFound`, `detail = null`.
  `ConfirmDelete` → Erfolg `isDeleted = true` (Screen poppt), Fehler über `fail`.
- **MIRROR**: `IdeaDetailViewModel` (`act`, `fail`, `isDeleted`, NotFound verwirft den Inhalt).
- **GOTCHA**: Kinder dürfen bewerten, aber nicht löschen — `AskDelete` ignorieren, wenn `!isParent`.
- **VALIDATE**: `DiaryViewModelsTest`.

### Task 13: Eintragsseite — Screen
- **ACTION**: `ui/diary/DiaryEntryScreen.kt`, `ui/diary/RatingPicker.kt`.
- **IMPLEMENT**:
  - `DiaryEntryScreenRoute(args, onRepeat: (ideaId: String) -> Unit, onDone: () -> Unit)` — `koinViewModel { parametersOf(args) }`,
    `LaunchedEffect(state.isDeleted) { if (it) onDone() }`, Refresh bei ON_RESUME.
  - Layout wie `ActivityEditScreen` (Column, `verticalScroll`, Padding 24.dp, „Zurück“-TextButton): Titel
    `ideaLabel` (headlineSmall), `formatSchedule`, `stringResource(R.string.leisure_participants, memberNames(participantIds, names))`
    („Dabei: …“), Überschrift „Bewertungen“, je Bewertung `"${mood.emoji()} ${memberName(id, names)}"` + `: comment`
    falls vorhanden (`memberName` → „Jemand“ bei unbekannt); ohne Bewertungen „Noch keine Bewertung“.
  - `RatingPicker`: Überschrift „Deine Bewertung“, vier `FilterChip` (Emoji, `contentDescription`/Label z. B. „super“,
    „gut“, „geht so“, „nicht gut“ für Barrierefreiheit), `OutlinedTextField` „Ein Satz dazu (optional)“ mit
    Zeichenzähler `x/200`, `ErrorText(ratingError)`, `SubmitButton("Speichern", enabled = mood != null && !isBusy, loading = isBusy)`.
  - „Nochmal machen“ (`OutlinedButton`) nur bei `entry.canRepeat` → `onRepeat(ideaId)`.
  - Eltern: `TextButton` „Eintrag löschen“ → `ConfirmDialog(title = "Eintrag löschen?", text = "Bewertungen gehen
    verloren. Der Termin ist danach wieder offen.", confirmLabel = "Löschen")`.
  - `error == NotFound` ohne `detail` → Text „Diesen Eintrag gibt es nicht mehr.“ statt Inhalt.
- **MIRROR**: `IdeaDetailScreen`, `ActivityEditScreen`, `ConfirmDialog`.
- **GOTCHA**: Löschen-Text erwähnt Fotos erst in 3c.
- **VALIDATE**: `DiaryScreensTest`.

### Task 14: Reiter, Navigation, Koin, Texte
- **ACTION**: `LeisureSections.kt`, `LeisureHome.kt`, `LeisureNavigation.kt`, `LeisureModule.kt`, `strings.xml`.
- **IMPLEMENT**:
  - `enum class LeisureSection { IDEAS, CALENDAR, DIARY }`.
  - `LeisureHome(ideas, calendar, diary, sections)`; Label per `when (section)` (exhaustiv, kein `if`):
    `leisure_tab_ideas`/`leisure_tab_calendar`/`leisure_tab_diary` („Tagebuch“); Inhalt `LeisureSection.DIARY -> diary()`.
  - Route `@Serializable data class DiaryEntryRoute(val entryId: String)`; in `leisureGraph`:
    `diary = { DiaryRoute(onOpen = { navController.navigate(DiaryEntryRoute(it)) }) }` und
    `composable<DiaryEntryRoute> { DiaryEntryScreenRoute(DiaryEntryArgs(id), onRepeat = { navController.navigate(IdeaDetailRoute(it)) }, onDone = { navController.popBackStack() }) }`.
  - Koin: `single<DiaryRepository> { RemoteDiaryRepository(get(), get()) }`; `factory` für `LoadDiaryUseCase(get(), get(), get())`,
    `LoadDiaryEntryUseCase(get(), get())`, `CompleteActivityUseCase(get(), get())`, `RateDiaryEntryUseCase(get())`,
    `DeleteDiaryEntryUseCase(get())`; `viewModel { DiaryViewModel(get(), get(), get()) }`,
    `viewModel { params -> DiaryEntryViewModel(params.get(), get(), get(), get(), get()) }`; Sync-Konstruktor (Task 9).
  - Strings (alle `leisure_diary_*` bzw. `leisure_activity_completed`): Reiter, „Zum Abhaken“, „Erledigt“,
    Dialogtitel, „Wer war dabei?“, offene Termine fehlgeschlagen, leer, „Noch keine Bewertung“, „Bewertungen“,
    „Deine Bewertung“, Satz-Hinweis, Stimmungs-Beschreibungen, „Speichern“ (vorhandenes `leisure_save` nutzen),
    „Nochmal machen“, „Eintrag löschen“, Dialogtexte, „Diesen Eintrag gibt es nicht mehr.“, „✓ Erledigt“.
- **MIRROR**: bestehende Einträge in `LeisureModule.kt`, `LeisureNavigation.kt`.
- **GOTCHA**: `MainActivity` liest `LeisureSection` per Name — neuer Wert ist automatisch erlaubt. `AppNavHostTest`
  laufen lassen (Reiterzahl). `LeisureModuleTest` muss die neuen ViewModels auflösen (`verify`/`get` wie für die
  bestehenden).
- **VALIDATE**: `./gradlew :feature:leisure:testDebugUnitTest :app:testDebugUnitTest`.

### Task 15: Gesamtlauf
- **ACTION**: Volle Prüfung wie CI (siehe Validation Commands), Funde beheben, Kover ≥ 80 %.
- **VALIDATE**: alles grün.

### Task 16: Dokumentation
- **ACTION**:
  - `docs/03-design/leisure.md`: Abgedeckte Anforderungen um „Phase 3b App“ ergänzen; neuer Unterabschnitt
    „### Tagebuch (Phase 3b)“ unter „App“ mit den Regeln aus Entscheidungen 1–6 (Reiter, Zum Abhaken, Vorbelegung,
    Bewerten, Nochmal machen, Löschen, erledigte Termine ohne Knöpfe); den Absatz „Offen für 3b“ durch die umgesetzte
    Lösung ersetzen; Testliste um `DiaryRulesTest`, `DiaryUseCasesTest`, `RemoteDiaryRepositoryTest`,
    `DiaryViewModelsTest`, `DiaryScreensTest` ergänzen; ADR-0024 verlinken.
  - `docs/04-verification/traceability.md`: Zeilen REQ-LEIS-020/-021/-023 um App-Tests ergänzen, Status
    „umgesetzt (Backend + App)“ bzw. „… ohne Titelfoto“; E2E „manuell: Abnahme LEIS Phase 3b“ bleibt bis zur Abnahme.
  - PRD-Phasentabelle Zeile 3: „3b umgesetzt: … Plan …/completed/tagebuch-app.plan.md, Bericht …“ (beim Abschluss
    durch `/prp-implement`).
- **VALIDATE**: Links prüfen (`grep -n "0024" docs -r`).

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `DiaryRulesTest` `REQ-LEIS-023 mood counts follow the mood order and skip zeros` | Bewertungen LIKED, LOVED, LOVED | `[(LOVED,2),(LIKED,1)]` | nein |
| `DiaryRulesTest` `REQ-LEIS-021 own rating is found by member` | Einträge mit p-1, c-1 | Bewertung von c-1 | nein |
| `DiaryRulesTest` `REQ-LEIS-021 rating needs a mood and at most 200 characters` | `null`; 201 Zeichen; 200 + Leerzeichen | Validation; Validation; `null` | ja |
| `DiaryRulesTest` `REQ-LEIS-020 completion needs 1 to 20 participants` | leer; 21 | Validation | ja |
| `DiaryRulesTest` `REQ-LEIS-023 only entries with an idea can be repeated` | `ideaId = null` | `canRepeat == false` | ja |
| `DiaryUseCasesTest` `REQ-LEIS-020 children do not load due activities` | Kind | kein `due`-Call | ja |
| `DiaryUseCasesTest` `REQ-LEIS-020 a failing due list keeps the diary` | `dueFailure = Server` | Success mit `dueError` | ja |
| `DiaryUseCasesTest` `REQ-LEIS-020 completing records the date as completed` | 201 | Stand `isCompleted = true` | nein |
| `DiaryUseCasesTest` `REQ-LEIS-021 a blank comment is sent as none` | `"  "` | `comment = null` | ja |
| `RemoteDiaryRepositoryTest` (s. Task 6) | HTTP | Mapping, Pfade, Bodies, 204, 409 | ja |
| `ActivityRulesTest` `REQ-LEIS-020 a completed activity is not the next date of its idea` | erledigt + geplant später | nächster = geplant | ja |
| `ActivityNoticeRulesTest` (s. Task 9) | | keine „abgesagt“-Meldung für erledigte | ja |
| `SyncActivityNoticesUseCaseTest` (s. Task 9) | | Tagebuch nur bei Kandidaten; Fehler → UNREACHABLE | ja |
| `DataStoreActivityNoticeStoreTest` altes Format | JSON ohne `isCompleted` | gelesen, `false` | ja |
| `DiaryViewModelsTest` `REQ-LEIS-020 parent sees due activities and completes one with planned participants` | due mit p-1, c-1 | Dialog vorbelegt; Bestätigen → `complete(x,[p-1,c-1])`, neu geladen | nein |
| `DiaryViewModelsTest` `REQ-LEIS-020 a conflicting completion closes the dialog and reloads` | 409 | `completing = null`, `error = Conflict`, `list` erneut | ja |
| `DiaryViewModelsTest` `REQ-LEIS-021 rating replaces the entry and keeps the form` | 😍 + „Nächstes Mal länger!“ | Bewertung im Eintrag, Formular = Antwort | nein |
| `DiaryViewModelsTest` `REQ-LEIS-021 reload does not overwrite an unsaved rating` | Eingabe, dann Refresh | Eingabe bleibt | ja |
| `DiaryViewModelsTest` `REQ-LEIS-020 parent deletes an entry after confirmation; child cannot` | Eltern/Kind | `isDeleted`; Kind: kein Call | ja |
| `DiaryScreensTest` `REQ-LEIS-023 diary lists entries with ratings` | 2 Einträge | Titel, Datum, „😍 2“ sichtbar | nein |
| `DiaryScreensTest` `REQ-LEIS-023 repeat is hidden without an idea` | `ideaId = null` | kein „Nochmal machen“ | ja |
| `DiaryScreensTest` `REQ-LEIS-021 ratings show names` | Bewertung c-1 | „😍 Ben: Nächstes Mal länger!“ | nein |
| `DiaryScreensTest` `REQ-LEIS-020 children see neither due dates nor delete` | Kind-Zustand | keine „Zum Abhaken“/„Eintrag löschen“ | ja |
| `DiaryScreensTest` Home zeigt drei Reiter, Tipp auf „Tagebuch“ wählt `DIARY` | | | nein |
| `ActivityScreensTest` `REQ-LEIS-020 a completed date offers no reschedule or cancel` | | | ja |

### Edge Cases Checklist
- [ ] Leeres Tagebuch und keine offenen Termine (Leertext)
- [ ] Satz mit 200 Zeichen / Emoji am Ende (`takeWhole`)
- [ ] Unbekannte Stimmung vom Server → Serverfehler statt halber Liste
- [ ] Zwei Eltern erledigen gleichzeitig → 409, Neuladen
- [ ] Netzwerkfehler beim Laden (Fehlertext, Pull-to-refresh), beim Bewerten (Formular bleibt)
- [ ] Kind: kein `due`, kein Löschen (403 kann nicht entstehen)
- [ ] Eintrag zwischenzeitlich gelöscht → 404-Text; „Nochmal machen“ zu gelöschter Idee → Idee-Detail zeigt NotFound (bestehendes Verhalten)
- [ ] Mitglied ohne Namen → „Jemand“
- [ ] Idee gelöscht vor Ablauf eines erledigten Termins → keine „abgesagt“-Meldung (auch ohne vorher gesehene `diaryEntryId`)

---

## Validation Commands

Alle in `android/`.

### Static Analysis
```bash
./gradlew ktlintCheck detekt lintDebug
```
EXPECT: keine Funde.

### Unit Tests
```bash
./gradlew :core:ui:testDebugUnitTest :feature:leisure:testDebugUnitTest :feature:calendar:testDebugUnitTest :app:testDebugUnitTest
```
EXPECT: alle grün.

### Full Test Suite + Coverage + Build (wie CI)
```bash
./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: grün, Kover ≥ 80 %.

### Database Validation
Nicht nötig — keine Backend-/Schemaänderung.

### Manual Validation (Testinstanz/Emulator, `android/README.md` „Gegen ein lokales Backend“)
- [ ] Eltern: Termin für heute einplanen → Freizeit › Tagebuch zeigt ihn unter „Zum Abhaken“.
- [ ] „Erledigt“ → Dialog mit den Eingeplanten vorbelegt; Lea dazunehmen, bestätigen → Eintrag erscheint, Termin weg aus „Zum Abhaken“; 👍 der Idee zurückgesetzt.
- [ ] Idee öffnen → Termin heute zeigt „✓ Erledigt“, keine Knöpfe.
- [ ] Kind-Handy: Tagebuch ohne „Zum Abhaken“; Eintrag öffnen, 😍 „Nächstes Mal länger!“ speichern → Eltern sehen „😍 Ben: …“; erneut 🙂 → ersetzt.
- [ ] Wochen alter, nicht erledigter Termin (rückwirkend eingeplant) erscheint unter „Zum Abhaken“.
- [ ] „Nochmal machen“ → Idee-Detail, 👍 möglich, Eltern „Einplanen“.
- [ ] Idee löschen (Termin heute, erledigt) → Kind-Handy meldet nach Abgleich **kein** „Abgesagt“; Eintrag bleibt, ohne „Nochmal machen“.
- [ ] Eltern löschen Eintrag → Termin wieder unter „Zum Abhaken“; Kind sieht keinen Löschen-Knopf.
- [ ] Drei Reiter auf dem kleinsten Familienhandy lesbar.

---

## Acceptance Criteria
- [ ] REQ-LEIS-020 in der App: offene Termine (Eltern), Erledigt-Dialog mit vorbelegten Teilnehmenden, 409-Behandlung, Löschen nur Eltern, erledigte Termine ohne Verschieben/Absagen
- [ ] REQ-LEIS-021: Bewerten mit Namen, ersetzen, auch ohne Teilnahme
- [ ] REQ-LEIS-023: Liste neueste zuerst mit Datum und Bewertungen, Detail, „Nochmal machen“ nur mit `ideaId`
- [ ] Keine „abgesagt“-Meldung für erledigte Termine nach Löschen der Idee
- [ ] Alle Validation Commands grün, keine Lint-/Detekt-Funde
- [ ] ADR-0024, Moduldesign, Traceability aktualisiert

## Completion Checklist
- [ ] Code folgt den Mustern (Use Case + `ApiResult`, `act`/`fail`, `mapAllOrNull`)
- [ ] Fehlerbehandlung wie bestehend (`ErrorText`, 409/404 → Neuladen)
- [ ] Kein Logging hinzugefügt (wie Modul)
- [ ] Tests heißen `REQ-LEIS-0xx …`
- [ ] Keine harten Werte (Limits in `LeisureLimits`/`ScheduleLimits`, Texte in `strings.xml`)
- [ ] Dateien < 400 Zeilen; neue Tests in eigene Dateien (nicht `ViewModelsTest.kt` weiter aufblähen)
- [ ] Keine Abhängigkeit auf andere Feature-Module
- [ ] Self-contained — keine Rückfragen nötig

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Dritter Reiter (bestätigt) wirkt in der Praxis überladen | L | M | Geräteabnahme; nur Task 1 + 14 betroffen |
| Drei Segmente zu eng auf kleinen Handys | L | M | Ein-Wort-Labels, Geräteabnahme |
| Generierte Client-Namen (`Mood`-Konstanten, Methoden) weichen ab | L | L | Nach erstem Build generierten Code ansehen; Mapping über `name` |
| Rückfall-Abgleich verwechselt zwei gleiche Termine (gleicher Titel, Symbol, Termin) | L | L | Folge wäre nur eine ausbleibende „abgesagt“-Meldung; akzeptiert |
| Zusätzlicher `GET /diary` bei jedem Abgleich | L | L | Nur wenn ein Kandidat verschwunden ist (selten) |
| Konstruktoränderung `SyncActivityNoticesUseCase` bricht viele Tests | H | L | Liste der Stellen in Task 9; `clock` benannt übergeben |

## Notes
- Backend-Verhalten (3a): `ideaId`/`activityId` eines Eintrags werden `null`, wenn die Idee gelöscht wird; Erledigen
  erzeugt keine Ereignisse, der Kalender behält den Termin.
- Löschsperre im Backend: Eine Idee mit kommendem, nicht erledigtem geplanten Termin ist nicht löschbar. Ein
  verschwundener kommender Termin war also entweder abgesagt oder erledigt — darauf beruht die Unterscheidung in Task 9.
- Planung mit Opus; Umsetzung in einer neuen Session mit
  `/ecc:prp-implement .claude/PRPs/plans/tagebuch-app.plan.md` (Standard: Sonnet).
