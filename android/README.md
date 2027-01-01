# android

Android-App: Kotlin, Jetpack Compose, Clean Architecture. Entscheidungen: [ADR-0002](../docs/02-architecture/adr/0002-kotlin-stack.md),
[ADR-0009](../docs/02-architecture/adr/0009-android-app-architecture.md).

## Module

`app` · `core:api` (aus `api/openapi.yaml` generierter Retrofit-Client) · `core:data` (Netzwerk, Session, Fehlerabbildung) ·
`core:ui` (Theme, Bausteine) · `core:testing` (Test-Helfer) · `feature:auth` (Einrichten, Koppeln, Familie verwalten) · `feature:meals` (Anwesenheit & Fristen, Essensplan – offline lesbar, Einreichen, Freigeben, Absagen, Wochenstatus, Rezepte – Liste, Ansicht, Editor, Gericht aus Rezept) · `feature:tasks` (Aufgaben-Board) · `feature:gamification` (Punkte, Belohnungen, Avatare) · `feature:leisure` (Freizeit-Ideen, Einplanen) · `feature:calendar` (Familienkalender).

## Voraussetzungen

- JDK 21, Android SDK (Plattform 37, Build-Tools) — Android Studio richtet beides ein.
- `android/local.properties` (git-ignoriert):

```properties
sdk.dir=/Users/<du>/Library/Android/sdk
# optional: anderer Server (Default https://planner.home.arpa:8095/), Debug erlaubt Klartext nur für 10.0.2.2/localhost
fp.serverUrl=http://localhost:8095/
# optional: Release signieren (sonst bleibt die Release-APK unsigniert)
fp.signing.storeFile=/pfad/zum/release.jks
fp.signing.storePassword=…
fp.signing.keyAlias=…
fp.signing.keyPassword=…
```

## Befehle

```bash
./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug   # wie die CI
./gradlew assembleRelease                                                            # minifizierte Release-APK
```

## Gegen ein lokales Backend (Emulator)

```bash
cd backend && FP_SETUP_TOKEN=<16+ Zeichen> FP_DB_PATH=/tmp/fp-test.db FP_TLS_ENABLED=false ./gradlew :app:run
adb reverse tcp:8095 tcp:8095       # Emulator -> Host (alternativ 10.0.2.2, falls das Netz des Emulators es zulässt)
# in local.properties: fp.serverUrl=http://localhost:8095/
cd android && ./gradlew :app:installDebug
```

## Zertifikat

Die App vertraut für `planner.home.arpa` **nur** dem Zertifikat in `app/src/main/res/raw/planner_cert.crt` (öffentlicher Teil,
kein Geheimnis). Wechsel: neue `planner.crt` vom Pi dorthin kopieren (PEM, ohne `PRIVATE KEY`) und die App neu bauen/installieren.
Der Hostname muss in der Server-URL stehen (Zugriff per IP wird nicht gepinnt). Android „Privates DNS“ auf „Automatisch“ lassen,
damit Pi-hole den Namen auflöst.

## Release installieren

```bash
./gradlew assembleRelease          # mit fp.signing.* in local.properties
adb install -r app/build/outputs/apk/release/app-release.apk
```

Updates nur mit derselben Signatur; der Signatur-Keystore bleibt lokal (`*.jks` ist ignoriert).

## Abnahme-Checkliste Phase 1b (manuell, echte Geräte)

Abgenommen am 2026-10-18; der Offline-Punkt wurde mit Phase 3b nachgeholt.

- [x] Release-APK auf dem Elternhandy installieren, „Familie einrichten“ mit dem Setup-Token
- [x] Mitglieder anlegen, Kopplungscode je Kind erzeugen, Codes auf den Handys einlösen (alle fünf gekoppelt)
- [x] Kinder sehen „Hallo <Name>“ und keine „Familie verwalten“-Schaltfläche
- [x] Gerät entfernen → die App dieses Geräts zeigt beim nächsten Aufruf „abgemeldet“
- [ ] Außerhalb des WLANs: App startet, zeigt den angemeldeten Nutzer und „offline“
- [x] Gegenprobe Pinning: Server mit anderem Zertifikat → „Sichere Verbindung fehlgeschlagen“

## Abnahme-Checkliste Phase 2b (manuell, echte Geräte gegen den Pi)

Abgenommen am 2026-10-18; der Offline-Punkt wurde mit Phase 3b nachgeholt.

- [x] Release-APK 0.2.0 (gleiche Signatur) per `adb install -r` auf Elternhandy und einem Kinderhandy aktualisieren; Kopplung bleibt erhalten
- [x] Eltern: für jedes Kind „kocht“ und Muster setzen (Wechselmodell A = Di–Do, B = Di–So, „Diese Woche ist A/B“ nach echter Lage)
- [x] Wochenübersicht der aktuellen und der folgenden 3 Planwochen: Eltern bestätigen die Anwesenheitstage gegen ihren echten Kalender
- [x] Kind-Fristen: in A-Woche Donnerstag 16:00, in B-Woche = Bestellfrist; dauerhaft anwesendes Kind = Bestellfrist
- [x] Ausnahme (z. B. Ferien) anlegen → Tage in der Übersicht markiert, Frist ändert sich; zweite überlappende Ausnahme → Meldung „Zeitraum überschneidet sich …“; Ausnahme löschen → Muster gilt wieder
- [x] Fristen ändern → „Vorgemerkt ab Planwoche …“ sichtbar, die nächste Planwoche zeigt noch die alte Bestellfrist; danach wieder auf So 16:00 zurückstellen
- [x] Kinderhandy: Wochenübersicht sichtbar, keine „Anwesenheit verwalten“-Schaltfläche
- [x] WLAN aus: Übersicht zeigt „Server nicht erreichbar. Bist du im Heim-WLAN?“, nach WLAN an + Pull-to-Refresh wieder Daten

## Abnahme-Checkliste Phase 3b (manuell, echte Geräte gegen den Pi)

Abgenommen am 2026-10-18 durch den Anwender, alle Punkte.

- [x] Release-APK 0.3.0 (gleiche Signatur) per `adb install -r` auf Elternhandy und einem Kinderhandy; Kopplung bleibt erhalten
- [x] Home zeigt „Essensplan“ und „Anwesenheit & Fristen“
- [x] Eltern: für die kommende Woche an mehreren Tagen Gerichte mit/ohne Zutaten anlegen, eines ändern, eines auf einen anderen Tag verschieben, eines löschen
- [x] Belegter Tag ist im Editor nicht wählbar; zweites Elternhandy legt zeitgleich am selben Tag an → Meldung „An diesem Tag ist schon ein Gericht geplant“
- [x] Kinderhandy: Plan dieser Woche mit Gericht und Koch/Köchin je Tag, offene Tage „noch offen“, „Heute“ markiert; am Sonntag mit › zur kommenden Woche; keine Bearbeitung möglich
- [x] Kinderhandy im WLAN öffnen, dann WLAN aus (mobile Daten an): Plan dieser **und** der nächsten Woche mit „Offline – Stand: …“ sichtbar
- [x] Elternhandy offline: Plan lesbar, Hinweis „Bearbeiten ist nur im Heim-WLAN möglich.“
- [x] Zurück im WLAN + Pull-to-Refresh: Hinweis verschwindet, aktueller Stand
- [x] Nachtrag 2b: WLAN aus → Wochenübersicht zeigt „Server nicht erreichbar. Bist du im Heim-WLAN?“ (offener Punkt der 2b-Checkliste)

## Abnahme-Checkliste Phase 4b (manuell, echte Geräte gegen den Pi)

Abgenommen am 2026-10-18 durch den Anwender, alle Punkte.

- [x] Pi läuft mit Image inkl. Migration V4 (4a); Release-APK 0.4.0 (gleiche Signatur) per `adb install -r` auf Eltern- und Kinderhandy
- [x] Kinderhandy (kochendes Kind) an Sa/So: Essensplan zeigt „Zur Planwoche … ›“; dort „Mein Kochtag“ mit Frist
- [x] Kind reicht ein: nur Anwesenheitstage wählbar, ohne Zutaten Meldung; danach „wartet auf Freigabe“ in Karte und Plan
- [x] Elternhandy: Wochenstatus zeigt offene Tage, Kind „wartet auf Freigabe“, anderes Kind „noch nicht eingereicht, bis …“
- [x] Eltern lehnen mit Begründung ab → Kinderhandy (Pull-to-Refresh) zeigt „Abgelehnt: …“; Kind überarbeitet → wieder „wartet“
- [x] Eltern geben frei → „Freigegeben“; Kind ändert → wieder „wartet auf Freigabe“
- [x] Eltern tragen für das zweite Kind über „Eintragen“ ein → direkt freigegeben, nur dessen Anwesenheitstage wählbar
- [x] Eltern legen für das Kind eine Abwesenheits-Ausnahme auf dessen Kochtag an → Plan „⚠ Tag ungültig“; Gericht-Screen
      „Gericht verschieben“: Felder gesperrt, kein Freigeben; auf gültigen Tag verschieben → freigegeben; Variante: löschen
- [x] Kind sagt mit Begründung ab → Gericht verschwindet, Status „abgesagt: …“; Eltern/Kind nehmen die Absage zurück
- [x] Alle Tage belegt und freigegeben → „✓ Bereit zur Bestellung“
- [x] Zweites Elternhandy gibt gleichzeitig frei → Meldung „Das Gericht wartet nicht auf Freigabe“
- [x] WLAN aus: Plan mit Badges lesbar, „Wochenstatus nur im Heim-WLAN.“, keine Karten

## Abnahme-Checkliste Phase 5b (manuell, echte Geräte gegen den Pi)

- [x] Pi läuft mit Image inkl. Migration V5 (5a); Release-APK 0.5.0 (gleiche Signatur) per `adb install -r` auf Eltern- und Kinderhandy
- [x] Elternhandy: Startseite → „Rezepte“ → „Neues Rezept“: Lauch-Carbonara mit 4 Portionen und Zutaten als Zeilen
      („500 g Vollkornspaghetti“, „Salz“, „2 Stange(n) Lauch“, …) und Schritten anlegen; ohne Zutaten/mit 0 Portionen gibt es eine Meldung
- [x] Gleicher Name noch einmal → „Ein Rezept mit diesem Namen gibt es schon“
- [x] Rezeptliste: Suche „lauch“ findet das Rezept, „xyz“ zeigt „Kein Rezept passt …“
- [x] Kinderhandy: Rezepte sichtbar, kein „Neues Rezept“, in der Ansicht kein Bearbeiten/Löschen
- [x] Kind reicht über „Mein Kochtag“ ein: „Aus Rezept wählen“ → Carbonara; Portionen vorbelegt mit den Anwesenden des Tages; auf 5 stellen →
      „625 g Vollkornspaghetti“, „2,5 Stange(n) Lauch“, „Salz“ ohne Menge; einreichen
- [x] Essensplan (beide Handys): Gericht mit „Rezept ›“; Ansicht zeigt „Für 5 Portionen“, die Gerichtsmengen und die Schritte
- [x] Eltern ändern danach das Rezept (z. B. 600 g) → das eingereichte Gericht bleibt bei 625 g
- [x] Eltern löschen das Rezept → Gericht bleibt mit seinen Zutaten, „Rezept ›“ verschwindet nach Neuladen
- [x] Elterngericht ohne Rezept mit „500g Mehl“ speichern → Plan zeigt „500 g Mehl“
- [x] WLAN aus: Plan ohne „Rezept ›“; Rezeptliste zeigt „Server nicht erreichbar …“

## Abnahme-Checkliste Phase 6b (manuell, echte Geräte gegen den Pi)

- [x] Pi läuft mit Image inkl. Migration V6 (6a); Release-APK 0.6.0 (gleiche Signatur) per `adb install -r` auf Eltern- und Kinderhandy
- [x] Planwoche mit mindestens zwei freigegebenen Gerichten mit gemeinsamer Zutat (z. B. „2 Stange(n) Lauch“ in beiden) und einem
      Kindergericht „wartet auf Freigabe“
- [x] Elternhandy: Startseite → „Einkaufsliste“ öffnet die Planwoche; Lauch steht einmal mit addierter Menge und beiden Gerichten als
      Herkunft; „Salz“ ohne Menge einmal; Zutaten des wartenden Gerichts fehlen
- [x] „200 g Sahne“ und „1 Becher Sahne“ bleiben getrennte Einträge
- [x] Essensplan → Wochenstatus → „Einkaufsliste ›“ öffnet dieselbe Woche
- [x] Abhaken → Eintrag wandert durchgestrichen nach „Erledigt“; erneut tippen → wieder offen
- [x] „2 kg Kartoffeln“ hinzufügen → erscheint als „2 kg Kartoffeln“ mit „Eigener Eintrag“; löschen → verschwindet
- [x] Leeres Feld → „Hinzufügen“ deaktiviert
- [x] Zweites Elternhandy sieht nach Pull-to-Refresh dieselben Häkchen
- [x] Kind gibt danach ein weiteres Gericht frei bzw. Eltern geben das wartende Gericht frei → neue Zutaten erscheinen; ein abgehakter
      Eintrag mit geänderter Menge ist wieder offen
- [x] Kinderhandy: Liste sichtbar, keine Checkboxen, kein Eingabefeld, kein Löschen; erledigte Einträge mit „✓“
- [x] WLAN aus: „Server nicht erreichbar. Bist du im Heim-WLAN?“
- [ ] Erfolgssignal Phase 6: Sonntagsbestellung bei Picnic nur anhand der Liste

## Abnahme-Checkliste Phase 7 (manuell, echte Geräte gegen den Pi)

Abgenommen am 2026-10-24 durch den Anwender; das Erfolgssignal wird im Pilot (Phase 8) geprüft.

- [x] Release-APK 0.7.0 (gleiche Signatur) per `adb install -r` auf Eltern- und Kinderhandy; beim Start Benachrichtigungen erlauben
- [x] Akku-Optimierung der App auf den Kinderhandys „nicht eingeschränkt“ (Herstellereinstellung), Ergebnis notieren
- [x] Kinderhandy, Kind kocht in der Planwoche, nichts eingereicht: `adb shell dumpsys alarm | grep -A3 de.familyplanner.android` zeigt die künftigen Erinnerungen (72/48/24 h)
- [x] Erinnerung kommt zur Frist-Uhrzeit (± 1 h) — mindestens eine im **Mobilnetz/außer Haus**; Text nennt Frist und WhatsApp-Hinweis
- [x] Tippen öffnet den Essensplan; außer Haus erscheint die Karte „Nicht zu Hause?“; „Per WhatsApp schicken“ öffnet WhatsApp mit Vorlage
- [x] Kind reicht ein → keine weiteren Erinnerungen dieser Woche
- [x] Elternhandy: nach Einreichung (≤ 30 min im WLAN) Meldung „Ben hat ein Gericht eingereicht“; Tippen öffnet Essensplan
- [x] Eltern lehnen mit Begründung ab → Kinderhandy meldet „wurde abgelehnt“ mit Grund; nächste Erinnerung heißt „überarbeiten“
- [x] Eltern geben frei → Kind erhält „ist freigegeben“
- [x] Eltern tragen stellvertretend ein → Eltern erhalten keine Meldung
- [x] Kinderhandy neu starten (außer Haus) → Erinnerung kommt trotzdem
- [x] Kind sagt ab → keine Erinnerungen mehr
- [ ] Erfolgssignal Phase 7: Kinder erhalten Erinnerungen auch außer Haus pünktlich (eine Pilotwoche)

## Abnahme-Checkliste Phase 8b (manuell, zwei Testhandys gegen die Testinstanz)

Voraussetzung: Backend aus Phase 8a ist auf der Testinstanz deployt (ADR-0015).

- [ ] Kind öffnet ein Rezept aus der Liste → Notizbereich leer mit Hinweis „Noch keine Notizen …“
- [ ] Kind schreibt „weniger Salz nehmen“ → erscheint mit „Du · Datum“
- [ ] Elternhandy öffnet dasselbe Rezept → Beitrag mit Name des Kindes; nur „Löschen“, kein „Bearbeiten“
- [ ] Elternteil schreibt eigenen Beitrag; Kind sieht ihn ohne Aktionen
- [ ] Kind ändert seinen Beitrag → Datum/Text aktualisiert, weiterhin genau ein Beitrag
- [ ] Gericht aus diesem Rezept im Plan → Kochansicht zeigt dieselben Notizen; Schreiben dort wirkt in der Rezeptansicht
- [ ] Elternteil löscht den Kind-Beitrag (mit Bestätigung) → bei beiden weg
- [ ] Elternteil ändert das Rezept → Notizen bleiben; Rezept löschen → Kochansicht zeigt keine Notizen mehr
- [ ] 501 Zeichen / nur Leerzeichen → Meldung, nichts gespeichert
- [ ] Ohne Heimnetz → Rezeptansicht verhält sich wie bisher (Fehler + „Neu laden“)

## Abnahme-Checkliste Phase 10b (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz)

Voraussetzung: Backend aus Phase 10a ist auf der Testinstanz deployt (ADR-0015); Internet für den Import.

- [x] Elternhandy importiert die REWE-Lauch-Carbonara → Foto erscheint als Vorschau im Editor, nach dem Speichern in Liste, „Rezept wählen“, Wochenplan und Rezept-/Kochansicht
- [x] Rezept ohne Bild → überall derselbe Platzhalter; offene Tage im Wochenplan ohne Bild
- [x] „Foto aufnehmen“ (hochkant) → Bild steht richtig herum; „Foto wählen“ ersetzt es; keine Berechtigungsabfrage
- [x] Kamera abbrechen → bisheriges Bild bleibt
- [x] „Bild entfernen“ + Speichern → Platzhalter überall; das Foto in der Galerie ist noch da
- [x] Bild ersetzen → Kinderhandy zeigt nach dem Aktualisieren überall das neue Bild
- [x] Kinderhandy sieht Bilder, aber keine Bild-Buttons
- [x] Beim Speichern WLAN aus nach dem Rezept (oder Server stoppen) → Rezept bleibt gespeichert, Hinweis „Bild konnte nicht übernommen werden“
- [x] Flugmodus, App neu öffnen → Wochenplan zeigt bereits geladene Bilder, sonst Platzhalter
- [x] Rezeptliste schnell durchscrollen → Bilder erscheinen (kein dauerhafter Platzhalter durch das Abruf-Limit)

## Abnahme-Checkliste Phase 10c (manuell, Elternhandy im Heimnetz gegen die Testinstanz)

Voraussetzung: Phase 10b abgenommen; mehrere Testrezepte mit Quell-URL, aber ohne Bild; ein manuell angelegtes Rezept ohne Quelle.

- [x] Elternhandy: Rezeptliste zeigt „Bilder nachholen“; Kinderhandy und „Rezept wählen“ zeigen den Knopf nicht
- [x] Knopf → Lauf startet, Fortschritt „X von Y“ mit Rezeptname; das Display bleibt an
- [x] Danach „N Bilder ergänzt, M ohne Bild“; die Bilder erscheinen in Liste und Wochenplan
- [x] Rezept ohne Quelle steht mit „keine Quelle“ in der Liste; Tippen öffnet den Editor, per Foto bekommt es ein Bild
- [x] Abbrechen mitten im Lauf → bisherige Bilder bleiben; erneut starten → macht mit den übrigen weiter
- [x] Rezepte mit Bild bleiben unverändert
- [x] WLAN aus während des Laufs → Lauf endet mit Fehlerhinweis, bereits ergänzte Bilder bleiben

## Abnahme-Checkliste Phase 5c (manuell, echtes Gerät mit Internet)

- [x] Release-APK 0.5.1 per `adb install -r` auf Eltern- und Kinderhandy
- [x] Elternhandy, Chrome: `rewe.de/rezepte/spaghetti-lauch-carbonara-mit-ohne-speck/` → Teilen → Family Planner → Editor mit Name, 4 Portionen,
      11 Zutaten („500 g Vollkornspaghetti“, „2 Stange(n) Lauch“, „Salz“ ohne Menge), Schritten und Quelle
- [x] Zurück ohne Speichern → Rezept ist nicht in der Liste
- [x] Erneut teilen, eine Zutat korrigieren, Speichern → Rezept in der Liste, Ansicht zeigt die Korrektur
- [x] „Neues Rezept“ → Link `rewe.de/rezepte/bunte-gemuese-quesadilla/` einfügen → „Übernehmen“ → „2 EL Rapsöl“, „1 Dose(n) Kidney-Bohnen“,
      „200 g Gouda gerieben“, „Saft von 1 Limette“ als Name; speichern
- [x] Teilen aus der REWE-App (falls installiert) funktioniert ebenso
- [x] Link zu einer Seite ohne Rezept (z. B. `https://www.rewe.de/`) → „Auf dieser Seite wurde kein Rezept gefunden …“, Formular nutzbar
- [x] Flugmodus + WLAN aus → „Die Seite ließ sich nicht laden …“
- [x] Kinderhandy: Link teilen → „Nur für Eltern.“
- [x] Abgemeldetes Gerät (falls verfügbar, sonst entfällt): Link teilen → nach Anmeldung öffnet der Editor
- [x] Erfolgssignal Phase 5: Kind reicht eines der importierten Rezepte mit umgerechneten Mengen ein

## Test-Build (ADR-0015)

Läuft neben der Familien-App (eigene `applicationId` `de.familyplanner.android.test`, Name „Familienplaner Test“) und spricht
mit der Testinstanz auf Port 8097:

```bash
FP_TEST_INSTANCE=true ./gradlew assembleRelease
```

Der Schalter kann auch als `fp.testInstance=true` in `local.properties` stehen. Kopplung: „Familie einrichten“ mit dem Token aus
`.env.test` der Testinstanz (siehe [deploy/README.md](../deploy/README.md)).

## Abnahme-Checkliste Phase 11b (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz; Backend 11a deployt; abgenommen 2026-12-29)

Abgenommen am 2026-12-29 durch den Anwender.

Vor- und Nachspeise (REQ-MEAL-081–085). Nach der Abnahme alle Familienhandys aktualisieren: Ältere Versionen zeigen
Vor- und Nachspeise nicht an.

- [x] Eltern: „Kartoffelsuppe“ mit Nachspeise „Apfelringe“ und Zutat „4 Äpfel“ speichern → Wochenplan zeigt beides
- [x] Einkaufsliste nennt „4 Äpfel“ mit Herkunft „Apfelringe (Di)“
- [x] Nachspeise aus Rezept wählen → Hauptgericht bleibt; „Rezept ›“ zeigt die Mengen der Nachspeise
- [x] Nachspeise entfernen und speichern → überall weg, Hauptgericht unverändert
- [x] Kind reicht Gericht mit Vorspeise ein → Eltern sehen sie beim Prüfen, eine Freigabe gilt für alles
- [x] Kind ändert danach die Vorspeise → wartet erneut auf Freigabe
- [x] „Heute“ zeigt Vor- und Nachspeise; WLAN aus: Wochenplan zeigt sie weiter
- [x] Tastatur verdeckt die unteren Felder im Editor nicht

## Abnahme-Checkliste TASK Phase 1 (manuell, Testhandys gegen die Testinstanz; abgenommen 2026-10-24)

- [x] Pi: Testinstanz nach README eingerichtet, `https://planner.home.arpa:8097/health` antwortet; Familien-Instanz (8095) läuft unverändert
- [x] Nach dem nächsten `stable`-Update starten beide Container neu und sind `healthy` (`journalctl -u family-planner-update.service`)
- [x] Test-Build 0.8.0-test auf beiden Testhandys installiert, **neben** der Familien-App (zwei Symbole, „Familienplaner Test“)
- [x] Testhandy 1: „Familie einrichten“ mit Test-Token, Testkind anlegen; Testhandy 2 als Testkind koppeln
- [x] Kind: Leiste Heute · Essen · Aufgaben · Ich; Eltern: Heute · Essen · Aufgaben · Familie
- [x] „Heute“ zeigt das heutige Gericht (vorher in der Testinstanz eins planen) bzw. „noch nichts geplant“; Tipp öffnet den Essensplan
- [x] Essen → Essensplan, Einkaufsliste, Rezepte, Anwesenheit & Fristen funktionieren wie bisher; „Zurück“ führt zur Essen-Übersicht
- [x] System-Zurück auf Essen/Aufgaben/Ich/Familie → Heute; auf Heute → App schließt
- [x] Rezept aus dem Browser teilen → Test-App öffnet den Editor (Auswahl „Familienplaner Test“ im Teilen-Menü)
- [x] Benachrichtigung (z. B. Freigabe) tippen → Essensplan
- [x] Offline (WLAN aus): „Heute“ zeigt Offline-Hinweis und das Gericht aus dem Cache
- [x] Familien-App auf einem Familienhandy unverändert (kein Testgericht sichtbar)

## Abnahme-Checkliste TASK Phase 3 (manuell, Testhandys gegen die Testinstanz; abgenommen 2026-10-25)

- [x] Test-Build 0.9.0-test auf Eltern- und Kind-Testhandy (Update über 0.8.0-test, gleiche Signatur); Benachrichtigungen erlaubt
- [x] Eltern: Katalog öffnen, 4 Aufgaben anlegen (mit Emoji, unterschiedliche Punkte), eine bearbeiten, eine archivieren
- [x] Eltern: „Zuweisen“ → Testkind, 3 Aufgaben → Board des Kindes zeigt 3 Karten in Todo
- [x] Kind (≤ 30 min oder App öffnen): Hinweis „Neue Aufgabe …“; Tippen öffnet Aufgaben
- [x] Kind: eigene Spur zuerst; „Erledigt“ bei einer Karte → „Zur Abnahme“; „Zurückziehen“ funktioniert
- [x] Eltern: Hinweis „… hat „…“ erledigt“; Badge an „Aufgaben“ zeigt 1; Reiter „Zur Abnahme (1)“; „Heute“ zeigt „1 wartet auf Abnahme“
- [x] Eltern: „Zurückweisen“ mit Grund → Kind erhält Hinweis mit Grund, Karte in Todo mit rotem Grund
- [x] Kind meldet erneut → Eltern „Abnehmen“ → Kind erhält „abgenommen, +n Punkte“; Karte unter „Erledigt“; Badge 0
- [x] Eltern: Todo-Karte „Direkt abnehmen“ und eine andere „Entfernen“ (je mit Bestätigung)
- [x] „Verlauf anzeigen“ zeigt erledigte Karten
- [x] Offline (WLAN aus): Board mit „Offline – Stand vom …“, keine Aktionen; „Heute“ zeigt Aufgaben aus dem Stand
- [x] Erfolgssignal Phase 3: eine Woche Küchenboard auf den Testhandys vollständig nachgespielt

## Abnahme-Checkliste TASK Phase 5 (manuell, zwei Testhandys gegen die Testinstanz; abgenommen 2026-11-01)

- [x] Eltern: Katalogaufgabe „Mülleimer leeren“ → „Für Kinder frei wählbar“ an; Liste zeigt „Frei wählbar“
- [x] Eltern: Aufgabe Ben zuweisen mit Frist in ~2,5 h; Kind sieht „Frist: …“ auf Board und „Heute“
- [x] Kind-Handy offline schalten (WLAN aus); nach ~30 min (+ bis 1 h Verschiebung) kommt „Frist bald: …“
- [x] Nach Fristende: Karte rot „Überfällig seit …“, oben in Todo, „Heute“ zeigt „1 überfällig“ (auch offline)
- [x] Kind meldet nach Fristende → Abnahme zeigt „Zu spät gemeldet“; Eltern nehmen ab → volle Punkte
- [x] Eltern: Frist an einer Karte ändern und entfernen (Menü „Frist ändern“); entfernt → keine Erinnerung mehr nach Abgleich
- [x] Kind: „Aufgabe nehmen“ → „Schon erledigt“ → Karte in Abnahme mit „Selbst genommen“; Elternhandy bekommt Hinweis; abnehmen
- [x] Kind: „Nehmen“ → Karte in Todo; über Menü „Zurücklegen“ → verschwunden; zugewiesene Karte hat kein „Zurücklegen“
- [x] Eltern: Freigabe ausschalten → Pool beim Kind leer; Nehmen eines veralteten Eintrags zeigt Fehler
- [x] Neustart des Kindhandys mit künftiger Frist → Erinnerung kommt trotzdem

## Abnahme-Checkliste TASK Phase 7 (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz; Backend mit Phase 6 deployt; abgenommen 2026-12-22)

- [x] Eltern: „Bad putzen“ und „Müll rausbringen“ anhaken, nur bei „Bad putzen“ eine Notiz eingeben, zuweisen → nur diese Karte hat eine Notiz
- [x] Tastatur verdeckt das Notizfeld nicht, auch nicht bei der letzten Aufgabe der Liste
- [x] Kind (App geschlossen, nächster Abgleich ≤ 30 min): Hinweis „Neue Aufgabe: Bad putzen“ mit Notiz; „Heute“ und Karte zeigen sie
- [x] „Bad putzen“ erneut zuweisen → Notizfeld leer, neue Karte ohne Notiz
- [x] Eltern ändern die Notiz → Kind bekommt „Neue Notiz: …“; Notiz entfernen → kein Hinweis, Karte ohne Notiz
- [x] Karte melden, mit Begründung zurückweisen → Kind sieht Notiz und Begründung getrennt
- [x] Abgenommene Karte: Menü ohne „Notiz ändern“; Notiz in „Erledigt“ und im Verlauf lesbar
- [x] Selbst genommene Karte: Eltern sehen kein „Notiz ändern“; das Kind hat die Aktion nirgends
- [x] WLAN aus: Notiz auf dem Board lesbar, auch in der Spur des Geschwisters
- [x] Aufgabe mit Frist in ~2,5 h und Notiz → „Frist bald: …“ enthält die Notiz

## Abnahme-Checkliste GAME Phase 1 (manuell, Testhandys gegen die Testinstanz; abgenommen 2026-10-31)

- [x] Testinstanz läuft mit Backend aus Phase 1a (Migrationen V9/V10); Test-Build 0.10.0-test auf Eltern- und Kind-Testhandy (Update über 0.9.0-test)
- [x] Kind: „Ich“ zeigt Gesammelt/Guthaben (ggf. nachgebuchte alte Abnahmen), Platz, Rangliste, Verlauf
- [x] Eltern: „Familie“ → Abschnitt „Punkte“ mit Rangliste; Testkind antippen → Punktekonto
- [x] Eltern: „Punkte buchen“ → Gutschreiben 12 „Übernahme Küchenboard“ → Stand +12; Kind sieht nach Öffnen von „Ich“ +12 im Verlauf (Art „Korrektur“)
- [x] Eltern: Abziehen 2 mit Begründung → Gesammelt und Guthaben −2
- [x] Eltern nimmt eine Karte mit 2 Punkten ab → Kind: „Ich“ zeigt +2 („Aufgabe“) — kein Doppel nach erneutem Öffnen
- [x] Eltern: „Kochpunkte: 3 · Ändern“ → 4 speichern
- [x] Eltern: freigegebenes Kindergericht von heute/gestern im Editor → „Als gekocht bestätigen“ → Wochenplan „Gekocht ✓“; Kind: +4 („Kochen“); erneutes Bestätigen nicht mehr angeboten
- [x] Kindergericht von morgen: kein Bestätigen-Button; Wochenplan zeigt „Kochen bestätigen?“ nur für vergangene/heutige
- [x] Rangliste: Reihenfolge nach Gesammelt; Gleichstand gleicher Rang
- [x] Offline (WLAN aus): „Ich“ mit „Offline – Stand vom …“; Eltern-Rangliste aus Stand, Antippen/„Ändern“ deaktiviert
- [x] Erfolgssignal Phase 1: Abnahme einer Karte und Bestätigung eines Kochens ergeben genau die erwarteten Punkte; Startbuchung übernimmt den Küchenboard-Stand

## Abnahme-Checkliste LEIS Phase 1 (manuell, Eltern- und zwei Kind-Geräte gegen die Testinstanz; abgenommen 2026-12-12)

Abgenommen am 2026-12-12 durch den Anwender.

Voraussetzung: Backend aus Phase 1a ist auf der Testinstanz deployt (ADR-0015). Ein drittes Gerät kann ein Emulator sein.

- [x] Test-Build 0.14.0-test installiert (Update über 0.13.0-test, gleiche Signatur); Benachrichtigungen erlaubt
- [x] Leiste mit fünf Bereichen, alle Beschriftungen auf dem kleinsten Familienhandy lesbar
- [x] Kind: „🧗 Kletterhalle“ anlegen → „Meine Vorschläge“ mit „wartet auf Freigabe“; das zweite Kind sieht sie nicht
- [x] Eltern: nach Abgleich „… schlägt 🧗 Kletterhalle vor“ und Zahl an „Freizeit“; Tippen öffnet Freizeit
- [x] Kind ändert die Idee, Eltern geben den alten Stand frei → „inzwischen geändert“, Liste neu; erneut freigeben klappt
- [x] Ablehnen (Dialog tippen und bestätigen) mit „Zu teuer für dieses Jahr“ → Kind erhält Hinweis mit Begründung
- [x] Kind ändert die abgelehnte Idee → wartet erneut, Eltern erneut benachrichtigt
- [x] 👍 geben und zurücknehmen: Namen erscheinen, Reihenfolge springt; mit TalkBack wird die Anzahl vorgelesen
- [x] Filter drinnen + kostenlos; „egal“ erscheint bei drinnen und draußen
- [x] Löschen als Autor und als Eltern (Zahl an der Leiste passt); Link öffnet den Browser

## Abnahme-Checkliste LEIS Phase 2b (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz; abgenommen 2026-12-13)

Abgenommen am 2026-12-13 durch den Anwender.

Voraussetzung: Die Testinstanz läuft mit OpenAPI 0.14.0 (Phase 2a).

- [x] Eltern: freigegebene Idee → „Einplanen“ ist mit dem nächsten Samstag, ganztägig, alle vorbelegt; Uhrzeit 14:00 setzen, speichern → Termin an der Idee und in der Liste
- [x] Idee mit Dauer „Wochenende“ einplanen → Sa–So, im Monat an beiden Tagen markiert
- [x] Kind-Handy: nach dem Abgleich „Eingeplant: …“; Tippen öffnet Freizeit › Kalender. Das handelnde Elternhandy meldet nichts
- [x] Verschieben auf Sonntag → „Verschoben“; Kind aus den Teilnehmenden nehmen → „Du bist nicht mehr dabei“
- [x] Absagen → Termin verschwindet überall, die Idee behält ihre 👍; Hinweis „Abgesagt“
- [x] Abgesagte Idee löschen → kein zweiter Hinweis; Idee mit kommendem Termin löschen → Meldung
- [x] Freier Termin „Oma kommt“ ganztägig; das Kind sieht ihn und kann ihn nicht ändern; Tippen auf einen Freizeit-Termin öffnet die Idee
- [x] WLAN aus → Kalender zeigt „Offline – Stand vom …“ mit Namen; „Heute“ zeigt „Als Nächstes“ weiter
- [x] Monatsübersicht auf dem kleinsten Familienhandy lesbar; zwölf Monate blätterbar

## Abnahme-Checkliste Phase 12b (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz; Backend 12a deployt; abgenommen 2027-01-01)

Abgenommen am 2027-01-01 durch den Anwender.

Rezepte ordnen & filtern (REQ-MEAL-086–091).

- [x] Rezept bearbeiten: Mahlzeit und Hauptzutat setzen, speichern → das Kind sieht sie in der Rezeptansicht
- [x] Bei „Spaghetti“ erscheint der Vorschlag und wird erst nach „Übernehmen“ gespeichert
- [x] „Hauptspeise“ + „Nudeln“ zeigt nur passende Rezepte; ohne Treffer hilft „Filter zurücksetzen“
- [x] Im Gericht „+ Nachspeise“ → „Aus Rezept wählen“ zeigt nur Nachspeisen, nach Abwählen alle
- [x] „Lange nicht gehabt“: Reihenfolge und Zeitangaben stimmen
- [x] Suche nach einer Zutat findet das Rezept
- [x] REWE-Import funktioniert weiter, „Hauptspeise“ ist vorausgewählt
- [x] Große Schrift: Die Chips brechen um

## Abnahme-Checkliste Phase 12c (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz; Backend 12a deployt; abgenommen 2027-01-01)

Abgenommen am 2027-01-01 durch den Anwender.

Bestehende Rezepte zuordnen (REQ-MEAL-092, -087).

- [x] „Rezepte zuordnen (n)“ ist nur bei Eltern sichtbar, die Zahl stimmt
- [x] Drei Rezepte bestätigen, eines überspringen, zurück → Zahl um drei kleiner, das übersprungene kommt wieder
- [x] Nachspeise ohne Hauptzutat bestätigen → erscheint nicht erneut
- [x] WLAN aus, „Bestätigen“ → Fehlermeldung, Auswahl bleibt; WLAN an → Speichern klappt
- [x] Danach zeigt „Hauptspeise“ + „Nudeln“ die zugeordneten Rezepte
- [x] Zutaten, Schritte, Bild und Notizen der zugeordneten Rezepte sind unverändert

## Abnahme-Checkliste Phase 13b (manuell, Eltern- und Kind-Testhandy gegen die Testinstanz; Backend 13a deployt; abgenommen 2027-01-01)

Abgenommen am 2027-01-01 durch den Anwender.

Ernährungsform (REQ-MEAL-093–095).

- [x] „Vegan“ wählen → „Vegetarisch“ und „Laktosefrei“ gewählt und gesperrt; abwählen → alle drei weg
- [x] Hauptzutat Fleisch → „Vegetarisch“ und „Vegan“ gesperrt
- [x] Das Kind sieht am Rezept die Ernährungsform bzw. „Laktose: nicht geprüft · Gluten: nicht geprüft“
- [x] „Vegetarisch“ + „Glutenfrei“ zeigt nur Rezepte mit beidem; der Hinweis auf nicht geprüfte Rezepte steht auch bei zugeklapptem Filter
- [x] Nach dem Update zeigt „Rezepte zuordnen (n)“ alle Rezepte; Mahlzeit und Hauptzutat sind vorausgewählt
- [x] Zugeordnete Nachspeise ohne Hauptzutat: kein Vorschlag; ohne Ernährungsform bestätigen → erscheint nicht erneut
- [x] Große Schrift: Die Chips brechen um, „Bestätigen“ bleibt erreichbar
