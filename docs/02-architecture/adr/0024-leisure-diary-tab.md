# ADR-0024: Reiter „Tagebuch“ im Hauptbereich „Freizeit“

- **Status:** Akzeptiert
- **Datum:** 2026-12-13

## Kontext

Phase 3 des Freizeit-PRD ([leisure.prd.md](../../01-requirements/leisure.prd.md)) bringt das Tagebuch: Eltern markieren
stattgefundene Termine als erledigt, alle sehen und bewerten die Einträge (REQ-LEIS-020, -021, -023).
[ADR-0021](0021-leisure-main-area.md) Nr. 2 legt für den Bereich „Freizeit“ nur den Umschalter *Ideen | Kalender* fest,
und die Leiste ist mit fünf Zielen voll.

## Entscheidung

1. **Dritter Reiter:** Der Umschalter in „Freizeit“ wird *Ideen | Kalender | Tagebuch*.
2. **Offene Termine im Tagebuch:** Eltern sehen oben im Reiter den Abschnitt „Zum Abhaken“ mit allen fälligen, noch nicht
   erledigten Terminen. Einen „Erledigt“-Knopf an der Idee oder im Kalender gibt es nicht.
3. **Nur online:** Das Tagebuch hat wie die Ideen keinen Offline-Cache, keine Benachrichtigungen und keine Zahl an der
   Leiste.

## Alternativen

- **Unterseite der Ideenliste:** schlecht auffindbar, gerade für Kinder, die bewerten sollen.
- **Auf „Heute“:** widerspricht ADR-0021 Nr. 2 („Heute“ bekommt nur die Karte „Als Nächstes“).
- **„Erledigt“ an der Idee:** Wochen alte Termine wären nur zu finden, wenn man die passende Idee öffnet.

## Konsequenzen

- Drei Segmente sind auf kleinen Handys eng; die Beschriftungen bleiben ein Wort. Abnahme auf den Familienhandys.
- Ergänzt [ADR-0021](0021-leisure-main-area.md) (Nr. 2: drei Reiter).
