# Moduldesign: `calendar` – Familienkalender (Backend und App)

## Abgedeckte Anforderungen

REQ-CAL-001 bis REQ-CAL-005 (Backend: Phase 2a, App: Phase 2b) — siehe
[leisure.prd.md](../01-requirements/leisure.prd.md). Architektur:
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

## App (`feature:calendar`)

Der Kalender ist der zweite Reiter in „Freizeit“ (ADR-0021); `app` setzt ihn in den Slot von `feature:leisure` ein,
die beiden Module kennen sich nicht. Formularbausteine (`Schedule`, Felder, Datumsformat) liegen in `core:ui`.

| Thema | Regel |
|---|---|
| Zeitraum | ein Abruf ab dem Ersten des laufenden Monats für zwölf Monate; keine vergangenen Monate |
| Liste | kommende Einträge je Tag; ein laufender mehrtägiger Eintrag steht unter heute |
| Monat | Raster Montag bis Sonntag, Punkt an jedem Tag eines Eintrags; Tipp zeigt die Einträge darunter |
| Rollen | Kinder lesen nur; Eltern legen freie Termine an, ändern und löschen sie |
| Quelle | Eintrag mit `origin`: `app` ordnet `targetType` einem Ziel zu (`leisure.idea` → Idee). Unbekannt: Detail nur lesend |
| Offline (REQ-CAL-004) | Stand samt Mitgliedernamen in `calendar_cache.json`, je Mitglied ([ADR-0018](../02-architecture/adr/0018-show-last-loaded-list.md)); erst zeigen, dann neu laden. Bei Netz-, Zertifikats- oder Serverfehler „Offline – Stand vom …“, keine Schreibaktionen. Abmelden (auch Gerät entfernt) und `401` leeren die Datei. Ohne Verbindung öffnet ein Tipp auch bei Einträgen mit `origin` das gespeicherte Detail |
| „Als Nächstes“ (REQ-CAL-005) | nur eigene Termine, heute und die sechs folgenden Tage; ohne Treffer keine Karte; Tipp öffnet den Kalender |

## Tests

App: `CalendarRulesTest`, `ValidationTest`, `UseCasesTest`, `RemoteCalendarRepositoryTest`, `DataStoreCalendarCacheTest`,
`ViewModelsTest`, `CalendarScreensTest`, `CalendarModuleTest`, in `core:ui` `ScheduleTest`, `ScheduleFormatTest`,
`ScheduleParsingTest`, `ScheduleFieldsTest`, `CalendarNavigationTest`, in `app` `CalendarTargetsTest` und `AppNavHostTest`.

Unit: `CalendarEntryTest`, `CalendarServiceTest`, `ScheduleEventHandlerTest`. Integration:
`ExposedCalendarEntryRepositoryTest`, `CalendarSubscriptionTest`, `CalendarApiTest` (mit Vertragsprüfung, inklusive
Ende-zu-Ende `leisure` → `calendar`).
