# Implementation Report: Aufgaben-Notiz – Backend/API (TASK Phase 6, REQ-TASK-029)

## Summary
Zugewiesene Karten können eine Notiz (max. 200 Zeichen) tragen. Eltern geben sie beim Zuweisen je Aufgabe mit (`notes`)
und ändern oder entfernen sie bis zur Abnahme über `PUT /api/v1/tasks/cards/{cardId}/note`. Board und Verlauf liefern sie
an alle. Der Vertrag wurde nur additiv erweitert; unter `android/` wurde nichts geändert.

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Medium | Medium |
| Files Changed | ~22 | 25 (Vertrag, Migration, Produktion, Tests, 3 Dokumente, Plan verschoben, Bericht) |

## Tasks Completed
Alle 9 Tasks aus dem Plan.

## Validation Results

| Prüfung | Status | Notes |
|---|---|---|
| `cd backend && ./gradlew check koverVerify` | Pass | ktlint, detekt, Tests, Abdeckung; `tasks` 102 Tests, `app` 227 Tests, 0 Fehler |
| `cd android && ./gradlew :feature:tasks:testDebugUnitTest compileDebugUnitTestKotlin` | Pass | ohne Änderungen in `android/` (`ANDROID_HOME` nur für den Aufruf gesetzt) |
| Migration `V21` | frei | vor dem Anlegen über alle lokalen und Remote-Branches geprüft |
| Alte App liest neues Feld | ok | `ignoreUnknownKeys = true` in `NetworkModule.kt` (Code gelesen, nicht auf dem Gerät getestet) |
| Manuelle Abnahme Testinstanz (Port 8097) | offen | erst nach Deploy möglich |

## Deviations from Plan
- `board/Notes.kt` heißt `board/CardNote.kt`: detekt `MatchingDeclarationName` verlangt den Namen des einzigen Typs.
- Zusätzlicher Test: Zeilenumbrüche in der Notiz bleiben erhalten.
- Der geplante Testfall „assigning without notes leaves them empty“ ist kein eigener Test, sondern die erste Prüfung in
  „parent adds, changes and clears the note“.

## Issues Encountered
- detekt-Befund zum Dateinamen (siehe oben) und eine Typinferenz im API-Test; beide behoben.

## Tests Written

| Test File | Tests |
|---|---|
| `backend/tasks/src/test/.../board/NotesTest.kt` | 15 |
| `backend/tasks/src/test/.../persistence/ExposedTaskCardRepositoryTest.kt` | +3 |
| `backend/app/src/test/.../TasksNoteApiTest.kt` | 8 |

Im Modul `tasks` wurden die Tests vor der Implementierung ausgeführt und schlugen fehl (fehlende Symbole). Die API-Tests
(`TasksNoteApiTest`) liefen erstmals gegen den fertigen Code.

## Code Review
Agent `ecc:code-reviewer` über den uncommitteten Stand: **APPROVE**, 0 CRITICAL, 0 HIGH, 0 MEDIUM, 1 LOW.

- LOW (nicht geändert): `validatedName` zählt UTF-16-Einheiten, `maxLength` im Vertrag zählt Codepoints. 101 Emoji
  erfüllen den Vertrag, werden aber mit 400 abgelehnt. Das gemeinsame Verhalten gilt auch für die Zurückweisungs-Begründung.
  Für Phase 7: Der Zeichenzähler der App muss wie der Server zählen.

## Next Steps
- [ ] Commit, Push, Pull Request (nach Freigabe)
- [ ] Manuelle Abnahme auf der Testinstanz nach dem Deploy
- [ ] Phase 7 (App): Notizfeld, Anzeige, Hinweise und Erinnerung (REQ-TASK-029/032)
