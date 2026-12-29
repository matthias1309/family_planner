# Implementation Report: Vor- und Nachspeise – App (MEAL Phase 11b)

## Summary
Der Gericht-Editor hat „+ Vorspeise“ und „+ Nachspeise“ mit Name, Zutaten und Rezeptauswahl. Wochenplan und „Heute“
zeigen beide, auch offline. „Rezept ›“ eines Gangs öffnet die Kochansicht mit dessen Mengen. Backend und API unverändert.
Version 0.17.0 (18).

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Medium–Large | Medium–Large |
| Files Changed | ~30 | 30 unter `android/`, dazu Doku, Plan (verschoben), Bericht |

## Tasks Completed
Alle 7 Tasks aus dem Plan.

## Validation Results

| Prüfung | Status | Notes |
|---|---|---|
| `./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug` | Pass | mit `ANDROID_HOME` für den Aufruf |
| Neue Tests | Pass | 35 |
| `"courses":[]` im rohen Request-Body | Pass | `RemoteMealPlanRepositoryTest` |
| Manuelle Abnahme auf Testhandys (ADR-0015) | Pass | 2026-12-29 durch den Anwender; Checkliste in `android/README.md`, „Phase 11b“ |

## Code-Review
`/ecc:code-review` (lokal) über den ganzen Produktions-Diff unter `android/`, in derselben Session, die den Code
geschrieben hat; kein unabhängiges Review. Keine Befunde der Stufen CRITICAL, HIGH oder MEDIUM.

LOW, nicht geändert:
- Die Portionen-Stepper von Hauptgericht und Gängen haben für Screenreader dieselben Beschriftungen; die Zuordnung
  ergibt sich nur aus der Abschnittsüberschrift.
- Der Weg der Rezeptauswahl über den `SavedStateHandle` in `MealsNavigation.kt` hat keinen automatischen Test (die
  ViewModel-Tests senden `RecipePicked(id, DESSERT)` direkt). Abgedeckt durch den Checklistenpunkt „Nachspeise aus
  Rezept wählen“.

## Deviations from Plan
- `RecipeLink` hat zusätzlich `pickDescription` und `clearDescription`, damit die Knöpfe eines Gangs für Screenreader und
  Tests vom Hauptgericht unterscheidbar sind (neuer Text `dish_course_clear`).
- „Rezept wird geladen …“ steht nur einmal beim Hauptgericht, nicht je Gang.
- `RecipeScreensTest` musste angepasst werden: Die dort typisierte Variable `() -> Unit` passt nicht auf
  `(CourseType?) -> Unit` (im Plan als unproblematisch beschrieben).
- Gänge werden beim Lesen aus API und Cache nach Essensreihenfolge sortiert.
- `FakeRecipeRepository` hat ein `recipeGate` bekommen (Tippen während des Ladens).

## Hinweise
- Nach dem Rollout alle Familienhandys aktualisieren: Ältere Versionen zeigen Vor- und Nachspeise nicht an (ADR-0025).
