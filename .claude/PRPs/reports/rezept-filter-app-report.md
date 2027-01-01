# Implementation Report: Rezepte ordnen & filtern – App (MEAL Phase 12b)

## Summary
Der Rezept-Editor hat Mahlzeit und Hauptzutat mit Vorschlag, die Rezeptansicht zeigt beides. Die Rezeptliste hat
Filter-Chips, „Lange nicht gehabt“, die Zeitangabe je Rezept und die Suche in Zutaten; beim Planen ist die Mahlzeit
vorausgewählt. Keine zusätzlichen Requests, keine Änderung an `api/` oder `backend/`. App-Version 0.18.0 (19).

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Medium–Large | Medium |
| Files Changed | ~28 | 40 (Produktion, Tests, 4 Dokumente, beide Berichte, Plan verschoben) |

## Tasks Completed
Alle 7 Tasks aus dem Plan.

## Validation Results

| Prüfung | Status | Notes |
|---|---|---|
| `ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug` | bestanden | Lint meldet `PluralsCandidate` als Warnung (siehe unten) |
| `:feature:meals:testDebugUnitTest` | bestanden | dreimal hintereinander nach der Korrektur an `MealsModuleTest`, danach im CI-Lauf |
| Manuelle Abnahme auf den Testhandys | Pass | 2027-01-01 durch den Anwender; Checkliste in `android/README.md`, „Phase 12b“ |

## Deviations from Plan
- Zusätzliche Datei `ui/recipe/RecipeCategorySection.kt` (Editor-Abschnitt), damit `RecipeEditScreen` nicht wächst.
- Vorschlag: „Fleischtomaten“ zählen als Gemüse (die Regeltabelle hätte „Fleisch“ vorgeschlagen).
- Neue ViewModel-Tests in `RecipeCategoryViewModelsTest`, weil `RecipeViewModelsTest` sonst über der Detekt-Grenze liegt.
- `mealTypeFor` ist `internal`, damit die Vorauswahl testbar ist.
- Branch `feat/rezept-filter-app` im Worktree angelegt.

## Issues Encountered
- `MealsModuleTest` startete für `importText` einen echten Import mit Netzzugriff. Der lief nach Testende weiter und ließ
  einen späteren `runTest` mit `UncaughtExceptionsBeforeTest` scheitern. Der Test nutzt jetzt Fakes für Seite, Bild und
  Verkleinern.
- Die Chip-Zeilen schieben die Knöpfe am Listenende aus dem Testfenster; die Listen-Tests scrollen jetzt dorthin.
- RED wurde für die neuen Tests nicht einzeln ausgeführt: Sie wurden vor der Umsetzung geschrieben, hätten ohne die neuen
  Typen aber nicht kompiliert.

## Code Review (`/ecc:code-review`, lokal)
Diff und neue Dateien gelesen. Keine CRITICAL-Befunde. Behoben:
- HIGH: Ein zweites Tippen auf „Übernehmen“ vor dem Neuzeichnen leerte die gewählte Hauptzutat (Test
  `REQ-MEAL-087 accepting twice keeps the suggestion`).
- MEDIUM: Im Editor fehlte der Hinweis „höchstens zwei“; „Fleischtomaten“ schlugen „Fleisch“ vor.

LOW, nicht geändert:
- Die Wortliste schlägt vereinzelt Falsches vor („Hühnerei“ → Fleisch, „Lachsschinken“ → Fisch). Der Vorschlag muss
  bestätigt werden; 12c nutzt dieselbe Funktion.
- `PluralsCandidate` für „zuletzt vor %1$d Tagen“: Der Text erscheint nur für 2–6 Tage.
- Bis 12c verschwinden nicht zugeordnete Rezepte bei einem Hauptzutat-Filter (Risiko aus dem Plan).

## Next Steps
- [x] Commit, Push, Pull Request
- [x] Manuelle Abnahme auf den Testhandys
- [ ] Phase 12c nach dem Merge: `.claude/PRPs/plans/rezept-zuordnen-app.plan.md`
