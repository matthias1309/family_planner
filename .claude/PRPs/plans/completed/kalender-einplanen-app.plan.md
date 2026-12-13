# Plan: Kalender & Einplanen – Android-App (LEIS Phase 2b)

## Summary
Neues App-Modul `feature:calendar` (Terminliste, Monatsübersicht, freie Termine, Offline-Stand, Karte „Als Nächstes“)
und Ausbau von `feature:leisure` (Umschalter *Ideen | Kalender*, Einplanen/Verschieben/Absagen, nächster Termin an der
Idee, Hinweise an Teilnehmende). Gemeinsame Termin-Bausteine (`Schedule`, Formularfelder, Datumsformat) kommen nach
`core:ui`. Das Backend (Phase 2a, OpenAPI **0.14.0**, PR #73 gemergt) ist fertig; **keine API-Änderung**.

## User Story
Als Elternteil möchte ich eine beliebte Idee mit wenigen Taps als Termin einplanen, verschieben oder absagen und eigene
Termine wie „Oma kommt“ eintragen; als Familienmitglied möchte ich im Kalender — auch unterwegs — sehen, was ansteht,
und auf „Heute“ meinen nächsten Termin, damit alle wissen, wann wir was machen.

## Problem → Solution
Backend kennt Aktivitäten und Kalendereinträge, die App nicht → Kalender im Bereich „Freizeit“, Einplanen an der Idee,
Hinweise per Hintergrund-Abgleich, Offline-Stand, Karte auf „Heute“.

## Metadata
- **Complexity**: XL (neues Feature-Modul + Ausbau `leisure` + `core:ui` + App-Verdrahtung) — Tasks sind so geschnitten,
  dass nach jedem Task der Build grün ist.
- **Source PRD**: `docs/01-requirements/leisure.prd.md`
- **PRD Phase**: 2 „Kalender & Einplanen“, Teil 2b (App)
- **Requirements**: REQ-LEIS-004 (nächster Termin an der Idee, Rest aus 1b), REQ-LEIS-010, REQ-LEIS-011,
  REQ-CAL-001, REQ-CAL-002, REQ-CAL-004, REQ-CAL-005 (REQ-CAL-003 ist Backend, in 2a erledigt)
- **Estimated Files**: ≈ 55 neu (davon ≈ 20 Tests), ≈ 20 geändert
- **ADRs**: ADR-0021 (Umschalter/Slot), ADR-0022 (Terminquellen, `origin`), ADR-0018/ADR-0011 (Offline-Stand),
  ADR-0013 (Hinweise), ADR-0009 (App-Architektur), ADR-0001 (Module kennen sich nicht). **Kein neues ADR nötig** —
  alle Entscheidungen liegen innerhalb dieser ADRs; Details ins Moduldesign (Task 16).

---

## Entscheidungen aus der Planung (mit dem Nutzer geklärt, 2026-12-12)

| Frage | Entscheidung |
|---|---|
| „Als Nächstes“ (REQ-CAL-005) | **Nur eigene Termine**: der nächste Eintrag in den nächsten 7 Tagen (heute + 6), bei dem ich in `participantIds` stehe. Ein Eintrag, nicht mehrere. Kein Treffer → keine Karte |
| Hinweise (REQ-LEIS-011) | **Teilnehmende außer dem Handelnden**: Wer dabei ist, erhält „eingeplant/verschoben/abgesagt“. Das Handy, auf dem ein Elternteil selbst geändert hat, meldet die eigene Änderung nicht. Wer beim Verschieben aus den Teilnehmenden fällt, erhält „Du bist nicht mehr dabei“. **Keine** Hinweise für freie Termine |
| Zeitraum | **Dieser Monat + 11 Monate**: ein Abruf `from` = 1. des aktuellen Monats, `to` = `from + 12 Monate − 1 Tag` (≤ 366 Tage, Backend `RANGE_DAYS_MAX`); derselbe Stand für Liste, Monatsübersicht, „Als Nächstes“ und Offline. Vergangene Monate sind nicht blätterbar |
| Vorbelegung Einplanen | **Nächster Samstag** (heute, wenn Samstag), ganztägig, alle Mitglieder; bei Idee mit Dauer `WEEKEND` Enddatum = Sonntag |

Weitere, vom Planer festgelegte Details (im Moduldesign festhalten, Task 16):

| Thema | Festlegung | Grund |
|---|---|---|
| Form des Einplanens | Eigene Unterseite `ActivityEditRoute` (kein Dialog): Datum, optional Enddatum, optional Start-/Endzeit, Teilnehmende | Fünf Felder + Picker passen nicht sinnvoll in einen Dialog; Muster `IdeaEditRoute` |
| Gemeinsame Bausteine | `Schedule`, `ScheduleDraft`, `validateSchedule`, `formatSchedule`, `ScheduleFields`-Composable in `core:ui` (Paket `…core.ui.schedule`) | Einplanen (`leisure`) und freie Termine (`calendar`) haben dieselben Felder; Module kennen sich nicht (ADR-0001) |
| Termine an der Idee | Detailseite zeigt alle kommenden `PLANNED`-Termine der Idee (Eltern: Verschieben/Absagen je Termin, „Einplanen“-Knopf). Liste zeigt den nächsten `PLANNED`-Termin in der Zeile | REQ-LEIS-004/010/011 |
| Aktivitäten laden | `GET /leisure/activities` parallel zu Ideen; scheitert nur dieser Abruf, fehlen die Termine (keine Fehlermeldung) | Ideenliste bleibt nutzbar |
| Kalender-Tipp | Eintrag mit `origin.targetType == "leisure.idea"` → `IdeaDetailRoute(targetId)`; Zuordnung in `app` (ADR-0022 Konsequenzen). Unbekannter `targetType` → Eintragsdetail lesend. Freier Eintrag → Eintragsdetail (Eltern: Ändern/Löschen) | REQ-CAL-001/002 |
| Kalender-Rollen | Kinder lesen nur (kein „Termin eintragen“, kein Ändern/Löschen); Server prüft zusätzlich (403) | REQ-CAL-002 |
| Kalenderliste | Kommende Einträge ab heute (letzter Tag ≥ heute) aus dem Fenster, gruppiert nach Starttag, Kopf „Sa. 19.12.“; Zeile: Symbol, Titel, Uhrzeit oder „ganztägig“ (mehrtägig „bis So. 20.12.“), Teilnehmende („Alle“, wenn alle Mitglieder) | REQ-CAL-001 |
| Monatsübersicht | Eigenes Raster (7 Spalten, Montag zuerst), Punkt an Tagen mit Eintrag (mehrtägige an jedem Tag), Tipp auf Tag zeigt dessen Einträge darunter; Blättern nur im Fenster (12 Monate) | REQ-CAL-001; PRD-Risiko „Kalenderansicht aufwendig“ |
| Umschalter | `SingleChoiceSegmentedButtonRow` *Ideen \| Kalender* oben in „Freizeit“; Auswahl in Koin-`single` `LeisureSections` (überlebt Unterseiten) | ADR-0021 Nr. 2 |
| Offline (REQ-CAL-004) | DataStore `calendar_cache.json` (Besitzer `memberId`, Fenster, `syncedAt`, Einträge). Beim Öffnen sofort zeigen und neu laden (ADR-0018); bei `Network`/`Certificate`/`Server`-Fehler gespeicherter Stand mit „Offline – Stand vom 12.12. 14:30“; ohne Verbindung keine Schreibaktionen | Muster `LoadBoardUseCase` (ADR-0011/0018) |
| Hinweis-Tipp | Aktivitäts-Hinweis öffnet „Freizeit“ mit Reiter *Kalender*; „Als Nächstes“ ebenso | Termin sofort sichtbar |
| Vergangener Termin verschwindet | Bekannter `PLANNED`-Termin fehlt in `GET /leisure/activities`: letzter Tag ≥ heute → **abgesagt** melden (leisure.md: Idee gelöscht); letzter Tag < heute → still entfernen | Hinweis aus `docs/03-design/leisure.md` |
| Benachrichtigungs-IDs | Neues Fenster `NotificationIds.LEISURE_ACTIVITY_BASE = 500_000`, ID = Basis + (`activityId.hashCode() and WINDOW_MASK`); Kanal `leisure` wiederverwenden | Kein Überschreiben von Ideen-Hinweisen |

---

## UX Design

### Before
```
Freizeit (Leiste)                    Heute
┌──────────────────────────┐         ┌──────────────────────┐
│ Freizeit                 │         │ Avatar · Essen ·     │
│ [Idee vorschlagen]       │         │ Aufgaben · Sparen    │
│ 🧗 Kletterhalle   👍 3    │         └──────────────────────┘
│ Idee-Detail: 👍, Ändern, │
│ Löschen — kein Termin    │
└──────────────────────────┘
```

### After
```
Freizeit                                     Freizeit › Kalender (Liste | Monat)
┌──────────────────────────────┐             ┌──────────────────────────────┐
│ [ Ideen | Kalender ]         │             │ [ Ideen | Kalender ]         │
│ [Idee vorschlagen]           │             │ (Offline – Stand vom 12.12.) │
│ 🧗 Kletterhalle      👍 3     │             │ [Liste | Monat] [+ Termin]*  │
│   Sa. 19.12. 14:00           │             │ Sa. 19.12.                   │
│ 🍦 Eis essen         👍 1     │             │  🧗 Kletterhalle 14:00 Alle  │
└──────────────────────────────┘             │ Fr. 25.12.                   │
                                             │  👵 Oma kommt  ganztägig     │
Idee-Detail (Eltern)                         └──────────────────────────────┘
┌──────────────────────────────┐             Monat: Raster Mo–So, Punkte an
│ 🧗 Kletterhalle              │             Tagen, Tipp → Einträge darunter
│ Termine:                     │
│  Sa. 19.12. 14:00 · Alle     │             Einplanen (Unterseite)
│   [Verschieben] [Absagen]    │             ┌──────────────────────────────┐
│ [Einplanen]                  │             │ Datum  [Sa. 19.12.]          │
└──────────────────────────────┘             │ ☐ mehrtägig → Bis [So. 20.12.]│
                                             │ ☐ Uhrzeit → [14:00] ☐ Ende    │
Heute                                        │ Teilnehmende: (Anna)(Ben)…   │
┌──────────────────────────────┐             │ [Einplanen]                  │
│ Als Nächstes: Sa. 🧗 Kletter- │             └──────────────────────────────┘
│ halle 14:00                  │  (* nur Eltern)
└──────────────────────────────┘
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| „Freizeit“ | nur Ideenliste | Umschalter *Ideen \| Kalender* | ADR-0021 Nr. 2 |
| Ideenzeile | Titel, 👍 | + nächster Termin | REQ-LEIS-004 |
| Idee-Detail (Eltern, freigegeben) | – | „Einplanen“, Terminliste mit Verschieben/Absagen | REQ-LEIS-010/011 |
| Idee-Detail (Kind) | – | Terminliste lesend | REQ-LEIS-004 |
| Kalender | – | Liste/Monat, Tipp → Idee bzw. Eintrag, Eltern „Termin eintragen“ | REQ-CAL-001/002 |
| Unterwegs | – | letzter Stand mit Zeitpunkt | REQ-CAL-004 |
| „Heute“ | – | Karte „Als Nächstes“ (nur eigene, 7 Tage) | REQ-CAL-005 |
| Benachrichtigung | Ideen-Hinweise | + „Eingeplant/Verschoben/Abgesagt/Nicht mehr dabei“ | REQ-LEIS-011 |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/03-design/leisure.md` | all | Aktivitätsregeln, Hinweis „fehlender Termin = abgesagt“ |
| P0 | `docs/03-design/calendar.md` | all | Eintragsregeln, Sortierung, `origin` |
| P0 | `docs/02-architecture/adr/0021-leisure-main-area.md`, `0022-…`, `0018-…`, `0013-…` | all | Slot, Quellen, Offline, Hinweise |
| P0 | `api/openapi.yaml` | 1731–1910, 3546–3692 | Activity/CalendarEntry-Schemas, Endpunkte |
| P0 | `android/feature/leisure/src/main/kotlin/…/leisure/LeisureModule.kt`, `LeisureNavigation.kt`, `LeisureOpenRequests.kt` | all | Verdrahtung, die erweitert wird |
| P0 | `android/feature/leisure/…/domain/UseCases.kt`, `domain/notice/SyncIdeaNoticesUseCase.kt`, `domain/notice/IdeaNoticeRules.kt` | all | Use-Case- und Abgleich-Muster |
| P0 | `android/feature/leisure/…/ui/detail/IdeaDetailViewModel.kt`, `ui/list/IdeaListViewModel.kt` | all | UiState/Event, `act`, `fail` |
| P0 | `android/feature/tasks/…/domain/board/UseCases.kt` | 1–40 | `LoadBoardUseCase`: stored() + Fresh/Cached/Failed |
| P0 | `android/feature/tasks/…/data/DataStoreBoardCache.kt`, `StoredBoard.kt`, `BoardCacheSerializer.kt` | all | DataStore-Cache-Muster |
| P0 | `android/feature/tasks/…/ui/board/BoardViewModel.kt` | 160–210 | `showStored()` + `show(..., offline)` |
| P0 | `android/app/src/main/kotlin/…/app/AppNavHost.kt`, `TopLevelDestination.kt`, `MainActivity.kt`, `FamilyPlannerApp.kt` | all | App-Verdrahtung |
| P1 | `android/feature/tasks/…/ui/due/DueDateDialogs.kt` | all | DatePicker/TimePicker, UTC-Millis-Umrechnung |
| P1 | `android/feature/tasks/…/ui/today/TodayTasksCard.kt` + `TodayTasksViewModel.kt` | all | „Heute“-Karte |
| P1 | `android/feature/leisure/src/test/…/fakes/Fakes.kt`, `ui/IdeaScreensTest.kt`, `LeisureModuleTest.kt` | all | Test-Bausteine, Robolectric-Compose |
| P1 | `android/app/src/test/…/AppNavHostTest.kt`, `LeisureFakes.kt` | all | Koin im App-Test |
| P1 | `android/core/ui/src/main/kotlin/…/core/ui/Formatting.kt`, `notification/NotificationIds.kt` | all | `BerlinZone`, Formate, ID-Fenster |
| P1 | `backend/core/src/main/kotlin/de/familyplanner/core/time/Schedule.kt` | all | Prüfregeln, die die App spiegelt |
| P2 | `.claude/PRPs/plans/completed/freizeit-ideen-app.plan.md` | all | Vorgänger, gleiche Konventionen |

## External Documentation

| Topic | Source | Key Takeaway |
|---|---|---|
| Segmented Buttons (M3) | developer.android.com › compose › components › segmented-button | `SingleChoiceSegmentedButtonRow { SegmentedButton(selected, onClick, shape = SegmentedButtonDefaults.itemShape(index, count)) { Text } }`; Material3 ≥ 1.2, im Projekt schon verfügbar (`material3` aus Compose-BOM) |
| DatePicker | developer.android.com › compose › components › datepickers | `selectedDateMillis` ist **UTC-Mitternacht** → mit `ZoneOffset.UTC` umrechnen (Projekt macht das schon, `DueDateDialogs.kt`) |

Keine weitere externe Recherche nötig — alles andere sind bestehende interne Muster.

---

## Patterns to Mirror

### NAMING_CONVENTION
```kotlin
// SOURCE: android/feature/leisure/src/main/kotlin/…/leisure/LeisureNavigation.kt:14-27
/** Hauptbereich „Freizeit“ (ADR-0021): die Ideenliste. */
@Serializable
data object LeisureHomeRoute

@Serializable
data class IdeaDetailRoute(
    val ideaId: String,
)
```
Composables für Routen heißen `…ScreenRoute`/`…Route` im `ui.*`-Paket (z. B. `IdeaDetailScreenRoute`), Route-Klassen im
Wurzelpaket. Use Cases `VerbNounUseCase`, Ports als Interfaces in `domain/Ports.kt`, Remote-Implementierung `Remote…Repository`.

### ERROR_HANDLING
```kotlin
// SOURCE: android/feature/leisure/…/ui/detail/IdeaDetailViewModel.kt:154-191
private fun <T> act(call: suspend () -> ApiResult<T>, onSuccess: (T) -> Unit, onFailure: (AppError) -> Unit) {
    if (_state.value.isBusy) return
    _state.update { it.copy(isBusy = true, error = null, isStale = false, isConfirmingDelete = false) }
    viewModelScope.launch {
        val result = call()
        _state.update { it.copy(isBusy = false) }
        when (result) {
            is ApiResult.Success -> onSuccess(result.data)
            is ApiResult.Failure -> onFailure(result.error)
        }
    }
}
/** Bei Konflikt/Nicht gefunden wird neu geladen. */
private fun fail(error: AppError) {
    if (error is AppError.Conflict || error is AppError.NotFound) refresh()
    _state.update { it.copy(error = error) }
}
```
Validierung vor dem Request als `AppError.Validation("…")` (`validateIdea`), Anzeige über `ErrorText(state.error)`
(`core.ui.components`). Mapper liefern `null` bei unlesbarem Serverwert; `mapAllOrNull` macht daraus einen Serverfehler
statt einer halben Liste.

### LOGGING_PATTERN
```kotlin
// SOURCE: android/feature/leisure/…/data/DataStoreIdeaNoticeStore.kt:13-50
private const val TAG = "DataStoreIdeaNoticeStore"
…
} catch (e: IOException) {
    Log.w(TAG, "Idea notice store not written", e)
}
```
Nur in `data/` loggen (`Log.w` bei IO-/Format-Fehlern, englisch). Domäne/UI loggen nicht.

### REPOSITORY_PATTERN
```kotlin
// SOURCE: android/feature/leisure/…/data/RemoteIdeaRepository.kt:16-50
class RemoteIdeaRepository(private val api: LeisureApi, private val json: Json) : IdeaRepository {
    override suspend fun list(): ApiResult<List<Idea>> =
        apiCall(json, { api.listIdeas() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }
    override suspend fun delete(ideaId: String): ApiResult<Unit> = apiCallNoContent(json) { api.deleteIdea(ideaId) }
    private suspend fun idea(call: suspend () -> Response<IdeaResponse>): ApiResult<Idea> = apiCall(json, call) { it.data?.toDomain() }
}
```
Generierte Signaturen (OpenAPI 0.14.0, `de.familyplanner.api.client`):
`LeisureApi.listActivities()`, `planActivity(ideaId, ActivityInput)`, `rescheduleActivity(activityId, ActivityInput)`,
`cancelActivity(activityId)`; `CalendarApi.listCalendarEntries(from: String, to: String)`, `createCalendarEntry(CalendarEntryInput)`,
`getCalendarEntry(entryId)`, `updateCalendarEntry(entryId, CalendarEntryInput)`, `deleteCalendarEntry(entryId)` (→ `Response<Unit>`).
Datumsfelder sind `String` (`dateLibrary = string`): `LocalDate.parse` / `LocalTime.parse` (`HH:mm`) im Mapper, `toString()`
bzw. `"%02d:%02d"` beim Senden.

### SERVICE_PATTERN (Use Case + Offline)
```kotlin
// SOURCE: android/feature/tasks/…/domain/board/UseCases.kt:11-40
private fun AppError.allowsCachedBoard() = this == AppError.Network || this == AppError.Certificate || this == AppError.Server

class LoadBoardUseCase(private val repository: TaskRepository, private val cache: BoardCache,
                       private val sessions: SessionStore, private val clock: Clock = Clock.system(BerlinZone)) {
    /** Gespeicherter Stand, um ihn vor der Server-Antwort zu zeigen (ADR-0018); ohne Session `null`. */
    suspend fun stored(): BoardSnapshot? { val memberId = sessions.current?.memberId ?: return null; return cache.read(memberId) }
    suspend operator fun invoke(): BoardLoad {
        val memberId = sessions.current?.memberId ?: return BoardLoad.Failed(AppError.Unauthorized)
        return when (val result = repository.board()) {
            is ApiResult.Success -> { val board = BoardSnapshot(result.data, clock.instant()); cache.write(memberId, board); BoardLoad.Fresh(board) }
            is ApiResult.Failure -> {
                val cached = if (result.error.allowsCachedBoard()) cache.read(memberId) else null
                if (cached != null) BoardLoad.Cached(cached, result.error) else BoardLoad.Failed(result.error)
            }
        }
    }
}
```

### BACKGROUND_SYNC (Hinweise)
```kotlin
// SOURCE: android/feature/leisure/…/domain/notice/SyncIdeaNoticesUseCase.kt:25-57
class SyncIdeaNoticesUseCase(private val sessions: SessionStore, private val repository: IdeaRepository, …,
                             private val clock: Clock = Clock.system(BerlinZone)) {
    private val mutex = Mutex()
    suspend operator fun invoke(): IdeaSyncOutcome = mutex.withLock {
        val session = sessions.awaitSession() ?: return@withLock signOut()
        val current = when (val result = repository.list()) {
            is ApiResult.Success -> result.data
            is ApiResult.Failure -> return@withLock if (result.error == AppError.Unauthorized) signOut() else IdeaSyncOutcome.UNREACHABLE
        }
        val previous = store.read(session.memberId)
        ideaNotices(…, previous, current, …).forEach(notifier::announce)
        store.write(session.memberId, IdeaSnapshot(…, clock.instant()))
        IdeaSyncOutcome.SYNCED
    }
}
```
Reine Regel-Funktion (`ideaNotices(...)`), ohne `previous` keine Hinweise (Basislinie ADR-0013 Nr. 5).

### TEST_STRUCTURE
```kotlin
// SOURCE: android/feature/leisure/src/test/…/ui/IdeaScreensTest.kt:40-60
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h2000dp")
class IdeaScreensTest {
    @get:Rule val compose = createComposeRule()
    private fun showList(state: IdeaListUiState) =
        compose.setContent { FamilyPlannerTheme { IdeaListScreen(state, { listEvents += it }, {}, {}) } }
```
ViewModel-Tests mit `MainDispatcherRule` (`core:testing`), Fakes in `fakes/Fakes.kt` (merken `calls`, `failure`,
`listGate: CompletableDeferred` für Rennen), `InMemorySessionStore(parentSession)`. Testnamen beginnen mit der REQ-ID:
`` `REQ-CAL-005 shows only my next entry within seven days`() ``. Feste Uhr: `Clock.fixed(noon, BerlinZone)`;
`noon = 2026-12-12T12:00:00Z` ist ein **Samstag** — für „nächster Samstag“ auch einen Mittwoch testen.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `android/core/ui/src/main/kotlin/de/familyplanner/android/core/ui/schedule/Schedule.kt` | CREATE | `Schedule`, `lastDate`, `touches`, `ScheduleOrder`, `ScheduleDraft`, `validateSchedule`, `nextSaturday` |
| `android/core/ui/src/main/kotlin/…/core/ui/schedule/ScheduleFormat.kt` | CREATE | `formatSchedule`, `formatDayHeader`, `formatShortWeekday` |
| `android/core/ui/src/main/kotlin/…/core/ui/schedule/ScheduleFields.kt` | CREATE | Datum/Ende/Uhrzeit/Teilnehmende-Felder mit Pickern |
| `android/core/ui/src/main/kotlin/…/core/ui/schedule/DatePickers.kt` | CREATE | `pickerMillisToDate`/`dateToPickerMillis`, `DateField`, `TimeField` |
| `android/core/ui/src/main/res/values/strings.xml` | UPDATE | Texte der Schedule-Felder |
| `android/core/ui/src/main/kotlin/…/core/ui/notification/NotificationIds.kt` | UPDATE | `LEISURE_ACTIVITY_BASE = 500_000` + Fenster |
| `android/core/ui/src/test/kotlin/…/core/ui/schedule/ScheduleTest.kt`, `ScheduleFormatTest.kt` | CREATE | Regeln/Format |
| `android/feature/tasks/…/ui/due/DueDateDialogs.kt` | UPDATE | Picker-Umrechnung aus `core:ui` nutzen (DRY) |
| `android/settings.gradle.kts` | UPDATE | `:feature:calendar` |
| `android/feature/calendar/build.gradle.kts`, `src/main/AndroidManifest.xml`, `res/values/strings.xml` | CREATE | Modul |
| `android/feature/calendar/src/main/kotlin/de/familyplanner/android/feature/calendar/CalendarModule.kt`, `CalendarNavigation.kt` | CREATE | Koin, Routen, `CalendarRoute`-Slot |
| `…/calendar/domain/Models.kt`, `Ports.kt`, `CalendarRules.kt`, `Validation.kt`, `UseCases.kt`, `CalendarLimits.kt` | CREATE | Domäne |
| `…/calendar/data/RemoteCalendarRepository.kt`, `CalendarMappers.kt`, `RemoteMemberDirectory.kt`, `DataStoreCalendarCache.kt`, `StoredCalendar.kt`, `CalendarCacheSerializer.kt` | CREATE | Daten, Offline-Stand |
| `…/calendar/ui/list/CalendarScreen.kt`, `CalendarViewModel.kt`, `EntryRows.kt`, `MonthGrid.kt` | CREATE | Liste/Monat |
| `…/calendar/ui/entry/EntryDetailScreen.kt`, `EntryDetailViewModel.kt` | CREATE | Eintrag ansehen/löschen |
| `…/calendar/ui/edit/EntryEditScreen.kt`, `EntryEditViewModel.kt` | CREATE | Freier Termin anlegen/ändern |
| `…/calendar/ui/today/TodayNextCard.kt`, `TodayNextViewModel.kt` | CREATE | „Als Nächstes“ |
| `android/feature/calendar/src/test/…` (`ScheduleRulesTest` → `CalendarRulesTest`, `ValidationTest`, `UseCasesTest`, `RemoteCalendarRepositoryTest`, `DataStoreCalendarCacheTest`, `ViewModelsTest`, `CalendarScreensTest`, `CalendarModuleTest`, `fakes/Fakes.kt`) | CREATE | Tests |
| `android/feature/leisure/…/LeisureNavigation.kt` | UPDATE | `ActivityEditRoute`, `leisureGraph(navController, calendarContent)` |
| `android/feature/leisure/…/LeisureOpenRequests.kt` | UPDATE | Wunsch trägt `LeisureSection` |
| `android/feature/leisure/…/LeisureSections.kt` | CREATE | Gewählter Reiter (Koin-`single`) |
| `android/feature/leisure/…/ui/home/LeisureHome.kt` | CREATE | Umschalter + Slot |
| `android/feature/leisure/…/domain/activity/Models.kt`, `Ports.kt`, `UseCases.kt` | CREATE | Aktivitäten |
| `android/feature/leisure/…/domain/activity/notice/ActivityNotice.kt`, `ActivityNoticeRules.kt`, `SyncActivityNoticesUseCase.kt` | CREATE | Hinweise REQ-LEIS-011 |
| `android/feature/leisure/…/data/RemoteActivityRepository.kt`, `ActivityMappers.kt`, `DataStoreActivityNoticeStore.kt`, `StoredActivityNotices.kt`, `ActivityNoticeStoreSerializer.kt`, `AndroidActivityNotifier.kt` | CREATE | Daten/Notifier |
| `android/feature/leisure/…/data/WorkManagerLeisureSync.kt` | UPDATE | Worker gleicht auch Aktivitäten ab |
| `android/feature/leisure/…/domain/Models.kt`, `domain/UseCases.kt` | UPDATE | `IdeaBoard.nextActivities`, `IdeaDetail.activities` |
| `android/feature/leisure/…/ui/list/IdeaRows.kt`, `IdeaListScreen.kt` | UPDATE | Nächster Termin in der Zeile; Überschrift wandert in `LeisureHome` |
| `android/feature/leisure/…/ui/detail/IdeaDetailScreen.kt`, `IdeaDetailViewModel.kt`, `ActivitySection.kt` (neu) | UPDATE/CREATE | Termine, Einplanen, Absagen |
| `android/feature/leisure/…/ui/activity/ActivityEditScreen.kt`, `ActivityEditViewModel.kt` | CREATE | Einplanen/Verschieben |
| `android/feature/leisure/…/LeisureModule.kt`, `res/values/strings.xml` | UPDATE | Verdrahtung, Texte |
| `android/feature/leisure/src/test/…` (`ActivityRulesTest`, `ActivityUseCasesTest`, `ActivityNoticeRulesTest`, `SyncActivityNoticesUseCaseTest`, `RemoteActivityRepositoryTest`, `DataStoreActivityNoticeStoreTest`, `ActivityEditViewModelTest`, `ActivityScreensTest`; Erweiterung `ViewModelsTest`, `IdeaScreensTest`, `LeisureModuleTest`, `fakes/Fakes.kt`) | CREATE/UPDATE | Tests |
| `android/app/build.gradle.kts` | UPDATE | Abhängigkeit + Kover `:feature:calendar` |
| `android/app/src/main/kotlin/…/app/AppNavHost.kt`, `CalendarTargets.kt` (neu), `FamilyPlannerApp.kt`, `MainActivity.kt` | UPDATE/CREATE | Slot, Ziel-Zuordnung, „Heute“-Karte |
| `android/app/src/test/…/AppNavHostTest.kt`, `LeisureFakes.kt`, `CalendarFakes.kt` (neu), `CalendarTargetsTest.kt` (neu) | UPDATE/CREATE | App-Tests |
| `docs/03-design/calendar.md`, `docs/03-design/leisure.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/leisure.prd.md`, `android/README.md` | UPDATE | Doku |

## NOT Building

- Keine API-/Backend-Änderung (OpenAPI bleibt 0.14.0).
- Tagebuch, „erledigt“ markieren, `DONE` (Phase 3).
- Hinweise zu freien Terminen; Erinnerungen vor einem Termin (Alarme); Wochenansicht mit Zeitraster; wiederkehrende Termine;
  Kinder legen Termine an; Kalender-Sync (PRD „Later“/„Won't“).
- Vergangene Monate in der Monatsübersicht (Nutzerentscheidung).
- Offline-Stand für Ideen und Aktivitäten an der Idee (nur der Kalender ist offline lesbar, REQ-CAL-004).
- Ändern eines Leisure-Eintrags im Kalender (nur Rücksprung zur Idee, REQ-CAL-002).
- Gemeinsame `MemberDirectory` in `core:data` — `calendar` bekommt eine eigene kleine Kopie (zweite Nutzung; erst bei
  dritter Verwendung herausziehen).
- Anzeige abgesagter Termine an der Idee oder im Kalender (abgesagt = verschwindet, REQ-LEIS-011).

---

## Step-by-Step Tasks

Reihenfolge so, dass nach jedem Task `./gradlew testDebugUnitTest` grün ist. TDD: je Task erst Tests (RED), dann Code.

### Task 1: Termin-Bausteine in `core:ui` (Domäne)
- **ACTION**: `core/ui/…/schedule/Schedule.kt`, `ScheduleFormat.kt` + Tests.
- **IMPLEMENT**:
  ```kotlin
  /** Lokale Daten in Europe/Berlin; ohne [startTime] ganztägig (ADR-0022, Backend `core.time.Schedule`). */
  data class Schedule(val startDate: LocalDate, val startTime: LocalTime?, val endDate: LocalDate?, val endTime: LocalTime?) {
      val lastDate: LocalDate get() = endDate ?: startDate
      val isAllDay: Boolean get() = startTime == null
      fun touches(day: LocalDate): Boolean = !startDate.isAfter(day) && !lastDate.isBefore(day)
      fun isUpcoming(today: LocalDate): Boolean = !lastDate.isBefore(today)
  }
  /** Wie Backend: Startdatum, ganztägig zuerst, dann Startzeit. */
  val ScheduleOrder: Comparator<Schedule> = compareBy<Schedule> { it.startDate }.thenBy(nullsFirst()) { it.startTime }

  /** Formularstand; Schalter statt null, damit ein abgewählter Wert beim Wiedereinschalten erhalten bleibt. */
  data class ScheduleDraft(
      val startDate: LocalDate, val hasEndDate: Boolean = false, val endDate: LocalDate = startDate,
      val hasStartTime: Boolean = false, val startTime: LocalTime = DEFAULT_START, val hasEndTime: Boolean = false,
      val endTime: LocalTime = DEFAULT_END, val participantIds: List<String> = emptyList(),
  ) {
      /** Wie Backend: Enddatum == Startdatum → eintägig; Endzeit nur mit Startzeit. */
      fun toSchedule(): Schedule = …
      companion object { fun of(schedule: Schedule, participantIds: List<String>): ScheduleDraft = … }
  }
  /** `null` = gültig; Texte wie Backend (`Schedule.kt`). */
  fun validateSchedule(draft: ScheduleDraft): AppError.Validation? = when {
      draft.hasEndDate && draft.endDate < draft.startDate -> AppError.Validation("Das Enddatum liegt vor dem Startdatum")
      draft.hasEndTime && !draft.hasStartTime -> AppError.Validation("Eine Endzeit braucht eine Startzeit")
      draft.hasEndTime && !draft.isSeveralDays && draft.endTime <= draft.startTime -> AppError.Validation("Die Endzeit liegt nicht nach der Startzeit")
      draft.participantIds.size !in 1..PARTICIPANTS_MAX -> AppError.Validation("Mindestens eine Person muss teilnehmen")
      else -> null
  }
  /** Heute, wenn heute Samstag ist, sonst der nächste Samstag (Vorbelegung Einplanen). */
  fun nextSaturday(today: LocalDate): LocalDate = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
  ```
  Konstanten `ScheduleLimits.PARTICIPANTS_MAX = 20`, `DEFAULT_START = 14:00`, `DEFAULT_END = 16:00`.
  `ScheduleFormat.kt`: `formatDayHeader(date)` → „Sa. 19.12.“ (`EE dd.MM.`, `Locale.GERMANY`),
  `formatScheduleTime(schedule)` → „14:00“, „14:00–16:00“, „ganztägig“; `formatSchedule(schedule)` → „Sa. 19.12. 14:00“,
  „Sa. 19.12.–So. 20.12.“, „Sa. 19.12. 14:00 – So. 20.12. 16:00“; `formatShortWeekday(date)` → „Sa.“ (für „Als Nächstes“).
  Den Text „ganztägig“ als Konstante im Format-Code, nicht als Resource — Formatfunktionen sind pure Kotlin (testbar ohne Context),
  Muster `Formatting.kt`.
- **MIRROR**: `core/ui/…/Formatting.kt` (Formatter als `private val`), Backend `Schedule.kt` (Regeln/Texte), `validateIdea`.
- **IMPORTS**: `java.time.*`, `java.time.temporal.TemporalAdjusters`, `de.familyplanner.android.core.data.AppError`.
- **GOTCHA**: `EE` liefert im deutschen Locale „Sa.“ mit Punkt — Test auf exakte Strings. Keine `Instant`-Umrechnung
  (ADR-0022 Nr. 5). `ScheduleDraft.toSchedule()` muss `endDate == startDate` zu `null` machen, sonst vergleicht der
  Hinweis-Abgleich falsch.
- **VALIDATE**: `ScheduleTest` (`REQ-LEIS-010 end date before start date is rejected`, Endzeit ohne Startzeit, Endzeit ≤ Startzeit
  eintägig abgelehnt / mehrtägig erlaubt, 0 Teilnehmende, `nextSaturday` für Sa/Mi/So, `touches` an Monatsgrenze und
  Jahreswechsel 31.12.–01.01.), `ScheduleFormatTest`.

### Task 2: Termin-Felder in `core:ui` (Compose)
- **ACTION**: `schedule/DatePickers.kt`, `schedule/ScheduleFields.kt`, Strings; `DueDateDialogs.kt` auf die neuen Helfer umstellen.
- **IMPLEMENT**:
  - `pickerMillisToDate`/`dateToPickerMillis` (aus `DueDateDialogs.kt` verschieben, `public`), `DateField(label, date, onChange, enabled)`
    (OutlinedButton „Datum: Sa. 19.12.“ → `DatePickerDialog`, **alle** Daten wählbar — Einplanen in der Vergangenheit ist
    erlaubt, Decisions Log), `TimeField(label, time, onChange, enabled)` (`TimePicker`, `is24Hour = true`).
  - `ScheduleFields(draft: ScheduleDraft, members: List<Pair<String, String>>, onChange: (ScheduleDraft) -> Unit, enabled: Boolean)`:
    Datum; Switch „Mehrtägig“ → Bis-Datum; Switch „Uhrzeit“ → Startzeit; darunter Switch „Endzeit“ → Endzeit;
    Teilnehmende als `FilterChip` je Mitglied (Reihenfolge der Mitgliederliste) plus Knopf „Alle“.
  - Strings in `core/ui/src/main/res/values/strings.xml`: `schedule_date`, `schedule_end_date`, `schedule_several_days`,
    `schedule_time`, `schedule_start_time`, `schedule_end_time`, `schedule_has_end_time`, `schedule_participants`, `schedule_all`.
- **MIRROR**: `DueDateDialogs.kt` (Picker, `rememberSaveable` für offenen Dialog), `UiR.string.action_cancel`/`action_confirm`.
- **GOTCHA**: Picker liefert UTC-Mitternacht. Der Composable bekommt `members` als Liste (nicht Map), damit die Reihenfolge
  der Mitgliederliste gilt. `onChange` gibt immer einen neuen `ScheduleDraft` (`copy`), keine Mutation.
- **VALIDATE**: `ScheduleFieldsTest` (Robolectric): Schalter „Uhrzeit“ blendet Zeitfeld ein; Tipp auf Chip ändert
  `participantIds`; „Alle“ wählt alle. Tasks-Tests bleiben grün.

### Task 3: Modul `feature:calendar` anlegen
- **ACTION**: `settings.gradle.kts` (`":feature:calendar"`), `feature/calendar/build.gradle.kts` (Kopie von leisure **ohne**
  `work.runtime`), `AndroidManifest.xml` (leer `<manifest/>`), `strings.xml`, `android/app/build.gradle.kts`
  (`implementation(project(":feature:calendar"))`, `kover(project(":feature:calendar"))`).
- **MIRROR**: `feature/leisure/build.gradle.kts`, Task 1 des 1b-Plans.
- **VALIDATE**: `./gradlew :feature:calendar:assembleDebug`.

### Task 4: Kalender-Domäne
- **ACTION**: `domain/Models.kt`, `CalendarLimits.kt`, `Ports.kt`, `CalendarRules.kt`, `Validation.kt`.
- **IMPLEMENT**:
  ```kotlin
  /** Herkunft aus einem anderen Modul (ADR-0022); der Kalender deutet die Werte nicht. */
  data class EntryOrigin(val source: String, val sourceId: String, val targetType: String, val targetId: String)
  data class CalendarEntry(val id: String, val title: String, val emoji: String, val note: String?, val schedule: Schedule,
                           val participantIds: List<String>, val origin: EntryOrigin?) { val isFree: Boolean get() = origin == null }
  /** Abgerufener Zeitraum, beide Enden inklusive. */
  data class CalendarWindow(val from: LocalDate, val to: LocalDate)
  data class CalendarSnapshot(val window: CalendarWindow, val entries: List<CalendarEntry>, val syncedAt: Instant)
  sealed interface CalendarLoad { data class Fresh(val snapshot: CalendarSnapshot) : CalendarLoad
      data class Cached(val snapshot: CalendarSnapshot, val error: AppError) : CalendarLoad
      data class Failed(val error: AppError) : CalendarLoad }
  data class EntryDraft(val entryId: String? = null, val title: String = "", val emoji: String = "", val note: String = "", val schedule: ScheduleDraft)
  ```
  Regeln (pure, `CalendarRules.kt`):
  - `calendarWindow(today)`: `from = today.withDayOfMonth(1)`, `to = from.plusMonths(WINDOW_MONTHS).minusDays(1)`.
  - `upcoming(entries, today)`: `schedule.isUpcoming(today)`, sortiert nach `ScheduleOrder`, dann Titel, dann `id` (wie Backend).
  - `groupByStartDay(entries, today)`: `List<Pair<LocalDate, List<CalendarEntry>>>`; ein vor heute begonnener mehrtägiger
    Eintrag steht unter **heute**.
  - `entriesOn(entries, day)`, `markedDays(entries, month: YearMonth): Set<LocalDate>`.
  - `nextForMember(entries, memberId, today)`: erster in `upcoming` mit `memberId in participantIds` und
    `startDate ≤ today + 6` (läuft er schon, zählt er auch); sonst `null`.
  - `months(window): List<YearMonth>`.
  Ports: `CalendarRepository` (`list(window)`, `get(id)`, `create(draft)`, `update(id, draft)`, `delete(id)`),
  `CalendarCache` (`read(memberId)`, `write(memberId, snapshot)`, `clear()`), `MemberDirectory` (`members(): ApiResult<List<Pair<String,String>>>`).
  `validateEntry(draft)`: Titel 1–40, Symbol ≤ 16 (leer erlaubt → Server setzt 📅), Notiz ≤ 500, dann `validateSchedule`.
  `CalendarLimits`: `TITLE_MAX = 40`, `EMOJI_MAX = 16`, `NOTE_MAX = 500`, `WINDOW_MONTHS = 12L`, `NEXT_DAYS = 7L`,
  `TARGET_LEISURE_IDEA = "leisure.idea"` **nicht** hier (der Kalender deutet `targetType` nicht — Zuordnung in `app`, Task 14).
- **MIRROR**: `leisure/domain/Models.kt`, `Validation.kt`, `IdeaRules.kt`.
- **GOTCHA**: Fenster immer ≤ 366 Tage inklusive (Backend: `DAYS.between(from, to) >= 366` → 400): `from + 12 Monate − 1 Tag`
  erfüllt das auch über einen 29.02. — Test mit `today = 2027-12-15` (Fenster bis 2028-11-30).
- **VALIDATE**: `CalendarRulesTest`: `REQ-CAL-001 lists upcoming entries grouped by day, all-day first`,
  `REQ-CAL-001 marks every day of a multi-day entry in the month`, Monatsgrenze/Jahreswechsel,
  `REQ-CAL-005 shows only my next entry within seven days` (eigener am Tag +6 ja, +7 nein, fremder nie, laufender mehrtägiger ja),
  Fenster-Länge; `ValidationTest`.

### Task 5: Kalender-Daten (Remote, Mapper, Mitglieder)
- **ACTION**: `data/RemoteCalendarRepository.kt`, `CalendarMappers.kt`, `RemoteMemberDirectory.kt`, `Parsing.kt` (Datum/Zeit).
- **IMPLEMENT**: `ApiCalendarEntry.toDomain(): CalendarEntry?` (`LocalDate.parse`, `LocalTime.parse`; unlesbar → `null`),
  Liste per `mapAllOrNull`; `EntryDraft.toInput()` → `CalendarEntryInput(title, emoji.ifEmpty { null }, note.ifEmpty { null },
  startDate.toString(), startTime?.let(::formatApiTime), endDate?.toString(), endTime?…, participantIds)`;
  `formatApiTime(t) = "%02d:%02d".format(t.hour, t.minute)`. `RemoteMemberDirectory.members()` = `api.listMembers()` → `id to name` in Server-Reihenfolge.
- **MIRROR**: `leisure/data/RemoteIdeaRepository.kt`, `IdeaMappers.kt`, `Parsing.kt` (`mapAllOrNull`, Import-Alias `as ApiCalendarEntry`).
- **GOTCHA**: `LocalTime.toString()` liefert „14:00“, aber „14:00:30“ bei Sekunden — deshalb eigenes Format. `deleteCalendarEntry`
  liefert `Response<Unit>` → `apiCallNoContent`.
- **VALIDATE**: `RemoteCalendarRepositoryTest` (MockWebServer, Muster `RemoteIdeaRepositoryTest`): Query `from=2026-12-01&to=2027-11-30`;
  Eintrag mit `origin`; 409 beim Ändern eines Leisure-Eintrags → `AppError.Conflict`; unlesbares Datum → Serverfehler.

### Task 6: Offline-Stand des Kalenders (REQ-CAL-004)
- **ACTION**: `data/StoredCalendar.kt`, `CalendarCacheSerializer.kt`, `DataStoreCalendarCache.kt`; `domain/UseCases.kt`
  (`LoadCalendarUseCase`, `LoadEntryUseCase`, `SaveEntryUseCase`, `DeleteEntryUseCase`).
- **IMPLEMENT**:
  - `StoredCalendar(version = 1, memberId?, syncedAtMillis, fromDate?, toDate?, entries: List<StoredEntry>)` (Daten als ISO-Strings).
  - `LoadCalendarUseCase(repository, cache, sessions, clock)`: `stored()` und `invoke()` exakt wie `LoadBoardUseCase`; Fenster aus
    `calendarWindow(LocalDate.now(clock))`; `allowsCachedCalendar()` = Network/Certificate/Server.
  - `SaveEntryUseCase`: validieren, trimmen, `create`/`update`; `DeleteEntryUseCase`. Kein Cache-Nachführen nötig: Liste lädt beim
    Zurückkehren neu (ON_RESUME); ADR-0018 Nr. 4 („gelöscht taucht kurz auf“) wird durch Entfernen aus dem Cache bei
    erfolgreichem Löschen trotzdem bedient: `cache.update(memberId) { it.withoutEntry(id) }` (Port um `update` wie `BoardCache` erweitern).
- **MIRROR**: `tasks/data/DataStoreBoardCache.kt`, `StoredBoard.kt`, `BoardCacheSerializer.kt`, `LoadBoardUseCase`.
- **GOTCHA**: Genau eine DataStore-Instanz je Datei (Koin-`single`). Besitzerwechsel: fremder Stand gilt als leer. Bei
  `AppError.Unauthorized` keinen Stand zeigen.
- **VALIDATE**: `DataStoreCalendarCacheTest` (Muster `DataStoreIdeaNoticeStoreTest`, inkl. „unlesbar → leer“, fremder Besitzer),
  `UseCasesTest`: `REQ-CAL-004 shows the stored calendar when the server is unreachable`, `REQ-CAL-004 does not show stored
  calendar of another member`, Fresh schreibt Cache, Validation ohne Request, Löschen entfernt aus Cache.

### Task 7: Kalender-Bildschirm (Liste | Monat)
- **ACTION**: `ui/list/CalendarViewModel.kt`, `CalendarScreen.kt`, `EntryRows.kt`, `MonthGrid.kt`.
- **IMPLEMENT**:
  ```kotlin
  enum class CalendarMode { LIST, MONTH }
  data class CalendarUiState(
      val snapshot: CalendarSnapshot? = null, val names: List<Pair<String, String>> = emptyList(),
      val isParent: Boolean = false, val mode: CalendarMode = CalendarMode.LIST, val month: YearMonth? = null,
      val selectedDay: LocalDate? = null, val today: LocalDate? = null, val isLoading: Boolean = true,
      val isOffline: Boolean = false, val isRefreshingStored: Boolean = false, val error: AppError? = null,
  ) { val canAct: Boolean get() = isParent && !isOffline && !isRefreshingStored }
  sealed interface CalendarEvent { Refresh; SetMode(mode); ShowMonth(month); SelectDay(day) }
  ```
  `load()` wie `BoardViewModel.load()` (Stored zuerst, dann Fresh/Cached/Failed); Mitgliedernamen parallel, Fehler → leer.
  Screen: `PullToRefreshBox`; oben `SingleChoiceSegmentedButtonRow` *Liste | Monat*; Eltern-Knopf „Termin eintragen“
  (nur `canAct`); Offline-Zeile `calendar_offline` „Offline – Stand vom %1$s“ (`formatDateTime(syncedAt)`).
  Liste: `groupByStartDay` → Kopf `formatDayHeader`, `EntryRow(entry, names, onOpen)`: „🧗 Kletterhalle“, darunter
  `formatScheduleTime` (+ „bis So. 20.12.“ bei mehrtägig) und Teilnehmende („Alle“, wenn alle Mitglieder; unbekannt → „Jemand“).
  Leer: „Keine Termine in den nächsten Monaten“. Monat: Kopf mit ‹ › (nur innerhalb `months(window)`), Wochentagszeile Mo–So,
  `LazyVerticalGrid`-frei als `Column` aus `Row`s (max. 6 Wochen; nicht in `LazyColumn` schachteln), Tag mit Eintrag fett + Punkt,
  heute umrandet, Tipp → `SelectDay`; darunter `entriesOn(selectedDay)` als `EntryRow`s.
  Öffnen: `onOpenEntry(entry: CalendarEntry)` an den Aufrufer (Slot), der entscheidet (Task 14).
- **MIRROR**: `BoardViewModel` (Stored/Offline), `IdeaListScreen` (PullToRefresh, LazyColumn mit Keys), `IdeaRows` (Zeilen).
- **GOTCHA**: `today` aus `Clock` im ViewModel (testbar), nicht `LocalDate.now()` im Composable. Monat beim ersten Laden =
  Monat von heute, `selectedDay` = heute. Zellen brauchen `contentDescription` „19. Dezember, 2 Termine“ (Barrierefreiheit,
  Tests finden sie darüber). detekt `TooManyFunctions` (15/Datei): Grid und Zeilen in eigene Dateien.
- **VALIDATE**: `ViewModelsTest`: `REQ-CAL-004 shows stored calendar before the server answers`, offline-Flag + kein Anlegen,
  Fehler ohne Stand. `CalendarScreensTest` (Robolectric, `w400dp-h2000dp`): `REQ-CAL-001 list shows date, time or all day,
  title, emoji and participants`, `REQ-CAL-001 month marks days and tapping a day shows its entries`,
  `REQ-CAL-002 child sees no add button`, Offline-Hinweis mit Zeitpunkt.

### Task 8: Eintrag ansehen, anlegen, ändern, löschen (REQ-CAL-002)
- **ACTION**: `ui/entry/EntryDetailScreen.kt` + `EntryDetailViewModel.kt`, `ui/edit/EntryEditScreen.kt` + `EntryEditViewModel.kt`.
- **IMPLEMENT**: Detail (alle Rollen): Symbol/Titel, `formatSchedule`, Teilnehmende, Notiz. Eltern und `entry.isFree`:
  „Ändern“, „Löschen“ (`ConfirmDialog`). Eintrag mit `origin` (unbekannter Typ): Text „Dieser Termin wird an seiner Quelle
  geändert“ statt Knöpfen. Formular: Titel (≤ 40, Zähler), Symbol (≤ 16, Hinweis „leer = 📅“), Notiz (≤ 500), `ScheduleFields`;
  neu: Vorbelegung `ScheduleDraft(startDate = today, participantIds = alle)`. Speichern → `onDone`. 409 → Meldung des Servers
  (Leisure-Eintrag) und zurück. 404 → „Termin nicht mehr vorhanden“, zurück.
- **MIRROR**: `IdeaDetailViewModel`/`IdeaDetailScreen` (`act`, `isDeleted` → `onDone`), `IdeaEditViewModel`/`IdeaEditScreen`
  (Feldkappung `takeWhole`, Zähler).
- **GOTCHA**: Kappen mit `takeWhole` (Emoji nicht zerschneiden) — Funktion liegt in `leisure/domain/Text.kt`; für `calendar` eine
  eigene Kopie in `calendar/domain/Text.kt` **oder** nach `core:ui` verschieben. Entscheidung: nach `core:ui` (`core.ui.TextLimits.kt`)
  verschieben und `leisure` umstellen (gleicher Schritt, dritte Nutzung naheliegend).
- **VALIDATE**: `ViewModelsTest`: `REQ-CAL-002 parent creates a free all-day entry`, Ändern, Löschen,
  `REQ-CAL-002 source entry cannot be edited in the calendar` (keine Knöpfe; 409-Fall), Validierungsfehler ohne Request;
  `CalendarScreensTest`: Kind sieht im Detail keine Knöpfe.

### Task 9: „Als Nächstes“ auf „Heute“ (REQ-CAL-005)
- **ACTION**: `ui/today/TodayNextViewModel.kt`, `TodayNextCard.kt`.
- **IMPLEMENT**: ViewModel lädt über `LoadCalendarUseCase` (zuerst `stored()`, dann frisch; Cached zählt — die Karte zeigt
  auch offline), `next = nextForMember(entries, memberId, today)`. Karte nur, wenn `next != null`: `Card(onClick = onOpen)`
  mit Titel „Als Nächstes“ und Zeile „Sa. 🧗 Kletterhalle“ + Zeit („14:00“/„ganztägig“); heute → „Heute“, morgen → „Morgen“
  statt Wochentag. Laden/Fehler/kein Treffer → **nichts** rendern (kein leerer Platz).
  `TodayNextRoute(onOpen: () -> Unit)` mit `LifecycleEventEffect(ON_RESUME)` → Refresh.
- **MIRROR**: `TodayTasksCard.kt`/`TodayTasksViewModel.kt`.
- **VALIDATE**: `ViewModelsTest`: `REQ-CAL-005 shows next own entry within seven days`, `REQ-CAL-005 shows no card without
  entry in seven days`, offline gespeicherter Stand. `CalendarScreensTest`: Karte zeigt „Als Nächstes“ + „Sa. 🧗 Kletterhalle“;
  ohne Eintrag kein Knoten „Als Nächstes“.

### Task 10: Kalender-Navigation und Koin
- **ACTION**: `CalendarNavigation.kt`, `CalendarModule.kt`.
- **IMPLEMENT**:
  ```kotlin
  @Serializable data class CalendarEntryRoute(val entryId: String)
  /** [entryId] `null` = neuer freier Termin. */
  @Serializable data class CalendarEntryEditRoute(val entryId: String? = null)
  /** Inhalt für den Reiter „Kalender“ in „Freizeit“ (ADR-0021 Nr. 3); [onOpenSource] erhält Einträge mit Herkunft. */
  @Composable fun CalendarRoute(navController: NavHostController, onOpenSource: (EntryOrigin) -> Boolean)
  fun NavGraphBuilder.calendarGraph(navController: NavHostController, onOpenSource: (EntryOrigin) -> Boolean)
  ```
  `CalendarRoute`: Tipp auf Eintrag → `if (entry.origin == null || !onOpenSource(entry.origin)) navigate(CalendarEntryRoute(entry.id))`
  (unbekannte Quelle → Detail lesend). Koin: `CalendarApi`, `CalendarRepository`, `MemberDirectory`, `CalendarCache` (DataStore
  `calendar_cache.json`), Use Cases `factory`, ViewModels inkl. `TodayNextViewModel`.
- **MIRROR**: `LeisureNavigation.kt`, `LeisureModule.kt`.
- **GOTCHA**: `onOpenSource` liefert `Boolean` („übernommen?“), damit der Kalender `targetType` nicht kennen muss.
- **VALIDATE**: `CalendarModuleTest` (Muster `LeisureModuleTest`, Override für `CalendarCache`).

### Task 11: Aktivitäten in `leisure` – Domäne, Daten, Use Cases
- **ACTION**: `domain/activity/Models.kt`, `Ports.kt`, `UseCases.kt`; `data/RemoteActivityRepository.kt`, `ActivityMappers.kt`;
  `domain/Models.kt`/`domain/UseCases.kt` erweitern.
- **IMPLEMENT**:
  ```kotlin
  enum class ActivityStatus { PLANNED, CANCELLED }
  data class Activity(val id: String, val ideaId: String, val ideaTitle: String, val ideaEmoji: String,
                      val schedule: Schedule, val participantIds: List<String>, val status: ActivityStatus)
  interface ActivityRepository { suspend fun list(): ApiResult<List<Activity>>
      suspend fun plan(ideaId: String, draft: ScheduleDraft): ApiResult<Activity>
      suspend fun reschedule(activityId: String, draft: ScheduleDraft): ApiResult<Activity>
      suspend fun cancel(activityId: String): ApiResult<Activity> }
  ```
  `IdeaBoard` + `nextActivities: Map<String, Activity>` (je Idee der früheste `PLANNED` nach `ScheduleOrder`);
  `IdeaDetail` + `activities: List<Activity>` (`PLANNED` dieser Idee, sortiert). Namen bleiben `Map`; für das Formular
  lädt `ActivityEditViewModel` die Mitgliederliste selbst — dafür bekommt `MemberDirectory` die Methode
  `members(): ApiResult<List<Pair<String, String>>>` (Reihenfolge des Servers), `names()` bleibt als `members().map { it.toMap() }`.
  `LoadIdeaBoardUseCase`/`LoadIdeaUseCase`: `activities.list()` parallel per `async`; Fehler → leere Liste.
  Use Cases: `PlanActivityUseCase`, `RescheduleActivityUseCase`, `CancelActivityUseCase` — validieren (`validateSchedule`),
  Request, bei Erfolg `noticeStore.recordOwn(memberId, activity)` (Task 12) — so meldet das eigene Handy die eigene Änderung nicht.
  Bündel `ActivityActions(plan, reschedule, cancel)` gegen `LongParameterList`.
  `initialDraft(idea, today, allMemberIds)`: `nextSaturday(today)`, bei `IdeaDuration.WEEKEND` `hasEndDate = true`,
  `endDate = start + 1`, alle Mitglieder.
- **MIRROR**: `RemoteIdeaRepository`, `IdeaMappers` (`as ApiActivity`), `SaveIdeaUseCase`, `IdeaActions`.
- **GOTCHA**: `ActivityInput.participantIds` 1–20; `endDate == startDate` nicht senden (`toSchedule()` normalisiert). Konflikt
  409 bei abgesagtem/nicht freigegebenem → Meldung + Neuladen (`fail`).
- **VALIDATE**: `ActivityRulesTest` (`nextActivities` ignoriert `CANCELLED`, früheste zuerst; `initialDraft` Sa/Wochenende),
  `ActivityUseCasesTest` (`REQ-LEIS-010 parent plans idea for saturday 14:00 with everyone`, Validierung ohne Request,
  `REQ-LEIS-011 cancel records own change`), `RemoteActivityRepositoryTest`, `UseCasesTest`-Erweiterung (Aktivitäten-Fehler
  lässt Ideen stehen, `REQ-LEIS-004 idea shows its next planned date`).

### Task 12: Hinweise zu Aktivitäten (REQ-LEIS-011)
- **ACTION**: `domain/activity/notice/ActivityNotice.kt`, `ActivityNoticeRules.kt`, `SyncActivityNoticesUseCase.kt`;
  `data/StoredActivityNotices.kt`, `ActivityNoticeStoreSerializer.kt`, `DataStoreActivityNoticeStore.kt`, `AndroidActivityNotifier.kt`;
  `WorkManagerLeisureSync.kt`; `NotificationIds.kt`.
- **IMPLEMENT**:
  ```kotlin
  /** Was dieses Gerät über einen Termin weiß, an dem ich teilnehme (ADR-0013). */
  data class KnownActivity(val ideaTitle: String, val ideaEmoji: String, val schedule: Schedule, val isParticipant: Boolean)
  data class ActivitySnapshot(val activities: Map<String, KnownActivity>)   // nur PLANNED
  sealed interface ActivityNotice { val activityId: String
      data class Planned(…, val label: String, val schedule: Schedule) ; data class Rescheduled(…, val schedule: Schedule)
      data class Cancelled(…) ; data class Removed(…) }
  /** Ohne [previous] keine Hinweise (Basislinie). */
  fun activityNotices(memberId: String, previous: ActivitySnapshot?, current: List<Activity>, today: LocalDate): List<ActivityNotice>
  ```
  Regeln je `PLANNED`-Aktivität `a` mit `me = memberId in a.participantIds`, `known = previous[a.id]`:
  `known == null && me` → `Planned`; `known != null && known.isParticipant && !me` → `Removed`;
  `known != null && !known.isParticipant && me` → `Planned`; `me && known.schedule != a.schedule` → `Rescheduled`.
  `CANCELLED`, `known?.isParticipant == true` → `Cancelled`. Bekannt, fehlt in `current`, `known.isParticipant`,
  `known.schedule.isUpcoming(today)` → `Cancelled`; sonst still. Neuer Stand: alle `PLANNED` (auch ohne mich, damit
  „hinzugefügt“ erkannt wird).
  `SyncActivityNoticesUseCase` = Kopie von `SyncIdeaNoticesUseCase` (eigener Mutex, Store `leisure_activity_notices.json`).
  `ActivityNoticeStore.recordOwn(memberId, activity)`: ändert den Stand atomar (`PLANNED` → eintragen/ersetzen, `CANCELLED`
  → entfernen); ohne Stand nichts (Basislinie bleibt). Notifier: Kanal `leisure`, ID `LEISURE_ACTIVITY_BASE + (id.hashCode() and WINDOW_MASK)`,
  Texte `leisure_activity_planned` „Eingeplant: %1$s“ / Text `formatSchedule`, `…_rescheduled` „Verschoben: %1$s“,
  `…_cancelled` „Abgesagt: %1$s“, `…_removed` „Du bist nicht mehr dabei: %1$s“; Tipp → `EXTRA_OPEN_LEISURE` +
  `EXTRA_LEISURE_SECTION = "CALENDAR"`. Worker: erst `SyncIdeaNoticesUseCase`, dann `SyncActivityNoticesUseCase`.
  `NotificationIds`: `LEISURE_ACTIVITY_BASE = 500_000` in `occupied`.
- **MIRROR**: `IdeaNoticeRules.kt`, `SyncIdeaNoticesUseCase.kt`, `DataStoreIdeaNoticeStore.kt`, `StoredIdeaNotices.kt`,
  `IdeaNoticeStoreSerializer.kt`, `AndroidIdeaNotifier.kt`.
- **GOTCHA**: Eltern ohne Teilnahme bekommen nichts. Das Gerät des Handelnden: `recordOwn` **nach** Erfolg, sonst meldet
  ein gleichzeitiger Abgleich die eigene Änderung — Restrisiko (Abgleich liest zwischen Server-Antwort und `recordOwn`)
  im Moduldesign notieren, Folge nur eine überflüssige Meldung. Abmelden leert den Store (wie Ideen). Snapshot speichert
  `Schedule` als ISO-Strings. Test `NotificationIdsTest` (falls vorhanden) prüft Überlappung.
- **VALIDATE**: `ActivityNoticeRulesTest`: `REQ-LEIS-011 participant is told about a planned activity`, verschoben, abgesagt,
  verschwunden + kommend → abgesagt, verschwunden + vergangen → nichts, aus Teilnehmenden entfernt → `Removed`,
  nicht Teilnehmender → nichts, `previous = null` → nichts. `SyncActivityNoticesUseCaseTest` (unerreichbar → Stand bleibt;
  abgemeldet → Store leer; `recordOwn` + Abgleich → keine Meldung der eigenen Änderung). `DataStoreActivityNoticeStoreTest`.

### Task 13: Leisure-UI – Umschalter, Idee-Detail, Einplanen
- **ACTION**: `LeisureSections.kt`, `LeisureOpenRequests.kt`, `ui/home/LeisureHome.kt`, `ui/list/IdeaListScreen.kt`,
  `ui/list/IdeaRows.kt`, `ui/detail/ActivitySection.kt`, `IdeaDetailScreen.kt`, `IdeaDetailViewModel.kt`,
  `ui/activity/ActivityEditScreen.kt` + `ActivityEditViewModel.kt`, `LeisureNavigation.kt`, `LeisureModule.kt`, `strings.xml`.
- **IMPLEMENT**:
  ```kotlin
  enum class LeisureSection { IDEAS, CALENDAR }
  /** Gewählter Reiter in „Freizeit“; überlebt Unterseiten (ADR-0021 Nr. 2). */
  class LeisureSections { private val _selected = MutableStateFlow(LeisureSection.IDEAS); val selected = _selected.asStateFlow()
      fun select(section: LeisureSection) { _selected.value = section } }
  class LeisureOpenRequests { private val _pending = MutableStateFlow<LeisureSection?>(null); val pending = _pending.asStateFlow()
      fun request(section: LeisureSection = LeisureSection.IDEAS) { _pending.value = section }; fun consume() { _pending.value = null }
      companion object { const val EXTRA_OPEN_LEISURE = "…OPEN_LEISURE"; const val EXTRA_LEISURE_SECTION = "…LEISURE_SECTION" } }
  @Serializable data class ActivityEditRoute(val ideaId: String, val activityId: String? = null)
  fun NavGraphBuilder.leisureGraph(navController: NavHostController, calendarContent: @Composable () -> Unit = {})
  ```
  `LeisureHome(calendarContent)`: Überschrift „Freizeit“ (aus `IdeaListScreen` hierher), `SingleChoiceSegmentedButtonRow`
  *Ideen | Kalender*, darunter `IdeaListRoute(...)` oder `calendarContent()`. `composable<LeisureHomeRoute>` rendert `LeisureHome`.
  Ideenzeile: unter dem Titel `stringResource(R.string.leisure_next_date, formatSchedule(next.schedule))` „📅 Sa. 19.12. 14:00“.
  Idee-Detail: Abschnitt „Termine“ (`ActivitySection`): je Termin `formatSchedule` + Teilnehmende; Eltern: „Verschieben“
  (→ `ActivityEditRoute(ideaId, activityId)`), „Absagen“ (`ConfirmDialog` „🧗 Kletterhalle am Sa. 19.12. absagen?“);
  Eltern + `APPROVED`: Knopf „Einplanen“ (→ `ActivityEditRoute(ideaId)`). Kinder sehen die Termine ohne Knöpfe.
  Löschen-409 („kommender Termin“): Servermeldung anzeigen (vorhandener `fail`-Pfad).
  `ActivityEditViewModel(args, sessions, loadIdea, members, actions, clock)`: lädt Idee + Mitglieder; neu → `initialDraft`,
  Verschieben → `ScheduleDraft.of(activity.schedule, activity.participantIds)`; Speichern → `onDone`. 409 → Meldung,
  Idee neu laden. Kind gelangt nie hierhin (Knopf fehlt); 403 trotzdem als Meldung.
- **MIRROR**: `IdeaEditViewModel`/`IdeaEditScreen` (Formular, `onDone`), `IdeaDetailViewModel` (`act`, Dialoge),
  `BoardScreen` (Segmented-Row: falls vorhanden, sonst M3-Doku oben).
- **GOTCHA**: `IdeaListRoute` hatte die Überschrift; nicht doppelt anzeigen. `LeisureSections` als `single` —
  ViewModel-unabhängig, damit der App-Code den Reiter setzen kann. `IdeaDetailUiState` wächst: Absage-Dialog als
  `cancelling: Activity?`. Mitgliederreihenfolge für Chips aus `MemberDirectory.members()`.
- **VALIDATE**: `ViewModelsTest`: `REQ-LEIS-011 parent cancels an activity after confirmation`, Absage-409 lädt neu;
  `ActivityEditViewModelTest`: `REQ-LEIS-010 new activity defaults to next saturday all day with everyone`,
  Wochenende → Sa–So, Verschieben belegt mit bisherigem Termin vor, Validierungsfehler ohne Request, Erfolg → `isSaved`.
  `ActivityScreensTest`/`IdeaScreensTest`: Umschalter wechselt zum Slot-Inhalt (Test-Slot `Text("KALENDER")`),
  `REQ-LEIS-004 idea row shows next date`, Kind sieht keine Einplanen-/Absagen-Knöpfe. `LeisureModuleTest` um neue
  ViewModels, `SyncActivityNoticesUseCase`, `LeisureSections`.

### Task 14: App verdrahten
- **ACTION**: `AppNavHost.kt`, `CalendarTargets.kt` (neu), `FamilyPlannerApp.kt`, `MainActivity.kt`.
- **IMPLEMENT**:
  ```kotlin
  /** Ordnet Herkunft eines Kalendereintrags einem Ziel zu (ADR-0022); `false` = unbekannt, Kalender zeigt das Detail. */
  internal const val TARGET_LEISURE_IDEA = "leisure.idea"
  fun NavHostController.openCalendarTarget(origin: EntryOrigin): Boolean = when (origin.targetType) {
      TARGET_LEISURE_IDEA -> { navigate(IdeaDetailRoute(origin.targetId)); true }
      else -> false
  }
  ```
  `MainHost`: Parameter `leisureSections: LeisureSections = koinInject()`; `LaunchedEffect(openLeisure)` →
  `openLeisure?.let { leisureRequests.consume(); leisureSections.select(it); navigateToTopLevel(LEISURE) }`;
  `leisureGraph(navController, calendarContent = { CalendarRoute(navController, navController::openCalendarTarget) })`;
  `calendarGraph(navController, navController::openCalendarTarget)`; `todayContent`: nach `TodayMealRoute`
  `TodayNextRoute(onOpen = { leisureRequests.request(LeisureSection.CALENDAR) })`.
  `FamilyPlannerApp`: `calendarModule`. `MainActivity.receiveOpenLeisure`: Abschnitt aus `EXTRA_LEISURE_SECTION`
  (`LeisureSection.entries.firstOrNull { it.name == … } ?: IDEAS`).
- **MIRROR**: bestehende Verdrahtung `openLeisure`/`TodayTasksRoute`.
- **GOTCHA**: Rücksprung zur Idee aus dem Kalender: `IdeaDetailRoute` liegt im selben NavHost — „Zurück“ führt in den
  Kalender-Reiter (Reiter bleibt dank `LeisureSections`). `AppNavHostTest` startet Koin selbst: `LeisureSections`,
  Kalender-ViewModels (`CalendarViewModel`, `TodayNextViewModel`) mit Fakes ergänzen, sonst scheitert **jeder** Test.
  `MainHost` bleibt unter detekts Grenze nur, weil `@Composable` ausgenommen ist.
- **VALIDATE**: `CalendarTargetsTest` (bekannt → navigiert/true, unbekannt → false). `AppNavHostTest`: Reiter „Kalender“
  zeigt Kalender; `leisureRequests.request(CALENDAR)` öffnet Freizeit mit Kalender; „Heute“ zeigt „Als Nächstes“ aus Fake-Stand.

### Task 15: Gesamtlauf und Aufräumen
- **ACTION**: Volle Validierung (unten), `ktlintFormat`, detekt-Funde durch Teilen von Dateien beheben (nicht unterdrücken).
- **VALIDATE**: `./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug` grün.

### Task 16: Dokumentation
- **ACTION**: Doku nachziehen.
- **IMPLEMENT**:
  - `docs/03-design/calendar.md`: Titel „Familienkalender (Backend und App)“; Abgedeckte Anforderungen REQ-CAL-001–005; neuer
    Abschnitt **App (`feature:calendar`)**: Fenster (Monat + 11), Liste/Monat, Rollen, Offline-Datei `calendar_cache.json`,
    „Als Nächstes“ (nur eigene, 7 Tage), Rücksprung über `onOpenSource`/`app`, Tests.
  - `docs/03-design/leisure.md`: Abschnitt **App** um Umschalter/`LeisureSections`, nächster Termin, Termine an der Idee,
    Einplanen (Vorbelegung Samstag/Wochenende), Hinweisregeln Aktivitäten (inkl. `recordOwn`, Restrisiko, verschwunden =
    abgesagt), `leisure_activity_notices.json`, ID-Fenster 500000; Abgedeckte Anforderungen um 2b; Tests.
  - `docs/04-verification/traceability.md`: REQ-LEIS-004 (Rest), -010, -011, REQ-CAL-001, -002, -004, -005 mit App-Tests,
    E2E „Abnahme Testhandys“, Status „umgesetzt (2a+2b)“.
  - `docs/01-requirements/leisure.prd.md`: Phasenzeile 2 → `complete` (erst nach Abnahme/Merge im Bericht vermerken), PRP-Spalte um
    Plan/Bericht 2b.
  - `android/README.md`: Modulliste um `feature:calendar`.
- **VALIDATE**: `grep -n "0021\|0022\|0018" docs/03-design/calendar.md docs/03-design/leisure.md`.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `ScheduleTest` REQ-LEIS-010 | Ende vor Start; Endzeit ohne Startzeit; 14:00–14:00 eintägig; 0 Teilnehmende | jeweilige Meldung | ja |
| `ScheduleTest` | `nextSaturday` Sa 12.12./Mi 16.12./So 13.12. | 12.12. / 19.12. / 19.12. | ja |
| `CalendarRulesTest` REQ-CAL-001 | ganztägig + 14:00 am selben Tag; mehrtägig über Monatsende | ganztägig zuerst; Punkte an allen Tagen beider Monate | ja |
| `CalendarRulesTest` REQ-CAL-005 | eigener Eintrag +6 / +7, fremder +1, laufender seit gestern | +6 bzw. laufender; +7 und fremder nicht | ja |
| `CalendarRulesTest` | `calendarWindow(2027-12-15)` | 2027-12-01 … 2028-11-30, ≤ 366 Tage | ja |
| `UseCasesTest` REQ-CAL-004 | Netz weg, Stand vorhanden / fremder Besitzer / 401 | Cached / Failed / Failed | ja |
| `RemoteCalendarRepositoryTest` | Query, `origin`, 409, unlesbares Datum | Pfad, Mapping, Conflict, Server | ja |
| `ActivityNoticeRulesTest` REQ-LEIS-011 | geplant/verschoben/abgesagt/verschwunden kommend/verschwunden vergangen/entfernt/fremd/Basislinie | Planned/Rescheduled/Cancelled/Cancelled/–/Removed/–/– | ja |
| `SyncActivityNoticesUseCaseTest` | `recordOwn` vor Abgleich | keine Meldung | ja |
| `ActivityEditViewModelTest` REQ-LEIS-010 | neue Aktivität, Idee `WEEKEND`, heute Mi | Sa–So ganztägig, alle | – |
| `ViewModelsTest` (leisure) REQ-LEIS-011 | Absagen bestätigt; 409 | Termin weg nach Neuladen; Meldung | ja |
| `ViewModelsTest` (calendar) REQ-CAL-002 | Kind | `canAct = false` | – |
| `CalendarScreensTest` | Liste, Monat, Offline, Karte | Texte/Knoten wie oben | – |
| `AppNavHostTest` | Reiter, Open-Request CALENDAR, Heute-Karte | Kalender sichtbar, Karte sichtbar | – |

### Edge Cases Checklist
- [x] Leere Liste / leerer Monat / keine Karte
- [x] Maximale Längen (Titel 40, Symbol 16, Notiz 500, Teilnehmende 20)
- [x] Ungültige Werte (Ende vor Start, Endzeit ohne Startzeit, unlesbare Serverdaten → Serverfehler)
- [x] Gleichzeitiger Zugriff (Absage trifft schon abgesagten Termin → 409 → neu laden; Abgleich-Mutex; eigene Änderung vs. Abgleich)
- [x] Netzwerkfehler (Kalender offline mit Zeitpunkt; Aktivitäten-Fehler lässt Ideen stehen; Abgleich still)
- [x] Keine Berechtigung (Kind: keine Knöpfe; 403 als Meldung)
- [x] Termin verschwunden (404 → zurück; fehlender kommender Termin → „abgesagt“)
- [x] Zeit: Monatsende, Jahreswechsel, Schaltjahr im Fenster; keine Sommerzeit-Umrechnung (lokale Daten)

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
./gradlew :core:ui:testDebugUnitTest :feature:calendar:testDebugUnitTest :feature:leisure:testDebugUnitTest :feature:tasks:testDebugUnitTest :app:testDebugUnitTest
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
- [ ] Eltern: „🧗 Kletterhalle“ → „Einplanen“ vorbelegt mit nächstem Samstag, ganztägig, alle; 14:00 setzen, speichern → Termin an der Idee und in der Liste.
- [ ] Idee mit Dauer „Wochenende“ einplanen → Sa–So, im Monat an beiden Tagen markiert.
- [ ] Kind-Handy: nach Abgleich „Eingeplant: 🧗 Kletterhalle“; Tipp öffnet Freizeit › Kalender. Eltern-Handy (handelnd) meldet nichts.
- [ ] Verschieben auf Sonntag → Hinweis „Verschoben“; Kind aus Teilnehmenden nehmen → „Du bist nicht mehr dabei“.
- [ ] Absagen → Termin verschwindet überall, Idee behält 👍; Hinweis „Abgesagt“.
- [ ] Abgesagte Idee löschen → kein zweiter Hinweis; Idee mit kommendem Termin löschen → Meldung (409).
- [ ] Freier Termin „Oma kommt“ Freitag ganztägig; Kind sieht ihn, kann nicht ändern; Tipp auf Leisure-Termin öffnet die Idee.
- [ ] WLAN aus → Kalender zeigt „Offline – Stand vom …“; „Heute“ zeigt „Als Nächstes“ weiter.
- [ ] Monatsübersicht auf dem kleinsten Familienhandy lesbar; 12 Monate blätterbar.

---

## Acceptance Criteria
- [ ] Tasks 1–16 erledigt
- [ ] Validierungsbefehle grün (inkl. `koverVerifyDebug`)
- [ ] Tests mit REQ-IDs im Namen, Traceability nachgeführt
- [ ] Kalender zeigt Liste/Monat, offline mit Zeitpunkt; Kinder nur lesend
- [ ] Einplanen/Verschieben/Absagen nur Eltern; Hinweise an Teilnehmende ohne Handelnden
- [ ] „Als Nächstes“ nur mit eigenem Termin in 7 Tagen
- [ ] Keine Abhängigkeit `feature:leisure` ↔ `feature:calendar` (ADR-0001)
- [ ] Manuelle Abnahme auf Testhandys (kann nach dem PR erfolgen; im Bericht vermerken)

## Completion Checklist
- [ ] Muster aus `leisure`/`tasks` befolgt (UiState/Event, `act`/`fail`, Stored→Fresh, Abgleich mit Mutex, DataStore-JSON)
- [ ] Keine magischen Zahlen (`CalendarLimits`, `ScheduleLimits`, `NotificationIds`)
- [ ] Keine `!!`, unveränderliche States (`copy`)
- [ ] Moduldesigns, Traceability, PRD, README aktualisiert
- [ ] Bericht `.claude/PRPs/reports/kalender-einplanen-app-report.md`, Plan nach `plans/completed/`

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Umfang (XL) sprengt eine Session | M | M | Tasks 1–10 (core:ui + calendar) und 11–14 (leisure + app) sind getrennt lauffähig; bei Bedarf nach Task 10 committen und in neuer Session fortsetzen |
| `AppNavHostTest` bricht durch neue Injektionen | H | M | Koin im Test zuerst erweitern (Task 14 GOTCHA) |
| Monatsraster auf kleinen Handys zu eng | M | L | Feste Zellen 40 dp, nur Zahl + Punkt; Abnahme Testhandy |
| Eigene Änderung wird doch gemeldet (Rennen Abgleich/`recordOwn`) | L | L | `recordOwn` nach Erfolg; Restrisiko dokumentiert |
| Hinweis fehlt, wenn Einplanen und Absagen zwischen zwei Abgleichen liegen | M | L | gewollt: Termin hat nie bestanden |
| `takeWhole`-Umzug nach `core:ui` bricht `leisure`-Imports | M | L | Im selben Task umstellen, `leisure`-Tests laufen lassen |
| Kalender kurz veraltet nach Einplanen (Abonnent ADR-0016) | L | L | Zustellung synchron nach Request; Kalender lädt beim Öffnen neu |

## Notes
- PR matthias1309/family_planner#73 (Phase 2a) ist seit 2026-12-12 in `main` gemergt; dieser Plan baut auf `main` auf.
- Keine neue ADR: Slot/Umschalter (ADR-0021), Quellen/Rücksprung (ADR-0022), Offline (ADR-0011/0018), Hinweise (ADR-0013)
  decken alles; produktbezogene Festlegungen gehören ins Moduldesign.
- `noon` in den Leisure-Fakes ist ein Samstag (2026-12-12) — für Samstags-Vorbelegung zusätzlich einen Wochentag testen.
- Umsetzung in einer **neuen Session** (Sonnet): `/ecc:prp-implement .claude/PRPs/plans/kalender-einplanen-app.plan.md`.
