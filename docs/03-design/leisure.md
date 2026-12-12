# Moduldesign: `leisure` – Freizeit-Ideen (Backend und App)

## Abgedeckte Anforderungen

REQ-LEIS-001 bis -006 (Phase 1a Backend/API, Phase 1b App) — siehe
[leisure.prd.md](../01-requirements/leisure.prd.md). Konventionen: Backend-Module
[ADR-0010](../02-architecture/adr/0010-backend-feature-modules.md), App
[ADR-0009](../02-architecture/adr/0009-android-app-architecture.md), Navigation
[ADR-0021](../02-architecture/adr/0021-leisure-main-area.md).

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
`GET /ideas` ab (`status`, `authorId`, `decidedAt`), Muster [ADR-0013](../02-architecture/adr/0013-local-reminders-and-status-sync.md).
Phase 1 erzeugt keine Domänenereignisse; die Kopplung an `calendar` folgt in Phase 2 ([ADR-0016](../02-architecture/adr/0016-domain-events-outbox.md)).

## DB-Tabellen

`leisure_ideas`, `leisure_idea_votes` — Migration `V17__leisure_ideas.sql` (Zeitstempel als Epoch-Millis, `CHECK` auf Status und
Auswahlfelder). Stimmen und Ideen eines gelöschten Mitglieds fallen per `ON DELETE CASCADE` weg.

## App (`feature:leisure`)

Hauptbereich „Freizeit“ (ADR-0021) mit drei Bildschirmen: Ideenliste, Detailseite (Ändern, Löschen, Link, Freigabe, 👍)
und Formular. Das Modul kennt kein anderes Feature-Modul; Namen zu `authorId`/`voterIds` kommen aus `GET /api/v1/members`
(unbekannt: „Jemand“). Ideen sind nur online lesbar, ohne Offline-Cache.

| Thema | Regel |
|---|---|
| Abschnitte | Eltern: „Warten auf Freigabe“ oben, „Abgelehnt“ unten. Kind: „Meine Vorschläge“ (eigene wartende und abgelehnte) |
| Filter | Ort (drinnen/draußen), Kosten, Dauer: je „alle“ oder ein Wert. *egal* passt drinnen wie draußen; ohne Angabe ausgeblendet. Gefiltert werden nur freigegebene Ideen |
| 👍 | Die App ersetzt die Idee mit der Serverantwort und sortiert wie das Backend neu, ohne weiteren Request |
| Freigabe | `Idea.version` = `updatedAt` des Servers als Originaltext, unverändert zurückgeschickt. Bei `409` neu laden und „Die Idee wurde inzwischen geändert“ |
| Hinweise | Abgleich nach ADR-0013 (alle 30 min, beim App-Start, nach Anlegen/Prüfen), Stand in `leisure_notices.json`; erster Lauf meldet nichts. Eltern: neu wartende Ideen anderer. Kind: Entscheidung zu eigenen Ideen samt Begründung |
| Leiste | Eltern sehen die Zahl wartender Ideen aus dem Abgleich-Stand; Kinder keine Zahl |
| Benachrichtigung | Kanal `leisure`, IDs ab `300000`; Tippen öffnet „Freizeit“ |

## Tests

Unit: `IdeaTest`, `IdeaServiceTest`, `IdeaReviewServiceTest`, `IdeaVoteServiceTest`. Integration: `ExposedIdeaRepositoryTest`,
`LeisureIdeasApiTest` (mit Vertragsprüfung).

App: `ValidationTest`, `IdeaRulesTest`, `UseCasesTest`, `IdeaNoticeRulesTest`, `SyncIdeaNoticesUseCaseTest`,
`RemoteIdeaRepositoryTest`, `DataStoreIdeaNoticeStoreTest`, `AndroidIdeaNotifierTest`, `ViewModelsTest`,
`IdeaScreensTest`, `RejectIdeaDialogTest`, `LeisureModuleTest` sowie `AppNavHostTest`.
