# Plan: Bestehende Rezepte zuordnen – App (MEAL Phase 12c)

## Summary
Eltern gehen über „Rezepte zuordnen“ alle noch nicht bestätigten Rezepte nacheinander durch. Mahlzeit und vorgeschlagene
Hauptzutat sind vorausgewählt; ein Tippen auf „Bestätigen“ speichert und zeigt das nächste Rezept.

## User Story
Als Elternteil möchte ich die vorhandenen Rezepte zügig nacheinander zuordnen, damit die Filter sofort nützlich sind.

## Problem → Solution
Jedes Rezept einzeln im Editor öffnen → ein Durchlauf mit Vorschlägen über einen kleinen, eigenen Endpunkt.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 12c (REQ-MEAL-092, dazu -087)
- **Architektur**: `docs/02-architecture/adr/0026-recipe-categories.md`
- **Voraussetzung**: 12a und 12b gemergt
- **Estimated Files**: ~18
- **Branch**: `feat/rezepte-zuordnen-app`

Pfadkürzel:
- `MAIN` = `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals`
- `TEST` = `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals`
- `RES` = `android/feature/meals/src/main/res/values/strings.xml`

---

## UX Design

### Before
```
Rezepte
…
[ Neues Rezept      ]
[ Bilder nachholen  ]
```

### After
```
Rezepte                         Rezepte zuordnen
…                               3 von 24
[ Neues Rezept           ]      ▣ Spaghetti mit Lauch-Carbonara
[ Bilder nachholen       ]        Vollkornspaghetti, Salz, Lauch
[ Rezepte zuordnen (24)  ]  →   Mahlzeit
                                (Vorspeise) (●Hauptspeise) (Nachspeise)
                                Hauptzutat (höchstens zwei) · Vorschlag
                                (Fleisch) (Fisch) (●Nudeln) …
                                [ Bestätigen ]
                                [ Überspringen ]
                                Zurück
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Rezeptliste (Eltern) | – | „Rezepte zuordnen (n)“ | nur wenn n > 0, nicht im Auswahlmodus |
| Durchlauf | – | je Rezept bestätigen oder überspringen | jedes Rezept wird sofort gespeichert |

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0026-recipe-categories.md` | Endpunkt, `categorized` |
| P0 | `MAIN/ui/recipes/RecipeImageBackfillViewModel.kt`, `RecipeImageBackfillScreen.kt` | nächstes Vorbild (nur Eltern, eigener Bildschirm) |
| P0 | `MAIN/domain/recipe/UseCases.kt`, `RecipeRepository.kt`, `MAIN/data/recipe/RemoteRecipeRepository.kt` | werden erweitert |
| P0 | `MAIN/ui/recipe/CategoryChips.kt`, `MAIN/domain/recipe/MainIngredientSuggestion.kt` | aus 12b |
| P1 | `MAIN/MealsNavigation.kt`, `MAIN/MealsModule.kt` | Route, Koin |
| P1 | `android/app/src/test/kotlin/de/familyplanner/android/app/AppNavHostTest.kt:392` | baut `RecipeUseCases` von Hand |

**External research:** keine nötig, nur vorhandene interne Muster.

---

## Patterns to Mirror

### NO_CONTENT — `MAIN/data/recipe/RemoteRecipeRepository.kt:33`
```kotlin
override suspend fun delete(recipeId: String): ApiResult<Unit> = apiCallNoContent(json) { meals.deleteRecipe(recipeId) }
```

### USE_CASE_MIT_CACHE — `MAIN/domain/recipe/RecipeImages.kt:68-79`
```kotlin
class SetRecipeImageUseCase(
    private val repository: RecipeImageRepository,
    private val cache: RecipeListCache,
) {
    suspend operator fun invoke(recipeId: String, jpeg: ByteArray): ApiResult<String> =
        repository.upload(recipeId, jpeg).also { result ->
            if (result is ApiResult.Success) cache.setImage(recipeId, result.data)
        }
}
```

### NUR_ELTERN — `MAIN/ui/recipes/RecipeImageBackfillViewModel.kt:58-61`
```kotlin
if (!isParent) {
    _state.value = RecipeImageBackfillUiState(error = AppError.Forbidden)
    return
}
```

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `MAIN/domain/recipe/RecipeRepository.kt`, `UseCases.kt` | UPDATE | `saveCategories`, Use Case |
| `MAIN/data/recipe/RemoteRecipeRepository.kt`, `Mappers.kt` | UPDATE | Endpunkt |
| `MAIN/ui/recipes/RecipeCategorizeViewModel.kt`, `RecipeCategorizeScreen.kt` | CREATE | Durchlauf |
| `MAIN/ui/recipes/RecipeListViewModel.kt`, `RecipeListScreen.kt` | UPDATE | Knopf mit Anzahl |
| `MAIN/MealsNavigation.kt`, `MAIN/MealsModule.kt`, `RES` | UPDATE | Route, Koin, Texte |
| `TEST/ui/RecipeCategorizeViewModelTest.kt`, `RecipeCategorizeScreenTest.kt` | CREATE | Tests |
| `TEST/fakes/RecipeFakes.kt`, `TEST/data/RemoteRecipeRepositoryTest.kt`, `TEST/domain/recipe/UseCasesTest.kt`, `TEST/ui/RecipeScreensTest.kt`, `RecipeImageScreensTest.kt`, `TEST/MealsModuleTest.kt`, `AppNavHostTest.kt` | UPDATE | neue Signaturen, Tests |
| `android/app/build.gradle.kts` | UPDATE | Version 0.19.0 (20) |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, PRD, `android/README.md` | UPDATE | Doku, Abnahme-Checkliste |

## NOT Building
- Speichern aller Vorschläge auf einmal ohne Ansicht
- Merken übersprungener Rezepte (sie erscheinen beim nächsten Durchlauf wieder)
- Rückgängig innerhalb des Durchlaufs (Korrektur über den Rezept-Editor)
- Änderungen an `api/` oder `backend/`

---

## Step-by-Step Tasks

Reihenfolge je Task: Test schreiben (RED), umsetzen (GREEN).

### Task 1: Repository und Use Case
- **IMPLEMENT**: `RecipeRepository`:
```kotlin
/** Ändert nur Mahlzeit und Hauptzutat (ADR-0026). */
suspend fun saveCategories(
    recipeId: String,
    categories: RecipeCategories,
): ApiResult<Unit>
```
  `RemoteRecipeRepository`: `apiCallNoContent(json) { meals.saveRecipeCategories(recipeId, categories.toApi()) }`; `toApi()` baut
  `SaveRecipeCategoriesRequest` mit beiden Listen in Enum-Reihenfolge.
```kotlin
/** Speichert die Zuordnung und merkt sie in der Liste vor (REQ-MEAL-092). */
class SaveRecipeCategoriesUseCase(
    private val repository: RecipeRepository,
    private val cache: RecipeListCache,
) {
    suspend operator fun invoke(
        recipeId: String,
        categories: RecipeCategories,
    ): ApiResult<Unit> {
        validateCategories(categories)?.let { return it }
        return repository.saveCategories(recipeId, categories).also { result ->
            if (result is ApiResult.Success) {
                cache.update { list ->
                    list.map { if (it.id == recipeId) it.copy(categories = categories, categorized = true) else it }
                }
            }
        }
    }
}
```
  `RecipeUseCases` bekommt als siebten Parameter `val saveCategories: SaveRecipeCategoriesUseCase`.
- **GOTCHA**: `RecipeUseCases` wird an drei Stellen gebaut: `MealsModule.kt`, `RecipeFakes.kt`, `AppNavHostTest.kt`. Sieben Parameter sind
  das Detekt-Maximum; ein weiterer Use Case bräuchte eine eigene Bündelung.
- **VALIDATE**: `RemoteRecipeRepositoryTest` (Methode PUT, Pfad `/api/v1/meals/recipes/r-1/categories`, Body mit `"mainIngredients":[]`), `UseCasesTest`.

### Task 2: ViewModel
- **IMPLEMENT** `RecipeCategorizeViewModel(sessions: SessionStore, recipes: RecipeUseCases)`:
```kotlin
data class RecipeCategorizeUiState(
    val isLoading: Boolean = false,
    /** Offene Rezepte beim Start, nach Name; bleibt während des Durchlaufs gleich. */
    val queue: List<RecipeSummary> = emptyList(),
    val index: Int = 0,
    val categories: RecipeCategories = RecipeCategories(),
    /** Die gewählte Hauptzutat ist noch der unveränderte Vorschlag. */
    val isSuggestion: Boolean = false,
    val saved: Int = 0,
    val isBusy: Boolean = false,
    val loadError: AppError? = null,
    val error: AppError? = null,
) {
    val current: RecipeSummary? get() = queue.getOrNull(index)
    val isFinished: Boolean get() = !isLoading && loadError == null && current == null
    val canConfirm: Boolean get() = current != null && !isBusy && categories.mealTypes.isNotEmpty()
}
```
  - Start: nur Eltern (sonst `loadError = AppError.Forbidden` ohne Request); `recipes.list()` frisch laden, `queue` = `!it.categorized`,
    sortiert nach `name.lowercase()`.
  - Beim Anzeigen eines Rezepts: `categories` = Mahlzeiten des Rezepts; Hauptzutaten des Rezepts, sonst `suggestMainIngredients(ingredientNames)`
    mit `isSuggestion = true`.
  - Ereignisse: `MealTypeToggled`, `MainIngredientToggled` (setzt `isSuggestion = false`), `Confirm`, `Skip`, `Retry` (nur nach Ladefehler).
  - `Confirm`: speichern, dann `saved + 1` und weiter. `AppError.NotFound` (anderswo gelöscht) → weiter ohne zu zählen. Jeder andere Fehler
    → `error` setzen und beim Rezept bleiben, die Auswahl bleibt erhalten.
  - `Skip`: weiter, kein Request; während `isBusy` ohne Wirkung.
- **GOTCHA**: Anders als im Editor (12b) darf der Vorschlag hier vorausgewählt sein: „Bestätigen“ ist die Bestätigung aus REQ-MEAL-087.
- **GOTCHA**: `queue` nicht aus dem Cache nachführen, sonst springt der Index nach jedem Speichern.
- **VALIDATE**: `RecipeCategorizeViewModelTest`

### Task 3: Bildschirm
- **IMPLEMENT** `RecipeCategorizeScreen.kt` nach der Skizze oben: „%1$d von %2$d“, `RecipeThumbnail`, Name, Zutaten als eine Zeile
  (`joinToString(", ")`, höchstens drei Zeilen), `MealTypeChips`, `MainIngredientChips(maxSelected = RecipeLimits.MAIN_INGREDIENTS_MAX)`,
  „Vorschlag“ neben der Überschrift bei `isSuggestion`, `ErrorText(state.error)`, `SubmitButton` „Bestätigen“ (`loading = state.isBusy`),
  `OutlinedButton` „Überspringen“, `TextButton` „Zurück“.
  Ende: „Fertig. %d Rezept(e) zugeordnet.“ als `plurals`; war die Liste von Anfang an leer: „Alle Rezepte sind zugeordnet.“; Knopf „Fertig“.
- **GOTCHA**: Inhalt mit `verticalScroll`; beim Wechsel zum nächsten Rezept nach oben scrollen
  (`LaunchedEffect(state.index) { scroll.scrollTo(0) }`).
- **VALIDATE**: `RecipeCategorizeScreenTest`

### Task 4: Einstieg, Navigation, Koin
- **IMPLEMENT**: `RecipeListUiState`: `val uncategorizedCount: Int get() = if (isParent && !pick) recipes.count { !it.categorized } else 0`.
  `RecipeListScreen` und `RecipeListRoute` bekommen `onCategorize: () -> Unit`; `OutlinedButton` „Rezepte zuordnen (%1$d)“ unter „Bilder
  nachholen“, nur bei Anzahl > 0. In `MealsNavigation.kt` `@Serializable data object RecipeCategorizeRoute` und `composable` nach dem Muster von
  `RecipeImageBackfillRoute`. In `MealsModule.kt` `viewModel { RecipeCategorizeViewModel(get(), get()) }`.
- **GOTCHA**: `RecipeListScreen` wird in `RecipeScreensTest.kt` und `RecipeImageScreensTest.kt:83` mit Positionsargumenten aufgerufen.
- **VALIDATE**: `RecipeScreensTest`, `MealsModuleTest`

### Task 5: Version und Dokumentation
- `android/app/build.gradle.kts`: `versionCode = 20`, `versionName = "0.19.0"` (vorher den aktuellen Stand prüfen).
- `docs/03-design/meals.md`: „App-Seite (Phase 12c)“; `docs/04-verification/traceability.md`: REQ-MEAL-087 und -092 ergänzen.
- `android/README.md`: „Abnahme-Checkliste Phase 12c“. PRD Phase 12: 12c vermerken.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-092 queue holds only unconfirmed recipes by name` | gemischte Liste | Reihenfolge, Anzahl | |
| `REQ-MEAL-092 confirm saves and shows the next recipe` | `Confirm` | ein Aufruf, `index + 1` | |
| `REQ-MEAL-092 skip saves nothing` | `Skip` | kein Aufruf, nächstes Rezept | |
| `REQ-MEAL-092 dessert without main ingredient can be confirmed` | leere Hauptzutat | gespeichert mit `[]` | ✓ |
| `REQ-MEAL-092 confirmed recipe does not come up again` | bestätigen, neu öffnen mit gespeichertem Stand | nicht in `queue` | |
| `REQ-MEAL-092 network error keeps recipe and selection` | `AppError.Network` | gleiches Rezept, Fehlertext | ✓ |
| `REQ-MEAL-092 deleted recipe is skipped` | `AppError.NotFound` | weiter, `saved` unverändert | ✓ |
| `REQ-MEAL-092 double tap saves once` | zweimal `Confirm` (Gate im Fake) | ein Aufruf | ✓ |
| `REQ-MEAL-092 child gets Nur für Eltern without request` | Kind | `Forbidden`, `listCalls = 0` | ✓ |
| `REQ-MEAL-092 button shows the count for parents only` | Eltern, Kind, Auswahlmodus | nur Eltern | |
| `REQ-MEAL-087 suggestion is preselected and marked` | „Spaghetti“ | Nudeln, `isSuggestion` | |
| `REQ-MEAL-092 empty queue shows all assigned` | alles bestätigt | Hinweistext | ✓ |

### Edge Cases Checklist
- [ ] Alle Mahlzeiten abgewählt → „Bestätigen“ gesperrt
- [ ] Letztes Rezept übersprungen → Abschluss
- [ ] Rotation während des Durchlaufs (Zustand im ViewModel)

---

## Validation Commands

Ohne `sdk.dir` in `local.properties` jeweils `ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

```bash
cd android && ./gradlew :feature:meals:testDebugUnitTest :app:testDebugUnitTest
```
EXPECT: alle grün

```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: wie CI, Coverage ≥ 80 %. Läuft länger als 2 Minuten → im Hintergrund starten.

### Manual Validation (Eltern- und Kind-Testhandy gegen die Testinstanz, ADR-0015)
- [ ] „Rezepte zuordnen (n)“ nur bei Eltern sichtbar, Zahl stimmt
- [ ] Drei Rezepte bestätigen, eines überspringen, zurück → Zahl um drei kleiner, das übersprungene kommt wieder
- [ ] Nachspeise ohne Hauptzutat bestätigen → erscheint nicht erneut
- [ ] WLAN aus, „Bestätigen“ → Fehlermeldung, Auswahl bleibt; WLAN an → speichern klappt
- [ ] Danach zeigt „Hauptspeise“ + „Nudeln“ die zugeordneten Rezepte

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Zutaten, Schritte, Bild und Notizen der Rezepte bleiben beim Zuordnen unverändert
- [ ] Abbrechen verliert nichts bereits Bestätigtes

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Falscher Vorschlag wird schnell mitbestätigt | Medium | falscher Filter | „Vorschlag“ sichtbar markiert, Zutaten werden angezeigt |
| Zwei Eltern ordnen gleichzeitig zu | Low | letzter gewinnt | unkritisch, nur Kategorien betroffen |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/rezept-zuordnen-app.plan.md`
- Nach der Abnahme von 12c alle Familienhandys aktualisieren und die vorhandenen Rezepte zuordnen.
