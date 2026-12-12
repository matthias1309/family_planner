# Plan: Ideen & Mitreden – Android-App (LEIS Phase 1b)

## Summary
Neues App-Modul `feature:leisure` mit fünftem Hauptbereich „Freizeit“ (ADR-0021): Ideenliste nach 👍 mit Namen und
Filtern, Formular zum Anlegen/Ändern, Detailseite mit Löschen und Link, Freigabe-Bereich für Eltern (Freigeben/Ablehnen
mit gesehenem `updatedAt`), Hinweise per Hintergrund-Abgleich (ADR-0013) und Zahl wartender Ideen an der Leiste. Das
Backend (Phase 1a, OpenAPI 0.13.0) ist fertig; **keine API-Änderung**.

## User Story
Als Familienmitglied möchte ich in der App Freizeitideen einbringen, sehen, was den anderen gefällt, und mit 👍 mitreden;
als Elternteil möchte ich Kinder-Ideen prüfen und freigeben, damit wir planen, worauf die Kinder Lust haben.

## Problem → Solution
Backend kann Ideen, die App kennt sie nicht → Hauptbereich „Freizeit“ mit Liste, Filtern, Formular, Freigabe und Hinweisen.

## Metadata
- **Complexity**: Large (neues Feature-Modul + App-Verdrahtung)
- **Source PRD**: `docs/01-requirements/leisure.prd.md`
- **PRD Phase**: 1 „Ideen & Mitreden“, Teil 1b (App)
- **Estimated Files**: ≈ 40 neu (davon ≈ 14 Tests), ≈ 12 geändert
- **ADR**: [ADR-0021](../../../docs/02-architecture/adr/0021-leisure-main-area.md) (in der Planung angelegt, akzeptiert)

---

## Entscheidungen aus der Planung (mit dem Nutzer geklärt, 2026-12-12)

| Frage | Entscheidung |
|---|---|
| Navigation | Fünfter Hauptbereich „Freizeit“ an Position 4 (vor Ich/Familie). Phase 2: Umschalter *Ideen \| Kalender* im selben Bereich; „Heute“ nur Karte „Als Nächstes“ → ADR-0021 |
| Zahl an der Leiste | Ja, für Eltern: Anzahl wartender Kinder-Ideen aus dem lokalen Abgleich-Stand; Kinder keine Zahl |

Weitere, vom Planer festgelegte Produktdetails (im Moduldesign festhalten, Task 14):

| Thema | Festlegung | Grund |
|---|---|---|
| Filter „Ort“ | Ein Wert je Eigenschaft (Ort, Kosten, Dauer), je „alle“ oder genau ein Wert. Filter *drinnen* zeigt `INDOOR` **und** `EITHER` („egal“ passt auch drinnen), *draußen* zeigt `OUTDOOR` und `EITHER`. Kosten und Dauer: exakter Wert. Ideen ohne Angabe sind bei aktivem Filter dieser Eigenschaft ausgeblendet (REQ-LEIS-004) | „egal“ heißt „geht beides“ |
| Filter-Geltung | Filter gelten nur für freigegebene Ideen; die Abschnitte „Warten auf Freigabe“ (Eltern), „Abgelehnt“ (Eltern) und „Meine Vorschläge“ (Kind) bleiben ungefiltert | Nichts Wartendes darf übersehen werden |
| Reihenfolge nach 👍 | Nach 👍/Zurücknehmen ersetzt die App die Idee mit der Serverantwort und sortiert lokal neu (gleiche Regel wie Backend: 👍 absteigend, dann `createdAt` neueste, dann `id`) | Kein zusätzlicher Request, Liste springt sofort |
| Online | Ideen sind nur online lesbar (wie Belohnungen); kein Offline-Cache der Liste | PRD fordert Offline erst für den Kalender (REQ-CAL-004) |
| Namen | Namen zu `authorId`/`voterIds` aus `GET /api/v1/members` (für alle Rollen lesbar); unbekannte ID → „Jemand“ | `leisure` darf `feature:auth` nicht kennen (ADR-0001) |
| Gesehener Stand | Domäne hält `updatedAt` **als Originalstring** (`Idea.version`), Freigeben/Ablehnen schicken ihn unverändert | Vorgabe; kein Rundungsrisiko durch Parsen/Formatieren |

---

## UX Design

### Before
```
Leiste: Heute · Essen · Aufgaben · Ich|Familie   — keine Freizeit-Ideen in der App
```

### After
```
Leiste: Heute · Essen · Aufgaben · Freizeit(2) · Ich|Familie        (2) = wartende Ideen, nur Eltern

┌ Freizeit ─────────────────────────────────┐   ┌ Idee ─────────────────────────────┐
│ [+ Idee vorschlagen]                      │   │ ← Zurück                          │
│ Warten auf Freigabe (Eltern)              │   │ 🧗 Kletterhalle                    │
│  🧗 Kletterhalle · von Ben                │   │ von Ben · halber Tag · € · drinnen │
│   [Ablehnen] [Freigeben]                  │   │ Notiz …   Link ↗                  │
│ Meine Vorschläge (Kind)                   │   │ 👍 3: Anna, Lea, Ben   [👍 geben]  │
│  🎳 Bowling · wartet auf Freigabe         │   │ [Ändern] [Löschen]                 │
│  🎢 Freizeitpark · abgelehnt: „Zu teuer“  │   │ (Eltern, wartend: Ablehnen/Freig.) │
│ Ort [alle|drinnen|draußen]                │   └───────────────────────────────────┘
│ Kosten [alle|kostenlos|€|€€]              │   ┌ Idee vorschlagen / ändern ────────┐
│ Dauer [alle|1–2 Std|½ Tag|Tag|Wochenende] │   │ Symbol [🧗]  Titel [__________]    │
│ 🏊 Schwimmbad      👍 3  Anna, Lea, Ben [👍]│   │ Notiz, Link                       │
│ 🍦 Eis essen       👍 1  Ben          [👍] │   │ Ort / Kosten / Dauer (Chips,       │
│ Abgelehnt (Eltern) …                      │   │  „keine Angabe“ abwählbar)         │
└───────────────────────────────────────────┘   │ [Speichern]                       │
                                                └───────────────────────────────────┘
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Leiste | 4 Bereiche | 5 Bereiche, „Freizeit“ an Position 4 | Badge nur Eltern |
| Freizeit-Liste | – | Abschnitte + Filterchips + 👍-Knopf je Idee | Pull-to-refresh, Laden bei ON_RESUME |
| Zeile antippen | – | Detailseite | Unterseite ohne Leiste |
| „Idee vorschlagen“ | – | Formular; Kind sieht Hinweis „wartet danach auf Freigabe“ | Eltern-Idee sofort sichtbar |
| Freigeben / Ablehnen | – | in Liste und Detail; Ablehnen öffnet Dialog mit Begründung (1–200) | `updatedAt` des geladenen Stands; 409 → neu laden + Meldung |
| Benachrichtigung | – | „Ben schlägt 🧗 Kletterhalle vor“ (Eltern); „🧗 Kletterhalle ist freigegeben“ / „… wurde abgelehnt“ + Begründung (Kind) | Tippen öffnet „Freizeit“ |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/02-architecture/adr/0021-leisure-main-area.md` | all | Navigations-Entscheidung |
| P0 | `docs/03-design/leisure.md` | all | Rechte, Zustände, Sortierung, Endpunkte |
| P0 | `api/openapi.yaml` | 1549–1720, 3221–3340 | Endpunkte und Schemas `Idea`, `IdeaInput`, `ApproveIdeaRequest`, `RejectIdeaRequest` |
| P0 | `android/feature/gamification/src/main/kotlin/de/familyplanner/android/feature/gamification/ui/manage/ManageRewardsViewModel.kt` | all | UiState/Event/`run`/`onFailure`-Muster inkl. Dialoge und 409-Neuladen |
| P0 | `android/feature/gamification/src/main/kotlin/de/familyplanner/android/feature/gamification/domain/notice/SyncRewardNoticesUseCase.kt`, `RewardNoticeRules.kt` | all | Abgleich mit Mutex, Basislinie, `decidedSinceSync` |
| P0 | `android/feature/gamification/src/main/kotlin/de/familyplanner/android/feature/gamification/data/{DataStoreRedemptionNoticeStore,StoredRedemptions,RedemptionStoreSerializer}.kt` | all | Abgleich-Stand als DataStore-JSON |
| P0 | `android/feature/tasks/src/main/kotlin/de/familyplanner/android/feature/tasks/{TasksModule,TasksNavigation,TaskOpenRequests}.kt`, `ui/ReviewBadge.kt`, `data/{WorkManagerTaskSync,AndroidTaskNotifier}.kt` | all | Modul, Graph, Open-Request, Badge, Worker, Notifier |
| P0 | `android/app/src/main/kotlin/de/familyplanner/android/app/{TopLevelDestination,AppNavHost,MainActivity,FamilyPlannerApp}.kt` | all | Verdrahtung in `app` |
| P1 | `android/feature/gamification/src/main/kotlin/de/familyplanner/android/feature/gamification/data/{RemoteRewardRepository,RewardMappers,Parsing}.kt` | all | Remote-Repository, Mapper mit `null` bei kaputten Daten |
| P1 | `android/feature/gamification/src/main/kotlin/de/familyplanner/android/feature/gamification/ui/manage/{ManageRewardsScreen,RejectRedemptionDialog}.kt` | all | Liste mit Abschnitten, Ablehnen-Dialog |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/attendance/RemoteAttendanceRepository.kt` | 25–32 | Namen über `MembersApi.listMembers()` |
| P1 | `android/core/data/src/main/kotlin/de/familyplanner/android/core/data/{ApiResult,ApiCall}.kt`, `android/core/ui/src/main/kotlin/de/familyplanner/android/core/ui/{ErrorMessages,components/Components}.kt` | all | Fehlerabbildung, `ErrorText`, `SubmitButton`, `ConfirmDialog` |
| P1 | `android/feature/gamification/src/test/kotlin/.../{GamificationModuleTest,data/RemoteRewardRepositoryTest,ui/RewardScreensTest,domain/SyncRewardNoticesUseCaseTest}.kt`, `fakes/*` | all | Testmuster |
| P1 | `android/app/src/test/kotlin/de/familyplanner/android/app/{MainDestinationsTest,AppNavHostTest}.kt` | all | Navigations-/Badge-Tests |
| P2 | `backend/leisure/src/main/kotlin/de/familyplanner/leisure/idea/Idea.kt` | all | Grenzen/Validierung, Sortierung (`byPopularity`) zum Spiegeln |

## External Documentation
Keine externe Recherche nötig — alles mit etablierten Mustern im Projekt (Compose M3 `FilterChip`, `NavigationBar`,
WorkManager, DataStore, Retrofit-Client aus OpenAPI).

---

## Patterns to Mirror

### NAMING_CONVENTION
```kotlin
// SOURCE: android/feature/tasks/.../TasksNavigation.kt
/** Hauptbereich „Aufgaben“ (ADR-0014): das Board. */
@Serializable
data object TasksHomeRoute
/** [catalogTaskId] `null` = neue Aufgabe. */
@Serializable
data class CatalogEditRoute(val catalogTaskId: String? = null)
```
Pakete: `de.familyplanner.android.feature.leisure.{domain,domain.notice,data,ui.list,ui.detail,ui.edit}`. KDoc deutsch,
Testnamen `` `REQ-LEIS-00x …`() ``. String-Ressourcen mit Präfix `leisure_`.

### ERROR_HANDLING
```kotlin
// SOURCE: ManageRewardsViewModel.kt
/** Validierungsfehler bleiben im Dialog, alles andere schließt ihn; bei Konflikt/Nicht gefunden wird neu geladen. */
private fun onFailure(error: AppError) {
    if (error is AppError.Validation) { _state.update { it.copy(isBusy = false, actionError = error) }; return }
    if (error is AppError.Conflict || error is AppError.NotFound) refresh()
    _state.update { it.closedDialogs().copy(isBusy = false, error = error) }
}
```
Validierung im Client gibt `AppError.Validation` mit deutscher Meldung zurück (`validateReward`-Muster), Anzeige über
`ErrorText(error)` / `AppError.message()` (Servermeldung hat Vorrang).

### LOGGING_PATTERN
```kotlin
// SOURCE: DataStoreRedemptionNoticeStore.kt
private const val TAG = "DataStoreRedemptionNoticeStore"
} catch (e: IOException) { Log.w(TAG, "Redemption store unreadable", e); null }
```
Nur im Datenzugriff loggen (`Log.w`, englisch); Netzwerkfehler loggt bereits `apiCall`.

### REPOSITORY_PATTERN
```kotlin
// SOURCE: RemoteRewardRepository.kt / RewardMappers.kt / Parsing.kt
override suspend fun redemptions(status: RedemptionStatus?, limit: Int): ApiResult<List<Redemption>> =
    apiCall(json, { api.listRedemptions(...) }) { response -> response.data?.mapAllOrNull { it.toDomain() } }
override suspend fun archive(rewardId: String): ApiResult<Unit> = apiCallNoContent(json) { api.archiveReward(rewardId) }
internal fun ApiRedemption.toDomain(): Redemption? { /* null bei unlesbarem Datum/Status = Serverfehler */ }
```

### SERVICE_PATTERN (Use Cases / Abgleich)
```kotlin
// SOURCE: SyncRewardNoticesUseCase.kt
private val mutex = Mutex()
suspend operator fun invoke(): RewardSyncOutcome = mutex.withLock {
    val session = sessions.awaitSession() ?: return@withLock signOut()
    val current = when (val result = fetch(isParent)) {
        is ApiResult.Success -> result.data
        is ApiResult.Failure -> return@withLock if (result.error == AppError.Unauthorized) signOut() else RewardSyncOutcome.UNREACHABLE
    }
    val previous = store.read(session.memberId)
    rewardNotices(isParent, previous, current, names).forEach(notifier::announce)
    store.write(session.memberId, RedemptionSnapshot(current.associate { it.id to it.status }, clock.instant()))
    RewardSyncOutcome.SYNCED
}
// SOURCE: RewardUseCases.kt — nach Erfolg sofort abgleichen
suspend fun redeem(rewardId: String) = repository.redeem(rewardId).also { if (it is ApiResult.Success) sync.requestNow() }
```
`awaitSession()` ist in `tasks` `internal` → in `leisure` eine eigene `internal`-Kopie in `domain/notice` anlegen (wie
gamification es getan hat; nicht über Module teilen).

### BADGE_PATTERN
```kotlin
// SOURCE: tasks/ui/ReviewBadge.kt
val count: Flow<Int> = combine(sessions.state, cache.observe()) { state, cached ->
    val session = (state as? SessionState.SignedIn)?.session
    if (session?.role == Role.PARENT && cached?.memberId == session.memberId) reviewCount(cached.board.lanes) else 0
}
```

### TEST_STRUCTURE
```kotlin
// SOURCE: RemoteRewardRepositoryTest.kt
server = MockWebServer().apply { start() }
val retrofit = createRetrofit(ServerConfig(server.url("/").toString()), OkHttpClient(), json)
repository = RemoteRewardRepository(retrofit.create(GamificationApi::class.java), json)
// SOURCE: RewardScreensTest.kt
@RunWith(RobolectricTestRunner::class) class RewardScreensTest { @get:Rule val compose = createComposeRule() … }
// SOURCE: GamificationModuleTest.kt — platform-Modul (Json, Retrofit, InMemorySessionStore) + testOverrides für Context-Abhängiges
```
ViewModel-Tests mit `MainDispatcherRule` (`core:testing`) und handgeschriebenen Fakes (keine Mocks).

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `android/settings.gradle.kts` | UPDATE | `":feature:leisure"` aufnehmen |
| `android/feature/leisure/build.gradle.kts` | CREATE | wie `feature/tasks/build.gradle.kts` |
| `android/feature/leisure/src/main/AndroidManifest.xml` | CREATE | `POST_NOTIFICATIONS` |
| `android/feature/leisure/src/main/res/values/strings.xml` | CREATE | Texte `leisure_*` |
| `android/feature/leisure/src/main/res/drawable/ic_stat_leisure.xml` | CREATE | Benachrichtigungssymbol (Vektor, weiß, 24 dp; Form wie `ic_stat_tasks.xml`) |
| `…/leisure/LeisureModule.kt` | CREATE | Koin |
| `…/leisure/LeisureNavigation.kt` | CREATE | Routen + `leisureGraph` |
| `…/leisure/LeisureOpenRequests.kt` | CREATE | Tippen auf Hinweis → „Freizeit“ |
| `…/leisure/domain/Models.kt` | CREATE | `Idea`, Enums, `IdeaDraft`, `IdeaFilter`, `IdeaBoard` |
| `…/leisure/domain/LeisureLimits.kt` | CREATE | Grenzen, Intervall |
| `…/leisure/domain/Validation.kt` | CREATE | `validateIdea`, `validateRejection` |
| `…/leisure/domain/IdeaRules.kt` | CREATE | Rechte, Filter, Sortierung, Abschnitte, `pendingCount` |
| `…/leisure/domain/Ports.kt` | CREATE | `IdeaRepository`, `MemberDirectory`, `IdeaNoticeStore`, `IdeaNotifier`, `LeisureSync` |
| `…/leisure/domain/UseCases.kt` | CREATE | Laden, Speichern, Löschen, Prüfen, 👍 |
| `…/leisure/domain/notice/{IdeaNotice,IdeaNoticeRules,SyncIdeaNoticesUseCase}.kt` | CREATE | REQ-LEIS-006 |
| `…/leisure/data/{RemoteIdeaRepository,RemoteMemberDirectory,IdeaMappers,Parsing}.kt` | CREATE | API-Zugriff |
| `…/leisure/data/{StoredIdeaNotices,IdeaNoticeStoreSerializer,DataStoreIdeaNoticeStore}.kt` | CREATE | Abgleich-Stand |
| `…/leisure/data/{AndroidIdeaNotifier,WorkManagerLeisureSync}.kt` | CREATE | Benachrichtigung, Worker |
| `…/leisure/ui/{Labels,PendingIdeasBadge,RejectIdeaDialog}.kt` | CREATE | gemeinsame UI-Teile |
| `…/leisure/ui/list/{IdeaListViewModel,IdeaListScreen,IdeaFilterRow,IdeaRows}.kt` | CREATE | Hauptseite |
| `…/leisure/ui/detail/{IdeaDetailViewModel,IdeaDetailScreen}.kt` | CREATE | Detail |
| `…/leisure/ui/edit/{IdeaEditViewModel,IdeaEditScreen}.kt` | CREATE | Formular |
| `android/feature/leisure/src/test/…` | CREATE | siehe Testing Strategy |
| `android/app/build.gradle.kts` | UPDATE | `implementation`/`kover` `:feature:leisure`; Kover-Excludes `*LeisureSyncWorker*`, `*WorkManagerLeisureSync*` |
| `android/app/src/main/res/values/strings.xml` | UPDATE | `nav_leisure` „Freizeit“, `nav_badge_pending_ideas` |
| `android/app/src/main/kotlin/…/app/TopLevelDestination.kt` | UPDATE | `LEISURE`, Liste mit 5 Zielen |
| `android/app/src/main/kotlin/…/app/AppNavHost.kt` | UPDATE | Graph, Badge, Open-Request |
| `android/app/src/main/kotlin/…/app/FamilyPlannerApp.kt` | UPDATE | `leisureModule`, `LeisureSync.schedulePeriodic()` |
| `android/app/src/main/kotlin/…/app/MainActivity.kt` | UPDATE | `requestNow()` in `onStart`, Extra auswerten |
| `android/app/src/test/kotlin/…/app/{MainDestinationsTest,AppNavHostTest}.kt` | UPDATE | 5 Bereiche, Badge, Benachrichtigung |
| `android/README.md` | UPDATE | Modulliste um `feature:leisure` (und fehlende `tasks`/`gamification`) |
| `docs/03-design/leisure.md` | UPDATE | Abschnitt App; ADR-0013-Link korrigieren |
| `docs/04-verification/traceability.md` | UPDATE | REQ-LEIS-001–006: App-Tests, Status |
| `docs/01-requirements/leisure.prd.md` | UPDATE | nach Umsetzung Phase 1 → `complete` |

## NOT Building

- Einplanen, Termin an der Idee („nächster Termin“ aus REQ-LEIS-004) und Kalender — Phase 2 (auch kein Umschalter *Ideen | Kalender* jetzt).
- Hinweis-Löschsperre bei eingeplantem Termin (409) — kommt mit Phase 2; der generische 409-Pfad reicht.
- Offline-Cache der Ideenliste, Karte auf „Heute“.
- Emoji-Picker (Symbol ist ein Textfeld wie bei Belohnungen).
- API- oder Backend-Änderungen.
- Bilder zu Ideen, Kommentare, Punkte.
- Behebung der Kollision `REWARD_ID_BASE = 200_000` = `REMINDER_ID_BASE` (siehe Notes; eigener Fix).

---

## Step-by-Step Tasks

Reihenfolge TDD: je Task erst Test (RED), dann Code (GREEN). Arbeitsverzeichnis für Gradle: `android/`.

### Task 1: Modul anlegen und registrieren
- **ACTION**: `feature:leisure` als Gradle-Modul.
- **IMPLEMENT**: `settings.gradle.kts`: `":feature:leisure"` in `include(...)`. `feature/leisure/build.gradle.kts` = Kopie von
  `feature/tasks/build.gradle.kts` mit `namespace = "de.familyplanner.android.feature.leisure"`. Manifest nur mit
  `<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />` (keine Receiver). Leere `strings.xml`.
  `app/build.gradle.kts`: `implementation(project(":feature:leisure"))`, `kover(project(":feature:leisure"))`, Kover-Excludes
  `"*LeisureSyncWorker*"`, `"*WorkManagerLeisureSync*"` neben den Task-Einträgen.
- **MIRROR**: `feature/tasks/build.gradle.kts`.
- **GOTCHA**: `api(project(":core:data"))` übernehmen (Generated Client + `ApiResult` werden transitiv gebraucht).
- **VALIDATE**: `./gradlew :feature:leisure:assembleDebug`.

### Task 2: Domänenmodell, Grenzen, Validierung
- **ACTION**: `domain/Models.kt`, `domain/LeisureLimits.kt`, `domain/Validation.kt`.
- **IMPLEMENT**:
  ```kotlin
  enum class IdeaStatus { PENDING, APPROVED, REJECTED }
  enum class IdeaSetting { INDOOR, OUTDOOR, EITHER }
  enum class IdeaCost { FREE, LOW, HIGH }
  enum class IdeaDuration { SHORT, HALF_DAY, FULL_DAY, WEEKEND }
  /** [version]: `updatedAt` des Servers als Originaltext; Freigeben/Ablehnen schicken ihn unverändert zurück (409 bei Abweichung). */
  data class Idea(val id: String, val title: String, val emoji: String, val note: String?, val link: String?,
      val setting: IdeaSetting?, val cost: IdeaCost?, val duration: IdeaDuration?, val status: IdeaStatus,
      val rejectionReason: String?, val authorId: String, val voterIds: List<String>,
      val createdAt: Instant, val version: String, val decidedAt: Instant?)
  /** Formularstand; [ideaId] `null` = neu. */
  data class IdeaDraft(val ideaId: String? = null, val title: String = "", val emoji: String = "", val note: String = "",
      val link: String = "", val setting: IdeaSetting? = null, val cost: IdeaCost? = null, val duration: IdeaDuration? = null) {
      val canSubmit: Boolean get() = validateIdea(this) == null
      companion object { fun of(idea: Idea) = IdeaDraft(idea.id, idea.title, idea.emoji, idea.note.orEmpty(), idea.link.orEmpty(), idea.setting, idea.cost, idea.duration) }
  }
  /** Je Eigenschaft `null` = alle. */
  data class IdeaFilter(val setting: IdeaSetting? = null, val cost: IdeaCost? = null, val duration: IdeaDuration? = null)
  /** Liste mit Namen (memberId → Name). */
  data class IdeaBoard(val ideas: List<Idea>, val names: Map<String, String>)
  ```
  `LeisureLimits`: `TITLE_MAX = 40`, `EMOJI_MAX = 16`, `NOTE_MAX = 500`, `LINK_MAX = 500`, `REASON_MAX = 200`,
  `SYNC_INTERVAL_MINUTES = 30L` (ADR-0013).
  `validateIdea(draft): AppError.Validation?` — Titel `trim()` 1–40 („Titel muss zwischen 1 und 40 Zeichen lang sein“),
  Symbol `trim()` 1–16, Notiz ≤ 500, Link leer oder `java.net.URI` mit Schema `http`/`https` (case-insensitive) und
  nicht-leerem Host, ≤ 500 („Link muss mit http:// oder https:// beginnen“). `validateRejection(reason)` 1–200.
- **MIRROR**: `gamification/domain/Validation.kt` (`validateReward`, `validateRejection`).
- **GOTCHA**: `URI(...)` wirft `URISyntaxException` → `runCatching { URI(link) }.getOrNull()` (kein try/catch für Kontrollfluss).
  Längen wie Backend als `String.length` (UTF-16), damit Client und Server gleich zählen.
- **VALIDATE**: `ValidationTest` (REQ-LEIS-001: 0/41 Zeichen, Link `ftp://`, `https://` ohne Host, gültige Werte).

### Task 3: Regeln — Rechte, Filter, Sortierung, Abschnitte
- **ACTION**: `domain/IdeaRules.kt` (reine Funktionen).
- **IMPLEMENT**:
  ```kotlin
  /** Wer was darf — spiegelt docs/03-design/leisure.md „Rechte“; der Server bleibt maßgeblich. */
  fun Idea.canEdit(memberId: String, isParent: Boolean) = isParent || (authorId == memberId && status != IdeaStatus.APPROVED)
  fun Idea.canDelete(memberId: String, isParent: Boolean) = isParent || authorId == memberId
  fun Idea.canReview(isParent: Boolean) = isParent && status == IdeaStatus.PENDING
  fun Idea.canVote() = status == IdeaStatus.APPROVED
  fun Idea.hasVoted(memberId: String) = memberId in voterIds
  fun Idea.matches(filter: IdeaFilter): Boolean  // INDOOR/OUTDOOR-Filter akzeptieren auch EITHER; EITHER-Filter gibt es nicht; null-Eigenschaft fällt bei aktivem Filter raus
  /** Wie Backend `byPopularity`: freigegebene nach 👍 ↓, dann createdAt ↓, dann id; danach PENDING, dann REJECTED (je neueste zuerst). */
  fun List<Idea>.byPopularity(): List<Idea>
  data class IdeaSections(val pending: List<Idea>, val mine: List<Idea>, val approved: List<Idea>, val rejected: List<Idea>)
  /** Eltern: pending = alle PENDING, rejected = alle REJECTED, mine leer. Kind: mine = eigene PENDING+REJECTED, pending/rejected leer. approved = gefiltert. */
  fun ideaSections(ideas: List<Idea>, memberId: String, isParent: Boolean, filter: IdeaFilter): IdeaSections
  /** Für die Zahl an der Leiste. */
  fun pendingCount(statuses: Map<String, IdeaStatus>): Int
  ```
  Filter-Auswahl in der UI: Ort *alle | drinnen | draußen* (`IdeaSetting.INDOOR/OUTDOOR`), Kosten *alle | kostenlos | € | €€*,
  Dauer *alle | 1–2 Std. | halber Tag | ganzer Tag | Wochenende*.
- **MIRROR**: `tasks/domain/board/BoardRules.kt` (reine Regelfunktionen, separat getestet).
- **GOTCHA**: Sortierung stabil über `compareBy(...).thenByDescending(...)`, nicht `sortedByDescending` mehrfach.
- **VALIDATE**: `IdeaRulesTest`: REQ-LEIS-004 (3/1/0 👍 Reihenfolge; Gleichstand neueste zuerst; Filter drinnen+kostenlos;
  „egal“ erscheint bei drinnen und draußen; ohne Angabe ausgeblendet; Abschnitte Eltern/Kind; wartende ungefiltert),
  REQ-LEIS-003 (Kind kann freigegebene eigene nicht ändern, aber löschen; Eltern alles), REQ-LEIS-005 (`canVote` nur APPROVED).

### Task 4: Ports und Use Cases
- **ACTION**: `domain/Ports.kt`, `domain/UseCases.kt`.
- **IMPLEMENT**:
  ```kotlin
  interface IdeaRepository {
      suspend fun list(): ApiResult<List<Idea>>
      suspend fun get(ideaId: String): ApiResult<Idea>
      suspend fun create(draft: IdeaDraft): ApiResult<Idea>
      suspend fun update(ideaId: String, draft: IdeaDraft): ApiResult<Idea>
      suspend fun delete(ideaId: String): ApiResult<Unit>
      /** [seenVersion]: `Idea.version`, unverändert. */
      suspend fun approve(ideaId: String, seenVersion: String): ApiResult<Idea>
      suspend fun reject(ideaId: String, seenVersion: String, reason: String): ApiResult<Idea>
      suspend fun vote(ideaId: String): ApiResult<Idea>
      suspend fun unvote(ideaId: String): ApiResult<Idea>
  }
  /** memberId → Name (alle Mitglieder). */
  interface MemberDirectory { suspend fun names(): ApiResult<Map<String, String>> }
  /** Abgleich-Stand der Ideen-Hinweise (ADR-0013). */
  interface IdeaNoticeStore {
      suspend fun read(memberId: String): IdeaSnapshot?
      suspend fun write(memberId: String, snapshot: IdeaSnapshot)
      suspend fun clear()
      /** Für die Zahl an der Leiste: Besitzer + Stand, `null` ohne Stand. */
      fun observe(): Flow<Pair<String, IdeaSnapshot>?>
  }
  interface IdeaNotifier { fun announce(notice: IdeaNotice) }
  interface LeisureSync { fun requestNow(); fun schedulePeriodic() }
  ```
  Use Cases (`operator fun invoke`, im Modul als `factory`):
  - `LoadIdeaBoardUseCase(repository, members)`: lädt Liste und Namen parallel (`coroutineScope { async … }`); Fehler der
    Liste → Failure; Namen-Fehler → leere Map (Fallback „Jemand“ im UI) — Muster `LoadManagedRewardsUseCase`.
  - `LoadIdeaUseCase(repository, members)` → `ApiResult<IdeaDetail>` mit `data class IdeaDetail(val idea: Idea, val names: Map<String,String>)`.
  - `SaveIdeaUseCase(repository, sync)`: `validateIdea` zuerst (`ApiResult.Failure(it)`), dann create/update mit getrimmten
    Werten (leere Notiz/Link → `null`); bei Erfolg `sync.requestNow()` (damit Kind-Entscheidungen gemeldet werden, REQ-LEIS-006).
  - `DeleteIdeaUseCase(repository)`.
  - `ReviewIdeaUseCase(repository, sync)`: `approve(idea)` → `repository.approve(idea.id, idea.version)`;
    `reject(idea, reason)` → `validateRejection` dann `repository.reject(idea.id, idea.version, reason.trim())`; nach Erfolg
    `sync.requestNow()` (Badge aktualisiert sich).
  - `VoteIdeaUseCase(repository)`: `toggle(idea, memberId)` → `unvote` wenn `hasVoted`, sonst `vote`.
- **MIRROR**: `gamification/domain/RewardUseCases.kt`.
- **GOTCHA**: Review nimmt die **ganze `Idea`** des geladenen Stands, nicht nur die ID, damit niemand versehentlich einen
  frisch geladenen Stand schickt.
- **VALIDATE**: `UseCasesTest` mit `FakeIdeaRepository` (merkt sich übergebene `seenVersion`), `FakeLeisureSync`:
  REQ-LEIS-002 (approve/reject schicken `version` unverändert, z. B. `"2026-12-12T10:00:00.120Z"`; leere Begründung →
  Validation ohne Aufruf), REQ-LEIS-001 (ungültiger Titel → kein Aufruf; Erfolg → `requestNow`), REQ-LEIS-005 (toggle).

### Task 5: Datenzugriff (Remote, Mapper, Namen)
- **ACTION**: `data/RemoteIdeaRepository.kt`, `data/RemoteMemberDirectory.kt`, `data/IdeaMappers.kt`, `data/Parsing.kt`.
- **IMPLEMENT**: `RemoteIdeaRepository(api: LeisureApi, json: Json)` mit `apiCall`/`apiCallNoContent`; Requests:
  `IdeaInput(title, emoji, note, link, setting, cost, duration)` (Enums per `ApiIdeaSetting.valueOf(it.name)`),
  `ApproveIdeaRequest(updatedAt = seenVersion)`, `RejectIdeaRequest(reason = reason, updatedAt = seenVersion)`.
  `ApiIdea.toDomain(): Idea?` → `null`, wenn `createdAt` unlesbar, `decidedAt` vorhanden aber unlesbar, oder ein Enum
  unbekannt; `version = updatedAt` (String unverändert). Liste über `mapAllOrNull`. `parseInstant`/`mapAllOrNull` als
  `internal` Kopie in `data/Parsing.kt`.
  `RemoteMemberDirectory(api: MembersApi, json)`: `apiCall(json, { api.listMembers() }) { r -> r.data?.associate { it.id to it.name } }`.
- **MIRROR**: `RemoteRewardRepository.kt`, `RewardMappers.kt`, `RemoteAttendanceRepository.kt:30`.
- **IMPORTS**: `de.familyplanner.api.client.LeisureApi`, `de.familyplanner.api.client.MembersApi`,
  `de.familyplanner.api.model.{IdeaInput, ApproveIdeaRequest, RejectIdeaRequest}`, `de.familyplanner.api.model.Idea as ApiIdea`
  (und `IdeaSetting/IdeaCost/IdeaDuration/IdeaStatus as Api…`).
- **GOTCHA**: Generierte Klassen und Parameternamen nach dem ersten Build in
  `android/core/api/build/generated/openapi/src/main/kotlin/de/familyplanner/api/model/` prüfen (Feldreihenfolge der
  Konstruktoren: benannte Argumente verwenden). `MembersApi` ist bereits in `networkModule` als `single` registriert —
  **nicht** erneut registrieren.
- **VALIDATE**: `RemoteIdeaRepositoryTest` (MockWebServer): Liste mit Enums/`null`-Feldern; Request-Body von approve enthält
  `"updatedAt":"2026-12-12T10:00:00.120Z"` exakt; reject-Body mit `reason`; 409 → `AppError.Conflict("Die Idee wurde inzwischen geändert")`;
  403 → `Forbidden`; delete 204 → `Success(Unit)`; kaputtes `createdAt` → `AppError.Server`. `RemoteMemberDirectoryTest` (oder im selben Test).

### Task 6: Hinweise – Regeln und Abgleich (REQ-LEIS-006)
- **ACTION**: `domain/notice/IdeaNotice.kt`, `IdeaNoticeRules.kt`, `SyncIdeaNoticesUseCase.kt`.
- **IMPLEMENT**:
  ```kotlin
  /** Stand je sichtbarer Idee beim letzten Abgleich. */
  data class IdeaSnapshot(val statuses: Map<String, IdeaStatus>, val syncedAt: Instant)
  sealed interface IdeaNotice {
      val ideaId: String
      data class Proposed(override val ideaId: String, val authorName: String?, val title: String, val emoji: String) : IdeaNotice
      data class Approved(override val ideaId: String, val title: String, val emoji: String) : IdeaNotice
      data class Rejected(override val ideaId: String, val title: String, val emoji: String, val reason: String?) : IdeaNotice
  }
  /** Ohne [previous] keine Hinweise (Basislinie, ADR-0013 Nr. 5). */
  fun ideaNotices(isParent: Boolean, memberId: String, previous: IdeaSnapshot?, current: List<Idea>, names: Map<String,String>): List<IdeaNotice>
  ```
  - Eltern: jede `PENDING`-Idee mit `authorId != memberId`, deren vorheriger Status nicht `PENDING` war (neu oder nach
    Änderung einer abgelehnten Idee) → `Proposed`.
  - Kind: nur eigene Ideen (`authorId == memberId`); vorher `PENDING` **oder** (vorher unbekannt **und**
    `decidedAt > previous.syncedAt`) → `APPROVED` ⇒ `Approved`, `REJECTED` ⇒ `Rejected` (mit Begründung).
  `SyncIdeaNoticesUseCase(sessions, repository, members, store, notifier, clock = Clock.system(BerlinZone))` mit `Mutex`,
  `awaitSession()` (eigene `internal`-Kopie), `IdeaSyncOutcome { SYNCED, UNREACHABLE, SIGNED_OUT }`; lädt `repository.list()`;
  Namen nur für Eltern und nur mit vorhandenem `previous` (`members.names()`, Fehler → leere Map); schreibt
  `IdeaSnapshot(current.associate { it.id to it.status }, clock.instant())`. `Unauthorized` → `store.clear()` + `SIGNED_OUT`.
- **MIRROR**: `SyncRewardNoticesUseCase.kt`, `RewardNoticeRules.kt`.
- **GOTCHA**: Eltern sehen auch eigene Ideen — die sind immer `APPROVED`, erzeugen also keine `Proposed`. Geänderte
  **wartende** Idee (bleibt `PENDING`) meldet nichts erneut.
- **VALIDATE**: `IdeaNoticeRulesTest` + `SyncIdeaNoticesUseCaseTest`: REQ-LEIS-006 (Basislinie ohne Meldung; neue Kinder-Idee
  → „Ben“; abgelehnt→wieder wartend → erneut gemeldet; Kind: freigegeben/abgelehnt mit Begründung; fremde Ideen melden
  dem Kind nichts; entschieden zwischen zwei Abgleichen ohne vorherigen Eintrag; nicht erreichbar → Stand unverändert;
  401 → Stand geleert).

### Task 7: Abgleich-Stand, Notifier, Worker
- **ACTION**: `data/StoredIdeaNotices.kt`, `IdeaNoticeStoreSerializer.kt`, `DataStoreIdeaNoticeStore.kt`, `AndroidIdeaNotifier.kt`, `WorkManagerLeisureSync.kt`.
- **IMPLEMENT**:
  - `@Serializable data class StoredIdeaNotices(version = 1, memberId: String? = null, syncedAtMillis: Long = 0, statuses: Map<String,String> = emptyMap())`,
    `toStored`/`toDomain` (unbekannte Status überspringen). Serializer: leer/kaputt/fremde Version → `defaultValue`.
    `DataStoreIdeaNoticeStore`: wie `DataStoreRedemptionNoticeStore`, plus
    `observe()` = `dataStore.data.map { it.toDomain() }.catch { emit(null) }` (IOException → `null`).
  - `AndroidIdeaNotifier(context)`: Kanal `CHANNEL_LEISURE = "leisure"` („Freizeit“), IDs `IDEA_ID_BASE = 300_000 + (ideaId.hashCode() and 0xFFFF)`,
    `OPEN_LEISURE_REQUEST_CODE = 3`, Intent-Extra `LeisureOpenRequests.EXTRA_OPEN_LEISURE`. Texte:
    `Proposed` → Titel „%1$s schlägt %2$s vor“ (Name oder „Ein Kind“, `"$emoji $title"`), Text „Tippe zum Prüfen“;
    `Approved` → „%1$s ist freigegeben“, Text „Alle sehen deine Idee jetzt“; `Rejected` → „%1$s wurde abgelehnt“, Text = Begründung oder „Ohne Begründung“.
  - `WorkManagerLeisureSync` + `LeisureSyncWorker` (Unique-Namen `leisure-sync-periodic`/`leisure-sync-now`, `CONNECTED`,
    Intervall `LeisureLimits.SYNC_INTERVAL_MINUTES`).
- **MIRROR**: gamification `data/*Redemption*`, `AndroidTaskNotifier.kt`, `WorkManagerTaskSync.kt`.
- **GOTCHA**: Nicht `200_000` verwenden (bereits doppelt belegt von Aufgaben-Erinnerungen und Belohnungen). `canNotify()`
  vor `notify` + `@Suppress("MissingPermission")` wie in Tasks.
- **VALIDATE**: `DataStoreIdeaNoticeStoreTest` (Muster `DataStoreRedemptionNoticeStoreTest`: fremder Besitzer → `null`,
  clear, kaputte Datei → leer, `observe`).

### Task 8: Badge und Open-Request
- **ACTION**: `ui/PendingIdeasBadge.kt`, `LeisureOpenRequests.kt`.
- **IMPLEMENT**: `class PendingIdeasBadge(store: IdeaNoticeStore, sessions: SessionStore)` mit
  `val count: Flow<Int> = combine(sessions.state, store.observe()) { … nur PARENT und Besitzer == memberId → pendingCount(snapshot.statuses) sonst 0 }`.
  `LeisureOpenRequests` = Kopie von `TaskOpenRequests` mit `EXTRA_OPEN_LEISURE = "de.familyplanner.android.OPEN_LEISURE"`.
- **MIRROR**: `tasks/ui/ReviewBadge.kt`, `TaskOpenRequests.kt`.
- **VALIDATE**: `PendingIdeasBadgeTest`: Eltern 2 wartende → 2; Kind → 0; fremder Besitzer → 0.

### Task 9: Ideenliste (ViewModel + Screen)
- **ACTION**: `ui/list/IdeaListViewModel.kt`, `IdeaListScreen.kt`, `IdeaFilterRow.kt`, `IdeaRows.kt`, `ui/RejectIdeaDialog.kt`, `ui/Labels.kt`.
- **IMPLEMENT**:
  ```kotlin
  data class IdeaListUiState(
      val board: IdeaBoard? = null, val memberId: String = "", val isParent: Boolean = false,
      val filter: IdeaFilter = IdeaFilter(), val isLoading: Boolean = true, val error: AppError? = null,
      val busyIdeaId: String? = null, val rejecting: Idea? = null, val rejectReason: String = "", val actionError: AppError? = null,
  ) { val sections: IdeaSections? get() = board?.let { ideaSections(it.ideas, memberId, isParent, filter) } }
  sealed interface IdeaListEvent { Refresh; SetFilter(IdeaFilter); ToggleVote(Idea); Approve(Idea); StartReject(Idea);
      RejectReasonChanged(String); ConfirmReject; DismissDialog }
  class IdeaListViewModel(sessions: SessionStore, load: LoadIdeaBoardUseCase, review: ReviewIdeaUseCase, vote: VoteIdeaUseCase)
  ```
  - Rolle/`memberId` aus `sessions.current` (wie `BoardViewModel`).
  - `ToggleVote`: bei Erfolg Idee in `board.ideas` ersetzen und `byPopularity()` anwenden (kein Reload); Fehler → `onFailure`.
  - `Approve`/`ConfirmReject` über `run { … }` wie `ManageRewardsViewModel`; **409 → Liste neu laden und Meldung
    `leisure_review_stale`** („Die Idee wurde inzwischen geändert. Bitte noch einmal ansehen.“) statt Servertext; `NotFound` → neu laden.
  - Screen `IdeaListRoute(onOpen: (String) -> Unit, onCreate: () -> Unit)`: `LifecycleEventEffect(ON_RESUME) { Refresh }`,
    `PullToRefreshBox`, `LazyColumn` mit: Titel „Freizeit“, Button „Idee vorschlagen“, Abschnitt „Warten auf Freigabe“
    (Eltern; Zeile `emoji title · von Name` + Ablehnen/Freigeben, ganze Zeile tippbar), „Meine Vorschläge“ (Kind; Status
    „wartet auf Freigabe“ bzw. „abgelehnt: <Begründung>“), Filterzeilen (`FilterChip`s in `FlowRow` oder horizontal scrollbar),
    freigegebene Ideen (Zeile: `emoji title`, „👍 n“, Namen kommagetrennt in `voterIds`-Reihenfolge, Knopf 👍 mit
    `contentDescription` „👍 geben“/„👍 zurücknehmen“, `selected`-Optik wenn `hasVoted`), leerer Zustand „Noch keine Ideen —
    schlag die erste vor!“ bzw. bei Filter „Keine Idee passt zum Filter“, Abschnitt „Abgelehnt“ (Eltern).
  - `Labels.kt`: `@StringRes fun IdeaSetting.labelRes()`, `IdeaCost.labelRes()` (kostenlos/€/€€), `IdeaDuration.labelRes()`,
    `fun ideaLabel(emoji, title) = "$emoji $title"`, `@Composable fun names(ids, names): String` mit Fallback `leisure_someone`.
- **MIRROR**: `ManageRewardsViewModel.kt`, `ManageRewardsScreen.kt`, `RejectRedemptionDialog.kt` (Begründung mit Zähler).
- **GOTCHA**: `FlowRow` braucht `@OptIn(ExperimentalLayoutApi::class)` je nach Compose-Version — sonst `LazyRow`. Keys in
  `LazyColumn` je Abschnitt präfixen (`"pending-${id}"`, `"idea-${id}"`), da dieselbe ID nicht doppelt vorkommt, aber
  Abschnittsköpfe eindeutige Keys brauchen. Nur ein Request gleichzeitig (`busyIdeaId`/`isBusy`).
- **VALIDATE**: `IdeaListViewModelTest` (REQ-LEIS-004/005/002: Abschnitte, Filter, 👍 sortiert um, Freigabe schickt
  geladene Version, 409 lädt neu + Meldung, Validierung bleibt im Dialog); `IdeaScreensTest` (Robolectric: Reihenfolge
  3/1/0 mit Namen, Eltern sehen „Warten auf Freigabe“ oben, Kind sieht „Meine Vorschläge“ mit Begründung, Filterchip
  blendet aus, 👍-Knopf sendet Event).

### Task 10: Detailseite
- **ACTION**: `ui/detail/IdeaDetailViewModel.kt`, `IdeaDetailScreen.kt`.
- **IMPLEMENT**: Args `IdeaDetailArgs(ideaId)`; State `detail: IdeaDetail?`, `isLoading`, `error`, `isBusy`, `confirmDelete`,
  `rejecting`, `rejectReason`, `actionError`, `deleted: Boolean` (→ `onDone()` via `LaunchedEffect`). Zeigt: Symbol+Titel,
  „von <Autor>“, Status (wartet/abgelehnt mit Begründung), Angaben (Ort/Kosten/Dauer als Text), Notiz, Link als
  `TextButton` (`LocalUriHandler.openUri`; `IllegalArgumentException`/`ActivityNotFoundException` → Meldung
  „Link kann nicht geöffnet werden“), 👍-Zeile mit Namen und Knopf (nur `canVote`), Knöpfe „Ändern“ (`canEdit`),
  „Löschen“ (`canDelete`, `ConfirmDialog`), für Eltern bei `PENDING` Ablehnen/Freigeben (wie Liste, gleiche 409-Behandlung).
  Kind, eigene freigegebene Idee: Hinweis „Freigegebene Ideen können nur Eltern ändern.“
- **MIRROR**: `ManageRewardsViewModel` (`run`/`onFailure`), `ConfirmDialog` aus `core:ui`.
- **GOTCHA**: `NotFound` beim Laden (Idee gelöscht/unsichtbar) → Meldung + Button „Zurück“, kein Endlos-Laden.
- **VALIDATE**: `IdeaDetailViewModelTest` + Screen-Tests: REQ-LEIS-003 (Buttons je Rolle/Status; Löschen → `deleted`),
  REQ-LEIS-002 (Freigeben schickt `version`), REQ-LEIS-005.

### Task 11: Formular anlegen/ändern
- **ACTION**: `ui/edit/IdeaEditViewModel.kt`, `IdeaEditScreen.kt`.
- **IMPLEMENT**: Args `IdeaEditArgs(ideaId: String?)`; bei ID Idee laden (`LoadIdeaUseCase`) → `IdeaDraft.of`. Events:
  `TitleChanged`, `EmojiChanged`, `NoteChanged`, `LinkChanged` (jeweils `take(LIMIT)`), `SettingChanged(IdeaSetting?)`,
  `CostChanged`, `DurationChanged` (erneutes Antippen des gewählten Chips wählt ab → `null`), `Save`. State: `draft`,
  `isChild`, `wasRejected`, `isLoading`, `isSaving`, `error`, `saved`. Hinweise: Kind beim Anlegen „Deine Idee sehen die
  anderen, sobald Mama oder Papa sie freigegeben haben.“ — neutral formulieren: „… sobald ein Elternteil sie freigegeben
  hat.“; Kind bei abgelehnter Idee „Nach dem Speichern wartet die Idee erneut auf Freigabe.“ Felder mit Zählern
  (`leisure_counter` „%1$d/%2$d“), Link-Tastatur `KeyboardType.Uri`, Speichern-Button `enabled = draft.canSubmit && !isSaving`.
  Servervalidierung (400) → `error` anzeigen, Formular bleibt.
- **MIRROR**: `tasks/ui/catalog/CatalogEditViewModel.kt` / `CatalogEditScreen.kt` (eigene Seite statt Dialog), Eingabe-Begrenzung wie `ManageRewardsViewModel.onDraftEvent`.
- **GOTCHA**: `SaveIdeaUseCase` trimmt; leere Notiz/Link als `null` senden (sonst 400 bei Link `""`? — Backend wandelt
  leer in `null`, trotzdem `null` senden, damit „Ändern ersetzt alle Felder“ eindeutig ist).
- **VALIDATE**: `IdeaEditViewModelTest`: REQ-LEIS-001 (Kind legt an → `saved`, `sync.requestNow`; ungültiger Link → kein
  Aufruf), REQ-LEIS-003 (abgelehnte Idee laden zeigt Hinweis; Speichern ruft `update`); Chip ab-/anwählen.

### Task 12: Navigation und Koin-Modul
- **ACTION**: `LeisureNavigation.kt`, `LeisureModule.kt`, `res/values/strings.xml`, `res/drawable/ic_stat_leisure.xml`.
- **IMPLEMENT**:
  ```kotlin
  /** Hauptbereich „Freizeit“ (ADR-0021): die Ideenliste. */
  @Serializable data object LeisureHomeRoute
  @Serializable data class IdeaDetailRoute(val ideaId: String)
  /** [ideaId] `null` = neue Idee. */
  @Serializable data class IdeaEditRoute(val ideaId: String? = null)
  fun NavGraphBuilder.leisureGraph(navController: NavHostController) {
      composable<LeisureHomeRoute> { IdeaListRoute(onOpen = { navController.navigate(IdeaDetailRoute(it)) }, onCreate = { navController.navigate(IdeaEditRoute()) }) }
      composable<IdeaDetailRoute> { e -> IdeaDetailRoute(IdeaDetailArgs(e.toRoute<IdeaDetailRoute>().ideaId), onEdit = { navController.navigate(IdeaEditRoute(it)) }, onDone = { navController.popBackStack() }) }
      composable<IdeaEditRoute> { e -> IdeaEditRoute(IdeaEditArgs(e.toRoute<IdeaEditRoute>().ideaId), onDone = { navController.popBackStack() }) }
  }
  ```
  Koin: `single { get<Retrofit>().create(LeisureApi::class.java) }`, `single<IdeaRepository> { RemoteIdeaRepository(get(), get()) }`,
  `single<MemberDirectory> { RemoteMemberDirectory(get(), get()) }`, `single<IdeaNoticeStore>` mit
  `DataStoreFactory.create(IdeaNoticeStoreSerializer(get()), produceFile = { androidContext().dataStoreFile("leisure_notices.json") })`,
  `single<IdeaNotifier> { AndroidIdeaNotifier(androidContext()) }`, `single<LeisureSync> { WorkManagerLeisureSync(androidContext()) }`,
  `single { SyncIdeaNoticesUseCase(get(), get(), get(), get(), get()) }` (single wegen Mutex), `single { LeisureOpenRequests() }`,
  `single { PendingIdeasBadge(get(), get()) }`, Use Cases als `factory`, `viewModel { … }` / `viewModel { params -> … }`.
- **MIRROR**: `TasksModule.kt`, `TasksNavigation.kt`.
- **GOTCHA**: Route-Composable und Route-Klasse heißen in Tasks gleich (`AssignRoute`) — in `leisure` die Composables
  `IdeaListRoute`, `IdeaDetailScreenRoute`/`IdeaEditScreenRoute` nennen, falls Namenskonflikte mit den `@Serializable`-Routen
  entstehen (Tasks löst das über Pakete: Composable in `ui.assign`, Route-Klasse im Wurzelpaket). Genau eine DataStore-Instanz je Datei.
- **VALIDATE**: `LeisureModuleTest` (Muster `GamificationModuleTest`: alle ViewModels und `SyncIdeaNoticesUseCase` aus dem Graphen; Overrides für Store/Notifier/Sync).

### Task 13: App verdrahten (ADR-0021)
- **ACTION**: `TopLevelDestination.kt`, `AppNavHost.kt`, `FamilyPlannerApp.kt`, `MainActivity.kt`, `app/res/values/strings.xml`.
- **IMPLEMENT**:
  - Enum: `LEISURE(LeisureHomeRoute, R.string.nav_leisure, Icons.Filled.Star)` zwischen `TASKS` und `ME` (Icon aus
    `material-icons-core`; `Star` ist dort enthalten — kein Extended-Icon nötig). `topLevelDestinations(role)` =
    `listOf(TODAY, MEALS, TASKS, LEISURE, if PARENT FAMILY else ME)`; KDoc „ADR-0014, ADR-0021“.
  - Strings: `nav_leisure` „Freizeit“, `nav_badge_pending_ideas` „%1$d warten auf Freigabe“.
  - `AppNavigationBar`: Badge-Beschreibung je Ziel statt fest `nav_badge_review` — `badges: Map<TopLevelDestination, Int>`
    bleibt, die Beschreibung wählt `TASKS → nav_badge_review`, `LEISURE → nav_badge_pending_ideas` (kleine `when`-Funktion
    `badgeDescriptionRes(destination)`).
  - `AppNavHost.MainHost`: Parameter `leisureRequests: LeisureOpenRequests = koinInject()`, `pendingIdeas: PendingIdeasBadge = koinInject()`;
    `LaunchedEffect` wie `openTasks` → `navigateToTopLevel(LEISURE)`; `badges = mapOf(TASKS to reviews, LEISURE to ideas)`;
    `leisureGraph(navController)` im `NavHost`.
  - `FamilyPlannerApp`: `leisureModule` in `modules(...)`, `get<LeisureSync>().schedulePeriodic()`.
  - `MainActivity`: `onStart` `get<LeisureSync>().requestNow()`; `receiveOpenLeisure(intent)` in `onCreate` (bei
    `savedInstanceState == null`) und `onNewIntent`, Kommentar „ADR-0013: Tippen auf einen Ideen-Hinweis öffnet Freizeit.“
- **MIRROR**: bestehende Tasks-Verdrahtung in denselben Dateien.
- **GOTCHA**: `AppNavHostTest` startet Koin selbst — dort `single { LeisureOpenRequests() }`, `single { PendingIdeasBadge(…) }`
  mit In-Memory-Store und die `IdeaListViewModel`-Factory mit Fakes ergänzen, sonst schlägt **jeder** Test fehl, sobald
  `MainHost` sie injiziert.
- **VALIDATE**: `MainDestinationsTest`: Kind `[TODAY, MEALS, TASKS, LEISURE, ME]`, Eltern `[…, LEISURE, FAMILY]`
  (Testnamen auf `REQ-LEIS-004 …`/ADR-0021 anpassen, bestehende REQ-TASK-001-Tests aktualisieren). `AppNavHostTest`: fünf
  Bereiche sichtbar; Tippen auf „Freizeit“ zeigt „Idee vorschlagen“; Eltern-Badge „2 warten auf Freigabe“ aus
  vorbefülltem Store; Kind ohne Badge; `leisureRequests.request()` öffnet Freizeit und leert den Wunsch (REQ-LEIS-006).

### Task 14: Dokumentation
- **ACTION**: Doku nachziehen.
- **IMPLEMENT**:
  - `docs/03-design/leisure.md`: Titel „Freizeit-Ideen (Backend und App)“; „Abgedeckte Anforderungen“ auf 1a+1b; neuer
    Abschnitt **App (`feature:leisure`)**: Bildschirme, Filterregeln (EITHER passt zu drinnen/draußen; ohne Angabe
    ausgeblendet; nur freigegebene gefiltert), lokale Neusortierung nach 👍, `version` = `updatedAt` unverändert und
    409-Verhalten, Namen über `/members`, Hinweisregeln (Eltern/Kind, Basislinie), Abgleich-Datei `leisure_notices.json`,
    Badge, Navigation (ADR-0021). Kaputten Link `0013-app-background-notifications.md` → `0013-local-reminders-and-status-sync.md`.
    Tests um die App-Tests ergänzen.
  - `docs/04-verification/traceability.md`: Zeilen REQ-LEIS-001–006: App-Unit-/UI-Tests eintragen
    (`ValidationTest`, `IdeaRulesTest`, `UseCasesTest`, `IdeaListViewModelTest`, `IdeaScreensTest`, `IdeaNoticeRulesTest`,
    `SyncIdeaNoticesUseCaseTest`, `AppNavHostTest`), E2E-Spalte „Abnahme Testhandys“, Status „umgesetzt (1a+1b)“.
  - `docs/01-requirements/leisure.prd.md`: Phasenzeile 1 → `complete`, PRP-Spalte um Plan/Bericht 1b ergänzen.
  - `android/README.md`: Modulliste um `feature:tasks`, `feature:gamification`, `feature:leisure` (Freizeit-Ideen).
- **VALIDATE**: Links per `grep -n "0021\|0013-" docs/03-design/leisure.md` prüfen.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `ValidationTest` REQ-LEIS-001 | Titel `""`, 41 Zeichen, `"  Eis "`; Link `ftp://x`, `https://`, `HTTPS://a.de` | Fehler / Fehler / ok getrimmt; Fehler / Fehler / ok | ja |
| `IdeaRulesTest` REQ-LEIS-004 | 👍 3/1/0, Gleichstand | Reihenfolge 3,1,0; neuere zuerst | ja |
| `IdeaRulesTest` Filter | drinnen + kostenlos; Idee `EITHER`, Idee ohne Ort | `INDOOR`/`EITHER` mit `FREE`; ohne Angabe raus | ja |
| `IdeaRulesTest` Rechte REQ-LEIS-003 | Kind/Eltern × Status × Autor | `canEdit`/`canDelete`/`canReview` wie Rechte-Tabelle | ja |
| `UseCasesTest` REQ-LEIS-002 | approve mit `version = "2026-12-12T10:00:00.120Z"` | Repository erhält exakt diesen String | – |
| `UseCasesTest` REQ-LEIS-002 | reject `"  "` | Validation, kein Aufruf | ja |
| `RemoteIdeaRepositoryTest` | 409 auf approval | `AppError.Conflict` mit Servermeldung | ja |
| `IdeaNoticeRulesTest` REQ-LEIS-006 | `previous = null` | keine Hinweise | ja |
| `IdeaNoticeRulesTest` | Eltern: neue PENDING von Ben | `Proposed("Ben", …)` | – |
| `IdeaNoticeRulesTest` | Kind: PENDING→REJECTED „Zu teuer für dieses Jahr“ | `Rejected` mit Begründung | – |
| `SyncIdeaNoticesUseCaseTest` | Netz weg | `UNREACHABLE`, Stand unverändert, keine Meldung | ja |
| `PendingIdeasBadgeTest` | Eltern, 2 PENDING im Stand | 2 | – |
| `IdeaListViewModelTest` | Freigeben → 409 | Liste neu geladen, Meldung „inzwischen geändert“ | ja |
| `IdeaListViewModelTest` | 👍 auf Idee mit 1 → Antwort 2 | Idee rutscht vor Idee mit 1 | – |
| `IdeaEditViewModelTest` | Kind ändert abgelehnte Idee | Hinweis sichtbar; `update` aufgerufen | – |
| `IdeaScreensTest` (Robolectric) | Board Eltern/Kind | Abschnitte, Namen, Buttons | – |
| `AppNavHostTest` | Rolle Kind/Eltern | 5 Bereiche, Badge nur Eltern, Hinweis öffnet Freizeit | – |

### Edge Cases Checklist
- [x] Leere Liste / Filter ohne Treffer (eigene Texte)
- [x] Maximale Längen (Titel 40, Symbol 16, Notiz 500, Link 500, Begründung 200 — Eingabe gekappt, Zähler)
- [x] Ungültige Werte (Link ohne http/https/Host; unbekannte Enums vom Server → Serverfehler statt halber Liste)
- [x] Gleichzeitiger Zugriff (Kind ändert während Eltern prüfen → 409 → neu laden; Abgleich-Mutex)
- [x] Netzwerkfehler (Liste zeigt Fehler + Pull-to-refresh; Abgleich bleibt still)
- [x] Keine Berechtigung (403 → Meldung; UI blendet nicht erlaubte Knöpfe aus)
- [x] Idee verschwunden (404 beim Öffnen/Handeln → neu laden bzw. Zurück)
- [x] Benachrichtigungen verweigert (Notifier tut nichts)

---

## Validation Commands

Alle in `android/`.

### Static Analysis
```bash
./gradlew ktlintCheck detekt lintDebug
```
EXPECT: keine Funde (bei detekt `TooManyFunctions`/`LongParameterList`: Dateien teilen wie in gamification, nicht unterdrücken).

### Unit Tests
```bash
./gradlew :feature:leisure:testDebugUnitTest :app:testDebugUnitTest
```
EXPECT: alle grün.

### Full Test Suite + Coverage + Build (wie CI)
```bash
./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: grün, Kover ≥ 80 %.

### Database Validation
Nicht nötig — keine Backend-/Schemaänderung.

### Manual Validation (Testinstanz/Emulator, siehe `android/README.md` „Gegen ein lokales Backend“)
- [ ] Kind-Handy: Idee „🧗 Kletterhalle“ anlegen → steht unter „Meine Vorschläge – wartet auf Freigabe“; zweites Kind sieht sie nicht.
- [ ] Eltern-Handy: nach Abgleich Benachrichtigung „Ben schlägt 🧗 Kletterhalle vor“, Zahl an „Freizeit“; Tippen öffnet Freizeit.
- [ ] Kind ändert die Idee, danach Eltern geben den alten Stand frei → Meldung „inzwischen geändert“, Liste neu geladen; erneut freigeben klappt.
- [ ] Ablehnen mit „Zu teuer für dieses Jahr“ → Kind erhält Hinweis mit Begründung; Kind ändert → wartet erneut, Eltern erneut benachrichtigt.
- [ ] 👍 geben/zurücknehmen, Namen erscheinen, Reihenfolge springt; Filter drinnen + kostenlos.
- [ ] Löschen (Autor, Eltern), Link öffnet Browser.
- [ ] Fünf Leisten-Beschriftungen auf dem kleinsten Familienhandy lesbar.

---

## Acceptance Criteria
- [ ] Tasks 1–14 erledigt
- [ ] Validierungsbefehle grün (inkl. `koverVerifyDebug`)
- [ ] Tests mit REQ-IDs im Namen, Traceability nachgeführt
- [ ] Freigeben/Ablehnen schicken `updatedAt` unverändert; 409 führt zu Neuladen
- [ ] Leiste mit fünf Bereichen gemäß ADR-0021, Badge nur Eltern
- [ ] Manuelle Abnahme auf Testhandys (kann nach dem PR erfolgen; im Bericht vermerken)

## Completion Checklist
- [ ] Muster aus `gamification`/`tasks` befolgt (UiState/Event, `run`/`onFailure`, Abgleich mit Mutex, DataStore-JSON)
- [ ] Keine Abhängigkeit `feature:leisure` → andere Feature-Module (ADR-0001)
- [ ] Keine magischen Zahlen (Grenzen in `LeisureLimits`, IDs/Request-Codes als Konstanten)
- [ ] Keine `!!`, unveränderliche States (`copy`)
- [ ] Moduldesign, Traceability, PRD, README aktualisiert
- [ ] Bericht `.claude/PRPs/reports/freizeit-ideen-app-report.md`, Plan nach `plans/completed/`

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| `AppNavHostTest` bricht durch neue Injektionen in `MainHost` | H | M | Koin-Setup im Test zuerst erweitern (Task 13 GOTCHA) |
| Fünf Leisten-Einträge zu eng | M | L | Ein-Wort-Labels; Abnahme auf Testhandy; ADR-0021 Konsequenzen |
| Kind-Entscheidung verpasst, wenn Anlage und Entscheidung zwischen zwei Abgleichen liegen | M | M | `decidedAt > syncedAt`-Regel + `requestNow()` nach Anlegen |
| Detekt-Grenzen (Funktionen je Datei, Parameter) bei ViewModels | M | L | Dateien teilen (Rows, FilterRow, Dialog), Use-Case-Bündel wie `CatalogUseCases` |
| Generierte Modellnamen kollidieren mit Domänennamen (`Idea`, `IdeaStatus`) | H | L | Import-Aliase `as ApiIdea` usw. |

## Notes
- **ADR-Nummer:** Die Aufgabe nannte „ADR-0014“ — die existiert schon (Hauptnavigation, max. fünf Bereiche). Die neue
  Entscheidung ist daher **ADR-0021** und ergänzt ADR-0014; ADR-0014 trägt einen Verweis im Status.
- **Gefundener Altfehler:** `AndroidRewardNotifier.REWARD_ID_BASE = 200_000` und `AndroidTaskNotifier.REMINDER_ID_BASE = 200_000`
  überschneiden sich → eine Belohnungsmeldung kann eine Aufgaben-Erinnerung ersetzen. Nicht Teil dieses Plans; Leisure nutzt 300_000.
- Phase 2 hängt den Kalender per Slot in „Freizeit“ (Umschalter *Ideen | Kalender*); die Route `LeisureHomeRoute` bleibt
  Hauptziel, ein Wrapper in `app` kann später beide Inhalte zeigen.
- Umsetzung in einer **neuen Session** (Sonnet): `/ecc:prp-implement .claude/PRPs/plans/freizeit-ideen-app.plan.md`.
