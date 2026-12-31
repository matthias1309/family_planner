# ADR-0026: Feste Kategorien am Rezept, Filter in der App

- **Status:** Akzeptiert
- **Datum:** 2026-12-31

## Kontext

Die Rezeptliste ist alphabetisch und durchsucht nur Namen. Mit wachsender Sammlung wird sie unübersichtlich, vor allem
beim Auswählen für den Wochenplan (REQ-MEAL-086–092). Die App filtert schon heute die einmal geladene Liste selbst und
zeigt den zuletzt geladenen Stand sofort (ADR-0018). Ältere App-Versionen kennen neue Felder nicht.

## Entscheidung

1. **Feste Werte statt freier Schlagworte:** `RecipeMealType` (`STARTER`, `MAIN`, `DESSERT`; mindestens einer) und
   `RecipeMainIngredient` (acht Werte; höchstens zwei). Die Ernährungsform (Phase 13) wird ein eigenes, weiteres Feld.
2. **Eigene Tabellen** je Gruppe mit `CHECK` auf die Werte, dazu `meal_recipes.categorized_at` („zuletzt von einem
   Elternteil gespeichert“, `NULL` = nur Startwert). Neue Werte einer Gruppe verlangen in SQLite einen Neuaufbau der
   kleinen Tabelle, das bleibt überschaubar.
3. **API additiv:** Fehlt `mealTypes` oder `mainIngredients` in `SaveRecipeRequest` oder ist es `null`, bleibt der Wert beim
   Ändern erhalten; beim Anlegen gilt `MAIN` ohne Hauptzutat. `mainIngredients: []` leert, `mealTypes: []` ist 400.
   Nur wer `mealTypes` mitschickt, bestätigt die Zuordnung (`categorized`).
4. **Eigener Endpunkt** `PUT /recipes/{recipeId}/categories` für das Zuordnen: Er ändert nur die Kategorien und kann
   keine gleichzeitige Änderung an Zutaten oder Schritten überschreiben.
5. **Filter, Suche und Sortierung in der App:** `RecipeSummary` liefert dafür Kategorien, `ingredientNames` und
   `lastPlannedOn`. Der Server berechnet `lastPlannedOn` beim Lesen aus dem Wochenplan (freigegeben, Tag ≤ heute, auch als
   Vor- oder Nachspeise); gespeichert wird es nicht.
6. **Vorschlag für die Hauptzutat in der App:** eine reine Funktion über Zutatennamen. Gespeichert wird nur Bestätigtes.

## Alternativen

- **Freie Schlagworte:** flexibel, führen aber zu Dopplungen („Pasta“, „Nudeln“). Vom Anwender verworfen.
- **Eine Tabelle für alle Gruppen:** Die Werte ließen sich nicht mehr je Gruppe durch `CHECK` absichern.
- **Filter als Query-Parameter des Servers:** jede Auswahl wäre ein Request, und der gemerkte Stand ließe sich nicht filtern.
- **`lastPlannedOn` am Rezept speichern:** müsste bei jedem Verschieben, Löschen, Freigeben und Absagen mitgeführt werden.

## Konsequenzen

- Die Listenantwort wird größer (bis zu 30 Zutatennamen je Rezept). Bei einigen hundert Rezepten im Heimnetz ist das
  unkritisch.
- Neue Enum-Werte in einer Listenantwort kann eine ältere App nicht lesen. Vor neuen Werten müssen alle Handys
  aktualisiert sein; neue Gruppen werden deshalb eigene Felder.
- Ein für die Zukunft geplantes Rezept zählt noch nicht als „gehabt“ und steht bei „Lange nicht gehabt“ weiter oben.
