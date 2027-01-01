# ADR-0027: Ernährungsform am Rezept

- **Status:** Akzeptiert
- **Datum:** 2027-01-01

## Kontext

Phase 13 ergänzt die dritte Gruppe aus [ADR-0026](0026-recipe-categories.md): vegetarisch, vegan, laktosefrei,
glutenfrei (REQ-MEAL-093–095). Anders als bei Mahlzeit und Hauptzutat kann eine falsche Angabe gesundheitlich schaden.
Die vorhandenen Rezepte sind seit Phase 12 zugeordnet, ihre Ernährungsform ist aber unbekannt. App 0.19.0 kennt das Feld
nicht.

## Entscheidung

1. **Eigenes Feld `diets`** (`RecipeDiet`: `VEGETARIAN`, `VEGAN`, `LACTOSE_FREE`, `GLUTEN_FREE`) in eigener Tabelle, wie in
   ADR-0026. Fehlt es oder ist es `null`, bleibt der Wert erhalten; `[]` entfernt alle.
2. **Ein fehlender Wert heißt „nicht geprüft“**, nie „enthält …“. Die App schlägt keine Ernährungsform vor.
3. **Eigene Bestätigung** `meal_recipes.diets_confirmed_at`, in der Liste `dietsConfirmed`. Nur wer `diets` mitschickt,
   bestätigt sie. `categorized` bleibt unberührt. Die Bestätigung steuert nur „Rezepte zuordnen“, nicht die Anzeige.
4. **„Vegan“ schließt „vegetarisch“ und „laktosefrei“ ein.** Der Server ergänzt beide beim Speichern. In der App sind sie
   gesperrt, solange „vegan“ gewählt ist, und verschwinden mit ihm.
5. **Fleisch oder Fisch schließt „vegetarisch“ und „vegan“ aus.** Schickt der Aufrufer `diets` mit, ist das 400. Setzt eine
   ältere App Fleisch oder Fisch an einem vegetarischen Rezept, verwirft der Server alle Ernährungsformen samt
   Bestätigung; das Rezept erscheint wieder in „Rezepte zuordnen“.
6. **`PUT …/categories` führt die Werte in der Schreibtransaktion zusammen.** So überschreibt eine ältere App keine
   gleichzeitig gespeicherte Ernährungsform.

## Alternativen

- **`categorized_at` zurücksetzen statt eigener Bestätigung:** App 0.19.0 würde alle Rezepte erneut anzeigen, ohne dass das
  Bestätigen dort die Ernährungsform klärt.
- **400 auch für ältere Apps:** Dort ließe sich der Fehler nicht beheben, weil das Feld fehlt.
- **Nur „vegetarisch“ und „vegan“ verwerfen:** Ein über „vegan“ gesetztes „laktosefrei“ bliebe ungeprüft stehen.
- **Dritter Zustand „enthält Laktose/Gluten“:** mehr Pflege ohne Nutzen für den Filter; vom PRD ausgeschlossen.

## Konsequenzen

- Nach dem Update erscheinen alle Rezepte noch einmal in „Rezepte zuordnen“, mit vorausgewählter Mahlzeit und Hauptzutat.
- Auch ein geprüftes Rezept, das Laktose enthält, trägt weiter „nicht geprüft“. Das ist ungenau, aber sicher.
- Ändert jemand nur die Zutaten, bleibt die Ernährungsform stehen. Die Verantwortung liegt beim Elternteil.
