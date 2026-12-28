# Implementation Report: Vor- und Nachspeise – Backend/API (MEAL Phase 11a)

## Summary
Ein Gericht trägt optional eine Vorspeise und eine Nachspeise (`courses`) mit Name, Zutaten und Rezeptbezug. Der Vertrag
(0.16.0) wurde nur additiv erweitert, neue Tabellen mit Migration V22, die Einkaufsliste rechnet die Zutaten der Gänge mit.
Unter `android/` wurde nichts geändert.

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Medium | Medium |
| Files Changed | ~20 | 29 (Vertrag, Migration, Produktion, Tests, 3 Dokumente, Plan verschoben, Bericht) |

## Tasks Completed
Alle 8 Tasks aus dem Plan.

## Validation Results

| Prüfung | Status | Notes |
|---|---|---|
| `cd backend && ./gradlew check koverVerify` | Pass | ktlint, detekt, Tests, Abdeckung |
| `cd android && ./gradlew :feature:meals:testDebugUnitTest` | Pass | ohne Änderungen in `android/` (`ANDROID_HOME` nur für den Aufruf gesetzt) |
| Migration `V22` | frei | `git log --all` findet auf keinem Branch eine andere V22 |
| Generierter Request-Typ | ok | `courses: List<SaveDishCourse>? = null`, kein Default `emptyList()` |
| Alte App löscht keine Gänge | Pass | API-Test: PUT ohne Feld und mit `null` |
| Manuelle Abnahme mit heutiger App auf Testinstanz (ADR-0015) | offen | erst nach Deploy möglich |

## Code-Review (`/ecc:code-review`, lokal)
Keine Befunde der Stufen CRITICAL oder HIGH. LOW: Wird ein Rezept genau zwischen Prüfung und Speichern gelöscht, schlägt der
Fremdschlüssel fehl (wie schon beim Rezeptbezug des Gerichts selbst). Das Review fand in derselben Session statt, die den
Code geschrieben hat.

## Deviations from Plan
- Die Portionen der Gänge werden schon in `validatedCourses` geprüft. Mit dem Ablauf aus dem Plan hätte ein unbekanntes
  Rezept des Hauptgerichts bei Portionen 99 im Gang 404 statt 400 ergeben. Ein eigener Test deckt das ab.
- Zusätzliche Tests über die Liste im Plan hinaus (Grenzwerte 60/61 und 30/31, Rezeptbild am Gang, explizites `null` im PUT, Gang aus Rezept über HTTP).

## Hinweise für 11b
- Ein Einkaufslisten-Eintrag kann jetzt zwei oder drei Quellen mit derselben `dishId` haben. Die heutige App fügt die
  Quellen nur zu einem Text zusammen (`formatSources`), das bleibt korrekt.
- Die heutige App zeigt Vor- und Nachspeise nicht an; Eltern können sie dort ungesehen freigeben (ADR-0025).
