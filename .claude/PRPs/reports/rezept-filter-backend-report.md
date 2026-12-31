# Implementation Report: Rezepte ordnen & filtern – Backend/API (MEAL Phase 12a)

## Summary
Rezepte haben Mahlzeit (mindestens eine) und Hauptzutat (höchstens zwei). Die Rezeptliste liefert zusätzlich `categorized`,
Zutatennamen und `lastPlannedOn`, die Suche findet auch Zutaten, und Eltern ordnen über
`PUT /api/v1/meals/recipes/{recipeId}/categories` zu. Der Vertrag (0.17.0) wurde nur additiv erweitert, neue Tabellen mit
Migration V23. Unter `android/` wurde nichts geändert.

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Medium | Medium |
| Files Changed | ~22 | 25 (Vertrag, Migration, Produktion, Tests, 3 Dokumente, Plan verschoben, Bericht) |

## Tasks Completed
Alle 7 Tasks aus dem Plan.

## Validation Results

| Prüfung | Status | Notes |
|---|---|---|
| `./gradlew check koverVerify` (Backend) | bestanden | inkl. ktlint, detekt, Coverage-Schwelle |
| `./gradlew :feature:meals:testDebugUnitTest` (Android) | bestanden | unveränderte App gegen Vertrag 0.17.0 |
| Manueller Test auf der Testinstanz (ADR-0015) | **nicht durchgeführt** | heutige App ändert ein per API zugeordnetes Rezept |

## Deviations from Plan
- `recipeCategoriesOf` in `RecipeCategoryRows.kt` baut die Kategorien für Liste und Einzelrezept an einer Stelle; die
  beiden Ladefunktionen sind dadurch `private`.
- Branch `feat/rezept-filter-backend` im Worktree angelegt.

## Code Review (`/ecc:code-review`, lokal)
Keine CRITICAL-, HIGH- oder MEDIUM-Befunde. Die installierte App liest die neuen Felder nicht mit (`ignoreUnknownKeys`).

LOW, nicht geändert:
- `RecipeService.update` liest die gespeicherten Kategorien vor der Schreibtransaktion (so im Plan vorgesehen). Speichert
  ein Elternteil genau dazwischen eine Zuordnung, schreibt eine gleichzeitige Änderung ohne diese Felder die alten Listen
  zurück. Das Rezept gilt danach als zugeordnet (`categorized: true`), hat aber die alten Werte, fällt also beim Zuordnen
  nicht mehr auf. Das widerspricht in diesem engen Zeitfenster der Regel „ältere Apps löschen keine Zuordnung“.
- `lastPlannedOn` liest bei jedem Listenaufruf alle freigegebenen Gerichte mit Rezept. Bei wenigen Hundert im Jahr
  unkritisch.

## Tests Written

| Test File | Neue Tests |
|---|---|
| `MealsMigrationV23Test` | 1 |
| `RecipeCategoriesTest` | 3 |
| `RecipeRulesTest` | 1 |
| `RecipeServiceTest` | 9 |
| `ExposedRecipeRepositoryTest` | 7 |
| `MealsRecipeCategoriesApiTest` | 8 |

## Next Steps
- [ ] Commit, Push, Pull Request (nach Freigabe)
- [ ] Manueller Test auf der Testinstanz
- [ ] Phase 12b nach dem Merge: `.claude/PRPs/plans/completed/rezept-filter-app.plan.md`
