# Moduldesign: `leisure` – Freizeit-Ideen (Backend)

## Abgedeckte Anforderungen

REQ-LEIS-001 bis -005 (Phase 1a, Backend/API), von REQ-LEIS-006 nur die Datenbasis — siehe
[leisure.prd.md](../01-requirements/leisure.prd.md). Die App (inkl. Hinweise und Navigations-ADR) folgt in Phase 1b.
Konventionen für Feature-Module: [ADR-0010](../02-architecture/adr/0010-backend-feature-modules.md).

## Domänenmodell & Regeln

| Begriff | Definition |
|---|---|
| `Idea` | `title` (1–40), `emoji` (Pflicht, 1–16), `note?` (≤ 500), `link?` (≤ 500, nur `http`/`https` mit Host), `setting?`, `cost?`, `duration?`, `authorId`, `voterIds` |
| `IdeaSetting` | `INDOOR`, `OUTDOOR`, `EITHER` |
| `IdeaCost` | `FREE` (kostenlos), `LOW` (€), `HIGH` (€€) |
| `IdeaDuration` | `SHORT` (1–2 h), `HALF_DAY`, `FULL_DAY`, `WEEKEND` |
| `IdeaStatus` | Ideen der Eltern entstehen `APPROVED`, Ideen der Kinder `PENDING` |
| Sichtbarkeit | `APPROVED` sehen alle; `PENDING`/`REJECTED` nur Autor und Eltern. Unsichtbar = `404`, damit fremde Ideen nicht erraten werden |
| Sortierung | `APPROVED` nach Anzahl 👍 (absteigend), dann neueste; danach `PENDING`, dann `REJECTED` (je neueste zuerst); Gleichstand nach `id` |
| 👍 | höchstens eines je Mitglied und Idee, nur bei `APPROVED`; geben und zurücknehmen sind idempotent; `voterIds` älteste Stimme zuerst |

### Zustände

`PENDING` → `APPROVED` | `REJECTED` (Eltern, einmalig, Ablehnung mit Begründung 1–200).
Freigeben und Ablehnen nennen den gesehenen Stand (`updatedAt`); hat das Kind die Idee inzwischen geändert, folgt `409`
und sie bleibt `PENDING`. So wird nichts Ungeprüftes veröffentlicht.
`REJECTED` → `PENDING`, wenn das Kind als Autor die Idee ändert; Begründung und Entscheidung werden dabei geleert.

### Rechte

| Aktion | Eltern | Kind (Autor) | Kind (andere) |
|---|---|---|---|
| Anlegen | ja (`APPROVED`) | ja (`PENDING`) | – |
| Freigeben / Ablehnen | nur `PENDING`, sonst `409` | `403` | `403` |
| Ändern | jede, Status bleibt | `PENDING`/`REJECTED`; `APPROVED` → `409` | sichtbar → `403`, unsichtbar → `404` |
| Löschen | jede | eigene, jeder Status | sichtbar → `403`, unsichtbar → `404` |
| 👍 | `APPROVED` | `APPROVED` | `APPROVED` |

Prüfreihenfolge: reine Eltern-Aktionen Rolle (`403`) vor Eingabe (`400`); sonst Eingabe (`400`), Existenz und Sichtbarkeit
(`404`), Recht an der Idee (`403`), Zustand (`409`). Freigabe, Ändern durch das Kind und 👍 laufen in einer Transaktion mit
bedingtem Schreiben: eine gleichzeitige Freigabe wird durch eine Kind-Änderung nicht zurückgesetzt.

## Schnittstellen

Endpunkte siehe `api/openapi.yaml` (Tag `leisure`):

- `GET|POST /api/v1/leisure/ideas`, `GET|PUT|DELETE /api/v1/leisure/ideas/{ideaId}`
- `POST /api/v1/leisure/ideas/{ideaId}/approval|rejection` (Eltern)
- `PUT|DELETE /api/v1/leisure/ideas/{ideaId}/votes/mine`

Filter (drinnen/draußen, Kosten, Dauer) setzt die App auf der geladenen Liste um. Für Hinweise (REQ-LEIS-006) gleicht die App
`GET /ideas` ab (`status`, `authorId`, `decidedAt`), Muster [ADR-0013](../02-architecture/adr/0013-app-background-notifications.md).
Phase 1 erzeugt keine Domänenereignisse; die Kopplung an `calendar` folgt in Phase 2 ([ADR-0016](../02-architecture/adr/0016-domain-events-outbox.md)).

## DB-Tabellen

`leisure_ideas`, `leisure_idea_votes` — Migration `V17__leisure_ideas.sql` (Zeitstempel als Epoch-Millis, `CHECK` auf Status und
Auswahlfelder). Stimmen und Ideen eines gelöschten Mitglieds fallen per `ON DELETE CASCADE` weg.

## Tests

Unit: `IdeaTest`, `IdeaServiceTest`, `IdeaReviewServiceTest`, `IdeaVoteServiceTest`. Integration: `ExposedIdeaRepositoryTest`,
`LeisureIdeasApiTest` (mit Vertragsprüfung).
