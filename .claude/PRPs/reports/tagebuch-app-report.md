# Implementation Report: Tagebuch in der App (LEIS Phase 3b, ohne Fotos)

## Summary
Dritter Reiter *Tagebuch* in „Freizeit“ (ADR-0024): offene Termine abhaken (Eltern), Einträge ansehen, bewerten,
„Nochmal machen“, löschen (Eltern). Erledigte Termine ohne Verschieben/Absagen und keine falsche „abgesagt“-Meldung mehr.
Branch `feat/tagebuch-app`, noch nicht committet.

## Tasks
Alle 16 Aufgaben des Plans umgesetzt (Domäne/Daten/UI testgetrieben).

## Validation Results

| Level | Status | Notes |
|---|---|---|
| ktlint, detekt, lintDebug | Pass | |
| Unit-/Compose-Tests (alle Module) | Pass | 50 Tests in den fünf neuen `Diary*`-Klassen, dazu Regressionen in bestehenden |
| koverVerifyDebug (≥ 80 %) | Pass | |
| assembleDebug | Pass | |
| Manuelle Abnahme (Geräte/Testinstanz) | **offen** | Checkliste im Plan, „Manual Validation“ |

## Deviations from Plan
- `domain/diary/Ports.kt` heißt `DiaryRepository.kt` (detekt `MatchingDeclarationName`).
- `app/src/test/.../LeisureFakes.kt` um `due()` ergänzt (Interface-Änderung).
- `vanishedActivities` ohne `memberId` (im Plan als optional vermerkt).

## Code-Review (ecc:kotlin-reviewer): 0 CRITICAL, 0 HIGH, 1 MEDIUM, 4 LOW
Behoben:
- MEDIUM: Ein vor dem Speichern gestartetes Neuladen überschrieb die neue Bewertung (Regressionstest).
- LOW: Satzfeld während des Speicherns gesperrt; Erledigt-Dialog währenddessen nicht schließbar (Test);
  „Alle“ ohne Mitgliederliste gesperrt.

Bewusst offen:
- LOW: Scheitert `GET /diary` dauerhaft, während ein Termin fehlt, ruhen auch die übrigen Termin-Hinweise, bis der
  Termin vorbei ist (folgt Plan-Entscheidung 4).
- Schlägt nur das Laden der Mitglieder fehl, zeigt der Erledigt-Dialog keine Namen (Vorbelegung bleibt).

## Next Steps
- [ ] Geräte-Abnahme LEIS Phase 3b
- [ ] Commit und PR
