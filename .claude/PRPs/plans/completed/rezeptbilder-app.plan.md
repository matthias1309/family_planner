# Plan: Rezeptbilder — App (Phase 10b)

## Summary
Die App zeigt Rezeptbilder klein in Rezeptauswahl, Rezeptliste und Wochenplan und groß in Rezept-/Kochansicht, mit
einheitlichem Platzhalter und begrenztem Disk-Cache (Coil 3, 50 MB). Beim Import liest sie das schema.org-`image`,
lädt es über einen Client **ohne Token**, verkleinert es auf ≤ 1024 px JPEG und lädt es nach dem Speichern hoch.
Eltern können im Rezept-Editor ein Foto aufnehmen oder wählen, ersetzen oder löschen (ADR-0020).

## User Story
Als kochendes Kind oder Elternteil möchte ich zu jedem Rezept ein Bild sehen, und als Elternteil Bilder beim Import
übernehmen oder selbst fotografieren, damit wir Gerichte schneller wiedererkennen und auswählen.

## Problem → Solution
Rezepte sind reine Textzeilen; der Import verwirft das Bild → Bilder überall, wo Rezepte/Gerichte erscheinen; Import
übernimmt Bild; Eltern-Fotos; Cache für offline.

## Metadata
- **Complexity**: Large
- **Source PRD**: `docs/01-requirements/meals.prd.md`
- **PRD Phase**: 10b — Rezeptbilder App (REQ-MEAL-070–077, 080; ADR-0020)
- **Estimated Files**: ~25
- **Voraussetzung**: 10a gemergt (`api/openapi.yaml` 0.12.0 mit `imageId`, `recipeImageId`, `…/image`), Backend auf der
  Testinstanz (ADR-0015) deployt.

---

## UX Design

### Before
```
Rezept wählen                     Wochenplan Di
┌──────────────────────────┐      ┌───────────────────────────┐
│ Lauch-Carbonara        › │      │ Lauch-Carbonara           │
│ 4 Portionen              │      │ Koch: Kind A              │
└──────────────────────────┘      └───────────────────────────┘
```

### After
```
Rezept wählen                     Wochenplan Di                  Rezeptansicht
┌──────────────────────────┐      ┌───────────────────────────┐  ┌──────────────────────┐
│ [🖼 56dp] Lauch-Carbonara│      │ [🖼 48dp] Lauch-Carbonara │  │ [  Bild volle Breite ]│
│           4 Portionen  › │      │           Koch: Kind A    │  │ Lauch-Carbonara       │
│ [🍽 ]     Linsensuppe   ›│      └───────────────────────────┘  └──────────────────────┘
└──────────────────────────┘
Rezept-Editor (Eltern): [Bildvorschau] [Foto aufnehmen] [Foto wählen] [Bild entfernen]
```

### Interaction Changes
| Touchpoint | Before | After | Notes |
|---|---|---|---|
| Rezeptauswahl / Rezeptliste (`RecipeListScreen`, `pick` true/false) | Name + Portionen | + quadratisches Bild 56 dp links | eine Zeilen-Komponente für beide (REQ-MEAL-070/071) |
| Wochenplan (`WeekPlanScreen.PlanDayContent`) | Name, Koch, Zutaten | + Bild 48 dp, nur bei Gericht | offener Tag ohne Bild (REQ-MEAL-073) |
| Rezept-/Kochansicht (`RecipeScreen`) | Titel oben | Bild volle Breite (16:9, `ContentScale.Crop`) über dem Titel; ohne Bild flacher Platzhalter (REQ-MEAL-072) | |
| Rezept-Editor (Eltern) | kein Bild | Vorschau + „Foto aufnehmen“, „Foto wählen“, „Bild entfernen“ (REQ-MEAL-076) | Kinder kommen nicht in den Editor |
| Import | kein Bild | Vorschau des Seitenbilds im Editor (REQ-MEAL-075) | |
| Speichern | Rezept speichern | Rezept speichern, danach Bild hochladen/löschen; Fehler nur am Bild → Hinweis, Rezept bleibt gespeichert | |

---

## Mandatory Reading

| Priority | File | Lines | Why |
|---|---|---|---|
| P0 | `docs/02-architecture/adr/0020-recipe-images.md` | all | Entscheidungen (zwei Clients, 1024 px, Coil, Cache-Key) |
| P0 | `api/openapi.yaml` | Pfad `…/recipes/{recipeId}/image`, `RecipeSummary`, `Recipe`, `Dish` | Vertrag aus 10a |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeEditViewModel.kt` | all | State/Events, Import, Speichern |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/JsonLdRecipeReader.kt` | 63–120 | `toSourceRecipe`, `strings()` — hier `image` lesen |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/RecipeImport.kt` | all | `SourceRecipe`, `ImportRecipeUseCase`, `toInput` |
| P0 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipes/RecipeListScreen.kt` | 85, 107–122 | `RecipeRow` (Auswahl + Liste) |
| P0 | `android/core/data/src/main/kotlin/de/familyplanner/android/core/data/network/NetworkModule.kt` | all | gemeinsamer `OkHttpClient` mit `AuthInterceptor` |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/plan/WeekPlanScreen.kt` | 295–335 | Tag-Inhalt |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeScreen.kt` | all | Rezept-/Kochansicht |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/Models.kt`, `domain/plan/Models.kt` | all / 11–30 | Domänenmodelle |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/Mappers.kt`, `RemoteRecipeRepository.kt` | all | API ↔ Domäne, `apiCall` |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/plan/StoredPlan.kt` | all | Offline-Cache-Format (Defaults für Abwärtskompatibilität) |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/domain/recipe/UseCases.kt` | 36–82 | `SaveRecipeUseCase` mit Listen-Cache |
| P1 | `android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/MealsModule.kt` | 88–196 | Koin |
| P1 | `android/app/src/main/res/xml/network_security_config.xml`, `data_extraction_rules.xml` | all | Pi-Zertifikat nur für `planner.home.arpa`; Internet nutzt System-CAs |
| P2 | `android/feature/meals/src/test/kotlin/de/familyplanner/android/feature/meals/fakes/RecipeFakes.kt`, `ImportFakes.kt` | all | Fakes |
| P2 | `android/feature/meals/src/test/kotlin/.../data/JsonLdRecipeReaderTest.kt`, `ui/RecipeViewModelsTest.kt`, `ui/RecipeScreensTest.kt` | all | Testmuster (Robolectric/Compose) |
| P2 | `.claude/PRPs/plans/completed/rezept-notizen-app.plan.md` | all | Vorgänger, Abnahme-Checkliste in `android/README.md` |

## External Documentation

| Topic | Source | Key Takeaway |
|---|---|---|
| Coil 3 Compose | https://coil-kt.github.io/coil/compose/ | `AsyncImage(model = ImageRequest.Builder(ctx).data(url).memoryCacheKey(k).diskCacheKey(k).build(), placeholder/error = Painter)`; Abhängigkeiten `io.coil-kt.coil3:coil-compose` + `coil-network-okhttp` (Version beim Umsetzen auf aktuelle 3.x prüfen) |
| Coil 3 Netz | https://coil-kt.github.io/coil/network/ | `OkHttpNetworkFetcherFactory(callFactory = { okHttpClient })` — eigenen (gepinnten, Token-)Client übergeben |
| Coil 3 Cache | https://coil-kt.github.io/coil/image_loaders/ | `DiskCache.Builder().directory(context.cacheDir.resolve("recipe_images")).maxSizeBytes(50L * 1024 * 1024)` |
| Photo Picker | https://developer.android.com/training/data-storage/shared/photopicker | `ActivityResultContracts.PickVisualMedia(ImageOnly)`, keine Speicherberechtigung |
| Kamera | https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicture | Ziel-URI über `FileProvider` im Cache-Ordner; keine `CAMERA`-Permission nötig, solange sie nicht im Manifest steht |
| Verkleinern | https://developer.android.com/topic/performance/graphics/load-bitmap | `BitmapFactory.Options.inJustDecodeBounds` + `inSampleSize`, danach `Bitmap.createScaledBitmap`, `compress(JPEG, 80)`; Ausrichtung aus EXIF (`androidx.exifinterface`) vor dem Neukodieren anwenden |
| REWE-JSON-LD (geprüft 2026-12-07) | ADR-0020 | `image` ist Liste von Strings; `c.rewe-static.de` liefert JPEG an einfache Clients |

---

## Patterns to Mirror

### VIEWMODEL (State + Events)
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/ui/recipe/RecipeEditViewModel.kt:25-50, 95-107
```kotlin
data class RecipeEditUiState(
    val recipeId: String?,
    ...
    val isBusy: Boolean = false,
    val error: AppError? = null,
) { val canSave: Boolean get() = !isLoading && ... }
sealed interface RecipeEditEvent { data object Save : RecipeEditEvent ... }
    fun onEvent(event: RecipeEditEvent) { when (event) { ... } }
```

### IMPORT / SOURCE
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/JsonLdRecipeReader.kt:63-82
```kotlin
private fun toSourceRecipe(obj: JsonObject): SourceRecipe? {
    if (!isRecipe(obj)) return null
    ...
    return SourceRecipe(name, servings(obj["recipeYield"]), ingredients, steps(obj["recipeInstructions"], 0))
}
private fun strings(element: JsonElement?): List<String> = when (element) { is JsonPrimitive -> … is JsonArray -> … else -> emptyList() }
```

### ERROR_HANDLING (Fehler fangen, nie abstürzen)
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/WebRecipeSource.kt:20-32
```kotlin
    @Suppress("TooGenericExceptionCaught")
    private suspend fun loadScripts(url: String): List<String>? =
        try { loader.ldJsonScripts(url) }
        catch (e: CancellationException) { throw e }
        catch (@Suppress("SwallowedException") e: RuntimeException) { null }
```
Netzfehler zum Pi über `apiCall`/`apiCallNoContent` → `ApiResult.Failure(AppError)` (`core/data/ApiCall.kt`).

### REPOSITORY
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/recipe/RemoteRecipeRepository.kt:20-33
```kotlin
    override suspend fun list(): ApiResult<List<RecipeSummary>> =
        apiCall(json, { meals.listRecipes() }) { response -> response.data?.mapAllOrNull { it.toDomain() } }
    override suspend fun delete(recipeId: String): ApiResult<Unit> = apiCallNoContent(json) { meals.deleteRecipe(recipeId) }
```

### CACHE-FORMAT (abwärtskompatibel per Default)
// SOURCE: android/feature/meals/src/main/kotlin/de/familyplanner/android/feature/meals/data/plan/StoredPlan.kt:38-50
```kotlin
@Serializable
data class StoredDish(
    ...
    // Defaults: Cache-Dateien aus 3b (ohne diese Felder) bleiben lesbar; dort gab es nur Elterngerichte.
    val status: String = "APPROVED",
    val cookedAtMillis: Long? = null,
)
```

### TEST_STRUCTURE
Fakes statt Mocks (`fakes/RecipeFakes.kt` `FakeRecipeRepository`, `fakes/ImportFakes.kt` `FakePageScriptLoader`);
JSON-LD-Fixtures in `JsonLdRecipeReaderTest`; Compose-Tests mit Robolectric (`RecipeScreensTest`);
Netzwerk mit `mockwebserver` (`RemoteRecipeRepositoryTest`). Testnamen mit REQ-ID in Backticks.

---

## Files to Change

| File | Action | Justification |
|---|---|---|
| `android/gradle/libs.versions.toml`, `android/feature/meals/build.gradle.kts` | UPDATE | Coil 3 (`coil-compose`, `coil-network-okhttp`), `androidx.exifinterface` |
| `android/core/data/.../network/NetworkModule.kt` | UPDATE | `named("external")` `OkHttpClient` ohne Interceptors (Zeitlimits) |
| `feature/meals/.../domain/recipe/Models.kt` | UPDATE | `imageId` in `RecipeSummary`/`Recipe`; `SourceRecipe.imageUrl` |
| `feature/meals/.../domain/plan/Models.kt` | UPDATE | `Dish.recipeImageId` |
| `feature/meals/.../domain/recipe/RecipeImages.kt` | CREATE | `RecipeImageRepository`-Interface, `ImageBytes`, Use-Cases (`SetRecipeImageUseCase`, `DeleteRecipeImageUseCase`), `ImageDownloader`-/`ImageShrinker`-Interfaces |
| `feature/meals/.../data/recipe/JsonLdRecipeReader.kt` | UPDATE | `image` lesen |
| `feature/meals/.../domain/recipe/RecipeImport.kt` | UPDATE | `RecipeInput.imageUrl` durchreichen |
| `feature/meals/.../data/recipe/HttpImageDownloader.kt` | CREATE | externer Download mit Grenzen |
| `feature/meals/.../data/recipe/JpegShrinker.kt` | CREATE | Dekodieren/Drehen/Skalieren/JPEG |
| `feature/meals/.../data/recipe/RemoteRecipeImageRepository.kt` | CREATE | PUT/DELETE zum Pi |
| `feature/meals/.../data/recipe/Mappers.kt`, `data/plan/*Mappers*`, `data/plan/StoredPlan.kt` | UPDATE | neue Felder, Cache-Default |
| `feature/meals/.../ui/image/RecipeImage.kt` | CREATE | `RecipeThumbnail`, `RecipeHeaderImage`, `RecipeImagePlaceholder`, URL-Bau |
| `feature/meals/.../ui/image/RecipeImageLoader.kt` | CREATE | Coil-`ImageLoader` (Koin-`single`) |
| `feature/meals/.../ui/recipes/RecipeListScreen.kt` | UPDATE | Bild in `RecipeRow` |
| `feature/meals/.../ui/plan/WeekPlanScreen.kt` | UPDATE | Bild am Tag |
| `feature/meals/.../ui/recipe/RecipeScreen.kt` | UPDATE | Kopfbild |
| `feature/meals/.../ui/recipe/RecipeEditViewModel.kt`, `RecipeEditScreen.kt`, neu `RecipeImageSection.kt` | UPDATE/CREATE | Bildauswahl, Speichern |
| `feature/meals/src/main/AndroidManifest.xml` (+ `res/xml/recipe_image_paths.xml`) | UPDATE/CREATE | `FileProvider` für Kamera |
| `feature/meals/.../MealsModule.kt` | UPDATE | Koin |
| `feature/meals/src/main/res/values/strings.xml` | UPDATE | Texte |
| Tests (siehe Testing Strategy) | CREATE/UPDATE | TDD |
| `android/README.md`, `docs/03-design/meals.md`, `docs/04-verification/traceability.md`, `docs/01-requirements/meals.prd.md` | UPDATE | Abnahme-Checkliste, V-Modell |

## NOT Building

- „Bilder nachholen“ und Liste „ohne Bild“ (10c) — aber Downloader/Shrinker/Upload hier so bauen, dass 10c sie nutzt.
- Bildbearbeitung (Zuschneiden, Drehen per Hand, Filter), mehrere Bilder je Rezept.
- Rezepte offline lesen (Backlog); nur Bilder im Cache.
- Änderungen am Backend.

---

## Step-by-Step Tasks

### Task 1: Abhängigkeiten und Clients
- **ACTION**: Coil 3 + ExifInterface in `libs.versions.toml` (`coil = "3.x"`, aktuelle stabile Version prüfen;
  `exifinterface`), in `feature/meals/build.gradle.kts` `implementation`. `NetworkModule.kt`:
  `fun createExternalHttpClient(): OkHttpClient` — **neuer** Builder (nicht `newBuilder()` des Pi-Clients, der würde
  die Interceptors mitkopieren), Zeitlimits connect 5 s / read 15 s / call 30 s, `followRedirects(true)`;
  Koin `single(named(EXTERNAL_HTTP_CLIENT)) { createExternalHttpClient() }`.
- **GOTCHA**: `network_security_config.xml` pinnt nur `planner.home.arpa`; für andere Hosts gelten System-CAs —
  externe Downloads funktionieren ohne weitere Konfiguration. Kein Cleartext (http) — `http://`-Bild-URLs auf
  `https://` umschreiben oder verwerfen (Test).
- **VALIDATE**: Test `external client has no auth interceptor` (MockWebServer: Request ohne `Authorization`-Header, auch
  wenn eine Session existiert). REQ-Bezug: ADR-0020 Konsequenzen.

### Task 2: Domäne und Mapper
- **ACTION**: `RecipeSummary(…, val imageId: String? = null)`, `Recipe(…, val imageId: String? = null)`,
  `Dish(…, val recipeImageId: String? = null)`, `SourceRecipe(…, val imageUrl: String? = null)`,
  `RecipeInput(…, val imageUrl: String? = null)`. Mapper `ApiRecipeSummary.toDomain()`, `ApiRecipe.toDomain()`,
  Dish-Mapper (in `data/plan`) übernehmen die Felder. `StoredDish.recipeImageId: String? = null` (+ `toStored`/
  Rückweg) — **`CACHE_VERSION` nicht erhöhen**, der Default hält alte Dateien lesbar. `SaveRecipeUseCase` schreibt
  `imageId` des gespeicherten Rezepts in den Listen-Cache (`UseCases.kt:56`).
- **VALIDATE**: Mapper-Tests (`RemoteRecipeRepositoryTest` mit JSON inkl. `imageId`; Plan-Mapper mit `recipeImageId`;
  `PlanCacheSerializer`-Test: alte Datei ohne Feld bleibt lesbar).

### Task 3: JSON-LD-Bild lesen (REQ-MEAL-075)
- **ACTION**: In `JsonLdRecipeReader.kt` `imageUrl(obj["image"], depth)`:
  Zeichenkette → sie selbst; Array → erstes brauchbares Element (rekursiv, Tiefe begrenzt mit `JSON_LD_DEPTH_MAX`);
  Objekt (`ImageObject`) → `url` bzw. `contentUrl`; nur `https://` (oder `http://` → als `https://` versuchen),
  max. 1000 Zeichen; sonst `null`. Relative URLs ignorieren (YAGNI).
- **MIRROR**: IMPORT / SOURCE.
- **VALIDATE**: `JsonLdRecipeReaderTest`: `REQ-MEAL-075 reads image from string`, `… from list of strings (REWE)`,
  `… from ImageObject url`, `… ignores non-http and missing image`. REWE-Fixture um
  `"image":["https://c.rewe-static.de/34401800/2/34401800.png?impolicy=recipe-detail-page-header", "…"]` ergänzen.

### Task 4: Download und Verkleinern (REQ-MEAL-077)
- **ACTION**: Interfaces in `domain/recipe/RecipeImages.kt`:
  ```kotlin
  /** Lädt ein fremdes Bild; null = nicht ladbar (kein Netz, kein Bild, zu groß). Nie mit Token (ADR-0020). */
  interface ImageDownloader { suspend fun download(url: String): ByteArray? }
  /** Dekodiert beliebige Bildbytes/URIs, dreht nach EXIF, skaliert auf ≤ 1024 px, JPEG 80 %, ohne Metadaten; null = nicht dekodierbar. */
  interface ImageShrinker { suspend fun shrink(bytes: ByteArray): ByteArray?; suspend fun shrink(uri: android.net.Uri): ByteArray? }
  object RecipeImageLimits { const val EDGE_MAX_PX = 1024; const val JPEG_QUALITY = 80; const val UPLOAD_BYTES_MAX = 1_048_576; const val DOWNLOAD_BYTES_MAX = 10L * 1024 * 1024 }
  ```
  (Den `Uri`-Overload in eine Android-nahe Klasse legen, wenn `domain` frei von Android bleiben soll — Muster im Modul
  prüfen; sonst Bytes über `ContentResolver` in `data` lesen.)
  `HttpImageDownloader(external: OkHttpClient)`: GET, Status 2xx, `Content-Type` beginnt mit `image/`,
  `Content-Length`/gelesene Bytes ≤ `DOWNLOAD_BYTES_MAX` (Body mit `source().readByteArray`-Grenze lesen), alle
  `IOException` → `null`, `CancellationException` weiterwerfen; Aufruf auf `Dispatchers.IO`.
  `JpegShrinker(context)`: `inJustDecodeBounds`, `inSampleSize` so, dass die lange Kante ≥ 1024 bleibt, dann exakt
  skalieren, EXIF-Ausrichtung anwenden, `compress(JPEG, 80)`; ist das Ergebnis > 1 MB, mit Qualität 70/60 erneut
  (Schleife mit Konstante), sonst `null`. `Bitmap.recycle()` in `finally`. Läuft auf `Dispatchers.Default`.
- **GOTCHA**: `OutOfMemoryError` bei Riesenbildern wird durch `inSampleSize` vermieden — nie das volle Bild dekodieren.
  `BitmapFactory` gibt bei kaputten Daten `null` zurück (keine Exception) → `null`.
- **VALIDATE**: `HttpImageDownloaderTest` (MockWebServer: 200 JPEG → Bytes; 404 → null; `text/html` → null;
  > Grenze → null; kein `Authorization`-Header). `JpegShrinkerTest` (Robolectric mit Native Graphics wie
  `AvatarImageSpikeTest`): 3000×2000 → lange Kante 1024, Ergebnis beginnt mit `FF D8 FF`, ≤ 1 MB; kaputte Bytes →
  null (`REQ-MEAL-077 …`). EXIF-GPS weg: JPEG mit GPS-Tag → Ergebnis ohne GPS (`REQ-MEAL-076 …`).

### Task 5: Upload-Repository
- **ACTION**: `RecipeImageRepository` (domain): `suspend fun upload(recipeId: String, jpeg: ByteArray): ApiResult<String>`
  (neue `imageId`), `suspend fun delete(recipeId: String): ApiResult<Unit>`. `RemoteRecipeImageRepository(meals: MealsApi, json)`:
  generierte Methoden `saveRecipeImage`/`deleteRecipeImage` nutzen, Body
  `jpeg.toRequestBody("image/jpeg".toMediaType())`. Erzeugt der Generator unbrauchbare Signaturen (siehe Bericht 10a),
  eine kleine handgeschriebene Retrofit-Schnittstelle `RecipeImageApi` im Modul anlegen (`@PUT`, `@Body RequestBody`,
  `@DELETE`) und im Plan-Bericht begründen.
  Use-Cases: `SetRecipeImageUseCase(repo, shrinker, cache)` → shrink → upload → Listen-Cache-Eintrag `imageId`
  aktualisieren; `DeleteRecipeImageUseCase`.
- **VALIDATE**: `RemoteRecipeImageRepositoryTest` (MockWebServer: Methode `PUT`, Content-Type `image/jpeg`, Body gleich;
  403 → `AppError.Forbidden`; DELETE 204 → Success).

### Task 6: Bild-Komponenten und Loader (REQ-MEAL-070–074, 080)
- **ACTION**: `ui/image/RecipeImageLoader.kt`: Koin-`single { ImageLoader.Builder(ctx).components { add(OkHttpNetworkFetcherFactory(callFactory = { get<OkHttpClient>() })) }.diskCache { … recipe_images, 50 MB }.build() }`
  (der **Pi**-Client mit Token). `ui/image/RecipeImage.kt`:
  - `fun recipeImageUrl(baseUrl: String, recipeId: String, imageId: String) = "$baseUrl/api/v1/meals/recipes/$recipeId/image?v=$imageId"`
    (`ServerConfig.baseUrl` aus `core:data`).
  - `@Composable RecipeThumbnail(recipeId: String, imageId: String?, size: Dp, modifier)` — `imageId == null` →
    Platzhalter; sonst `AsyncImage(…, memoryCacheKey = imageId, diskCacheKey = imageId, placeholder = error =
    Platzhalter-Painter, contentScale = Crop)`, abgerundete Ecken (8 dp), `contentDescription = null` (Name steht daneben).
  - `RecipeHeaderImage(recipeId, imageId)` — 16:9, volle Breite; ohne Bild flacher Platzhalter (Höhe 56 dp).
  - `RecipeImagePlaceholder` — Material-Icon `Icons.Outlined.Restaurant` (o. ä. aus `material-icons-core`; falls nicht
    enthalten, `Icons.Default.Fastfood`/eigenes Vektor-Asset) auf `MaterialTheme.colorScheme.surfaceVariant`.
  `ImageLoader` per `CompositionLocal` oder Koin-`koinInject()` in die Komponenten geben (nicht global setzen, damit
  Tests einen Fake nutzen können).
- **GOTCHA**: Feste Größe vor dem Laden (kein Springen, REQ-MEAL-070). Offline: Coil liefert aus Disk-Cache, wenn der
  Schlüssel passt; Netzwerkfehler → Platzhalter (REQ-MEAL-074/080). Cache-Ordner liegt in `cacheDir` (nicht im
  Cloud-Backup).
- **VALIDATE**: Compose-Test `REQ-MEAL-074 recipe without image shows placeholder`; Unit-Test `recipeImageUrl`.

### Task 7: Bilder in Auswahl, Liste, Wochenplan, Rezeptansicht
- **ACTION**:
  - `RecipeListScreen.RecipeRow`: `RecipeThumbnail(recipe.id, recipe.imageId, 56.dp)` vor der Text-Spalte,
    `Spacer(12.dp)` (gilt für `pick = true` → REQ-MEAL-070 und Liste → REQ-MEAL-071).
  - `WeekPlanScreen` Tag-Inhalt: bei `dish != null` Row mit `RecipeThumbnail(dish.recipeId ?: "", dish.recipeImageId, 48.dp)`
    links (ohne `recipeId` → Platzhalter); offener Tag unverändert (REQ-MEAL-073).
  - `RecipeScreen`: `RecipeHeaderImage` über dem Titel (Rezept- und Kochansicht nutzen denselben Screen, REQ-MEAL-072).
- **GOTCHA**: `WeekPlanScreen.kt` hat 362 Zeilen — Bild-Row als eigene private Composable, Datei bleibt < 400.
  Offline-Plan (gespeicherter Stand) zeigt Bilder aus dem Cache, Rezept-Link bleibt wie bisher ausgeblendet.
- **VALIDATE**: `RecipeScreensTest`: `REQ-MEAL-070 picker rows show thumbnail or placeholder`,
  `REQ-MEAL-072 recipe view shows header image`; WeekPlan-Screen-Test `REQ-MEAL-073 dish from recipe shows image,
  open day shows none`.

### Task 8: Editor — Bild beim Import und eigenes Foto (REQ-MEAL-075/076)
- **ACTION**: `RecipeEditUiState` erweitern:
  ```kotlin
  /** Was beim Speichern mit dem Bild passiert. */
  sealed interface ImageChoice { data object Keep; data object Remove; data class Import(val url: String); data class Local(val uri: Uri) }
  val imageId: String? = null,           // vorhandenes Bild (Bearbeiten)
  val imageChoice: ImageChoice = ImageChoice.Keep,
  val imageWarning: Boolean = false,     // Rezept gespeichert, Bild nicht
  ```
  Events `PhotoPicked(uri)`, `RemoveImage`. `withImport` setzt `ImageChoice.Import(input.imageUrl)` wenn vorhanden.
  Vorschau: `Keep` + `imageId` → `RecipeThumbnail` groß; `Import` → `AsyncImage` mit **externem** Loader (eigener
  Coil-`ImageLoader` mit dem externen Client, ohne Disk-Cache) — oder einfacher: beim Import das Bild sofort
  herunterladen + verkleinern und als `ImageChoice.Ready(bytes)` halten (empfohlen: ein Pfad für Vorschau und Upload,
  kein zweiter Loader; Vorschau per `BitmapFactory.decodeByteArray` → `asImageBitmap()`).
  Speichern: wie bisher `recipes.save(...)`; bei Erfolg je nach Auswahl `SetRecipeImageUseCase`/`DeleteRecipeImageUseCase`;
  Fehler nur dort → `isDone = true` und `imageWarning = true` (Hinweis-Text, Screen schließt erst nach „OK“), damit das
  Rezept nicht doppelt angelegt wird.
  `RecipeImageSection.kt` (eigene Datei, `RecipeEditScreen` bleibt klein): Vorschau, Buttons „Foto aufnehmen“
  (`TakePicture` in eine `FileProvider`-URI unter `cacheDir/camera/`), „Foto wählen“ (`PickVisualMedia(ImageOnly)`),
  „Bild entfernen“.
  Manifest: `<provider android:name="androidx.core.content.FileProvider" android:authorities="${applicationId}.recipeimages" android:exported="false" android:grantUriPermissions="true">` mit `res/xml/recipe_image_paths.xml` (`<cache-path name="camera" path="camera/"/>`).
- **GOTCHA**: Nur Eltern sehen den Editor (`load()` setzt für Kinder `Forbidden`) — kein zusätzlicher Rollen-Check
  nötig, aber Server-403 korrekt anzeigen. Kamera-Datei nach dem Upload löschen. `DishEditViewModel` ist nicht betroffen.
- **VALIDATE**: `RecipeEditViewModelTest`/`RecipeViewModelsTest`: `REQ-MEAL-075 imported image is uploaded after save`,
  `REQ-MEAL-075 image upload failure keeps recipe and warns`, `REQ-MEAL-075 removing imported image saves without image`,
  `REQ-MEAL-076 picked photo replaces existing image`, `REQ-MEAL-076 remove deletes existing image`,
  `REQ-MEAL-075 page without image imports as before`.

### Task 9: Koin, Texte, Doku
- **ACTION**: `MealsModule.kt`: Downloader, Shrinker, Repository, Use-Cases, `ImageLoader`; ViewModel-Konstruktoren.
  `strings.xml`: „Foto aufnehmen“, „Foto wählen“, „Bild entfernen“, „Rezept gespeichert, Bild konnte nicht
  übernommen werden.“, „Bild konnte nicht gelesen werden.“
  `android/README.md`: Abnahme-Checkliste „Phase 10b“ (Import Lauch-Carbonara zeigt Foto; Foto aufnehmen; Kind sieht
  Bilder, aber keine Buttons; Flugmodus: Wochenplan zeigt geladene Bilder; Bild ersetzen → überall neu).
  `docs/03-design/meals.md` Abschnitt „Rezeptbilder (Phase 10b)“; Traceability REQ-MEAL-070–077/080 App-Spalten;
  PRD-Tabelle 10b „umgesetzt“; Plan nach `completed/`.
- **VALIDATE**: `MealsModuleTest` (Koin `verify`) grün.

---

## Testing Strategy

### Unit Tests

| Test | Input | Expected Output | Edge Case? |
|---|---|---|---|
| `JsonLdRecipeReaderTest` | `image` als String/Liste/ImageObject/fehlt | URL bzw. null | ja |
| `HttpImageDownloaderTest` | 200 JPEG / 404 / HTML / zu groß | Bytes / null | ja |
| `HttpImageDownloaderTest` | Session vorhanden | kein `Authorization`-Header | ja |
| `JpegShrinkerTest` | 3000×2000 PNG | JPEG, lange Kante 1024, ≤ 1 MB | |
| `JpegShrinkerTest` | kaputte Bytes | null | ja |
| `RemoteRecipeImageRepositoryTest` | PUT/DELETE, 403 | Success / Forbidden | ja |
| `RecipeEditViewModelTest` | Import mit Bild, Upload scheitert | Rezept gespeichert, Warnung | ja |
| Compose | Rezept ohne Bild | Platzhalter | |
| Plan-Cache | alte Datei ohne `recipeImageId` | lesbar | ja |

### Edge Cases Checklist
- [x] Kein Bild / leere Liste im JSON-LD
- [x] Riesiges Bild (OOM-Schutz)
- [x] Nicht-Bild-Antwort, Captcha-HTML
- [x] Kein Heimnetz (Platzhalter bzw. Cache)
- [x] Kind (403, keine Buttons)
- [x] Bild ersetzt → neue `imageId`, kein altes Cache-Bild

---

## Validation Commands

### Static Analysis
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug
```
EXPECT: keine neuen Befunde

### Unit Tests
```bash
cd android && ./gradlew :feature:meals:testDebugUnitTest :core:data:testDebugUnitTest
```
EXPECT: alle grün

### Full Test Suite (wie die CI, `android/README.md`)
```bash
cd android && ./gradlew ktlintCheck detekt lintDebug testDebugUnitTest koverVerifyDebug assembleDebug
```
EXPECT: keine Regressionen, Coverage ≥ 80 %

### Manual Validation
- [ ] Abnahme-Checkliste Phase 10b (`android/README.md`) auf Eltern- und Kind-Testhandy gegen die Testinstanz
      (ADR-0015), Backend aus 10a deployt.
- [ ] REWE-Lauch-Carbonara importieren → Foto in Editor, Liste, Auswahl, Wochenplan, Kochansicht.

---

## Acceptance Criteria
- [x] Alle Tasks erledigt
- [x] Validierungsbefehle grün
- [ ] Tests mit REQ-ID im Namen
- [ ] Externe Downloads ohne Token (Test)
- [ ] UI entspricht der Skizze; Platzhalter einheitlich

## Completion Checklist
- [ ] Muster (State/Event-ViewModel, `apiCall`, Fakes) eingehalten
- [ ] Keine Exceptions bis in die UI; `CancellationException` weitergeworfen
- [ ] Konstanten für 1024 px, 80 %, 1 MB, 10 MB, 50 MB, Größen in dp
- [ ] Dateien < 400 Zeilen (`WeekPlanScreen`, `RecipeEditViewModel` ggf. aufteilen)
- [ ] Doku aktualisiert

## Risks
| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Generierter Client kann `image/jpeg` nicht | M | L | eigene Retrofit-Schnittstelle (Task 5) |
| Coil-Version passt nicht zu Kotlin 2.4/Compose-BOM 2026.09 | L | M | aktuelle 3.x wählen; Build prüft |
| Robolectric dekodiert/encodiert Bitmaps nicht realistisch | M | M | Native-Graphics-Modus wie `AvatarImageSpikeTest`; Rest manuell |
| `RecipeEditViewModel` wächst zu stark | M | L | Bildlogik in eigene Klasse `RecipeImageEditor` auslagern |

## Notes
- 10c nutzt `ImageDownloader`, `ImageShrinker`, `SetRecipeImageUseCase` und die JSON-LD-Erweiterung unverändert.
- `dish.recipeImageId` kommt vom Server; die App kopiert nie Bilder in Gerichte.
