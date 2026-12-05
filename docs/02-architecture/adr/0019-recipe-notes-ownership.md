# ADR-0019: Rezept-Notizen — Autorschaft aus dem Geräte-Token

- **Status:** Akzeptiert
- **Datum:** 2026-12-05

## Kontext

Zu jedem Rezept gibt es einen gemeinsamen Notizbereich (REQ-MEAL-064–069). Jedes Familienmitglied, auch ein Kind,
hat darin höchstens einen eigenen Beitrag (Freitext, 1–500 Zeichen). Nur der Autor darf seinen Beitrag schreiben,
überschreiben oder löschen; Eltern dürfen fremde Beiträge löschen, aber nicht ändern.

Bisher gibt es im Modul `meals` zwei Rechte-Muster: „nur Eltern“ (`requireParent`, z. B. Rezepte) und „Kind nur für
sich“ (Gericht einreichen: `cookId` im Request muss die eigene ID sein, sonst 403). Das zweite Muster verlangt, dass
jede Route den Vergleich selbst prüft — vergisst man ihn, kann ein Gerät im Namen eines anderen Mitglieds schreiben.
Für Notizen ist genau diese Fälschung das Hauptrisiko.

## Entscheidung

1. **Autor kommt nur aus dem Token.** Schreiben und eigenes Löschen laufen über eine Ressource „mein Beitrag“:
   `PUT /api/v1/meals/recipes/{recipeId}/notes/mine` und `DELETE …/notes/mine`. Request und Pfad enthalten keine
   Mitglieds-ID; der Server nimmt immer `principal.memberId`. Einen fremden Beitrag zu schreiben ist damit über die API
   nicht ausdrückbar, statt nur verboten.
2. **Moderation als eigene Route:** `DELETE /api/v1/meals/recipes/{recipeId}/notes/{memberId}` — erlaubt, wenn
   `memberId` das eigene Mitglied ist oder der Aufrufer Elternteil ist; sonst 403. Bearbeiten fremder Beiträge gibt es
   nicht.
3. **Ein Beitrag je Person:** Tabelle `meal_recipe_notes` mit Primärschlüssel `(recipe_id, member_id)`; `PUT` ist ein
   Upsert (anlegen oder ersetzen, `updated_at` neu). Gleichzeitiges Schreiben desselben Mitglieds von zwei Geräten:
   der letzte gewinnt.
4. **Bindung ans Rezept:** `recipe_id … REFERENCES meal_recipes(id) ON DELETE CASCADE`; Rezept ändern lässt Notizen
   stehen. Beim Übernehmen in ein Gericht (ADR-0012) wird nichts kopiert; die Kochansicht liest die Notizen des
   Rezepts über `dish.recipeId`.
5. **Lesen mit dem Rezept:** `GET /api/v1/meals/recipes/{recipeId}` liefert die Beiträge additiv als `notes`
   (Autor-ID, Text, `updatedAt`), zuletzt geänderte zuerst. `PUT`/`DELETE` antworten mit der vollständigen, aktuellen
   Notizliste, damit die App ohne zweiten Abruf neu zeichnet. Namen löst die App über die Mitgliederliste auf.
6. **Idempotentes Löschen:** Löschen eines nicht (mehr) vorhandenen Beitrags antwortet wie Erfolg (REQ-MEAL-066);
   ein unbekanntes Rezept bleibt 404.

## Alternativen

- **`authorId` im Request und serverseitiger Vergleich** (Muster wie `cookId`): funktioniert, hängt aber an jeder
  einzelnen Prüfung; ein fehlender Vergleich wäre eine stille Rechte-Lücke.
- **Notizen im `SaveRecipeRequest` mitschicken:** Rezepte ändern nur Eltern; Kinder bräuchten dann Schreibrechte aufs
  Rezept, und gleichzeitige Änderungen würden Beiträge anderer überschreiben.
- **Eigener Notiz-Abruf `GET …/notes`:** sauberer getrennt, aber ein zusätzlicher Round-Trip pro Rezeptansicht ohne
  Mehrwert (YAGNI); lässt sich später ergänzen.
- **Mehrere Notizen je Person mit eigener ID:** vom Anwender verworfen (PRD, Decisions Log).

## Konsequenzen

- Die Rechteprüfung „nur eigener Beitrag“ ist strukturell gesichert; Tests müssen vor allem die Moderations-Route
  (Kind → fremd: 403, Elternteil → fremd: 204) und den Upsert abdecken.
- `Recipe` im OpenAPI-Vertrag bekommt ein additives Feld `notes`; ältere App-Versionen ignorieren es.
- Notizen sind nicht offline lesbar; sie folgen der Rezeptansicht. „Rezepte offline lesen“ bleibt im Backlog.
- Neue Flyway-Migration im Modul `meals` (nächste freie Versionsnummer, derzeit V15).
