# Moduldesign: `calendar` – Familienkalender (Backend)

## Abgedeckte Anforderungen

REQ-CAL-002 und REQ-CAL-003; Datenbasis für REQ-CAL-001, -004 und -005 (Ansicht, Offline-Stand und „Als Nächstes“
folgen mit der App in Phase 2b) — siehe [leisure.prd.md](../01-requirements/leisure.prd.md). Architektur:
[ADR-0022](../02-architecture/adr/0022-calendar-module-entry-sources.md), Konventionen:
[ADR-0010](../02-architecture/adr/0010-backend-feature-modules.md).

## Domänenmodell & Regeln

| Begriff | Definition |
|---|---|
| `CalendarEntry` | `title` (1–40), `emoji` (1–16, Standard 📅), `note?` (≤ 500), `schedule`, `participantIds`, `origin?` |
| `Schedule` (`core.time`) | lokale Daten in `Europe/Berlin`: `startDate`, `endDate?`, `startTime?`, `endTime?`; ohne Startzeit ganztägig |
| `EntryOrigin` | `source`, `sourceId`, `targetType`, `targetId`; `null` = freier Termin. Der Kalender deutet die Werte nicht |
| Freier Termin | gehört dem Kalender; anlegen, ändern und löschen nur Eltern |
| Eintrag einer Quelle | Kopie, schreibgeschützt (`409` „Dieser Termin wird an seiner Quelle geändert“) |
| Zeitraum | `from` und `to` inklusive, höchstens 366 Tage; Treffer ist jeder Eintrag mit mindestens einem Tag darin |
| Sortierung | Startdatum, Startzeit (ganztägig zuerst), Titel, `id` |
| Teilnehmende | 1–20 vorhandene Mitglieder, ohne Duplikate, Reihenfolge der Mitgliederliste |

Prüfreihenfolge: Rolle (`403`) vor Eingabe (`400`), Existenz (`404`), Zustand (`409`). Gelöschte Mitglieder fallen aus
den Teilnehmenden heraus, der Termin bleibt.

## Ereignisse

Abonnent `calendar.entries` (Cursorname, stabil halten):

| Ereignis | Wirkung |
|---|---|
| `schedule.entry.published.v1` | Upsert über (`source`, `sourceId`) |
| `schedule.entry.withdrawn.v1` | Löschen, falls vorhanden |
| andere | ignoriert |

Beides ist idempotent. Unbekannte Teilnehmende aus einem Ereignis werden übersprungen und geloggt: Ein abgelehnter
Payload würde den Abonnenten dauerhaft anhalten (ADR-0016). Aus demselben Grund werden doppelte Teilnehmende
entfernt und zu lange Texte gekürzt.

## Schnittstellen

Endpunkte siehe `api/openapi.yaml` (Tag `calendar`):

- `GET /api/v1/calendar/entries?from=&to=`, `POST /api/v1/calendar/entries`
- `GET|PUT|DELETE /api/v1/calendar/entries/{entryId}`

## DB-Tabellen

`calendar_entries`, `calendar_entry_participants` — Migration `V19__calendar_entries.sql`. Ein partieller Unique-Index
sichert (`source`, `source_id`); da Exposed ihn nicht kennt, läuft der Upsert als „suchen, dann ändern oder einfügen“ in
einer Transaktion. `last_date` = `end_date` oder `start_date`, für die Zeitraumabfrage.

## Tests

Unit: `CalendarEntryTest`, `CalendarServiceTest`, `ScheduleEventHandlerTest`. Integration:
`ExposedCalendarEntryRepositoryTest`, `CalendarSubscriptionTest`, `CalendarApiTest` (mit Vertragsprüfung, inklusive
Ende-zu-Ende `leisure` → `calendar`).
