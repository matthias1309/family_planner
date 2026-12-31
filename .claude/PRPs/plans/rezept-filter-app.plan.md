# Plan: Rezepte ordnen & filtern – App (MEAL Phase 12b)

## Summary
Der Rezept-Editor bekommt Mahlzeit und Hauptzutat (mit Vorschlag), die Rezeptliste Filter-Chips, „Lange nicht gehabt“ und
die Suche in Zutaten. Beim Planen ist die passende Mahlzeit vorausgewählt. Alles läuft auf der geladenen Liste, ohne
zusätzliche Requests.

## User Story
Als Familienmitglied möchte ich die Rezepte filtern und nach „Lange nicht gehabt“ sortieren, damit ich beim Planen schnell
etwas Passendes finde.

## Problem → Solution
Eine lange alphabetische Liste mit Namenssuche → Chips für die Mahlzeit, aufklappbare Hauptzutaten, zweite Sortierung.

## Metadata
- **Complexity**: Medium–Large
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 12b (REQ-MEAL-086 bis -091, App-Anteil)
- **Architektur**: `docs/02-architecture/adr/0026-recipe-categories.md`, `0018-show-last-loaded-list.md`
- **Voraussetzung**: 12a gemergt (Vertrag 0.17.0)
- **Estimated Files**: ~28
- **Branch**: `feat/rezept-filter-app`

Pfadkürzel:
- `MAIN` = `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals`
- `TEST` = `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals`
- `RES` = `android/feature/meals/src/main/res/values/strings.xml`

---

## UX Design

### Before
```
Rezepte
[Suchen                       ]
▣ Bunte Gemüse Quesadilla     ›
  4 Portionen
```

### After
```
Rezepte
[Suchen                       ]
(Vorspeise) (●Hauptspeise) (Nachspeise)
(Filter (1)) (Lange nicht gehabt)
  Hauptzutat                        ← nur aufgeklappt
  (Fleisch) (Fisch) (●Nudeln) (Reis) …
▣ Spaghetti mit Lauch-Carbonara ›
  4 Portionen · zuletzt vor 5 Wochen

Editor, unter „Portionen“:
Mahlzeit    (Vorspeise) (●Hauptspeise) (Nachspeise)
Hauptzutat (höchstens zwei)
            (Fleisch) (Fisch) (Nudeln) …
            Vorschlag: Nudeln  [Übernehmen]
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Rezeptliste | Suche im Namen | + Zutaten, Chips, Sortierung | Filter bleiben, solange der Bildschirm lebt |
| Rezeptauswahl beim Planen | alle Rezepte | passende Mahlzeit vorausgewählt | abwählbar |
| Rezept-Editor | – | Mahlzeit (Pflicht), Hauptzutat | nur Eltern |
| Rezeptansicht | – | Zeile „Hauptspeise · Nudeln“ | alle |

---

## Mandatory Reading

| Priority | File | Why |
|---|---|---|
| P0 | `docs/02-architecture/adr/0026-recipe-categories.md` | Regeln |
| P0 | `MAIN/domain/recipe/Models.kt`, `UseCases.kt`, `Validation.kt`, `RecipeListCache.kt` | werden erweitert |
| P0 | `MAIN/data/recipe/Mappers.kt` | Mapping, `null` = unlesbar |
| P0 | `MAIN/ui/recipes/RecipeListScreen.kt`, `RecipeListViewModel.kt` | Liste |
| P0 | `MAIN/ui/recipe/RecipeEditScreen.kt`, `RecipeEditViewModel.kt`, `RecipeScreen.kt`, `RecipeArgs.kt` | Editor, Ansicht |
| P0 | `MAIN/MealsNavigation.kt:56-60`, `:173-188`, `:208-225` | Weg der Rezeptauswahl |
| P1 | `android/feature/leisure/src/main/kotlin/de/familyplanner/android/feature/leisure/ui/list/IdeaFilterRow.kt` | Chips in `FlowRow` |
| P1 | `android/core/ui/src/main/kotlin/de/familyplanner/android/core/ui/Formatting.kt:9` | `BerlinZone` |
| P1 | `TEST/ui/RecipeViewModelsTest.kt`, `TEST/ui/RecipeScreensTest.kt`, `TEST/fakes/RecipeFakes.kt`, `TEST/data/RemoteRecipeRepositoryTest.kt` | Testaufbau |

**External research:** keine nötig, nur vorhandene interne Muster.

---

## Patterns to Mirror

### ENUM_LABEL — `MAIN/domain/plan/*` (`CourseType`)
```kotlin
enum class CourseType(
    val label: String,
) {
    STARTER("Vorspeise"),
    DESSERT("Nachspeise"),
}
```

### CHIPS — `IdeaFilterRow.kt:49-75`
```kotlin
@OptIn(ExperimentalLayoutApi::class)
…
FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    options.forEach { option ->
        FilterChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(label(option)) })
    }
}
```

### VALIDATION — `MAIN/domain/recipe/Validation.kt`
```kotlin
name.isBlank() -> validationFailure("Bitte einen Namen eingeben.")
```

### CLOCK — `ActivityEditViewModel.kt:60`
```kotlin
private val clock: Clock = Clock.system(BerlinZone),
```

### TEST_STRUCTURE — `TEST/ui/RecipeViewModelsTest.kt`
```kotlin
@Test
fun `REQ-MEAL-060 search filters loaded list without request`() {
    val viewModel = listViewModel()

    viewModel.onEvent(RecipeListEvent.QueryChanged("LAUCH"))

    assertEquals(listOf("r-1"), viewModel.state.value.visible.map { it.id })
    assertEquals(1, recipes.listCalls)
}
```

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `MAIN/domain/recipe/RecipeCategories.kt` | CREATE | Enums, Typ |
| `MAIN/domain/recipe/RecipeFilter.kt` | CREATE | Filter, Suche, Sortierung |
| `MAIN/domain/recipe/MainIngredientSuggestion.kt` | CREATE | Vorschlag |
| `MAIN/domain/recipe/Models.kt`, `UseCases.kt`, `Validation.kt`, `RecipeListCache.kt` | UPDATE | neue Felder, Cache |
| `MAIN/data/recipe/Mappers.kt` | UPDATE | Vertrag 0.17.0 |
| `MAIN/ui/recipe/CategoryChips.kt` | CREATE | Chips für Liste und Editor |
| `MAIN/ui/recipe/RecipeEditViewModel.kt`, `RecipeEditScreen.kt`, `RecipeScreen.kt`, `RecipeArgs.kt` | UPDATE | Editor, Ansicht, Argument |
| `MAIN/ui/recipes/RecipeListViewModel.kt`, `RecipeListScreen.kt` | UPDATE | Filter, Sortierung |
| `MAIN/ui/recipes/RecipeFilterBar.kt`, `LastPlannedText.kt` | CREATE | Chips-Zeilen, relative Zeitangabe |
| `MAIN/MealsNavigation.kt`, `RES` | UPDATE | Vorauswahl, Texte |
| `TEST/domain/recipe/RecipeFilterTest.kt`, `MainIngredientSuggestionTest.kt`, `TEST/ui/LastPlannedTextTest.kt` | CREATE | Tests |
| `TEST/domain/recipe/UseCasesTest.kt`, `ValidationTest.kt`, `TEST/data/RemoteRecipeRepositoryTest.kt`, `TEST/ui/RecipeViewModelsTest.kt`, `RecipeScreensTest.kt`, `TEST/fakes/RecipeFakes.kt` | UPDATE | Tests |
| `android/app/build.gradle.kts` | UPDATE | Version 0.18.0 (19) |
| `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, PRD, `android/README.md` | UPDATE | Doku, Abnahme-Checkliste |

## NOT Building
- „Rezepte zuordnen“ für bestehende Rezepte (12c)
- Ernährungsform (Phase 13)
- Merken der Filter über das Schließen der Liste hinaus
- Änderungen an `api/` oder `backend/`

---

## Step-by-Step Tasks

Reihenfolge je Task: Test schreiben (RED), umsetzen (GREEN).

### Task 1: Domänentypen und Mapping
- **IMPLEMENT** `RecipeCategories.kt`:
```kotlin
/** In der Reihenfolge des Essens (ADR-0026). */
enum class MealType(
    val label: String,
) {
    STARTER("Vorspeise"),
    MAIN("Hauptspeise"),
    DESSERT("Nachspeise"),
}

enum class MainIngredient(
    val label: String,
) {
    MEAT("Fleisch"),
    FISH("Fisch"),
    PASTA("Nudeln"),
    RICE("Reis"),
    POTATOES("Kartoffeln"),
    VEGETABLES("Gemüse"),
    LEGUMES("Hülsenfrüchte"),
    DOUGH("Teig/Brot"),
}

/** Feste Kategorien eines Rezepts; ohne Angabe gilt „Hauptspeise“ (REQ-MEAL-086). */
data class RecipeCategories(
    val mealTypes: Set<MealType> = setOf(MealType.MAIN),
    val mainIngredients: Set<MainIngredient> = emptySet(),
) {
    fun toggled(type: MealType) = copy(mealTypes = mealTypes.toggled(type))

    /** Eine dritte Hauptzutat wird ignoriert. */
    fun toggled(ingredient: MainIngredient): RecipeCategories {
        val changed = mainIngredients.toggled(ingredient)
        return if (changed.size > RecipeLimits.MAIN_INGREDIENTS_MAX) this else copy(mainIngredients = changed)
    }
}

internal fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value
```
  `RecipeLimits`: `const val MAIN_INGREDIENTS_MAX = 2`.
  `Models.kt`: `Recipe`, `RecipeDraft` und `RecipeInput` bekommen als letzte Eigenschaft
  `val categories: RecipeCategories = RecipeCategories(),`; `RecipeSummary` bekommt
  `val categories: RecipeCategories = RecipeCategories(),`, `val categorized: Boolean = true,`,
  `val ingredientNames: List<String> = emptyList(),`, `val lastPlannedOn: LocalDate? = null,`.
- **IMPLEMENT** `Mappers.kt`:
```kotlin
/** Fehlt das Feld (älterer Server), gilt „Hauptspeise“. */
private fun categoriesOf(
    mealTypes: List<ApiRecipeMealType>?,
    mainIngredients: List<ApiRecipeMainIngredient>?,
) = RecipeCategories(
    mealTypes = mealTypes?.map { MealType.valueOf(it.name) }?.toSet().orEmpty().ifEmpty { setOf(MealType.MAIN) },
    mainIngredients = mainIngredients?.map { MainIngredient.valueOf(it.name) }?.toSet().orEmpty(),
)
```
  `ApiRecipeSummary.toDomain()` übernimmt zusätzlich `categorized ?: true`, `ingredientNames.orEmpty()` und
  `parseDate(lastPlannedOn)` aus `MAIN/data/Parsing.kt:13`. Ist das Feld gesetzt, aber unlesbar (`parseDate` liefert `null`), ist die
  ganze Zeile `null` (Serverfehler statt Absturz, wie bei den Notizen).
  `RecipeDraft.toApi()` sendet **immer** beide Listen, in Enum-Reihenfolge sortiert.
- **GOTCHA**: Benannte Argumente verwenden, `Recipe(...)` in `Mappers.kt:34` ist positionsbasiert.
- **VALIDATE**: `RemoteRecipeRepositoryTest`: Felder lesen; fehlende Felder → Defaults; roher Body enthält `"mainIngredients":[]`.

### Task 2: Speichern und gemerkte Liste
- **IMPLEMENT** `Validation.kt`: `validateRecipe` hat schon 5 Parameter; die Prüfung der Mahlzeit als eigene Funktion:
```kotlin
internal fun validateCategories(categories: RecipeCategories): ApiResult.Failure? =
    if (categories.mealTypes.isEmpty()) validationFailure("Bitte mindestens eine Mahlzeit wählen.") else null
```
  `SaveRecipeUseCase` ruft sie nach `validateRecipe` auf, setzt `categories = input.categories` im Draft und aktualisiert den Cache:
```kotlin
cache.update { list -> list.upsert(saved.toSummary(list.firstOrNull { it.id == saved.id })) }
```
```kotlin
/** Den letzten Tag kennt nur die Liste; er bleibt aus dem gemerkten Eintrag [known] erhalten. */
private fun Recipe.toSummary(known: RecipeSummary?) =
    RecipeSummary(
        id = id,
        name = name,
        servings = servings,
        imageId = imageId,
        categories = categories,
        categorized = true,
        ingredientNames = ingredients.map { it.name },
        lastPlannedOn = known?.lastPlannedOn,
    )
```
- **GOTCHA**: `FakeRecipeRepository.toRecipe` muss `categories` übernehmen, sonst testet der Cache-Test ins Leere. Bestehende
  Erwartungen in `UseCasesTest.kt:208` und `:218` bekommen die Zutatennamen dazu.
- **VALIDATE**: `UseCasesTest` (recipe): `lastPlannedOn` überlebt das Speichern.

### Task 3: Filter, Suche, Sortierung
- **IMPLEMENT** `RecipeFilter.kt` (`filterRecipes` zieht aus `UseCases.kt` hierher):
```kotlin
enum class RecipeSort { NAME, LONGEST_AGO }

/** Leere Gruppe = keine Einschränkung; innerhalb einer Gruppe ODER, zwischen den Gruppen UND (REQ-MEAL-088). */
data class RecipeFilter(
    val mealTypes: Set<MealType> = emptySet(),
    val mainIngredients: Set<MainIngredient> = emptySet(),
) {
    val isActive: Boolean get() = mealTypes.isNotEmpty() || mainIngredients.isNotEmpty()

    fun matches(categories: RecipeCategories): Boolean =
        (mealTypes.isEmpty() || categories.mealTypes.any { it in mealTypes }) &&
            (mainIngredients.isEmpty() || categories.mainIngredients.any { it in mainIngredients })
}

/** Name oder Zutat enthält [query] ohne Groß-/Kleinschreibung, Namenstreffer zuerst (wie der Server, REQ-MEAL-091). */
fun filterRecipes(
    recipes: List<RecipeSummary>,
    query: String,
): List<RecipeSummary> {
    val needle = query.trim()
    if (needle.isEmpty()) return recipes
    val (byName, others) = recipes.partition { it.name.contains(needle, ignoreCase = true) }
    return byName + others.filter { recipe -> recipe.ingredientNames.any { it.contains(needle, ignoreCase = true) } }
}

fun visibleRecipes(
    recipes: List<RecipeSummary>,
    query: String,
    filter: RecipeFilter,
    sort: RecipeSort,
): List<RecipeSummary> {
    val found = filterRecipes(recipes, query).filter { filter.matches(it.categories) }
    return when (sort) {
        RecipeSort.NAME -> found
        // Noch nie gehabt zuerst, dann der älteste Tag; Gleichstand nach Name (REQ-MEAL-090).
        RecipeSort.LONGEST_AGO -> found.sortedWith(compareBy<RecipeSummary, LocalDate?>(nullsFirst()) { it.lastPlannedOn }.thenBy { it.name.lowercase() })
    }
}
```
- **GOTCHA**: Bei `NAME` nicht neu sortieren: Der Server ordnet schon, die Reihenfolge der gemerkten Liste bleibt (`RecipeListCache.upsert`).
- **VALIDATE**: `RecipeFilterTest`.

### Task 4: Vorschlag für die Hauptzutat
- **IMPLEMENT** `MainIngredientSuggestion.kt`, reine Funktion `suggestMainIngredients(names: List<String>): Set<MainIngredient>`:
  1. Name klein schreiben und an Nicht-Buchstaben (`[^a-zäöüß]+`) in Wörter teilen.
  2. Wörter weglassen, die auf eines dieser **Beiwörter** enden: `brühe`, `fond`, `essig`, `sauce`, `soße`, `stärke`, `gewürz`, `mehl`, `öl`,
     `paste`, `sprossen`, `pulver`, `mark`. Nur das Wort entfällt, nicht die ganze Zutat („Thunfisch in Öl“ bleibt Fisch).
  3. Enthält der Name „grüne bohnen“ → `VEGETABLES`.
  4. Sonst gilt die **erste** passende Gruppe dieser Tabelle. Ein Wort passt, wenn es mit einem Anfang beginnt oder auf ein Ende endet:

| Reihenfolge | Gruppe | Wortanfänge | Wortenden |
|---|---|---|---|
| 1 | LEGUMES | kichererbse, linse, kidney | bohne, bohnen, linsen |
| 2 | PASTA | nudel, spaghetti, penne, fusilli, tagliatelle, lasagne, makkaroni, farfalle, rigatoni, tortellini, ravioli, gnocchi, spätzle | nudeln, spaghetti, pasta |
| 3 | FISH | fisch, lachs, thunfisch, garnele, forelle, kabeljau, shrimp | fisch, fischfilet, lachs, lachsfilet, garnelen |
| 4 | MEAT | hack, fleisch, hähnchen, huhn, hühner, pute, rinder, schweine, schinken, speck, salami, würstchen, bacon, gulasch, chorizo | fleisch, hack, schinken, speck, wurst, würstchen, schnitzel |
| 5 | RICE | reis, risotto | reis |
| 6 | POTATOES | kartoffel, pommes, süßkartoffel | kartoffel, kartoffeln |
| 7 | DOUGH | pizzateig, blätterteig, hefeteig, wrap, tortilla, brot, brötchen, toast, baguette | teig, brot, brötchen, tortillas, wraps |
| 8 | VEGETABLES | gemüse, lauch, möhre, karotte, zucchini, brokkoli, blumenkohl, paprika, spinat, aubergine, kürbis, tomate, erbse, kohlrabi, champignon, fenchel, sellerie, gurke, mais | gemüse, tomaten, kohl |

  5. Treffer in Zutatenreihenfolge ohne Doppelte sammeln. Gibt es andere Gruppen als `VEGETABLES`, zählt Gemüse nicht mit
     (Zwiebel oder Lauch ist fast überall dabei). Höchstens zwei.
- **IMPLEMENT**: Gruppen als `private data class Rule(val ingredient: MainIngredient, val starts: List<String>, val ends: List<String>)`
  in einer Liste, nicht als `when`-Kette.
- **GOTCHA**: Kein einfaches `contains`: „Preiselbeeren“ enthält „reis“, „gehackte Tomaten“ enthält „hack“, „Knoblauch“ enthält „lauch“.
- **VALIDATE**: `MainIngredientSuggestionTest`: Vollkornspaghetti → Nudeln; Preiselbeeren, Knoblauch, Reisessig, Gemüsebrühe,
  Paprikapulver, Tomatenmark, Paniermehl → nichts; gehackte Tomaten → Gemüse; Reisnudeln → Nudeln; Thunfisch in Öl → Fisch;
  Bohnen in Tomatensauce → Hülsenfrüchte; grüne Bohnen → Gemüse; Weizentortillas → Teig/Brot;
  [Vollkornspaghetti, Salz, Lauch] → {Nudeln}; [Hähnchenbrust, Reis, Paprika] → {Fleisch, Reis}; [Lauch, Möhren] → {Gemüse}; [Apfel, Zucker] → {}.

### Task 5: Editor und Rezeptansicht
- **IMPLEMENT** `CategoryChips.kt`: `MealTypeChips(selected: Set<MealType>, onToggle: (MealType) -> Unit, enabled: Boolean = true)` und
  `MainIngredientChips(selected, onToggle, enabled, maxSelected: Int? = null)`, beide `FlowRow` mit `FilterChip` und `label`. Ist `maxSelected`
  erreicht, sind nicht gewählte Chips `enabled = false`.
- **IMPLEMENT** `RecipeEditUiState`: `val categories: RecipeCategories = RecipeCategories(),` und
```kotlin
/** Nur ein Hinweis; übernommen wird er erst auf Tippen (REQ-MEAL-087). */
val suggestion: Set<MainIngredient>
    get() =
        if (categories.mainIngredients.isNotEmpty()) {
            emptySet()
        } else {
            suggestMainIngredients(ingredientsFromText(ingredientsText).map { it.name })
        }
```
  `canSave` verlangt zusätzlich `categories.mealTypes.isNotEmpty()`. `withRecipe` übernimmt `recipe.categories`.
  Ereignisse als eigene Gruppe:
```kotlin
sealed interface RecipeCategoryEvent : RecipeEditEvent {
    data class MealTypeToggled(val type: MealType) : RecipeCategoryEvent

    data class MainIngredientToggled(val ingredient: MainIngredient) : RecipeCategoryEvent

    data object SuggestionAccepted : RecipeCategoryEvent
}
```
  `onEvent` bekommt **einen** Zweig `is RecipeCategoryEvent -> changeCategories(event)`.
  `save()` übergibt `categories = current.categories`.
  Oberfläche: Abschnitt nach dem Portionen-Stepper in `RecipeFields`; „Vorschlag: Nudeln“ mit `TextButton` „Übernehmen“ nur bei
  nicht leerem Vorschlag.
- **IMPLEMENT** `RecipeScreen.kt`, in `RecipeBody` unter dem Namen: Mahlzeiten und Hauptzutaten in Enum-Reihenfolge, getrennt durch „ · “.
- **GOTCHA**: `onEvent` liegt mit 12 Zweigen und einem `if` knapp unter der Detekt-Grenze (Komplexität 15). Das `if` beim Import in eine
  private Funktion `importFromLink()` ziehen.
- **GOTCHA**: `withImport` ändert `categories` **nicht**: Eine schon getroffene Wahl bleibt beim Import erhalten.
- **VALIDATE**: `RecipeViewModelsTest`, `RecipeScreensTest`.

### Task 6: Rezeptliste
- **IMPLEMENT** `RecipeListArgs`: `val mealType: MealType? = null` („Vorauswahl beim Planen, REQ-MEAL-089“).
  `RecipeListUiState`: `filter: RecipeFilter`, `sort: RecipeSort = NAME`, `showFilter: Boolean = false`, `today: LocalDate`
  (Default `LocalDate.now(BerlinZone)`), `visible get() = visibleRecipes(recipes, query, filter, sort)`.
  `RecipeListViewModel` bekommt `clock: Clock = Clock.system(BerlinZone)` als letzten Parameter; Startfilter
  `RecipeFilter(mealTypes = setOfNotNull(args.mealType))`; `load()` setzt `today` neu.
  Ereignisse: `MealTypeToggled`, `MainIngredientToggled`, `SortToggled`, `FilterToggled` (auf-/zuklappen), `ResetFilter`.
  `ResetFilter` leert nur `filter`, Suchtext und Sortierung bleiben.
- **IMPLEMENT** `RecipeFilterBar.kt`: erste Zeile `MealTypeChips`; zweite Zeile `FilterChip` „Filter“ bzw. „Filter (n)“ (n = gewählte
  Hauptzutaten) und `FilterChip` „Lange nicht gehabt“; darunter bei `showFilter` „Hauptzutat“ mit `MainIngredientChips` ohne Obergrenze.
  Einbau als `item` nach dem Suchfeld.
- **IMPLEMENT** `LastPlannedText.kt`:
```kotlin
/** Tage bis eine Woche, danach volle Wochen (REQ-MEAL-090). */
@Composable
internal fun lastPlannedText(
    lastPlannedOn: LocalDate?,
    today: LocalDate,
): String {
    val days = lastPlannedOn?.let { ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0) }
    return when {
        days == null -> stringResource(R.string.recipes_never_planned)
        days == 0 -> stringResource(R.string.recipes_planned_today)
        days == 1 -> stringResource(R.string.recipes_planned_yesterday)
        days < DAYS_PER_WEEK -> stringResource(R.string.recipes_planned_days, days)
        else -> (days / DAYS_PER_WEEK).let { pluralStringResource(R.plurals.recipes_planned_weeks, it, it) }
    }
}
```
  Texte: „noch nie gehabt“, „heute“, „zuletzt gestern“, „zuletzt vor %1$d Tagen“, „zuletzt vor %d Woche“ / „zuletzt vor %d Wochen“.
  Eigener `Text` unter den Portionen, damit vorhandene Tests auf „4 Portionen“ gültig bleiben.
- **IMPLEMENT** `EmptyHint`: Bei aktivem Filter „Kein Rezept passt zu deiner Auswahl.“ mit `TextButton` „Filter zurücksetzen“; sonst wie bisher.
- **IMPLEMENT** `MealsNavigation.kt`:
```kotlin
data class RecipeListRoute(
    val pick: Boolean = false,
    /** [MealType]-Name als Vorauswahl (REQ-MEAL-089). */
    val mealType: String? = null,
)
```
  `onPickRecipe`: `RecipeListRoute(pick = true, mealType = mealTypeFor(course).name)` mit
```kotlin
private fun mealTypeFor(course: CourseType?): MealType =
    when (course) {
        null -> MealType.MAIN
        CourseType.STARTER -> MealType.STARTER
        CourseType.DESSERT -> MealType.DESSERT
    }
```
  In `recipeGraph`: `RecipeListArgs(pick, MealType.entries.firstOrNull { it.name == route.mealType })`.
- **GOTCHA**: Der Aufruf `navigate(RecipeListRoute())` von der Startseite bleibt ohne Vorauswahl.
- **GOTCHA**: `Refresh` beim Zurückkehren (`LifecycleResumeEffect`) darf Filter und Sortierung nicht zurücksetzen.
- **VALIDATE**: `RecipeViewModelsTest`, `RecipeScreensTest`, `LastPlannedTextTest`.

### Task 7: Version und Dokumentation
- `android/app/build.gradle.kts`: `versionCode = 19`, `versionName = "0.18.0"` (vorher den aktuellen Stand prüfen).
- `docs/03-design/meals.md`: „App-Seite (Phase 12b)“ mit Vorschlagsregeln, Filterlogik, Sortierung, Cache-Regel und Testklassen.
- `docs/04-verification/traceability.md`: App-Tests bei REQ-MEAL-086 bis -091 ergänzen.
- `android/README.md`: „Abnahme-Checkliste Phase 12b“ aus der manuellen Liste unten. PRD Phase 12: 12b vermerken.

---

## Testing Strategy

| Test | Input | Expected | Edge? |
|---|---|---|---|
| `REQ-MEAL-088 meal type and main ingredient are combined` | MAIN + PASTA | nur beides | |
| `REQ-MEAL-088 two main ingredients match either` | PASTA, RICE | beide Arten | |
| `REQ-MEAL-088 filter and query apply together` | Nachspeise + „apfel“ | Schnittmenge | |
| `REQ-MEAL-088 recipe without main ingredient is hidden by that filter` | – | nicht sichtbar | ✓ |
| `REQ-MEAL-088 reset clears filters but keeps the query` | `ResetFilter` | Suchtext bleibt | ✓ |
| `REQ-MEAL-088 refresh keeps filter and sort` | `Refresh` | unverändert | ✓ |
| `REQ-MEAL-089 picking for the dessert preselects Nachspeise` | `mealType = DESSERT` | nur Nachspeisen; abwählen zeigt alle | |
| `REQ-MEAL-090 never planned first, then oldest, ties by name` | gemischt | Reihenfolge | ✓ |
| `REQ-MEAL-090 wording for today, yesterday, days and weeks` | 0, 1, 6, 7, 13, 35 Tage | heute, gestern, 6 Tage, 1 Woche, 1 Woche, 5 Wochen | ✓ |
| `REQ-MEAL-091 ingredient hit is found after name hits` | „lauch“ | Reihenfolge | |
| `REQ-MEAL-086 without a meal type saving is disabled` | alle abgewählt | `canSave = false` | ✓ |
| `REQ-MEAL-086 third main ingredient is ignored` | 3× Tippen | bleibt bei zwei | ✓ |
| `REQ-MEAL-086 import keeps chosen categories` | wählen, dann Import | unverändert | ✓ |
| `REQ-MEAL-087 suggestion is only saved after accepting` | speichern ohne „Übernehmen“ | leer | ✓ |
| `REQ-MEAL-087 accepted suggestion is saved` | „Übernehmen“ | Nudeln | |
| `REQ-MEAL-090 saving a recipe keeps its last day in the cached list` | Cache gefüllt | Tag bleibt | ✓ |
| `REQ-MEAL-086 child sees categories in the recipe view` | Kind | Zeile sichtbar, kein „Bearbeiten“ | |

### Edge Cases Checklist
- [ ] Älterer Server ohne die neuen Felder
- [ ] Leere Liste, Filter ohne Treffer
- [ ] Handy-Datum hinter dem Server (negative Tage → „heute“)
- [ ] Große Schrift: Chips brechen um

---

## Validation Commands

Ohne `sdk.dir` in `local.properties` jeweils `ANDROID_HOME=$HOME/Library/Android/sdk` voranstellen.

```bash
cd android && ./gradlew :feature:meals:testDebugUnitTest
```
EXPECT: alle grün

```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: wie CI, Coverage ≥ 80 %. Läuft länger als 2 Minuten → im Hintergrund starten.

### Manual Validation (Eltern- und Kind-Testhandy gegen die Testinstanz, ADR-0015; Backend 12a deployt)
- [ ] Rezept bearbeiten: Mahlzeit und Hauptzutat setzen, speichern → Kind sieht sie in der Rezeptansicht
- [ ] Vorschlag erscheint bei „Spaghetti“, wird erst nach „Übernehmen“ gespeichert
- [ ] „Hauptspeise“ + „Nudeln“ zeigt nur passende Rezepte; ohne Treffer hilft „Filter zurücksetzen“
- [ ] Im Gericht „+ Nachspeise“ → „Aus Rezept wählen“ zeigt nur Nachspeisen, nach Abwählen alle
- [ ] „Lange nicht gehabt“: Reihenfolge und Zeitangaben stimmen
- [ ] Suche nach einer Zutat findet das Rezept
- [ ] REWE-Import funktioniert weiter, „Hauptspeise“ ist vorausgewählt

---

## Acceptance Criteria
- [ ] Alle Tasks und Validierungen erledigt
- [ ] Filtern, Suchen und Sortieren lösen keinen Request aus
- [ ] Nicht bestätigte Vorschläge werden nie gespeichert

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Speichern löscht `lastPlannedOn` in der gemerkten Liste | High ohne Vorsorge | falsche Sortierung bis zum Neuladen | Task 2 mit Test |
| Vorschlag liegt daneben | Medium | falsche Zuordnung | nur Hinweis, Bestätigung nötig, Testliste in Task 4 |
| Viele nicht zugeordnete Rezepte verschwinden bei Hauptzutat-Filter | High bis 12c | Verwirrung | 12c zeitnah danach ausliefern |

## Notes
- Umsetzung in einer neuen Session: `/ecc:prp-implement .claude/PRPs/plans/rezept-filter-app.plan.md`
- 12c baut auf `CategoryChips.kt` und dem Vorschlag auf und beginnt erst nach dem Merge.
