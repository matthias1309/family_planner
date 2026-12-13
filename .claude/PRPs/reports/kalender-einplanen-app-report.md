# Implementation Report: Kalender & Einplanen – Android-App (LEIS Phase 2b)

## Summary
Neues Modul `feature:calendar` (Liste, Monat, freie Termine, Offline-Stand, Karte „Als Nächstes“), Ausbau von
`feature:leisure` (Umschalter *Ideen | Kalender*, Einplanen/Verschieben/Absagen, Termine an der Idee, Hinweise),
gemeinsame Termin-Bausteine in `core:ui`, App-Verdrahtung. Keine API- oder Backend-Änderung. App-Version 0.15.0 (16).

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | XL | XL, in einer Session |
| Files Changed | ≈ 55 neu, ≈ 20 geändert | ≈ 65 Einträge in `git status` (neue Ordner zählen einmal) |

## Tasks Completed
Tasks 1–16 des Plans.

## Validation Results

| Level | Status | Notes |
|---|---|---|
| Static Analysis | Pass | `ktlintCheck detekt lintDebug` |
| Unit Tests | Pass | `testDebugUnitTest`, alle Module |
| Coverage | Pass | `koverVerifyDebug` (≥ 80 %) |
| Build | Pass | `assembleDebug` |
| Integration | N/A | keine Backend-Änderung |
| Manuelle Abnahme | Offen | Checkliste „LEIS Phase 2b“ in `android/README.md`; App wurde auf keinem Gerät oder Emulator gestartet |

## Deviations from Plan
- **Mitgliedernamen im Offline-Stand:** Der Plan speicherte nur Termine; unterwegs stünde dann „Jemand“. Der Stand
  enthält jetzt auch die Namen.
- **`401` leert die Kalenderdatei.**
- **Eintragsdetail offline:** zeigt den gespeicherten Eintrag, nur lesend.
- **`recordOwn`** liegt im `SyncActivityNoticesUseCase` (gleicher Mutex wie der Abgleich) statt im Store, damit ein
  laufender Abgleich die eigene Änderung nicht überschreibt.
- **`ActivityNotice`** ist eine Datenklasse mit `kind` statt eines `sealed interface`.
- **Keine „Eingeplant“-Meldung** für nachträglich eingetragene vergangene Termine.
- `calendarGraph` hat keinen Parameter `onOpenSource` (wäre unbenutzt); `parseSchedule` liegt in `core:ui` (von beiden
  Modulen genutzt); gemeinsame Benachrichtigungs-Teile in `LeisureNotifications.kt`.
- Die Zielzuordnung in `app` wird über `calendarTarget()` getestet, ohne NavController.
- App-Version erhöht (im Plan nicht genannt, wie bei Phase 1b).

## Issues Encountered
- Neues Modul brauchte `consumer-rules.pro` und `robolectric.properties`.
- TDD: Tests und Code entstanden je Task gemeinsam; ein separater RED-Lauf wurde nicht ausgeführt.
- Review mit `ecc:kotlin-reviewer` und `ecc:security-reviewer`: nichts Kritisches oder Hohes. Behoben (je mit
  Regressionstest): Fehler beim Laden der Termine sah wie „keine Termine“ aus (mittel); eigene Meldung nach Verlassen
  der Seite; gelöschter Eintrag tauchte kurz wieder auf; gespeicherter Stand bei anderen Serverfehlern beschreibbar;
  Freizeit-Termin offline nicht zu öffnen; Kalenderdatei blieb nach dem Abmelden liegen.

## Bekannte Grenzen
- Ein in die Vergangenheit verschobener Termin wird als abgesagt gemeldet.
- Zwischen Server-Antwort und `recordOwn` kann ein Abgleich eine überflüssige Meldung erzeugen.
- Beim Wechsel zum Bereich „Freizeit“ kann eine dort offene Unterseite wiederhergestellt werden (wie bei „Aufgaben“).

- Termin-Hinweise zeigen auf dem Sperrbildschirm Titel und Zeit (Review, niedrig; nicht geändert).
- Der Reiter in „Freizeit“ geht verloren, wenn Android den Prozess beendet (niedrig; nicht geändert).

## Next Steps
- [ ] PR, danach Abnahme auf Testhandys; dann PRD-Phase 2 auf `complete`
