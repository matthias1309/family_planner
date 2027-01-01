# Plan: Ernährungsform am Rezept – App (MEAL Phase 13b)

## Summary
Eltern setzen im Editor und in „Rezepte zuordnen“ die Ernährungsform, alle sehen sie am Rezept und können danach filtern.
Alle vorhandenen Rezepte kommen in „Rezepte zuordnen“ noch einmal vor, mit vorausgewählter Mahlzeit und Hauptzutat.

## User Story
Als Familienmitglied möchte ich nach Ernährungsform filtern, z. B. wenn Besuch kommt.

## Problem → Solution
Ob ein Rezept vegetarisch oder glutenfrei ist, weiß nur, wer es kennt → geprüfte Angabe am Rezept, Filter und ein
Durchgang für die vorhandenen Rezepte.

## Metadata
- **Complexity**: Medium
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 13b (REQ-MEAL-093, -094, -095)
- **Architektur**: `docs/02-architecture/adr/0027-recipe-diets.md`
- **Voraussetzung**: 13a gemergt (API 0.18.0)
- **Estimated Files**: ~28
- **Branch**: `feat/ernaehrungsform-app`

Pfadkürzel:
- `MAIN` = `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals`
- `TEST` = `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals`
- `RES` = `android/feature/meals/src/main/res/values/strings.xml`

---

## UX Design

### Before
```
Editor / Rezepte zuordnen            Liste, „Filter“ offen
Mahlzeit                             (Filter) (Lange nicht gehabt)
(Vorspeise) (●Hauptspeise) …         Hauptzutat
Hauptzutat (höchstens zwei)          (Fleisch) (Fisch) (Nudeln) …
(Fleisch) (Fisch) (●Nudeln) …
```

### After
```
Editor / Rezepte zuordnen            Liste, „Filter“ offen
Mahlzeit                             (Filter (1)) (Lange nicht gehabt)
(Vorspeise) (●Hauptspeise) …         Nicht geprüfte Rezepte sind ausgeblendet.
Hauptzutat (höchstens zwei)          Hauptzutat
(Fleisch) (Fisch) (●Nudeln) …        (Fleisch) (Fisch) (Nudeln) …
Ernährungsform                       Ernährungsform
Nicht gewählt heißt „nicht geprüft“. (Vegetarisch) (Vegan) (●Laktosefrei) (Glutenfrei)
(Vegetarisch) (Vegan) …

Rezeptansicht
Hauptspeise · Nudeln · Vegetarisch
Laktose: nicht geprüft · Gluten: nicht geprüft
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Editor: „Vegan“ | – | setzt auch „Vegetarisch“ und „Laktosefrei“ und sperrt sie | Abwählen entfernt alle drei |
| Editor: Fleisch/Fisch | – | sperrt „Vegetarisch“ und „Vegan“ und entfernt sie | war „Vegan“ gewählt, geht auch „Laktosefrei“ |
| „Filter (n)“ | zählt Hauptzutaten | zählt Hauptzutaten und Ernährungsformen | |
| „Rezepte zuordnen (n)“ | nur nie zugeordnete | auch solche ohne bestätigte Ernährungsform | nach dem Update also alle |
| Vorschlag Hauptzutat im Durchgang | bei leerer Hauptzutat | nur bei noch nie zugeordneten Rezepten | bestätigte Nachspeisen bleiben ohne |

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0027-recipe-diets.md` | Regeln und Begründung |
| P0 | `MAIN/domain/recipe/RecipeCategories.kt`, `RecipeFilter.kt`, `Models.kt`, `UseCases.kt` | werden erweitert |
| P0 | `MAIN/ui/recipes/RecipeCategorizeViewModel.kt` (`openRecipes`, `show`) | Warteschlange und Vorschlag |
| P0 | `MAIN/ui/recipe/RecipeEditViewModel.kt` (`changeCategories`) | Vorschlag übernehmen |
| P1 | `MAIN/ui/recipe/CategoryChips.kt`, `RecipeCategorySection.kt`, `RecipeScreen.kt`, `MAIN/ui/recipes/RecipeFilterBar.kt`, `RecipeListViewModel.kt`, `RecipeCategorizeScreen.kt` | Oberfläche |
| P1 | `MAIN/data/recipe/Mappers.kt` | Mapping |
| P1 | `TEST/ui/RecipeCategorizeViewModelTest.kt`, `RecipeCategoryViewModelsTest.kt`, `RecipeScreensTest.kt`, `TEST/data/RemoteRecipeRepositoryTest.kt` | Testaufbau |

**External research:** keine nötig, nur vorhandene interne Muster.

---

## Patterns to Mirror

### DOMAIN — `MAIN/domain/recipe/RecipeCategories.kt`
```kotlin
/** Eine dritte Hauptzutat wird ignoriert. */
fun toggled(ingredient: MainIngredient): RecipeCategories {
    val changed = mainIngredients.toggled(ingredient)
    return if (changed.size > RecipeLimits.MAIN_INGREDIENTS_MAX) this else copy(mainIngredients = changed)
}
```

### CHIPS — `MAIN/ui/recipe/CategoryChips.kt`
```kotlin
FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    MealType.entries.forEach { type ->
        FilterChip(selected = type in selected, onClick = { onToggle(type) }, label = { Text(type.label) }, enabled = enabled)
    }
}
```

### MAPPING — `MAIN/data/recipe/Mappers.kt`
```kotlin
private fun RecipeCategories.apiMainIngredients() = mainIngredients.sorted().map { ApiRecipeMainIngredient.valueOf(it.name) }
```

### ERROR_HANDLING
Keine neuen Fehlerwege: Fehler laufen wie bisher über `ApiResult.Failure` und `ErrorText`. Den Konflikt mit Fleisch/Fisch
verhindert die Auswahl, der Server prüft zusätzlich. In der App wird nicht geloggt.

### TEST_STRUCTURE — `TEST/ui/RecipeCategorizeViewModelTest.kt`
```kotlin
@Test
fun `REQ-MEAL-087 recipe without a suggestion is not marked`() {
    val state = viewModel().state.value

    assertEquals(apfelmus.categories, state.categories)
    assertFalse(state.isSuggestion)
}
```

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `MAIN/domain/recipe/RecipeCategories.kt` | UPDATE | `Diet`, Regeln |
| `MAIN/domain/recipe/RecipeFilter.kt`, `Models.kt`, `UseCases.kt` | UPDATE | Filter, Bestätigung, Cache |
| `MAIN/data/recipe/Mappers.kt` | UPDATE | Mapping |
| `MAIN/ui/recipe/CategoryChips.kt`, `RecipeCategorySection.kt`, `RecipeEditViewModel.kt`, `RecipeScreen.kt` | UPDATE | Editor, Anzeige |
| `MAIN/ui/recipes/RecipeFilterBar.kt`, `RecipeListViewModel.kt` | UPDATE | Filter |
| `MAIN/ui/recipes/RecipeCategorizeViewModel.kt`, `RecipeCategorizeScreen.kt` | UPDATE | Durchgang |
| `RES` | UPDATE | Texte |
| `TEST/domain/recipe/RecipeCategoriesTest.kt` | CREATE | Regeln |
| `TEST/domain/recipe/RecipeFilterTest.kt`, `UseCasesTest.kt`, `TEST/data/RemoteRecipeRepositoryTest.kt`, `TEST/ui/RecipeCategoryViewModelsTest.kt`, `RecipeCategorizeViewModelTest.kt`, `RecipeCategorizeScreenTest.kt`, `RecipeScreensTest.kt` | UPDATE | Tests |
| `android/app/build.gradle.kts`, `android/README.md`, `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, PRD | UPDATE | Version, Doku |

## NOT Building
- Vorschlag einer Ernährungsform aus Zutaten, auch nicht „vegetarisch“
- Ernährungsform in der Listenzeile
- Hinweis, wenn sich nur die Zutaten eines geprüften Rezepts ändern
- Vorauswahl der Ernährungsform beim Planen
- Änderungen an `api/` oder `backend/`

---

## Step-by-Step Tasks

Reihenfolge je Task: Test schreiben (RED), umsetzen (GREEN).

### Task 1: Domäne
- **ACTION**: `RecipeCategories.kt`.
- **IMPLEMENT**:
```kotlin
/** Ein fehlender Wert heißt „nicht geprüft“, nie „enthält“ (ADR-0027). */
enum class Diet(
    val label: String,
) {
    VEGETARIAN("Vegetarisch"),
    VEGAN("Vegan"),
    LACTOSE_FREE("Laktosefrei"),
    GLUTEN_FREE("Glutenfrei"),
}

private val ImpliedByVegan = setOf(Diet.VEGETARIAN, Diet.LACTOSE_FREE)
private val VeganGroup = ImpliedByVegan + Diet.VEGAN
private val Meatless = setOf(Diet.VEGETARIAN, Diet.VEGAN)
private val MeatOrFish = setOf(MainIngredient.MEAT, MainIngredient.FISH)
```
  `RecipeCategories` bekommt am Ende `val diets: Set<Diet> = emptySet(),` und:
```kotlin
private val hasMeatOrFish: Boolean get() = mainIngredients.any { it in MeatOrFish }

/** Nicht umschaltbar: durch „Vegan“ gesetzt oder durch Fleisch/Fisch ausgeschlossen (REQ-MEAL-093). */
val lockedDiets: Set<Diet>
    get() =
        when {
            hasMeatOrFish -> Meatless
            Diet.VEGAN in diets -> ImpliedByVegan
            else -> emptySet()
        }

/** „Vegan“ nimmt beim Abwählen mit, was es gesetzt hat: Sonst bliebe ein ungeprüftes „Laktosefrei“ stehen. */
fun toggled(diet: Diet): RecipeCategories =
    when {
        diet in lockedDiets -> this
        diet != Diet.VEGAN -> copy(diets = diets.toggled(diet))
        Diet.VEGAN in diets -> copy(diets = diets - VeganGroup)
        else -> copy(diets = diets + VeganGroup)
    }

/** Einziger Weg, Hauptzutaten zu setzen: Fleisch oder Fisch entfernt „Vegetarisch“ und „Vegan“. */
fun withMainIngredients(ingredients: Set<MainIngredient>): RecipeCategories {
    val changed = copy(mainIngredients = ingredients)
    if (!changed.hasMeatOrFish) return changed
    return changed.copy(diets = diets - if (Diet.VEGAN in diets) VeganGroup else Meatless)
}
```
  `toggled(ingredient)` endet mit `else withMainIngredients(changed)` statt `copy(...)`.
- **ACTION** `Models.kt`: `RecipeSummary` bekommt am Ende:
```kotlin
    /** `false`, solange kein Elternteil die Ernährungsform gespeichert hat; steuert nur den Durchgang, nicht die Anzeige. */
    val dietsConfirmed: Boolean = true,
) {
    /** Kommt in „Rezepte zuordnen“ vor (REQ-MEAL-092, -095). */
    val needsAssignment: Boolean get() = !categorized || !dietsConfirmed
}
```
- **ACTION** `RecipeFilter.kt`: dritte Eigenschaft `val diets: Set<Diet> = emptySet(),`; `isActive` um `|| diets.isNotEmpty()`
  ergänzen; `matches` um `&& categories.diets.containsAll(diets)`; dazu:
```kotlin
/** Diese Filter blenden auch nur nicht geprüfte Rezepte aus; die Liste sagt das dazu (REQ-MEAL-094). */
val hidesUnchecked: Boolean get() = Diet.LACTOSE_FREE in diets || Diet.GLUTEN_FREE in diets
```
  KDoc der Klasse: innerhalb einer Gruppe ODER, bei der Ernährungsform UND.
- **GOTCHA**: Der Filter schaltet mit `Set.toggled` um, **nicht** mit `RecipeCategories.toggled`. „Vegan“ im Filter wählt nichts
  mit aus; der Server speichert vegane Rezepte ohnehin auch als vegetarisch und laktosefrei.
- **VALIDATE**: `RecipeCategoriesTest`, `RecipeFilterTest`.

### Task 2: Daten und Cache
- **ACTION** `Mappers.kt`: `categoriesOf` bekommt `diets: List<ApiRecipeDiet>?` als dritten Parameter und setzt
  `diets = diets?.map { Diet.valueOf(it.name) }?.toSet().orEmpty()`. `ApiRecipeSummary.toDomain`:
  `dietsConfirmed = dietsConfirmed ?: true` (älterer Server: kein endloser Durchgang). Senden:
```kotlin
private fun RecipeCategories.apiDiets() = diets.sorted().map { ApiRecipeDiet.valueOf(it.name) }
```
  `SaveRecipeRequest` mit `diets = categories.apiDiets()`; `SaveRecipeCategoriesRequest(apiMealTypes(), apiMainIngredients(), apiDiets())`.
- **ACTION** `UseCases.kt`: `dietsConfirmed = true` in `Recipe.toSummary` **und** in `SaveRecipeCategoriesUseCase` (`it.copy(…)`).
- **ACTION** Vorhandene Tests mit exaktem JSON in `RemoteRecipeRepositoryTest` („puts both lists in enum order“, „sends an empty
  main ingredient list“) um `,"diets":[]` ergänzen.
- **GOTCHA**: `diets` immer senden, auch `[]`. Nur so gilt „ohne Ernährungsform bestätigt“ (REQ-MEAL-095).
- **VALIDATE**: `cd android && ./gradlew :feature:meals:testDebugUnitTest --tests '*RemoteRecipeRepositoryTest' --tests '*UseCasesTest'`

### Task 3: Chips, Texte, Editor und Rezeptansicht
- **ACTION** `RES`:
```xml
    <string name="recipe_diet_label">Ernährungsform</string>
    <string name="recipe_diet_hint">Nicht gewählt heißt „nicht geprüft“.</string>
    <string name="recipe_lactose_unchecked">Laktose: nicht geprüft</string>
    <string name="recipe_gluten_unchecked">Gluten: nicht geprüft</string>
    <string name="recipes_unchecked_hidden">Nicht geprüfte Rezepte sind ausgeblendet.</string>
```
- **ACTION** `CategoryChips.kt`:
```kotlin
/** Ernährungsformen als Chips; [locked] sind sichtbar, aber nicht umschaltbar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DietChips(
    selected: Set<Diet>,
    onToggle: (Diet) -> Unit,
    enabled: Boolean = true,
    locked: Set<Diet> = emptySet(),
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Diet.entries.forEach { diet ->
            FilterChip(
                selected = diet in selected,
                onClick = { onToggle(diet) },
                label = { Text(diet.label) },
                enabled = enabled && diet !in locked,
            )
        }
    }
}
```
- **ACTION** `RecipeEditViewModel.kt`: `RecipeCategoryEvent.DietToggled(val diet: Diet)`; in `changeCategories`:
```kotlin
is RecipeCategoryEvent.DietToggled -> it.categories.toggled(event.diet)
RecipeCategoryEvent.SuggestionAccepted ->
    it.categories.withMainIngredients(it.suggestion.ifEmpty { it.categories.mainIngredients })
```
- **ACTION** `RecipeCategorySection.kt`: nach dem Vorschlag Überschrift, Hinweis (`bodySmall`) und `DietChips` mit
  `locked = state.categories.lockedDiets`.
- **ACTION** `RecipeScreen.kt`: `label()` hängt `diets.sorted().map { it.label }` an. Darunter, als eigene Zeile (`bodySmall`):
```kotlin
/** Fehlt die Angabe, wurde sie nicht geprüft; „enthält …“ behauptet die App nie (REQ-MEAL-093). */
@Composable
private fun UncheckedDiets(diets: Set<Diet>) {
    val unchecked =
        listOfNotNull(
            stringResource(R.string.recipe_lactose_unchecked).takeIf { Diet.LACTOSE_FREE !in diets },
            stringResource(R.string.recipe_gluten_unchecked).takeIf { Diet.GLUTEN_FREE !in diets },
        )
    if (unchecked.isNotEmpty()) Text(unchecked.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
}
```
- **GOTCHA**: Die Zeile steht auch bei Rezepten mit `dietsConfirmed = true`. Die Bestätigung steuert nur den Durchgang.
- **VALIDATE**: `RecipeCategoryViewModelsTest`, `RecipeScreensTest`.

### Task 4: Filter in der Liste
- **ACTION** `RecipeListViewModel.kt`: Event `DietToggled(val diet: Diet)` →
  `changeFilter { it.copy(diets = it.diets.toggled(event.diet)) }`.
  `uncategorizedCount` zählt `recipes.count { it.needsAssignment }`.
- **ACTION** `RecipeFilterBar.kt`: `val count = state.filter.mainIngredients.size + state.filter.diets.size`. Direkt unter der
  Chip-Zeile, **außerhalb** von `if (state.showFilter)`:
  `if (state.filter.hidesUnchecked) Text(stringResource(R.string.recipes_unchecked_hidden), style = MaterialTheme.typography.bodySmall)`.
  Im aufgeklappten Teil nach den Hauptzutaten Überschrift `recipe_diet_label` und `DietChips`.
- **GOTCHA**: Der Hinweis muss auch bei zugeklapptem Filter und leerem Ergebnis stehen, sonst wirkt die Liste vollständig.
- **GOTCHA**: Mit offenem Filter rutschen Listeneinträge aus dem Testfenster; `scrollListTo` in `RecipeScreensTest` benutzen.
- **VALIDATE**: `RecipeScreensTest`, `RecipeCategoryViewModelsTest`.

### Task 5: „Rezepte zuordnen“
- **ACTION** `RecipeCategorizeViewModel.kt`: Event `DietToggled(val diet: Diet)` →
  `edit { it.copy(categories = it.categories.toggled(event.diet)) }` (`isSuggestion` bleibt). Warteschlange und Vorauswahl:
```kotlin
private fun openRecipes(all: List<RecipeSummary>) = all.filter { it.needsAssignment }.sortedBy { it.name.lowercase() }
```
```kotlin
/** Schon zugeordnete Rezepte bekommen keinen Vorschlag mehr: Ohne Hauptzutat war Absicht (REQ-MEAL-095). */
val suggestion =
    if (recipe == null || recipe.categorized || stored.mainIngredients.isNotEmpty()) {
        emptySet()
    } else {
        suggestMainIngredients(recipe.ingredientNames)
    }
return copy(
    index = index,
    categories = if (suggestion.isEmpty()) stored else stored.withMainIngredients(suggestion),
    isSuggestion = suggestion.isNotEmpty(),
    isBusy = false,
    error = null,
)
```
- **ACTION** `RecipeCategorizeScreen.kt`, `Choice`: nach den Hauptzutaten Überschrift (`titleMedium`), Hinweis und `DietChips`
  mit `enabled = !state.isBusy` und `locked = state.categories.lockedDiets`.
- **GOTCHA**: Die halbe Sekunde Sperre nach dem Weiterblättern und die Sperre beim Speichern gelten unverändert.
- **VALIDATE**: `RecipeCategorizeViewModelTest`, `RecipeCategorizeScreenTest`.

### Task 6: Version und Dokumentation
- `android/app/build.gradle.kts`: `versionCode = 21`, `versionName = "0.20.0"` (vorher den aktuellen Stand prüfen).
- `docs/03-design/meals.md`: Abschnitt „App-Seite (Phase 13b)“; im Abschnitt 12c die Warteschlange und den Vorschlag anpassen.
- `docs/04-verification/traceability.md`: REQ-MEAL-093 bis -095 um die App-Tests ergänzen, „Abnahme offen“.
- `android/README.md`: „Abnahme-Checkliste Phase 13b“ mit den Punkten aus „Manual Validation“. PRD Phase 13: 13b vermerken,
  Plan-Link auf `completed/` anpassen.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-093 vegan sets and locks vegetarian and lactose free` | `toggled(VEGAN)` | drei Werte, zwei gesperrt | |
| `REQ-MEAL-093 removing vegan removes what it set` | zweimal `toggled(VEGAN)` | leer | ✓ |
| `REQ-MEAL-093 gluten free survives removing vegan` | glutenfrei, dann vegan an/aus | `{GLUTEN_FREE}` | ✓ |
| `REQ-MEAL-093 a locked diet is ignored` | vegan, `toggled(VEGETARIAN)` | unverändert | ✓ |
| `REQ-MEAL-093 meat or fish removes and locks vegetarian and vegan` | vegan + Fleisch | auch „laktosefrei“ weg | |
| `REQ-MEAL-093 meat keeps lactose free without vegan` | `{LACTOSE_FREE}` + Fleisch | unverändert | ✓ |
| `REQ-MEAL-093 accepting a meat suggestion removes vegetarian` | Editor, Zutat „Hackfleisch“ | `{MEAT}`, nicht vegetarisch | ✓ |
| `REQ-MEAL-094 all chosen diets must match` | vegetarisch + glutenfrei | nur Rezept mit beidem | |
| `REQ-MEAL-094 vegan in the filter selects nothing else` | `DietToggled(VEGAN)` | `{VEGAN}` | ✓ |
| `REQ-MEAL-094 reset clears the diets` | `ResetFilter` | leer, `isActive = false` | |
| `REQ-MEAL-094 hint shows with a closed filter and no result` | laktosefrei, zugeklappt | Hinweis sichtbar | ✓ |
| `REQ-MEAL-094 no hint for vegetarian` | vegetarisch | kein Hinweis | ✓ |
| `REQ-MEAL-093 view never claims lactose or gluten` | ohne Angabe, auch bestätigt | „Laktose: nicht geprüft · Gluten: nicht geprüft“ | |
| `REQ-MEAL-093 older server gives no diets and no open recipe` | Felder fehlen | leer, `dietsConfirmed = true` | ✓ |
| `REQ-MEAL-093 saving always sends the diets` | leere Auswahl | `"diets":[]` im Body | ✓ |
| `REQ-MEAL-095 assigned recipe without diets is in the queue` | `categorized = true`, `dietsConfirmed = false` | enthalten, gezählt | |
| `REQ-MEAL-095 assigned recipe gets no main ingredient suggestion` | zugeordnet, ohne Hauptzutat, Zutat „Spaghetti“ | leer, `isSuggestion = false` | ✓ |
| `REQ-MEAL-095 confirming without diets closes the recipe` | `Confirm` | Cache: `dietsConfirmed = true` | ✓ |
| `REQ-MEAL-095 diet chips report events and lock while saving` | Bildschirm | Event, gesperrt bei `isBusy` | |

### Edge Cases Checklist
- [ ] Alle Chips gewählt, große Schrift
- [ ] Netzfehler beim Bestätigen behält die Ernährungsform
- [ ] Import im Editor ändert die Ernährungsform nicht
- [ ] Kind sieht die Angabe, aber weder Editor noch Durchgang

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
- [ ] „Vegan“ wählen → „Vegetarisch“ und „Laktosefrei“ gewählt und gesperrt; abwählen → alle drei weg
- [ ] Hauptzutat Fleisch → „Vegetarisch“ und „Vegan“ gesperrt
- [ ] Das Kind sieht am Rezept die Ernährungsform bzw. „Laktose: nicht geprüft · Gluten: nicht geprüft“
- [ ] „Vegetarisch“ + „Glutenfrei“ zeigt nur Rezepte mit beidem; der Hinweis auf nicht geprüfte Rezepte steht auch bei zugeklapptem Filter
- [ ] Nach dem Update zeigt „Rezepte zuordnen (n)“ alle Rezepte; Mahlzeit und Hauptzutat sind vorausgewählt
- [ ] Zugeordnete Nachspeise ohne Hauptzutat: kein Vorschlag; ohne Ernährungsform bestätigen → erscheint nicht erneut
- [ ] Große Schrift: Die Chips brechen um, „Bestätigen“ bleibt erreichbar

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Nirgends steht „enthält Laktose/Gluten“, und die App schlägt keine Ernährungsform vor
- [ ] In Phase 12 bestätigte Mahlzeiten und Hauptzutaten bleiben im Durchgang unverändert

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Vorschlag überschreibt bestätigte „keine Hauptzutat“ | High ohne Task 5 | falsche Zuordnung | `recipe.categorized` prüfen, eigener Test |
| Ungeprüftes „laktosefrei“ bleibt nach einem Fehltipp stehen | Medium | gesundheitlich relevant | „Vegan“ nimmt beim Abwählen alles mit, Test |
| Zutaten werden geändert, Ernährungsform nicht | Medium | veraltete Angabe | bewusst beim Elternteil (ADR-0027); Chips stehen im selben Editor |
| Durchgang über alle Rezepte ist mühsam | Medium | bleibt liegen | jederzeit abbrechbar, Vorauswahl aus Phase 12 |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/ernaehrungsform-app.plan.md`
- Nach der Abnahme alle Familienhandys aktualisieren, dann die Ernährungsform nachtragen.
