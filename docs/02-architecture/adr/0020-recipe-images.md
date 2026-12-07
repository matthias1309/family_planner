# ADR-0020: Rezeptbilder — Download in der App, Speicherung als BLOB in SQLite

- **Status:** Akzeptiert
- **Datum:** 2026-12-07
- **Ergänzt:** ADR-0012 (Punkt 3 „Bilder werden nicht übernommen“ gilt nicht mehr)

## Kontext

Rezepte sollen ein Bild bekommen (REQ-MEAL-070–080): klein in Rezeptauswahl, Rezeptliste und Wochenplan, groß in Rezept-
und Kochansicht. Quellen sind das schema.org-`image` beim Import, das Nachholen über die gespeicherte Quell-URL und
Fotos der Eltern (Kamera/Galerie). Die Bilder liegen auf dem Pi, nicht nur als URL.

Randbedingungen:

- **ADR-0012:** Das Backend lädt keine externen Seiten; REWE weist Server-Abrufe der Rezeptseiten mit 403/Captcha ab.
  Die Bild-URL steht nur in der Seite, die die App per WebView liest.
- **Bild-CDN geprüft (2026-12-07):** Das JSON-LD der Seite `rewe.de/rezepte/spaghetti-lauch-carbonara-mit-ohne-speck/`
  enthält `image` als **Liste von Zeichenketten** (`https://c.rewe-static.de/…/34401800.png?impolicy=…`). Diese URLs
  liefern auch an einfache HTTP-Clients (curl, OkHttp-User-Agent) **200 `image/jpeg`** (74–138 KB). Die WebView lädt
  Bilder nicht (`blockNetworkImage = true`) und muss es auch nicht.
- **Pi:** JVM-Heap fest `-Xmx256m` (Memory-cgroup aus); Datensicherung heute nur als `VACUUM INTO` der SQLite-Datei
  vor Migrationen (`data/backups/`, letzte 10).
- **App:** Ein gemeinsamer `OkHttpClient` mit `AuthInterceptor` (Geräte-Token) und Vertrauen in das gepinnte
  Pi-Zertifikat; keine Bildbibliothek vorhanden. Globales Rate-Limit 120 Anfragen/min je Absender.

## Entscheidung

1. **Bilder holt und verkleinert die App, der Pi speichert nur.** Die App liest `image` aus dem JSON-LD (Zeichenkette,
   Liste → erster Eintrag, `ImageObject` → `url`, nur `http(s)`), lädt das Bild über einen **eigenen `OkHttpClient`
   ohne Auth-Interceptor und ohne Pi-Zertifikat** (Zeitlimit, Downloadgrenze 10 MB, Content-Type `image/*`),
   dekodiert mit Unterabtastung, skaliert auf **max. 1024 px lange Kante** und kodiert neu als **JPEG (~80 %)**. Das
   Neukodieren entfernt EXIF-Daten (Standort aus Kamerafotos) und alles, was in der Originaldatei sonst stecken könnte.
   Dasselbe gilt für Kamera- und Galeriebilder. Das Backend lädt weiterhin nie externe Inhalte.
2. **API (additiv, API-first):**
   - `PUT /api/v1/meals/recipes/{recipeId}/image` — Body `image/jpeg` (rohe Bytes), **nur Eltern** (`requireParent`),
     ersetzt ein vorhandenes Bild, Antwort mit neuer `imageId`.
   - `GET /api/v1/meals/recipes/{recipeId}/image` — alle Mitglieder; `image/jpeg`, `404`, wenn kein Bild.
   - `DELETE /api/v1/meals/recipes/{recipeId}/image` — nur Eltern; idempotent (kein Bild → wie Erfolg), unbekanntes
     Rezept `404`.
   - `imageId` (UUID, nullable) additiv in `RecipeSummary` und `Recipe`; `recipeImageId` (nullable) in `Dish`, per Join
     über `dish.recipeId` (Bild hängt am Rezept, nicht am Gericht).
3. **Server-Prüfung:** Body höchstens **1 MB** (gelesen mit Obergrenze, nicht erst nach vollständigem Einlesen), nicht leer,
   beginnt mit der JPEG-Signatur `FF D8 FF`; sonst `400` (Validierung), bisheriges Bild bleibt. Keine Bildverarbeitung
   (kein ImageIO) auf dem Pi. Antwort beim Abruf mit `Content-Type: image/jpeg`, `X-Content-Type-Options: nosniff`.
4. **Speicherung als BLOB in SQLite:** Tabelle `meal_recipe_images (recipe_id PK REFERENCES meal_recipes(id) ON DELETE
   CASCADE, image_id, content BLOB, size_bytes, updated_at)`. Ein Bild je Rezept; Rezept löschen löscht das Bild; die
   Bilder sind Teil jedes DB-Backups. Erwartete Menge: ~50 Rezepte × 100–200 KB ≈ 5–10 MB.
5. **Versionierte Abrufe und Cache:** Jede Änderung erzeugt eine neue `imageId`. Die App lädt
   `…/image?v=<imageId>`; der Server antwortet mit `Cache-Control: private, max-age=31536000, immutable` und `ETag`.
   Die App nutzt **Coil 3** mit dem bestehenden gepinnten Client (Token) und einem **Disk-Cache von 50 MB** (LRU);
   Cache-Schlüssel ist die `imageId`. Ein ersetztes Bild hat eine neue ID und wird nie aus dem alten Cache gezeigt.
   Der Disk-Cache ist von Cloud-Backup/Gerätetransfer ausgeschlossen (wie ADR-0011).
6. **Eigenes Rate-Limit für Bildabrufe:** `GET …/image` zählt nicht ins globale Limit (120/min), sondern in ein eigenes,
   höheres (600/min je Absender), damit eine erste Rezeptliste mit vielen Bildern nicht in `429` läuft. Gezählt wird in
   Fenstern von 10 s (je 100): Eine noch nicht gesendete Antwort belegt etwa 1 MB, und 600 auf einmal beendeten den
   Server bei `-Xmx256m` mit `OutOfMemoryError` (gemessen in Phase 10a).
7. **Speichern im Editor:** erst Rezept speichern (`POST`/`PUT` wie bisher), danach Bild hochladen bzw. löschen. Schlägt
   nur das Bild fehl, bleibt das Rezept gespeichert und die App meldet es (REQ-MEAL-075).
8. **Nachholen** ist eine Eltern-Aktion in der App: nacheinander je Rezept ohne Bild mit Quell-URL WebView → `image` →
   Download → Verkleinern → `PUT`. Der Server merkt sich keine Fehlversuche; neue Läufe versuchen es erneut.

## Alternativen

- **Pi lädt die Bild-URL selbst:** würde beim CDN derzeit funktionieren, bricht aber ADR-0012 (kein ausgehender
  Internetzugriff des Backends, Angriffsfläche SSRF) und hilft beim Nachholen nicht, weil die URL nur in der per
  WebView gelesenen Seite steht.
- **Nur die externe URL speichern:** Bilder verschwinden oder ändern sich mit der Quelle, offline/ohne Internet keine
  Bilder; vom Anwender verworfen.
- **Dateien unter `./data/recipe-images/`:** spart DB-Größe, aber die DB-Backups enthalten die Bilder nicht, Löschen
  muss separat konsistent gehalten werden, Pfade sind eine zusätzliche Fehler-/Sicherheitsquelle.
- **Vorschaubild zusätzlich erzeugen (Server oder App):** weniger Daten für Listen, aber doppelte Speicherung und API;
  ein 1024-px-JPEG mit App-Cache reicht (YAGNI).
- **Bilder base64 in den JSON-Antworten:** bläht Rezeptlisten auf, kein HTTP-Caching.
- **Eigener Bild-Lader statt Coil:** weniger Abhängigkeiten, aber Speicher-/Disk-Cache, Unterabtastung und
  Compose-Integration müssten nachgebaut werden.

## Konsequenzen

- Neue Flyway-Migration im Modul `meals` (nächste freie Nummer, derzeit V16). Die DB wächst um die Bildgröße; die
  Backups vor Migrationen (`VACUUM INTO`, letzte 10) wachsen entsprechend (~10 × 10 MB, unkritisch).
- OpenAPI-Version steigt (Minor); ältere Apps ignorieren die neuen Felder.
- Ein Bild belegt beim Upload bzw. Abruf bis ~1 MB Heap je Anfrage; bei 256 MB Heap und einer Familie unkritisch.
- Die App bekommt Coil 3 (OkHttp-Netzwerkmodul) als Abhängigkeit sowie Kamera/Fotoauswahl (Photo Picker,
  `TakePicture` mit `FileProvider`, keine Speicherberechtigung).
- Zwei HTTP-Clients in der App: der gepinnte mit Token für den Pi, ein einfacher ohne Token fürs Internet. Ein Test
  stellt sicher, dass externe Downloads nie den `Authorization`-Header tragen.
- Ändert die Quelle ihr Bild-CDN oder sperrt Downloads, bleibt der Platzhalter; Eltern können ein eigenes Foto setzen.
