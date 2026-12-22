# Moduldesign: `tasks` – Aufgabenkatalog und Board (Backend)

## Abgedeckte Anforderungen

REQ-TASK-010, REQ-TASK-020, -021, -022, -023, -024, -025 (Phase 2, Backend/API) sowie REQ-TASK-011, -026, -027, -028 (Phase 4, Backend/API) sowie REQ-TASK-029 (Phase 6, Backend/API) —
siehe [tasks.prd.md](../01-requirements/tasks.prd.md). Die App-Seite beschreiben die Abschnitte zu Phase 3 (Board), Phase 5 (Fristen & Pool) und Phase 7 (Notiz). Konventionen für Feature-Module: [ADR-0010](../02-architecture/adr/0010-backend-feature-modules.md);
Ereignisse an andere Module: [ADR-0016](../02-architecture/adr/0016-domain-events-outbox.md).

## Domänenmodell & Regeln

| Begriff | Definition |
|---|---|
| `CatalogTask` | Vorbereitete Aufgabe („Magnetschild“): `title` (1–40), `emoji?` (≤ 16, leer = keins), `points` (1–100), `archived`, `childSelectable` (Pool-Freigabe, Standard `false`) |
| `TaskCard` | Karte eines Kindes. Titel, Symbol, Punkte sind beim Zuweisen **kopiert**; `catalogTaskId` nur Herkunft (`SET NULL` beim Löschen). Dazu `dueAt?` (Frist, gespeichert als UTC-Millis), `selfAssigned` (aus dem Pool genommen) und das **abgeleitete** `reportedLate` |
| Frist (`dueAt`) | optional; beim Setzen (Zuweisen oder `due-date`) nach „jetzt“ und höchstens 365 Tage voraus, sonst `400`; `null` entfernt sie. Änderbar nur für Eltern und nur in `TODO`/`REVIEW` (`DONE` → `409`). Übergänge fassen sie nie an |
| Notiz (`note`) | optionaler einmaliger Hinweis an der **Karte**, nie an der Katalogaufgabe; getrimmt, leer = keine, sonst 1–200 Zeichen (Zeilenumbrüche erlaubt). Beim Zuweisen je Aufgabe über `notes`; ändern/entfernen nur Eltern in `TODO`/`REVIEW` (`DONE` oder selbst genommen → `409`). Übergänge fassen sie nie an; alle Mitglieder lesen sie; `task.accepted.v1` enthält sie nicht |
| `reportedLate` | nicht gespeichert: `dueAt` gesetzt und `(reportedAt ?: doneAt) > dueAt`; genau auf die Frist = pünktlich; nach Zurückweisen/Zurückziehen automatisch `false`. „Überfällig“ berechnet die App aus `dueAt` und Geräteuhr |
| Pool | aktive Katalogaufgaben mit `childSelectable`, nach Titel; lesbar für alle Mitglieder. Freigabe am Katalog: neu = `false`; `PUT` ohne Feld lässt den Wert **unverändert** (alte App) |
| `TaskStatus` | `TODO` → `REVIEW` → `DONE`; `DONE` ist endgültig |
| Löschen im Katalog | archiviert (`archived_at`); archivierte Aufgaben sind nicht zuweisbar und nicht änderbar |
| Zuweisen | nur an Mitglieder mit Rolle `CHILD`; 1–20 Katalog-IDs je Aufruf, Duplikate ergeben je eine Karte |
| Board | eine Spur je Kind (nach Name), auch leer; Karten `TODO` (nach `assignedAt`), `REVIEW` (nach `reportedAt`), `DONE` der letzten 7 Tage (neueste zuerst) |
| Verlauf | alle `DONE`-Karten eines Kindes, neueste zuerst, `limit` 1–100 (Standard 50) |

### Statusmaschine (Rolle × Übergang)

| Übergang | Endpunkt | Wer | von → nach | Besonderheit |
|---|---|---|---|---|
| `REPORT` | `…/report` | Kind, eigene Karte | `TODO` → `REVIEW` | löscht `rejectionReason`, setzt `reportedAt` |
| `WITHDRAW` | `…/withdrawal` | Kind, eigene Karte | `REVIEW` → `TODO` | löscht `reportedAt` |
| `ACCEPT` | `…/acceptance` | Eltern | `REVIEW`/`TODO` → `DONE` | setzt `doneAt`, `doneBy`; schreibt `task.accepted.v1` in derselben Transaktion |
| `REJECT` | `…/rejection` | Eltern | `REVIEW` → `TODO` | optionale Begründung (≤ 200) wird gespeichert |
| Entfernen | `DELETE …/cards/{id}` | Eltern | `TODO`/`REVIEW` → gelöscht | `DONE` → `409` |
| Pool nehmen | `POST …/pool/{catalogTaskId}/cards` | nur Kind, für sich | neu → `TODO`, mit `alreadyDone` → `REVIEW` (`reportedAt` = jetzt) | `selfAssigned = true`, `dueAt` leer; Eltern → `403`, nicht freigegeben → `403`, archiviert → `409`, unbekannt → `404` |
| Zurücklegen | `DELETE …/cards/{id}` | Kind, eigene `selfAssigned`-Karte | `TODO` → gelöscht | zugewiesene/fremde Karte → `403`; eigene selbst genommene in `REVIEW`/`DONE` → `409` |

Falsche Rolle oder fremde Karte → `403`; falscher Ausgangsstatus → `409`; das bedingte `UPDATE … WHERE status IN (…)` entscheidet
atomar (zweite gleichzeitige Abnahme trifft 0 Zeilen, es entsteht kein zweites Ereignis).

## Schnittstellen

Endpunkte siehe `api/openapi.yaml` (Tag `tasks`):

- `GET|POST /api/v1/tasks/catalog` (Eltern; `?includeArchived=true`), `PUT|DELETE /api/v1/tasks/catalog/{catalogTaskId}` (Eltern; DELETE archiviert, 204)
- `POST /api/v1/tasks/cards` (Eltern, 201; optional `dueAt` für alle Karten des Aufrufs und `notes: [{catalogTaskId, note}]` je Aufgabe; fremde oder doppelte `catalogTaskId` → `400`, dann entsteht keine Karte), `DELETE /api/v1/tasks/cards/{cardId}` (Eltern; Kinder nur eigene selbst genommene `TODO`-Karten, 204)
- `PUT /api/v1/tasks/cards/{cardId}/due-date` (Eltern; `{dueAt: date-time | null}`, 200 mit der Karte)
- `PUT /api/v1/tasks/cards/{cardId}/note` (Eltern; `{note: string | null}`, 200 mit der Karte)
- `GET /api/v1/tasks/pool` (alle Mitglieder), `POST /api/v1/tasks/pool/{catalogTaskId}/cards` (nur Kinder, `{alreadyDone}`, 201)
- `GET /api/v1/tasks/board`, `GET /api/v1/tasks/members/{memberId}/history` (alle Mitglieder)
- `POST /api/v1/tasks/cards/{cardId}/report|withdrawal|acceptance|rejection` (200 mit der geänderten Karte)

Nach `acceptance` ruft `BoardService` `EventNotifier.dispatchPending()` auf; Fehler der Zustellung scheitern den Request nicht.

## DB-Tabellen

`task_catalog`, `task_cards` — Migration `V8__tasks.sql` (Zeitstempel als Epoch-Millis, IDs als UUID-Text; `CHECK` auf Status und Punkte).
`V14__tasks_due_dates_pool.sql` ergänzt `task_catalog.child_selectable`, `task_cards.due_at` und `task_cards.self_assigned` (Bool als `INTEGER` mit `CHECK`).
`V21__tasks_note.sql` ergänzt `task_cards.note` (nullable).
Ereignisse liegen in `core_domain_events` (Migration `V7`, siehe [core.md](core.md)).

## Eingabegrenzen

Titel 1–40, Symbol ≤ 16, Punkte 1–100, 1–20 Aufgaben je Zuweisung, Begründung ≤ 200, Verlauf-`limit` 1–100, Frist ≤ 365 Tage voraus (`DUE_DATE_MAX_DAYS`), Notiz ≤ 200 (`NOTE_MAX`).

## Unit-Testfälle

`CatalogServiceTest`, `TaskTransitionsTest`, `BoardServiceTest`, `DueDatesTest`, `PoolServiceTest` (Fakes in `tasks/src/test/.../fakes`): Validierung und Grenzen, Kopieren
beim Zuweisen, nur Kinder, archivierte/unbekannte Aufgaben, Spuren und Sortierung, 7-Tage-Fenster, Rechte je Übergang, Abnahme
schreibt genau ein Ereignis, Zurückweisen mit/ohne Grund, `DONE` ist endgültig, Entfernen. Integration: `ExposedCatalogRepositoryTest`,
`ExposedTaskCardRepositoryTest` (echte SQLite, Ereignis atomar, parallele Abnahme, Migrations-Checks), API: `TasksCatalogApiTest`,
`TasksBoardApiTest`, `TasksPoolApiTest` (Vertragsprüfung gegen `openapi.yaml`).
Phase 4 ergänzt: Fristgrenzen, Verspätung (abgeleitet), Pool-Regeln, Zurücklegen, Freigabe bleibt bei `PUT` ohne Feld.
`PUT …/due-date` verlangt den Schlüssel `dueAt` im Body: `{}` → `400`, nur ein explizites `null` entfernt die Frist (das projektweite JSON würde ein fehlendes Nullable-Feld sonst still als `null` lesen).

Phase 6 ergänzt `NotesTest` (Regeln, Zuweisen, Ändern, Übergänge), Repository-Fälle zur Spalte `note` und `TasksNoteApiTest`.
`PUT …/note` verlangt wie `due-date` den Schlüssel im Body: `{}` → `400`, nur ein explizites `null` (oder leerer Text) entfernt die Notiz.

## App-Seite (Phase 3)

Modul `android/feature/tasks` (Paket `de.familyplanner.android.feature.tasks`, Aufbau `domain/` · `data/` · `ui/` wie `feature:meals`; die beiden
Module kennen sich nicht, ADR-0001/0009). Keine Backend- oder API-Änderung. Lokaler Stand und Hinweise folgen
[ADR-0011](../02-architecture/adr/0011-offline-read-cache.md) und [ADR-0013](../02-architecture/adr/0013-local-reminders-and-status-sync.md),
die Navigation [ADR-0014](../02-architecture/adr/0014-app-main-navigation.md).

### Bildschirme

| Bildschirm | Route | Wer | Inhalt |
|---|---|---|---|
| Board | `TasksHomeRoute` (Hauptbereich „Aufgaben“) | alle | Reiter je Kind (Kind: eigene Spur zuerst, Eltern: zusätzlich „Zur Abnahme (n)“ vorn); Abschnitte Todo · Zur Abnahme · Erledigt (7 Tage); „Verlauf anzeigen“ |
| Zuweisen | `AssignRoute(memberId?)` | Eltern | Kind wählen (vorbelegt mit dem aktuellen Reiter), Katalogaufgaben abhaken, „Zuweisen (n)“, 1–20 |
| Katalog | `CatalogRoute` | Eltern | aktive Aufgaben, „Neu“, Antippen = bearbeiten |
| Katalog bearbeiten | `CatalogEditRoute(id?)` | Eltern | Titel (0/40), Symbol, Punkte-Stepper 1–100, Archivieren mit Bestätigung |
| Verlauf | `HistoryRoute(memberId, name)` | alle | die letzten 50 erledigten Karten, neueste zuerst |
| „Heute“-Karte | `TodayTasksRoute` | alle | Kind: „Deine Aufgaben“ (Anzahl offen, bis zu 3 Titel, Zahl zurückgewiesener); Eltern: „n warten auf Abnahme“ |

### Aktionen je Rolle und Status (`cardActions`, REQ-TASK-022–024)

| Betrachter | Karte | Aktionen | Anmerkung |
|---|---|---|---|
| Kind | eigene `TODO` | Erledigt | → `REVIEW` |
| Kind | eigene `REVIEW` | Zurückziehen | → `TODO` |
| Kind | fremde Karte, `DONE` | – | nur lesen |
| Eltern | `REVIEW` | Abnehmen · Zurückweisen (Dialog, Begründung optional) · Entfernen (Menü) | Entfernen mit Bestätigung |
| Eltern | `TODO` | Direkt abnehmen · Entfernen (beide im Menü, mit Bestätigung) | |
| Eltern | `DONE` | – | |
| alle | offline | – | Aktionen nur im Heimnetz, keine Warteschlange |

`409`/`404` (jemand war schneller) zeigt die Servermeldung und lädt das Board neu. Zurückweisen sendet immer einen Body (`{}` ohne Grund):
Retrofit lehnt einen `null`-Body ab.

### Lokaler Stand

`BoardCache` (DataStore-Datei `task_board.json`, Format getrennt von der Domäne, `version` 1) hält das letzte Board **eines** Mitglieds; ein
Stand eines anderen Mitglieds, eine kaputte Datei oder eine unbekannte Version gelten als leer. Er wird beim Laden, nach jeder eigenen
Aktion und vom Hintergrund-Abgleich geschrieben. Das Board zeigt bei `Network`/`Certificate`/`Server` den Stand mit
„Offline – Stand vom …“; Badge und „Heute“ lesen ebenfalls daraus.
Beim Öffnen zeigt das Board den gespeicherten Stand sofort (`isRefreshingStored`, ohne Offline-Hinweis, ohne Kartenaktionen) und lädt
dahinter neu ([ADR-0018](../02-architecture/adr/0018-show-last-loaded-list.md)); lehnt der Server ab, verschwindet dieser Stand hinter dem Fehler.

### Hinweise (REQ-TASK-030, `taskNotices`)

Eigener Abgleich `SyncTaskNoticesUseCase` (WorkManager alle 30 min und beim App-Start, Mutex gegen Doppelmeldungen), Kanal „Aufgaben“,
Benachrichtigungs-IDs ab 100 000. Tippen öffnet „Aufgaben“ (`TaskOpenRequests`). Der erste Abgleich ohne Stand legt nur die Basislinie an.
Wer das Board geöffnet hat, hat die Änderung gesehen und bekommt dazu keinen Hinweis mehr (der Stand wird beim Laden mitgeführt).

| Empfänger | Vorher → jetzt | Hinweis |
|---|---|---|
| Eltern | Karte nicht `REVIEW` oder neu → `REVIEW` | „Lea hat „Bad putzen“ erledigt“ |
| Kind (nur eigene Spur) | Karte neu, `TODO` | „Neue Aufgabe: …“ |
| Kind | `TODO`/`REVIEW` → `DONE` | „„…“ abgenommen“ mit „+n Punkte“ |
| Kind | `REVIEW` → `TODO` | „„…“ zurückgewiesen“ mit Grund |
| beide | Karte verschwunden, eigene Aktionen | kein Hinweis |

### Badge

`ReviewBadge.count` = Zahl der Karten in `REVIEW` aus dem lokalen Stand, nur für Eltern und nur, wenn der Stand dem angemeldeten Mitglied
gehört; angezeigt an „Aufgaben“ in der Leiste (REQ-TASK-003).

### Unit-Testfälle (App)

`BoardRulesTest`, `CatalogValidationTest`, `NoticeRulesTest`, `UseCasesTest`, `SyncTaskNoticesUseCaseTest` (Regeln, Cache-Rückfall,
Basislinie, 401), `BoardViewModelTest`, `FlowViewModelsTest` (Zuweisen, Katalog, Verlauf), `ReviewBadgeTest`, `TodayTasksTest`;
Integration: `RemoteTaskRepositoryTest`, `RemoteCatalogRepositoryTest` (MockWebServer), `DataStoreBoardCacheTest`, `AndroidTaskNotifierTest`,
`BoardScreenTest`, `TaskScreensTest`, `TasksModuleTest`; App: `AppNavHostTest`.

## App-Seite (Phase 5): Fristen und Pool

Keine Backend- oder API-Änderung (Phase 4). Die App liest `dueAt`, `reportedLate`, `selfAssigned` und `childSelectable`.

- **Bildschirme**: Pool (`ui/pool`, nur Kinder, FAB „Aufgabe nehmen“ am Board, nicht offline: „Nehmen“ / „Schon erledigt“; danach zurück zum
  Board), Frist-Dialog (`ui/due`: erst Datum ab heute, dann Uhrzeit, Vorschlag 18:00; „Frist entfernen“ im Datumsschritt), Schalter
  „Für Kinder frei wählbar“ im Katalog, `DueDateField` beim Zuweisen.
- **Aktionen (`cardActions`)**: Eltern zusätzlich `SET_DUE_DATE` („Frist ändern“) an `TODO`/`REVIEW`-Karten, nicht an selbst genommenen;
  Kinder `PUT_BACK` („Zurücklegen“, ohne Bestätigung, entfernt die Karte) an eigenen selbst genommenen `TODO`-Karten.
- **Überfällig** rechnet nur die App (`TaskCard.isOverdue(now)`: `TODO` und Fristende erreicht) aus Cache und Geräteuhr; überfällige Karten
  stehen in Todo und in „Heute“ zuerst, rot mit „Überfällig seit …“. „Zu spät gemeldet“ und „Selbst genommen“ kommen vom Server.
- **Frist entfernen**: `TaskDueDateApi` sendet `{"dueAt":null}` über ein `JsonObject`, weil `explicitNulls = false` den Schlüssel sonst
  weglassen würde (Server: `{}` → 400).
- **Cache**: `StoredCard` + `dueAtMillis`, `reportedLate`, `selfAssigned` (Defaults, Version bleibt 1). Karten aus dem Pool werden sofort in den
  Cache geschrieben (kein „Neue Aufgabe“-Hinweis); `selfAssigned`-Karten lösen nie „Neue Aufgabe“ aus.
- **Erinnerung (REQ-TASK-031, ADR-0013)**: `SyncTaskNoticesUseCase` plant nach erfolgreichem Abgleich je eigene `TODO`-Karte mit Frist einen
  inexakten Alarm 2 h vor Fristende (`AlarmTaskReminderScheduler`, ein Alarm je Karte über `data`-URI `familyplanner://task-reminder/<id>`;
  gleiche URI ersetzt den Alarm). Veraltete Alarme werden nicht gelöscht, sondern im `TaskReminderReceiver`/`ShowTaskReminderUseCase`
  gegen den lokalen Stand verworfen (gemeldet, entfernt, Frist geändert, Konto gewechselt, Eltern). Nach Neustart/App-Update plant
  `RestoreTaskRemindersUseCase` aus dem Cache neu. Benachrichtigungs-IDs ab 200 000 (Status-Hinweise 100 000–165 535).
- **Unit-Testfälle**: `DueDatesTest`, `TaskReminderUseCasesTest` sowie Erweiterungen von `BoardRulesTest`, `UseCasesTest`, `NoticeRulesTest`,
  `SyncTaskNoticesUseCaseTest`, `BoardViewModelTest`, `FlowViewModelsTest`, `TodayTasksTest`; Integration: `RemoteTaskRepositoryTest`,
  `RemoteCatalogRepositoryTest`, `DataStoreBoardCacheTest`, `AlarmTaskReminderSchedulerTest`, `AndroidTaskNotifierTest`, `BoardScreenTest`,
  `TaskScreensTest`.

## App-Seite (Phase 7): Notiz

Keine Backend- oder API-Änderung (Phase 6). Die App liest `TaskCard.note` und schreibt sie beim Zuweisen und an der Karte.

- **Regeln** (`domain/board/Notes.kt`): getrimmt, leer = keine Notiz; höchstens 200 UTF-16-Einheiten (`String.length`, wie der Server).
  Das Eingabefeld nimmt nicht mehr an und schneidet kein Emoji in der Mitte ab.
- **Zuweisen**: unter jeder angehakten Aufgabe ein `NoteField` mit Zähler. Gesendet werden nur ausgefüllte Notizen gewählter Aufgaben
  (sonst 400 für die ganze Zuweisung); ohne Notiz fehlt der Schlüssel `notes`. Abwählen behält den Text im Zustand.
- **Aktion (`cardActions`)**: Eltern zusätzlich `SET_NOTE` („Notiz ändern“) an `TODO`/`REVIEW`-Karten, nicht an selbst genommenen;
  Dialog `ui/note/NoteDialog` zum Ergänzen, Ändern und Entfernen.
- **Speichern und Entfernen**: `TaskNoteApi` sendet `{"note":…}` bzw. `{"note":null}` über ein `JsonObject` (wie `TaskDueDateApi`).
- **Anzeige**: Board (voller Text, jeder Status, auch offline und in fremden Spuren), Verlauf, „Heute“ (höchstens 2 Zeilen; weiter nur die
  ersten 3 offenen Karten).
- **Cache**: `StoredCard.note` mit Default, Version bleibt 1. Nach dem App-Update kennt der alte Stand keine Notiz; vorhandene Notizen
  an `TODO`-Karten melden sich dann einmal als „Neue Notiz“.
- **Hinweise (REQ-TASK-032)**, nur Kind und eigene Spur, ergänzen die Tabelle aus Phase 3:

  | Vorher → jetzt | Hinweis |
  |---|---|
  | Karte neu, `TODO`, mit Notiz | „Neue Aufgabe: …“ mit „Notiz: …“ statt des Standardtexts |
  | `TODO` → `TODO`, Notiz neu oder geändert | „Neue Notiz: …“ mit dem Text |
  | `REVIEW` → `TODO`, Notiz zugleich geändert | ein Hinweis „„…“ zurückgewiesen“ mit Grund und Notiz |
  | Notiz entfernt oder Karte nicht in `TODO` | kein Hinweis zur Notiz |

  Ein gemeinsamer Hinweis ist nötig, weil sich alle Hinweise einer Karte eine Benachrichtigungs-ID teilen.
- **Erinnerung**: `ShowTaskReminderUseCase` liest die Notiz beim Auslösen aus dem Cache (nicht aus den Alarm-Extras) und hängt sie als
  zweite Zeile an.
- **Unit-Testfälle**: `NotesTest` sowie Erweiterungen von `BoardRulesTest`, `UseCasesTest`, `NoticeRulesTest`,
  `SyncTaskNoticesUseCaseTest`, `TaskReminderUseCasesTest`, `BoardViewModelTest`, `FlowViewModelsTest`, `TodayTasksTest`; Integration:
  `RemoteTaskRepositoryTest`, `DataStoreBoardCacheTest`, `AndroidTaskNotifierTest`, `BoardScreenTest`, `TaskScreensTest`.
