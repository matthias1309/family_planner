# Pilot Essensplaner (Phase 9)

Prüft die Key Hypothesis aus [meals.prd.md](../01-requirements/meals.prd.md): Ein gemeinsamer digitaler Wochenplan mit
Fristen und Elternfreigabe ersetzt die Abstimmung per WhatsApp und Zuruf.

- **Start:** Woche ab Montag, 7. Dezember 2026. Die App war schon vorher im Familienalltag in Gebrauch; gezählt wird ab hier.
- **Bestanden, wenn:** **4 Wochen in Folge** die Picnic-Bestellung ohne eine einzige Rückfrage.
  Eine Woche mit Rückfrage setzt die Serie auf null zurück.
- **Frühestes Ende:** nach der Bestellung am Sonntag, 3. Januar 2027.
- **Eintragen:** Sonntagabend nach der Picnic-Bestellung je eine Zeile, durch die Eltern.

## Spalten

- **Bestellung:** Sonntag der Bestellung. Bestellt wird für die *kommende* Planwoche.
- **Rückfrage:** „ja“, wenn vor der Bestellung jemand per WhatsApp oder mündlich nachfragen musste, was gekocht wird oder
  welche Zutaten fehlen. Sonst „nein“.
- **Plan vollständig:** zur Bestellfrist alle 7 Tage belegt und alle Kindergerichte freigegeben (Wochenstatus
  „bereit zur Bestellung“), ja oder nein.
- **Kind fristgerecht:** eingereichte Kindergerichte vor der Kind-Frist, z. B. „2/2“, „1/2“ oder „–“ bei Absage.
- **Serie:** Wochen in Folge ohne Rückfrage.
- **Bemerkung:** Besonderheiten wie Ferien, Feiertage, Absagen oder App-Probleme.

## Protokoll

| Bestellung | Planwoche | Rückfrage | Plan vollständig | Kind fristgerecht | Serie | Bemerkung |
|---|---|---|---|---|---|---|
| So 13.12.2026 | 14.–20.12. | | | | | |
| So 20.12.2026 | 21.–27.12. | | | | | Weihnachten |
| So 27.12.2026 | 28.12.–3.1. | | | | | Silvester/Neujahr |
| So 03.01.2027 | 4.–10.1. | | | | | |

Wochen mit abweichendem Ablauf, etwa an Feiertagen, zählen mit; die Abweichung gehört in die Bemerkung. Fällt eine
Bestellung ganz aus, zählt die Woche nicht und unterbricht die Serie nicht.

## Qualitative Rückmeldungen

| Datum | Von | Rückmeldung |
|---|---|---|
| 2026-12-06 | Eltern | Die Kinder finden die App toll; die Partnerin ist sehr zufrieden. |

## Ergebnis

Offen. Nach 4 Wochen in Folge ohne Rückfrage: Phase 9 im PRD auf `complete` setzen und hier das Datum eintragen.
