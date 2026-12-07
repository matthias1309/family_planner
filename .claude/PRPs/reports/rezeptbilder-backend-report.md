# Implementation Report: Rezeptbilder — Backend/API (Phase 10a)

## Summary
OpenAPI 0.12.0 (`…/recipes/{recipeId}/image` mit GET/PUT/DELETE, `RecipeImage*`-Schemas, `imageId` in `RecipeSummary` und
`Recipe`, `recipeImageId` in `Dish`), Flyway V16 `meal_recipe_images` (BLOB), Domäne/Service/Repository/Routen im Modul
`meals`, eigenes Rate-Limit für Bildabrufe, Doku und Traceability (ADR-0020).

## Offene Punkte vom Start
1. **`requestWeight` in Ktor 3.6:** vorhanden (3.6.0, `RateLimitProviderConfig.requestWeight`). Bild-GETs bekommen im
   globalen Limit das Gewicht 0 und zählen nur im benannten Limit `recipe-images` (100 je 10 s). Tests belegen: viele
   Abrufe ohne 429, Abrufe auch bei erschöpftem globalen Limit, eigenes Limit greift auch ohne Token.
2. **OpenAPI-Generatoren für `image/jpeg`:** Beide bauen. Backend nutzt nur die Modelle. Im Android-Client ist
   - `getRecipeImage(...)`: `Response<ResponseBody>` — brauchbar (die App lädt ohnehin über Coil).
   - `saveRecipeImage(...)`: `@Body body: java.io.File` — **nicht brauchbar** (kein Konverter für `File`).
     **Für 10b:** eigene Retrofit-Methode mit `@Body okhttp3.RequestBody` (`image/jpeg`) schreiben.

## Tasks Completed
Alle 11 Tasks erledigt.

## Validation Results
| Level | Status | Notes |
|---|---|---|
| Static Analysis | Pass | `ktlintCheck`, `detekt` |
| Unit Tests | Pass | `RecipeImageRulesTest`, `RecipeImageServiceTest`, `ExposedRecipeImageRepositoryTest` |
| Build / Full suite | Pass | `./gradlew check koverVerify` |
| Integration | Pass | `MealsRecipeImageApiTest`, `RateLimitingTest` |
| Migration | Pass | genau eine V16 (V15 war die letzte) |
| Android | Pass | `:core:api:assemble`, zusätzlich `testDebugUnitTest assembleDebug`; kein App-Code geändert |
| Manuell gegen lokalen Server (Netty) | Pass | Upload/Abruf/Löschen, Kind 403, 1 MB + 1 und 20 MB Body → 400 |

## Deviations from Plan
- Antworten auf `PUT /recipes/{id}` und `POST`/`PUT` eines Gerichts hätten `imageId`/`recipeImageId = null` geliefert, weil
  die Services selbst gebaute Objekte zurückgeben. Behoben in `RecipeService.update` und
  `MealPlanService.validatedRecipeRef` (nutzt jetzt `findById` statt `exists`), mit API-Test.
- Statt `leftJoin` liest ein gemeinsamer Helfer `recipeImageIds` nur `recipe_id, image_id` (für Rezepte und Wochenplan).
- `RECIPE_IMAGE_RATE_LIMIT` liegt in `meals.web`, damit `core` keine Feature-Begriffe kennt.
- Upload verlangt `Content-Length` (kein chunked); ein angekündigt zu großer Body wird gar nicht gelesen.
- Kein `304` bei `If-None-Match` (optional im Plan): der Cache-Schlüssel `imageId` reicht.
- Kein Env-Override für das Bild-Limit, da `AppConfig` auch die anderen Limits nicht aus der Umgebung liest.

## Code-Review
Kein CRITICAL/HIGH/MEDIUM. LOW behoben: kaputter `Content-Type` ergab 500 statt 400 (Regressionstest), Default in
`toDish` entfernt, Tests für `?v=` und für das Limit ohne Token ergänzt. Offen gelassen: `RecipeRepository.exists` hat
keinen Aufrufer im Produktivcode mehr (Test-Fakes nutzen es).

## Security-Review
Kein CRITICAL/HIGH.

| Befund | Status |
|---|---|
| M1: GETs mit kaputter URL-Kodierung umgingen beide Rate-Limits | behoben (enge Ausnahme-Regel, `RateLimitingTest`) |
| M2: abgebrochener Upload ersetzte das Bild durch ein Fragment | behoben (`Content-Length` Pflicht und Abgleich, API-Test) |
| M3: viele gleichzeitige Bild-GETs können den 256-MB-Heap erschöpfen | behoben (100 je 10 s statt 600 je Minute am Stück) |
| L1: das Bild-Limit zählt auch Anfragen ohne Token | bewusst so (begrenzt auch falsche Tokens) |
| L2: Speichern loggte nicht, wer hochgeladen hat | behoben |

**M3:** Mit 600 gleichzeitigen, nie gelesenen Abrufen eines 1-MB-Bildes endete der lokale Server zuverlässig mit
`OutOfMemoryError`. Zuerst versucht: Sperre auf 8 gleichzeitige Abrufe im Handler. Sie wirkt nicht, weil `respondBytes`
zurückkehrt, bevor die Bytes gesendet sind (3 von 3 Läufen abgestürzt), und wurde verworfen. Mit dem 10-s-Fenster:
3 Läufe mit 600 und 6 Wellen zu 100 im Abstand von 10 s ohne Fehler. Gemessen auf dem Mac, nicht auf dem Pi; das Limit
gilt je Absender, mehrere Absender zugleich sind nicht abgedeckt.

Beide Fixes zusätzlich gegen den lokalen Netty-Server geprüft.

## Next Steps
- [ ] PR, danach Phase 10b (`.claude/PRPs/plans/rezeptbilder-app.plan.md`)
- [ ] Nach dem Deploy: Datenbankgröße und Backup vor der Migration in `data/backups/` prüfen
