# ADR-0022: Kalender als Modul mit Terminquellen

- **Status:** Akzeptiert
- **Datum:** 2026-12-12

## Kontext

Phase 2 des Freizeit-PRD ([leisure.prd.md](../../01-requirements/leisure.prd.md)) bringt einen Familienkalender. Termine
kommen aus zwei Quellen: eingeplante Aktivitäten aus `leisure` und freie Termine der Eltern („Oma kommt“). Später sollen
weitere Module Termine liefern (Kochtage aus `meals`, Fälligkeiten aus `tasks`, PRD „Später“). Feature-Module kennen sich
nicht (ADR-0001); Kopplung nur über `core`. Domänenereignisse mit Outbox gibt es seit ADR-0016 (mindestens einmal, je
Abonnent in `seq`-Reihenfolge).

Offen war: Wem gehört ein eingeplanter Termin, wie kommt er in den Kalender, und wie bleibt der Kalender offen für weitere
Quellen, ohne jede Quelle zu kennen?

## Entscheidung

1. **Eigenes Modul `calendar`** (`backend/calendar`, Paket `de.familyplanner.calendar`, Pfade `/api/v1/calendar/…`,
   Tabellen-Präfix `calendar_`, ADR-0010). Es speichert **Kalendereinträge**: freie Termine (Quelle: der Kalender selbst)
   und Abbilder von Terminen anderer Module.
2. **Die Quelle besitzt den Termin.** Eine eingeplante Aktivität gehört `leisure` (`leisure_activities`); dort wird sie
   angelegt, verschoben und abgesagt. Der Kalender hält nur eine Kopie zum Anzeigen. Einträge fremder Quellen ändert oder
   löscht die Kalender-API nicht (`409`); die App leitet zur Quelle (REQ-CAL-002).
3. **Quellen-neutrale Ereignisse in `core`** statt modul-spezifischer:
   - `schedule.entry.published.v1` (`ScheduledEntryPublished`): vollständiger Stand eines Termins — `source`
     (z. B. `leisure`), `sourceId`, Rücksprung-Ziel `targetType`/`targetId` (z. B. `leisure.idea` + Ideen-ID), `title`,
     `emoji`, `note?`, `startDate`, `startTime?`, `endDate?`, `endTime?`, `participantIds`, `publishedAt`.
     Gilt für Anlegen **und** jede Änderung (Verschieben, neue Teilnehmende, geänderter Titel/Symbol der Idee).
   - `schedule.entry.withdrawn.v1` (`ScheduledEntryWithdrawn`): `source`, `sourceId`, `withdrawnAt` — Termin entfällt
     (abgesagt, Idee gelöscht).
   Die Quelle schreibt das Ereignis in derselben Transaktion wie ihre Änderung (`recordEvent`, ADR-0016).
4. **Abonnent `calendar.entries`:** `published` → Upsert über den Schlüssel (`source`, `sourceId`); `withdrawn` → Löschen.
   Beides ist idempotent. Weil die Zustellung je Abonnent in `seq`-Reihenfolge erfolgt, ergibt auch eine erneute Zustellung
   ab einem älteren Cursor denselben Endstand; eine Versionsspalte ist nicht nötig. Der Kalender kennt die Bedeutung von
   `source`/`targetType` nicht, er gibt sie an die App weiter (`origin`).
5. **Zeitmodell:** Termine sind lokale Kalenderdaten in `Europe/Berlin` — `startDate`, optional `endDate` (mehrtägig),
   optional `startTime`/`endTime` (`HH:mm`, ohne Startzeit ganztägig). Es werden **keine Zeitpunkte** (`Instant`)
   gespeichert, deshalb gibt es keine Sommerzeit-Umrechnung. Regeln und Prüfung liegen als `Schedule` in `core.time`
   und gelten für Quellen und freie Termine gleich.
6. **Lesen per Zeitraum:** `GET /api/v1/calendar/entries?from=&to=` liefert alle Einträge, die den Zeitraum berühren
   (höchstens 366 Tage). Liste, Monatsübersicht, „Als Nächstes“ auf „Heute“ und der Offline-Stand der App (ADR-0018)
   nutzen diesen einen Endpunkt.

## Alternativen

- **Modul-spezifische Ereignisse** (`leisure.activity.planned/rescheduled/cancelled.v1`, Skizze im PRD): Der Kalender
  müsste jede Quelle und ihre Ereignistypen kennen; jede neue Quelle ändert `calendar`. Verworfen zugunsten von Nr. 3.
- **Kalender besitzt alle Termine, `leisure` ruft ihn über ein Interface in `core` auf:** Die Idee müsste ihre Termine
  beim Kalender erfragen; Absage und Löschregel („Idee mit kommendem Termin nicht löschbar“) bräuchten Rückfragen über
  Modulgrenzen und wären nicht in einer Transaktion.
- **Kalender liest beim Abruf aus allen Modulen (Query-Interface in `core`):** keine Kopie, aber jede Quelle muss ein
  Lese-Interface implementieren und erreichbar sein; widerspricht „Module kennen sich nicht“ weniger, macht aber jede
  Kalenderabfrage zu einer Abfrage über alle Module. Für Familienvolumen unnötig.
- **Termine nur innerhalb von `leisure`:** im PRD verworfen (Decisions Log „Kalender als Modul“).
- **Zeitpunkte (`Instant`) speichern:** erzwingt Umrechnung und Sommerzeit-Sonderfälle für ganztägige Termine ohne Nutzen.

## Konsequenzen

- Neue Terminquellen brauchen nur `recordEvent(ScheduledEntryPublished/Withdrawn)` und ein eigenes `targetType`;
  `calendar` bleibt unverändert, die App ordnet `targetType` einem Ziel zu.
- Der Kalender ist nach einer Änderung an der Quelle erst nach der Zustellung aktuell (synchron nach dem Request,
  ADR-0016); bei einem Abonnentenfehler bis zur nächsten Zustellung veraltet.
- Der neue Abonnent startet bei `seq` 0 und überspringt alle älteren, unbekannten Ereignistypen (ADR-0016 Nr. 5).
- Ein Payload-Wechsel bedeutet `…v2`. Die Quelle muss bei Änderungen, die den Kalender betreffen (auch Titel/Symbol der
  Idee), den vollen Stand erneut veröffentlichen.
- Termine einer gelöschten Quelle verschwinden aus dem Kalender (`withdrawn`), auch vergangene.

Verweise: ADR-0001, ADR-0010, ADR-0016, ADR-0018, ADR-0021.
