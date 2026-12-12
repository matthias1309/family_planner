# Implementation Report: Kalender & Einplanen – Backend/API (LEIS Phase 2a)

## Summary
Eltern planen freigegebene Ideen als Aktivitäten ein, verschieben und sagen sie ab (`leisure`). Neues Modul
`backend/calendar` mit freien Terminen und Kopien der Aktivitäten über `schedule.entry.published/withdrawn.v1`
(ADR-0022). OpenAPI 0.14.0, Migrationen `V18__leisure_activities.sql` und `V19__calendar_entries.sql` (auf `main` gab es
noch keine V18/V19).

## Assessment vs Reality

| Metric | Predicted (Plan) | Actual |
|---|---|---|
| Complexity | Large | Large |
| Files | ≈ 30 neu, ≈ 14 geändert | 40 neu, 31 geändert (ohne Bericht und Planablage) |

## Tasks Completed
Tasks 1–12 erledigt. Abweichungen siehe unten.

## Validation Results

| Level | Status | Notes |
|---|---|---|
| Static Analysis | Pass | `ktlintCheck`, `detekt` |
| Unit/Integration Tests | Pass | core 70, leisure 65, calendar 23, gamification 128, meals 236, app 213; 0 Fehler |
| Coverage | Pass | `koverVerify`; Zeilenabdeckung gesamt 99 % |
| Build | Pass | `build`; Android `assembleDebug` |
| Datenbank | Pass | Serverstart auf leerer DB: 19 Migrationen erfolgreich |
| Manueller Ablauf | Pass | per Skript gegen lokalen Server: einplanen → Kalender → Löschen 409 → verschieben → absagen → Löschen 204 |
| Migration auf Kopie der Testinstanz-DB | Nicht ausgeführt | keine lokale Kopie vorhanden; V18/V19 legen nur neue Tabellen an |

## Code-Review
`ecc:code-reviewer` über alle Änderungen: keine CRITICAL-, HIGH- oder MEDIUM-Funde, drei LOW.

1. **Behoben:** Ein Ereignis einer künftigen Quelle mit doppelten Teilnehmenden oder überlangen Texten hätte den
   Abonnenten `calendar.entries` dauerhaft angehalten. Er entfernt jetzt Duplikate und kürzt die Texte; mit Test.
2. **Für Phase 2b vermerkt** (`docs/03-design/leisure.md`): Wird eine Idee nach der Absage gelöscht, verschwindet die
   abgesagte Aktivität aus der Liste. Die App muss einen fehlenden kommenden Termin als abgesagt behandeln.
3. **Erledigt:** Die PRD-Verweise auf Plan und Bericht zeigen jetzt auf vorhandene Dateien.

## Deviations from Plan
Keine Architekturabweichungen. Kleinere Unterschiede:

- `ActivityService.list()` ohne `actor`: Alle Rollen sehen dasselbe.
- `requireRange(from, to)` statt `dateRange`; `isUpcoming` und `ScheduledEntryPublished.schedule()` als Member.
- `CalendarEntryRepository.findTouching` liefert unsortiert, `CalendarService` sortiert; `create` und
  `upsertFromSource` bekommen die neue ID bzw. den Ersteller als Parameter.
- Zusätzliche Datei `calendar/persistence/CalendarRows.kt` (Zeilen-Mapping).
- `ScheduleEventHandler` entfernt doppelte Teilnehmende und kürzt Texte (Review-Fund 1).
- `validatedParticipants` und `IdeaService.delete` so zugeschnitten, dass `detekt` (`ThrowsCount`)
  grün ist.

## Offene Punkte
- Würde ein Mitglied gelöscht (heute nicht möglich), fielen seine Ideen samt Aktivitäten ohne `withdrawn` weg und die
  Kalenderkopien blieben stehen. Eine solche Funktion muss die Termine zurückziehen (`docs/03-design/leisure.md`).
- Phase 2b (App): Kalenderansicht, Einplanen-Dialog, Hinweise, Offline-Stand, „Als Nächstes“.
