# Freizeit & Familienkalender (Module `LEIS` und `CAL`)

## Problem Statement

Wir Eltern wissen oft nicht, worauf unsere drei Kinder (18, 16, 10) in ihrer Freizeit Lust haben. Also denken wir uns
etwas aus — und die Kinder sagen „bäh, das wollen wir nicht“. Es fehlt ein Ort, an dem alle Ideen sammeln, die Kinder
zeigen können, was ihnen gefällt, und aus dem Beliebten ein gemeinsamer Termin wird. Ohne das planen wir an den
Kindern vorbei, und gemeinsame Zeit findet seltener oder widerwilliger statt.

## Evidence

- Eltern planen Aktivitäten, die Kinder lehnen sie ab („bäh, das wollen wir nicht“) — Aussage Eltern, 2026-12-12.
- Heute gibt es kein System: weder Ideensammlung noch gemeinsamen Kalender (Aussage Eltern).
- Die Kinder sollen mitreden können; das war der Ausgangspunkt der Feature-Idee (Aussage Eltern, 2026-12-02).
- Annahme, im Testbetrieb zu prüfen: Kinder bringen von sich aus Ideen ein, wenn sie dafür keine Punkte bekommen.

## Proposed Solution

Ein Modul `leisure` bietet eine **Ideen-Pinnwand**: Alle Familienmitglieder legen Freizeitideen an — vom ganzen
Wochenende bis „mal Eis essen“. Ideen der Eltern sind sofort für alle sichtbar, Ideen der Kinder erst nach
**Freigabe durch die Eltern**. Alle können sichtbare Ideen mit einem 👍 unterstützen; die Liste sortiert sich danach, und
jeder sieht, wer was gut findet. Eltern **planen** eine Idee als Termin ein. Termine landen in einem schlanken
**Familienkalender** (eigenes Modul `calendar`), in dem Eltern auch freie Termine wie „Oma kommt“ eintragen. Nach dem
Termin entsteht ein **Tagebucheintrag** mit Bewertungen und Fotos — so sieht die Familie, was sie gemeinsam erlebt hat,
und kann Schönes wiederholen.

Gewählt statt eines reinen Kalenders, weil nicht das Finden eines Termins das Problem ist, sondern das Wissen, was die
Kinder wollen (siehe Decisions Log). Gewählt statt fertiger Familien-Apps (Cozi, FamilyWall), weil diese Kalender und
Listen bieten, aber keine Mitsprache mit Freigabe durch die Eltern und kein Selbst-Hosting.

## Key Hypothesis

Wir glauben, dass eine gemeinsame Ideen-Pinnwand mit Abstimmung das „bäh“ beendet, weil geplant wird, was die Kinder
selbst wollen.
Wir wissen, dass wir richtig liegen, wenn in **6 Wochen Testbetrieb jedes Kind mindestens eine Idee eingebracht hat**
und **mindestens 2 eingeplante Aktivitäten stattgefunden haben, bei denen alle Eingeplanten mitgemacht haben**.

## What We're NOT Building

- Punkte für Vorschläge — sonst Spam-Ideen für Punkte (Aussage Eltern).
- Planung mit anderen Familien, Großeltern oder Gästen — nur die fünf Familienmitglieder.
- Synchronisierung mit Google- oder anderen Kalendern — bewusst offen gelassen (Aussage Eltern), siehe Later.
- Wiederkehrende Termine — erst, wenn der Kalender mehr als Freizeit trägt.
- Wochenansicht mit Zeitraster — Liste und Monatsübersicht reichen für den Start.
- Chat oder Kommentare zu Ideen — die Notiz der Idee und die 👍 reichen.

## Success Metrics

| Metric | Target | How Measured |
|--------|--------|--------------|
| Kinder bringen Ideen ein | jedes Kind ≥ 1 Idee in 6 Wochen | Daten: Ideen je Autor im Zeitraum (auch abgelehnte zählen) |
| Kinder reden mit | jedes Kind hat ≥ 3 Ideen mit 👍 unterstützt | Daten: 👍 je Mitglied |
| Gemeinsame Aktivitäten | ≥ 2 stattgefundene Aktivitäten in 6 Wochen | Tagebucheinträge im Zeitraum |
| Alle machen mit | bei diesen ≥ 2 Aktivitäten waren alle Eingeplanten dabei | Tagebuch: eingeplante vs. tatsächliche Teilnehmende |
| Kein „bäh“ | Kinder bewerten stattgefundene Aktivitäten überwiegend positiv | Tagebuch: Bewertungen der Kinder |

## Open Questions

- [x] **Navigation:** Fünfter Hauptbereich „Freizeit“ (vor Ich/Familie), Kalender ab Phase 2 darin über den Umschalter
  *Ideen | Kalender*; „Heute“ zeigt nur „Als Nächstes“. Eltern sehen an „Freizeit“ die Zahl wartender Ideen →
  [ADR-0021](../02-architecture/adr/0021-leisure-main-area.md) (2026-12-12).
- [ ] **Punkte an Aktivitäten:** Eltern schreiben evtl. einen Punktepreis an eine Idee, Kinder „kaufen“ sie frei
  (Variante A) — oder gar keine Kopplung? Eltern sind noch unsicher (2026-12-12). Entscheidung vor Phase 5.
- [x] **Speicherort Tagebuch-Fotos:** Dateien `data/leisure-photos/<photoId>.jpg`, Metadaten in SQLite, höchstens
  20 Fotos je Eintrag; Fotos kommen als eigener Teil 3c nach dem Tagebuch ohne Fotos →
  [ADR-0023](../02-architecture/adr/0023-diary-photo-storage.md) (2026-12-13).
- [ ] **Wetter und Ausflugsziele:** Welcher Dienst (z. B. Open-Meteo, OpenStreetMap), welcher Standort wird übermittelt,
  ruft der Pi oder die App ab? Berührt ADR-0006/ADR-0012 → eigenes ADR in Phase 6.
- [ ] **Kalender-Sync:** Später ggf. Abo-Feed (iCal) oder Zwei-Wege-Sync — bewusst offen.

---

## Users & Context

**Primary Users**
- **Kinder (18, 16, 10):** bringen Ideen ein, unterstützen Ideen mit 👍, sehen, was geplant ist, bewerten und teilen
  Fotos im Tagebuch. Alle können lesen und haben ein eigenes Android-Handy.
- **Eltern (2):** bringen ebenfalls Ideen ein, geben Ideen der Kinder frei, planen ein, pflegen den Kalender und
  markieren Aktivitäten als erledigt.

Bei Konflikten (Kinder wollen Sichtbarkeit, Eltern wollen prüfen) gilt: Eltern geben frei, Kinder reden mit.

- **Current behavior**: Eltern überlegen sich etwas und schlagen es vor; Kinder lehnen ab. Kein gemeinsamer Kalender.
- **Trigger**: Ein freies Wochenende oder ein freier Nachmittag steht an — oder einem Kind fällt etwas ein.
- **Success state**: Eltern sehen auf einen Blick, worauf die Kinder gerade Lust haben, planen es ein, und alle machen
  gern mit.

**Job to Be Done**
Wenn ein freies Wochenende oder ein freier Nachmittag ansteht, möchte ich als Elternteil sehen, worauf die Kinder
gerade Lust haben, damit wir etwas machen, bei dem alle gern mitmachen.

**Non-Users**
Alle außer den fünf Familienmitgliedern (Freunde, Großeltern, Gäste, andere Familien).

---

## Solution Detail

### Fachliche Regeln

- **Idee:** Titel (1–40 Zeichen, Pflicht) und Symbol (Emoji, Pflicht). Optional: Notiz (≤ 500 Zeichen), Link (http/https),
  Ort *drinnen/draußen/egal*, Kosten *kostenlos/€/€€*, Dauer *1–2 Stunden/halber Tag/ganzer Tag/Wochenende*.
- **Sichtbarkeit:** Ideen von Eltern sind sofort für alle sichtbar. Ideen von Kindern sind zunächst *wartet auf
  Freigabe* und nur für die Autorin bzw. den Autor und die Eltern sichtbar. Abgelehnte Ideen sieht nur die Autorin bzw.
  der Autor (mit Begründung) und die Eltern.
- **Bearbeiten:** Ein Kind ändert seine Idee, solange sie wartet oder abgelehnt ist; eine geänderte abgelehnte Idee
  wartet erneut auf Freigabe. Freigegebene Ideen ändern nur Eltern. Eltern ändern ihre eigenen Ideen jederzeit.
- **Löschen:** Die Autorin bzw. der Autor löscht die eigene Idee, Eltern jede Idee. Eine Idee mit eingeplantem, noch
  nicht stattgefundenem Termin kann erst gelöscht werden, wenn der Termin abgesagt ist.
- **👍:** Jedes Mitglied gibt einer sichtbaren Idee höchstens ein 👍 und kann es zurücknehmen. Alle sehen, wer 👍
  gegeben hat. Die Liste sortiert nach Anzahl 👍, bei Gleichstand nach Alter (neueste zuerst).
- **Einplanen:** Nur Eltern. Ein Termin hat Startdatum, optional Enddatum (mehrtägig, z. B. Wochenende), optional
  Uhrzeit (sonst ganztägig) und Teilnehmende (Standard: alle). Eine Idee kann mehrere Termine nacheinander haben.
- **Erledigt:** Eltern markieren einen stattgefundenen Termin als erledigt und bestätigen die tatsächlichen
  Teilnehmenden. Dann entsteht ein Tagebucheintrag, und die 👍 der Idee werden zurückgesetzt — die Idee bleibt in der
  Liste, damit man sie wiederholen kann.
- **Tagebuch:** Jeder Eintrag zeigt Idee, Datum, Teilnehmende, Bewertungen und Fotos. Jedes Mitglied gibt höchstens eine
  Bewertung (😍/🙂/😐/👎) mit optionalem Satz (≤ 200 Zeichen) ab und kann sie ändern — auch wer nicht dabei war. Fotos
  fügen alle hinzu (höchstens 20 je Eintrag); löschen kann ein Foto, wer es hochgeladen hat, und Eltern.
- **Tagebucheintrag:** übernimmt beim Erledigen Titel, Symbol und Datum der Aktivität. Wird die Idee später gelöscht,
  bleibt der Eintrag (ohne „Nochmal machen“). Eltern können einen Eintrag löschen (samt Bewertungen und Fotos); der
  Termin kann dann erneut als erledigt markiert werden, die zurückgesetzten 👍 kommen nicht zurück.
- **Kalender:** Termine kommen aus zwei Quellen: eingeplante Aktivitäten (aus `leisure`) und freie Termine, die nur
  Eltern anlegen. Termine aus einer anderen Quelle werden im Kalender angezeigt, aber dort geändert, wo sie entstanden
  sind. Zeitzone `Europe/Berlin`.
- **Keine Punkte** für Ideen, 👍 oder Bewertungen.

### Anforderungen

#### Ideen & Mitreden

##### REQ-LEIS-001 Idee vorschlagen
Als Familienmitglied möchte ich eine Freizeitidee anlegen, damit die Familie sieht, worauf ich Lust habe.

**Abnahmekriterien**
- Given ich bin Elternteil, When ich „🧗 Kletterhalle“ mit Dauer „halber Tag“ anlege, Then sehen alle die Idee sofort.
- Given ich bin Kind, When ich eine Idee anlege, Then steht sie bei mir als „wartet auf Freigabe“ und ist für die
  anderen Kinder nicht sichtbar.
- Given ein Titel mit 0 oder mehr als 40 Zeichen oder ein Link ohne http/https, When ich speichere, Then wird das
  Speichern mit verständlicher Meldung abgelehnt.

##### REQ-LEIS-002 Kinder-Idee freigeben oder ablehnen
Als Elternteil möchte ich Ideen der Kinder prüfen, bevor alle sie sehen, damit Unpassendes nicht auf der Pinnwand landet.

**Abnahmekriterien**
- Given eine wartende Kinder-Idee, When ich sie freigebe, Then sehen alle sie in der Ideenliste.
- Given eine wartende Kinder-Idee, When ich sie mit „Zu teuer für dieses Jahr“ ablehne, Then sieht nur das Kind die
  Ablehnung mit Begründung, die anderen Kinder sehen die Idee nicht.
- Given ich bin Kind, When ich eine Idee freigeben will, Then wird das abgelehnt (403).
- Given ein Kind hat seine wartende Idee geändert, nachdem ich sie geladen habe, When ich den alten Stand freigebe oder
  ablehne, Then wird das abgelehnt (409) und die Idee wartet weiter, damit nichts Ungeprüftes sichtbar wird.

##### REQ-LEIS-003 Idee bearbeiten und löschen
Als Autorin bzw. Autor möchte ich meine Idee ändern oder löschen, damit sie aktuell bleibt.

**Abnahmekriterien**
- Given meine abgelehnte Kinder-Idee, When ich sie ändere, Then wartet sie erneut auf Freigabe.
- Given meine freigegebene Kinder-Idee, When ich sie ändern will, Then ist das nicht möglich; löschen geht.
- Given ich bin Elternteil, When ich eine fremde Idee ändere oder lösche, Then wird die Änderung übernommen.
- Given eine Idee mit eingeplantem, noch nicht stattgefundenem Termin, When jemand sie löschen will, Then wird das mit
  Hinweis auf den Termin abgelehnt (409).

##### REQ-LEIS-004 Ideenliste ansehen und filtern
Als Familienmitglied möchte ich alle sichtbaren Ideen sortiert nach Beliebtheit sehen und filtern, damit ich schnell
etwas Passendes finde.

**Abnahmekriterien**
- Given Ideen mit 3, 1 und 0 👍, When ich die Liste öffne, Then stehen sie in dieser Reihenfolge, mit Symbol, Titel,
  Anzahl 👍 und den Namen derer, die 👍 gegeben haben.
- Given ich filtere „drinnen“ und „kostenlos“, Then sehe ich nur Ideen mit diesen Angaben; Ideen ohne Angabe bleiben
  bei einem Filter auf diese Eigenschaft ausgeblendet.
- Given eine Idee ist eingeplant, Then zeigt die Liste den nächsten Termin an der Idee.
- Given ich bin Elternteil, Then sehe ich wartende Kinder-Ideen gesondert oben („Warten auf Freigabe“).

##### REQ-LEIS-005 Idee unterstützen
Als Familienmitglied möchte ich Ideen mit 👍 unterstützen, damit alle sehen, was mir gefällt.

**Abnahmekriterien**
- Given eine sichtbare Idee, When ich 👍 gebe, Then steigt die Zahl um 1 und mein Name erscheint; ein zweites 👍 von mir
  ist nicht möglich.
- Given ich habe 👍 gegeben, When ich es zurücknehme, Then sinkt die Zahl um 1.
- Given eine wartende oder abgelehnte Idee, When jemand 👍 geben will, Then wird das abgelehnt (409).

##### REQ-LEIS-006 Hinweise zu Ideen
Als Elternteil möchte ich erfahren, wenn eine Kinder-Idee auf Freigabe wartet, und als Kind, wie über meine Idee
entschieden wurde, damit niemand nachfragen muss.

**Abnahmekriterien**
- Given ein Kind legt eine Idee an, When das Elternhandy das nächste Mal abgleicht, Then erscheint „Ben schlägt
  🧗 Kletterhalle vor“ (Hintergrund-Abgleich wie ADR-0013).
- Given meine Idee wird freigegeben oder abgelehnt, When mein Handy abgleicht, Then erhalte ich einen Hinweis, bei
  Ablehnung mit Begründung.
- Given ein Gerät ohne gespeicherten Abgleich-Stand, Then gibt es keine Meldungen für frühere Ereignisse (ADR-0013 Nr. 5).

#### Einplanen & Kalender

##### REQ-LEIS-010 Idee einplanen
Als Elternteil möchte ich eine Idee als Termin einplanen, damit alle wissen, wann wir sie machen.

**Abnahmekriterien**
- Given eine freigegebene Idee, When ich Samstag 14:00 mit allen einplane, Then steht der Termin im Kalender und an der
  Idee.
- Given eine Idee mit Dauer „Wochenende“, When ich Sa–So ganztägig einplane, Then erscheint ein mehrtägiger Termin.
- Given ein Enddatum vor dem Startdatum, When ich speichere, Then wird das abgelehnt.
- Given ich bin Kind, When ich einplanen will, Then wird das abgelehnt (403).

##### REQ-LEIS-011 Eingeplante Aktivität ändern oder absagen
Als Elternteil möchte ich eine eingeplante Aktivität verschieben oder absagen, damit der Kalender stimmt.

**Abnahmekriterien**
- Given ein eingeplanter Termin, When ich ihn auf Sonntag verschiebe, Then zeigen Kalender und Idee den neuen Termin.
- Given ein eingeplanter Termin, When ich ihn absage, Then verschwindet er aus dem Kalender, die Idee bleibt mit ihren 👍.
- Given ein Termin wird eingeplant, verschoben oder abgesagt, When die Handys abgleichen, Then erhalten die
  Teilnehmenden einen Hinweis.

##### REQ-CAL-001 Kalender ansehen
Als Familienmitglied möchte ich die kommenden Termine sehen, damit ich weiß, was ansteht.

**Abnahmekriterien**
- Given Termine in den nächsten Wochen, When ich den Kalender öffne, Then sehe ich eine Liste der kommenden Termine
  (Datum, Uhrzeit oder „ganztägig“, Titel, Symbol, Teilnehmende).
- Given ich wechsle zur Monatsübersicht, Then sind Tage mit Terminen markiert, und ein Tipp auf den Tag zeigt seine
  Termine.
- Given ein Termin aus einer eingeplanten Aktivität, When ich ihn antippe, Then gelange ich zur Idee.

##### REQ-CAL-002 Freie Termine pflegen
Als Elternteil möchte ich eigene Termine wie „Oma kommt“ eintragen, damit der Kalender das Familienleben abbildet.

**Abnahmekriterien**
- Given ich bin Elternteil, When ich „Oma kommt“ am Freitag ganztägig anlege, Then sehen alle den Termin.
- Given ein freier Termin, When ich ihn ändere oder lösche, Then zeigen alle den neuen Stand.
- Given ich bin Kind, When ich einen Termin anlegen will, Then wird das abgelehnt (403).
- Given ein Termin aus einer eingeplanten Aktivität, When ich ihn im Kalender ändern will, Then werde ich zur Idee
  geleitet (Änderung nur an der Quelle).

##### REQ-CAL-003 Termine aus anderen Modulen
Als System möchte ich, dass Module Termine eintragen, ändern und entfernen können, ohne den Kalender zu kennen, damit
der Kalender später auch andere Termine aufnehmen kann.

**Abnahmekriterien**
- Given `leisure` plant eine Aktivität ein, verschiebt oder sagt sie ab, Then zeigt der Kalender danach den passenden
  Stand (Kopplung über `core`, ADR-0001/ADR-0016).
- Given dasselbe Ereignis wird zweimal zugestellt, Then entsteht kein doppelter Termin (idempotent).

##### REQ-CAL-004 Kalender ohne Heimnetz lesen
Als Familienmitglied möchte ich die zuletzt geladenen Termine auch unterwegs sehen, damit ich mich darauf verlassen kann.

**Abnahmekriterien**
- Given der Kalender wurde im WLAN geladen, When ich ohne Heimnetz öffne, Then sehe ich den letzten Stand mit Hinweis
  auf den Zeitpunkt (ADR-0018).

##### REQ-CAL-005 Nächster Termin auf „Heute“
Als Familienmitglied möchte ich auf „Heute“ sehen, was als Nächstes ansteht, damit ich mich darauf freuen kann.

**Abnahmekriterien**
- Given ein Termin in den nächsten 7 Tagen, When ich „Heute“ öffne, Then zeigt eine Karte „Als Nächstes: Sa 🧗 Kletterhalle“.
- Given kein Termin in den nächsten 7 Tagen, Then erscheint keine Karte.

#### Tagebuch

##### REQ-LEIS-020 Aktivität als erledigt markieren
Als Elternteil möchte ich eine stattgefundene Aktivität als erledigt markieren, damit sie ins Tagebuch kommt.

**Abnahmekriterien**
- Given ein Termin in der Vergangenheit oder heute, When ich ihn als erledigt markiere und die Teilnehmenden bestätige,
  Then entsteht ein Tagebucheintrag, und die 👍 der Idee sind zurückgesetzt.
- Given ein Termin in der Zukunft, When ich ihn als erledigt markieren will, Then wird das abgelehnt.
- Given ein Termin ist schon erledigt, When ich ihn erneut markiere, Then entsteht kein zweiter Eintrag (409).
- Given ein vergangener Termin ist noch nicht erledigt, When ich als Elternteil die offenen Termine ansehe, Then steht er
  dort — auch wenn er Wochen zurückliegt (zum Nachtragen).
- Given ein Tagebucheintrag, When ich als Elternteil ihn lösche, Then ist der Termin wieder offen; Kinder können keine
  Einträge löschen.
- Given ein erledigter Termin, When ich ihn verschieben oder absagen will, Then wird das abgelehnt (409).

##### REQ-LEIS-021 Aktivität bewerten
Als Familienmitglied möchte ich eine stattgefundene Aktivität bewerten, damit wir wissen, was gut ankam.

**Abnahmekriterien**
- Given ein Tagebucheintrag, When ich 😍 mit „Nächstes Mal länger!“ vergebe, Then sehen alle meine Bewertung mit Namen.
- Given ich habe schon bewertet, When ich erneut bewerte, Then ersetzt das meine Bewertung.
- Given ich war nicht dabei, When ich bewerte, Then ist das erlaubt.

##### REQ-LEIS-022 Fotos zum Tagebuch hinzufügen
Als Familienmitglied möchte ich Fotos zu einer Aktivität hinzufügen, damit wir uns erinnern.

**Abnahmekriterien**
- Given ein Tagebucheintrag, When ich Fotos aus Kamera oder Galerie wähle, Then werden sie in der App verkleinert,
  hochgeladen und allen angezeigt (Vorgehen wie ADR-0020, Speicherort ADR-0023).
- Given ein Eintrag hat 20 Fotos, When ich weitere hinzufügen will, Then wird das mit Hinweis abgelehnt.
- Given ein fremdes Foto, When ich als Kind löschen will, Then ist das nicht möglich; Eltern können es löschen.

##### REQ-LEIS-023 Tagebuch ansehen
Als Familienmitglied möchte ich alle gemeinsamen Aktivitäten durchblättern, damit wir sehen, was wir erlebt haben.

**Abnahmekriterien**
- Given mehrere Einträge, When ich das Tagebuch öffne, Then sehe ich sie neueste zuerst mit Titelfoto, Datum und
  Bewertungen (Titelfoto ab Teil 3c).
- Given die Idee eines Eintrags wurde gelöscht, When ich den Eintrag öffne, Then sehe ich ihn weiter, aber ohne
  „Nochmal machen“.
- Given ein Eintrag, When ich „Nochmal machen“ antippe, Then gelange ich zur Idee und kann 👍 geben bzw. (als
  Elternteil) neu einplanen.

### Core Capabilities (MoSCoW)

| Priority | Capability | Rationale |
|----------|------------|-----------|
| Must | Ideen anlegen, Freigabe der Kinder-Ideen, bearbeiten/löschen (REQ-LEIS-001–003) | Kern gegen das „bäh“: Kinder bringen selbst Ideen ein |
| Must | Ideenliste nach 👍, 👍 geben (REQ-LEIS-004/005) | Eltern sehen, worauf die Kinder Lust haben |
| Must | Einplanen, ändern, absagen (REQ-LEIS-010/011) | Aus Ideen werden gemeinsame Termine |
| Must | Kalender ansehen, freie Termine, Termine aus Modulen (REQ-CAL-001–003) | Ort für alle Termine; Wunsch der Eltern |
| Must | Tagebuch: erledigt, bewerten, ansehen (REQ-LEIS-020/021/023) | Messgröße der Hypothese; „mega Idee“ (Aussage Eltern) |
| Should | Hinweise zu Ideen und Terminen (REQ-LEIS-006, REQ-LEIS-011 Hinweis) | Kein Nachfragen; Muster vorhanden (ADR-0013) |
| Should | Fotos im Tagebuch (REQ-LEIS-022) | Erinnerung; Bildablage vorhanden (ADR-0020) |
| Should | Kalender offline, „Als Nächstes“ auf „Heute“ (REQ-CAL-004/005) | Vorfreude, unterwegs lesbar |
| Could | Punkte an Aktivitäten (Variante A: Eltern setzen Preis, Kind kauft frei) | Eltern noch unsicher; über `core` an `gamification` |
| Could | Wetter-Hinweis und Vorschläge nach Wetter | Passende Idee für drinnen/draußen; externer Dienst nötig |
| Could | Ausflugsziele in der Nähe als Ideen-Vorschläge | Inspiration; externer Dienst, Standort |
| Later | Kalender-Sync (iCal-Abo oder Zwei-Wege) | Bewusst offen (Aussage Eltern) |
| Later | Wiederkehrende Termine, Wochenansicht mit Zeitraster, Kinder legen Termine an | Erst wenn der Kalender mehr als Freizeit trägt |
| Later | Ideen archivieren / „Top 3 dieser Woche“ | Gegen Ideenfriedhof, erst wenn die Liste lang wird |
| Won't | Punkte für Vorschläge, Gäste/andere Familien, Chat zu Ideen | Siehe „What We're NOT Building“ |

### MVP Scope

Alle *Must*-Anforderungen: Ideen mit Freigabe und 👍 (Phase 1), Einplanen mit Kalender (Phase 2) und Tagebuch ohne Fotos
(Phase 3). Damit lässt sich die Hypothese im Testbetrieb über 6 Wochen messen. Phase 1 allein ist schon nutzbar und
zeigt früh, ob die Kinder Ideen einbringen.

### User Flow

1. Ein Kind legt „🧗 Kletterhalle“ an → die Eltern erhalten einen Hinweis.
2. Ein Elternteil gibt frei → alle sehen die Idee; Geschwister geben 👍.
3. Eltern sehen oben in der Liste, was am beliebtesten ist, und planen es für Samstag ein → Termin im Kalender, Hinweis an
   die Teilnehmenden, „Als Nächstes“ auf „Heute“.
4. Nach dem Ausflug markiert ein Elternteil ihn als erledigt → Tagebucheintrag; alle bewerten und laden Fotos hoch.
5. Später: „Nochmal machen“ aus dem Tagebuch.

---

## Technical Approach

**Feasibility**: HOCH — Rollen, Freigabe-Muster, Outbox-Ereignisse, Hintergrund-Hinweise und Bildablage existieren;
neu sind Datums-/Zeitlogik für Termine und die Kalenderansicht.

**Architecture Notes**
- Zwei neue Feature-Module: `backend/leisure` + `android/feature/leisure` und `backend/calendar` +
  `android/feature/calendar`; sie kennen sich nicht (ADR-0001). API zuerst in `api/openapi.yaml` (ADR-0004).
- **Kopplung Freizeit → Kalender** über Domänenereignisse in `core` (ADR-0016): `leisure` schreibt
  quellen-neutrale Ereignisse `schedule.entry.published.v1` / `schedule.entry.withdrawn.v1` in derselben Transaktion;
  `calendar` abonniert und pflegt Termine mit Quellverweis (`source = leisure`, `sourceId`), idempotent. Der Kalender
  kennt nur „Termin mit Quelle und Rücksprung-Ziel“ → [ADR-0022](../02-architecture/adr/0022-calendar-module-entry-sources.md).
- Freigabe und Ablehnung mit Begründung nach dem Muster von Aufgaben-Abnahme und Belohnungs-Einlösung.
- Hinweise per Hintergrund-Abgleich (ADR-0013), Basislinie ohne Altmeldungen.
- Tagebuch-Fotos: Verkleinern in der App wie Rezeptbilder (ADR-0020), aber als Dateien neben der Datenbank statt als BLOB,
  weil die Datenmenge über die Jahre deutlich größer wird ([ADR-0023](../02-architecture/adr/0023-diary-photo-storage.md)).
- Navigation: fünfter Hauptbereich „Freizeit“, Kalender darin (ADR-0021, ergänzt ADR-0014).
- Datum/Zeit: `java.time` mit `Europe/Berlin`; ganztägige und mehrtägige Termine als Datumswerte, Uhrzeit optional.
- Wetter/Ausflugsziele: Backend lädt bisher keine externen Inhalte (ADR-0012); Lösung per ADR in Phase 6.

**Technical Risks**

| Risk | Likelihood | Mitigation |
|------|------------|------------|
| Kalenderansicht in Compose aufwendig | M | Start mit Terminliste und einfacher Monatsübersicht; kein Zeitraster |
| Termine im Kalender und an der Idee laufen auseinander | M | Eine Quelle (`leisure`), Kalender nur über Ereignisse; idempotente Abonnenten, Tests für Doppelzustellung |
| Mehrtägige/ganztägige Termine, Sommerzeit | M | Reine Domänenfunktionen mit Tests für Monatsgrenzen, Jahreswechsel, DST |
| Fotos füllen Speicher auf dem Pi / sprengen den Heap | M | Verkleinern in der App, Höchstzahl je Eintrag, Speicherort-ADR, Streaming statt Laden in den Heap |
| Ideenfriedhof: viele Ideen, wenig umgesetzt | M | Sortierung nach 👍, Zurücksetzen nach Erledigt; Later: Archiv/„Top 3“ |
| Kinder bringen ohne Punkte keine Ideen ein | M | Hypothese misst genau das; Hinweise bei Freigabe als Rückmeldung |
| Fünfter Hauptbereich überlädt die Leiste | L | ADR-0021: Ein-Wort-Labels, Abnahme auf den Testhandys |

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
| 1 | Ideen & Mitreden | Ideen anlegen, Freigabe, bearbeiten/löschen, Liste mit 👍, Hinweise (REQ-LEIS-001–006), Navigations-ADR — aufgeteilt in 1a Backend/API und 1b App | complete | - | - | 1a umgesetzt: `.claude/PRPs/plans/completed/freizeit-ideen-backend.plan.md`, Bericht `.claude/PRPs/reports/freizeit-ideen-backend-report.md`; 1b umgesetzt: `.claude/PRPs/plans/completed/freizeit-ideen-app.plan.md`, Bericht `.claude/PRPs/reports/freizeit-ideen-app-report.md` (abgenommen 2026-12-12); ADR-0021 (Navigation) |
| 2 | Kalender & Einplanen | Modul `calendar`, freie Termine, Termine aus `leisure` über Ereignisse, Einplanen/Ändern/Absagen, Offline, „Als Nächstes“ (REQ-LEIS-010/011, REQ-CAL-001–005), ADR Terminquellen — aufgeteilt in 2a Backend/API und 2b App | complete | - | 1 | 2a umgesetzt: `.claude/PRPs/plans/completed/kalender-einplanen-backend.plan.md`, Bericht `.claude/PRPs/reports/kalender-einplanen-backend-report.md`; [ADR-0022](../02-architecture/adr/0022-calendar-module-entry-sources.md) (Terminquellen); 2b umgesetzt: `.claude/PRPs/plans/completed/kalender-einplanen-app.plan.md`, Bericht `.claude/PRPs/reports/kalender-einplanen-app-report.md`; Geräte-Abnahme 2026-12-13 |
| 3 | Tagebuch | Erledigt markieren, Bewerten, Tagebuch ansehen, Fotos (REQ-LEIS-020–023), ADR Foto-Speicher — aufgeteilt in 3a Backend/API, 3b App (beide ohne Fotos) und 3c Fotos (Backend + App) | in-progress | with 4 | 2 | 3a umgesetzt: `.claude/PRPs/plans/completed/tagebuch-backend.plan.md`, Bericht `.claude/PRPs/reports/tagebuch-backend-report.md`; 3b umgesetzt: `.claude/PRPs/plans/completed/tagebuch-app.plan.md`, Bericht `.claude/PRPs/reports/tagebuch-app-report.md` (Geräte-Abnahme 2026-12-13); [ADR-0023](../02-architecture/adr/0023-diary-photo-storage.md) (Foto-Speicher) |
| 4 | Testbetrieb | 6 Wochen Echtbetrieb, Messung der Hypothese | pending | with 3 | 2 | kein Plan (kein Code) |
| 5 | Punkte an Aktivitäten | Variante A oder Verzicht — erst nach Entscheidung der Eltern; Kopplung an `gamification` über `core` | pending | with 6 | 4 | - |
| 6 | Wetter & Ausflugsziele | Wetter-Hinweis, Vorschläge nach Wetter, Ausflugsziele in der Nähe; ADR externe Dienste | pending | with 5 | 3 | - |

### Phase Details

**Phase 1: Ideen & Mitreden**
- **Goal**: Kinder bringen Ideen ein, Eltern sehen, was beliebt ist.
- **Scope**: Modul `leisure` (Backend + App), Ideen-CRUD mit Rollenrechten, Freigabe/Ablehnung, 👍, Filter, Hinweise;
  ADR zum Einstieg in der Navigation.
- **Success signal**: Auf den Testhandys legt ein Kind eine Idee an, ein Elternteil gibt sie frei, die anderen sehen sie
  und geben 👍.

**Phase 2: Kalender & Einplanen**
- **Goal**: Aus beliebten Ideen werden Termine, die alle sehen.
- **Scope**: Modul `calendar` (Backend + App) mit Terminliste und Monatsübersicht, freie Termine (Eltern), Ereignisse
  `leisure → calendar`, Einplanen/Verschieben/Absagen, Offline-Stand, Karte auf „Heute“.
- **Success signal**: Eine eingeplante Idee erscheint bei allen im Kalender; Verschieben und Absagen wirken überall.

**Phase 3: Tagebuch**
- **Goal**: Gemeinsames Erleben wird festgehalten und messbar.
- **Scope**: Erledigt mit Teilnehmenden, 👍-Zurücksetzen, Bewertungen, Tagebuchansicht (3a Backend/API, 3b App);
  Fotos als eigener Teil 3c (Backend + App) nach ADR-0023.
- **Success signal**: Nach einem echten Ausflug haben alle bewertet und Fotos hochgeladen.

**Phase 4: Testbetrieb**
- **Goal**: Hypothese prüfen.
- **Scope**: 6 Wochen Nutzung, Auswertung der Success Metrics in `docs/04-verification/`.
- **Success signal**: Kennzahlen erhoben, Entscheidung über Phase 5/6.

**Phase 5: Punkte an Aktivitäten**
- **Goal**: Optional Gamification mit Freizeit verbinden.
- **Scope**: Abhängig von der Entscheidung (Open Questions); kein Code vor der Entscheidung.
- **Success signal**: Entscheidung dokumentiert; ggf. ein Kind hat eine Aktivität mit Punkten freigekauft.

**Phase 6: Wetter & Ausflugsziele**
- **Goal**: Leichter passende Ideen finden.
- **Scope**: ADR externe Dienste/Standort, Wetter-Hinweis an Terminen und Filter, Vorschläge aus der Umgebung als Ideen.
- **Success signal**: Am Regentag zeigt die App passende Drinnen-Ideen.

### Parallelism Notes

Phasen 1 → 2 → 3 bauen aufeinander auf (Einplanen braucht Ideen, Tagebuch braucht Termine). Der Testbetrieb (4) kann
nach Phase 2 starten und parallel zu Phase 3 laufen; Tagebucheinträge werden dann ab Phase 3 erfasst, frühere
Aktivitäten trägt ein Elternteil nach. Phasen 5 und 6 sind voneinander unabhängig.

---

## Decisions Log

| Decision | Choice | Alternatives | Rationale |
|----------|--------|--------------|-----------|
| PRD-Zuschnitt (2026-12-12) | Ein PRD „Freizeit“, Kalender als Phase 2 | Eigenes Kalender-PRD zuerst | Problem ist „was wollen die Kinder“, nicht Terminfindung; Kalender hätte allein kein belegtes Problem |
| Kalender als Modul (2026-12-12) | Eigenes Modul `calendar`, Termine aus anderen Modulen über `core` | Termine nur innerhalb von `leisure` | Später auch andere Termine; Module kennen sich nicht (ADR-0001) |
| Wer schlägt vor (2026-12-12) | Alle Familienmitglieder, auch Eltern | Nur Kinder | Aussage Eltern |
| Freigabe (2026-12-12) | Kinder-Ideen erst nach Elternfreigabe sichtbar; Eltern-Ideen sofort | Alles sofort sichtbar | Aussage Eltern; Muster wie Kindergerichte |
| Punkte für Vorschläge (2026-12-12) | Keine | Punkte je Idee | Aussage Eltern; vermeidet Spam-Ideen |
| Punkte an Aktivitäten (2026-12-12) | Offen, als Could (Phase 5) | Sofort Variante A | Eltern unsicher |
| Mitreden (2026-12-12) | Ein 👍 je Person, Namen sichtbar | Ranking, anonyme Stimmen | Einfach; Eltern wollen sehen, wer was will |
| Angaben einer Idee (2026-12-12) | Titel + Symbol Pflicht; Notiz, Link, drinnen/draußen, Kosten, Dauer optional | Mehr Pflichtfelder | Schnell anlegbar, trotzdem filterbar |
| Kalenderinhalt (2026-12-12) | Eingeplante Aktivitäten + freie Termine (nur Eltern) | Nur Aktivitäten; Kinder legen auch an | Kalender sonst leer; Kinder-Termine später |
| Nach dem Termin (2026-12-12) | Idee bleibt, 👍 zurückgesetzt, Tagebucheintrag | Idee archivieren; 👍 behalten | Wiederholbar, ohne dass Erledigtes ewig oben steht |
| Tagebuch (2026-12-12) | Must, mit Bewertung und Fotos | Later | Aussage Eltern („mega“) und Messgröße der Hypothese |
| Wetter/Ausflugsziele (2026-12-12) | Could, Phase 6 mit ADR | Sofort; gar nicht | Eltern finden es gut; braucht Klärung externer Dienste |
| Kalender-Sync (2026-12-12) | Offen (Later) | Sofort iCal | Aussage Eltern |
| Navigation (2026-12-12) | Fünfter Hauptbereich „Freizeit“, Kalender darin (Umschalter), Zahl wartender Ideen für Eltern | Einstieg über „Heute“; Kalender auf „Heute“ | Kinder sollen Ideen ohne Umweg einbringen; Ideen und Termine an einem Ort (ADR-0021) |
| Filter „egal“ (2026-12-12) | Ort „egal“ erscheint bei Filter drinnen und draußen | Nur exakte Treffer | „egal“ heißt „geht beides“ (Plan 1b) |
| Terminquellen (2026-12-12) | Aktivität gehört `leisure`, Kalender hält Kopie über quellen-neutrale `schedule.entry.*`-Ereignisse | Modul-spezifische Ereignisse; Kalender besitzt alle Termine | Neue Quellen ohne Änderung an `calendar` (ADR-0022) |
| Uhrzeit (2026-12-12) | Startzeit optional, Endzeit optional (nur mit Startzeit); ohne Startzeit ganztägig | Nur Startzeit | Aussage Eltern (Plan 2a) |
| Einplanen in der Vergangenheit (2026-12-12) | Erlaubt | Nur heute/Zukunft | Frühere Aktivitäten nachtragen (Phase 3/4); Aussage Eltern |
| Mehrere Termine je Idee (2026-12-12) | Beliebig viele kommende Termine | Höchstens einer offen | Aussage Eltern |
| Freier Termin (2026-12-12) | Titel, Datum/Uhrzeit, Symbol optional (📅), Teilnehmende (Standard alle), Notiz optional | Nur Titel + Symbol | Aussage Eltern |
| Tagebuch-Fotos (2026-12-13) | Eigener Teil 3c, Dateien unter `data/leisure-photos/`, höchstens 20 je Eintrag | Gleich in 3a/3b; BLOB in SQLite (ADR-0020); 10 oder 30 Fotos | MVP ohne Fotos; Fotos wachsen jährlich und blähen sonst DB und Migrations-Kopien auf (ADR-0023); Aussage Eltern |
| Wer bewertet (2026-12-13) | Alle Mitglieder, auch wer nicht dabei war | Nur Teilnehmende | Fachliche Regel des PRD; „will nicht nochmal“ ist auch eine Rückmeldung |
| Idee gelöscht (2026-12-13) | Tagebucheintrag bleibt (Titel/Symbol/Datum kopiert), ohne „Nochmal machen“ | Idee mit Eintrag nicht löschbar; Eintrag mitlöschen | Erinnerungen verschwinden nicht, wenn ein Kind seine Ideen aufräumt |
| Erledigt zurücknehmen (2026-12-13) | Eltern löschen den Tagebucheintrag, der Termin ist wieder offen | Kein Löschen | Falsch markierte Termine korrigierbar; 👍 bleiben zurückgesetzt |
| Hypothese (2026-12-12) | 6 Wochen, jedes Kind ≥ 1 Idee, ≥ 2 Aktivitäten mit allen | 4 Wochen | Freizeitaktivitäten sind seltener als Mahlzeiten |

---

## Research Summary

**Market Context** (aus Produktkenntnis, nicht gesondert recherchiert)
- Familien-Apps (Cozi, FamilyWall, Maple): stark bei gemeinsamem Kalender, Listen und Aufgaben; eine Ideensammlung mit
  Mitsprache der Kinder und Freigabe durch die Eltern bieten sie nicht. Alle sind Cloud-Dienste.
- Gruppen-Reiseplaner (z. B. Wanderlog, Troupe): Muster „jeder trägt Ideen ein → alle stimmen ab → daraus wird der
  Plan“ — Vorbild für Idee → 👍 → Einplanen.
- Bucket-List-Apps: Archiv des Erledigten mit Fotos motiviert — Vorbild fürs Tagebuch. Typisches Problem: Ideenlisten
  werden zum Friedhof; Gegenmittel sind Fokus (Sortierung, Top-N) und Zurücksetzen nach dem Erledigen.

**Technical Context**
- Rollen Elternteil/Kind: REQ-AUTH-001.
- Freigabe mit Begründung: Aufgaben-Abnahme (`tasks`), Belohnungs-Einlösung REQ-GAME-042/043.
- Domänenereignisse über Outbox in `core`: ADR-0016 (mindestens einmal, idempotente Abonnenten).
- Hintergrund-Hinweise: ADR-0013. Offline-Stand: ADR-0018. Bilder: ADR-0020. Navigation: ADR-0014 (max. fünf Bereiche), ADR-0021 (Freizeit als fünfter Bereich).
- Backend-Module bisher: `core`, `tasks`, `gamification`, `meals`; App-Features: `auth`, `tasks`, `gamification`, `meals`.

---

## Später (Backlog aus der PRD-Erarbeitung)

- Kalender-Sync mit Google o. Ä. (iCal-Abo oder Zwei-Wege).
- Wiederkehrende Termine; Wochenansicht mit Zeitraster; Kinder tragen eigene Termine ein.
- Andere Module tragen Termine ein (z. B. Kochtage aus `meals`, Fälligkeiten aus `tasks`).
- Ideen archivieren, „Top 3 dieser Woche“, Erinnerung an lange nicht genutzte Lieblingsideen.
- Termine auf dem Infoboard (`BOARD`).

---

*Generated: 2026-12-12*
*Status: DRAFT - needs validation*
