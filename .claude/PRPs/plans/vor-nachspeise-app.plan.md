# Plan: Vor- und Nachspeise – App (MEAL Phase 11b)

## Summary
Der Gericht-Editor bekommt „+ Vorspeise“ und „+ Nachspeise“, jeweils mit Name, Zutaten und Rezeptauswahl. Wochenplan und
„Heute“ zeigen beide, auch offline. „Rezept ›“ einer Nachspeise öffnet die Kochansicht mit deren Mengen.
Keine Backend- oder API-Änderung.

## User Story
Als Elternteil oder kochendes Kind möchte ich beim Planen eine Vor- oder Nachspeise ergänzen, damit alle sehen, was es
davor und danach gibt.

## Problem → Solution
Das Backend kennt `courses` (11a), die App ignoriert sie → App liest, zeigt, speichert und bearbeitet sie.

## Metadata
- **Complexity**: Medium–Large (viele kleine Änderungen, keine neuen Konzepte)
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 11b (REQ-MEAL-081–085, App-Anteil)
- **Voraussetzung**: 11a gemergt (`api/openapi.yaml` 0.16.0 mit `Dish.courses`, `SaveDishRequest.courses`)
- **Estimated Files**: ~30
- **Branch**: `feat/vor-nachspeise-app`

Pfadkürzel:
- `MAIN` = `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals`
- `TEST` = `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals`
- `RES` = `android/feature/meals/src/main/res/values/strings.xml`

---

## UX Design

### Before
```
Editor                         Wochenplan
┌──────────────────────┐       Di 20.10.  [Bild] Kartoffelsuppe
│ Aus Rezept wählen    │                         Anna kocht
│ Name                 │                         Kartoffeln, Lauch
│ Zutaten              │                         Rezept ›
│ [Speichern]          │
└──────────────────────┘
```

### After
```
Editor                         Wochenplan
┌──────────────────────┐       Di 20.10.  [Bild] Kartoffelsuppe
│ Aus Rezept wählen    │                         Anna kocht
│ Name                 │                         Kartoffeln, Lauch
│ Zutaten              │                         Rezept ›
│ ──────────────────── │                         Nachspeise: Apfelringe
│ [+ Vorspeise]        │                         Rezept ›
│ Nachspeise           │
│  Aus Rezept wählen   │       Heute
│  Name  Apfelringe    │       Kartoffelsuppe
│  Zutaten (optional)  │       Anna kocht
│  Nachspeise entfernen│       Nachspeise: Apfelringe
│ [Speichern]          │
└──────────────────────┘
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Gericht-Editor | ein Gericht | bis zu zwei zusätzliche Abschnitte | in allen Modi außer `PARENT_MOVE` bearbeitbar |
| Freigabe (`PARENT_REVIEW`) | Gericht | Gericht samt Abschnitten sichtbar | ein Knopf für alles |
| `PARENT_MOVE` | Felder gesperrt | Abschnitte sichtbar, gesperrt | werden unverändert mitgespeichert |
| Wochenplan, „Heute“ | Hauptgericht | + „Vorspeise: …“ / „Nachspeise: …“ | auch offline |
| Kochansicht | Mengen des Gerichts | Mengen des geöffneten Teils | |

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0025-dish-courses.md` | `null` = behalten, `[]` = entfernen |
| P0 | `MAIN/ui/dish/DishEditViewModel.kt`, `DishRecipeState.kt` | Zustand, Rezeptübernahme |
| P0 | `MAIN/ui/dish/DishEditScreen.kt`, `DishEditSections.kt` | Formular, `RecipeSection` |
| P0 | `MAIN/domain/plan/Models.kt`, `UseCases.kt`, `Validation.kt` | Domäne |
| P0 | `MAIN/data/plan/Mappers.kt`, `StoredPlan.kt` | API-Mapping, Cache |
| P1 | `MAIN/MealsNavigation.kt:150-226` | Ergebnis der Rezeptauswahl |
| P1 | `MAIN/ui/recipe/RecipeViewModel.kt:149-201`, `RecipeArgs.kt` | Kochansicht |
| P1 | `MAIN/ui/plan/WeekPlanScreen.kt` (`DishSummary`), `MAIN/ui/today/TodayMealCard.kt` | Anzeige |
| P1 | `TEST/fakes/PlanFakes.kt`, `TEST/ui/RecipeViewModelsTest.kt` | Fakes, ViewModel-Tests |

**External research:** keine nötig.

---

## Patterns to Mirror

### STATE_REDUCER — `MAIN/ui/dish/DishRecipeState.kt`
```kotlin
internal fun DishEditUiState.withServings(value: Int): DishEditUiState {
    val current = recipe ?: return this
    val servings = value.coerceIn(RecipeLimits.SERVINGS_MIN, RecipeLimits.SERVINGS_MAX)
    return copy(servings = servings, ingredientsText = ingredientsFor(current, servings))
}
```

### ERROR_HANDLING — `MAIN/domain/plan/Validation.kt`
```kotlin
name.isBlank() -> validationFailure("Bitte einen Namen eingeben.")
```

### CACHE_DEFAULTS — `MAIN/data/plan/StoredPlan.kt`
```kotlin
// Für Bilder im gespeicherten Stand (REQ-MEAL-080); ältere Dateien haben die Felder nicht.
val recipeId: String? = null,
```

### NAV_RESULT — `MAIN/MealsNavigation.kt`
```kotlin
val picked by entry.savedStateHandle.getStateFlow<String?>(PICKED_RECIPE_KEY, null).collectAsStateWithLifecycle()
```

### TEST_STRUCTURE — `TEST/ui/PlanScreensTest.kt`
```kotlin
@Test
fun `REQ-MEAL-001 day with dish shows name and cook`() {
    showPlan(planState())
    compose.onNodeWithText("Spaghetti").assertIsDisplayed()
}
```

### LOGGING
Keine neuen Logs. Namen und Zutaten werden nie geloggt.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `MAIN/domain/plan/Courses.kt` | CREATE | `CourseType`, `DishCourse`, `CourseInput`, `CourseDraft`, Validierung |
| `MAIN/domain/plan/Models.kt`, `UseCases.kt` | UPDATE | Felder, Speichern |
| `MAIN/data/plan/Mappers.kt`, `StoredPlan.kt` | UPDATE | API und Cache |
| `MAIN/ui/dish/DishCourseState.kt` | CREATE | Formularzustand und reine Zustandsfunktionen |
| `MAIN/ui/dish/DishCourseSections.kt` | CREATE | Compose-Abschnitte |
| `MAIN/ui/dish/DishEditViewModel.kt`, `DishRecipeState.kt`, `DishEditScreen.kt`, `DishEditSections.kt` | UPDATE | Einbindung |
| `MAIN/MealsNavigation.kt` | UPDATE | Ziel der Rezeptauswahl, Gang in `RecipeViewRoute` |
| `MAIN/ui/recipe/RecipeArgs.kt`, `RecipeViewModel.kt` | UPDATE | Mengen des Gangs |
| `MAIN/ui/plan/WeekPlanScreen.kt`, `MAIN/ui/today/TodayMealCard.kt`, `MAIN/ui/Labels.kt` | UPDATE | Anzeige |
| `RES` | UPDATE | Texte |
| `TEST/fakes/PlanFakes.kt` | UPDATE | `toDish` übernimmt Gänge |
| `TEST/domain/plan/CoursesTest.kt`, `TEST/ui/DishCourseViewModelTest.kt`, `TEST/ui/DishCourseScreensTest.kt` | CREATE | Tests |
| `TEST/data/RemoteMealPlanRepositoryTest.kt`, `DataStorePlanCacheTest.kt`, `TEST/ui/PlanScreensTest.kt`, `TodayMealTest.kt`, `RecipeViewModelsTest.kt` | UPDATE | Tests |
| `android/app/build.gradle.kts` | UPDATE | `versionCode` 18, `versionName` 0.17.0 |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, `android/README.md`, PRD | UPDATE | Doku, Checkliste |

## NOT Building
- Eigener Koch oder eigene Freigabe je Gang, mehr als ein Gang je Typ
- Vorschaubild für Vor-/Nachspeise im Wochenplan (die Kochansicht zeigt das Bild)
- Änderungen an Benachrichtigungen: `ReminderRules.kt` vergleicht nur Status und Begründung; eine Kind-Änderung setzt den Status
  auf `SUBMITTED` und löst den Hinweis schon aus
- Änderungen an der Einkaufslisten-Oberfläche: `formatSources` zeigt den vom Server gelieferten Gangnamen

---

## Step-by-Step Tasks

### Task 1: Domäne
- **IMPLEMENT** `MAIN/domain/plan/Courses.kt`:
```kotlin
/** In der Reihenfolge des Essens. */
enum class CourseType(
    val label: String,
) {
    STARTER("Vorspeise"),
    DESSERT("Nachspeise"),
}

/** Vor- oder Nachspeise eines Gerichts (ADR-0025); [ingredients] sind Anzeigetexte wie bei [Dish]. */
data class DishCourse(
    val type: CourseType,
    val name: String,
    val ingredients: List<String> = emptyList(),
    val recipeId: String? = null,
    val servings: Int? = null,
    val recipeImageId: String? = null,
)

/** Formularwerte (roh, ungeprüft). */
data class CourseInput(
    val type: CourseType,
    val name: String,
    val ingredientsText: String,
    val recipe: RecipeRef? = null,
)

/** Bereinigte Eingabe. */
data class CourseDraft(
    val type: CourseType,
    val name: String,
    val ingredients: List<Ingredient>,
    val recipe: RecipeRef? = null,
)

/** Prüft wie das Hauptgericht; die Meldung nennt den Teil. Zutaten sind immer optional. */
internal fun validateCourses(courses: List<CourseInput>): ApiResult.Failure? =
    courses.firstNotNullOfOrNull { course ->
        val message = (validateDish(course.name, course.ingredientsText)?.error as? AppError.Validation)?.message
        message?.let { validationFailure("${course.type.label}: $it") }
    }

internal fun CourseInput.toDraft() = CourseDraft(type, name.trim(), ingredientsFromText(ingredientsText), recipe)
```
  `Dish` + `courses: List<DishCourse> = emptyList()`, `DishDraft` + `courses: List<CourseDraft> = emptyList()`, `DishInput` +
  `courses: List<CourseInput> = emptyList()` (jeweils letzte Eigenschaft).
  `SaveDishUseCase`: nach `validateDish(...)` → `validateCourses(input.courses)?.let { return it }`; Draft mit
  `courses = input.courses.map { it.toDraft() }`.
- **GOTCHA**: `ingredientsRequired` gilt nur für das Hauptgericht.
- **VALIDATE**: `CoursesTest` und `UseCasesTest`: leerer Name → „Nachspeise: Bitte einen Namen eingeben.“, kein Request.

### Task 2: API und Cache
- **IMPLEMENT** `Mappers.kt`: `DishDraft.toApi()` sendet **immer** `courses = courses.map { it.toApi() }`, nie `null`.
  `ApiDish.toDomain()` übernimmt `courses.orEmpty()`; `ingredients` der Gänge werden mit `Ingredient.displayText()` aus
  `domain/recipe/IngredientLines.kt` zu Anzeigetexten. Ein unbekannter Gang-Typ macht das Gericht ungültig (`null`, wie ein
  unbekannter Status), dafür `mapAllOrNull` nutzen.
- **IMPLEMENT** `StoredPlan.kt`:
```kotlin
@Serializable
data class StoredCourse(
    val type: String,
    val name: String,
    val ingredients: List<String> = emptyList(),
    val recipeId: String? = null,
    val recipeImageId: String? = null,
)
```
  `StoredDish` + `val courses: List<StoredCourse> = emptyList()`; `CACHE_VERSION` bleibt 1.
- **GOTCHA**: Prüfen, dass `[]` wirklich gesendet wird und kotlinx.serialization es nicht als Default weglässt: MockWebServer-Test auf
  den rohen Body `"courses":[]`. Ohne das Feld würde das Entfernen auf dem Server nichts ändern.
- **VALIDATE**: `RemoteMealPlanRepositoryTest` (Lesen, Antwort ohne Feld, Senden, leere Liste), `DataStorePlanCacheTest` (Roundtrip,
  alte Datei ohne `courses` lesbar).

### Task 3: Editor-Zustand
- **IMPLEMENT** `MAIN/ui/dish/DishCourseState.kt`:
```kotlin
data class CourseForm(
    val name: String = "",
    val ingredientsText: String = "",
    val recipeId: String? = null,
    val servings: Int? = null,
    /** Geladenes Rezept; nur damit lassen sich Portionen neu rechnen. */
    val recipe: Recipe? = null,
) {
    val recipeRef: RecipeRef? get() = recipeId?.let { id -> servings?.let { RecipeRef(id, it) } }
}

sealed interface CourseEvent {
    val type: CourseType

    data class Add(override val type: CourseType) : CourseEvent
    data class Remove(override val type: CourseType) : CourseEvent
    data class NameChanged(override val type: CourseType, val value: String) : CourseEvent
    data class IngredientsChanged(override val type: CourseType, val value: String) : CourseEvent
    data class ServingsChanged(override val type: CourseType, val value: Int) : CourseEvent
    data class ClearRecipe(override val type: CourseType) : CourseEvent
}

/**
 * Reine Zustandsänderung. Tippen und Hinzufügen gehen immer außer bei gesperrten Feldern (wie beim Hauptgericht);
 * Portionen, Rezeptbezug und Entfernen warten auf ein ladendes Rezept, sonst öffnete es den Abschnitt wieder.
 */
internal fun DishEditUiState.withCourseEvent(event: CourseEvent): DishEditUiState {
    val needsRecipeIdle = event is CourseEvent.ServingsChanged || event is CourseEvent.ClearRecipe || event is CourseEvent.Remove
    if (fieldsLocked || (needsRecipeIdle && !canUseRecipe)) return this
    val form = courses[event.type]
    return when (event) {
        is CourseEvent.Add -> if (form == null) withCourse(event.type, CourseForm()) else this
        is CourseEvent.Remove -> copy(courses = courses - event.type)
        is CourseEvent.NameChanged -> changed(event.type) { it.copy(name = event.value.take(PlanLimits.NAME_MAX)) }
        is CourseEvent.IngredientsChanged -> changed(event.type) { it.copy(ingredientsText = event.value) }
        is CourseEvent.ServingsChanged -> changed(event.type) { it.withServings(event.value) }
        is CourseEvent.ClearRecipe -> changed(event.type) { it.copy(recipeId = null, servings = null, recipe = null) }
    }
}
```
  Dazu `withCourse(type, form)`, `changed(type, change)` (nur wenn der Abschnitt existiert), `CourseForm.withServings`,
  `withPickedCourseRecipe(type, recipe)` (öffnet den Abschnitt bei Bedarf, Portionen über `defaultServings(presentByDate[date] ?: 0)`),
  `List<DishCourse>.toForms(): Map<CourseType, CourseForm>` und `courseInputs(): List<CourseInput>` in Reihenfolge von
  `CourseType.entries`. `ingredientsFor` in `DishRecipeState.kt` von `private` auf `internal` ändern und wiederverwenden.
- **IMPLEMENT** `DishEditViewModel.kt`:
  - `DishEditUiState` + `val courses: Map<CourseType, CourseForm> = emptyMap()`.
  - `DishEditEvent.Course(val event: CourseEvent)`; in `onRecipe`: `is DishEditEvent.Course -> edit { it.withCourseEvent(event.event) }`.
  - `RecipePicked(val recipeId: String, val course: CourseType? = null)`; `null` = Hauptgericht.
  - `pendingRecipeId: String?` → `pendingPick: DishEditEvent.RecipePicked?`; `pickRecipe(event)` ruft je nach `course`
    `withPickedRecipe` oder `withPickedCourseRecipe`. Beide setzen `isRecipeLoading = false`.
  - `withLoaded`: `courses = existing?.courses.orEmpty().toForms()`.
  - Nach dem Laden je Gang mit `recipeId` das Rezept im Hintergrund laden, wie `loadLinkedRecipe`; Ergebnis nur übernehmen, wenn
    der Gang noch dieselbe `recipeId` und kein Rezept hat.
  - `save()`: `courses = current.courseInputs()` an `DishInput`.
- **GOTCHA**: `canSave` wegen eines leeren Gangnamens **nicht** sperren. Speichern liefert die klare Meldung aus Task 1.
- **GOTCHA**: `PARENT_MOVE` sendet die Gänge unverändert mit; `courseInputs()` hängt nicht von `fieldsLocked` ab.
- **GOTCHA**: Die Datei hat 400 Zeilen. Neue Logik gehört nach `DishCourseState.kt`.
- **VALIDATE**: `DishCourseViewModelTest`, Fälle siehe Testing Strategy.

### Task 4: Rezeptauswahl und Navigation
- **ACTION**: `MealsNavigation.kt`. Das Ziel der Auswahl im `SavedStateHandle` des Editor-Eintrags merken, bevor die Liste öffnet.
  `RecipeListRoute` bleibt unverändert.
- **IMPLEMENT**:
```kotlin
/** Für welchen Teil des Gerichts ein Rezept gewählt wird; `null` = Hauptgericht. */
internal const val PICK_COURSE_KEY = "pickCourse"
```
```kotlin
DishEditRoute(
    args = …,
    pickedRecipe = picked?.let { id -> DishEditEvent.RecipePicked(id, courseOf(entry.savedStateHandle[PICK_COURSE_KEY])) },
    onRecipeConsumed = { entry.savedStateHandle[PICKED_RECIPE_KEY] = null },
    onPickRecipe = { course ->
        entry.savedStateHandle[PICK_COURSE_KEY] = course?.name
        navController.navigate(RecipeListRoute(pick = true))
    },
    onDone = …,
)
```
  `courseOf(name: String?): CourseType?` sucht in `CourseType.entries`. In `DishEditScreen.kt`: `pickedRecipe: DishEditEvent.RecipePicked?`,
  `onPickRecipe: (CourseType?) -> Unit`, `LaunchedEffect(pickedRecipe)` sendet das Event und ruft `onRecipeConsumed`.
- **IMPLEMENT** Kochansicht: `RecipeViewRoute` + `val course: String? = null`, `RecipeViewArgs` + `val course: CourseType? = null`,
  beide Stellen in `mealsGraph`/`recipeGraph` reichen es durch. `RecipeViewModel.loadDish()` liefert statt `Dish?` ein
  `DishMeasures(ingredients: List<String>, servings: Int)?`: mit `args.course` aus dem Gang, sonst aus dem Gericht; weiterhin nur bei
  passender `recipeId` und gesetzten Portionen.
- **GOTCHA**: Vorhandene Tests rufen `DishEditScreen(..., onPickRecipe = {})`. Ein Lambda ohne Parameterliste passt auch auf
  `(CourseType?) -> Unit`.
- **VALIDATE**: `RecipeViewModelsTest`: Gang geöffnet → Mengen und Portionen des Gangs, auch wenn Gericht und Gang dasselbe Rezept haben.

### Task 5: Editor-Oberfläche
- **IMPLEMENT**: `RecipeSection` in `DishEditSections.kt` in eine zustandsarme Fassung aufteilen, die beide Stellen nutzen:
```kotlin
@Composable
internal fun RecipeLink(
    recipeId: String?,
    recipe: Recipe?,
    servings: Int?,
    enabled: Boolean,
    onPick: () -> Unit,
    onServings: (Int) -> Unit,
    onClear: () -> Unit,
)
```
  Neue Datei `DishCourseSections.kt`: `CourseSections(state, onEvent, onPickRecipe: (CourseType) -> Unit)` läuft über
  `CourseType.entries`. Ohne Abschnitt ein `OutlinedButton` „+ Vorspeise“ / „+ Nachspeise“ (nicht bei `fieldsLocked`), sonst
  `HorizontalDivider`, Überschrift, `RecipeLink`, Name mit Zähler, Zutaten und `TextButton` „… entfernen“.
  `RecipeLink` und der Entfernen-Knopf bekommen `enabled = state.canUseRecipe`, die Textfelder `enabled = !state.fieldsLocked`.
  In `EditorBody` direkt nach `DishFields(state, onEvent)` einfügen.
- **RES**:
```xml
<string name="dish_course_add">+ %1$s</string>
<string name="dish_course_remove">%1$s entfernen</string>
<string name="dish_course_name">Name der %1$s</string>
<string name="dish_course_ingredients">Zutaten der %1$s (eine pro Zeile, optional)</string>
<string name="dish_course_pick">Rezept für %1$s wählen</string>
<string name="course_line">%1$s: %2$s</string>
```
- **GOTCHA**: Mehrere gleiche Texte („Aus Rezept wählen“) brechen `onNodeWithText`. Der Knopf im Gang bekommt deshalb die
  `contentDescription` aus `dish_course_pick`; Feldbeschriftungen nennen den Gang.
- **GOTCHA**: `ReviewSection` steht über den Feldern, Eltern könnten freigeben, ohne die Nachspeise zu sehen. In `ReviewSection`
  deshalb unter „… hat eingereicht“ je Gang eine Zeile `course_line` aus `state.existing.courses` zeigen (REQ-MEAL-082).
- **VALIDATE**: `DishCourseScreensTest`; bestehende `RecipeScreensTest`, `CookingScreensTest`, `PlanScreensTest` bleiben grün.

### Task 6: Wochenplan und „Heute“
- **IMPLEMENT**: In `DishSummary` nach dem Rezept-Link des Hauptgerichts je Gang (Reihenfolge `CourseType`) eine Zeile `course_line`
  (`bodyMedium`) und, wenn `recipeId != null && showRecipeLink`, einen `TextButton` „Rezept ›“ mit
  `RecipeViewArgs(recipeId, dish.date, dish.id, course.type)` und `plan_recipe_description` mit dem Gangnamen.
  In `TodayMealCard.DishInfo` nach `today_cook` je Gang eine Zeile `course_line`.
- **GOTCHA**: `DishSummary` nicht weiter aufblähen; eine private Composable `CourseLines` anlegen.
- **VALIDATE**: `PlanScreensTest`, `TodayMealTest`.

### Task 7: Version und Dokumentation
- `android/app/build.gradle.kts`: `versionCode = 18`, `versionName = "0.17.0"` (vorher prüfen, ob 17/0.16.0 noch aktuell ist).
- `docs/03-design/meals.md`: „App-Seite (Phase 11b)“ mit Zustand, Navigationsergebnis, Cache-Feld, Regeln zu `PARENT_MOVE`.
- `traceability.md`: App-Tests bei REQ-MEAL-081–085 ergänzen.
- `android/README.md`: „Abnahme-Checkliste Phase 11b“ aus der Liste unten.
- PRD Phase 11: 11b als umgesetzt, Geräte-Abnahme offen.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-081 added dessert is saved with the dish` | Add, Name, Save | Draft mit `DESSERT` | |
| `REQ-MEAL-081 removed dessert is saved as empty list` | Remove, Save | `courses` leer | ✓ |
| `REQ-MEAL-081 blank course name blocks saving with message` | leerer Name | Meldung mit „Nachspeise:“, kein Request | ✓ |
| `REQ-MEAL-081 child may add dessert without ingredients` | Kind-Modus | gespeichert | ✓ |
| `REQ-MEAL-081 moving an invalid day keeps the courses` | `PARENT_MOVE` | Gänge unverändert im Draft | ✓ |
| `REQ-MEAL-081 fields are locked while moving` | Course-Event | Zustand unverändert | ✓ |
| `REQ-MEAL-081 typing a course name while a recipe loads is kept` | NameChanged bei `isRecipeLoading` | Name übernommen | ✓ |
| `REQ-MEAL-084 recipe for dessert leaves main dish untouched` | `RecipePicked(id, DESSERT)` | nur Nachspeise geändert | |
| `REQ-MEAL-084 servings of dessert recalculate only the dessert` | ServingsChanged | Hauptgericht gleich | ✓ |
| `REQ-MEAL-084 recipe picked before loading lands on the dessert` | Pick während `isLoading` | nach dem Laden in der Nachspeise | ✓ |
| `REQ-MEAL-084 cooking view shows the measures of the dessert` | `course = DESSERT` | Mengen des Gangs | |
| `REQ-MEAL-082 review shows the dessert` | `PARENT_REVIEW` | Zeile sichtbar | |
| `REQ-MEAL-083 week plan and today show both courses` | beide Gänge | Zeilen sichtbar | |
| `REQ-MEAL-083 stored week contains courses` | Cache | Roundtrip; alte Datei lesbar | ✓ |

### Edge Cases Checklist
- [ ] Antwort ohne `courses`
- [ ] 60 Zeichen Name, 31 Zutaten
- [ ] Rezept des Gangs nicht ladbar → Bezug bleibt, kein Stepper
- [ ] Offline: Gänge sichtbar, kein „Rezept ›“

---

## Validation Commands

Ohne `sdk.dir` in `local.properties` jeweils `ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

```bash
cd android && ./gradlew ktlintCheck detekt lintDebug
```
EXPECT: keine Befunde

```bash
cd android && ./gradlew :feature:meals:testDebugUnitTest
```
EXPECT: alle grün

```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: wie CI, Coverage ≥ 80 %. Läuft länger als 2 Minuten → im Hintergrund starten.

### Manual Validation (Eltern- und Kind-Testhandy gegen die Testinstanz, ADR-0015; Backend 11a deployt)
- [ ] Eltern: „Kartoffelsuppe“ mit Nachspeise „Apfelringe“ und Zutat „4 Äpfel“ speichern → Wochenplan zeigt beides
- [ ] Einkaufsliste nennt „4 Äpfel“ mit Herkunft „Apfelringe (Di)“
- [ ] Nachspeise aus Rezept wählen → Hauptgericht bleibt; „Rezept ›“ zeigt die Mengen der Nachspeise
- [ ] Nachspeise entfernen und speichern → überall weg, Hauptgericht unverändert
- [ ] Kind reicht Gericht mit Vorspeise ein → Eltern sehen sie beim Prüfen, eine Freigabe gilt für alles
- [ ] Kind ändert danach die Vorspeise → wartet erneut auf Freigabe
- [ ] „Heute“ zeigt Vor- und Nachspeise; WLAN aus: Wochenplan zeigt sie weiter
- [ ] Tastatur verdeckt die unteren Felder im Editor nicht

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Gerichte ohne Vor-/Nachspeise sehen aus und verhalten sich wie bisher
- [ ] Entfernen kommt beim Server an (`"courses":[]`)

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Leere Liste wird nicht serialisiert | Medium | Entfernen wirkungslos | Test auf den rohen Body (Task 2) |
| Gewähltes Rezept landet im falschen Teil | Medium | Hauptgericht überschrieben | Ziel im `SavedStateHandle`, Tests in Task 3 |
| Freigabe ohne Blick auf die Nachspeise | Medium | falsche Freigabe | Zeilen in `ReviewSection` (Task 5) |
| Editor wird lang | Low | Scrollen | Abschnitte nur auf Wunsch offen |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/vor-nachspeise-app.plan.md`
- Nach dem Rollout alle Familienhandys aktualisieren: Ältere Versionen zeigen Vor- und Nachspeise nicht an.
