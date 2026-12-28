# ADR-0025: Vor- und Nachspeise als Teil des Tagesgerichts

- **Status:** Akzeptiert
- **Datum:** 2026-12-28

## Kontext

Ein Tag hat höchstens ein Gericht mit einem Koch, einem Status und einer Kochbestätigung. Daran hängen der eindeutige
Index auf `meal_date`, die Regel „ein Gericht je Kind und Planwoche“, Wochenstatus, Absage, Erinnerungen und Kochpunkte.
Die Familie möchte zu einem Gericht eine Vor- oder Nachspeise planen, mit Zutaten und Rezept (REQ-MEAL-081–085).

## Entscheidung

1. **Teil des Gerichts:** Vor- und Nachspeise sind `courses` eines `Dish` (`STARTER`, `DESSERT`, je höchstens einmal) mit
   Name, Zutaten und optionalem Rezeptbezug. Koch, Tag, Status, Frist und Kochbestätigung gibt es nur am Gericht.
2. **Eigene Tabellen:** `meal_dish_courses` und `meal_dish_course_ingredients`. Bestehende Tabellen bleiben unverändert;
   eine Gang-Spalte in `meal_dish_ingredients` verlangte in SQLite einen Neuaufbau der Tabelle (Primärschlüssel).
3. **API additiv:** `Dish.courses` ist optional. In `SaveDishRequest` heißt `courses` fehlend oder `null`: beim Ändern
   **unverändert lassen**, beim Anlegen keine; eine Liste (auch `[]`) **ersetzt** alle. Ältere Apps kennen das Feld nicht
   und löschen so nichts. Zwei Felder `starter`/`dessert` könnten „entfernt“ und „unbekannt“ nicht unterscheiden, weil
   beide Seiten `null` beim Serialisieren weglassen.
4. **Pflicht-Zutat nur am Hauptgericht:** Für Kinder bleiben Zutaten der Vor- und Nachspeise optional.

## Alternativen

- **Eigenes Gericht je Gang:** erlaubt verschiedene Köche, verlangt aber neue Regeln für Kochtage, Wochenstatus, Absage,
  Freigabe und Punkte. Vom Anwender abgelehnt.
- **Nur ein Textfeld:** klein, aber die Zutaten fehlten auf der Einkaufsliste.

## Konsequenzen

- Wochenstatus, Absage, Erinnerungen und Kochpunkte bleiben unverändert.
- Die Einkaufsliste nennt als Herkunft den Namen des Gangs, bei gleicher `dishId`.
- Eine ältere App zeigt Vor- und Nachspeise nicht an; Eltern könnten sie dort ungesehen freigeben. Deshalb werden nach 11b
  alle Handys aktualisiert.
- Verschiedene Köche für Haupt- und Nachspeise wären später ein neues ADR.
