# Essensplaner (Modul `MEAL`)

## Problem Statement

Unsere fünfköpfige Familie plant das Essen der Woche auf einem handgeschriebenen Zettel am Kühlschrank und stimmt
sich mündlich bzw. per WhatsApp ab. Die beiden älteren Kinder kochen je einmal pro Woche selbst und müssen dafür
rechtzeitig Gericht und Zutaten melden; zwei Kinder leben nur zu 50 % bei uns, der Älteste ist viel unterwegs.
Ergebnis: Rückfragen und Hinterherlaufen vor der Picnic-Bestellung am Sonntagabend, und nicht jeder weiß
verlässlich, wann es was gibt — besonders wichtig für das mittlere Kind (leicht autistische Züge).

## Evidence

- Heutiger Prozess: Zettel am Kühlschrank + WhatsApp/mündlich — fehleranfällig (Aussage Eltern).
- Picnic-Bestellung muss bis Sonntagabend stehen; fehlende Infos der Kinder führen zu Rückfragen (Aussage Eltern).
- Wechselmodell (Ankunft Di, Abreise im 2-Wochen-Wechsel Do oder So) macht synchrone Absprache schwierig.
- Bestehende Self-Hosted-Lösungen (Mealie, Tandoor, Grocy) kennen keine Kinderrollen, Kochtage, Fristen pro
  Wechselmodell oder Elternfreigabe — siehe Research Summary.
- Erste Rückmeldung aus dem Echtbetrieb (2026-12-06): Die Kinder finden die App toll, die Partnerin ist sehr zufrieden.
  Gemessen wird ab Phase 9 im [Pilot-Protokoll](../04-verification/meals-pilot.md).

## Proposed Solution

Ein Modul `meals` im Familienplaner: ein gemeinsamer Wochenplan (Mo–So), in dem die Eltern ihre Gerichte planen und
die kochenden Kinder ihr Gericht samt Zutaten einreichen. Die Eltern geben Kindergerichte frei (Qualitätsregeln wie
„enthält Gemüse“ zunächst manuell). Lieblingsgerichte liegen als Rezepte mit strukturierten Zutaten vor (auch aus der
REWE-Rezeptwelt importierbar) und lassen sich beim Planen direkt auswählen. Aus freigegebenen Gerichten entsteht eine
Einkaufsliste mit zusammengeführten Mengen für die Picnic-Bestellung.
Ein Anwesenheitskalender je Kind bestimmt Kochtage und Einreichfrist; die App erinnert die Kinder lokal vorher.
Eigenbau statt Mealie, weil die familienspezifische Logik (Rollen, Fristen, Freigabe) der Kern ist und sich ohnehin
nicht in vorhandene Tools einbauen lässt.

## Key Hypothesis

Wir glauben, dass ein gemeinsamer digitaler Wochenplan mit Fristen und Elternfreigabe die Abstimmung per WhatsApp und
Zuruf ersetzt.
Wir wissen, dass wir richtig liegen, wenn wir **4 Wochen in Folge** die Picnic-Bestellung am Sonntagabend
**ohne eine einzige Rückfrage** abschicken.

## What We're NOT Building

- Nährwerte/Kalorien — kein Bedarf geäußert.
- Vorratshaltung / Bestandsführung — Grocy-Domäne, nicht das Problem.
- Budget-Tracking — kein Bedarf geäußert.
- Zugang für den anderen Elternhaushalt, Großeltern, Gäste — nur die fünf Familienmitglieder.
- iOS-App — alle haben Android.
- Fernzugriff von unterwegs — App bleibt LAN-only (ADR-0006, ADR-0007).
- Push über Firebase/ntfy — lokale Benachrichtigungen reichen (siehe Decisions Log).

## Success Metrics

| Metric | Target | How Measured |
|--------|--------|--------------|
| Bestellungen ohne Rückfrage | 4 Wochen in Folge | Eltern notieren pro Woche: Rückfrage nötig ja/nein ([Pilot-Protokoll](../04-verification/meals-pilot.md)) |
| Wochenplan vollständig bis Bestellfrist | ≥ 90 % der Wochen | Wochenstatus zur Bestellfrist (alle 7 Tage geplant, Kindergerichte freigegeben) |
| Kindergerichte fristgerecht eingereicht | ≥ 80 % | Einreichzeitpunkt vs. Kind-Frist (aus Daten) |
| Zettel am Kühlschrank abgeschafft | ja, nach 4 Wochen | Beobachtung der Eltern |

## Open Questions

- [x] Nach Ablauf der Kind-Frist: **keine Sperre** — Einreichen bleibt möglich, wird als „nach Frist“ markiert.
- [x] Uhrzeiten: Bestellfrist und Kind-Frist jeweils **16:00 Uhr** (konfigurierbar).
- [x] Ferien/Abweichungen: Anwesenheit **frei eintragbar und überschreibbar** (beliebige Zeiträume).
- [x] Zutaten: zunächst **Freitext**; Übernahme aus hinterlegten Rezepten **vor** der Einkaufsliste (Phase 5, ADR-0012).
- [x] Rezepte anlegen, importieren, ändern und löschen dürfen **nur Eltern**; Kinder sehen alle Rezepte und wählen sie
  für ihr Gericht aus (Anwender, 2026-10-18).
- [x] Portionen-Vorschlag beim Übernehmen: **Anzahl der an dem Tag anwesenden Mitglieder**, änderbar (Anwender, 2026-10-18).
- [x] Kind darf das Kochen einer Woche **absagen** (z. B. Krankheit, Termin).
- [x] Absage muss mit **Freitext begründet** werden; keine Bestätigung durch Eltern nötig (sie sehen sie im Wochenstatus).
- [x] Rezept-Notizen (Anwender, 2026-12-05): **genau ein Beitrag je Person und Rezept**, angezeigt mit Autor und Datum der
  letzten Änderung, höchstens **500 Zeichen**; nur der Autor schreibt oder ändert seinen Beitrag, **Eltern dürfen fremde
  Beiträge löschen** (nicht bearbeiten).
- [x] Rezept-Notizen sichtbar und schreibbar in **Rezeptansicht und Kochansicht** (REQ-MEAL-063), nicht in der
  Rezeptauswahl; **kein eigenes Offline-Lesen** — sie verhalten sich wie die Rezeptansicht (Anwender, 2026-12-05).
- [x] Rezeptbilder (Anwender, 2026-12-07): sichtbar in **Rezeptauswahl** (kleine Vorschaubilder), **Rezeptliste**,
  **Rezept-/Kochansicht** und **Wochenplan**; eigenes Foto aufnehmen/auswählen, ersetzen und löschen **nur Eltern**;
  ohne Bild ein **Symbol auf Farbfläche**; **ein Bild** je Rezept, in der App auf max. 1024 px verkleinert (JPEG).
- [x] Bilder nachholen (Anwender, 2026-12-07): **Knopf für Eltern** in der Rezeptliste; Gescheitertes behält den
  Platzhalter und erscheint in einer **Liste „ohne Bild“**, von der aus direkt ein Foto gesetzt werden kann;
  beim nächsten Lauf wird es erneut versucht.
- [x] Bilder offline (Anwender, 2026-12-07): **begrenzter Bild-Cache** in der App; Speicherung auf dem Pi **in SQLite**
  (ADR-0020).
- [x] Vor- und Nachspeise (Anwender, 2026-12-28): **Teil des Tagesgerichts** (gleicher Koch, gemeinsame Freigabe und
  Kochbestätigung), eintragbar durch **Eltern und das kochende Kind**, mit **Name, Zutaten und Rezept** wie das
  Hauptgericht (ADR-0025). Annahme: höchstens **eine Vorspeise und eine Nachspeise** je Tag.
- [x] Rezepte filtern (Anwender, 2026-12-31): drei Gruppen — **Mahlzeit** (Pflicht, mehrere möglich), **Hauptzutat**
  (freiwillig, höchstens zwei) und **Ernährungsform** (freiwillig, mehrere möglich, spätere Phase 13); feste Werte statt
  freier Schlagworte.

---

## Users & Context

**Primary Users**
- **Eltern (2):** schließen die Woche ab, planen ihre Gerichte, geben Kindergerichte frei, bestellen bei Picnic.
- **Kochende Kinder (16 J., 50 %; 18 J., dauerhaft, viel unterwegs):** planen und kochen einmal pro Woche ein Gericht.
- **Mitlesende:** alle Kinder, insbesondere das mittlere Kind (16 J.), für das Vorhersehbarkeit besonders wichtig ist.
  Das jüngste Kind (10 J., 50 %) liest nur mit.
- Alle haben ein eigenes Android-Handy.

- **Current behavior**: Zettel am Kühlschrank; Gericht/Zutaten der Kinder per WhatsApp oder mündlich.
- **Trigger**: Die neue Woche steht an; die Picnic-Bestellung muss bis Sonntagabend raus.
- **Success state**: Sonntagabend ist die Woche vollständig geplant, die Einkaufsliste steht, alle sehen den Plan.

**Job to Be Done**
Wenn die neue Woche ansteht, möchte ich ohne Hinterherlaufen von allen wissen, was gekocht wird und was dafür
gebraucht wird, damit ich Sonntagabend bei Picnic bestellen kann.

**Non-Users**
Alle außer den fünf Familienmitgliedern (anderer Elternhaushalt, Großeltern, Gäste).

---

## Solution Detail

### Fachliche Regeln

- **Planwoche:** Montag bis Sonntag. Geplant wird die *kommende* Woche; Bestellfrist ist Sonntag 16:00 Uhr der laufenden Woche.
- **Anwesenheit (50 %-Kinder):** Ankunft immer dienstags; Abreise im Wechsel alle zwei Wochen donnerstags bzw.
  sonntags. Ferien weichen ab → manuelle Ausnahmen durch Eltern.
- **Kind-Einreichfrist:** letzter Anwesenheitstag des Kindes in der laufenden Woche um 16:00 Uhr, spätestens die
  Bestellfrist (Standard: Sonntag 16:00 Uhr). Für das dauerhaft anwesende Kind gilt die Bestellfrist.
  Nach der Frist bleibt Einreichen möglich, wird aber als „nach Frist“ markiert.
- **Absage:** Ein Kind kann sein Kochen für eine Woche absagen; der Tag fällt dann den Eltern zu.
- **Zutaten:** je Zutat Name (Pflicht), Menge und Einheit (optional). Freitext-Zeilen bleiben möglich (nur Name).
- **Rezepte:** Name, Basis-Portionen, Zutaten, optional Zubereitungsschritte und Quelle. Ein Gericht kann aus einem Rezept
  entstehen: Name und Zutaten werden auf die gewählten Portionen umgerechnet und **kopiert** (ADR-0012); danach ist das
  Gericht frei änderbar, spätere Rezeptänderungen wirken nicht auf bestehende Gerichte.
- **Einkaufsliste:** führt Zutaten mit gleichem Namen und gleicher Einheit zusammen; keine Einheiten-Umrechnung.
- **Kochtage:** Ein Kind kann nur an einem Tag kochen, an dem es in der Planwoche anwesend ist.
- **Qualitätsregeln** (z. B. „enthält Gemüse“): zunächst durch Elternfreigabe geprüft, nicht automatisch.
- **Rezept-Notizen:** Jedes Rezept hat einen gemeinsamen Notizbereich. Jedes Familienmitglied (auch Kinder) hat darin
  höchstens einen eigenen Beitrag (Freitext, 1–500 Zeichen), den nur es selbst schreibt, überschreibt oder löscht.
  Eltern dürfen fremde Beiträge löschen, aber nicht ändern. Notizen hängen am Rezept, nicht am Gericht: Beim Übernehmen
  in ein Gericht werden sie nicht kopiert, die Kochansicht zeigt immer die aktuellen Notizen des Rezepts. Rezept ändern
  lässt die Notizen stehen, Rezept löschen entfernt sie (ADR-0019).
- **Rezeptbilder:** Ein Rezept hat höchstens ein Bild. Es kommt aus dem Import (schema.org-`image`), aus dem Nachholen
  über die gespeicherte Quell-URL oder als Foto eines Elternteils (Kamera oder Galerie). Die App lädt fremde Bilder
  selbst herunter, verkleinert sie (max. 1024 px lange Kante, JPEG) und lädt sie zum Pi hoch; das Backend lädt nie
  externe Inhalte (ADR-0012, ADR-0020). Das Bild hängt am Rezept, nicht am Gericht: Ein aus dem Rezept übernommenes
  Gericht zeigt immer das aktuelle Rezeptbild; Rezept löschen entfernt das Bild, das Gericht zeigt dann den Platzhalter.
  Setzen, Ersetzen und Löschen nur Eltern; alle sehen die Bilder.

### Anforderungen

#### Wochenplan

##### REQ-MEAL-001 Wochenplan ansehen
Als Familienmitglied möchte ich den Essensplan der Woche (Mo–So) sehen, damit ich weiß, wann es was gibt.

**Abnahmekriterien**
- Given ein geplanter Wochenplan, When ich den Essensplan öffne, Then sehe ich für jeden Tag Gericht und Koch/Köchin.
- Given ein Tag ohne Gericht, When ich den Plan öffne, Then ist der Tag als „noch offen“ erkennbar.
- Given es ist Sonntag, When ich den Plan öffne, Then kann ich zur kommenden Woche wechseln.
- Given ich habe eine Woche schon einmal geladen, When ich sie erneut öffne oder zu ihr wechsle, Then sehe ich sofort
  den gespeicherten Stand, der im Hintergrund aktualisiert wird; bearbeiten kann ich erst den frischen Stand (ADR-0018).

##### REQ-MEAL-002 Plan ohne Heimnetz lesen
Als Familienmitglied möchte ich den zuletzt synchronisierten Plan auch unterwegs sehen, damit ich mich auch außer
Haus darauf verlassen kann.

**Abnahmekriterien**
- Given der Plan wurde im WLAN synchronisiert, When ich ohne Heimnetz die App öffne, Then sehe ich den letzten Stand
  mit Hinweis auf den Zeitpunkt der letzten Synchronisierung.

#### Anwesenheit & Fristen

##### REQ-MEAL-010 Anwesenheitsmuster pflegen
Als Elternteil möchte ich je Kind das Wechselmodell hinterlegen, damit Kochtage und Fristen automatisch stimmen.

**Abnahmekriterien**
- Given ein Kind mit Muster „Ankunft Di, Abreise im 2-Wochen-Wechsel Do/So“ und Referenzwoche, When ich eine beliebige
  Woche ansehe, Then sind die Anwesenheitstage des Kindes korrekt berechnet.
- Given ein dauerhaft anwesendes Kind, When ich eine Woche ansehe, Then ist es an allen Tagen anwesend.

##### REQ-MEAL-011 Anwesenheit frei eintragen und überschreiben
Als Elternteil möchte ich die Anwesenheit eines Kindes für beliebige Zeiträume frei eintragen, damit Ferien und
andere Abweichungen abgebildet werden.

**Abnahmekriterien**
- Given ein Zeitraum, für den das Muster „abwesend“ ergibt, When ich ihn als „anwesend“ eintrage, Then gelten alle
  Tage darin als Anwesenheitstage (Kochtag möglich, Frist neu berechnet).
- Given ein Zeitraum, für den das Muster „anwesend“ ergibt, When ich ihn als „abwesend“ eintrage, Then gelten die
  Tage als Abwesenheitstage.
- Given eine Ausnahme, When ich sie entferne, Then gilt wieder das Muster.

##### REQ-MEAL-012 Kind-Einreichfrist berechnen
Als kochendes Kind möchte ich sehen, bis wann ich mein Gericht einreichen muss.

**Abnahmekriterien**
- Given ein Kind reist in der laufenden Woche am Donnerstag ab, When die Frist berechnet wird, Then ist sie Donnerstag
  16:00 Uhr.
- Given ein Kind ist bis Sonntag anwesend, When die Frist berechnet wird, Then ist sie gleich der Bestellfrist.
- Given das dauerhaft anwesende Kind, When die Frist berechnet wird, Then ist sie gleich der Bestellfrist.

##### REQ-MEAL-013 Bestellfrist konfigurieren
Als Elternteil möchte ich Wochentag und Uhrzeit der Bestellfrist sowie die Uhrzeit der Kind-Frist einstellen
(Standard: Sonntag 16:00 Uhr bzw. 16:00 Uhr am Abreisetag).

**Abnahmekriterien**
- Given ich ändere die Bestellfrist, When Fristen berechnet werden, Then gelten sie ab der nächsten Planwoche.

#### Kindergericht

##### REQ-MEAL-020 Kochgericht einreichen
Als kochendes Kind möchte ich mein Gericht mit Tag und Zutatenliste einreichen, damit die Eltern es bestellen können.

**Abnahmekriterien**
- Given ich bin zur Planwoche Koch/Köchin, When ich Name, Tag und Zutaten eingebe und einreiche, Then ist das Gericht
  im Plan als „wartet auf Freigabe“ sichtbar.
- Given ich habe kein Gericht eingegeben, When ich einreiche, Then werden fehlender Name oder fehlende Zutaten gemeldet.
- Given die Zutaten, When ich sie eingebe, Then erfasse ich sie als Freitext (eine Zeile pro Zutat).
- Given meine Frist ist abgelaufen, When ich einreiche, Then wird das Gericht angenommen und als „nach Frist“ markiert.

##### REQ-MEAL-021 Nur Anwesenheitstage wählbar
Als Elternteil möchte ich, dass ein Kind nur an seinen Anwesenheitstagen kochen kann.

**Abnahmekriterien**
- Given ein Kind ist in der Planwoche Di–Do anwesend, When es einen Tag wählt, Then sind nur Di, Mi, Do auswählbar.
- Given ein bereits gewählter Tag wird durch eine Ausnahme zum Abwesenheitstag, When der Plan angezeigt wird, Then
  ist das Gericht als „Tag ungültig“ markiert.

##### REQ-MEAL-022 Eingereichtes Gericht ändern
Als kochendes Kind möchte ich mein Gericht bis zur Frist ändern können.

**Abnahmekriterien**
- Given ein eingereichtes, noch nicht freigegebenes Gericht vor der Frist, When ich es ändere, Then bleibt es
  „wartet auf Freigabe“.
- Given ein freigegebenes Gericht, When ich es ändere, Then muss es erneut freigegeben werden.

##### REQ-MEAL-023 Kochen absagen
Als kochendes Kind möchte ich mein Kochen für eine Woche absagen können (z. B. Krankheit, Termin).

**Abnahmekriterien**
- Given ich bin Koch/Köchin der Planwoche, When ich mit Begründung (Freitext) absage, Then sehen die Eltern Absage und
  Begründung im Wochenstatus und ich erhalte keine Erinnerungen mehr für diese Woche.
- Given ich gebe keine Begründung an, When ich absage, Then wird die Begründung verlangt.
- Given ich hatte schon ein Gericht eingereicht, When ich absage, Then wird der Tag wieder „offen“ und die Zutaten
  verschwinden von der Einkaufsliste.

#### Freigabe & Elternplanung

##### REQ-MEAL-030 Kindergericht freigeben oder ablehnen
Als Elternteil möchte ich ein eingereichtes Gericht freigeben oder mit Begründung ablehnen (z. B. „kein Gemüse“).

**Abnahmekriterien**
- Given ein Gericht „wartet auf Freigabe“, When ich freigebe, Then ist es „freigegeben“ und seine Zutaten stehen auf
  der Einkaufsliste.
- Given ein Gericht „wartet auf Freigabe“, When ich ohne Begründung ablehne, Then wird eine Begründung verlangt.
- Given ein abgelehntes Gericht, When das Kind die App öffnet, Then sieht es die Begründung und kann überarbeiten.

##### REQ-MEAL-031 Gericht stellvertretend eintragen
Als Elternteil möchte ich ein Kindergericht selbst eintragen, wenn das Kind es mir per WhatsApp schickt.

**Abnahmekriterien**
- Given das Kind hat nichts eingereicht, When ich für das Kind Gericht, Tag und Zutaten eintrage, Then ist das Gericht
  dem Kind zugeordnet und direkt „freigegeben“.

##### REQ-MEAL-032 Elterngerichte planen
Als Elternteil möchte ich die übrigen Tage mit eigenen Gerichten und Zutaten belegen.

**Abnahmekriterien**
- Given ein offener Tag, When ich ein Gericht mit Zutaten eintrage, Then ist der Tag belegt und die Zutaten stehen
  auf der Einkaufsliste.

##### REQ-MEAL-033 Wochenstatus für Eltern
Als Elternteil möchte ich auf einen Blick sehen, was vor der Bestellung noch fehlt.

**Abnahmekriterien**
- Given eine Planwoche, When ich den Wochenstatus öffne, Then sehe ich offene Tage, ausstehende Einreichungen (mit
  Frist je Kind) und ausstehende Freigaben.
- Given alle Tage sind belegt und alle Kindergerichte freigegeben, When ich den Status öffne, Then ist die Woche
  „bereit zur Bestellung“.

##### REQ-MEAL-034 Kochen bestätigen
Als Elternteil möchte ich im Essensplan bestätigen, dass ein Kind sein Gericht gekocht hat, damit es dafür Punkte
erhält (Modul `GAME`, [gamification.prd.md](gamification.prd.md)).

**Abnahmekriterien**
- Given ein freigegebenes Kindergericht, When am oder nach dem Kochtag ein Elternteil „gekocht“ bestätigt, Then ist
  der Tag als gekocht markiert und das Ereignis *Kochen bestätigt* wird genau einmal ausgelöst.
- Given ein Kindergericht vor dem Kochtag oder nicht freigegeben, Then ist die Bestätigung nicht möglich.
- Given ich bin Kind, Then kann ich nicht bestätigen (403).

#### Rezepte

##### REQ-MEAL-060 Rezepte anlegen und pflegen
Als Elternteil möchte ich unsere Lieblingsrezepte mit Zutaten hinterlegen, damit wir sie nicht jede Woche neu
abtippen.

**Abnahmekriterien**
- Given ich bin ein Kind, When ich die Rezeptliste öffne, Then kann ich alle Rezepte ansehen, aber keine anlegen,
  ändern, löschen oder importieren (Server lehnt mit 403 ab).
- Given ich lege ein Rezept mit Name, Basis-Portionen und Zutaten (Name, optional Menge und Einheit) an, When ich
  speichere, Then erscheint es in der Rezeptliste aller Familienmitglieder.
- Given ein Rezept ohne Name, ohne Zutaten oder mit Portionen < 1, When ich speichere, Then wird der Fehler gemeldet.
- Given ein Rezept, When ich es ändere oder lösche, Then bleiben Gerichte, die schon daraus übernommen wurden, unverändert.
- Given die Rezeptliste, When ich einen Suchbegriff eingebe, Then sehe ich nur Rezepte, deren Name ihn enthält.
- Given ich habe die Rezeptliste schon einmal geladen, When ich sie erneut öffne, Then sehe ich sofort den zuletzt
  geladenen Stand, der im Hintergrund aktualisiert wird; schlägt das fehl, bleibt er mit Fehlerhinweis stehen (ADR-0018).

##### REQ-MEAL-061 Rezept aus der REWE-Rezeptwelt importieren
Als Elternteil möchte ich ein Rezept von rewe.de über „Teilen“ oder per Link übernehmen, damit Lieblingsrezepte
mit wenigen Tippern in der App sind.

**Abnahmekriterien**
- Given die Seite `rewe.de/rezepte/spaghetti-lauch-carbonara-mit-ohne-speck/`, When ich sie mit der App teile, Then sehe
  ich einen vorausgefüllten Rezept-Editor mit Name, 4 Portionen, 11 Zutaten (u. a. „500 g Vollkornspaghetti“,
  „2 Stange(n) Lauch“, „Salz“ ohne Menge), den Zubereitungsschritten und der Quell-URL.
- Given ein importiertes Rezept, When ich im Editor Zutaten korrigiere und speichere, Then wird es wie ein manuell
  angelegtes Rezept gespeichert; ohne Speichern wird nichts übernommen.
- Given Zutaten mit Eigenmarken-Präfix wie „REWE Bio Rapsöl“, „REWE Beste Wahl Kidney-Bohnen“ oder „ja! Gouda
  gerieben“, When importiert wird, Then lauten die Namen „Rapsöl“, „Kidney-Bohnen“ und „Gouda gerieben“ (Menge und
  Einheit bleiben erhalten, z. B. „1 Dose(n) Kidney-Bohnen“).
- Given eine Zutatenzeile, die sich nicht in Menge/Einheit/Name zerlegen lässt (z. B. „Saft von 1 Limette“), When
  importiert wird, Then wird die ganze Zeile als Name übernommen.
- Given eine Seite ohne erkennbares Rezept oder ohne Internetverbindung, When ich importiere, Then erhalte ich eine
  verständliche Meldung und kann das Rezept manuell anlegen.

##### REQ-MEAL-062 Gericht aus Rezept auswählen
Als kochendes Kind oder Elternteil möchte ich beim Planen ein Rezept aus einer Liste wählen, damit Name und richtige
Mengen automatisch übernommen werden.

**Abnahmekriterien**
- Given der Gericht-Editor (Kind einreichen, Eltern planen oder stellvertretend eintragen), When ich ein Rezept wähle,
  Then sind Name und Zutaten übernommen und die Portionen mit der Anzahl der an dem Tag anwesenden Mitglieder vorbelegt.
- Given ein Rezept für 4 Portionen mit „500 g Vollkornspaghetti“, When ich 5 Portionen wähle, Then steht im Gericht
  „625 g Vollkornspaghetti“; Zutaten ohne Menge bleiben ohne Menge.
- Given ein aus einem Rezept übernommenes Gericht, When ich Zutaten ändere, Then gelten die Regeln aus REQ-MEAL-020–032
  (Freigabe, erneute Freigabe) unverändert.
- Given ich wähle kein Rezept, When ich das Gericht anlege, Then kann ich Name und Zutaten wie bisher frei eingeben.

##### REQ-MEAL-063 Rezept beim Kochen ansehen
Als kochendes Kind möchte ich zu meinem Gericht das Rezept mit Zubereitungsschritten sehen.

**Abnahmekriterien**
- Given ein Gericht, das aus einem Rezept mit Schritten übernommen wurde, When ich es öffne, Then kann ich die
  Zubereitungsschritte und die Zutaten mit den Mengen des Gerichts ansehen.

#### Rezept-Notizen

##### REQ-MEAL-064 Notizen zu einem Rezept ansehen
Als Familienmitglied möchte ich beim Rezept die Hinweise der anderen lesen (z. B. „übrigens: weniger Salz nehmen“),
damit Erfahrungen mit dem Rezept nicht verloren gehen.

**Abnahmekriterien**
- Given ein Rezept mit Beiträgen von zwei Familienmitgliedern, When ich die Rezeptansicht öffne, Then sehe ich unter dem
  Rezept einen Notizbereich mit beiden Beiträgen, je mit Name des Autors und Datum der letzten Änderung, der zuletzt
  geänderte zuerst.
- Given ein Gericht, das aus diesem Rezept übernommen wurde, When ich es in der Kochansicht (REQ-MEAL-063) öffne, Then
  sehe ich dieselben, aktuellen Beiträge.
- Given ein Rezept ohne Beiträge, When ich es öffne, Then ist der Notizbereich leer und lädt zum Schreiben ein.
- Given ich bin Kind, When ich ein Rezept öffne, Then sehe ich alle Beiträge (auch die der Eltern).
- Given die Rezeptansicht ist nicht ladbar (kein Heimnetz), When ich sie öffne, Then gilt dasselbe wie für das Rezept
  selbst — kein eigener Offline-Stand für Notizen.

##### REQ-MEAL-065 Eigenen Beitrag schreiben und ändern
Als Familienmitglied, auch als Kind, möchte ich zu einem Rezept meinen eigenen Hinweis schreiben und später ändern.

**Abnahmekriterien**
- Given ich habe zu einem Rezept noch keinen Beitrag, When ich einen Text eingebe und speichere, Then erscheint er für
  alle als mein Beitrag mit heutigem Datum.
- Given ich habe schon einen Beitrag, When ich ihn ändere und speichere, Then ersetzt der neue Text meinen Beitrag und
  das Datum wird aktualisiert; es entsteht kein zweiter Beitrag.
- Given ein leerer Text (nur Leerzeichen) oder mehr als 500 Zeichen, When ich speichere, Then wird der Fehler gemeldet
  und nichts geändert.
- Given ich schreibe in der Rezeptansicht oder in der Kochansicht, Then wirkt es gleich (derselbe Beitrag).

##### REQ-MEAL-066 Eigenen Beitrag löschen
Als Familienmitglied möchte ich meinen eigenen Beitrag wieder entfernen können.

**Abnahmekriterien**
- Given ich habe einen Beitrag, When ich ihn lösche und bestätige, Then ist er für alle verschwunden.
- Given mein Beitrag wurde inzwischen schon gelöscht, When ich lösche, Then gilt das als erledigt (kein Fehler).

##### REQ-MEAL-067 Nur den eigenen Beitrag bearbeiten
Als Familienmitglied möchte ich mich darauf verlassen, dass niemand meinen Beitrag umschreibt.

**Abnahmekriterien**
- Given ein Beitrag einer anderen Person, When ich das Rezept ansehe, Then kann ich ihn nicht bearbeiten (kein
  Bearbeiten-Element).
- Given eine Anfrage an den Server, When sie einen Beitrag schreibt, Then gehört er immer dem angemeldeten Mitglied des
  Geräts — einen fremden Beitrag zu schreiben ist über die API nicht möglich (ADR-0019).
- Given ich bin Kind, When ich den Beitrag einer anderen Person löschen will, Then lehnt der Server mit 403 ab.

##### REQ-MEAL-068 Fremde Beiträge löschen (Eltern)
Als Elternteil möchte ich unpassende Beiträge anderer entfernen können, ohne ihren Text zu verändern.

**Abnahmekriterien**
- Given der Beitrag eines Kindes, When ich als Elternteil lösche und bestätige, Then ist er für alle verschwunden.
- Given der Beitrag einer anderen Person, When ich als Elternteil das Rezept ansehe, Then kann ich ihn löschen, aber
  nicht bearbeiten.

##### REQ-MEAL-069 Notizen beim Ändern und Löschen des Rezepts
Als Elternteil möchte ich, dass Notizen am Rezept hängen.

**Abnahmekriterien**
- Given ein Rezept mit Beiträgen, When ich es ändere (Name, Zutaten, Schritte), Then bleiben alle Beiträge unverändert.
- Given ein Rezept mit Beiträgen, When ich es lösche, Then sind seine Beiträge ebenfalls gelöscht; Gerichte, die daraus
  übernommen wurden, bleiben unverändert und zeigen keine Notizen mehr.
- Given ich übernehme ein Rezept in ein Gericht (REQ-MEAL-062), Then werden keine Notizen ins Gericht kopiert.

#### Rezeptbilder

##### REQ-MEAL-070 Vorschaubilder in der Rezeptauswahl
Als kochendes Kind oder Elternteil möchte ich beim „Aus Rezept wählen“ zu jedem Rezept ein kleines Bild sehen, damit
ich Gerichte schneller wiedererkenne und auswähle.

**Abnahmekriterien**
- Given Rezepte mit und ohne Bild, When ich im Gericht-Editor „Aus Rezept wählen“ öffne, Then zeigt jede Zeile links ein
  kleines quadratisches Vorschaubild bzw. den Platzhalter (REQ-MEAL-074) in gleicher Größe.
- Given die Bilder werden noch geladen, When ich die Liste öffne, Then sind Namen sofort lesbar und auswählbar; Bilder
  erscheinen nachträglich, ohne dass die Liste springt.
- Given ein Bild lässt sich nicht laden (Fehler, kein Heimnetz, nicht im Cache), Then erscheint der Platzhalter und die
  Auswahl funktioniert unverändert.

##### REQ-MEAL-071 Bilder in der Rezeptliste
Als Familienmitglied möchte ich in der Rezeptliste zu jedem Rezept ein kleines Bild sehen.

**Abnahmekriterien**
- Given die Rezeptliste (auch bei Suche), When sie angezeigt wird, Then hat jede Zeile ein Vorschaubild oder den
  Platzhalter wie in REQ-MEAL-070.

##### REQ-MEAL-072 Bild in Rezept- und Kochansicht
Als Familienmitglied möchte ich in der Rezeptansicht und beim Kochen das Bild groß sehen, damit ich weiß, wie das
Ergebnis aussehen soll.

**Abnahmekriterien**
- Given ein Rezept mit Bild, When ich die Rezeptansicht oder die Kochansicht (REQ-MEAL-063) öffne, Then steht das Bild
  oben in voller Breite (Seitenverhältnis erhalten, nicht verzerrt).
- Given ein Rezept ohne Bild, When ich es öffne, Then steht dort ein flacher Platzhalter (kein großer Leerraum).
- Given ein Gericht aus einem inzwischen gelöschten Rezept, When ich es in der Kochansicht öffne, Then gilt dasselbe wie
  bisher (kein Rezept), ohne Bild.

##### REQ-MEAL-073 Bild im Wochenplan
Als Familienmitglied möchte ich im Wochenplan neben dem Gericht ein kleines Bild sehen, damit ich auf einen Blick
erkenne, was es gibt.

**Abnahmekriterien**
- Given ein Tag mit einem Gericht, das aus einem Rezept mit Bild übernommen wurde, When ich den Wochenplan öffne, Then
  zeigt der Tag das aktuelle Rezeptbild klein neben dem Gericht.
- Given ein frei eingegebenes Gericht oder ein Rezept ohne Bild, Then zeigt der Tag den Platzhalter; ein offener Tag
  zeigt kein Bild.
- Given ich ersetze das Bild eines Rezepts, When der Plan neu geladen wird, Then zeigen alle Gerichte aus diesem Rezept
  das neue Bild (das Bild wird nicht ins Gericht kopiert).

##### REQ-MEAL-074 Platzhalter ohne Bild
Als Familienmitglied möchte ich, dass Rezepte ohne Bild ruhig und einheitlich aussehen.

**Abnahmekriterien**
- Given ein Rezept ohne Bild (manuell angelegt, Import ohne Bild, Nachholen gescheitert, Bild gelöscht), When es in einer
  der Ansichten aus REQ-MEAL-070–073 erscheint, Then zeigt die App ein neutrales Essens-Symbol auf einer ruhigen
  Farbfläche in der Größe des Bildes.
- Given ein Bild kann gerade nicht geladen werden, Then sieht der Platzhalter genauso aus (kein Fehlerbild).

##### REQ-MEAL-075 Bild beim Import übernehmen
Als Elternteil möchte ich, dass beim Import das Bild der Rezeptseite mitkommt.

**Abnahmekriterien**
- Given eine Rezeptseite, deren schema.org-`Recipe` ein `image` enthält (Zeichenkette, Liste von Zeichenketten oder
  `ImageObject` mit `url`), When ich sie importiere, Then zeigt der Rezept-Editor das Bild als Vorschau.
- Given die REWE-Seite `rewe.de/rezepte/spaghetti-lauch-carbonara-mit-ohne-speck/`, When ich sie importiere, Then zeigt
  der Editor das Gerichtsfoto.
- Given die Vorschau, When ich „Bild entfernen“ wähle oder ein eigenes Foto setze (REQ-MEAL-076), Then wird beim
  Speichern das gewählte bzw. kein Bild übernommen.
- Given ich speichere, Then wird das Rezept angelegt und das Bild danach hochgeladen; schlägt nur der Bild-Upload fehl,
  ist das Rezept trotzdem gespeichert und ich sehe einen Hinweis, dass das Bild fehlt.
- Given die Seite hat kein Bild oder das Bild lässt sich nicht laden, When ich importiere, Then funktioniert der Import
  wie bisher, nur ohne Bild.

##### REQ-MEAL-076 Eigenes Foto setzen, ersetzen, löschen (Eltern)
Als Elternteil möchte ich ein eigenes Foto für ein Rezept aufnehmen oder aus der Galerie wählen, es ersetzen oder
löschen, damit auch selbst angelegte Rezepte ein Bild bekommen.

**Abnahmekriterien**
- Given ich bin Elternteil im Rezept-Editor, When ich „Foto aufnehmen“ oder „Foto wählen“ nutze und speichere, Then hat
  das Rezept dieses Bild (ein vorhandenes wird ersetzt).
- Given ein Rezept mit Bild, When ich „Bild löschen“ wähle und speichere, Then zeigt es den Platzhalter.
- Given ich bin Kind, Then sehe ich keine Elemente zum Setzen oder Löschen, und der Server lehnt Hochladen und Löschen
  mit 403 ab.
- Given ein Foto mit Standortdaten (EXIF), When es hochgeladen wird, Then enthält das gespeicherte Bild keine
  Metadaten mehr.

##### REQ-MEAL-077 Bildgröße und -format
Als Elternteil möchte ich, dass Bilder wenig Platz auf dem Pi und den Handys brauchen.

**Abnahmekriterien**
- Given ein Bild beliebiger Herkunft (Import, Nachholen, Kamera, Galerie), When die App es hochlädt, Then ist es ein
  JPEG mit höchstens 1024 px an der langen Kante (Seitenverhältnis erhalten) und höchstens 1 MB.
- Given ein Upload über 1 MB, leer oder kein JPEG, When er beim Server ankommt, Then lehnt der Server ihn ab
  (Validierungsfehler) und das bisherige Bild bleibt.
- Given ein Bild lässt sich in der App nicht dekodieren (kaputt, unbekanntes Format), Then wird nichts hochgeladen und
  ich erhalte einen verständlichen Hinweis.

##### REQ-MEAL-078 Bilder für bestehende Rezepte nachholen (Eltern)
Als Elternteil möchte ich für alle schon gespeicherten Rezepte ohne Bild die Bilder in einem Rutsch nachholen.

**Abnahmekriterien**
- Given ich bin Elternteil in der Rezeptliste im Heimnetz, When ich „Bilder nachholen“ starte, Then lädt die App für
  jedes Rezept **ohne Bild mit Quell-URL** nacheinander die Quellseite, liest das schema.org-`image` und lädt das Bild
  verkleinert hoch; ich sehe den Fortschritt („3 von 12“).
- Given Rezepte, die schon ein Bild haben, Then bleiben sie unverändert.
- Given ich breche ab oder verlasse die Ansicht, Then bleiben die bis dahin geholten Bilder erhalten; ein neuer Lauf
  macht mit den übrigen weiter.
- Given ich bin Kind, Then gibt es den Knopf nicht.

##### REQ-MEAL-079 Nachholen gescheitert
Als Elternteil möchte ich sehen, welche Rezepte kein Bild bekommen haben, und dort direkt ein Foto setzen können.

**Abnahmekriterien**
- Given der Lauf ist fertig, Then sehe ich „X Bilder ergänzt, Y ohne Bild“ und eine Liste der Rezepte ohne Bild mit
  Grund („keine Quelle“, „Seite nicht erreichbar“, „kein Bild gefunden“, „Bild nicht ladbar“).
- Given ein Eintrag der Liste, When ich ihn antippe, Then kann ich wie in REQ-MEAL-076 ein Foto aufnehmen oder wählen.
- Given ein gescheitertes Rezept, When ich später erneut „Bilder nachholen“ starte, Then wird es erneut versucht
  (der Server merkt sich keine Fehlversuche).

##### REQ-MEAL-080 Bilder zwischenspeichern
Als Familienmitglied möchte ich schon gesehene Bilder auch ohne Heimnetz sehen und nicht jedes Mal neu laden.

**Abnahmekriterien**
- Given ich habe ein Bild schon einmal geladen, When ich die Ansicht erneut öffne (auch ohne Heimnetz, z. B. im
  Offline-Wochenplan, REQ-MEAL-002), Then kommt es aus dem App-Cache.
- Given ein Bild wurde ersetzt, When die App den neuen Stand vom Server erhält, Then zeigt sie das neue Bild, nicht das
  alte aus dem Cache.
- Given der Cache erreicht seine Obergrenze (50 MB), Then fallen die am längsten nicht genutzten Bilder heraus.

#### Vor- und Nachspeise

##### REQ-MEAL-081 Vor- und Nachspeise eintragen
Als Elternteil oder kochendes Kind möchte ich zu einem Gericht eine Vorspeise und/oder eine Nachspeise eintragen
(„Kartoffelsuppe, danach Apfelringe“), damit der Plan das ganze Essen des Tages zeigt.

**Abnahmekriterien**
- Given der Gericht-Editor, When ich „+ Vorspeise“ oder „+ Nachspeise“ wähle, Then kann ich Name (Pflicht, 1–60 Zeichen)
  und Zutaten (optional, auch bei Kindern) eintragen und zusammen mit dem Gericht speichern.
- Given ein Tag, Then hat er höchstens eine Vorspeise und eine Nachspeise, und beide nur zusammen mit einem Hauptgericht.
- Given ein Gericht mit Vor- oder Nachspeise, When ich sie ändere oder entferne und speichere, Then bleibt das
  Hauptgericht unverändert.
- Given ein Gericht ohne Vor- und Nachspeise, Then verhält sich alles wie bisher; beides ist freiwillig.
- Given ein Gericht wird verschoben, gelöscht oder das Kochen abgesagt, Then gilt das auch für Vor- und Nachspeise.
- Given eine ältere App-Version ändert ein Gericht, Then bleiben Vor- und Nachspeise erhalten.

##### REQ-MEAL-082 Gemeinsame Freigabe
Als Elternteil möchte ich das Gericht eines Kindes mit Vor- und Nachspeise in einem Schritt prüfen.

**Abnahmekriterien**
- Given ein Kind reicht ein Gericht mit Nachspeise ein, When ich es prüfe, Then sehe ich alle Teile und gebe sie
  gemeinsam frei oder lehne sie gemeinsam ab.
- Given ein freigegebenes Kindergericht, When das Kind die Vor- oder Nachspeise ergänzt, ändert oder entfernt, Then
  wartet das ganze Gericht erneut auf Freigabe (wie REQ-MEAL-022).
- Given ein Gericht mit Vor- oder Nachspeise, When ich das Kochen bestätige (REQ-MEAL-034), Then geschieht das einmal
  für das ganze Essen, mit denselben Punkten wie bisher.

##### REQ-MEAL-083 Vor- und Nachspeise im Plan sehen
Als Familienmitglied möchte ich im Wochenplan und unter „Heute“ sehen, was es davor und danach gibt.

**Abnahmekriterien**
- Given ein Gericht mit Vor- und Nachspeise, When ich den Wochenplan oder „Heute“ öffne, Then stehen beim Hauptgericht
  „Vorspeise: …“ und „Nachspeise: …“.
- Given kein Heimnetz, When ich den gespeicherten Wochenplan öffne (REQ-MEAL-002), Then sind beide ebenfalls sichtbar.

##### REQ-MEAL-084 Vor- und Nachspeise aus Rezept
Als Elternteil oder kochendes Kind möchte ich Vor- und Nachspeise aus den Rezepten wählen und beim Kochen ansehen.

**Abnahmekriterien**
- Given eine Vor- oder Nachspeise im Editor, When ich „Aus Rezept wählen“ nutze, Then gelten die Regeln aus
  REQ-MEAL-062 nur für diesen Teil; Name, Zutaten und Portionen der anderen Teile bleiben unverändert.
- Given eine Nachspeise aus einem Rezept, When ich im Wochenplan ihr „Rezept ›“ öffne, Then sehe ich das Rezept mit den
  Mengen und Portionen der Nachspeise (REQ-MEAL-063).
- Given das Rezept wird gelöscht, Then bleiben Name und Zutaten der Vor- oder Nachspeise stehen.

##### REQ-MEAL-085 Zutaten auf der Einkaufsliste
Als Elternteil möchte ich die Zutaten von Vor- und Nachspeise auf der Einkaufsliste haben.

**Abnahmekriterien**
- Given ein freigegebenes Gericht mit Nachspeise, When ich die Einkaufsliste öffne, Then sind deren Zutaten enthalten
  und nach REQ-MEAL-040 zusammengeführt.
- Given ein Eintrag stammt aus der Nachspeise, Then nennt seine Herkunft die Nachspeise („Apfelringe (Di)“), nicht das
  Hauptgericht.

#### Rezepte ordnen und filtern

Feste Werte, keine freien Schlagworte:

| Gruppe | Werte | Regel |
|---|---|---|
| Mahlzeit | Vorspeise, Hauptspeise, Nachspeise | Pflicht, mehrere möglich |
| Hauptzutat | Fleisch, Fisch, Nudeln, Reis, Kartoffeln, Gemüse, Hülsenfrüchte, Teig/Brot | freiwillig, höchstens zwei |
| Ernährungsform (Phase 13) | vegetarisch, vegan, laktosefrei, glutenfrei | freiwillig, mehrere möglich |

##### REQ-MEAL-086 Mahlzeit und Hauptzutat am Rezept
Als Elternteil möchte ich an einem Rezept Mahlzeit und Hauptzutat festlegen, damit alle es leichter finden.

**Abnahmekriterien**
- Given der Rezept-Editor, When ich eine Suppe als „Vorspeise“ und „Hauptspeise“ markiere und speichere, Then gehört das
  Rezept zu beiden Mahlzeiten.
- Given ein neues oder importiertes Rezept, When der Editor öffnet, Then ist „Hauptspeise“ vorausgewählt; ohne Mahlzeit
  lässt sich das Rezept nicht speichern.
- Given zwei gewählte Hauptzutaten, Then kann ich keine dritte wählen; keine Hauptzutat ist erlaubt (z. B. Nachspeisen).
- Given ich bin ein Kind, When ich ein Rezept öffne, Then sehe ich die Zuordnung, kann sie aber nicht ändern (Server
  lehnt mit 403 ab).
- Given eine ältere App-Version ändert ein Rezept, Then bleibt die Zuordnung erhalten; legt sie eines an, gilt
  „Hauptspeise“ ohne Hauptzutat.

##### REQ-MEAL-087 Hauptzutat vorschlagen
Als Elternteil möchte ich einen Vorschlag für die Hauptzutat bekommen, damit ich weniger tippen muss.

**Abnahmekriterien**
- Given ein Rezept ohne Hauptzutat mit der Zutat „Spaghetti“, When ich es bearbeite oder zuordne, Then schlägt die App
  „Nudeln“ vor.
- Given ein Vorschlag, When ich ihn nicht bestätige, Then wird er nicht gespeichert.
- Given keine Zutat wird erkannt, Then gibt es keinen Vorschlag, und ich wähle selbst oder lasse das Feld leer.

##### REQ-MEAL-088 Rezepte filtern
Als Familienmitglied möchte ich die Rezeptliste nach Mahlzeit und Hauptzutat filtern, damit ich schnell etwas Passendes
finde.

**Abnahmekriterien**
- Given die Rezeptliste, Then stehen die drei Mahlzeiten als Chips über der Liste und die Hauptzutaten hinter „Filter“;
  am Knopf ist erkennbar, wie viele Filter darin aktiv sind.
- Given „Hauptspeise“ und „Nudeln“ sind gewählt, Then sehe ich nur Rezepte, auf die beides zutrifft.
- Given „Nudeln“ und „Reis“ sind gewählt, Then sehe ich Rezepte mit mindestens einer der beiden Hauptzutaten.
- Given aktive Filter und ein Suchbegriff, Then gelten beide zusammen.
- Given kein Rezept passt, Then sagt die App das und bietet „Filter zurücksetzen“ an.

##### REQ-MEAL-089 Passende Mahlzeit beim Planen
Als Elternteil oder kochendes Kind möchte ich beim Auswählen gleich die passenden Rezepte sehen.

**Abnahmekriterien**
- Given ich wähle ein Rezept für die Nachspeise, When die Rezeptauswahl öffnet, Then ist „Nachspeise“ vorausgewählt;
  entsprechend „Vorspeise“ und „Hauptspeise“ für die anderen Teile.
- Given die Vorauswahl, When ich sie abwähle, Then sehe ich alle Rezepte und kann jedes davon übernehmen.

##### REQ-MEAL-090 „Lange nicht gehabt“
Als Familienmitglied möchte ich Rezepte danach sortieren, wann es sie zuletzt gab, damit wir abwechslungsreicher essen.

**Abnahmekriterien**
- Given die Rezeptliste, When ich „Lange nicht gehabt“ wähle, Then stehen Rezepte ohne früheren Tag zuerst, danach
  die mit dem am längsten zurückliegenden Tag; bei Gleichstand nach Name. Standard bleibt die Sortierung nach Name.
- Given ein Rezept gab es zuletzt vor 5 Wochen, Then steht in seiner Zeile „zuletzt vor 5 Wochen“; ohne früheren Tag
  „noch nie gehabt“.
- Given ein freigegebenes Gericht aus diesem Rezept an einem Tag bis einschließlich heute, auch als Vor- oder Nachspeise,
  Then zählt dieser Tag; künftige, abgelehnte und wartende Gerichte zählen nicht. Eine Kochbestätigung ist nicht nötig.

##### REQ-MEAL-091 Suche in Zutaten
Als Familienmitglied möchte ich Rezepte auch über ihre Zutaten finden.

**Abnahmekriterien**
- Given ein Rezept „Carbonara“ mit der Zutat „Lauch“, When ich „lauch“ suche, Then erscheint es in der Liste.
- Given Treffer im Namen und in den Zutaten, When nach Name sortiert ist, Then stehen die Namenstreffer zuerst.

##### REQ-MEAL-092 Bestehende Rezepte zuordnen
Als Elternteil möchte ich die vorhandenen Rezepte zügig nacheinander zuordnen.

**Abnahmekriterien**
- Given die Umstellung, Then sind bestehende Rezepte „Hauptspeise“, außer sie wurden bisher nur als Vor- oder Nachspeise
  geplant; dann gilt diese Mahlzeit.
- Given Rezepte, deren Zuordnung noch kein Elternteil gespeichert hat, When ich „Rezepte zuordnen“ öffne, Then gehe ich
  sie nacheinander durch, mit Vorschlag (REQ-MEAL-087), und kann bestätigen, ändern oder überspringen.
- Given ich bestätige ein Rezept ohne Hauptzutat (z. B. eine Nachspeise), Then erscheint es dort nicht erneut.
- Given ich breche ab, Then bleibt das bereits Zugeordnete gespeichert.
- Given ich bin ein Kind, Then sehe ich „Rezepte zuordnen“ nicht.

##### REQ-MEAL-093 Ernährungsform am Rezept (Phase 13)
Als Elternteil möchte ich festhalten, ob ein Rezept vegetarisch, vegan, laktosefrei oder glutenfrei ist.

**Abnahmekriterien**
- Given der Rezept-Editor, When ich „vegan“ wähle, Then sind auch „vegetarisch“ und „laktosefrei“ gesetzt.
- Given ein Rezept mit Hauptzutat Fleisch oder Fisch, Then lassen sich „vegetarisch“ und „vegan“ nicht speichern.
- Given ein Rezept ohne Angabe zu Laktose oder Gluten, Then steht dort „nicht geprüft“ und nie „enthält …“.
- Given „laktosefrei“ und „glutenfrei“, Then schlägt die App sie nie aus den Zutaten vor.
- Given Rechte und ältere App-Versionen, Then gelten die Regeln aus REQ-MEAL-086.
- Given ein vegetarisches Rezept, When eine ältere App-Version die Hauptzutat auf Fleisch oder Fisch ändert, Then entfällt
  die Ernährungsform, und das Rezept erscheint wieder in „Rezepte zuordnen“ (ADR-0027).

##### REQ-MEAL-094 Nach Ernährungsform filtern (Phase 13)
Als Familienmitglied möchte ich nach Ernährungsform filtern, z. B. wenn Besuch kommt.

**Abnahmekriterien**
- Given „vegetarisch“ und „glutenfrei“ sind gewählt, Then sehe ich nur Rezepte, auf die beides zutrifft.
- Given der Filter „laktosefrei“ oder „glutenfrei“ ist aktiv, Then weist die Liste darauf hin, dass nicht geprüfte
  Rezepte ausgeblendet sind.

##### REQ-MEAL-095 Ernährungsform bestehender Rezepte zuordnen (Phase 13)
Als Elternteil möchte ich die Ernährungsform der vorhandenen Rezepte in „Rezepte zuordnen“ nachtragen.

**Abnahmekriterien**
- Given Rezepte, deren Ernährungsform noch kein Elternteil gespeichert hat, When ich „Rezepte zuordnen“ öffne, Then gehe ich
  auch sie durch; gespeicherte Mahlzeit und Hauptzutat sind vorausgewählt.
- Given ein schon zugeordnetes Rezept ohne Hauptzutat, Then schlägt die App dort keine Hauptzutat mehr vor.
- Given ich bestätige ein Rezept ohne Ernährungsform, Then erscheint es nicht erneut, und „nicht geprüft“ bleibt stehen.

#### Einkaufsliste

##### REQ-MEAL-040 Einkaufsliste erzeugen
Als Elternteil möchte ich eine Einkaufsliste mit den Zutaten aller freigegebenen Gerichte der Planwoche.

**Abnahmekriterien**
- Given freigegebene Gerichte, When ich die Einkaufsliste öffne, Then sind Zutaten mit gleichem Namen und gleicher
  Einheit zu einem Eintrag mit addierter Menge zusammengeführt, und je Eintrag ist sichtbar, aus welchen Gerichten er
  stammt.
- Given Zutaten ohne Menge (z. B. „Salz“) oder Freitext-Zeilen, When die Liste erzeugt wird, Then erscheinen sie einmal
  je Name, ohne Menge.
- Given gleiche Zutat mit verschiedenen Einheiten (z. B. „200 g Sahne“ und „1 Becher Sahne“), When die Liste erzeugt
  wird, Then bleiben es getrennte Einträge.
- Given ein Gericht „wartet auf Freigabe“, When ich die Liste öffne, Then sind seine Zutaten nicht enthalten.
- Given ich habe die Liste einer Woche schon einmal geladen, When ich sie erneut öffne, Then sehe ich sofort den
  zuletzt geladenen Stand samt eigener Änderungen, der im Hintergrund aktualisiert wird; ist der Server nicht
  erreichbar, bleibt er mit Fehlerhinweis und nur lesbar stehen (ADR-0018).

##### REQ-MEAL-041 Einkaufsliste bearbeiten
Als Elternteil möchte ich Einträge ergänzen und abhaken (bestellt), damit ich bei Picnic nichts vergesse.

**Abnahmekriterien**
- Given die Einkaufsliste, When ich einen freien Eintrag hinzufüge, Then erscheint er in der Liste.
- Given ein Eintrag, When ich ihn abhake, Then ist er als erledigt markiert.

#### Erinnerungen

##### REQ-MEAL-050 Erinnerung vor der Kind-Frist
Als kochendes Kind möchte ich 3 Tage, 2 Tage und 1 Tag vor meiner Frist erinnert werden, wenn ich noch nichts
eingereicht habe oder mein Gericht abgelehnt wurde und ich es noch nicht überarbeitet habe.

**Abnahmekriterien**
- Given meine Frist ist Donnerstag 16:00 und ich habe nichts eingereicht, When es Montag, Dienstag bzw. Mittwoch
  16:00 ist (72/48/24 h vor der Frist, gleiche Uhrzeit), Then erhalte ich je eine Android-Benachrichtigung der App.
- Given mein Gericht wurde abgelehnt und ich habe es nicht überarbeitet, When der Erinnerungszeitpunkt kommt, Then
  erhalte ich eine Erinnerung, das Gericht zu überarbeiten.
- Given ich habe eingereicht (wartet auf Freigabe oder freigegeben) oder abgesagt, When der Erinnerungszeitpunkt
  kommt, Then erhalte ich keine Erinnerung.
- Given ein Erinnerungszeitpunkt liegt beim Abgleich schon in der Vergangenheit, When die Erinnerungen eingeplant
  werden, Then entfällt diese Erinnerung (keine nachgeholte Benachrichtigung).
- Given mein Handy ist nicht im Heimnetz, When der Erinnerungszeitpunkt kommt, Then erhalte ich die Erinnerung
  trotzdem (lokal eingeplant).

##### REQ-MEAL-051 WhatsApp-Hinweis außer Haus
Als kochendes Kind möchte ich in der Erinnerung sehen, was ich tun soll, wenn ich nicht zu Hause bin.

**Abnahmekriterien**
- Given mein Handy erreicht das Backend nicht, When ich die Erinnerung öffne, Then sehe ich den Hinweis, Gericht und
  Zutaten per WhatsApp an die Eltern zu schicken.

##### REQ-MEAL-052 Statusänderungen melden
Als kochendes Kind möchte ich benachrichtigt werden, wenn mein Gericht freigegeben oder abgelehnt wurde.

**Abnahmekriterien**
- Given mein Gericht wurde abgelehnt, When mein Handy das nächste Mal im Heimnetz synchronisiert, Then erhalte ich
  eine Benachrichtigung mit der Begründung.
- Given mein Gericht wurde freigegeben, When mein Handy das nächste Mal im Heimnetz synchronisiert, Then erhalte ich
  eine Benachrichtigung „freigegeben“.

##### REQ-MEAL-053 Neue Einreichung an Eltern melden
Als Elternteil möchte ich benachrichtigt werden, wenn ein Kind ein Gericht eingereicht hat, damit ich es zeitnah
freigeben oder ablehnen kann.

**Abnahmekriterien**
- Given ein Kind reicht ein Gericht für die Planwoche ein, When mein Handy das nächste Mal im Heimnetz
  synchronisiert, Then erhalte ich eine Benachrichtigung mit Kind, Gericht und Tag („wartet auf Freigabe“).
- Given ein Kind ändert ein freigegebenes oder abgelehntes Gericht (erneut eingereicht), When synchronisiert wird,
  Then erhalte ich erneut eine Benachrichtigung.
- Given ein Elternteil trägt ein Gericht ein (auch stellvertretend), When synchronisiert wird, Then erhalte ich keine
  Benachrichtigung.

#### Voraussetzung aus `AUTH` (minimal, wird in `auth.prd.md` ausgearbeitet)

- **REQ-AUTH-001** Familie mit fünf Mitgliedern und Rollen *Elternteil* / *Kind*; Kinder mit Merkmal „kocht“ und
  Anwesenheitsmuster.
- **REQ-AUTH-002** Jedes Gerät ist einem Mitglied zugeordnet und angemeldet; Eltern-Aktionen sind Eltern vorbehalten.

### Core Capabilities (MoSCoW)

| Priority | Capability | Rationale |
|----------|------------|-----------|
| Must | Wochenplan Mo–So für alle (REQ-MEAL-001/002) | Ersetzt den Zettel; Vorhersehbarkeit fürs mittlere Kind |
| Must | Anwesenheitskalender + Fristen (REQ-MEAL-010–013) | Ohne ihn keine korrekten Kochtage/Fristen im 50 %-Modell |
| Must | Kindergericht einreichen, absagen + Elternfreigabe (REQ-MEAL-020–031) | Kern des Kochtag-Prozesses, Qualitätsregeln |
| Must | Elterngerichte + Wochenstatus (REQ-MEAL-032/033) | „Bereit zur Bestellung“ ist das Erfolgskriterium |
| Must | Rezeptsammlung, REWE-Import, Gericht aus Rezept (REQ-MEAL-060–062) | Kein Abtippen; richtige Mengen; Grundlage der Einkaufsliste (ADR-0012) |
| Must | Einkaufsliste mit Zusammenführung (REQ-MEAL-040/041) | Grundlage für die Picnic-Bestellung |
| Should | Rezept beim Kochen ansehen (REQ-MEAL-063) | Kinder kochen nach Rezept; Daten liegen ohnehin vor |
| Should | Rezept-Notizen: lesen, eigenen Beitrag schreiben/löschen, Eltern-Moderation (REQ-MEAL-064–069) | Erfahrungen der Familie („weniger Salz“) am Rezept festhalten, ohne das Rezept zu ändern |
| Should | Rezeptbilder in Auswahl, Liste, Rezept-/Kochansicht und Wochenplan; Import übernimmt das Bild; eigene Fotos (Eltern); Nachholen für bestehende Rezepte (REQ-MEAL-070–080, ADR-0020) | Schnelleres, ansprechenderes Auswählen, vor allem für die Kinder |
| Should | Vor- und Nachspeise als Teil des Tagesgerichts, mit Rezept und Einkaufsliste (REQ-MEAL-081–085, ADR-0025) | Der Plan zeigt das ganze Essen; Zutaten des Nachtischs werden nicht vergessen |
| Should | Rezepte ordnen: Mahlzeit und Hauptzutat, Filter, „Lange nicht gehabt“, Suche in Zutaten, Zuordnen bestehender Rezepte (REQ-MEAL-086–092, ADR-0026) | Die wachsende Sammlung bleibt übersichtlich, vor allem beim Planen |
| Could | Ernährungsform am Rezept, als Filter und in „Rezepte zuordnen“ (REQ-MEAL-093–095) | Nützlich bei Besuch und Unverträglichkeiten; erst nach Mahlzeit und Hauptzutat |
| Later | Low Carb und „wenig Zucker“ als Filter | Erst mit Nährwerten verlässlich bestimmbar |
| Won't | Freie Schlagworte, Ordner, „Clean Eating“ | Führen zu Dopplungen bzw. sind nicht klar abgrenzbar |
| Must | Erinnerungen (REQ-MEAL-050–053) | Ersetzt das Hinterherlaufen (Kinder) und das Nachfragen nach Freigaben (Eltern) |
| Later | Vorschläge der Kinder für Elterngerichte | Mitsprache — nach MVP |
| Later | Einheiten-Umrechnung auf der Einkaufsliste (g/kg, ml/l) | Erst wenn Mischungen in der Praxis stören |
| Later | Rezepte offline lesen | Gericht samt Zutaten ist schon offline sichtbar (ADR-0011) |
| Later | Notiz-Hinweis in der Rezeptauswahl (z. B. Symbol mit Anzahl) | Erst wenn Notizen beim Auswählen fehlen |
| Won't | Mehrere Bilder je Rezept, Bilder je Zubereitungsschritt, Bildbearbeitung (Zuschneiden, Filter) | Ein Bild genügt zum Wiedererkennen |
| Later | Bilder automatisch im Hintergrund nachholen | Erst wenn der Knopf vergessen wird; unsichtbare WebView im Hintergrund ist unzuverlässig |
| Won't | Antworten, Reaktionen oder Verlauf zu Notizen | Ein Beitrag je Person genügt; kein Chat im Rezept |
| Later | Automatische Qualitätsprüfung (z. B. Gemüse) | Erst wenn manuelle Freigabe Muster zeigt |
| Later | Übergabe an Picnic (Home Assistant `picnic.add_product`) | Ziel, braucht strukturierte Zutaten + Produktzuordnung |
| Later | Widget/Startbildschirm „Heute gibt es …“ | Vorhersehbarkeit fürs mittlere Kind weiter erhöhen |
| Won't | Nährwerte, Vorrat, Budget, iOS, externe Nutzer | Siehe „What We're NOT Building“ |

### MVP Scope

Alle *Must*-Anforderungen oben plus minimales `AUTH` (REQ-AUTH-001/002). Damit lässt sich eine vollständige Woche
von der Einreichung bis zur Bestellung ohne WhatsApp-Abstimmung abbilden und die Hypothese über 4 Wochen prüfen.

### User Flow

1. Eltern pflegen einmalig Mitglieder, Kochkinder und Anwesenheitsmuster.
2. Montag–Sonntag: App plant Erinnerungen je Kind 3, 2 und 1 Tag vor dessen Frist; Eltern erfahren neue Einreichungen beim nächsten Abgleich im Heimnetz.
3. Kind reicht Gericht + Zutaten (frei oder aus einem Rezept) für einen Anwesenheitstag der kommenden Woche ein (oder schickt es außer Haus per
   WhatsApp → Eltern tragen es ein).
4. Eltern geben frei oder lehnen mit Begründung ab; Kind überarbeitet.
5. Eltern belegen die übrigen Tage.
6. Wochenstatus „bereit zur Bestellung“ → Eltern bestellen anhand der Einkaufsliste bei Picnic.
7. Alle sehen den Plan der neuen Woche.

---

## Technical Approach

**Feasibility**: MITTEL — Fachlogik überschaubar; Aufwand liegt im Anwesenheitsmodell und darin, dass `AUTH` vorher
stehen muss.

**Architecture Notes**
- Eigenes Gradle-Modul `backend/meals` + Android-Feature-Modul; kennt andere Feature-Module nicht (ADR-0001).
- API zuerst in `api/openapi.yaml` (ADR-0004).
- Anwesenheit/Fristen als reine, gut testbare Domänenfunktionen (Muster + Referenzwoche + Ausnahmen → Tage/Frist),
  Zeitzone `Europe/Berlin`.
- Benachrichtigungen **lokal** in der App (WorkManager/AlarmManager), eingeplant beim Sync anhand der berechneten
  Fristen; Statusänderungen per Hintergrund-Sync im Heimnetz. Keine zweite App, kein Firebase.
- Zugriff bleibt LAN-only; Fristen sind so gelegt, dass Kinder vor der Abreise einreichen (ADR-0007).
- Zutaten seit Phase 5 strukturiert (Name, optional Menge/Einheit); Freitext bleibt als Zutat nur mit Name (ADR-0012).
- Rezept-Import in der App (Teilen-Menü → unsichtbare WebView → schema.org-`Recipe` aus JSON-LD → Editor zur Prüfung);
  das Backend lädt keine externen Seiten (ADR-0012).
- Rezeptbilder (ADR-0020): App liest `image` aus dem JSON-LD, lädt das Bild über einen eigenen HTTP-Client ohne Token,
  dekodiert, verkleinert (≤ 1024 px, JPEG, ohne Metadaten) und lädt es per `PUT …/recipes/{id}/image` hoch. Der Pi
  speichert es als BLOB in SQLite (eigene Tabelle, `ON DELETE CASCADE`) und rechnet keine Bilder um. Abruf über den
  gepinnten Client mit Token, Cache-Schlüssel ist die `imageId` (ändert sich bei jedem Ersetzen).

**Technical Risks**

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Anwesenheitsmuster/Ferien falsch berechnet → falsche Fristen | M | Reine Domänenfunktion, Unit-Tests für beide Wochentypen, Ausnahmen, Jahres-/DST-Wechsel |
| Lokale Erinnerungen werden von Android (Doze, Herstelleroptimierung) verzögert | M | Alarme mit „allow while idle“ (ADR-0013), Abgleich und Neu-Einplanung nach Neustart, auf Testgeräten der Familie prüfen |
| Kind außer Haus kann nicht einreichen | M | Frist vor Abreise (ADR-0007) + WhatsApp-Fallback mit Eltern-Eintrag |
| `AUTH` verzögert den Start | M | Minimal halten (5 feste Mitglieder, Geräte-Anmeldung) |
| Freitext-Zutaten erschweren spätere Picnic-Übergabe | M | Strukturierte Zutaten mit Phase 5 (ADR-0012) |
| REWE ändert das Seitenformat oder sperrt auch die WebView | M | Allgemeiner schema.org-Leser statt HTML-Scraping; manuelles Anlegen bleibt immer möglich |
| Zutatenzeilen falsch zerlegt (z. B. „Saft von 1 Limette“) | H | Reine Zerlege-Funktion mit Tests an echten REWE-Zeilen; Editor zur Prüfung vor dem Speichern |
| Umstellung der Zutaten bricht ältere App-Versionen | M | API additiv erweitern, `ingredients: string[]` bleibt bis zur Ablösung lesbar |
| Bild-CDN der Quelle sperrt App-Downloads (wie die Seiten Servern) | L | Geprüft 2026-12-07: `c.rewe-static.de` liefert Bilder an einfache HTTP-Clients (200, JPEG); sonst bleibt der Platzhalter + eigenes Foto |
| Große Bilder sprengen Speicher (Handy beim Dekodieren, Pi-Heap 256 MB) | M | App dekodiert mit Unterabtastung, Download-Grenze; Server liest höchstens 1 MB, keine Bildverarbeitung auf dem Pi |
| Viele Bildabrufe auf einmal reißen das Rate-Limit (120/min je Gerät) | M | Versionierte Bilder (`imageId`) mit langem `Cache-Control`; eigenes, höheres Limit für Bildabrufe (ADR-0020) |
| Token gelangt an fremde Bildserver | L | Getrennter HTTP-Client ohne Auth-Interceptor für externe Downloads; Test sichert ab |

---

## Implementation Phases

<!--
  STATUS: pending | in-progress | complete
  PARALLEL: phases that can run concurrently (e.g., "with 3" or "-")
  DEPENDS: phases that must complete first (e.g., "1, 2" or "-")
  PRP: link to generated plan file once created
-->

| # | Phase | Description | Status | Parallel | Depends | PRP Plan |
|---|-------|-------------|--------|----------|---------|----------|
| 1 | Fundament & AUTH | Gradle-Gerüst, `core`, Mitglieder/Rollen, Geräte-Anmeldung, CI — aufgeteilt in 1a Backend/CI/Deploy und 1b Android | complete | - | - | 1a: `.claude/PRPs/plans/completed/fundament-auth-backend.plan.md` (umgesetzt, Report: `.claude/PRPs/reports/fundament-auth-backend-report.md`); 1b: `.claude/PRPs/plans/completed/fundament-auth-android.plan.md` (umgesetzt, Report: `.claude/PRPs/reports/fundament-auth-android-report.md`; Geräte-Abnahme 2026-10-17 auf Elternhandy und einem Testhandy; Kopplung der übrigen Familienhandys folgt im Betrieb) |
| 2 | Anwesenheit & Fristen | Muster, Ausnahmen, Fristberechnung (REQ-MEAL-010–013) — aufgeteilt in 2a Backend/API und 2b Android-Eltern-UI | complete | with 3 | 1 | 2a: `.claude/PRPs/plans/completed/anwesenheit-fristen-backend.plan.md` (Backend umgesetzt, Report: `.claude/PRPs/reports/anwesenheit-fristen-backend-report.md`); 2b: `.claude/PRPs/plans/completed/anwesenheit-fristen-android.plan.md` (umgesetzt, Report: `.claude/PRPs/reports/anwesenheit-fristen-android-report.md`; Geräte-Abnahme 2026-10-18 durch den Anwender, alle Punkte der Checkliste außer dem Offline-Test) |
| 3 | Wochenplan & Elterngerichte | Plan ansehen, Elterngerichte, Offline-Cache (REQ-MEAL-001/002/032) — aufgeteilt in 3a Backend/API und 3b App inkl. Offline-Cache | complete | with 2 | 1 | 3a: `.claude/PRPs/plans/completed/wochenplan-elterngerichte-backend.plan.md` (Backend umgesetzt, Report: `.claude/PRPs/reports/wochenplan-elterngerichte-backend-report.md`); 3b: `.claude/PRPs/plans/completed/wochenplan-elterngerichte-android.plan.md` (umgesetzt, Report: `.claude/PRPs/reports/wochenplan-elterngerichte-android-report.md`; Geräte-Abnahme 2026-10-18 durch den Anwender, alle Punkte der Checkliste) |
| 4 | Einreichung & Freigabe | Kindergericht, Absage, Freigabe, Stellvertretung, Wochenstatus (REQ-MEAL-020–031/033) — aufgeteilt in 4a Backend/API und 4b App | complete | - | 2, 3 | 4a: `.claude/PRPs/plans/completed/einreichung-freigabe-backend.plan.md` (Backend umgesetzt, Report: `.claude/PRPs/reports/einreichung-freigabe-backend-report.md`); 4b: `.claude/PRPs/plans/completed/einreichung-freigabe-android.plan.md` (umgesetzt, Report: `.claude/PRPs/reports/einreichung-freigabe-android-report.md`) |
| 5 | Rezeptsammlung | Rezepte mit strukturierten Zutaten, REWE-Import über die App, Gericht aus Rezept (REQ-MEAL-060–063, ADR-0012) — aufgeteilt in 5a Backend/API, 5b App (Rezepte, Auswahl, Ansicht) und 5c REWE-Import | complete | with 7 | 4 | 5a: `.claude/PRPs/plans/completed/rezeptsammlung-backend.plan.md` (Backend umgesetzt, Report: `.claude/PRPs/reports/rezeptsammlung-backend-report.md`); 5b: `.claude/PRPs/plans/completed/rezepte-app.plan.md` (umgesetzt, Report: `.claude/PRPs/reports/rezepte-app-report.md`); 5c: `.claude/PRPs/plans/completed/rezepte-import.plan.md` (umgesetzt und auf dem Gerät abgenommen; Report: `.claude/PRPs/reports/rezepte-import-report.md`) |
| 6 | Einkaufsliste | Zusammengeführte Zutaten, ergänzen, abhaken (REQ-MEAL-040/041) — aufgeteilt in 6a Backend/API und 6b App | complete | with 7 | 5 | 6a umgesetzt (Bericht: `.claude/PRPs/reports/einkaufsliste-backend-report.md`); 6b umgesetzt (Bericht: `.claude/PRPs/reports/einkaufsliste-app-report.md`), Geräte-Abnahme 2026-10-24 durch den Anwender |
| 7 | Erinnerungen | Lokale Erinnerungen, WhatsApp-Hinweis, Status-Sync, Freigabe-Hinweis für Eltern (REQ-MEAL-050–053) | complete | with 5, 6 | 4 | `.claude/PRPs/plans/completed/erinnerungen-app.plan.md`, Bericht: `.claude/PRPs/reports/erinnerungen-app-report.md`; Geräte-Abnahme 2026-10-24 durch den Anwender |
| 8 | Rezept-Notizen | Gemeinsamer Notizbereich je Rezept, ein Beitrag je Person, nur eigener Beitrag änderbar, Eltern-Moderation (REQ-MEAL-064–069, ADR-0019) — aufgeteilt in 8a Backend/API und 8b App | in-progress | with 9 | 5 | 8a: umgesetzt (Bericht: `.claude/PRPs/reports/rezept-notizen-backend-report.md`); 8b: umgesetzt, Geräte-Abnahme offen (Bericht: `.claude/PRPs/reports/rezept-notizen-app-report.md`) |
| 9 | Pilot | 4 Wochen Echtbetrieb, Messung der Hypothese | in-progress | with 8 | 6, 7 | kein Plan (kein Code); Start Woche ab 2026-12-07, Protokoll: `docs/04-verification/meals-pilot.md` |
| 10 | Rezeptbilder | Ein Bild je Rezept in Auswahl, Liste, Rezept-/Kochansicht und Wochenplan; Import übernimmt das Bild; eigene Fotos (Eltern); Nachholen (REQ-MEAL-070–080, ADR-0020) — aufgeteilt in 10a Backend/API, 10b App und 10c Nachholen | complete | with 9 | 5 | 10a umgesetzt (Bericht: `.claude/PRPs/reports/rezeptbilder-backend-report.md`). 10b umgesetzt (Bericht: `.claude/PRPs/reports/rezeptbilder-app-report.md`). 10c umgesetzt (Bericht: `.claude/PRPs/reports/rezeptbilder-nachholen-report.md`). Geräte-Abnahme 10b und 10c 2026-12-12 durch den Anwender. Pläne angelegt (2026-12-07), Umsetzung in dieser Reihenfolge: 10a: `.claude/PRPs/plans/completed/rezeptbilder-backend.plan.md`; 10b (nach 10a): `.claude/PRPs/plans/completed/rezeptbilder-app.plan.md`; 10c (nach 10b): `.claude/PRPs/plans/completed/rezeptbilder-nachholen.plan.md` |
| 11 | Vor- und Nachspeise | Vor-/Nachspeise als Teil des Tagesgerichts: eintragen, gemeinsam freigeben, anzeigen, aus Rezept, Einkaufsliste (REQ-MEAL-081–085, ADR-0025) — aufgeteilt in 11a Backend/API und 11b App | complete | with 9 | 5, 6 | Pläne angelegt (2026-12-28), Umsetzung in dieser Reihenfolge: 11a umgesetzt (2026-12-28): [Bericht](../../.claude/PRPs/reports/vor-nachspeise-backend-report.md), [Plan](../../.claude/PRPs/plans/completed/vor-nachspeise-backend.plan.md); 11b umgesetzt (2026-12-28), Geräte-Abnahme 2026-12-29 bestanden: [Bericht](../../.claude/PRPs/reports/vor-nachspeise-app-report.md), [Plan](../../.claude/PRPs/plans/completed/vor-nachspeise-app.plan.md) |
| 12 | Rezepte ordnen & filtern | Mahlzeit und Hauptzutat, Filter, Vorauswahl beim Planen, „Lange nicht gehabt“, Suche in Zutaten, bestehende Rezepte zuordnen (REQ-MEAL-086–092, ADR-0026) — aufgeteilt in 12a Backend/API, 12b App (Editor, Liste, Auswahl) und 12c Zuordnen | complete | with 9 | 5, 11 | Pläne angelegt (2026-12-31), Umsetzung in dieser Reihenfolge: 12a umgesetzt (2026-12-31): [Bericht](../../.claude/PRPs/reports/rezept-filter-backend-report.md), [Plan](../../.claude/PRPs/plans/completed/rezept-filter-backend.plan.md); 12b umgesetzt (2026-12-31), Geräte-Abnahme 2027-01-01 bestanden: [Bericht](../../.claude/PRPs/reports/rezept-filter-app-report.md), [Plan](../../.claude/PRPs/plans/completed/rezept-filter-app.plan.md); 12c umgesetzt (2026-12-31), Geräte-Abnahme 2027-01-01 bestanden: [Bericht](../../.claude/PRPs/reports/rezept-zuordnen-app-report.md), [Plan](../../.claude/PRPs/plans/completed/rezept-zuordnen-app.plan.md) |
| 13 | Ernährungsform | vegetarisch, vegan, laktosefrei, glutenfrei am Rezept, als Filter und in „Rezepte zuordnen“ (REQ-MEAL-093–095, ADR-0027) — aufgeteilt in 13a Backend/API und 13b App | complete | with 9 | 12 | Pläne angelegt (2027-01-01), Umsetzung in dieser Reihenfolge: 13a umgesetzt (2027-01-01, [Plan](../../.claude/PRPs/plans/completed/ernaehrungsform-backend.plan.md), [Bericht](../../.claude/PRPs/reports/ernaehrungsform-backend-report.md)); 13b umgesetzt (2027-01-01), Geräte-Abnahme 2027-01-01 bestanden ([Plan](../../.claude/PRPs/plans/completed/ernaehrungsform-app.plan.md), [Bericht](../../.claude/PRPs/reports/ernaehrungsform-app-report.md)) |

### Phase Details

**Phase 1: Fundament & AUTH**
- **Goal**: Lauffähiges Grundgerüst, in dem Mitglieder sich anmelden.
- **Scope**: Backend-/Android-Skelett, OpenAPI-Grundlage, REQ-AUTH-001/002, Deployment-Pipeline.
- **Success signal**: Fünf Geräte sind angemeldet, Rollen wirken, Image läuft auf dem Pi.

**Phase 2: Anwesenheit & Fristen**
- **Goal**: Korrekte Anwesenheitstage und Fristen je Kind.
- **Scope**: Domänenlogik + API + Eltern-UI für Muster und Ausnahmen.
- **Success signal**: Tests für beide Wochentypen und Ausnahmen grün; Eltern bestätigen die angezeigten Tage.

**Phase 3: Wochenplan & Elterngerichte**
- **Goal**: Der Zettel ist ersetzbar.
- **Scope**: Plananzeige Mo–So, Elterngerichte mit Zutaten, Offline-Lesen.
- **Success signal**: Alle sehen den Plan auf ihrem Handy.

**Phase 4: Einreichung & Freigabe**
- **Goal**: Kochtag-Prozess vollständig in der App.
- **Scope**: Einreichen/Ändern/Absagen, Freigabe/Ablehnung, Stellvertretung, Wochenstatus.
- **Success signal**: Eine Woche lässt sich bis „bereit zur Bestellung“ durchspielen.

**Phase 5: Rezeptsammlung**
- **Goal**: Lieblingsgerichte mit einem Tipper planen, mit richtigen Mengen.
- **Scope**: 5a — Rezepte (CRUD, Suche), strukturierte Zutaten inkl. Migration der Freitext-Zeilen, Gericht mit
  `recipeId`/`servings`, additive API-Erweiterung. 5b — Rezeptliste und -Editor, Rezeptauswahl im Gericht-Editor mit
  Portionen-Umrechnung, Rezeptansicht beim Kochen. 5c — Import über Teilen-Menü/Link per WebView und schema.org-Leser.
- **Success signal**: Die beiden REWE-Lieblingsrezepte (Lauch-Carbonara, Gemüse-Quesadilla) sind importiert, und ein
  Kind reicht eines davon mit umgerechneten Mengen ein.

**Phase 6: Einkaufsliste**
- **Goal**: Bestellung ohne Nachrechnen.
- **Scope**: Zusammengeführte Zutaten der freigegebenen Gerichte mit Herkunft, freie Einträge, Abhaken.
- **Success signal**: Eltern bestellen bei Picnic nur anhand der Liste.

**Phase 7: Erinnerungen**
- **Goal**: Kein Hinterherlaufen mehr.
- **Scope**: Lokale Erinnerungen 72/48/24 h vor der Kind-Frist (auch nach Ablehnung), WhatsApp-Hinweis, Benachrichtigung bei Freigabe/Ablehnung (Kind) und neuer Einreichung (Eltern) per Hintergrund-Abgleich im Heimnetz; nur App, keine API-Änderung.
- **Success signal**: Kinder erhalten Erinnerungen auch außer Haus pünktlich.

**Phase 8: Rezept-Notizen**
- **Goal**: Hinweise der Familie zu einem Rezept stehen am Rezept, für alle sichtbar.
- **Scope**: 8a — OpenAPI zuerst (Notizen im Rezept-Abruf, eigener Beitrag schreiben/löschen, fremden Beitrag löschen
  nur Eltern), Flyway-Migration `meal_recipe_notes`, Autor aus dem Geräte-Token, Integrationstests der Rechte.
  8b — Notizbereich in Rezept- und Kochansicht (`RecipeScreen`), eigenen Beitrag schreiben/ändern/löschen, Eltern
  löschen fremde Beiträge.
- **Success signal**: Ein Kind schreibt zu einem Lieblingsrezept einen Hinweis, alle sehen ihn beim nächsten Kochen;
  ein fremder Beitrag lässt sich weder in der App noch über die API ändern.

**Phase 9: Pilot**
- **Goal**: Hypothese prüfen.
- **Scope**: 4 Wochen Echtbetrieb, wöchentliche Notiz „Rückfrage ja/nein“ im
  [Pilot-Protokoll](../04-verification/meals-pilot.md). Start: Woche ab Montag, 2026-12-07, erste gezählte Bestellung
  Sonntag, 2026-12-13. Frühestes Ende nach der Bestellung am 2027-01-03.
- **Success signal**: 4 Wochen in Folge ohne Rückfrage bestellt.

**Phase 10: Rezeptbilder**
- **Goal**: Rezepte auf einen Blick wiedererkennen, vor allem beim Auswählen.
- **Scope**: 10a — OpenAPI zuerst (`imageId` additiv in `RecipeSummary`, `Recipe` und `Dish` als `recipeImageId`;
  `GET`/`PUT`/`DELETE /api/v1/meals/recipes/{recipeId}/image`, Upload/Löschen nur Eltern), Flyway-Migration
  `meal_recipe_images` (BLOB), Prüfung JPEG/≤ 1 MB, Cache-Header und eigenes Rate-Limit, Integrationstests der Rechte.
  10b — Bildanzeige mit Cache (REQ-MEAL-070–074, 080), Bild beim Import (075), eigenes Foto/ersetzen/löschen (076),
  Verkleinern vor dem Upload (077). 10c — „Bilder nachholen“ mit Fortschritt und Liste „ohne Bild“ (078/079).
- **Success signal**: Die Rezeptauswahl zeigt für die importierten REWE-Rezepte deren Fotos, für selbst angelegte ein
  Elternfoto oder den Platzhalter; ein Kind kann über die API kein Bild setzen.

**Phase 11: Vor- und Nachspeise**
- **Goal**: Der Plan bildet das ganze Essen eines Tages ab, nicht nur das Hauptgericht.
- **Scope**: 11a — OpenAPI zuerst (`courses` additiv in `Dish` und `SaveDishRequest`), Flyway-Migration mit zwei neuen
  Tabellen, Validierung, Einkaufsliste mit Herkunft je Teil, Integrationstests. 11b — Abschnitte „Vorspeise“ und
  „Nachspeise“ im Gericht-Editor (auch aus Rezept), Anzeige in Wochenplan, „Heute“ und Offline-Stand, Kochansicht mit
  den Mengen des jeweiligen Teils.
- **Success signal**: „Kartoffelsuppe, danach Apfelringe“ steht im Plan, und die Äpfel stehen auf der Einkaufsliste.

**Phase 12: Rezepte ordnen & filtern**
- **Goal**: In der wachsenden Sammlung schnell ein passendes Rezept finden, vor allem beim Planen.
- **Scope**: 12a — OpenAPI zuerst (Mahlzeit, Hauptzutat und letzter Tag additiv am Rezept bzw. in der Liste, Suche in
  Zutaten), Flyway-Migration mit Startwerten für bestehende Rezepte, Integrationstests der Rechte. 12b — Editor mit
  Vorschlag, Chips und „Filter“, Sortierung, Vorauswahl in der Rezeptauswahl. 12c — „Rezepte zuordnen“.
- **Success signal**: Bei „+ Nachspeise“ erscheinen nur Nachspeisen, und „Hauptspeise + Nudeln“ zeigt die Nudelgerichte.

**Phase 13: Ernährungsform**
- **Goal**: Rezepte für Vegetarier, Veganer und bei Unverträglichkeiten finden.
- **Scope**: 13a — OpenAPI zuerst (Ernährungsform additiv), Flyway-Migration, Regeln für „vegan“ und Fleisch/Fisch. 13b —
  Editor, Anzeige „nicht geprüft“, Filter, „Rezepte zuordnen“ für die vorhandenen Rezepte.
- **Success signal**: „vegetarisch“ zeigt nur so markierte Rezepte; Ungeprüftes wird nie als unverträglich oder
  verträglich dargestellt.

### Parallelism Notes

Phase 2 (reine Domänenlogik Anwesenheit/Fristen) und Phase 3 (Plananzeige/Elterngerichte) berühren getrennte Teile
des Moduls und können parallel laufen. Phase 6 (Einkaufsliste) braucht die strukturierten Zutaten und Portionen aus
Phase 5 und folgt ihr deshalb. Phase 7 (Erinnerungen, Android-lastig) hängt nur an Phase 4 und kann parallel zu 5 und 6
laufen — Achtung: 5b und 7 ändern beide die App; nicht gleichzeitig dieselben Dateien bearbeiten.
Phase 8 (Rezept-Notizen) baut nur auf den Rezepten aus Phase 5 auf und kann während des Pilotbetriebs (Phase 9) laufen.
8b braucht den API-Vertrag aus 8a (generierter Client); 8b kann beginnen, sobald `api/openapi.yaml` aus 8a gemergt ist.
Phase 10 (Rezeptbilder) läuft während des Pilots. 10b und 10c brauchen den API-Vertrag aus 10a. 10c nutzt den
Bild-Leser, Download und Upload aus 10b und folgt ihr deshalb; beide ändern die Rezeptliste.
Phase 11 (Vor- und Nachspeise) läuft während des Pilots. 11b braucht den API-Vertrag aus 11a.
Phase 12 (Rezepte ordnen & filtern) kann während des Pilots laufen. 12b braucht den API-Vertrag aus 12a; 12c nutzt den
Vorschlag aus 12b. Phase 13 folgt auf 12, weil sie dieselben Stellen in Editor und Filter erweitert. 13b braucht den
API-Vertrag aus 13a.

---

## Decisions Log

| Decision | Choice | Alternatives | Rationale |
|----------|--------|--------------|-----------|
| Bauen oder übernehmen | Selbst bauen | Mealie + eigene Familienlogik | Familienlogik (Rollen, Fristen, Freigabe) ist der Kern; fehlt in allen Tools |
| Erreichbarkeit unterwegs | Frist vor Abreise, LAN-only (ADR-0007) | VPN, Offline-Sync, Status quo | Kein Fernzugriff nötig, wenn Kinder vor Abreise einreichen; WhatsApp-Fallback |
| Benachrichtigungen | Lokal in der App + Sync im WLAN | ntfy (zweite App), Firebase (Google, Internet) | Fristen sind vorab bekannt; keine zusätzliche App, keine Cloud |
| Kochtage | Nur Anwesenheitstage | Frei wählbar | Kind muss zum Kochen da sein |
| Qualitätsregeln | Manuelle Elternfreigabe | Automatische Prüfung | Einfach starten, später automatisieren |
| Planwoche | Montag–Sonntag | Ab Lieferdatum | Entspricht dem Familienalltag |
| Elterngerichte | Ebenfalls bis Bestellfrist geplant | – | Einkaufsliste muss vollständig sein |
| Picnic | Später über Home Assistant | Sofort | MVP validiert erst den Prozess |
| Fristverstoß | Keine Sperre, Markierung „nach Frist“ | Sperre fürs Kind | Lieber spät als gar nicht; Eltern entscheiden |
| Fristuhrzeit | 16:00 Uhr (Bestellung und Kind) | Abend | Vor der Abreise erreichbar, Zeit für Rückfragen |
| Anwesenheit | Muster + frei eintragbare Zeiträume | Nur Einzeltage | Ferien und Sonderregeln flexibel abbildbar |
| Zutaten | Freitext | Menge/Einheit/Name | Einfach für Kinder; Struktur kommt mit Rezepten |
| Reihenfolge Rezepte/Einkaufsliste (2026-10-18) | Rezepte mit strukturierten Zutaten vor der Einkaufsliste (ADR-0012) | Einkaufsliste aus Freitext zuerst | Auswahl statt Abtippen; Liste kann Mengen zusammenführen und auf Esser umrechnen |
| Rezept-Import (2026-10-18) | In der App über WebView und schema.org-JSON-LD, mit Prüfung im Editor | Server lädt die URL; Mealie daneben | Server-Abruf wird von REWE mit 403/Captcha abgewiesen; kein zweites System |
| Rezeptrechte (2026-10-18) | Nur Eltern legen an, importieren, ändern, löschen | Alle dürfen anlegen | Eltern halten die Sammlung sauber; Kinder wählen nur aus |
| Eigenmarken beim Import (2026-10-18) | Bekannte Marken-Präfixe entfernen („REWE Bio“, „REWE Beste Wahl“, „ja!“, „REWE“) | Namen unverändert übernehmen | Allgemeine Namen lesen sich besser, lassen sich zusammenführen und später bei Picnic finden |
| Gericht aus Rezept (2026-10-18) | Kopie, umgerechnet auf Portionen | Live-Verknüpfung | Rezeptänderungen dürfen freigegebene Gerichte nicht verändern |
| Absage | Kind darf mit Freitext-Begründung absagen, ohne Elternbestätigung | Nur Eltern; Bestätigung nötig | Krankheit/Termine kommen vor; Eltern sehen Begründung |
| Notizen: Anzahl (2026-12-05) | Genau ein Beitrag je Person und Rezept | Mehrere Notizen je Person (Kommentare) | Übersichtlich (höchstens fünf Beiträge); „überschreiben“ war der Wunsch |
| Notizen: Rechte (2026-12-05) | Nur der Autor schreibt/ändert; Eltern dürfen fremde Beiträge löschen, nicht ändern (ADR-0019) | Keine Moderation; Eltern dürfen auch ändern | Autorschaft bleibt ehrlich, Unpassendes kann trotzdem weg |
| Notizen: Anzeige (2026-12-05) | Autor + Datum der letzten Änderung, max. 500 Zeichen | Nur Autor; 2000 Zeichen | Kurze Hinweise, Aktualität erkennbar |
| Notizen: Ort (2026-12-05) | Rezeptansicht und Kochansicht, dort auch schreibbar | Zusätzlich Rezeptauswahl | Beim Kochen fällt der Hinweis an; Auswahlliste bleibt schlank (Later) |
| Notizen: Offline (2026-12-05) | Wie die Rezeptansicht, kein eigener Offline-Stand | Notizen dauerhaft lokal speichern | „Rezepte offline lesen“ bleibt im Backlog; Notizen ohne Rezept wenig wert |
| Notizen: Bindung (2026-12-05) | Am Rezept, nicht ins Gericht kopiert; mit dem Rezept gelöscht | Kopie ins Gericht | Kochansicht zeigt immer den aktuellen Stand; keine verwaisten Notizen |
| Phase 8 (2026-12-05) | Rezept-Notizen als Phase 8, Pilot rückt auf Phase 9 | Notizen als Phase 9 | Vorgabe Anwender |
| Bilder: Orte (2026-12-07) | Rezeptauswahl (klein), Rezeptliste, Rezept-/Kochansicht (groß), Wochenplan | Nur Rezeptauswahl | Wiedererkennen überall, wo Rezepte und Gerichte erscheinen |
| Bilder: Rechte (2026-12-07) | Nur Eltern setzen, ersetzen, löschen; alle sehen | Auch Kinder dürfen Fotos setzen | Wie bei Rezepten (ADR-0012): Eltern halten die Sammlung sauber |
| Bilder: Platzhalter (2026-12-07) | Neutrales Essens-Symbol auf Farbfläche, gleiche Größe | Anfangsbuchstabe; nichts | Liste bleibt gleichmäßig, Fehler und fehlende Bilder sehen gleich ruhig aus |
| Bilder: Größe (2026-12-07) | Ein JPEG ≤ 1024 px, ≤ 1 MB, in der App verkleinert; kein Vorschaubild | Zusätzliches 320-px-Vorschaubild; nur 512 px | Eine Größe reicht (App-Cache skaliert), keine Bildverarbeitung auf dem Pi |
| Bilder: Herkunft (2026-12-07) | Download und Verkleinern in der App, Upload zum Pi (ADR-0020) | Pi lädt die Bild-URL | Backend lädt nie externe Inhalte (ADR-0012); die App liest die Bild-URL ohnehin aus der Seite |
| Bilder: Bindung (2026-12-07) | Am Rezept, nicht ins Gericht kopiert; mit dem Rezept gelöscht | Kopie ins Gericht | Wie Notizen (ADR-0019): immer aktuelles Bild, keine verwaisten Bilder |
| Bilder: Nachholen (2026-12-07) | Knopf für Eltern, nacheinander im Vordergrund, abbrechbar; Gescheitertes in Liste „ohne Bild“ mit direktem Foto-Setzen; kein Merken von Fehlversuchen | Automatisch im Hintergrund; je Rezept einzeln; Fehlversuche merken | Einmalige Aktion, sichtbar und zuverlässig; WebView im Hintergrund ist auf Android unzuverlässig |
| Bilder: Offline (2026-12-07) | Begrenzter Bild-Cache der App (50 MB, LRU) | Kein Cache | Offline-Wochenplan zeigt bekannte Bilder; Rezepte offline bleibt Backlog |
| Bilder: Speicherort (2026-12-07) | BLOB in SQLite, eigene Tabelle (ADR-0020) | Dateien unter `./data/recipe-images/` | Steckt in jedem DB-Backup, löscht per CASCADE mit, keine Pfad-Logik; Datenmenge klein (~8 MB) |
| Phase 10 (2026-12-07) | Rezeptbilder als Phase 10 (10a Backend/API, 10b App, 10c Nachholen) | Ohne eigenes Nachholen | Vorgabe Anwender |
| Vor-/Nachspeise: Zuordnung (2026-12-28) | Teil des Tagesgerichts: ein Koch, eine Freigabe, eine Kochbestätigung (ADR-0025) | Eigenes Gericht mit eigenem Koch und eigener Freigabe | Fristen, Kochtag-Regeln, Wochenstatus und Punkte bleiben unverändert |
| Vor-/Nachspeise: Rechte (2026-12-28) | Eltern und das kochende Kind für das eigene Gericht | Nur Eltern | Wie beim Hauptgericht; die Eltern geben alles zusammen frei |
| Vor-/Nachspeise: Inhalt (2026-12-28) | Name, Zutaten (optional) und Rezept | Nur ein Name | Zutaten landen automatisch auf der Einkaufsliste |
| Vor-/Nachspeise: Anzahl (2026-12-28, Annahme) | Höchstens eine Vorspeise und eine Nachspeise | Beliebig viele Gänge | Deckt den Wunsch ab, hält Editor und Plan übersichtlich |
| Filter: Gruppen (2026-12-31) | Mahlzeit, Hauptzutat, Ernährungsform mit festen Werten | Freie Schlagworte; Ordner | Drei verschiedene Fragen, frei kombinierbar; keine Dopplungen wie „Pasta“/„Nudeln“ |
| Filter: Anzahl (2026-12-31) | Mahlzeit Pflicht und mehrfach, Hauptzutat höchstens zwei, Ernährungsform mehrfach | Je Gruppe genau ein Wert | Suppe ist Vor- oder Hauptspeise; Hähnchen mit Reis hat zwei Hauptzutaten |
| Filter: Reihenfolge (2026-12-31) | Mahlzeit und Hauptzutat zuerst (Phase 12), Ernährungsform später (Phase 13) | Alles auf einmal | Bestehende Rezepte anfangs nur nach zwei Gruppen zuordnen |
| Filter: Unverträglichkeiten (2026-12-31) | Ohne Angabe heißt „nicht geprüft“; keine automatischen Vorschläge für laktose-/glutenfrei | Aus Zutaten ableiten | Ein falscher Vorschlag kann gesundheitlich schaden |
| Ernährungsform: bestehende Rezepte (2027-01-01) | „Rezepte zuordnen“ geht alle noch einmal durch, eigene Bestätigung (ADR-0027) | Jedes Rezept einzeln im Editor öffnen | Vorgabe Anwender; ein Durchgang statt vieler Einzelschritte |
| Filter: Verknüpfung (2026-12-31, Annahme) | Zwischen Gruppen UND; innerhalb von Mahlzeit und Hauptzutat ODER, innerhalb der Ernährungsform UND | Überall UND | „Nudeln oder Reis“ ist sinnvoll, bei der Ernährungsform müssen alle zutreffen |
| Filter: Bezeichnung (2026-12-31, Annahme) | „Nachspeise“ statt „Dessert“ | „Dessert“ | Gleiches Wort wie im Gericht-Editor und Wochenplan (Phase 11) |
| Filter: „zuletzt“ (2026-12-31, Annahme) | Letzter vergangener Tag mit freigegebenem Gericht | Nur bestätigt gekochte Gerichte | Eine Kochbestätigung gibt es nur für Kindergerichte |
| Pilotstart (2026-12-06) | Gezählt ab der Woche ab Mo 2026-12-07; Feiertagswochen zählen mit und werden vermerkt | Rückwirkend ab erster Nutzung; Feiertage ausklammern | Die App war schon im Alltag in Gebrauch, aber ohne Messung; eine klare Startlinie macht das Ergebnis belastbar |

---

## Research Summary

**Market Context**
- Mealie, Tandoor, Grocy (alle self-hosted, Docker): Wochenkalender, Rezepte, Einkaufslisten aus dem Plan; Mealie
  gilt als familientauglichste Oberfläche, Tandoor als mächtig, aber komplex; Grocy fokussiert auf Vorrat und
  Haushaltsaufgaben. Keines bildet Kinderrollen, Kochtage, Wechselmodell-Fristen oder Freigaben ab.
  ([Vergleich](https://sumguy.com/mealie-vs-tandoor-vs-grocy/),
  [Tandoor vs Grocy](https://selfhosting.sh/compare/tandoor-vs-grocy/))
- Picnic: offizielle Home-Assistant-Integration mit Aktion `picnic.add_product` (per Produkt-ID oder Name; Name
  nimmt den ersten Suchtreffer) und Warenkorb als To-do-Liste.
  ([Integration](https://home-assistant.io/integrations/picnic),
  [Aktion](https://www.home-assistant.io/actions/picnic.add_product/))

- REWE-Rezeptwelt (geprüft 2026-10-18): Rezeptseiten enthalten ein schema.org-`Recipe` als JSON-LD
  (`mainEntity` eines `Webpage`-Objekts) mit Zutaten als Zeichenketten wie „500.0 g Vollkornspaghetti“. Abruf ohne
  Browser liefert 403 mit Captcha (ADR-0012).

**Technical Context**
- Repository enthält bisher nur Dokumentation und ADRs, keinen Code; `AUTH` muss zuerst entstehen.
- Pi stellt Home Assistant, ntfy, Pi-hole bereit; App ist LAN-only (ADR-0006).

---

## Später (Backlog aus der PRD-Erarbeitung)

- Vorschläge der Kinder für Elterngerichte (Mitsprache).
- ~~Rezeptsammlung; Gericht und Zutaten aus hinterlegten Rezepten übernehmen; strukturierte Zutaten.~~ → Phase 5.
- Einheiten-Umrechnung auf der Einkaufsliste; Rezepte offline lesen.
- Notiz-Hinweis in der Rezeptauswahl (Symbol mit Anzahl der Beiträge).
- Low Carb und „wenig Zucker“ als Filter, sobald es Nährwerte je Rezept gibt.
- Rezeptbilder automatisch im Hintergrund nachholen.
- Automatische Qualitätsprüfung (z. B. „enthält Gemüse“).
- Picnic-Übergabe der Einkaufsliste über Home Assistant.
- Widget/Startbildschirm „Heute gibt es …“.
- ~~Weiteres Modul: Aufgabenplaner für Kinder (Putzen, Zimmer aufräumen, Hausaufgaben) → `TASK`.~~ → [tasks.prd.md](tasks.prd.md).

---

*Generated: 2026-10-11 — Updated: 2026-10-18 (Rezepte vor Einkaufsliste, ADR-0012); 2026-12-05 (Rezept-Notizen, Phase 8, ADR-0019); 2026-12-06 (Pilotstart); 2026-12-07 (Rezeptbilder, Phase 10, ADR-0020); 2026-12-28 (Vor- und Nachspeise, Phase 11, ADR-0025); 2026-12-31 (Rezepte ordnen & filtern, Phasen 12 und 13, ADR-0026)*
*Status: DRAFT - needs validation*
