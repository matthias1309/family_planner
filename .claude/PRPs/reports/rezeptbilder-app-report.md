# Implementation Report: Rezeptbilder — App (Phase 10b)

## Summary
Die App zeigt Rezeptbilder in Rezeptauswahl, Rezeptliste, Wochenplan und Rezept-/Kochansicht (Coil 3, 50 MB Disk-Cache,
einheitlicher Platzhalter), übernimmt beim Import das schema.org-`image` (Client ohne Token, verkleinert auf ≤ 1024 px
JPEG) und lässt Eltern im Editor ein Foto aufnehmen, wählen oder löschen (REQ-MEAL-070–077, -080; ADR-0020).

## Tasks Completed
Alle 9 Tasks erledigt. Offen ist die manuelle Geräte-Abnahme (`android/README.md`, „Phase 10b“).

## Validation Results
| Level | Status | Notes |
|---|---|---|
| Static Analysis | Pass | `ktlintCheck`, `detekt`, `lintDebug` |
| Unit Tests | Pass | `testDebugUnitTest`: 1304 Tests, 0 Fehler (alle Module) |
| Coverage | Pass | `koverVerifyDebug` |
| Build | Pass | `assembleDebug` |
| Manuell auf Geräten | Offen | nicht ausgeführt, auch nicht im Emulator |

## Deviations from Plan
- **Upload:** eigene Schnittstelle `RecipeImageApi` (`@Body RequestBody`), weil der generierte `saveRecipeImage` eine `File`
  erwartet (wie in 10a festgehalten). Die Länge ist bekannt, der Request ist nie chunked (Test).
- **Cache-Schlüssel:** nur der Disk-Schlüssel ist die `imageId`. Ein eigener Schlüssel im Arbeitsspeicher hätte das
  Kopfbild aus der 56-dp-Vorschau bedienen können.
- **`ImageShrinker`** nimmt eine mehrfach lesbare `ImageSource` statt Bytes/`Uri`: `domain` bleibt frei von Android und
  große Fotos werden nie vollständig in den Speicher gelesen.
- **`ImageChoice`** hat nur `Keep`/`Remove`/`New(jpeg)`: Seitenbild und Foto werden sofort verkleinert (im Plan empfohlen).
- **Offline-Plan:** `StoredDish` speichert neben `recipeImageId` auch `recipeId` (für die Bild-URL).
- **URL:** `ServerConfig.baseUrl` endet schon mit `/`; die Formel aus dem Plan hätte einen doppelten Schrägstrich ergeben.
- **Platzhalter:** eigenes Vektor-Icon, `material-icons-core` enthält kein Besteck.
- Zusätzliche Abhängigkeiten: `activity-compose` im Modul `meals`, `coil-test` für Tests.

## Code-Review (Kotlin) und Security-Review
Kein CRITICAL oder HIGH.

| Befund | Status |
|---|---|
| MEDIUM: Import nach Prozessende überschrieb das Kamerafoto | behoben (Regressionstest) |
| MEDIUM: manueller Import verwarf ein selbst gewähltes Foto | behoben (Regressionstest) |
| MEDIUM: Formularfelder überleben kein Prozessende während der Kamera | offen, bestand schon vorher (kein `SavedStateHandle`) |
| LOW: Speicher voll/keine Kamera-App: Absturz bzw. liegengebliebene Datei | behoben |
| LOW: „Abbrechen“ während des Speicherns verlor das Bild still | Button gesperrt; die System-Zurück-Geste bleibt möglich |
| LOW: langsamer Seitenbild-Download nicht abbrechbar | behoben („Bild entfernen“) |
| LOW: Pixel-Obergrenze, `compress`-Ergebnis, Lesen auf `Dispatchers.IO` | behoben |
| LOW: externer Client prüft keine Zieladressen (blinder `https`-GET ins Heimnetz möglich) | offen, in `docs/03-design/meals.md` notiert |
| LOW: externer Client vertraut für `planner.home.arpa` dem gepinnten Zertifikat (ADR-0020 sagt „ohne“) | offen, notiert |
| LOW: Bild-Cache wird beim Abmelden nicht geleert; verwaiste Kameradateien im Cache möglich | offen |
| LOW: UI ruft `createCameraUri` aus `data` direkt auf; schneller Doppeltipp auf „Foto aufnehmen“ | offen |

**Auf dem Gerät prüfen:** Ein hochkant aufgenommenes HEIC-Foto aus der Galerie könnte doppelt gedreht werden (Decoder und
EXIF); mit Robolectric nicht prüfbar.

## Next Steps
- [ ] Geräte-Abnahme „Phase 10b“ gegen die Testinstanz (Backend aus 10a deployt)
- [ ] Phase 10c: `.claude/PRPs/plans/rezeptbilder-nachholen.plan.md` (nutzt `PrepareRecipeImageUseCase.fromUrl` und `SetRecipeImageUseCase`)
