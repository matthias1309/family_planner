# Plan: Rezept-Notizen — App (Phase 8b)

## Summary
Die Rezeptansicht (`RecipeScreen`) bekommt unter Zutaten und Schritten einen Notizbereich: alle Beiträge mit Name des
Autors und Datum, der eigene Beitrag lässt sich schreiben, ändern und löschen; Eltern können fremde Beiträge löschen.
Weil die Kochansicht (REQ-MEAL-063) derselbe Bildschirm mit Gericht-Kontext ist, wirkt alles dort genauso. Grundlage
ist der API-Vertrag aus Phase 8a (`notes` im Rezept, `PUT|DELETE …/notes/mine`, `DELETE …/notes/{memberId}`).

## User Story
Als Familienmitglied (auch als Kind) möchte ich beim Rezept und beim Kochen die Hinweise der anderen sehen und meinen
eigenen Hinweis festhalten, damit wir uns Dinge wie „weniger Salz nehmen“ nicht mehr merken müssen.

## Problem → Solution
Rezeptansicht zeigt nur Rezeptinhalt → Abschnitt „Notizen“ mit allen Beiträgen; eigener Beitrag inline bearbeitbar
(1–500 Zeichen), Löschen mit Bestätigung; Eltern löschen fremde Beiträge; kein eigener Offline-Stand (PRD-Entscheidung).

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 8 Rezept-Notizen — Teil 8b App (REQ-MEAL-064–069, App-Anteil)
- **Architektur**: ADR-0019 (Rechte/Antwortform), ADR-0009 (App-Architektur), ADR-0018 (kein Cache für die Rezeptansicht)
- **Depends**: 8a — mindestens `api/openapi.yaml` aus 8a auf `main` (generierter Client); für die Geräte-Abnahme das
  deployte Backend aus 8a (Testinstanz, ADR-0015)
- **Estimated Files**: ~14

---

## UX Design

### Before
```
┌──────────────────────────────┐
│ Spaghetti Lauch-Carbonara    │
│ Für 4 Portionen              │
│ Zutaten  • 500 g Spaghetti … │
│ Zubereitung 1. … 2. …        │
│ Quelle: rewe.de/…            │
│ [Bearbeiten] [Löschen] (Elt.)│
│ Zurück                       │
└──────────────────────────────┘
```

### After
```
┌──────────────────────────────────────┐
│ … Rezeptinhalt wie bisher …          │
│ Quelle: rewe.de/…                    │
│ Notizen                              │
│ ┌──────────────────────────────────┐ │
│ │ Lea · 04.12.2026                 │ │
│ │ übrigens: weniger Salz nehmen    │ │
│ │                  [Löschen] (Elt.)│ │
│ ├──────────────────────────────────┤ │
│ │ Du · 02.12.2026                  │ │
│ │ Lauch vorher waschen!            │ │
│ │       [Bearbeiten] [Löschen]     │ │
│ └──────────────────────────────────┘ │
│ (ohne eigenen Beitrag:)              │
│ [Notiz schreiben]                    │
│ (beim Schreiben:)                    │
│ ┌ Deine Notiz ─────────────────────┐ │
│ │ …                         37/500 │ │
│ └──────────────────────────────────┘ │
│ [Speichern] [Abbrechen]              │
│ [Bearbeiten] [Löschen] (Elt., Rezept)│
│ Zurück                               │
└──────────────────────────────────────┘
```
Leerer Zustand: „Noch keine Notizen. Schreib den ersten Hinweis zu diesem Rezept.“

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Rezeptansicht (Liste → Rezept) | nur Inhalt | + Notizbereich, eigener Beitrag schreib-/löschbar | alle Rollen |
| Kochansicht (Plan → Gericht → Rezept) | nur Inhalt, keine Verwaltung | + derselbe Notizbereich, schreibbar | `canManage` bleibt `false`, Notizen trotzdem bearbeitbar |
| Fremder Beitrag | – | Kind: nur lesen; Elternteil: „Löschen“ mit Bestätigung | nie „Bearbeiten“ |
| Eigener Beitrag löschen | – | Bestätigungsdialog „Notiz löschen?“ | – |
| Ohne Heimnetz | Fehler + „Neu laden“ | unverändert (Notizen kommen mit dem Rezept) | kein Offline-Stand |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/01-requirements/meals.prd.md` | REQ-MEAL-064–069 | Abnahmekriterien |
| P0 | `docs/02-architecture/adr/0019-recipe-notes-ownership.md` | all | Routen, Antwort = aktuelle Notizliste |
| P0 | `api/openapi.yaml` | Pfade `…/recipes/{recipeId}/notes/…`, Schemas `RecipeNote`, `RecipeNotes(Response)`, `SaveRecipeNoteRequest`, `Recipe.notes` | Vertrag aus 8a (vor Beginn auf `main` prüfen) |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeViewModel.kt` | all | Zustand, Events, paralleles Laden, Löschen-Muster |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeScreen.kt` | all | Layout, `ConfirmDialog`, `ErrorText` |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/RemoteRecipeRepository.kt`, `Mappers.kt` | all | `apiCall`, Mapper, `takeIf`-Prüfungen |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/Models.kt`, `RecipeRepository.kt`, `UseCases.kt`, `Validation.kt`, `RecipeLimits.kt` | all | Domäne, Use-Case-Bündel, Validierungsmeldungen |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/Parsing.kt` | 33–50 | `parseInstant`, `mapAllOrNull` |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/plan/RemoteMealPlanRepository.kt` | 25–28 | `members()` → `PlanMember(id, name, isParent)` für Autorennamen |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/Labels.kt` | 1–10, 44–48 | Nutzung von `core.ui.BerlinZone` und `core.ui.formatDate` |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/MealsModule.kt` | 130–145 | Koin: `RecipeUseCases`, `RecipeViewModel` |
| P1 | `android/feature/meals/src/main/res/values/strings.xml` | 200–240 | `recipe_*`-Strings, Plurals |
| P2 | `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals/fakes/RecipeFakes.kt` | all | `FakeRecipeRepository`, `carbonara` |
| P2 | `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals/data/RemoteRecipeRepositoryTest.kt` | all | MockWebServer-Muster, `recipeJson()` |
| P2 | `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals/ui/RecipeViewModelsTest.kt`, `RecipeScreensTest.kt` | all | VM-/Compose-Test-Muster (Robolectric) |
| P2 | `android/README.md` | 115–131 | Stil der Abnahme-Checkliste |
| P2 | `docs/03-design/meals.md` | 304–341 | Stil „App-Seite (Phase 5b)“ |

## External Documentation
No external research needed — feature uses established internal patterns (Compose Material 3, Koin, Retrofit-Client aus
OpenAPI-Generator `jvm-retrofit2` mit Coroutines).

---

## Patterns to Mirror

### NAMING_CONVENTION / DOMAIN
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/Models.kt:16-24
data class Recipe(
    val id: String,
    val name: String,
    val servings: Int,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val sourceUrl: String?,
    val createdBy: String,
)
```
KDoc/Kommentare in der App auf **Deutsch** (anders als im Backend).

### ERROR_HANDLING / VALIDATION
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/Validation.kt:14-28
internal fun validateRecipe(...): ApiResult.Failure? =
    when {
        name.isBlank() -> validationFailure("Bitte einen Namen eingeben.")
        name.trim().length > PlanLimits.NAME_MAX -> validationFailure("Der Name darf höchstens ${PlanLimits.NAME_MAX} Zeichen haben.")
        ...
    }
```
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeViewModel.kt:122-138
private fun delete() {
    val current = _state.value
    if (current.isBusy || !current.canManage) return
    _state.update { it.copy(isBusy = true, showDeleteConfirm = false, actionError = null) }
    viewModelScope.launch {
        when (val result = recipes.delete(args.recipeId)) {
            is ApiResult.Success -> _state.update { it.copy(isBusy = false, isDeleted = true) }
            is ApiResult.Failure -> ...
        }
    }
}
```

### REPOSITORY_PATTERN
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/RemoteRecipeRepository.kt:21,31
override suspend fun recipe(recipeId: String): ApiResult<Recipe> = apiCall(json, { meals.getRecipe(recipeId) }) { it.data?.toDomain() }
override suspend fun delete(recipeId: String): ApiResult<Unit> = apiCallNoContent(json) { meals.deleteRecipe(recipeId) }
```
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/Mappers.kt:23-25
internal fun ApiRecipe.toDomain(): Recipe? =
    Recipe(id, name, servings, ingredients.map { it.toDomain() }, steps, sourceUrl, createdBy)
        .takeIf { servings >= RecipeLimits.SERVINGS_MIN }
```
Unlesbare Serverdaten → `null` → `apiCall` meldet Serverfehler statt Absturz.

### USE_CASE_PATTERN
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/UseCases.kt:74-80
/** Bündelt die Rezept-Use-Cases (hält die ViewModel-Parameterlisten kurz). */
class RecipeUseCases(
    val list: LoadRecipesUseCase,
    val load: LoadRecipeUseCase,
    val save: SaveRecipeUseCase,
    val delete: DeleteRecipeUseCase,
)
```

### PARALLEL_LOAD
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeViewModel.kt:105-111
private suspend fun loadRecipeAndDish(): LoadedRecipe =
    coroutineScope {
        val recipe = async { recipes.load(args.recipeId) }
        val dish = async { loadDish() }
        LoadedRecipe(recipe.await(), dish.await())
    }
```

### UI_PATTERN
```kotlin
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeScreen.kt:69-77
if (state.showDeleteConfirm) {
    ConfirmDialog(
        title = stringResource(R.string.recipe_delete_title),
        text = stringResource(R.string.recipe_delete_text),
        confirmLabel = stringResource(R.string.recipe_delete_confirm),
        onConfirm = { onEvent(RecipeEvent.ConfirmDelete) },
        onDismiss = { onEvent(RecipeEvent.CancelDelete) },
    )
}
```

### TEST_STRUCTURE
```kotlin
// SOURCE: android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals/ui/RecipeViewModelsTest.kt (Kopf)
@get:Rule val mainDispatcher = MainDispatcherRule()
private val recipes = FakeRecipeRepository()
private val plan = FakeMealPlanRepository()
private var sessions = InMemorySessionStore(parentSession)
private fun viewViewModel(args: RecipeViewArgs = RecipeViewArgs("r-1")) = RecipeViewModel(args, sessions, recipeUseCases(recipes), plan)
```
Compose-Tests: `@RunWith(RobolectricTestRunner::class)`, `createComposeRule()`, `compose.setContent { FamilyPlannerTheme { … } }`
(`RecipeScreensTest.kt:52-58`). Repository-Tests: `MockWebServer` + `createRetrofit(...)` (`RemoteRecipeRepositoryTest.kt:25-62`).
Testnamen mit REQ-ID.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `…/feature/meals/domain/recipe/Models.kt` | UPDATE | `RecipeNote`; `Recipe.notes: List<RecipeNote> = emptyList()` |
| `…/feature/meals/domain/recipe/RecipeLimits.kt` | UPDATE | `NOTE_MAX = 500` |
| `…/feature/meals/domain/recipe/Validation.kt` | UPDATE | `validateNote(text)` |
| `…/feature/meals/domain/recipe/RecipeRepository.kt` | UPDATE | `saveMyNote`, `deleteMyNote`, `deleteNote` |
| `…/feature/meals/domain/recipe/RecipeNoteUseCases.kt` | CREATE | `SaveRecipeNoteUseCase`, `DeleteRecipeNoteUseCase`, `notesNewestFirst` |
| `…/feature/meals/domain/recipe/UseCases.kt` | UPDATE | `RecipeUseCases` um `saveNote`, `deleteNote` |
| `…/feature/meals/data/recipe/Mappers.kt` | UPDATE | `ApiRecipeNote.toDomain()`, Notizen in `ApiRecipe.toDomain()` |
| `…/feature/meals/data/recipe/RemoteRecipeRepository.kt` | UPDATE | drei neue Aufrufe |
| `…/feature/meals/ui/recipe/RecipeViewModel.kt` | UPDATE | Notizzustand, Events, Namen laden |
| `…/feature/meals/ui/recipe/RecipeNotesSection.kt` | CREATE | Composable für den Notizbereich (hält `RecipeScreen.kt` klein) |
| `…/feature/meals/ui/recipe/RecipeScreen.kt` | UPDATE | Abschnitt einbinden, Lösch-Dialog für Notizen |
| `…/feature/meals/MealsModule.kt` | UPDATE | Use Cases verdrahten |
| `android/feature/meals/src/main/res/values/strings.xml` | UPDATE | `recipe_note_*`-Strings |
| Tests: `fakes/RecipeFakes.kt`, `data/RemoteRecipeRepositoryTest.kt`, `domain/recipe/ValidationTest.kt`, `domain/recipe/UseCasesTest.kt`, `ui/RecipeViewModelsTest.kt`, `ui/RecipeScreensTest.kt` | UPDATE | siehe Testing Strategy |
| `android/README.md` | UPDATE | „Abnahme-Checkliste Phase 8b“ |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/meals.prd.md` | UPDATE | V-Modell-Doku, Status |

(`…` = `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals`)

## NOT Building

- Keine Backend-/Vertragsänderung (8a).
- Kein Offline-Stand, kein `LastLoadedCache` für Rezept oder Notizen (PRD: „wie Rezeptansicht“).
- Kein Notiz-Hinweis in Rezeptliste/-auswahl (Later), keine Anzahl-Badges.
- Kein Bearbeiten fremder Beiträge, kein Verlauf, keine Antworten.
- Keine Benachrichtigungen bei neuen Notizen.
- Keine Änderungen am Gericht-Editor oder am Wochenplan.

---

## Step-by-Step Tasks

### Task 0: Voraussetzung prüfen
- **ACTION**: Sicherstellen, dass `api/openapi.yaml` auf dem Arbeitsstand die Notiz-Operationen aus 8a enthält
  (`grep -n "saveMyRecipeNote\|deleteMyRecipeNote\|deleteRecipeNote\|RecipeNote:" api/openapi.yaml`).
- **GOTCHA**: Fehlt der Vertrag, **stoppen** und 8a zuerst mergen — nicht selbst am Vertrag arbeiten (ADR-0004).
- **VALIDATE**: `cd android && ./gradlew :core:api:assemble` erzeugt `MealsApi.saveMyRecipeNote(recipeId, SaveRecipeNoteRequest)`,
  `deleteMyRecipeNote(recipeId)`, `deleteRecipeNote(recipeId, memberId)` (Rückgabe `Response<RecipeNotesResponse>`) und
  `Recipe.notes: List<RecipeNote>`.

### Task 1: Domäne, Grenzen, Validierung
- **ACTION**: `Models.kt`, `RecipeLimits.kt`, `Validation.kt` erweitern.
- **IMPLEMENT**:
  ```kotlin
  /** Beitrag eines Mitglieds zu einem Rezept (ADR-0019); höchstens einer je Mitglied. */
  data class RecipeNote(val memberId: String, val text: String, val updatedAt: Instant)
  // Recipe: val notes: List<RecipeNote> = emptyList()  (Default hält alle bestehenden Konstruktoraufrufe/Fakes gültig)
  // RecipeLimits: const val NOTE_MAX = 500
  /** Wie der Server: getrimmt 1..NOTE_MAX (REQ-MEAL-065). */
  internal fun validateNote(text: String): ApiResult.Failure? = when {
      text.isBlank() -> validationFailure("Bitte einen Text eingeben.")
      text.trim().length > RecipeLimits.NOTE_MAX -> validationFailure("Die Notiz darf höchstens ${RecipeLimits.NOTE_MAX} Zeichen haben.")
      else -> null
  }
  ```
- **MIRROR**: NAMING_CONVENTION / DOMAIN, ERROR_HANDLING / VALIDATION.
- **VALIDATE**: `ValidationTest` (recipe): `REQ-MEAL-065 note must not be blank`, `REQ-MEAL-065 note allows 500 and rejects 501 characters`.

### Task 2: Repository und Mapper
- **ACTION**: `RecipeRepository` um drei Methoden, `RemoteRecipeRepository` + `Mappers.kt` umsetzen.
- **IMPLEMENT**:
  ```kotlin
  suspend fun saveMyNote(recipeId: String, text: String): ApiResult<List<RecipeNote>>
  suspend fun deleteMyNote(recipeId: String): ApiResult<List<RecipeNote>>
  suspend fun deleteNote(recipeId: String, memberId: String): ApiResult<List<RecipeNote>>
  ```
  `apiCall(json, { meals.saveMyRecipeNote(recipeId, SaveRecipeNoteRequest(text)) }) { it.data?.notes?.mapAllOrNull { n -> n.toDomain() } }`
  (die anderen beiden analog; **nicht** `apiCallNoContent` — der Server antwortet 200 mit Liste).
  Mapper: `internal fun ApiRecipeNote.toDomain(): RecipeNote? = parseInstant(updatedAt)?.let { RecipeNote(memberId, text, it) }`;
  `ApiRecipe.toDomain()` setzt `notes = notes.mapAllOrNull { it.toDomain() } ?: return null` (unlesbares Datum →
  Serverfehler, wie bei den Portionen).
- **MIRROR**: REPOSITORY_PATTERN.
- **IMPORTS**: `de.familyplanner.api.model.SaveRecipeNoteRequest`, `de.familyplanner.api.model.RecipeNote as ApiRecipeNote`,
  `de.familyplanner.android.feature.meals.data.parseInstant`, `…data.mapAllOrNull`.
- **GOTCHA**: `notes` ist im Vertrag Pflichtfeld → der generierte Kotlin-Typ hat **keinen** Default. Alle bestehenden
  JSON-Fixtures für Rezepte in Tests (`RemoteRecipeRepositoryTest.recipeJson`, ggf. `RemoteMealPlanRepositoryTest`,
  Import-Tests) brauchen `"notes":[]`, sonst schlägt die Deserialisierung fehl. Vorher mit
  `grep -rn '"createdBy"' android --include='*Test.kt'` alle Stellen finden.
- **VALIDATE**: `RemoteRecipeRepositoryTest`:
  `REQ-MEAL-064 recipe maps notes with author and time`,
  `REQ-MEAL-064 note with unreadable time is a server error`,
  `REQ-MEAL-065 save my note puts trimmed text to notes mine` (Pfad `/api/v1/meals/recipes/r-1/notes/mine`, Methode PUT, Body),
  `REQ-MEAL-066 delete my note calls notes mine and returns remaining notes`,
  `REQ-MEAL-068 delete note of member calls notes memberId`,
  `REQ-MEAL-067 forbidden delete maps to Forbidden error` (403-Envelope → `AppError.Forbidden` bzw. vorhandener Typ — wie
  in den bestehenden 403-Tests der Datei prüfen).

### Task 3: Use Cases
- **ACTION**: `RecipeNoteUseCases.kt` anlegen; `RecipeUseCases` erweitern; `MealsModule.kt` verdrahten.
- **IMPLEMENT**:
  ```kotlin
  /** Prüft wie der Server und speichert getrimmt (REQ-MEAL-065). */
  class SaveRecipeNoteUseCase(private val repository: RecipeRepository) {
      suspend operator fun invoke(recipeId: String, text: String): ApiResult<List<RecipeNote>> {
          validateNote(text)?.let { return it }
          return repository.saveMyNote(recipeId, text.trim())
      }
  }
  /** Eigener Beitrag über „mine“, fremder über die Moderations-Route (ADR-0019). */
  class DeleteRecipeNoteUseCase(private val repository: RecipeRepository) {
      suspend operator fun invoke(recipeId: String, memberId: String, ownMemberId: String): ApiResult<List<RecipeNote>> =
          if (memberId == ownMemberId) repository.deleteMyNote(recipeId) else repository.deleteNote(recipeId, memberId)
  }
  /** Zuletzt geändert zuerst, bei Gleichstand nach Mitglieds-ID (wie der Server). */
  fun List<RecipeNote>.newestFirst(): List<RecipeNote>
  ```
  `RecipeUseCases(list, load, save, delete, saveNote, deleteNote)`; in `MealsModule.kt` (Z. 135–141)
  `SaveRecipeNoteUseCase(get())`, `DeleteRecipeNoteUseCase(get())` ergänzen. Test-Helfer `recipeUseCases(...)` in den
  Fakes entsprechend anpassen.
- **MIRROR**: USE_CASE_PATTERN.
- **GOTCHA**: `RecipeUseCases` wird auch in `RecipeListViewModel`/`RecipeEditViewModel`-Tests gebaut — Helfer zentral
  ändern, nicht in jedem Test.
- **VALIDATE**: `UseCasesTest` (recipe): `REQ-MEAL-065 blank note is not sent`, `REQ-MEAL-065 note is sent trimmed`,
  `REQ-MEAL-066 own note is deleted via mine`, `REQ-MEAL-068 foreign note is deleted via member route`,
  `REQ-MEAL-064 notes are ordered newest first`.

### Task 4: ViewModel
- **ACTION**: `RecipeViewModel.kt` erweitern.
- **IMPLEMENT**:
  - Konstruktor unverändert (`MealPlanRepository plan` ist schon da → `plan.members()` für Namen).
  - `RecipeUiState` zusätzlich:
    ```kotlin
    val ownMemberId: String = "",
    val memberNames: Map<String, String> = emptyMap(),
    val notes: List<RecipeNote> = emptyList(),
    val noteDraft: String? = null,            // null = nicht im Bearbeiten-Modus
    val isSavingNote: Boolean = false,
    val noteError: AppError? = null,
    val confirmDeleteNoteOf: String? = null,  // memberId des zu löschenden Beitrags
    ```
    abgeleitet: `ownNote`, `canDeleteNote(memberId) = memberId == ownMemberId || isParent`,
    `authorLabel(memberId)` → Name aus `memberNames`, eigener Beitrag „Du“, unbekannt „Ehemaliges Mitglied“ (Strings
    im Screen auflösen, im State nur Flags/IDs halten).
  - `ownMemberId = sessions.current?.memberId.orEmpty()` im Initialzustand (wie `isParent`).
  - Laden: in `loadRecipeAndDish()` zusätzlich `async { plan.members() }`; bei Erfolg `memberNames` setzen, bei
    Fehler leere Map (Namen sind Beiwerk wie das Gericht). Nach Rezept-Erfolg `notes = recipe.notes.newestFirst()`.
  - Events (in `RecipeEvent` ergänzen): `StartNote` (Entwurf = eigener Text oder ""), `NoteChanged(text)`,
    `SaveNote`, `CancelNote`, `RequestDeleteNote(memberId)`, `ConfirmDeleteNote`, `CancelDeleteNote`.
  - `SaveNote`: Doppelklick-Schutz über `isSavingNote`; Erfolg → `notes = result.newestFirst()`, `noteDraft = null`;
    Fehler → `noteError`, Entwurf bleibt.
  - `ConfirmDeleteNote`: `deleteNote(args.recipeId, memberId, ownMemberId)`; Erfolg → Liste ersetzen, ggf. offenen
    eigenen Entwurf schließen, wenn der eigene Beitrag gelöscht wurde; Fehler → `noteError`.
  - `Refresh` (bei jedem `ON_RESUME`) darf `noteDraft` **nicht** verwerfen; er ersetzt nur `recipe`, `notes`, Namen.
  - Notiz-Aktionen sind **unabhängig von `canManage`** (Kochansicht).
- **MIRROR**: PARALLEL_LOAD, ERROR_HANDLING (Muster von `delete()`).
- **GOTCHA**: Rezept 404 beim Speichern (anderes Gerät hat gelöscht) → `noteError = AppError.NotFound`; der Screen
  zeigt die vorhandene Meldung. Datei bleibt < 400 Zeilen — Notizlogik ggf. in private Funktionen
  `saveNote()`/`deleteNote()` (je < 50 Zeilen).
- **VALIDATE**: `RecipeViewModelsTest`:
  `REQ-MEAL-064 view shows notes newest first with author names`,
  `REQ-MEAL-064 notes stay visible when member names fail to load` (Fallback),
  `REQ-MEAL-065 child writes own note and list is replaced by server answer`,
  `REQ-MEAL-065 editing starts with own text`,
  `REQ-MEAL-065 blank note shows validation message and keeps draft`,
  `REQ-MEAL-065 double save sends once`,
  `REQ-MEAL-065 refresh keeps open draft`,
  `REQ-MEAL-066 own note delete asks and then removes`,
  `REQ-MEAL-067 child cannot delete foreign note` (Event ohne Wirkung, keine Anfrage),
  `REQ-MEAL-068 parent deletes child's note via member route`,
  `REQ-MEAL-064 notes are editable in cooking view` (`RecipeViewArgs("r-1", date, "d-1")`, `canManage == false`, Speichern geht).

### Task 5: Screen
- **ACTION**: `RecipeNotesSection.kt` anlegen; in `RecipeScreen.kt` nach `RecipeBody` (vor `ManageButtons`) einbinden;
  zweiten `ConfirmDialog` für Notizen ergänzen; Strings anlegen.
- **IMPLEMENT**:
  - Überschrift `recipe_notes` „Notizen“ (`titleSmall` wie „Zutaten“).
  - Je Beitrag: Kopf „{Autor} · {formatDate(updatedAt.atZone(BerlinZone).toLocalDate())}“ (`bodySmall`), Text
    (`bodyMedium`), darunter Aktionen: eigener → `TextButton` „Bearbeiten“ + „Löschen“; fremder und Elternteil → nur
    „Löschen“; sonst keine.
  - Leer: `recipe_notes_empty`. Ohne eigenen Beitrag und ohne Entwurf: `OutlinedButton` „Notiz schreiben“.
  - Entwurf: `OutlinedTextField` (Label „Deine Notiz“, `supportingText` Zähler `"${draft.length}/${RecipeLimits.NOTE_MAX}"`,
    mehrzeilig, `minLines = 3`), `Button` „Speichern“ (disabled bei `isSavingNote`), `TextButton` „Abbrechen“,
    `ErrorText(state.noteError)`.
  - Dialog: `recipe_note_delete_title` „Notiz löschen?“, Text eigener: „Deine Notiz wird für alle entfernt.“, fremd:
    „Die Notiz von {Name} wird für alle entfernt.“, Bestätigen „Löschen“.
  - Strings (`strings.xml`, Präfix `recipe_note`/`recipe_notes`): `recipe_notes`, `recipe_notes_empty`,
    `recipe_note_write`, `recipe_note_label`, `recipe_note_save`, `recipe_note_cancel`, `recipe_note_edit`,
    `recipe_note_delete`, `recipe_note_delete_title`, `recipe_note_delete_own`, `recipe_note_delete_other`,
    `recipe_note_author_self` („Du“), `recipe_note_author_unknown` („Ehemaliges Mitglied“), `recipe_note_header`
    („%1$s · %2$s“), `recipe_note_counter` („%1$d/%2$d“).
  - Barrierefreiheit: Aktionen mit eindeutiger `contentDescription`/Text inkl. Autor (z. B. „Notiz von Lea löschen“),
    damit Compose-Tests und TalkBack sie unterscheiden.
- **MIRROR**: UI_PATTERN; `RecipeBody`-Typografie.
- **IMPORTS**: `de.familyplanner.android.core.ui.formatDate`, `de.familyplanner.android.core.ui.BerlinZone` (beide
  öffentlich in `core.ui`, genutzt in `ui/Labels.kt:5,46`).
- **VALIDATE**: `RecipeScreensTest`:
  `REQ-MEAL-064 view shows notes with author and date`,
  `REQ-MEAL-064 empty notes show hint and write button`,
  `REQ-MEAL-065 own note offers edit and delete`,
  `REQ-MEAL-065 editor shows counter and reports save`,
  `REQ-MEAL-067 child sees no actions on foreign note`,
  `REQ-MEAL-068 parent sees only delete on foreign note`,
  `REQ-MEAL-066 delete note asks for confirmation`,
  `REQ-MEAL-064 cooking view shows notes section` (State mit `fromDish = true`).

### Task 6: Dokumentation und Abnahme
- **ACTION**:
  - `docs/03-design/meals.md`: Abschnitt „## App-Seite (Phase 8b)“ nach „App-Seite (Phase 7)“ — Bildschirm, Zustand,
    Regeln (Rechte in der Anzeige, Entwurf bleibt bei Refresh, Antwort ersetzt Liste, keine Offline-Kopie), Tests.
  - `docs/04-verification/traceability.md`: App-Testklassen in Zeilen REQ-MEAL-064–069 ergänzen, E2E „manuell: Abnahme
    Phase 8b ([android/README.md](../../android/README.md))“, Status.
  - `android/README.md`: „## Abnahme-Checkliste Phase 8b (manuell, zwei Testhandys gegen die Testinstanz)“:
    1. Kind öffnet ein Rezept aus der Liste → Notizbereich leer mit Hinweis.
    2. Kind schreibt „weniger Salz nehmen“ → erscheint mit „Du · Datum“.
    3. Elternhandy öffnet dasselbe Rezept → Beitrag mit Name des Kindes; nur „Löschen“, kein „Bearbeiten“.
    4. Elternteil schreibt eigenen Beitrag; Kind sieht ihn ohne Aktionen.
    5. Kind ändert seinen Beitrag → Datum/Text aktualisiert, weiterhin genau ein Beitrag.
    6. Gericht aus diesem Rezept im Plan → Kochansicht zeigt dieselben Notizen; Schreiben dort wirkt in der Rezeptansicht.
    7. Elternteil löscht den Kind-Beitrag (mit Bestätigung) → bei beiden weg.
    8. Elternteil ändert das Rezept → Notizen bleiben; Rezept löschen → Kochansicht zeigt keine Notizen mehr.
    9. 501 Zeichen / nur Leerzeichen → Meldung, nichts gespeichert.
    10. Ohne Heimnetz → Rezeptansicht verhält sich wie bisher (Fehler + „Neu laden“).
  - `docs/01-requirements/meals.prd.md`: Phase 8 „PRP Plan“ um 8b-Bericht ergänzen; Status `complete` erst nach
    Geräte-Abnahme durch den Anwender.
  - Plan nach `.claude/PRPs/plans/completed/` verschieben, Bericht `.claude/PRPs/reports/rezept-notizen-app-report.md`.
- **VALIDATE**: Links gültig; Checkliste deckt jedes Abnahmekriterium aus REQ-MEAL-064–069 ab.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `validateNote` | `""`, `"  "` | Fehler „Bitte einen Text eingeben.“ | ja |
| `validateNote` | 500 / 501 Zeichen (getrimmt) | ok / Fehler | ja (Grenze) |
| Mapper | Notiz mit `updatedAt` „kaputt“ | ganzes Rezept `null` → Serverfehler | ja |
| `DeleteRecipeNoteUseCase` | eigene ID | `deleteMyNote` | – |
| `DeleteRecipeNoteUseCase` | fremde ID | `deleteNote(recipeId, memberId)` | – |
| VM Speichern zweimal schnell | Gate im Fake | genau eine Anfrage | ja (Doppelklick) |
| VM Refresh mit offenem Entwurf | `Refresh` | Entwurf unverändert | ja |
| VM Namen laden scheitert | `members()` Failure | Notizen sichtbar, Autor „Ehemaliges Mitglied“ | ja |
| VM Kind fordert Löschen fremd an | `RequestDeleteNote(parentId)` | kein Dialog, keine Anfrage | ja (Rechte) |

### Edge Cases Checklist
- [x] Empty input
- [x] Maximum size input (500/501; Zähler)
- [x] Invalid types (unlesbares Datum vom Server)
- [x] Concurrent access (Doppelklick; Rezept parallel gelöscht → `NotFound` als Meldung)
- [x] Network failure (Speichern ohne Heimnetz → Verbindungsfehler, Entwurf bleibt)
- [x] Permission denied (403 vom Server bei Moderation → Meldung; Kind sieht keine fremden Aktionen)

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

### Full Test Suite (wie die CI, `android/README.md:30`)
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: keine Regressionen, Coverage ≥ 80 %

### Build
```bash
cd android && ./gradlew :app:assembleDebug
```
EXPECT: APK baut

### Manual Validation
- [ ] Abnahme-Checkliste Phase 8b aus `android/README.md` auf zwei Testhandys gegen die Testinstanz (ADR-0015), Backend
      aus 8a deployt.


---

## Acceptance Criteria
- [ ] Task 0 erfüllt (Vertrag aus 8a vorhanden), sonst nicht beginnen
- [ ] Alle Tasks erledigt, alle Validierungskommandos grün
- [ ] Tests mit REQ-IDs für den App-Anteil von REQ-MEAL-064–069
- [ ] Fremde Beiträge sind in der App nie bearbeitbar; Kinder sehen bei fremden Beiträgen keine Aktionen
- [ ] Notizen in Rezept- und Kochansicht, schreibbar in beiden
- [ ] Geräte-Abnahme durch den Anwender

## Completion Checklist
- [ ] Muster aus Rezept-Feature übernommen (Use-Case-Bündel, `apiCall`, `takeIf`-Mapper, `ConfirmDialog`)
- [ ] Deutsche Texte nur in `strings.xml`, keine fest verdrahteten UI-Texte
- [ ] Keine Magic Numbers (`RecipeLimits.NOTE_MAX`)
- [ ] Unveränderliche Zustände (`copy`), keine Mutation
- [ ] Dateien < 400 Zeilen, Funktionen < 50 Zeilen
- [ ] Kein Scope über „NOT Building“ hinaus

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Bestehende Test-Fixtures ohne `"notes"` brechen | H | L | GOTCHA in Task 2: alle Rezept-JSONs ergänzen |
| `RecipeViewModel.kt` wird zu groß | M | L | Notizlogik in private Funktionen bzw. eigenen Helfer (`RecipeNotesState`) auslagern |
| Refresh beim Zurückkehren überschreibt Entwurf | M | M | Eigener Test, Refresh fasst `noteDraft` nicht an |
| Mitgliedernamen nicht ladbar | L | L | Fallback-Label, Notizen bleiben sichtbar |

## Notes
- Umsetzung in einer neuen Session mit Sonnet (`/ecc:prp-implement .claude/PRPs/plans/rezept-notizen-app.plan.md`),
  erst nach 8a (mindestens Vertrag gemergt).
- Branch-Vorschlag: `feat/recipe-notes-app`; Commit „feat: … (MEAL phase 8b)“.

---

*Erstellt: 2026-12-05 aus `docs/01-requirements/meals.prd.md`, Phase 8b. Confidence: 8/10.*
