# Moduldesign: `leisure` – Freizeit-Ideen (Backend und App)

## Abgedeckte Anforderungen

REQ-LEIS-001 bis -006 (Phase 1a Backend/API, Phase 1b App), REQ-LEIS-010 und -011 (Phase 2a Backend/API, Phase 2b App),
REQ-LEIS-020, -021 und -023 (Phase 3a Backend/API, Phase 3b App, ohne Fotos) — siehe
[leisure.prd.md](../01-requirements/leisure.prd.md). Konventionen: Backend-Module
[ADR-0010](../02-architecture/adr/0010-backend-feature-modules.md), App
[ADR-0009](../02-architecture/adr/0009-android-app-architecture.md), Navigation
[ADR-0021](../02-architecture/adr/0021-leisure-main-area.md) und
[ADR-0024](../02-architecture/adr/0024-leisure-diary-tab.md).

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

## Aktivitäten (Phase 2a)

Eine `Activity` ist ein Termin einer Idee: `ideaId`, `schedule` (`core.time.Schedule`), `participantIds`, `status`,
`createdAt`, `updatedAt`, `cancelledAt?`. Titel und Symbol werden von der Idee gelesen, nicht kopiert.

`PLANNED` → `CANCELLED` (Absage bleibt gespeichert, damit die App Teilnehmende informieren kann). „Erledigt“ ist **kein**
DB-Status, sondern abgeleitet: Es gibt einen Tagebucheintrag mit der `activity_id`; die API meldet ihn als
`diaryEntryId`. Grund: Eine erweiterte `CHECK`-Liste bräuchte in SQLite einen Neubau von `leisure_activities`; bei
aktiven Fremdschlüsseln (Flyway läuft in einer Transaktion) würde `DROP TABLE` alle Teilnehmenden mitlöschen.

| Thema | Regel |
|---|---|
| Einplanen | nur Eltern, nur `APPROVED`-Ideen (`409`); auch in der Vergangenheit; mehrere Termine je Idee erlaubt |
| Termin | Startzeit optional, Endzeit nur mit Startzeit; mehrtägig erlaubt |
| Verschieben | ersetzt Termin und Teilnehmende, nur `PLANNED` und nicht erledigt (`409`) |
| Absagen | nur `PLANNED` und nicht erledigt, erneut → `409` |
| Liste | `GET /api/v1/leisure/activities`: letzter Tag ≥ heute (`Europe/Berlin`), auch abgesagte; für alle Rollen |
| Löschsperre | Eine Idee mit kommendem, nicht erledigtem `PLANNED`-Termin ist nicht löschbar (`409`). Vergangene und erledigte Termine werden mitgelöscht und aus dem Kalender entfernt; Tagebucheinträge bleiben |

Ereignisse (ADR-0022), jeweils in der Transaktion der Änderung: `schedule.entry.published.v1` beim Einplanen,
Verschieben und bei einer Elternänderung der Idee (je `PLANNED`-Aktivität); `schedule.entry.withdrawn.v1` beim Absagen
und Löschen. `source = leisure`, `targetType = leisure.idea`. Siehe [calendar.md](calendar.md).

Für die App (2b): Wird eine Idee nach der Absage gelöscht, verschwindet auch die abgesagte Aktivität aus der Liste. Ein
bekannter kommender Termin, der fehlt, gilt deshalb ebenfalls als abgesagt. Würde ein Mitglied gelöscht (heute nicht
möglich), fielen seine Ideen samt Aktivitäten ohne `withdrawn` weg; eine solche Funktion muss die Termine zurückziehen.

## Tagebuch (Phase 3a)

Ein `DiaryEntry` ist ein stattgefundener Termin: `activityId?`, `ideaId?`, Titel, Symbol und Termin als **Kopie**,
`participantIds`, `ratings`, `completedBy?`, `completedAt`.

| Thema | Regel |
|---|---|
| Erledigen | nur Eltern; Beginn heute oder früher (`Europe/Berlin`), ein Wochenendausflug also ab Samstag; abgesagt, künftig oder schon erledigt → `409`. In einer Transaktion: Eintrag anlegen, 👍 der Idee zurücksetzen |
| Teilnehmende | beim Erledigen frei wählbar (1–20 Mitglieder), nicht auf die Eingeplanten beschränkt. Die Kalenderkopie behält die Eingeplanten |
| Offene Termine | `GET …/activities/due`: nur Eltern; `PLANNED`, Beginn ≤ heute, ohne Eintrag |
| Bewertung | alle Mitglieder, auch wer nicht dabei war; `LOVED` 😍, `LIKED` 🙂, `OKAY` 😐, `DISLIKED` 👎; Satz getrimmt, leer → keiner, ≤ 200. Eine je Mitglied, erneut ersetzt; kein Zurücknehmen |
| Sortierung | Beginn absteigend, dann `completedAt` absteigend, dann `id`; Bewertungen älteste zuerst |
| Löschen | nur Eltern; der Termin ist wieder offen, zurückgesetzte 👍 kommen nicht zurück |
| Idee gelöscht | Eintrag bleibt, `ideaId`/`activityId` werden `null` (kein „Nochmal machen“) |
| Mitglied gelöscht | Bewertung und Teilnahme fallen weg, Eintrag bleibt |
| Ereignisse | keine — weder beim Erledigen noch beim Löschen eines Eintrags |

Rechte und Prüfreihenfolge wie oben: Rolle (`403`), Eingabe (`400`), Existenz (`404`), Zustand (`409`). Fotos folgen in
Teil 3c ([ADR-0023](../02-architecture/adr/0023-diary-photo-storage.md)).

Für die App: Ein erledigter Termin, dessen letzter Tag nicht vorbei ist, steht weiter in `GET /activities`; die App
erkennt ihn an `diaryEntryId` (siehe „Tagebuch (Phase 3b)“).

## Schnittstellen

Endpunkte siehe `api/openapi.yaml` (Tag `leisure`):

- `GET|POST /api/v1/leisure/ideas`, `GET|PUT|DELETE /api/v1/leisure/ideas/{ideaId}`
- `POST /api/v1/leisure/ideas/{ideaId}/approval|rejection` (Eltern)
- `PUT|DELETE /api/v1/leisure/ideas/{ideaId}/votes/mine`
- `POST /api/v1/leisure/ideas/{ideaId}/activities` (Eltern), `GET /api/v1/leisure/activities`
- `PUT /api/v1/leisure/activities/{activityId}`, `POST /api/v1/leisure/activities/{activityId}/cancellation` (Eltern)
- `GET /api/v1/leisure/activities/due`, `POST /api/v1/leisure/activities/{activityId}/completion` (Eltern)
- `GET /api/v1/leisure/diary`, `GET|DELETE /api/v1/leisure/diary/{entryId}` (Löschen: Eltern)
- `PUT /api/v1/leisure/diary/{entryId}/ratings/mine`

Filter (drinnen/draußen, Kosten, Dauer) setzt die App auf der geladenen Liste um. Für Hinweise (REQ-LEIS-006) gleicht die App
`GET /ideas` ab (`status`, `authorId`, `decidedAt`), Muster [ADR-0013](../02-architecture/adr/0013-local-reminders-and-status-sync.md).
Die Kopplung an `calendar` läuft über Domänenereignisse ([ADR-0016](../02-architecture/adr/0016-domain-events-outbox.md), [ADR-0022](../02-architecture/adr/0022-calendar-module-entry-sources.md)).

## DB-Tabellen

`leisure_ideas`, `leisure_idea_votes` — Migration `V17__leisure_ideas.sql`; `leisure_activities`,
`leisure_activity_participants` — `V18__leisure_activities.sql` (Zeitstempel als Epoch-Millis, `CHECK` auf Status und
Auswahlfelder); `leisure_diary_entries`, `leisure_diary_participants`, `leisure_diary_ratings` —
`V20__leisure_diary.sql`. Stimmen und Ideen eines gelöschten Mitglieds fallen per `ON DELETE CASCADE` weg.

## App (`feature:leisure`)

Hauptbereich „Freizeit“ (ADR-0021) mit dem Umschalter *Ideen | Kalender | Tagebuch* (ADR-0024, gewählter Reiter in
`LeisureSections`):
Ideenliste, Detailseite (Ändern, Löschen, Link, Freigabe, 👍, Termine), Formular und „Einplanen“. Das Modul kennt kein anderes Feature-Modul; Namen zu `authorId`/`voterIds` kommen aus `GET /api/v1/members`
(unbekannt: „Jemand“). Ideen sind nur online lesbar, ohne Offline-Cache.

| Thema | Regel |
|---|---|
| Abschnitte | Eltern: „Warten auf Freigabe“ oben, „Abgelehnt“ unten. Kind: „Meine Vorschläge“ (eigene wartende und abgelehnte) |
| Filter | Ort (drinnen/draußen), Kosten, Dauer: je „alle“ oder ein Wert. *egal* passt drinnen wie draußen; ohne Angabe ausgeblendet. Gefiltert werden nur freigegebene Ideen |
| 👍 | Die App ersetzt die Idee mit der Serverantwort und sortiert wie das Backend neu, ohne weiteren Request |
| Namen | Stimmen stehen als „👍 Namen“, Teilnehmende eines Termins als „Dabei: Namen“, damit man sie nicht verwechselt. Das Formular zum Verschieben bestätigt mit „Speichern“, weil sich dort auch nur die Teilnehmenden ändern lassen |
| Freigabe | `Idea.version` = `updatedAt` des Servers als Originaltext, unverändert zurückgeschickt. Bei `409` neu laden und „Die Idee wurde inzwischen geändert“ |
| Hinweise | Abgleich nach ADR-0013 (alle 30 min, beim App-Start, nach Anlegen/Prüfen), Stand in `leisure_notices.json`; erster Lauf meldet nichts. Eltern: neu wartende Ideen anderer. Kind: Entscheidung zu eigenen Ideen samt Begründung |
| Leiste | Eltern sehen die Zahl wartender Ideen aus dem Abgleich-Stand; Kinder keine Zahl |
| Benachrichtigung | Kanal `leisure`, IDs ab `300000`; Tippen öffnet „Freizeit“ |

### Termine an der Idee (Phase 2b)

| Thema | Regel |
|---|---|
| Anzeige | Liste: nächster geplanter Termin je Idee. Detail: alle kommenden geplanten Termine, für alle Rollen. Scheitert nur `GET /leisure/activities`, fehlen in der Liste die Termine ohne Meldung; das Detail behält die gezeigten, meldet den Fehler und bietet kein „Einplanen“ an |
| Einplanen | nur Eltern, nur freigegebene Ideen; Vorbelegung nächster Samstag (heute, wenn Samstag), ganztägig, alle; Dauer *Wochenende* bis Sonntag |
| Absagen | mit Rückfrage; der Termin verschwindet, die Idee bleibt |
| Hinweise (REQ-LEIS-011) | Abgleich mit den Ideen-Hinweisen, Stand in `leisure_activity_notices.json`, erster Lauf meldet nichts. An Teilnehmende: eingeplant, verschoben, abgesagt, „nicht mehr dabei“. Fehlt ein bekannter kommender Termin, gilt er als abgesagt |
| Eigene Änderungen | Einplanen, Verschieben und Absagen schreiben den Stand sofort fort (unter demselben Mutex wie der Abgleich), damit das eigene Handy sie nicht meldet. Läuft ein Abgleich zwischen Server-Antwort und Fortschreiben, kann eine überflüssige Meldung entstehen |
| Bekannte Grenze | Wird ein Termin in die Vergangenheit verschoben, verschwindet er aus der Liste und wird als abgesagt gemeldet |
| Benachrichtigung | Kanal `leisure`, IDs ab `500000`; Tippen öffnet „Freizeit“ mit Reiter *Kalender* |

### Tagebuch (Phase 3b)

| Thema | Regel |
|---|---|
| Reiter | *Tagebuch*, für alle Rollen; nur online, ohne Offline-Cache, Hinweise oder Zahl an der Leiste |
| Zum Abhaken | nur Eltern: oben alle offenen Termine aus `GET …/activities/due`. Scheitert nur dieser Abruf, erscheint das Tagebuch trotzdem mit einer Meldung. Kinder rufen ihn nicht auf |
| Erledigen | Dialog, Teilnehmende mit den Eingeplanten vorbelegt (gelöschte Mitglieder fallen weg), „Alle“; mindestens eine Person. Danach bleibt man in der Liste, die neu lädt. `409`/`404` → Meldung und Neuladen |
| Liste | Reihenfolge des Servers (neueste zuerst), Datum und Bewertungsübersicht („😍 2  🙂 1“) |
| Eintrag | Teilnehmende, Bewertungen mit Namen, eigene Bewertung (vier Stimmungen, Satz ≤ 200). Ein Neuladen überschreibt keine ungespeicherte Eingabe |
| Nochmal machen | öffnet die Idee; nur mit `ideaId` |
| Löschen | nur Eltern, mit Rückfrage |
| Erledigte Termine an der Idee | „✓ Erledigt“, ohne Verschieben/Absagen; in der Ideenliste kein „nächster Termin“ |
| Keine „abgesagt“-Meldung | Der Abgleich-Stand merkt sich `isCompleted` je Termin (auch beim Erledigen auf diesem Gerät); ein verschwundener erledigter Termin wird nicht gemeldet. Verschwindet ein nicht als erledigt bekannter Termin, liest der Abgleich `GET /diary` und nimmt Termine mit passendem Eintrag aus (`activityId = null`, gleicher Titel, Symbol und Termin). Scheitert der Abruf, bleibt der Stand unverändert und der nächste Lauf versucht es erneut |

## Tests

Unit: `IdeaTest`, `IdeaServiceTest`, `IdeaReviewServiceTest`, `IdeaVoteServiceTest`. Integration: `ExposedIdeaRepositoryTest`,
`LeisureIdeasApiTest` (mit Vertragsprüfung). Aktivitäten: `ActivityServiceTest`, `ExposedActivityRepositoryTest`,
`LeisureActivitiesApiTest`. Tagebuch: `DiaryEntryTest`, `DiaryServiceTest`, `ExposedDiaryRepositoryTest`,
`LeisureDiaryApiTest`.

App: `ValidationTest`, `IdeaRulesTest`, `UseCasesTest`, `IdeaNoticeRulesTest`, `SyncIdeaNoticesUseCaseTest`,
`RemoteIdeaRepositoryTest`, `DataStoreIdeaNoticeStoreTest`, `AndroidIdeaNotifierTest`, `ViewModelsTest`,
`IdeaScreensTest`, `RejectIdeaDialogTest`, `LeisureModuleTest` sowie `AppNavHostTest`; zu den Terminen
`ActivityRulesTest`, `ActivityUseCasesTest`, `ActivityNoticeRulesTest`, `SyncActivityNoticesUseCaseTest`,
`RemoteActivityRepositoryTest`, `DataStoreActivityNoticeStoreTest`, `AndroidActivityNotifierTest`,
`ActivityEditViewModelTest`, `ActivityScreensTest`; zum Tagebuch `DiaryRulesTest`, `DiaryUseCasesTest`,
`RemoteDiaryRepositoryTest`, `DiaryViewModelsTest`, `DiaryScreensTest`.
