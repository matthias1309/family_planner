# Moduldesign: `meals` – Anwesenheit, Fristen, Wochenplan, Einreichung, Rezepte & Einkaufsliste

## Abgedeckte Anforderungen

REQ-MEAL-010, REQ-MEAL-011, REQ-MEAL-012, REQ-MEAL-013 (Phase 2), REQ-MEAL-001, REQ-MEAL-032 und – auf der App-Seite
(Phase 3b) – REQ-MEAL-002 (Phase 3) sowie REQ-MEAL-020, -021, -022, -023, -030, -031, -033 (Phase 4, Backend/API) sowie REQ-MEAL-060, -062 und -063 (Server-Anteil: Rezeptsammlung, Rezeptbezug und strukturierte Zutaten am Gericht, Phase 5a; App: Phase 5b) sowie REQ-MEAL-040 und -041 (Server-Anteil: Einkaufsliste, Phase 6a; App: Phase 6b) sowie REQ-MEAL-064 bis -069 (Server-Anteil: Rezept-Notizen, Phase 8a; App: Phase 8b) sowie REQ-MEAL-073, -076, -077 und -080 (Server-Anteil: Rezeptbilder, Phase 10a; App: Phase 10b/10c) sowie REQ-MEAL-081, -082, -084, -085 und der Server-Anteil von -083 (Vor- und Nachspeise, Phase 11a; App: Phase 11b) sowie der Server-Anteil von REQ-MEAL-086, -088, -090, -091 und -092 (Rezepte ordnen & filtern, Phase 12a; App: Phase 12b/12c) sowie der Server-Anteil von REQ-MEAL-093, -094 und -095 (Ernährungsform, Phase 13a; App: Phase 13b) — siehe [meals.prd.md](../01-requirements/meals.prd.md).
Konventionen für Feature-Module: [ADR-0010](../02-architecture/adr/0010-backend-feature-modules.md).
Fristen ohne Fernzugriff: [ADR-0007](../02-architecture/adr/0007-meal-deadlines-without-remote-access.md).
Die Eltern-UI in der App (Phase 2b) steht im Abschnitt „App-Seite (Phase 2b)“, Essensplan und Offline-Cache im Abschnitt
„App-Seite (Phase 3b)“ ([ADR-0011](../02-architecture/adr/0011-app-offline-cache.md)).

## Domänenmodell & Regeln

| Begriff | Definition |
|---|---|
| `ZONE` | `Europe/Berlin` — alle Kalender-/Uhrzeitberechnungen |
| Planwoche (`PlanWeek`) | Montag einer Woche Mo–So; kein Montag → `Validation` |
| Laufende Woche zu Planwoche P | `P − 7 Tage` … `P − 1 Tag` (Fristen liegen hier) |
| Aktuelle Planwoche (zum Zeitpunkt *now*) | `monday(heute in ZONE) + 7 Tage` |
| `AttendancePattern.Always` | an allen Tagen anwesend |
| `AttendancePattern.Alternating` | Wochentyp A/B mit je einer Tagesmenge und einer Referenzwoche (Montag einer A-Woche). Typ von Datum d: `floorMod(WEEKS.between(referenceWeek, monday(d)), 2) == 0` → A, sonst B (gilt auch vor der Referenzwoche). Mindestens ein Tag in A ∪ B. |
| `AttendanceProfile` | `memberId`, `cooks`, `pattern`; nur für Rolle CHILD. Ohne gespeichertes Profil: `cooks=false`, `Always`. |
| `AttendanceException` | Zeitraum `from ≤ to` (inklusive, max. 366 Tage), `PRESENT`/`ABSENT`, Notiz 0–60 Zeichen. Überlappung mit bestehender Ausnahme desselben Kindes → 409. |
| Anwesenheit an Tag d | Ausnahme, die d enthält (`source=EXCEPTION`), sonst Muster (`source=PATTERN`) |
| `DeadlineSettings` | Bestellfrist-Wochentag (Default So), Bestellfrist-Uhrzeit (16:00), Kind-Uhrzeit (16:00), `effectiveFrom` |
| Gültige Einstellungen für P | Eintrag mit größtem `effectiveFrom ≤ P`, sonst Defaults |
| Ändern der Einstellungen (REQ-MEAL-013) | `effectiveFrom = aktuelle Planwoche + 7 Tage`; die gerade geplante Woche behält ihre Frist. Erneutes Ändern überschreibt. |
| Bestellfrist für P | Wochentag der Einstellung in der laufenden Woche, zur eingestellten Uhrzeit, in `ZONE` |
| Kind-Frist für P (REQ-MEAL-012) | nur wenn `cooks`; in P an keinem Tag anwesend → keine Frist; sonst `min(letzter Anwesenheitstag der laufenden Woche zur Kind-Uhrzeit, Bestellfrist)`; in der laufenden Woche nie anwesend → Bestellfrist |

Das Anwesenheitsmodell verallgemeinert den PRD-Wortlaut „Ankunft Di, Abreise Do/So": Wechselmodell mit Woche A = Di–Do und
Woche B = Di–So. Beispiel: Laufende Woche Typ A → letzter Tag Do → Frist **Do 16:00**; Typ B oder `Always` → So → **Bestellfrist**.

„Ab der nächsten Planwoche" (REQ-MEAL-013) heißt: die gerade geplante Woche (Montag nach heute) behält ihre Frist,
neue Werte gelten ab der Woche danach.

## Schnittstellen

Endpunkte siehe `api/openapi.yaml` (Tag `meals`), Lesen für alle Mitglieder, Schreiben nur Eltern:

- `GET /api/v1/meals/profiles`, `PUT /api/v1/meals/profiles/{memberId}`
- `GET|POST /api/v1/meals/profiles/{memberId}/exceptions`, `DELETE /api/v1/meals/exceptions/{exceptionId}`
- `GET|PUT /api/v1/meals/settings`
- `GET /api/v1/meals/weeks/{weekStart}/attendance` (Schnittstelle für Phase 3/4 und die Erinnerungen in Phase 7)
- `GET /api/v1/meals/weeks/{weekStart}/plan` (Wochenplan, alle Mitglieder)
- `POST /api/v1/meals/dishes`, `PUT /api/v1/meals/dishes/{dishId}` (Eltern; Kinder nur eigene Gerichte, Phase 4), `DELETE /api/v1/meals/dishes/{dishId}` (nur Eltern)
- `POST /api/v1/meals/dishes/{dishId}/approval`, `POST …/rejection` (Phase 4, nur Eltern, 204)
- `PUT|DELETE /api/v1/meals/weeks/{weekStart}/cancellations/{memberId}` (Absage und Rücknahme, Kind für sich, Eltern für jedes Kind)
- `GET /api/v1/meals/weeks/{weekStart}/status` (Wochenstatus, alle Mitglieder)
- `GET /api/v1/meals/recipes?query=` (suchen, alle), `GET /api/v1/meals/recipes/{recipeId}` (alle), `POST /api/v1/meals/recipes`, `PUT|DELETE /api/v1/meals/recipes/{recipeId}` (nur Eltern, Phase 5a)
- Gericht (`Dish`) zusätzlich mit `structuredIngredients`, `recipeId`, `servings`; `ingredients: string[]` bleibt als Anzeigetext erhalten

## DB-Tabellen

Migration `V2__meals_attendance.sql`: `meal_attendance_profiles` (Tagesmasken: Bit `dayOfWeek − 1`, Mo = Bit 0),
`meal_attendance_exceptions`, `meal_deadline_settings`. Daten als ISO-Text `yyyy-MM-dd`, Zeitstempel als Epoch-Millis.

Migration `V3__meals_plan.sql`: `meal_dishes` (eindeutiger **Index** auf `meal_date` = ein Gericht je Tag; als Index statt
Constraint, damit Phase 4 ihn ersetzen kann) und `meal_dish_ingredients` (`dish_id`, `position`, `text`; eine Zeile je Zutat).

Migration `V4__meals_submissions.sql`: `meal_dishes` + `status` (Default `APPROVED`), `rejection_reason`, `late`; Index
`(cook_member_id, meal_date)`; Tabelle `meal_cooking_cancellations` (`member_id`, `week_start`, `reason`, `created_at`).

Migration `V5__meals_recipes.sql`: `meal_recipes` (eindeutiger `name_key` = Name in Kleinbuchstaben), `meal_recipe_ingredients`,
`meal_recipe_steps`; `meal_dish_ingredients` + `quantity`, `unit` (Spalte `text` bleibt und bedeutet „Name“); `meal_dishes` + `recipe_id`
(`ON DELETE SET NULL`), `servings`.

## Unit-Testfälle

Siehe `backend/meals/src/test` (Namen beginnen mit der REQ-ID): Always/Alternating inkl. Parität vor der Referenzwoche und
über den Jahreswechsel, Ausnahmen (Überschreiben, Randtage, Überlappung, Länge, Notiz), Fristen (Do/So, Maximum Bestellfrist,
ganz abwesend, nicht kochend, Sommer-/Winterzeit 25.10. und 29.03.), Einstellungen (Defaults, Wirksamkeit ab nächster
Planwoche, Überschreiben, Berliner Zeit), Persistenz gegen echte SQLite.

## Eingabegrenzen

Daten müssen im Jahr 2000–2100 liegen (Datumstexte werden lexikografisch verglichen, siehe `RequestParsing.kt`); Uhrzeiten
genau im Format `HH:mm`. Verletzungen ergeben 400. Eine Frist-Uhrzeit in der Sommerzeit-Lücke (Sonntag 02:00–03:00) wird
von `ZonedDateTime` nach vorn verschoben; praktisch irrelevant.

## Wochenplan & Elterngerichte (Phase 3)

| Begriff | Definition |
|---|---|
| `Dish` | `id`, `date`, `cookId`, `name`, `ingredients` (Liste von Zeilen) |
| Ein Gericht je Tag | Ein Tag hat höchstens ein Gericht (eine Hauptmahlzeit); zweites Gericht oder Verschieben auf einen belegten Tag → 409 |
| `PlanDay` / `WeekPlan` | Woche = genau 7 Tage Mo–So, je Tag Gericht oder `null` („noch offen“, REQ-MEAL-001) |
| Woche lesen | jede Woche (Montag 2000–2100), alle Mitglieder; welche Woche die App zeigt, entscheidet die App (3b) |
| Name | getrimmt, 1–60 Zeichen |
| Zutaten | (ab Phase 5: strukturiert, siehe „Rezepte & strukturierte Zutaten“) Freitext, eine Zeile je Zutat; Zeilen getrimmt, Leerzeilen entfernt, max. 80 Zeichen je Zeile, max. 30 Zeilen (nach dem Entfernen); roh höchstens 100 Zeilen inkl. Leerzeilen, damit die Eingabe begrenzt bleibt |
| Koch/Köchin | muss existieren (404); Elternteil → Regeln dieses Abschnitts, Kind → siehe „Einreichung & Freigabe (Phase 4)“ |
| Ändern | ersetzt Datum, Koch/Köchin, Name, Zutaten vollständig |
| Vergangene Tage | erlaubt, keine Sperre |

Entscheidungen (Anwender 2026-10-18): ein Gericht je Tag; Zutaten bei Elterngerichten optional (Reste, Essen gehen) — Pflicht
erst für Kindergerichte (REQ-MEAL-020); Koch/Köchin frei unter den Eltern wählbar. Zutaten liegen in der DB als eigene Zeilen
(Reihenfolge, späterer Ausbau zu strukturierten Zutaten), in der API als `string[]`. Der zweite Teil von REQ-MEAL-032
(„Zutaten stehen auf der Einkaufsliste“) wird in Phase 6 umgesetzt (Phasenfolge geändert, ADR-0012). Offline-Lesen (REQ-MEAL-002) ist App-Seite (Phase 3b);
die API liefert nur IDs, Namen löst die App über `GET /api/v1/members` auf.

## Einreichung & Freigabe (Phase 4)

Entscheidungen des Anwenders (2026-10-18): Ändern nach der Frist erlaubt und als „nach Frist“ markiert (keine Sperre,
ADR-0007); Absage durch Kind **und** Eltern, Rücknahme möglich; Wochenstatus für **alle** Mitglieder lesbar; Kinder löschen nicht
selbst, sondern sagen nur ab. Backend/API: 4a; App: Abschnitt „App-Seite (Phase 4b)“.

| Begriff | Definition |
|---|---|
| `DishStatus` | `SUBMITTED` („wartet auf Freigabe“), `APPROVED` („freigegeben“), `REJECTED` („abgelehnt“). Bestehende und von Eltern gespeicherte Gerichte sind `APPROVED`. |
| `Dish` (erweitert) | + `status`, `rejectionReason`, `late` |
| `Actor` | `id`, `role` — wer schreibt (aus dem Geräte-Token); liegt in `core.member` |
| Kocht in Woche W | Kind hat in `AttendanceService.week(W)` eine Einreichfrist (`cooks=true` und in W an mind. einem Tag anwesend) |
| Regeln für **jedes** Kindergericht (Kind oder Eltern speichern) | (1) Kind kocht in der Planwoche, sonst 400; (2) Tag ist Anwesenheitstag, sonst 400 (REQ-MEAL-021); (3) mind. eine Zutat, sonst 400 (REQ-MEAL-020); (4) höchstens **ein** Gericht je Kind und Planwoche, sonst 409; (5) keine Absage für Kind+Woche, sonst 409. (4)+(5) atomar im Repository. |
| Kind als Akteur | darf nur `cookId == eigene ID` anlegen und nur eigene Gerichte ändern (sonst 403); Planwoche ≥ aktuelle Planwoche, sonst 400; Löschen: 403 |
| Status beim Speichern | Kind: immer `SUBMITTED`, Ablehnungsgrund gelöscht, `late = jetzt > Einreichfrist` (bei **jedem** Speichern neu). Eltern: immer `APPROVED`, Grund gelöscht; `late` beim Anlegen `false`, beim Ändern übernommen, wenn der Koch gleich bleibt. |
| Elterngericht | Regeln aus Phase 3 unverändert (Zutaten optional, keine Wochen-/Anwesenheitsprüfung) |
| Freigabe / Ablehnung (REQ-MEAL-030) | nur Eltern, nur aus `SUBMITTED`, sonst 409; Ablehnung braucht Begründung (1–200 Zeichen). Abgelehntes Gericht blockiert den Tag, bis das Kind es ändert (→ `SUBMITTED`) oder Eltern es löschen. |
| Absage (REQ-MEAL-023) | `PUT …/cancellations/{memberId}` mit Begründung (1–200); Ziel ist ein Kind, das in der Woche kocht, Woche ≥ aktuelle Planwoche; idempotent; **löscht atomar** das Gericht des Kindes in der Woche samt Zutaten. `DELETE` nimmt die Absage zurück (404 ohne Absage). |
| `dayValid` (REQ-MEAL-021) | beim Lesen berechnet: Kindergericht und Kind an dem Tag laut Anwesenheit (inkl. Ausnahmen) abwesend → `false`. |
| Zustand je Koch | Absage → `CANCELLED`; sonst Gericht der Woche → dessen Status; sonst `NOT_SUBMITTED`. Köche = Kinder, die kochen, plus Kinder mit einem Gericht in der Woche. |
| `WeekStatus` (REQ-MEAL-033) | `openDays`, `cooks`, `orderDeadline`, `readyToOrder = keine offenen Tage ∧ alle Gerichte APPROVED ∧ alle dayValid` |

Statusübergänge:

| Aktion | Akteur | vorher | nachher |
|---|---|---|---|
| anlegen | Kind (eigenes) | – | `SUBMITTED`, `late` berechnet |
| anlegen | Eltern | – | `APPROVED` |
| ändern | Kind (eigenes) | beliebig | `SUBMITTED`, Grund gelöscht, `late` neu |
| ändern | Eltern | beliebig | `APPROVED`, Grund gelöscht |
| freigeben | Eltern | `SUBMITTED` | `APPROVED` |
| ablehnen | Eltern | `SUBMITTED` | `REJECTED` + Grund |
| absagen | Kind / Eltern | Gericht der Woche (beliebig) | gelöscht, Absage gespeichert |
| löschen | Eltern | beliebig | gelöscht |

Freigabe und Ablehnung antworten mit 204 ohne Body; die App lädt Plan und Status danach neu. Benachrichtigungen
(REQ-MEAL-052) und Einkaufsliste (Phase 6) sind nicht Teil von 4a.

## Rezepte & strukturierte Zutaten (Phase 5a)

Architektur und Begründung: [ADR-0012](../02-architecture/adr/0012-recipes-and-rewe-import.md) (Kopie statt Verknüpfung, additive API,
Rezepte nur durch Eltern). Phase 5a ist Backend/API; Oberflächen und Umrechnung: „App-Seite (Phase 5b)“; REWE-Import: Phase 5c.

| Begriff | Definition |
|---|---|
| `Ingredient` | `name`, optional `quantity` (Double) und `unit` |
| `Recipe` | `id`, `name`, `servings`, `ingredients`, `steps`, `sourceUrl`, `createdBy`; `RecipeSummary` = `id`, `name`, `servings` |
| `RecipeRef` | am Gericht: `recipeId` und `servings` („übernommen aus Rezept X für N Portionen“) |
| Anzeigetext | `displayText()`: Menge ohne überflüssige Nullen mit Dezimalkomma, dann Einheit, dann Name, getrennt durch Leerzeichen; fehlende Teile entfallen (`500 g Vollkornspaghetti`, `2,5 Stange(n) Lauch`, `Salz`) |

| Thema | Regel |
|---|---|
| Zutat | `name` 1–80 nach Trim; `unit` nach Trim leer → `null`, sonst ≤ 20; `quantity` `null` oder `0,001 ≤ q ≤ 10000`, gerundet auf 3 Nachkommastellen; höchstens 30 Zutaten |
| Freitextzeilen (alt) | roh ≤ 100 Zeilen, getrimmt, Leerzeilen entfernt → Zutaten nur mit Name |
| Dish-Request | `structuredIngredients` gesetzt → diese gelten, `ingredients` muss leer sein (sonst 400); sonst gelten die Zeilen |
| Rezeptbezug am Gericht | `recipeId` und `servings` nur zusammen (sonst 400); `servings` 1–20; Rezept muss existieren (404); Kinder dürfen `recipeId` setzen |
| Reihenfolge der Prüfungen (Gericht) | 403 fremdes Gericht → 400 Eingaben → 404 Mitglied/Rezept → Kind-Regeln aus Phase 4 → 409 Repository |
| Gericht ändern | ersetzt auch den Rezeptbezug vollständig (fehlt er im Request → `null`) |
| Ältere App (Stand 4b) | Sendet sie beim Ändern genau die Anzeigezeilen des gespeicherten Gerichts zurück (ohne `structuredIngredients`/`recipeId`), bleiben Zutatenstruktur und Rezeptbezug erhalten; bei geänderten Zeilen werden sie ersetzt (Zeilen werden Zutaten nur mit Name, Rezeptbezug entfällt) |
| Mengen am Gericht | Der Server speichert, was kommt; keine Umrechnung auf dem Server |
| Rezept schreiben | nur Eltern (403 „Nur für Eltern“), lesen/suchen alle Mitglieder |
| Rezept-Name | getrimmt, 1–60, eindeutig ohne Groß-/Kleinschreibung (`name_key`), sonst 409 |
| Rezept-Portionen | 1–20, sonst 400 |
| Rezept-Zutaten | mindestens 1, sonst 400 |
| Schritte | roh ≤ 100, getrimmt, leere entfernt, danach ≤ 30, je ≤ 1000 Zeichen; 0 Schritte erlaubt |
| Quell-URL | getrimmt, leer → `null`; ≤ 500; parsebar, Schema `http`/`https`, Host nicht leer, sonst 400 |
| Suche | `query` getrimmt, leer → alle, > 60 → 400; Treffer = Name oder eine Zutat enthält Query (ohne Groß-/Kleinschreibung); Namenstreffer zuerst, jeweils sortiert nach Name (seit Phase 12a) |
| Rezept ändern | ersetzt Inhalt vollständig, `createdBy` bleibt; bestehende Gerichte bleiben unverändert |
| Rezept löschen | löscht Zutaten/Schritte; `meal_dishes.recipe_id` der Gerichte → `NULL`; Gerichte bleiben; unbekannt → 404 |

Der Server lädt nie externe URLs (ADR-0012). Die `servings` eines Gerichts gehen mit dem Rezeptbezug verloren, wenn das Rezept
gelöscht wird (die API liefert dann `servings: null`; die Mengen stehen bereits im Gericht).

Unit-Testfälle: `IngredientTest`, `RecipeRulesTest`, `RecipeServiceTest`, `MealPlanServiceTest`; Persistenz gegen echte SQLite
(`ExposedRecipeRepositoryTest`, `ExposedMealPlanRepositoryTest`, `MealsMigrationV5Test`); Integration/Contract `MealsRecipeApiTest`.

## Rezept-Notizen (Phase 8a)

Architektur und Begründung: [ADR-0019](../02-architecture/adr/0019-recipe-notes-ownership.md). Phase 8a ist Backend/API; die
Oberfläche folgt in Phase 8b.

| Begriff | Definition |
|---|---|
| `RecipeNote` | `recipeId`, `author` (Mitglied), `text`, `updatedAt`; höchstens ein Beitrag je `(recipe_id, member_id)` |

| Thema | Regel |
|---|---|
| Text | getrimmt, 1–500 Zeichen, Zeilenumbrüche erlaubt, sonst 400 „Notiz muss zwischen 1 und 500 Zeichen lang sein“ |
| Autor | immer das Mitglied des Geräte-Tokens; keine Route schreibt für ein anderes Mitglied |
| Schreiben | `PUT …/notes/mine` legt an oder ersetzt (Upsert) und setzt `updatedAt` neu |
| Löschen | idempotent: ohne vorhandenen Beitrag trotzdem 200 |
| Fremden Beitrag löschen | nur Eltern, sonst 403 „Nur eigene Notizen oder Eltern“ |
| Reihenfolge der Prüfungen | 403 → 400 → 404 |
| Antwort | Schreib-/Löschrouten liefern die aktuelle Liste, zuletzt geändert zuerst (bei gleicher Zeit nach `memberId`) |
| Rezept lesen/anlegen/ändern | `Recipe.notes`: GET/PUT aktuelle Notizen, POST `[]` |
| Rezept ändern / löschen | ändern behält Notizen; löschen entfernt sie |
| Gericht | keine Kopie der Notizen ins Gericht |
| Logging | nur IDs, nie der Notiztext |

DB-Tabelle `meal_recipe_notes` (V15): `recipe_id`, `member_id` (beide `ON DELETE CASCADE`), `text`, `updated_at`; PK `(recipe_id, member_id)`.

Unit-Testfälle: `RecipeNoteServiceTest`; Persistenz gegen echte SQLite `ExposedRecipeNoteRepositoryTest`; Integration/Contract
`MealsRecipeNoteApiTest`.

## Rezeptbilder (Phase 10a)

Architektur und Begründung: [ADR-0020](../02-architecture/adr/0020-recipe-images.md). Phase 10a ist Backend/API; Anzeige,
Aufnahme, Verkleinern und Nachholen folgen in der App (10b/10c).

| Begriff | Definition |
|---|---|
| `RecipeImage` | `recipeId`, `imageId`, `content` (JPEG), `updatedAt`; höchstens ein Bild je Rezept |
| `imageId` | neue UUID bei jedem Upload (auch bei identischem Inhalt); Cache-Schlüssel der App |

| Thema | Regel |
|---|---|
| Endpunkte | `GET\|PUT\|DELETE /api/v1/meals/recipes/{recipeId}/image`; Lesen alle Mitglieder, Schreiben nur Eltern |
| Inhalt | `Content-Type: image/jpeg`, 1 Byte bis 1 048 576 Bytes, Signatur `FF D8 FF`; sonst 400, das alte Bild bleibt |
| Prüfung | `Content-Length` ist Pflicht; ein angekündigt zu großer Body wird nicht gelesen, ein unvollständiger abgelehnt (400); der Server dekodiert oder verändert das Bild nicht |
| Reihenfolge der Prüfungen | 403 (vor dem Lesen des Bodys) → 400 → 404 |
| Löschen | idempotent (204 auch ohne Bild), unbekanntes Rezept 404 |
| Rezept ändern / löschen | ändern behält das Bild; löschen entfernt es |
| Anzeige-Felder | `imageId` in `RecipeSummary` und `Recipe`, `recipeImageId` in `Dish`: immer das aktuelle Bild des Rezepts, nicht ins Gericht kopiert |
| Listen und Wochenplan | lesen nur `recipe_id`, `image_id`, nie den Inhalt (`recipeImageIds`) |
| Abruf | `Cache-Control: private, max-age=31536000, immutable`, `ETag`, `X-Content-Type-Options: nosniff`; der Query `v` wird ignoriert |
| Rate-Limit | `GET …/image` zählt nicht ins globale Limit, sondern ins eigene (100 je 10 s und Absender, also 600/min; das kurze Fenster begrenzt, wie viele ungesendete Bilder gleichzeitig im Speicher liegen). Nur Pfad mit ID-Zeichen und höchstens `v=<imageId>` sind ausgenommen |
| Logging | nur IDs und Größe, nie der Inhalt |

DB-Tabelle `meal_recipe_images` (V16): `recipe_id` (PK, `ON DELETE CASCADE`), `image_id`, `content` (BLOB), `size_bytes`
(1 bis 1 048 576), `updated_at`.

Unit-Testfälle: `RecipeImageRulesTest`, `RecipeImageServiceTest`; Persistenz gegen echte SQLite
`ExposedRecipeImageRepositoryTest`; Integration/Contract `MealsRecipeImageApiTest`, `RateLimitingTest`.

## Einkaufsliste (Phase 6a)

Phase 6a ist Backend/API; die Oberfläche folgt in Phase 6b (nur online, Abschnitt „App-Seite (Phase 6b)“). Die Liste wird bei jedem Lesen aus den
freigegebenen Gerichten der Planwoche berechnet; gespeichert werden nur freie Einträge und Häkchen.

| Begriff | Definition |
|---|---|
| `ShoppingEntry` | Eintrag der Liste: `key`, `name`, `quantity`, `unit`, `checked`, `itemId` (nur frei), `sources` |
| `key` | stabiler Schlüssel zum Abhaken; berechnet `ing:<name>\|<einheit>\|q` bzw. `-` (ohne Menge), frei `item:<itemId>`; `|` und `\` in Name/Einheit werden mit `\` maskiert, damit Schlüssel eindeutig sind; höchstens 220 Zeichen |
| `ShoppingItem` | freier Eintrag einer Woche (`Ingredient`-Struktur) mit eigenem Häkchen |
| `ShoppingCheck` | gespeichertes Häkchen eines berechneten Eintrags: Schlüssel plus Menge zum Zeitpunkt des Abhakens |
| Herkunft (`sources`) | beitragende Gerichte (`dishId`, `dishName`, `date`) |

| Thema | Regel |
|---|---|
| Quelle | Nur Gerichte mit Status `APPROVED`, deren Datum in der Planwoche liegt. `SUBMITTED`/`REJECTED` fehlen; abgesagte Gerichte sind gelöscht. Gerichte mit `dayValid = false` zählen mit |
| Zusammenführungs-Schlüssel | Name (ohne Groß-/Kleinschreibung), Einheit (leer = keine), ob eine Menge vorhanden ist |
| Menge | Mit Menge: Summe (BigDecimal, 3 Nachkommastellen). Ohne Menge: ein Eintrag je Name+Einheit ohne Menge. „2 Zwiebeln“ und „Zwiebeln“ (ohne Menge) bleiben getrennt |
| Verschiedene Einheiten | getrennte Einträge; keine Umrechnung |
| Anzeige-Name/-Einheit | Schreibweise des ersten Vorkommens (Gerichte nach Datum, Zutaten in Eingabereihenfolge) |
| Herkunft | je Eintrag die beitragenden Gerichte, jedes höchstens einmal, nach Datum sortiert; doppelte Zutat im Gericht: Mengen addiert |
| Reihenfolge | berechnete Einträge nach Name, dann Einheit, dann ohne Menge vor mit Menge; danach freie Einträge in Anlagereihenfolge |
| Häkchen an berechneten Einträgen | gespeichert mit der Menge zum Abhaken; gilt nur, solange die aktuelle Menge gleich ist (beide `null` = gleich). Kommt Menge dazu, erscheint der Eintrag wieder offen |
| Häkchen an freien Einträgen | Spalte `checked` am Eintrag |
| Häkchen entfernen | `checked=false` löscht den Häkchen-Datensatz bzw. setzt `checked = false` |
| Unbekannter `key` | 404 „Eintrag nicht gefunden“; leerer oder zu langer `key` → 400 |
| Veraltete Häkchen | bleiben liegen und sind wirkungslos; erscheint der Schlüssel mit derselben Menge wieder, ist er wieder abgehakt |
| Freier Eintrag | `Ingredient`-Struktur mit gleicher Validierung wie Zutaten; höchstens 50 je Woche (sonst 400); keine Zusammenführung mit berechneten Einträgen |
| Freien Eintrag löschen | nur in der angegebenen Woche; fremde Woche oder unbekannt → 404 |
| Rechte | `GET` alle Mitglieder; `POST`/`PUT`/`DELETE` nur Eltern (403 „Nur für Eltern“) |
| Woche | `weekStart` muss ein Montag sein (400) |
| Logging | nur IDs/Woche/Häkchen-Wert, keine Namen oder Schlüssel |

Endpunkte (alle unter `/api/v1/meals/weeks/{weekStart}/shopping-list`): `GET` Liste, `POST /items` (201, ganze Liste),
`DELETE /items/{itemId}` (204), `PUT /checks` (200, ganze Liste). Tabellen: `meal_shopping_items`, `meal_shopping_checks` (V6).

Unit-Testfälle: `ShoppingListTest`, `ShoppingListServiceTest`; Persistenz gegen echte SQLite (`ExposedShoppingListRepositoryTest`);
Integration/Contract `MealsShoppingApiTest`.

## Vor- und Nachspeise (Phase 11a)

Entscheidung: [ADR-0025](../02-architecture/adr/0025-dish-courses.md). REQ-MEAL-081 bis -085.

**Begriffe:** Ein `Dish` trägt `courses: List<DishCourse>`. Ein `DishCourse` hat `type` (`STARTER` = Vorspeise, `DESSERT` =
Nachspeise), Name, Zutaten und optional `recipe: RecipeRef`. Koch, Tag, Status, Frist und Kochbestätigung gibt es nur am Gericht.

**Regeln:**
- Höchstens ein Gang je Typ; Ausgabe immer Vorspeise vor Nachspeise (`requireDistinctCourses`).
- Name 1–60 Zeichen, höchstens 30 Zutaten, Rezept und Portionen (1–20) nur gemeinsam.
- `SaveDishRequest.courses` fehlt oder `null`: beim Ändern unverändert, beim Anlegen keine. Eine Liste (auch `[]`) ersetzt alle.
  So löschen ältere Apps nichts.
- Prüfreihenfolge wie beim Gericht: 403, dann 400 (auch Portionen der Gänge), dann 404 (Rezept, Koch), Kind-Regeln, 409.
- Die Pflicht „mindestens eine Zutat“ gilt für Kinder nur für das Hauptgericht. Ändert ein Kind einen Gang, ist das Gericht
  wieder `SUBMITTED`.
- Wird ein Rezept gelöscht, bleiben Name und Zutaten des Gangs, nur der Bezug entfällt.
- Einkaufsliste: Zutaten der Gänge freigegebener Gerichte zählen mit. Herkunft ist der Name des Gangs bei gleicher `dishId`,
  je Gericht also bis zu drei Quellen. Der Eintragsschlüssel (`entryKey`) ist unverändert.

**DB (V22):** `meal_dish_courses` (PK `dish_id`, `course`; `name`, `recipe_id`, `servings`) und
`meal_dish_course_ingredients` (PK `dish_id`, `course`, `position`). Löschen und Absagen entfernen beide ausdrücklich.
Lesen und Schreiben liegen in `persistence/DishCourseRows.kt`.

**Tests:** `DishCourseTest`, `DishCourseServiceTest`, `ExposedMealPlanRepositoryTest`, `ExposedRecipeRepositoryTest`,
`ShoppingListTest`, `MealsDishCoursesApiTest`.

### App-Seite (Phase 11b)

- **Domäne:** `domain/plan/Courses.kt` (`CourseType`, `DishCourse`, `CourseInput`, `CourseDraft`). `SaveDishUseCase` prüft die
  Gänge wie das Hauptgericht und nennt den Teil in der Meldung („Nachspeise: …“); Zutaten sind immer optional.
- **API:** `DishDraft.toApi()` sendet `courses` immer als Liste, nie `null` — sonst ließe sich nichts entfernen. Ein
  unbekannter Gang-Typ ist wie ein unbekannter Status ein Serverfehler.
- **Editor:** `DishEditUiState.courses: Map<CourseType, CourseForm>` (fehlender Eintrag = keiner), reine Zustandsänderungen in
  `ui/dish/DishCourseState.kt`, Abschnitte in `DishCourseSections.kt`. Während ein Rezept lädt, bleibt Tippen möglich;
  Portionen, Rezeptbezug und Entfernen warten.
- **Rezeptauswahl:** Welcher Teil gewählt wird, steht vor dem Öffnen der Liste im `SavedStateHandle` des Editors
  (`pickCourse`); das Ergebnis ist `RecipePicked(recipeId, course)`, `course = null` meint das Hauptgericht.
- **Verschieben (`PARENT_MOVE`):** Die Abschnitte sind sichtbar, aber gesperrt, und werden unverändert mitgespeichert.
- **Freigabe:** Die Gänge stehen über „Freigeben“/„Ablehnen“.
- **Anzeige:** Wochenplan und „Heute“ zeigen „Vorspeise: …“ / „Nachspeise: …“; „Rezept ›“ je Gang nur online.
  `RecipeViewRoute.course` sorgt dafür, dass die Kochansicht Mengen und Portionen des Gangs zeigt.
- **Cache:** `StoredDish.courses` mit Default leer; `CACHE_VERSION` bleibt 1, ältere Dateien bleiben lesbar.

**Tests:** `CoursesTest`, `DishCourseViewModelTest`, `DishCourseScreensTest`, `RemoteMealPlanRepositoryTest`,
`DataStorePlanCacheTest`, `RecipeViewModelsTest`, `PlanScreensTest`, `TodayMealTest`.

## Rezepte ordnen & filtern (Phase 12a)

Entscheidung: [ADR-0026](../02-architecture/adr/0026-recipe-categories.md). Server-Anteil von REQ-MEAL-086, -088, -090, -091
und -092; App-Seite siehe unten (12b Ordnen und Filtern, 12c Zuordnen).

**Werte** (`recipe/RecipeCategories.kt`): `MealType` = `STARTER`, `MAIN`, `DESSERT`; `MainIngredient` = `MEAT`, `FISH`,
`PASTA`, `RICE`, `POTATOES`, `VEGETABLES`, `LEGUMES`, `DOUGH`. `Recipe` und `RecipeSummary` tragen `RecipeCategories`
(Mahlzeiten, Hauptzutaten, `confirmed`).

**Regeln:**
- Mindestens eine Mahlzeit, höchstens zwei Hauptzutaten; doppelte Werte entfallen, Ausgabe in Deklarationsreihenfolge.
- `SaveRecipeRequest.mealTypes`/`mainIngredients` fehlt oder `null`: beim Ändern unverändert, beim Anlegen `MAIN` bzw.
  keine. `mainIngredients: []` entfernt alle. So löschen ältere Apps nichts.
- Bestätigt (`categorized`) ist ein Rezept, sobald Mahlzeiten mitgeschickt wurden. Nur Hauptzutaten bestätigen nicht.
- `PUT /api/v1/meals/recipes/{recipeId}/categories` (nur Eltern) ersetzt beide Listen und bestätigt, ohne Zutaten und
  Schritte anzufassen. Prüfreihenfolge: 403 → 400 → 404. Seit 13a nimmt der Aufruf zusätzlich `diets` an: fehlt es oder ist
  es `null`, bleibt die Ernährungsform samt Bestätigung erhalten (Abschnitt „Ernährungsform (Phase 13a)“).
- `lastPlannedOn`: spätester Tag bis heute (Europe/Berlin) mit einem freigegebenen Gericht aus dem Rezept, als Haupt-, Vor-
  oder Nachspeise. Wird beim Lesen der Liste berechnet, nicht gespeichert.
- Die Rezeptliste braucht eine feste Zahl Abfragen, unabhängig von der Rezeptzahl.

**DB (V23):** `meal_recipe_meal_types` (PK `recipe_id`, `meal_type`), `meal_recipe_main_ingredients` (PK `recipe_id`,
`main_ingredient`), `meal_recipes.categorized_at` (`NULL` = nie bestätigt), Indizes auf `recipe_id` von `meal_dishes` und
`meal_dish_courses`. Startwerte: nur als Gang geplante Rezepte bekommen diese Gänge als Mahlzeit, alle anderen `MAIN`.
Lesen und Schreiben liegen in `persistence/RecipeCategoryRows.kt`.

**Tests:** `RecipeCategoriesTest`, `RecipeRulesTest`, `RecipeServiceTest`, `ExposedRecipeRepositoryTest`,
`MealsMigrationV23Test`, `MealsRecipeCategoriesApiTest`.

### App-Seite (Phase 12b)

REQ-MEAL-086 bis -091. Alles läuft auf der geladenen Liste, ohne zusätzliche Requests.

**Domäne** (`domain/recipe`): `MealType`, `MainIngredient`, `RecipeCategories` (`RecipeCategories.kt`). Fehlen die Felder
(älterer Server), gilt „Hauptspeise“. Speichern sendet immer beide Listen und bestätigt damit die Zuordnung.

**Editor:** Mahlzeit ist Pflicht, eine dritte Hauptzutat ist gesperrt. Der Import ändert die Wahl nicht.

**Vorschlag** (`MainIngredientSuggestion.kt`, REQ-MEAL-087): Zutatennamen in Wörter teilen, Beiwörter (`…brühe`, `…essig`,
`…sauce`, `…mehl`, `…öl`, `…mark` u. a.) weglassen, je Zutat die erste passende Gruppe nach Wortanfang oder -ende
(Hülsenfrüchte, Nudeln, Fisch, Fleisch, Reis, Kartoffeln, Teig/Brot, Gemüse). „Grüne Bohnen“ und „Fleischtomaten“ sind
Gemüse. Gemüse zählt nur, wenn sonst nichts passt; höchstens zwei. Gespeichert wird erst nach „Übernehmen“.

**Liste** (`RecipeFilter.kt`): innerhalb einer Chip-Gruppe ODER, zwischen den Gruppen UND. Die Suche trifft Name oder Zutat,
Namenstreffer zuerst. „Lange nicht gehabt“: nie Gehabtes zuerst, dann der älteste Tag, Gleichstand nach Name. Filter und
Sortierung überstehen das Neuladen, aber nicht das Schließen der Liste. Beim Planen ist die Mahlzeit des Gangs vorausgewählt
(REQ-MEAL-089).

**Cache:** `lastPlannedOn` liefert nur die Liste; beim Speichern bleibt der Wert des gemerkten Eintrags erhalten.

**Tests:** `RecipeFilterTest`, `MainIngredientSuggestionTest`, `UseCasesTest`, `ValidationTest`,
`RemoteRecipeRepositoryTest`, `RecipeCategoryViewModelsTest`, `RecipeScreensTest`, `LastPlannedTextTest`,
`MealsNavigationTest`.

### App-Seite (Phase 12c)

REQ-MEAL-092, -095, dazu -087. Eltern sehen unter der Rezeptliste „Rezepte zuordnen (n)“, solange n Rezepten die Zuordnung
oder die bestätigte Ernährungsform fehlt (nicht in der Rezeptauswahl). Die Anzahl stammt aus der geladenen Liste.

**Durchlauf** (`ui/recipes/RecipeCategorizeViewModel.kt`, `RecipeCategorizeScreen.kt`): Beim Öffnen wird die Liste frisch
geladen; die Warteschlange sind diese Rezepte (`needsAssignment`) nach Name und bleibt während des Durchlaufs gleich.
Vorausgewählt sind die gespeicherte Mahlzeit, Hauptzutat und Ernährungsform; nur bei noch nie zugeordneten Rezepten ohne
Hauptzutat steht der Vorschlag da, als „Vorschlag“ markiert, bis er geändert wird. Anders als im Editor ist er vorausgewählt: „Bestätigen“ ist die Bestätigung.

**Speichern** (`SaveRecipeCategoriesUseCase`): `PUT …/recipes/{recipeId}/categories` je Rezept, ändert nur die Zuordnung und
merkt sie im Listen-Cache vor. Während der Anfrage sind Chips und Knöpfe gesperrt. Nach jedem Weiterblättern (auch „Überspringen“) ist „Bestätigen“ eine halbe Sekunde gesperrt, gegen einen nachgeschobenen zweiten Tipp. „Überspringen“ sendet nichts; das Rezept
kommt beim nächsten Durchlauf wieder. `404` (anderswo gelöscht) geht ohne Meldung weiter und entfernt das Rezept aus dem Cache, andere Fehler bleiben beim Rezept
und behalten die Auswahl.

**Tests:** `RecipeCategorizeViewModelTest`, `RecipeCategorizeScreenTest`, `UseCasesTest`, `RemoteRecipeRepositoryTest`,
`RecipeScreensTest`, `MealsModuleTest`.

## Ernährungsform (Phase 13a)

Entscheidung: [ADR-0027](../02-architecture/adr/0027-recipe-diets.md). Server-Anteil von REQ-MEAL-093, -094 und -095.

**Werte** (`recipe/RecipeCategories.kt`): `Diet` = `VEGETARIAN`, `VEGAN`, `LACTOSE_FREE`, `GLUTEN_FREE`.
`RecipeCategories` trägt zusätzlich `diets` und `dietsConfirmed`. Ein fehlender Wert heißt „nicht geprüft“, nie „enthält“.

**Regeln** (`RecipeCategories.changedBy`):
- `diets` fehlt oder `null`: Werte und Bestätigung bleiben. `[]` entfernt alle und bestätigt.
- Bestätigt (`dietsConfirmed`) wird nur, wer `diets` mitschickt; `categorized` ist davon unabhängig.
- „Vegan“ ergänzt „vegetarisch“ und „laktosefrei“; doppelte Werte entfallen, Ausgabe in Deklarationsreihenfolge.
- Vegetarisch oder vegan mit Fleisch oder Fisch: mit `diets` im Request 400. Ohne `diets` (ältere App setzt Fleisch oder
  Fisch) werden alle Ernährungsformen samt Bestätigung verworfen.

**Schreiben:** `PUT …/categories` führt Änderung und gespeicherten Stand in der Schreibtransaktion zusammen
(`RecipeRepository.saveCategories` nimmt eine Funktion). Ungültiges im Request selbst ergibt dort 400 vor 404. Ein
Widerspruch zur gespeicherten Hauptzutat ist nur bei `PUT …/recipes/{recipeId}` möglich (`diets` ohne `mainIngredients`),
weil `…/categories` die Hauptzutaten immer ersetzt.

**DB (V24):** `meal_recipe_diets` (PK `recipe_id`, `diet`), `meal_recipes.diets_confirmed_at` (`NULL` = nie bestätigt).
Vorhandene Rezepte starten unbestätigt. Die Rezeptliste braucht eine Abfrage mehr, weiter unabhängig von der Rezeptzahl.

**Tests:** `RecipeCategoriesTest`, `RecipeServiceTest`, `ExposedRecipeRepositoryTest`, `MealsMigrationV24Test`,
`MealsRecipeDietsApiTest`.

### App-Seite (Phase 13b)

REQ-MEAL-093, -094 und -095.

**Domäne** (`RecipeCategories.kt`): `Diet`, `RecipeCategories.diets`, `lockedDiets`. „Vegan“ setzt und sperrt
„Vegetarisch“ und „Laktosefrei“ und nimmt sie beim Abwählen mit. Fleisch oder Fisch entfernt und sperrt „Vegetarisch“ und
„Vegan“ (war „Vegan“ gewählt, auch „Laktosefrei“). Hauptzutaten werden nur über `withMainIngredients` gesetzt, auch beim
Übernehmen eines Vorschlags. `RecipeSummary.dietsConfirmed` (fehlt: `true`) steuert nur den Durchgang, nicht die Anzeige.

**Daten:** `diets` wird immer gesendet, auch `[]`; nur so gilt „ohne Ernährungsform bestätigt“.

**Anzeige:** Die Rezeptansicht hängt die Ernährungsformen an die Kategorienzeile an. Fehlt „laktosefrei“ oder „glutenfrei“,
steht „Laktose: nicht geprüft“ bzw. „Gluten: nicht geprüft“ darunter, auch bei bestätigten Rezepten. Die App behauptet nie
„enthält“ und schlägt keine Ernährungsform vor. Die Listenzeile zeigt sie nicht.

**Filter:** UND über alle gewählten Werte; „Vegan“ wählt im Filter nichts mit aus. Bei „Laktosefrei“ oder „Glutenfrei“ steht
„Nicht geprüfte Rezepte sind ausgeblendet.“ über der Liste, auch bei zugeklapptem Filter. „Filter (n)“ zählt Hauptzutaten
und Ernährungsformen.

**Tests:** `RecipeCategoriesTest`, `RecipeFilterTest`, `UseCasesTest`, `RemoteRecipeRepositoryTest`,
`RecipeCategoryViewModelsTest`, `RecipeCategorizeViewModelTest`, `RecipeCategorizeScreenTest`, `RecipeScreensTest`.

## App-Seite (Phase 2b)

Modul `android/feature/meals` (Pakete `domain/attendance`, `data/attendance`, `ui/{week,profiles,profile,settings}`),
Schichten und Muster wie `feature:auth` ([ADR-0009](../02-architecture/adr/0009-android-app-architecture.md)).
`feature:meals` und `feature:auth` kennen sich nicht; nur `app` verbindet sie.

| Screen | Rolle | Inhalt |
|---|---|---|
| Wochenübersicht | alle | Anwesenheit Mo–So je Kind, Ausnahmetage markiert, Kind-Frist („Einreichen bis …“), Bestellfrist, Woche vor/zurück (2000–2100); Eltern: Einstieg in „Anwesenheit verwalten“ und „Fristen einstellen“ |
| Anwesenheit verwalten | Eltern | Kinder mit „kocht“ und Muster-Zusammenfassung (Tippen öffnet das Profil) |
| Profil bearbeiten | Eltern | „kocht“, immer da / Wechselmodell, Tage Woche A/B, „Diese Woche ist A/B“, Ausnahmen anlegen/löschen |
| Fristen | Eltern | Familienweit (nicht pro Kind): Bestellfrist (Wochentag, Uhrzeit), Einreichfrist der Kinder (Uhrzeit), Anzeige „gilt jetzt“ / „vorgemerkt ab Planwoche …“ |

Regeln:

- **Planwoche:** Die „aktuelle“ Planwoche ist der Montag nach heute in Berlin (`currentPlanWeek`); Sonntag 23:30 Berlin
  zählt noch zur laufenden Woche, Montag 00:30 schon zur nächsten.
- **Referenzwoche:** Eltern wählen „Diese Woche (Datum–Datum) ist Woche A|B“; die App rechnet daraus die Referenzwoche
  (`referenceWeekFor`) und beim Laden zurück (`weekTypeOf`, `floorMod`, damit die Parität auch vor der Referenzwoche
  stimmt). Ein unverändert gespeichertes Profil behält dadurch dieselbe Parität.
- **Keine Client-Berechnung** von Anwesenheit oder Fristen: Die Wochenübersicht zeigt, was der Server liefert.
- **Fehler:** 409 (Ausnahme überschneidet sich) zeigt die Servermeldung im Dialog; 403 „Nur für Eltern.“; offline
  „Server nicht erreichbar. Bist du im Heim-WLAN?“ mit Pull-to-Refresh. Ein Kind ohne Namen (gerade gelöscht) erscheint als „?“.
- **Datumsauswahl:** Der Material3-Picker liefert UTC-Mitternacht; die Umrechnung läuft über `ZoneOffset.UTC`
  (`pickerMillisToDate`), nie über die Systemzone.
- **Kein Cache** in der Wochenübersicht; offline lesbar ist der Essensplan (Phase 3b).
- **Einstieg:** `feature:auth` bietet auf der Startseite den Slot `homeActions`; `app` füllt ihn mit `MealsHomeActions`.
- **Formatierung** (`formatDate`, `formatTime`, `formatDateTime`, `BerlinZone`) liegt zentral in `core:ui`.

## App-Seite (Phase 3b)

Pakete `domain/plan`, `data/plan`, `ui/plan`, `ui/dish` im Modul `android/feature/meals`. Der Offline-Cache folgt
[ADR-0011](../02-architecture/adr/0011-app-offline-cache.md). `api/` und `backend/` bleiben unverändert (Vertrag aus 3a).

| Screen | Rolle | Inhalt |
|---|---|---|
| Essensplan | alle | Woche Mo–So (‹ ›), je Tag Gericht, Koch/Köchin und Zutaten kurz, „noch offen“, „Heute“ markiert; Eltern (online): Tag antippen = anlegen/ändern |
| Gericht-Editor | Eltern | Tag (belegte Tage gesperrt), Koch/Köchin (nur Eltern), Name, Zutaten (eine pro Zeile, optional), Speichern, Löschen mit Bestätigung |

Regeln:

- **Startwoche:** diese Woche (`currentWeek`, Montag in Berlin), nicht die Planwoche; am Sonntag ist die kommende Woche einen Schritt entfernt (REQ-MEAL-001).
- **Prefetch:** Beim Öffnen werden diese und die nächste Woche geladen; die nächste läuft im Hintergrund nur für den Cache.
- **Cache (ADR-0011):** Jede erfolgreich geladene Woche wird mit Synchronisierungszeitpunkt und aufgelösten Namen von Koch/Köchin
  gespeichert; Besitzer ist das angemeldete Mitglied; Wochen vor der Vorwoche werden entfernt, höchstens 8 bleiben.
- **Offline-Fallback nur bei Verbindungsproblemen** (`Network`, `Certificate`, `Server`): Anzeige „Offline – Stand: <Wochentag Datum, Uhrzeit>“; bei `Server` (erreichbar, aber gestört) „Server gestört – gespeicherter Stand: …“.
  Andere Fehler (403, 404, …) werden gezeigt und nie vom Cache verdeckt.
- **Gespeicherter Stand beim Öffnen** ([ADR-0018](../02-architecture/adr/0018-show-last-loaded-list.md)): Beim Öffnen und beim Wochenwechsel
  erscheint die gespeicherte Woche sofort (`isRefreshingStored`, ohne Offline-Hinweis), während neu geladen wird; Bearbeiten und Öffnen
  von Tagen sind erst mit dem frischen Stand möglich. Kommt die Antwort zuerst, wird der gespeicherte Stand nicht mehr gezeigt.
- **Offline keine Bearbeitung:** Eltern sehen „Bearbeiten ist nur im Heim-WLAN möglich.“; Kinder können nie bearbeiten.
- **Editor:** nur Tage derselben Woche; Zutaten optional; Grenzen wie der Server (Name 60, Zutat 80, 30 Zutaten, 100 Rohzeilen).
  Ein Koch/Köchin, der kein Elternteil mehr ist, muss neu gewählt werden.
- **Fehler:** 409 „An diesem Tag ist schon ein Gericht geplant“ (Servermeldung, Formular bleibt), 403 „Nur für Eltern.“,
  404 beim Löschen zählt als gelöscht, offen als „Server nicht erreichbar. Bist du im Heim-WLAN?“.
- **Namen:** Koch/Köchin kommen aus `GET /api/v1/members`; unbekannte erscheinen als „?“.

## App-Seite (Phase 4b)

Neue Pakete `domain/cooking` und `data/cooking` (Wochenstatus, Freigabe, Absage); Erweiterungen in `domain/plan` (Dish-Status,
`EditorRules`, Anwesenheit im Editor), `ui/plan` und `ui/dish`. `api/` und `backend/` bleiben unverändert (Vertrag 0.4.0 aus 4a).
Entscheidungen des Anwenders (2026-10-18): Wochenstatus als Karte oben im Essensplan; „Mein Kochtag“ für kochende Kinder;
Freigabe/Ablehnung im Gericht-Screen; bei `dayValid=false` können Eltern das Gericht **nur verschieben oder löschen**
(Verschieben gibt es nach der Server-Regel aus 4a frei – akzeptiert).

| Screen | Rolle | Inhalt |
|---|---|---|
| Essensplan | alle | + Badges „wartet auf Freigabe“ / „abgelehnt“ / „nach Frist“ / „⚠ Tag ungültig“ (auch offline aus dem Cache); „Zur Planwoche …“ in der Vorwoche; Karte **Wochenstatus** (Bestellfrist, offene Tage, Zustand je Koch; Eltern: Eintragen, Absagen…, Zurücknehmen, gesendetes Gericht öffnen); Karte **Mein Kochtag** (kochendes Kind: Frist, Zustand, Begründung, Einreichen/Ändern/Überarbeiten, Kochen absagen / Absage zurücknehmen) |
| Gericht-Screen | Eltern, Kinder | Modi `PARENT_EDIT` (planen/ändern), `PARENT_REVIEW` (Freigeben / Ablehnen… mit Begründung, darunter Ändern/Löschen), `PARENT_MOVE` (nur Tag wählbar, Name/Zutaten/Koch gesperrt, Verschieben oder Löschen), `CHILD` (Koch fest, nur eigene Anwesenheitstage, Zutaten Pflicht, kein Löschen) |

Regeln:

- **Karten nur ab Planwoche und online:** Der Wochenstatus wird nur für Wochen ab `currentPlanWeek` geladen (parallel zum Plan); bei
  gespeichertem Stand zeigt der Plan „Wochenstatus nur im Heim-WLAN.“ und keine Karten. Der Prefetch lädt keinen Status.
- **Editor-Modus** (`editorMode`): Kind → `CHILD`; Eltern + Kindergericht mit `dayValid=false` → `PARENT_MOVE` (hat Vorrang vor
  `SUBMITTED`); Eltern + Kindergericht `SUBMITTED` → `PARENT_REVIEW`; sonst `PARENT_EDIT` (auch abgelehnte Kindergerichte).
- **Wählbare Tage** (`allowedDates`): ohne belegte Tage; bei Kind als Koch nur dessen Anwesenheitstage. Beim Wechsel zu einem Kind
  fällt ein nicht mehr wählbarer Tag auf den ersten erlaubten.
- **Kind:** Zutaten sind Pflicht (Server-Reihenfolge Name → Zutaten); Fristhinweis „nach Frist“ ohne Sperre (ADR-0007); Kind ohne
  Kochwoche bekommt „Du kochst in dieser Woche nicht.“.
- **Begründung** (Absage und Ablehnung): 1–200 Zeichen, vor dem Request geprüft und getrimmt; ein Validierungsfehler bleibt im
  Dialog, andere Fehler (z. B. 409 „Das Gericht wartet nicht auf Freigabe“) schließen ihn und erscheinen auf dem Screen.
- **Stellvertretung:** „Eintragen“ im Wochenstatus öffnet den Editor mit vorgewähltem Kind; Absage/Rücknahme in den Karten.
- **Cache:** `StoredDish` bekommt Status-Felder mit Defaults; `CACHE_VERSION` bleibt 1, alte Dateien bleiben lesbar. Ein unbekannter
  Status macht die Woche „nicht gespeichert“.
- **Editor-Daten:** Woche, Mitglieder und Anwesenheit (Kinder, die kochen oder noch ein Gericht der Woche besitzen); schlägt eine
  der drei Anfragen fehl, schlägt das Laden fehl.

## App-Seite (Phase 5b)

Rezepte in `feature:meals`: Pakete `domain/recipe`, `data/recipe`, `ui/recipes` (Liste) und `ui/recipe` (Ansicht, Editor, Portionen-Stepper).
Der REWE-Import (Phase 5c, Abschnitt unten) nutzt den Zerleger unten wieder. `api/` und `backend/` bleiben unverändert (Vertrag 0.5.0).

| Screen | Rolle | Inhalt |
|---|---|---|
| Rezeptliste | alle | Einstieg „Rezepte“ auf der Startseite; Name + Portionen, Suche (clientseitig über die einmal geladene Liste), „Neues Rezept“ nur Eltern; im **Auswahlmodus** („Rezept wählen“) übernimmt Tippen das Rezept, kein Anlegen |
| Rezeptansicht | alle | Portionen, Zutaten, nummerierte Schritte, Quelle; Eltern: Bearbeiten, Löschen (mit Bestätigung) |
| Rezeptansicht aus dem Plan | alle | „Rezept ›“ in der Plan-Zeile (nur online) öffnet die Ansicht mit den **Mengen und Portionen des Gerichts**; keine Verwaltungsknöpfe |
| Rezept-Editor | nur Eltern | Name, Portionen 1–20, Zutaten (eine Zeile je Zutat), Schritte (eine Zeile je Schritt), Quelle; Kinder bekommen „Nur für Eltern.“ ohne Request |
| Gericht-Editor | Eltern, Kinder | + Abschnitt „Aus Rezept wählen“ (nicht im Modus `PARENT_MOVE`): Portionen-Stepper, „Anderes Rezept“, „Rezeptbezug entfernen“ |

Regeln:

- **Zerleger** (`parseIngredientLine`): Zahl am Anfang (Dezimalpunkt oder -komma, Punkt als Tausendertrenner bei Gruppen aus drei Ziffern nur bei g/mg/ml, sonst Dezimalpunkt,
  direkt am Buchstaben nur vor bekannter Einheit: „500g“), danach eine **bekannte Einheit** (Liste, ohne Groß-/Kleinschreibung, oder Wort mit „(n)“-Endung) und der
  Name. Alles andere, auch Mengen außerhalb 0,001–10000 oder eine Einheit ohne Namen dahinter, bleibt ganz Name (ADR-0012).
  Die Markenbereinigung („App-Seite (Phase 5c)“) geschieht erst nach dem Zerlegen.
- **Anzeigeformat** wie im Backend (`displayText`); Textfeld und Zerleger sind rundtrip-stabil. Ab 0.5.0 sendet die App Gerichte nur noch
  mit `structuredIngredients` (und `ingredients = []`) sowie `recipeId`/`servings`.
- **Portionen:** Vorschlag = alle Eltern + an dem Tag anwesende Kinder (Eltern-Anwesenheit kennt das System nicht), begrenzt auf 1–20.
  Auswahl übernimmt Name und umgerechnete Zutaten; **Portionen ändern rechnet immer neu aus dem Rezept** und überschreibt manuelle
  Zutaten-Änderungen (Hinweis im Editor). Mengen: Rezeptmenge · Ziel / Rezeptportionen, 3 Nachkommastellen; Zutaten ohne Menge bleiben so; Ergebnisse werden auf 0,001–10000 begrenzt, damit sie beim Zerlegen nicht verloren gehen.
- **Rezeptbezug** bleibt nach manuellen Textänderungen erhalten; „Rezeptbezug entfernen“ lässt Name und Zutaten stehen. Ein bestehendes Gericht
  behält `recipeId`/`servings` beim Ändern, auch wenn das Rezept nicht (mehr) ladbar ist (dann ohne Stepper).
- **Navigationsergebnis:** Die Rezeptliste im Auswahlmodus schreibt die Rezept-ID in den `SavedStateHandle` des Gericht-Editors; der Editor
  verbraucht sie einmal (`onRecipeConsumed`), sodass eine Rotation das Rezept nicht erneut übernimmt.
- **Nicht offline:** Rezepte werden nicht dauerhaft gespeichert (PRD „Later“); beim gespeicherten Plan-Stand gibt es kein „Rezept ›“.
- **Zuletzt geladene Liste ([ADR-0018](../02-architecture/adr/0018-show-last-loaded-list.md)):** `RecipeListCache` (Koin-`single`, nur
  Arbeitsspeicher, je `memberId`) hält die letzte erfolgreiche Rezeptliste. Die Liste zeigt sie beim Öffnen sofort und lädt dahinter neu;
  ein Fehler lässt sie stehen. Speichern ersetzt/ergänzt den Eintrag, Löschen (auch 404) entfernt ihn.
- **Löschen** nur in der Rezeptansicht; 404 gilt als gelöscht. Bestehende Gerichte bleiben unverändert (Server-Regel 5a).
- **Fehler:** 400/403/404/409 und offline über `ErrorText`; bei 409 (Name vergeben) und 400 gewinnt die Servermeldung.

Unit-Testfälle: `IngredientLinesTest`, `ServingsTest`, `ValidationTest` (recipe), `UseCasesTest` (recipe, plan), `RecipeViewModelsTest`,
`RecipeScreensTest`; Integration gegen MockWebServer: `RemoteRecipeRepositoryTest`, `RemoteMealPlanRepositoryTest`.

## App-Seite (Phase 5c)

REWE-Import (REQ-MEAL-061, ADR-0012) in `feature:meals`; `api/` und `backend/` bleiben unverändert.

Einstiege: Android-Teilen-Ziel (`ACTION_SEND`, `text/plain` an `MainActivity`; der Text landet in `SharedRecipeInbox`, `MainHost` holt ihn ab und öffnet
den Editor „Neues Rezept“ mit `importText`) und das Link-Feld oben im Editor „Neues Rezept“ mit „Übernehmen“. Im Bearbeiten-Modus gibt es keinen Import.

Ablauf: `WebViewPageScriptLoader` (unsichtbare WebView, 20 s Zeitlimit) → JSON-LD-Texte → `readJsonLdRecipe` → `parseIngredientLine` → `stripStoreBrand` →
Editor-Felder. Gespeichert wird erst über „Speichern“ und die vorhandene Rezept-API.

Regeln:

- Gelesen wird das **erste `Recipe` mit Name und mindestens einer Zutat** (direkt, in `@graph`, als `mainEntity` oder im Array; Tiefe begrenzt). REWE liefert weitere
  `Recipe`-Blöcke nur mit Bewertungen.
- Portionen aus `recipeYield`, sonst 4, begrenzt auf 1–20. Name auf 60 Zeichen gekürzt.
- Quelle = geladener Link, denn das REWE-Recipe hat kein `url`-Feld.
- Eigenmarken-Präfixe (`REWE Beste Wahl`, `REWE Feine Welt`, `REWE Bio`, `ja!`, `REWE`) werden nur am Namensanfang und nur als ganzes Wort entfernt.
- Import überschreibt Name, Portionen, Zutaten, Schritte und Quelle. Fehler `NO_LINK`, `UNREACHABLE`, `NO_RECIPE` zeigen eine Meldung und lassen das Formular unverändert.
- Nur Eltern: Kinder erhalten „Nur für Eltern.“, es wird keine Seite geladen. Abgemeldet bleibt ein geteilter Link vorgemerkt und wird nach der Anmeldung importiert.
- Kein User-Agent-Wechsel, keine JavaScript-Bridge, kein Dateizugriff: die Bot-Abwehr von REWE wird nicht umgangen.
- Jede App kann Text an das Teilen-Ziel schicken; ein Elternteil sieht dann den Import-Editor, und die WebView führt JavaScript der Zielseite aus.
  Ohne JavaScript-Bridge und ohne Dateizugriff ist das Risiko gering (Review-Fund, bewusst akzeptiert); gelesen werden nur die JSON-LD-Texte.
- Fehlt die System-WebView, meldet die Web-Quelle „nicht erreichbar“. Ein leeres Ergebnis wird einmal nach 1,5 s erneut gelesen (Redirects, Einwilligungsseiten).
- Während des Imports sind die Formularfelder gesperrt.

Unit-Testfälle: Eigenmarken (längster Treffer, ganzes Wort), Link aus Text, JSON-LD-Varianten (mehrere Recipe-Blöcke, `@graph`, Array-Typ, `recipeYield`, `HowToSection`, kaputtes JSON),
Use Case (Zutatentext, Grenzen, Fehler), Web-Quelle (Unreachable/NotFound/Found), ViewModel (Import, Sperre während des Ladens, Kinder), Screen, Inbox, Navigation.

## App-Seite (Phase 6b)

Einkaufsliste in `feature:meals`: Pakete `domain/shopping`, `data/shopping`, `ui/shopping`. `api/` und `backend/` bleiben unverändert (Vertrag aus 6a).

| Screen | Rolle | Inhalt |
|---|---|---|
| Einkaufsliste | Lesen alle, Schreiben Eltern | Wochenkopf ‹ ›; offene Einträge (Menge, Einheit, Name, Herkunft „Carbonara (Di), Curry (Do)“), Abschnitt „Erledigt (n)“ durchgestrichen; Eltern: Checkbox, Eingabezeile „Eintrag hinzufügen“, Löschen freier Einträge; Kinder: nur Lesen, erledigte mit „✓ “ |

Regeln:

- **Einstiege:** Knopf „Einkaufsliste“ auf der Startseite (öffnet die Planwoche) und Link „Einkaufsliste ›“ in der Wochenstatus-Karte des Essensplans (öffnet deren Woche).
- **Startwoche** ohne Argument = Planwoche (`currentPlanWeek`); Wechsel per ‹ › innerhalb 2000–2100; späte Antworten einer früheren Woche werden verworfen.
- **Nur online, zuletzt geladene Liste im Arbeitsspeicher** ([ADR-0018](../02-architecture/adr/0018-show-last-loaded-list.md)): `ShoppingListCache`
  (Koin-`single`, je `memberId`, höchstens 8 Wochen) zeigt die letzte Liste der Woche sofort und lädt dahinter neu; ein Verbindungsfehler lässt sie
  mit Hinweis und nur lesbar stehen, andere Fehler (403, 404, …) verdrängen sie. Abhaken und Hinzufügen übernehmen die zurückgegebene Liste, Löschen entfernt den Eintrag. Ohne gemerkte Liste erscheint
  offline „Server nicht erreichbar …“ mit leerer Liste.
- **Freier Eintrag** = eine Textzeile, zerlegt mit `parseIngredientLine`; Client-Prüfung: nicht leer, ≤ 80 Zeichen, höchstens 50 freie Einträge (`ShoppingLimits.FREE_ITEMS_MAX`); der Server prüft erneut.
- **Ein Schreibvorgang gleichzeitig** (`isBusy`); die Serverantwort (ganze Liste) ersetzt die Anzeige, kein optimistisches Abhaken.
- **404:** beim Löschen gilt der Eintrag als gelöscht; beim Abhaken wird neu geladen (Eintrag ist inzwischen weg).
- Der `key` kommt immer vom Server und wird im Client nie berechnet. Der Generator nennt `entries` in `propertyEntries` um (Mapper-Test sichert das ab).
- Löschen ohne Bestätigungsdialog.

Unit-Testfälle: `UseCasesTest` (shopping), `ShoppingViewModelTest`, `ShoppingScreensTest`, Link in der Statuskarte (`CookingScreensTest`);
Integration gegen MockWebServer: `RemoteShoppingRepositoryTest`.

## Kochbestätigung (REQ-MEAL-034)

Ein Elternteil bestätigt, dass ein Kind sein freigegebenes Gericht gekocht hat (`POST /api/v1/meals/dishes/{dishId}/cooking-confirmation`, `204`).
Das Gericht bekommt `cookedAt` (`Dish.cookedAt`, nullable; Migration `V9__meals_cooking_confirmation.sql`: `cooked_at`, `cooked_by`).

| Ergebnis (`CookOutcome`) | HTTP |
|---|---|
| `CONFIRMED` | 204 |
| `NOT_FOUND` | 404 |
| Koch ist Elternteil | 400 |
| `NOT_APPROVED` (wartet/abgelehnt), `TOO_EARLY` (Kochtag liegt nach heute, `Europe/Berlin`), `ALREADY_COOKED` | 409 |

Das bedingte `UPDATE … WHERE status = 'APPROVED' AND cooked_at IS NULL AND meal_date <= heute` entscheidet atomar; bei Erfolg wird im selben
`dbQuery` das Ereignis `cooking.confirmed.v1` geschrieben (parallele Doppelbestätigung → genau ein Ereignis). Danach ruft
`CookingConfirmationService` `EventNotifier.dispatchPending()`. Es gibt kein Zurücknehmen; Korrektur per manueller Gegenbuchung in `gamification`.
Tests: `CookingConfirmationServiceTest`, `ExposedMealPlanRepositoryTest` (`REQ-MEAL-034 …`), API: `MealsCookingConfirmationApiTest`.

**App:** Im Gericht-Editor (Eltern) erscheint „Als gekocht bestätigen“ mit Bestätigungsdialog, wenn `canConfirmCooking(isParent, dish, cookIsChild, heute)`
gilt: Kindergericht, `APPROVED`, `cookedAt == null`, Kochtag ≤ heute (Berlin). Danach zeigt der Editor „Gekocht bestätigt am …“; ein `409` (z. B. schon
bestätigt) erscheint mit der Servermeldung. Der Wochenplan markiert bestätigte Gerichte mit „Gekocht ✓“ (alle) und offene für Eltern online mit
„Kochen bestätigen?“. `Dish.cookedAt` und `PlannedDay.cookIsChild` stehen auch im lokalen Plan (`cookedAtMillis`, `cookIsChild`; Defaults, alte
Cache-Dateien bleiben lesbar). Tests: `EditorRulesTest`, `CookedConfirmationTest`, `CookedDataTest` (`REQ-MEAL-034 …`).

## App-Seite (Phase 7)

Erinnerungen und Status-Meldungen in `feature:meals`: Pakete `domain/reminder`, `data/reminder`. `api/` und `backend/` bleiben unverändert
(`GET …/status` und `GET …/plan` dürfen alle lesen). Mechanik: [ADR-0013](../02-architecture/adr/0013-local-reminders-and-status-sync.md).

| Regel | Festlegung |
|---|---|
| Zeitpunkte | 3/2/1 Kalendertage vor der Kind-Frist zur Frist-Uhrzeit (Berlin, `ZonedDateTime.minusDays`; über die Zeitumstellung bleibt die Uhrzeit) |
| Zustände | Erinnerung nur bei `NOT_SUBMITTED` und `REJECTED` („überarbeiten“); vergangene Zeitpunkte entfallen, nach Fristablauf keine Erinnerung |
| Abgleich | nur Planwoche; periodisch 30 min (mit Netz), beim App-Start und nach Speichern/Löschen/Absagen/Zurücknehmen |
| Basislinie | erster Abgleich einer Woche (oder eines anderen Mitglieds) meldet nichts |
| Kind-Meldung | eigenes Gericht wird `APPROVED`/`REJECTED` oder Ablehnungsgrund ändert sich |
| Eltern-Meldung | Gericht ist neu `SUBMITTED` (neu oder vorher anderer Status) |
| Fehler | Server nicht erreichbar: Stand und Alarme bleiben; 401/abgemeldet: Alarme und Stand werden gelöscht |
| Alarm / Neustart | Alarm → Erinnerung nur, wenn laut lokalem Stand noch offen; `BOOT_COMPLETED`/`MY_PACKAGE_REPLACED` → künftige Alarme neu einplanen, dann Abgleich |
| WhatsApp-Hinweis | immer im Erinnerungstext; im Essensplan als Karte „Nicht zu Hause?“, wenn das Kind offline ist und noch einreichen/überarbeiten muss |
| Navigation | Tippen auf eine Benachrichtigung öffnet den Essensplan (`PlanOpenRequests`) |

Bausteine: `ReminderRules` (rein), `SyncRemindersUseCase` (Mutex), `ShowDueReminderUseCase`, `RestoreRemindersUseCase`, `LoadPendingCookingUseCase`;
`DataStoreReminderStore`, `AlarmReminderScheduler`, `AndroidNotifier`, `WorkManagerReminderSync`, Receiver.

Unit-Testfälle: `ReminderRulesTest`, `UseCasesTest` (reminder), Auslöser in `UseCasesTest` (plan/cooking), `CookingViewModelsTest`, `CookingScreensTest`;
Integration: `DataStoreReminderStoreTest`, `AlarmReminderSchedulerTest`, `AndroidNotifierTest`, `AppNavHostTest`.

## App-Seite (Phase 8b)

Notizbereich in `RecipeScreen` (`RecipeNotesSection`), damit in Rezept- und Kochansicht (REQ-MEAL-063) identisch. `api/` und `backend/`
bleiben unverändert (Phase 8a, [ADR-0019](../02-architecture/adr/0019-recipe-notes-ownership.md)).

| Regel | Festlegung |
|---|---|
| Anzeige | Beiträge mit „Autor · Datum“ (Berlin), zuletzt geändert zuerst; eigener Beitrag als „Du“, unbekannte Mitglieder als „Ehemaliges Mitglied“ |
| Namen | `plan.members()` parallel zum Rezept; scheitert das Laden, bleiben die Notizen sichtbar (Fallback-Label) |
| Rechte (nur Anzeige, der Server prüft nochmals) | eigener Beitrag: Bearbeiten + Löschen; fremder Beitrag: Eltern „Löschen“, Kinder keine Aktion; nie „Bearbeiten“ |
| Schreiben | ein Beitrag je Mitglied, getrimmt 1–500 Zeichen (`validateNote`), Zähler im Editor; unabhängig von `canManage` (auch in der Kochansicht) |
| Antwort | jede Notiz-Operation liefert die aktuelle Liste; sie ersetzt `notes` im Zustand |
| Entwurf | `noteDraft` bleibt bei `Refresh` (ON_RESUME) erhalten; bei Fehler bleibt der Entwurf, `noteError` zeigt die Meldung |
| Löschen | Bestätigungsdialog; eigener Beitrag über `…/notes/mine`, fremder über `…/notes/{memberId}` (`DeleteRecipeNoteUseCase`) |
| Offline | kein eigener Stand (ADR-0018): ohne Heimnetz Fehler + „Neu laden“ wie bisher |

Bausteine: `RecipeNote`, `validateNote`, `SaveRecipeNoteUseCase`, `DeleteRecipeNoteUseCase`, `newestFirst()`, `RecipeNotesSection`.

Unit-Testfälle: `ValidationTest`, `UseCasesTest` (recipe), `RemoteRecipeRepositoryTest`, `RecipeNotesViewModelTest`, `RecipeScreensTest`;
Integration: `AppNavHostTest` (Verdrahtung).

## Rezeptbilder (Phase 10b)

App-Seite zu [ADR-0020](../02-architecture/adr/0020-recipe-images.md), REQ-MEAL-070–077 und -080.

| Baustein | Aufgabe |
|---|---|
| `domain/recipe/RecipeImages.kt` | Ports `ImageDownloader`, `ImageShrinker`, `LocalPhotos`, `RecipeImageRepository`; Use-Cases `PrepareRecipeImageUseCase` (URL/Foto → JPEG), `SetRecipeImageUseCase`, `DeleteRecipeImageUseCase` (pflegen die gemerkte Rezeptliste); `RecipeImageLimits`. 10c nutzt sie unverändert. |
| `HttpImageDownloader` | Fremde Bilder über `createExternalHttpClient()` (`core:data`): ohne Interceptors und Token, ohne https→http-Weiterleitung, nur `image/*`, höchstens 10 MB |
| `JpegShrinker` | Unterabtastung, EXIF-Ausrichtung, Transparenz auf Weiß, ≤ 1024 px, JPEG 80/70/60 bis ≤ 1 MB; Neukodieren entfernt alle Metadaten |
| `RemoteRecipeImageRepository` | `PUT` über die handgeschriebene `RecipeImageApi` (`@Body RequestBody`; der generierte `saveRecipeImage` erwartet eine `File` und ist unbrauchbar), `DELETE` über `MealsApi` |
| `JsonLdRecipeReader` | `image` als Zeichenkette, Liste oder `ImageObject`; nur `https` (`http` wird umgeschrieben), ≤ 1000 Zeichen |
| `ui/image` | `RecipeThumbnail` (Liste/Auswahl 56 dp, Wochenplan 48 dp), `RecipeHeaderImage` (16:9); Platzhalter liegt immer darunter. Coil 3 mit dem Pi-Client, Disk-Cache 50 MB in `cacheDir/recipe_images`; `ProvideRecipeImages` in `MainActivity` |

**Cache:** Disk-Schlüssel ist die `imageId`, die URL trägt `?v=<imageId>`. Den Schlüssel im Arbeitsspeicher bestimmt Coil
(URL und Größe), damit das Kopfbild nicht aus der kleinen Vorschau hochskaliert wird. Der Offline-Plan speichert dafür
zusätzlich `recipeId` und `recipeImageId` je Gericht (Defaults, `CACHE_VERSION` unverändert).

**Editor:** `ImageChoice` = `Keep` | `Remove` | `New(jpeg)`. Seitenbild und Foto werden sofort geladen und verkleinert (ein Weg
für Vorschau und Upload); solange das läuft, ist „Speichern“ gesperrt, die zuletzt getroffene Wahl gewinnt. Ein selbst
gewähltes Foto wird von keinem Import ersetzt. Gespeichert wird
erst das Rezept, dann das Bild. Scheitert nur das Bild, erscheint ein Hinweis; erst „OK“ schließt den Editor, ein zweites
Speichern (und damit ein doppeltes Rezept) ist gesperrt.

**Abruf-Limit:** Der Server erlaubt 100 Bildabrufe je 10 s. Listen laden nur sichtbare Zeilen; ein abgewiesener Abruf zeigt den
Platzhalter und wird beim nächsten Erscheinen der Zeile wiederholt.

**Bekannte Grenzen (Review 10b):** Beendet Android die App, während die Kamera offen ist, kommt das Foto an, nicht
gespeicherte Formularfelder aber nicht (der Editor hatte schon vorher keinen `SavedStateHandle`). Der externe Client prüft
keine Zieladressen: Eine fremde Seite kann einen `https`-GET ins Heimnetz auslösen (ohne Token, Antwort nur als Bild
verwertbar). Er vertraut für `planner.home.arpa` auch dem gepinnten Zertifikat, weil `network_security_config` für die
ganze App gilt. Der Bild-Cache wird beim Abmelden nicht geleert.

### Bilder nachholen (Phase 10c)

REQ-MEAL-078 und -079. `BackfillRecipeImagesUseCase` (`domain/recipe/BackfillRecipeImages.kt`) liefert einen
`Flow<BackfillProgress>` (`Running` | `Finished` | `Failed`): Rezepte ohne `imageId`, nach Name sortiert, nacheinander;
je Rezept Quell-URL lesen (`RecipeSource`), Seitenbild über `PrepareRecipeImageUseCase.fromUrl` laden und verkleinern,
über `SetRecipeImageUseCase` hochladen. Gründe ohne Bild: `BackfillFailure` (keine Quelle, Seite nicht erreichbar, kein Bild,
Bild nicht ladbar, Hochladen fehlgeschlagen). `AppError.Network`/`Certificate` beenden den Lauf (`Failed`), hochgeladene
Bilder bleiben. Abbrechen = Coroutine des `RecipeImageBackfillViewModel` abbrechen (Verlassen des Screens ebenso); Fehlversuche
werden nirgends gemerkt, jeder Lauf versucht alle Kandidaten erneut. Nur Eltern (Kinder: `Forbidden`); der Screen hält das
Display während des Laufs an.
