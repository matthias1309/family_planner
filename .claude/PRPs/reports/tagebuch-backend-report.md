# Implementation Report: Tagebuch — Backend/API (LEIS Phase 3a)

## Summary
Eltern erledigen stattgefundene Termine (Tagebucheintrag, 👍 zurückgesetzt), sehen offene Termine und können Einträge
löschen; alle lesen und bewerten. `Activity` meldet `diaryEntryId`. API `0.15.0`, Migration `V20__leisure_diary.sql`.

## Tasks
Alle 10 Tasks erledigt.

## Validation
| Prüfung | Ergebnis |
|---|---|
| `./gradlew check koverVerify` (ktlint, detekt, Tests) | grün |
| Tests `leisure` / `app` | 86 / 219, keine Fehler |
| Abdeckung neue Diary-Dateien (Zeilen) | 80,8 % im Modul, 100 % über die App-Tests |
| Android `:core:api:assemble` mit neuem Vertrag | grün; App ignoriert unbekannte Felder (`ignoreUnknownKeys`) |
| Manuelle Prüfung gegen laufendes Backend | nicht durchgeführt (API-Tests mit Vertragsprüfung decken den Ablauf ab) |
| Ältere App (2b) auf dem Gerät | nicht durchgeführt |

## Deviations
- `DiaryRepository.complete` nimmt ein `Completion`-Objekt statt sechs Parameter (Detekt-Parametergrenze).
- Outcome → Exception über Hilfsfunktionen (Detekt `ThrowsCount`).
- `InMemoryDiaryRepository.detach(ideaId)` ohne Aktivitäts-IDs.
- API-Test-Helfer in eigener Datei `LeisureApiSupport.kt` statt in `ApiTestSupport.kt`.
- Domäne und Tests entstanden je Schicht gemeinsam; ein eigener RED-Lauf wurde nicht ausgeführt.

## Next Steps
- [ ] Code-Review, PR
- [ ] Teil 3b (App), Teil 3c (Fotos, ADR-0023)
