# Implementation Report: Aufgaben-Notiz – App (TASK Phase 7)

## Summary
Die Android-App nutzt die Notiz-API aus Phase 6 (REQ-TASK-029, REQ-TASK-032): Notizfeld je Aufgabe beim Zuweisen, „Notiz ändern“ an der
Karte, Anzeige auf Board, Verlauf und „Heute“, Notiz in Hinweisen und Fristerinnerung. App-Version 0.16.0 (17). Keine Änderung unter
`backend/` oder `api/`.

## Assessment vs Reality
| Metric | Predicted | Actual |
|---|---|---|
| Complexity | Medium–Large | Medium–Large |
| Files Changed | ~42 | 45 geändert, 5 neu (Code, Tests, Doku), dazu Bericht und verschobener Plan |

## Tasks Completed
Alle Tasks 0–13 erledigt; TDD mit den im Plan genannten Gruppen (3–5, 6–7).

## Validation Results
| Level | Status |
|---|---|
| ktlintCheck, detekt, lintDebug | Pass |
| Unit-Tests (`testDebugUnitTest`, alle Module) | Pass (feature:tasks 231 Tests, app 32) |
| Kover (`koverVerifyDebug`) | Pass |
| Build (`assembleDebug`) | Pass |
| Manuelle Geräte-Abnahme | Pass, 2026-12-22 durch den Anwender (Checkliste „TASK Phase 7“ in `android/README.md`) |

## Code-Review (`ecc:kotlin-reviewer`)
Keine CRITICAL/HIGH.

- **MEDIUM, behoben:** Der gespeicherte Dialog-Entwurf war nicht an die Karte gebunden (`key(card.id)` in `BoardScreen`). Kein eigener Test
  für die Wiederherstellung nach Prozessende.
- Testlücken geschlossen: zweite Zuweisung ohne Notiz, Notiz an erledigter Karte auf dem Board.

Offen gelassene LOW-Befunde:

- Hinweise einer Karte teilen sich eine Benachrichtigungs-ID: Ein späteres „Neue Notiz“ ersetzt eine ungelesene Zurückweisung (Grund steht
  weiter auf der Karte).
- Öffnet das Kind „Heute“ oder das Board vor dem Abgleich, kommt kein Hinweis zur Notiz (bestehende Regel). Eine Notiz an der vierten
  offenen Karte sieht es dann erst auf dem Board; Einschränkung zu REQ-TASK-032, Kriterium 2.
- Netzfehler beim Speichern: Der Dialog ist schon zu, der Text weg (wie beim Zurückweisen).
- Einfügen in eine volle Notiz schneidet hinten ab.
- Die Kürzung auf 2 Zeilen auf „Heute“ ist nicht getestet.

## Deviations from Plan
- `MoveCardUseCase`: Die Zweige, die nicht über diesen Use Case laufen, sind zu einem `throw` zusammengefasst (detekt `ThrowsCount`).
- `BoardViewModel`: Dialogzustand wird über `withoutDialogs()` geleert; `AssignScreen` und `TodayTasksCard` haben je eine private
  Funktion für den Listeneintrag (`CatalogEntry`, `TitleEntry`).
- `TaskScreensTest`: Zwei bestehende Tests scrollen jetzt zu Knopf bzw. Warnung, weil die Notizfelder sie aus dem Bild schieben.

## Next Steps
- [x] Commit, Push, PR (PR 87, gemergt)
- [x] Geräte-Abnahme TASK Phase 7 (2026-12-22)
