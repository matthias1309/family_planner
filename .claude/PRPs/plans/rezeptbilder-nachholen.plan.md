# Plan: Rezeptbilder — Nachholen für bestehende Rezepte (Phase 10c)

## Summary
Eltern starten in der Rezeptliste „Bilder nachholen“. Die App geht nacheinander alle Rezepte **ohne Bild mit
Quell-URL** durch: Seite per unsichtbarer WebView laden (wie beim Import), schema.org-`image` lesen, Bild ohne Token
herunterladen, verkleinern, zum Pi hochladen. Fortschritt ist sichtbar, der Lauf ist abbrechbar; am Ende stehen
„X ergänzt, Y ohne Bild“ und eine Liste der Rezepte ohne Bild mit Grund, von der aus der Rezept-Editor zum Foto-Setzen
öffnet (REQ-MEAL-078/079, ADR-0020).

## User Story
Als Elternteil möchte ich für alle schon gespeicherten Rezepte die Bilder in einem Rutsch nachholen und sehen, wo es
nicht geklappt hat, damit die ganze Sammlung Bilder bekommt, ohne jedes Rezept neu zu importieren.

## Problem → Solution
Vor Phase 10 importierte Rezepte haben kein Bild, obwohl die Quell-URL gespeichert ist → Eltern-Knopf, der die
Bausteine aus 10b (JSON-LD-Bild, Downloader, Shrinker, Upload) über alle Kandidaten laufen lässt.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 10c — Rezeptbilder nachholen (REQ-MEAL-078, REQ-MEAL-079)
- **Estimated Files**: ~10
- **Voraussetzung**: 10a und 10b gemergt (Backend deployt; `ImageDownloader`, `ImageShrinker`,
  `SetRecipeImageUseCase`, `readJsonLdRecipe` mit `imageUrl` vorhanden).

---

## UX Design

### Before
```
Rezepte (Eltern)
┌──────────────────────────────┐
│ [Suche]                      │
│ [🍽] Linsensuppe           › │
│ [Neues Rezept]               │
└──────────────────────────────┘
```

### After
```
Rezepte (Eltern)                 Bilder nachholen                    Fertig
┌──────────────────────────┐    ┌───────────────────────────┐      ┌───────────────────────────────┐
│ [Suche]                  │    │ Lade Bild für             │      │ 9 Bilder ergänzt, 3 ohne Bild │
│ …                        │ →  │ „Lauch-Carbonara“         │  →   │ Linsensuppe – keine Quelle  › │
│ [Neues Rezept]           │    │ ████████░░░  8 von 12     │      │ Pizza – kein Bild gefunden  › │
│ [Bilder nachholen]       │    │ [Abbrechen]               │      │ Chili – Seite nicht erreichb.›│
└──────────────────────────┘    └───────────────────────────┘      │ [Erneut versuchen] [Fertig]   │
                                                                     └───────────────────────────────┘
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Rezeptliste (Eltern, nicht `pick`) | „Neues Rezept“ | + „Bilder nachholen“ | Kinder/Auswahl: kein Knopf |
| Neuer Screen „Bilder nachholen“ | – | Fortschritt, Abbrechen, Ergebnisliste | Lauf startet beim Öffnen |
| Ergebnis-Eintrag | – | öffnet Rezept-Editor (Foto aufnehmen/wählen, REQ-MEAL-076) | |
| Zurück/Abbrechen | – | Lauf endet; Hochgeladenes bleibt | REQ-MEAL-078 |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `.claude/PRPs/plans/completed/rezeptbilder-app.plan.md` (nach 10b) bzw. dessen Bericht | all | Bausteine und deren tatsächliche Namen |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipes/RecipeListViewModel.kt` | all | State, `isParent`, `pick`, Cache-Laden |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipes/RecipeListScreen.kt` | 61–94 | Knopf-Platzierung (`canCreate`) |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/WebRecipeSource.kt`, `WebViewPageScriptLoader.kt` | all | Seite laden, Timeout 20 s, Fehler → `null` |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/RecipeImport.kt` | all | `RecipeSource`, `SourceResult` |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/MealsNavigation.kt` | 55–75, 186–200 | Routen (typsichere `@Serializable`-Routes) |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/UseCases.kt` | all | `LoadRecipesUseCase`, `LoadRecipeUseCase` |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/MealsModule.kt` | 120–196 | Koin |
| P2 | `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals/fakes/ImportFakes.kt`, `RecipeFakes.kt` | all | Fakes |

## External Documentation

No external research needed — feature uses established internal patterns (WebView-Import aus 5c, Bausteine aus 10b).

---

## Patterns to Mirror

### VIEWMODEL mit abbrechbarem Job
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipes/RecipeListViewModel.kt:50-75
```kotlin
    private var loadJob: Job? = null
    private fun load() {
        loadJob?.cancel()
        val cached = recipes.list.cached()
        _state.update { it.copy(isLoading = true, error = null, recipes = cached ?: it.recipes) }
        loadJob = viewModelScope.launch {
            when (val result = recipes.list()) {
                is ApiResult.Success -> _state.update { it.copy(isLoading = false, recipes = result.data) }
                is ApiResult.Failure -> _state.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }
```

### SOURCE-ERGEBNIS als sealed Type
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/RecipeImport.kt:14-27
```kotlin
enum class RecipeImportError { NO_LINK, UNREACHABLE, NO_RECIPE }
sealed interface SourceResult {
    data class Found(val recipe: SourceRecipe) : SourceResult
    data object NotFound : SourceResult
    data object Unreachable : SourceResult
}
```

### ROLLEN in der UI
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipes/RecipeListViewModel.kt:26-31
```kotlin
    val isParent: Boolean = false,
    val pick: Boolean = false,
) { val canCreate: Boolean get() = isParent && !pick }
```

### TEST_STRUCTURE
ViewModel-Tests mit Fakes + `runTest`/Turbine wie `ui/RecipeViewModelsTest.kt`; Fake-Quelle `FakeRecipeSource`
(`ImportFakes.kt:71`) liefert je URL ein `SourceResult`.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `feature/meals/.../domain/recipe/BackfillRecipeImages.kt` | CREATE | Use-Case als `Flow<BackfillProgress>`, Ergebnis-/Grund-Typen |
| `feature/meals/.../ui/recipes/RecipeImageBackfillViewModel.kt` | CREATE | State, Start/Abbrechen/Erneut |
| `feature/meals/.../ui/recipes/RecipeImageBackfillScreen.kt` | CREATE | Fortschritt + Ergebnisliste |
| `feature/meals/.../ui/recipes/RecipeListViewModel.kt`, `RecipeListScreen.kt` | UPDATE | `canBackfill`, Knopf, Callback |
| `feature/meals/.../MealsNavigation.kt` | UPDATE | Route `RecipeImageBackfillRoute`, Navigation zum Editor |
| `feature/meals/.../MealsModule.kt` | UPDATE | Koin |
| `feature/meals/src/main/res/values/strings.xml` | UPDATE | Texte, Plurals |
| Tests: `domain/recipe/BackfillRecipeImagesTest.kt`, `ui/RecipeImageBackfillViewModelTest.kt`, `ui/RecipeImageBackfillScreenTest.kt`, `RecipeScreensTest` (Knopf) | CREATE/UPDATE | TDD |
| `android/README.md`, `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/meals.prd.md` | UPDATE | Abnahme, V-Modell, Phase 10 → complete nach Abnahme |

## NOT Building

- Hintergrund-Nachholen (WorkManager) — PRD „Later“.
- Merken von Fehlversuchen (Server oder App) — jeder Lauf versucht alle Kandidaten erneut (REQ-MEAL-079).
- Parallele Downloads — bewusst nacheinander (eine WebView, schont Quelle und Rate-Limit).
- Neue API — 10c nutzt nur Endpunkte aus 10a.

---

## Step-by-Step Tasks

### Task 1: Use-Case `BackfillRecipeImagesUseCase` (REQ-MEAL-078/079)
- **ACTION**: `domain/recipe/BackfillRecipeImages.kt`.
- **IMPLEMENT**:
  ```kotlin
  enum class BackfillFailure { NO_SOURCE, UNREACHABLE, NO_IMAGE, IMAGE_UNREADABLE, UPLOAD_FAILED }
  data class BackfillMiss(val recipeId: String, val name: String, val reason: BackfillFailure)
  sealed interface BackfillProgress {
      data class Running(val done: Int, val total: Int, val currentName: String) : BackfillProgress
      data class Finished(val added: Int, val misses: List<BackfillMiss>) : BackfillProgress
  }
  class BackfillRecipeImagesUseCase(
      private val list: LoadRecipesUseCase, private val load: LoadRecipeUseCase, private val source: RecipeSource,
      private val downloader: ImageDownloader, private val setImage: SetRecipeImageUseCase,
  ) { operator fun invoke(): Flow<BackfillProgress> = flow { … } }
  ```
  Ablauf: Liste laden (Fehler → `Finished(0, emptyList())` und Fehler über separaten Rückgabewert oder
  `BackfillProgress.Failed(AppError)` — als dritten Fall ergänzen); Kandidaten = `imageId == null`, nach Name sortiert;
  je Kandidat: Rezept laden → `sourceUrl` leer → `NO_SOURCE`; `source.read(url)`: `Unreachable` → `UNREACHABLE`,
  `NotFound` oder `imageUrl == null` → `NO_IMAGE`; Download `null` → `IMAGE_UNREADABLE`; `setImage(recipeId, bytes)`
  Failure → bei `AppError.Network/Certificate` **Lauf abbrechen** mit `Failed` (Heimnetz weg), sonst `UPLOAD_FAILED`.
  Vor jedem Kandidaten `Running(done, total, name)` emittieren. Abbruch über Coroutine-Cancel (Flow-Collector im
  ViewModel), keine eigene Flagge.
- **GOTCHA**: `SetRecipeImageUseCase` aus 10b verkleinert bereits (Shrinker) — nicht doppelt verkleinern; tatsächliche
  Signatur aus dem 10b-Bericht übernehmen. `RecipeSource.read` braucht `Dispatchers.Main` intern (WebView) — der
  Use-Case selbst bleibt dispatcher-frei.
- **VALIDATE**: `BackfillRecipeImagesTest` mit Fakes:
  `REQ-MEAL-078 only recipes without image and with source are fetched`,
  `REQ-MEAL-078 progress counts up and recipes with image stay untouched`,
  `REQ-MEAL-079 misses carry reasons (no source, unreachable, no image, unreadable)`,
  `REQ-MEAL-079 failed recipe is tried again in the next run`,
  `REQ-MEAL-078 network loss to the Pi stops the run and keeps uploaded images`.

### Task 2: ViewModel
- **ACTION**: `ui/recipes/RecipeImageBackfillViewModel.kt`.
- **IMPLEMENT**: `data class RecipeImageBackfillUiState(val running: Boolean, val done: Int, val total: Int,
  val currentName: String?, val added: Int?, val misses: List<BackfillMiss>, val error: AppError?)`, Events `Cancel`,
  `Retry`. Startet beim Erzeugen (nur wenn Elternteil, sonst `error = AppError.Forbidden`); `Cancel` → Job abbrechen,
  `running = false`, bisherige Zahl „ergänzt“ zeigen; `Retry` → neuer Lauf.
- **MIRROR**: VIEWMODEL mit abbrechbarem Job.
- **VALIDATE**: `RecipeImageBackfillViewModelTest` (Turbine): Start → Running … Finished; Cancel stoppt weitere
  Uploads (Fake zählt Aufrufe); Kind → Forbidden.

### Task 3: Screen und Einstieg
- **ACTION**: `RecipeImageBackfillScreen.kt`: während des Laufs `LinearProgressIndicator(progress = done/total)`,
  „Lade Bild für „X““, „8 von 12“, Knopf „Abbrechen“; danach Text „X Bilder ergänzt, Y ohne Bild“ (Plurals), Liste der
  Misses mit Name + Grund-Text, Tippen → `onOpenRecipe(recipeId)` (Rezept-Editor, dort Foto setzen); Knöpfe
  „Erneut versuchen“, „Fertig“. `RecipeListUiState.canBackfill = isParent && !pick`; in `RecipeListScreen` unter
  „Neues Rezept“ ein `OutlinedButton` „Bilder nachholen“ → `onBackfill()`.
  `MealsNavigation.kt`: `@Serializable data object RecipeImageBackfillRoute`; vom Editor zurück auf den Backfill-Screen
  (Ergebnisliste bleibt im ViewModel erhalten; nach Rückkehr optional Eintrag entfernen, wenn das Rezept jetzt ein
  Bild hat → einfacher: Liste bleibt, „Erneut versuchen“ aktualisiert).
  Bildschirm während des Laufs anlassen (`Modifier`/`View.keepScreenOn` über `LocalView.current.keepScreenOn = true`
  in einem `DisposableEffect`), damit der Lauf nicht durch Display-Aus pausiert.
- **GOTCHA**: Verlässt der Nutzer den Screen, endet der Lauf (`viewModelScope`) — so gewollt (REQ-MEAL-078).
- **VALIDATE**: Compose-Tests: `REQ-MEAL-078 parent sees backfill button, child and picker do not`,
  `REQ-MEAL-079 finished run lists recipes without image with reason`.

### Task 4: Koin, Texte, Doku
- **ACTION**: `MealsModule.kt` (`factory { BackfillRecipeImagesUseCase(…) }`, `viewModel { RecipeImageBackfillViewModel(…) }`);
  `strings.xml` (Gründe: „keine Quelle“, „Seite nicht erreichbar“, „kein Bild gefunden“, „Bild nicht ladbar“,
  „Hochladen fehlgeschlagen“). `android/README.md`: Abnahme 10c (auf dem Elternhandy im Heimnetz alle Altrezepte
  nachholen; ein Rezept ohne Quelle erscheint in der Liste und bekommt per Foto ein Bild; Kind sieht keinen Knopf;
  Abbrechen mitten im Lauf, erneut starten → macht mit den übrigen weiter). Design-Doku, Traceability REQ-MEAL-078/079,
  PRD-Tabelle (10c umgesetzt; Phase 10 `complete` erst nach Geräte-Abnahme), Plan nach `completed/`.
- **VALIDATE**: `MealsModuleTest` grün.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| Use-Case | 3 Rezepte: mit Bild, ohne Quelle, mit Quelle+Bild | 1 ergänzt, 1 Miss NO_SOURCE, Rezept mit Bild unberührt | |
| Use-Case | Quelle `Unreachable` / `NotFound` / ohne `imageUrl` | Miss mit passendem Grund | ja |
| Use-Case | Download `null` | IMAGE_UNREADABLE | ja |
| Use-Case | Upload `Network` | Lauf endet `Failed`, bisherige Uploads bleiben | ja |
| ViewModel | Cancel nach 1 von 3 | keine weiteren Uploads | ja |
| ViewModel | Kind | Forbidden | ja |

### Edge Cases Checklist
- [x] Keine Kandidaten → sofort „0 ergänzt, 0 ohne Bild“ bzw. Hinweis „Alle Rezepte haben ein Bild“
- [x] Captcha-/Fremdseite (kein JSON-LD) → NO_IMAGE
- [x] Heimnetz bricht ab → Lauf endet mit Fehlerhinweis
- [x] Abbrechen/Zurück

---

## Validation Commands

### Static Analysis
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug
```
EXPECT: keine neuen Befunde

### Unit Tests
```bash
cd android && ./gradlew :feature:meals:testDebugUnitTest
```
EXPECT: alle grün

### Full Test Suite
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: keine Regressionen, Coverage ≥ 80 %

### Manual Validation
- [ ] Abnahme-Checkliste 10c (`android/README.md`) auf dem Elternhandy gegen die Testinstanz, danach gegen die
      Echtinstanz (Altrezepte der Familie).

---

## Acceptance Criteria
- [ ] Alle Tasks erledigt, Validierung grün
- [ ] Tests mit REQ-ID
- [ ] Nur Eltern sehen/benutzen das Nachholen
- [ ] Vorhandene Bilder bleiben unverändert

## Completion Checklist
- [ ] Bausteine aus 10b wiederverwendet, nichts dupliziert
- [ ] `CancellationException` nie verschluckt
- [ ] Konstanten statt magischer Zahlen
- [ ] Doku aktualisiert

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| WebView-Laden dauert je Rezept bis 20 s | M | L | Fortschritt sichtbar, abbrechbar; einmalige Aktion |
| REWE drosselt viele Seitenabrufe hintereinander | L | M | nacheinander, kein Parallelismus; Misses lassen sich später erneut holen |
| Display geht aus, WebView pausiert | M | L | `keepScreenOn` während des Laufs |

## Notes
- Rezepte ohne Quell-URL (manuell angelegt) erscheinen immer als „keine Quelle“ — gewollt, sie sind der Weg zum
  eigenen Foto.
