# Implementation Report: Ideen & Mitreden – Android-App (LEIS Phase 1b)

## Summary
Neues Modul `feature:leisure` mit fünftem Hauptbereich „Freizeit“ (ADR-0021): Ideenliste mit 👍 und Filtern, Detailseite,
Formular, Freigabe durch Eltern mit gesehenem `updatedAt`, Hinweise per Hintergrund-Abgleich und Zahl an der Leiste.
Keine API- oder Backend-Änderung.

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Large | Large |
| Files | ≈ 40 neu, ≈ 12 geändert | 37 Dateien in `main`, 14 in `test` des Moduls (+ `LeisureFakes.kt`), 13 geändert |

## Tasks Completed

Tasks 1–14 des Plans.

## Validation Results

| Level | Status | Notes |
|---|---|---|
| Static Analysis | Pass | `ktlintCheck detekt lintDebug` |
| Unit/UI Tests | Pass | 82 Tests im Modul, App-Tests erweitert |
| Coverage | Pass | `koverVerifyDebug` (≥ 80 %) |
| Build | Pass | `assembleDebug` |
| Integration | N/A | keine Backend-Änderung |
| Manuelle Abnahme | **Offen** | Checkliste im Plan („Manual Validation“), auf Testhandys |

## Deviations from Plan

- **Reihenfolge:** Code je Schicht vor den Tests geschrieben, nicht test-first.
- Ablehnen-Zustand als `Rejection(idea, reason, error)` (`ui/Rejection.kt`) statt einzelner Felder; Liste und Detailseite
  teilen sich so den Dialog.
- 409 beim Prüfen setzt `isStale`; den Text liefert die UI aus `leisure_review_stale`.
- Zusätzlich: `ui/VoteChip.kt`, `IdeaActions` (Bündel für die Detailseite), `consumer-rules.pro`,
  `src/test/resources/robolectric.properties`.
- Die Composables heißen `IdeaDetailScreenRoute`/`IdeaEditScreenRoute` (Namenskonflikt mit den Routen).

## Issues Encountered

- Ein Dialog-Test im Listen-Screen mit vergrößertem Robolectric-Fenster lief in einen `OutOfMemoryError` beim Textumbruch.
  Die Dialog-Tests laufen jetzt in `RejectIdeaDialogTest` mit Standardfenster. Die Ursache ist nicht geklärt; bei der
  Abnahme den Ablehnen-Dialog auf dem Gerät prüfen.

## Code Review (`ecc:kotlin-reviewer`)

Keine CRITICAL/HIGH-Befunde. Behoben (je mit zuvor fehlschlagendem Test):

- Ein vor dem 👍 begonnenes Laden konnte die Stimme überschreiben.
- Nach Freigeben/Ablehnen wird die Serverantwort sofort übernommen, auch wenn das Neuladen scheitert.
- Löschen stößt den Abgleich an, damit die Zahl an der Leiste stimmt.
- Eingabegrenzen schneiden keine zusammengesetzten Emojis mehr auseinander.

Offen (LOW, so im Plan festgelegt): Ein zweites Gerät eines Kindes meldet eine erneute Entscheidung nicht, wenn sein
letzter Stand `REJECTED` war.

## Known Follow-ups

- `AndroidRewardNotifier.REWARD_ID_BASE` und `AndroidTaskNotifier.REMINDER_ID_BASE` sind beide `200_000` (Altfehler,
  nicht Teil dieses Plans; Leisure nutzt `300_000`).
- Die Zahl an der Leiste folgt dem Abgleich-Stand; Pull-to-refresh der Liste aktualisiert sie nicht.
