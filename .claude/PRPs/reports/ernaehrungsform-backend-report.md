# Implementation Report: Ernährungsform am Rezept – Backend/API (MEAL Phase 13a)

## Summary
Rezepte haben eine freiwillige Ernährungsform (`diets`: vegetarisch, vegan, laktosefrei, glutenfrei) mit eigener
Bestätigung (`diets_confirmed_at`, in der Liste `dietsConfirmed`). API 0.18.0, Migration V24, Regeln nach ADR-0027.
Alles ist additiv, unter `android/` wurde nichts geändert.

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Medium | Medium |
| Files Changed | ~20 | 21 (inkl. Plan-Verschiebung und diesem Bericht) |

## Tasks Completed

| # | Task | Status | Notes |
|---|---|---|---|
| 1 | API-Vertrag 0.18.0 | erledigt | generierte Request-Felder sind `List<RecipeDiet>? = null` |
| 2 | Migration V24 | erledigt | V24 war frei |
| 3 | Domäne | erledigt | |
| 4 | Service, Repository-Schnittstelle | erledigt | |
| 5 | Persistenz | erledigt | |
| 6 | Web | erledigt | |
| 7 | Dokumentation | erledigt | Design, Traceability, PRD |

## Validation Results

| Prüfung | Ergebnis |
|---|---|
| `./gradlew ktlintCheck detekt` (backend) | grün |
| `./gradlew check koverVerify` (backend) | grün, 965 Tests, 0 Fehler |
| `:feature:meals:testDebugUnitTest` (android, App unverändert) | grün, 922 Tests, 0 Fehler, Modelle aus dem neuen Vertrag erzeugt |
| Manueller Test auf der Testinstanz (ADR-0015) | **nicht ausgeführt** |

Dass die installierte App 0.19.0 die neuen Antwortfelder verträgt, ist nur am Code geprüft (`ignoreUnknownKeys = true` in
`NetworkModule`), nicht am Gerät.

TDD: Die Domänen-, Service- und Repository-Tests schlugen vor der Umsetzung beim Übersetzen fehl, die ersten sechs
API-Tests zu fünf Sechsteln zur Laufzeit. Der Migrationstest wurde zusammen mit V24 angelegt und lief nie rot.

## Code-Review (`/ecc:code-review`, lokal)

Selbstreview in derselben Session, ohne unabhängigen Reviewer-Agenten. CRITICAL: keine. HIGH: keine.

| Schwere | Befund | Umgang |
|---|---|---|
| MEDIUM | Kein API-Test für „ältere App setzt Fleisch“ über `PUT` auf das Rezept | Test ergänzt |
| MEDIUM | Der API-Test „ältere App behält die Ernährungsform“ verglich nur vorher und nachher und lief deshalb schon ohne Umsetzung grün | Ausgangswerte werden jetzt geprüft |
| MEDIUM | Kein API-Test für erfolgreiches Speichern und Leeren (`[]`) über `PUT …/categories` | Test ergänzt |
| LOW | `PUT …/recipes/{id}` liest die Kategorien vor der Schreibtransaktion. Speichert gleichzeitig jemand die Ernährungsform, kann der ältere Stand zurückkehren (auch ein gerade entferntes „glutenfrei“) | unverändert, laut Plan. Bekannter Befund aus 12a, betrifft jetzt auch `diets`; Zeitfenster sehr klein. Behebung wäre dasselbe Zusammenführen in `updateIfNameFree` |
| LOW | Ein Ändern ohne `diets` schreibt `diets_confirmed_at` neu, obwohl der SQL-Kommentar „last saved the diets“ sagt | unverändert; nach außen zählt nur gesetzt oder `NULL` |

## Deviations from Plan
- Zusätzliche Tests über den Plan hinaus: Service-Tests für `diets`, ein Repository-Test, dass die Änderungsfunktion den
  gespeicherten Stand bekommt, und die zwei API-Tests aus dem Review.
- Sonst keine.

## Next Steps
- [x] Commit, Push, Pull Request (freigegeben)
- [ ] Manueller Test auf der Testinstanz
- [ ] Phase 13b (App) erst nach dem Merge von 13a
