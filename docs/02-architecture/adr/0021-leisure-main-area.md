# ADR-0021: Hauptbereich „Freizeit“ in der App

- **Status:** Akzeptiert
- **Datum:** 2026-12-12

## Kontext

Das Modul `leisure` (Freizeit-Ideen, [leisure.prd.md](../../01-requirements/leisure.prd.md)) braucht einen Einstieg in der
App. Nach [ADR-0014](0014-app-main-navigation.md) entstehen neue Hauptbereiche nur per ADR, höchstens fünf Ziele in der
Leiste. Heute hat die Leiste vier: Kinder *Heute · Essen · Aufgaben · Ich*, Eltern *Heute · Essen · Aufgaben · Familie*.
Offen war im PRD außerdem, wo der Familienkalender (Phase 2, Modul `calendar`) liegt: im neuen Bereich oder auf „Heute“.
Eltern müssen wartende Kinder-Ideen schnell finden (REQ-LEIS-004), Kinder sollen ohne Umweg Ideen einbringen und 👍 geben.

## Entscheidung

1. **Fünfter Hauptbereich „Freizeit“** an Position 4, vor *Ich* bzw. *Familie*: Kinder *Heute · Essen · Aufgaben ·
   Freizeit · Ich*, Eltern *Heute · Essen · Aufgaben · Freizeit · Familie*. Die Leiste ist damit voll.
2. **Kalender im Bereich „Freizeit“** (ab Phase 2): oben ein Umschalter *Ideen | Kalender* innerhalb desselben
   Hauptbereichs. „Heute“ bekommt nur die Karte „Als Nächstes“ (REQ-CAL-005), keinen Kalender. Phase 1b zeigt nur Ideen,
   ohne Umschalter.
3. **Slot statt Modulabhängigkeit** (ADR-0014 Nr. 4): `feature:leisure` liefert `LeisureHomeRoute` und den Graphen
   `leisureGraph`; `app` verdrahtet sie. Der Kalender (Phase 2, `feature:calendar`) kommt als zweiter Inhalt über einen
   Slot in den Bereich, `leisure` und `calendar` kennen sich nicht (ADR-0001).
4. **Zahl am Bereich für Eltern:** Die Leiste zeigt an „Freizeit“ die Anzahl der Kinder-Ideen, die auf Freigabe warten.
   Quelle ist der lokale Abgleich-Stand des Hintergrund-Abgleichs (ADR-0013), wie die Zahl „zur Abnahme“ an „Aufgaben“.
   Kinder sehen keine Zahl.
5. **Benachrichtigungen öffnen „Freizeit“:** Tippen auf einen Ideen-Hinweis (REQ-LEIS-006) wechselt in den Hauptbereich
   „Freizeit“ (Muster `TaskOpenRequests`).
6. Unterseiten (Idee ansehen, Idee anlegen/ändern) zeigen wie bisher keine Leiste und kehren per „Zurück“ zur Ideenliste
   zurück (ADR-0014 Nr. 2).

## Alternativen

- **Kein neuer Bereich, Einstieg über eine Karte auf „Heute“:** Leiste bliebe bei vier; Freizeit wäre aber zwei Taps
  entfernt und für Kinder schwer auffindbar — gerade das Einbringen von Ideen ist die Hypothese des PRD.
- **Fünfter Bereich nur für Ideen, Kalender auf „Heute“:** „Heute“ würde vom Tagesüberblick zur Navigationsseite; Termine
  und die Ideen, aus denen sie entstehen, lägen getrennt.
- **Kalender als eigener Hauptbereich:** sechs Ziele, widerspricht ADR-0014.
- **Freizeit in „Familie“/„Ich“ einhängen:** für Kinder und Eltern an verschiedenen Stellen, verwässert beide Bereiche.

## Konsequenzen

- Die Leiste ist voll. Ein weiterer Hauptbereich (z. B. Infoboard `BOARD`) braucht ein neues ADR, das einen Bereich
  zusammenlegt oder ersetzt.
- Fünf Ziele mit Beschriftung sind auf kleinen Handys eng; Beschriftungen bleiben kurz (ein Wort). Abnahme auf den
  Familienhandys.
- Phase 2 muss den Umschalter *Ideen | Kalender* bauen und den Kalender über einen Slot einhängen; der Bereichsname
  bleibt „Freizeit“, auch wenn der Kalender später andere Termine trägt (dann ggf. Umbenennung per ADR).
- Ergänzt [ADR-0014](0014-app-main-navigation.md) (Nr. 1: jetzt fünf Hauptbereiche).
- Ergänzt durch [ADR-0024](0024-leisure-diary-tab.md) (Reiter „Tagebuch“).
