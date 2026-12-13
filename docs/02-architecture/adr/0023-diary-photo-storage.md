# ADR-0023: Tagebuch-Fotos als Dateien im Datenverzeichnis

- **Status:** Akzeptiert
- **Datum:** 2026-12-13
- **Ergänzt:** ADR-0020 (Vorgehen in der App gilt weiter, der Speicherort nicht)

## Kontext

Das Tagebuch des Freizeit-PRD ([leisure.prd.md](../../01-requirements/leisure.prd.md), REQ-LEIS-022) bekommt Fotos:
Alle Mitglieder fügen Fotos aus Kamera oder Galerie hinzu, alle sehen sie. Löschen darf, wer ein Foto hochgeladen hat,
und Eltern. Das erste Foto eines Eintrags ist sein Titelfoto in der Tagebuchliste (REQ-LEIS-023). Fotos kommen als
eigener Teil **3c** nach dem Tagebuch ohne Fotos (3a Backend, 3b App); dieses ADR legt den Speicherort vorher fest,
damit 3a das Datenmodell passend anlegt.

Randbedingungen:

- **Menge:** Schätzung ~30 Einträge im Jahr × bis zu 10 Fotos × ~300 KB ≈ **100 MB pro Jahr**, über die Jahre wachsend.
  Rezeptbilder (ADR-0020) sind dagegen ~5–10 MB insgesamt und wachsen kaum.
- **Datensicherung heute:** Das Backend schreibt nur vor ausstehenden Migrationen eine Kopie der SQLite-Datei
  (`VACUUM INTO`, `data/backups/`, letzte 10; ADR-0003, ADR-0005). Als BLOB in SQLite steckten die Fotos in jeder
  dieser Kopien: nach drei Jahren ~10 × 300 MB, und jede Migration kopiert alles erneut.
- **Pi:** JVM-Heap fest `-Xmx256m` (Memory-cgroup aus). Ein Foto darf beim Hoch- oder Herunterladen nicht vollständig im
  Heap liegen; ADR-0020 hat gemessen, dass viele gleichzeitige Bildantworten im Heap zum `OutOfMemoryError` führen.
- **App:** Kamera/Photo Picker, Verkleinern und Neukodieren (EXIF weg) und Coil mit Disk-Cache gibt es seit ADR-0020.

## Entscheidung

1. **Dateien neben der Datenbank:** Fotos liegen als `<photoId>.jpg` im Verzeichnis `leisure-photos/` neben der
   SQLite-Datei (auf dem Pi `/opt/containers/apps/family-planner/data/leisure-photos/`, Testinstanz entsprechend unter
   `data-test/`). Der Dateiname ist eine vom Server erzeugte UUID; Namen oder Pfade aus der Anfrage werden nie verwendet.
   Beim Abruf wird `photoId` als UUID geprüft, bevor ein Pfad entsteht (kein Path Traversal).
2. **Metadaten in SQLite:** Tabelle `leisure_diary_photos (id PK, entry_id REFERENCES leisure_diary_entries(id) ON DELETE
   CASCADE, uploaded_by REFERENCES members(id) ON DELETE SET NULL, size_bytes, created_at)`. Reihenfolge nach
   `created_at`, dann `id`; das erste Foto ist das Titelfoto.
3. **Höchstens 20 Fotos je Eintrag** (Entscheidung der Eltern, 2026-12-13). Das 21. wird mit `409` und Hinweis abgelehnt;
   gezählt wird in derselben Transaktion wie das Einfügen.
4. **App verkleinert wie ADR-0020**, aber auf **max. 1600 px lange Kante** (Fotos werden bildschirmfüllend angesehen),
   JPEG ~80 %, EXIF entfernt. Der Server prüft wie ADR-0020 Nr. 3 (JPEG-Signatur, nicht leer), Obergrenze **2 MB**,
   und verarbeitet keine Bilder.
5. **Streaming statt Heap:** Der Upload wird mit Obergrenze in eine temporäre Datei im selben Verzeichnis geschrieben,
   geprüft und dann atomar umbenannt; erst danach wird die Zeile eingefügt. Scheitert das Einfügen (z. B. Grenze erreicht,
   Eintrag gelöscht), wird die Datei gelöscht. Der Abruf streamt die Datei (`LocalFileContent`) mit
   `Content-Type: image/jpeg`, `X-Content-Type-Options: nosniff`, `Cache-Control: private, max-age=31536000, immutable`
   und `ETag` = `photoId` (ein Foto ändert sich nie, es wird nur gelöscht).
6. **Löschen:** Erst die Zeile in der Transaktion löschen, danach die Datei. Löscht ein Elternteil einen ganzen
   Tagebucheintrag, entfernt `ON DELETE CASCADE` die Zeilen; der Dienst löscht die Dateien nach der Transaktion. Beim
   Start entfernt ein Abgleich Dateien ohne Zeile und protokolliert Zeilen ohne Datei (Überbleibsel eines Absturzes).
7. **API (Teil 3c, API-first):** `POST /api/v1/leisure/diary/{entryId}/photos` (Body `image/jpeg`, alle Mitglieder,
   `201` mit Foto-Metadaten), `GET /api/v1/leisure/diary/{entryId}/photos/{photoId}` (alle), `DELETE …/{photoId}`
   (Hochladende und Eltern, sonst `403`). Der Tagebucheintrag bekommt additiv `photos` (Liste mit `id`, `uploadedBy`,
   `createdAt`). Bildabrufe zählen in das eigene Bild-Rate-Limit aus ADR-0020 Nr. 6.
8. **Datensicherung:** Die Fotos sind nicht Teil der DB-Kopien vor Migrationen. Sie werden zusammen mit dem
   Datenverzeichnis gesichert; `deploy/README.md` beschreibt in 3c, dass `data/leisure-photos/` zur Sicherung gehört.

## Alternativen

- **BLOB in SQLite wie Rezeptbilder (ADR-0020):** transaktional und in jeder DB-Kopie enthalten, aber die DB und alle
  zehn Migrations-Kopien wachsen jedes Jahr um die gesamte Fotomenge; jede Migration kopiert alle Fotos erneut. Für die
  wenigen Rezeptbilder passt das, für ein wachsendes Fotoarchiv nicht. Vom Anwender verworfen (2026-12-13).
- **Rezeptbilder ebenfalls in Dateien verlagern:** Einheitlich, aber ohne Not; ADR-0020 bleibt, bis die Rezeptbilder
  ein Problem werden.
- **Vorschaubilder zusätzlich erzeugen:** weniger Daten in der Liste, aber doppelte Speicherung und Bildverarbeitung;
  das Titelfoto mit App-Cache reicht (YAGNI, wie ADR-0020).
- **Externer Speicher (Cloud, NAS-Freigabe):** widerspricht dem Selbst-Hosting und ADR-0006.

## Konsequenzen

- DB und Migrations-Kopien bleiben klein; das Datenverzeichnis wächst um ~100 MB pro Jahr (Pi-Speicher im Blick
  behalten, Uptime Kuma o. Ä.).
- Löschen ist nicht mehr transaktional: Zwischen Zeile und Datei kann ein Absturz Überbleibsel hinterlassen, die der
  Abgleich beim Start aufräumt. Tests decken Upload-Abbruch, Grenze und Löschen samt Datei ab.
- Wer nur die SQLite-Datei sichert oder wiederherstellt, hat Fotos und Metadaten nicht im selben Stand; nach einer
  Wiederherstellung zeigt die App für fehlende Dateien einen Platzhalter (`404` beim Abruf).
- Ein Upload belegt nur einen kleinen Puffer im Heap; viele gleichzeitige Abrufe streamen von der Platte.
- Teil 3a legt `leisure_diary_entries` so an, dass `leisure_diary_photos` per `entry_id` daran hängen kann; sonst
  braucht 3a nichts für Fotos.

Verweise: ADR-0003, ADR-0005, ADR-0006, ADR-0015, ADR-0020.
