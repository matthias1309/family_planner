# Implementation Report: Rezeptbilder — Nachholen (Phase 10c)

## Summary
Eltern starten in der Rezeptliste „Bilder nachholen“. `BackfillRecipeImagesUseCase` geht alle Rezepte ohne Bild nacheinander
durch (Seite lesen, Seitenbild laden/verkleinern, hochladen). Der Screen zeigt Fortschritt, Abbrechen und am Ende „X Bilder
ergänzt, Y ohne Bild“ mit Grund; Tippen öffnet den Rezept-Editor (REQ-MEAL-078/079, ADR-0020).

## Tasks Completed
| # | Task | Status | Notes |
|---|---|---|---|
| 1 | Use-Case | done | `Failed(error, added)` als dritter Fall, wie im Plan vorgesehen |
| 2 | ViewModel | done | |
| 3 | Screen und Einstieg | done | Knopf `canBackfill`, Route `RecipeImageBackfillRoute`, `keepScreenOn` |
| 4 | Koin, Texte, Doku | done | |

## Validation Results
| Level | Status | Notes |
|---|---|---|
| Static Analysis | Pass | `ktlintCheck`, `detekt`, `lintDebug` |
| Unit Tests | Pass | `testDebugUnitTest` alle Module |
| Coverage | Pass | `koverVerifyDebug` |
| Build | Pass | `assembleDebug` |
| Manuell auf Geräten | Offen | Checkliste „Phase 10c“ in `android/README.md` |

## Deviations from Plan
- `BackfillProgress.Running` trägt zusätzlich `added`, damit „Abbrechen“ die bisherige Zahl zeigen kann.
- Der Use-Case nutzt `PrepareRecipeImageUseCase.fromUrl` (Download + Verkleinern) statt `ImageDownloader` direkt.
- Fehler beim Laden eines einzelnen Rezepts zählt als `UNREACHABLE`-Miss (Netzfehler brechen den Lauf ab).
- Nicht gemacht: eigener Code-Review-Lauf (Agenten) — steht noch aus.

## Files Changed
Neu: `BackfillRecipeImages.kt`, `RecipeImageBackfillViewModel.kt`, `RecipeImageBackfillScreen.kt`, 3 Testdateien.
Geändert: `RecipeListViewModel/Screen`, `MealsNavigation`, `MealsModule`, `strings.xml`, 2 Testdateien, README, Design-Doku,
Traceability, PRD.

## Next Steps
- [ ] `/ecc:code-review`, dann PR
- [ ] Geräte-Abnahme 10c
