# Studienplaner (Android)

Native Android-App für den Studienplaner. Kotlin, Jetpack Compose, Material 3 (Material You).

- App-Name: Studienplaner
- Paket-ID: `de.bananiboii.studienplaner`
- Version: `version.properties` (`versionCode`, `versionName`)

## Stand

Schritt 2: Anmeldung über Supabase Auth mit demselben Konto wie die Web-App. Die Sitzung wird verschlüsselt gespeichert (Android Keystore, AES-GCM); die Einstellungen enthalten Theme-Auswahl und Abmelden. Die App nutzt nur die öffentlichen Werte aus `config.js` der Web-App: Supabase-URL und Anon-Key.

Schritt 3: Signierte APK. Die CI baut bei jedem Push auf `main` eine signierte Release-APK, zählt `versionCode` in `version.properties` hoch, prüft Signatur und SHA-256 und veröffentlicht `studienplaner.apk` und `version.json` im öffentlichen Repo `BANANIBOII/studienplaner-updates`. Die App prüft Updates seit Schritt 11 selbst.

Schritt 4: Daten lesen, zusammenführen, schreiben. Die App liest `user_data` in ein Kotlin-Datenmodell (feldgleich zum JSON der Web-App), führt lokal und Cloud über einen gemeinsamen Stand zusammen, speichert lokal zwischen (offline lesbar) und schreibt mit `updated_at`-Prüfung zurück. Auf der Platzhalterseite gibt es dafür einen schlichten Funktionstest. Bildschirme folgen später.

Schritt 5: Oberfläche mit unterer Leiste (Heute, Woche, Module, Einstellungen) und der Wochenansicht. Die Wochenansicht zeigt die Termine aus `events` als Wochenraster mit Fachname, Uhrzeit, Raum und Modulfarbe, wechselt die Woche per Pfeil und Wischen und hebt den heutigen Tag hervor. Kopfzeile mit Wochendatum und Aktualisieren-Knopf; ohne Verbindung wird der Zwischenspeicher angezeigt, ohne Zwischenspeicher erscheint „Erneut versuchen“. Nur Lesen, keine Bearbeitung.

Schritt 6: Die Reiter „Heute“ und „Module“ (nur lesend). „Heute“ zeigt Datum, die Termine des Tages in zeitlicher Reihenfolge mit Uhrzeit, Fach, Raum und Farbe, den nächsten Termin hervorgehoben, sowie fällige offene Aufgaben der nächsten Tage getrennt nach To-Do, Abgabe und Klausur. „Module“ listet alle Module mit Farbe, Note, ECTS und Zahl der Themen; archivierte Module erscheinen über „Archiv anzeigen“ am Ende. Tippen öffnet die Detailseite mit Notizen, Themen, Wissenslücken und Links. Kein Bearbeiten, Anlegen oder Löschen.

Schritt 7: Bearbeiten (erster Teil). In „Heute“ lassen sich To-Dos abhaken und wieder öffnen. Termine können neu angelegt und über Antippen in „Heute“ oder im Wochenraster geändert werden (Fachtag, Von/Bis, Raum, Fach aus der Modulliste, kurze Notiz). Jede Änderung wird sofort lokal gespeichert und danach mit dem bestehenden Merge und `updated_at` hochgeladen. Scheitert der Upload, bleibt die Änderung mit dem Hinweis „Nicht hochgeladen, wird erneut versucht“ und dem Knopf „Erneut senden“ erhalten. Kein Löschen, kein Modul-Editor, keine Noten, keine Dateien.

Schritt 8: Aufräumen und Aufgaben anlegen. In „Heute“ lassen sich Aufgaben neu anlegen und über Antippen ändern (Titel, Art To-Do/Abgabe/Klausur, Datum, optional Fach). Termine und Aufgaben lassen sich löschen und landen im Papierkorb (`trash`, wie in der Web-App). Der Papierkorb ist über die Einstellungen erreichbar und zeigt Löschdatum sowie „Wiederherstellen“ und „Endgültig löschen“ (mit Rückfrage). Alle Änderungen laufen über den vorhandenen Weg: sofort lokal, dann Upload mit Merge und `updated_at`; bei Fehler erscheint der Hinweis mit „Erneut senden“. Kein Modul-Editor, keine Noten, keine Einstellungen für Erinnerungen.

Schritt 9: Kalender. Die Monatsansicht im Material-You-Stil zeigt Wochentage und Tage des Monats, wechselt den Monat per Pfeil und Wischen und markiert heute. Tage mit Einträgen tragen kleine Markierungspunkte je Art (Termin, To-Do, Abgabe, Klausur) in eigener Farbe. Ein Tag antippen zeigt die Einträge des Tages unter dem Kalender, mit Uhrzeit falls vorhanden; Antippen eines Eintrags öffnet den vorhandenen Termin- oder Aufgaben-Editor. Der Knopf „Heute“ springt zum aktuellen Tag. Der Kalender ist über das Kalender-Symbol in „Heute“ erreichbar; die untere Leiste bleibt bei vier Reitern. Nur Monatsansicht, keine Wochen- oder Jahresansicht, keine Gestaltung der Web-Looks.

Schritt 10: Module bearbeiten. Module lassen sich neu anlegen und ändern: Name, Farbe aus der Palette der Web-App, ECTS, Note oder „Noch offen“ und Archiv-Schalter. Die Modulliste zeigt über den Modulen Durchschnitt und erreichte ECTS, berechnet nur aus vorhandenen Noten (ECTS-gewichtet, ohne Prognosen). Auf der Detailseite sind Notizen als mehrzeiliger Text bearbeitbar und neu anlegbar, Themen können hinzugefügt, abgehakt und gelöscht werden, Wissenslücken werden als Liste geführt (Modulebene, Themen, Notizen) und Links mit Name und Adresse lassen sich anlegen, ändern, löschen und zum Öffnen antippen. Alle Änderungen werden sofort lokal gespeichert und dann mit Merge und `updated_at` hochgeladen; bei Fehler erscheint der Hinweis mit „Erneut senden“. Das Löschen eines Moduls verschiebt es wie in der Web-App in den Papierkorb, aus dem es wiederhergestellt werden kann.

Schritt 11: Update-Prüfung. Die App lädt `version.json` aus dem öffentlichen Update-Repo, vergleicht den `versionCode` mit der laufenden App und prüft beim Start sowie höchstens einmal pro Tag im Hintergrund. In den Einstellungen zeigt der Bereich „Updates“ die laufende und die gefundene Version, einen Knopf „Nach Update suchen“ und den Fortschritt beim Herunterladen. Die heruntergeladene APK wird gegen `sha256` aus `version.json` geprüft und erst dann über einen FileProvider installiert. Fehlt die Erlaubnis für unbekannte Apps, erscheint ein Hinweis mit Knopf zu den Einstellungen. Kein Netz, 404 und falsche Prüfsumme werden ruhig mit Grund angezeigt; bei falscher Prüfsumme wird nichts installiert.

Schritt 12: Lerncoach, schlichte Fassung. Über ein Symbol oben in „Heute“ öffnet sich der Lerncoach. Er zeigt fällige Karten aus `cards` nach Fach gruppiert mit Anzahl je Fach sowie offene Wissenslücken. „Gewusst“ und „Nochmal“ setzen `nextReview` und `wdhIv` der Karte wie in der Web-App: Stufen 3, 7, 21 Tage, „Nochmal“ 1 Tag. Ist nichts fällig, erscheint eine kurze ruhige Meldung. Kein KI-Chat, keine Prognose, keine Statistiken.

Schritt 13: Erinnerungen auf dem Gerät. Die App plant lokale Benachrichtigungen für Termine und Aufgaben: standardmäßig am Tag davor und am Tag selbst, jeweils zur festen Uhrzeit (Standard 08:00). In den Einstellungen lassen sich Erinnerungen ein- und ausschalten, die Uhrzeit ändern und die Vorlaufzeit wählen (Aus, Am Vortag, 1 Stunde vorher). Fehlt die Benachrichtigungs-Berechtigung, erscheint ein verständlicher Hinweis mit Knopf; ab Android 13 fragt die App die Berechtigung beim Aktivieren oder Testen ab. Eine Test-Erinnerung kommt in etwa einer Minute. Nach einem Neustart setzt ein Boot-Empfänger die gespeicherten Erinnerungen wieder. Abgehakte Aufgaben sowie vergangene und abgesagte Termine erzeugen keine Erinnerung. Alles läuft nur lokal, ohne Web-Push und ohne Supabase-Funktion.

Schritt 14: Feinschliff vor 1.0.0. Alle Bildschirme nutzen jetzt gemeinsame Bausteine für Abstände, Kartenform, Kopfzeilen, Abschnittsüberschriften, Knopfhöhen und Leerzustände. Modul-, Aufgaben- und Kalenderfarben werden für helles und dunkles Theme kontrastsicher angepasst und auf opaken Kartenflächen verwendet. Lange Namen und schmale Handys sind durch Umbruch, Kürzung und umbruchfähige Auswahlfelder abgesichert. Doppelte Editor-Kopfzeilen und Auswahlknöpfe wurden zusammengeführt, unbenutzte Strings entfernt. Keine neuen Funktionen und keine neuen Bildschirme.

Download: https://github.com/BANANIBOII/studienplaner-updates/raw/main/studienplaner.apk

## Anmeldung

- `data/SupabaseConfig.kt` – öffentliche URL und Anon-Key aus `config.js`
- `data/SupabaseAuthApi.kt` – Supabase Auth (REST) und Lesen von `user_data` (PostgREST)
- `data/AuthRepository.kt` – Sitzung, Auffrischen, Abmelden, `runAuthorized`
- `data/SessionStore.kt` – verschlüsselte Sitzung (Android Keystore, AES-GCM)
- `ui/LoginScreen.kt`, `ui/AccountScreen.kt`, `ui/SettingsScreen.kt` – Bildschirme
- `ui/StudienplanerViewModel.kt` – Zustand und Abläufe

## Daten (Schritt 4)

- `data/UserDataModels.kt` – Kotlin-Datenmodell: `events`, `modules` (Farbe, Archiv, Note, ECTS, Themen, Notizen, Wissenslücken, Links), `todos` (To-Do, Abgabe, Klausur), `cards`, `trash`, `settings`. Jedes Objekt hat `extras` für unbekannte Felder; sie bleiben beim Zurückschreiben erhalten.
- `data/UserDataJson.kt` – Lesen und Schreiben des Dokuments `user_data.data` (feldgleich zur Web-App) und Vergleich von JSON-Werten.
- `data/UserDataMerge.kt` – Drei-Wege-Abgleich wie die Web-App (`mergeDocs`, `mergeModules`, `mergeList`): gemeinsamer Stand (`base`), Änderung je Eintrag, Modul-Zusammenführung pro Notiz/Thema, leerer Modulblock überschreibt nie einen vollen, gelöschte Einträge wandern nur bei unveränderter Gegenseite. Haben beide Seiten denselben Eintrag unterschiedlich geändert, bleibt der lokale Stand und die andere Fassung wird als `MergeConflict` gemeldet und auf der Platzhalterseite angezeigt.
- `data/UserDataRepository.kt` – Ablauf: Zeitstempel lesen (sparsam), Dokument laden, mit `base` und lokalem Stand zusammenführen, nur bei Bedarf hochladen, Basisstand und `updated_at` merken. Lokale Änderungen bleiben als `pendingUpload` gespeichert und werden beim nächsten Abgleich nachgereicht (auch offline lesbar).
- `data/UserDataApi.kt`, `data/SupabaseUserDataApi.kt` – PostgREST-Zugriff auf `user_data`. Schreiben nutzt `updated_at` als Prüfung: `PATCH ... &updated_at=eq.<erwartet>` mit `Prefer: return=representation`; kommt keine Zeile zurück, wurde neu gelesen und neu zusammengeführt (kein blindes Überschreiben). Neuanlage per `INSERT`; bei Konflikt ebenfalls neu lesen.
- Lokaler Zwischenspeicher: app-private SharedPreferences `studienplaner_android_userdata_v1`, Schlüssel `android_userdata_v1_<userId>`, eigenes Hüllformat `de.bananiboii.studienplaner.android.userdata` (Version 1) mit `doc`, `base`, `remoteStamp`, `pendingUpload`. Das kollidiert nicht mit den Web-App-Schlüsseln (`studienplaner-v1`, `studienplaner-sync-base` usw.); das Dokument selbst ist absichtlich dasselbe JSON wie in der Cloud.
- Die Funktionstest-Knöpfe aus Schritt 4 sind entfernt; Abgleich- und Schreiblogik in `UserDataRepository` bleiben für spätere Schreibschritte erhalten.
- Tests: `app/src/test/.../UserDataJsonTest.kt`, `UserDataMergeTest.kt`, `UserDataRepositoryTest.kt`.

## Oberfläche (Schritt 5)

- `ui/StudienplanerApp.kt` – untere Leiste mit vier Reitern (Heute, Woche, Module, Einstellungen), Material You mit Systemfarben (ab Android 12), hell und dunkel; Konto über Einstellungen erreichbar
- `ui/week/WeekLogic.kt` – reine Rechenlogik: Kalenderwoche (ISO), Datumsbereich, Rasterzeitraum, Spaltenlayout bei Überschneidungen, Modulfarben mit Standard `#64748b`
- `ui/week/WeekScreen.kt` – Wochenraster mit Wochenwechsel per Pfeil und Wischen, Heute-Hervorhebung, Kopfzeile mit Wochendatum und Aktualisieren-Knopf, Hinweis bei veraltetem Zwischenspeicher
- `ui/SettingsScreen.kt`, `ui/AccountScreen.kt` – Theme-Auswahl, Konto (E-Mail, Datenstand auf dem Gerät, Abmelden)
- `ui/components/AppIcons.kt` – eigene Symbole für die Reiter und Pfeile
- Tests: `app/src/test/.../ui/week/WeekLogicTest.kt`

## Oberfläche (Schritt 6)

- `ui/today/TodayLogic.kt` – reine Rechenlogik: Termine des Tages, nächster Termin, fällige offene Aufgaben der nächsten 14 Tage nach To-Do, Abgabe und Klausur
- `ui/today/TodayScreen.kt` – „Heute“ mit Datum, hervorgehobenem nächsten Termin, Terminliste und Aufgabenlisten; freundlicher Hinweis bei leerem Tag
- `ui/modules/ModuleLogic.kt` – Modulliste (aktiv, archiviert am Ende), deutsche Zahlenformatierung, Details mit Themen, Notizen, Wissenslücken und Links
- `ui/modules/ModulesScreen.kt`, `ui/modules/ModuleDetailScreen.kt` – Modulliste mit Schalter „Archiv anzeigen“ und schreibgeschützte Detailseite
- `ui/components/ScreenParts.kt` – gemeinsamer Aktualisieren-Knopf, Offline-Hinweis mit „Erneut versuchen“, Abschnittstitel und Hinweiskarte
- Tests: `app/src/test/.../ui/today/TodayLogicTest.kt`, `app/src/test/.../ui/modules/ModuleLogicTest.kt`

## Oberfläche (Schritt 7)

- `data/UserDataEdits.kt` – reine Dokumentänderungen: To-Do abhaken/wieder öffnen (`done`, `doneAt`), Termin anlegen/ersetzen
- `data/UserDataRepository.kt` – `saveLocalEdit` speichert sofort lokal mit `pendingUpload`; laufende Abgleiche verwerfen ihr Ergebnis bei einer neuen lokalen Änderung und starten mit Merge und `updated_at` neu
- `ui/events/EventEditLogic.kt` – Formularlogik: Datum (`TT.MM.JJJJ`/ISO), Uhrzeit (`HH:MM`), Fachauswahl, Prüfung und Bau des Termins
- `ui/events/EventEditScreen.kt` – Formular für neuen oder bestehenden Termin (Fachtag, Von/Bis, Raum, Fach, kurze Notiz); Löschen verschiebt in den Papierkorb
- `ui/today/TodayScreen.kt` – Abhaken per Kontrollkästchen, Antippen öffnet den Termin, Plus-Knopf legt einen Termin an; erledigte Aufgaben bleiben im Zeitraum sichtbar
- `ui/week/WeekScreen.kt` – Antippen eines Termins öffnet ihn, Plus-Knopf legt einen Termin an
- `ui/components/ScreenParts.kt` – `PendingUploadBanner` („Nicht hochgeladen, wird erneut versucht“ + „Erneut senden“), `AddIconButton`
- Tests: `app/src/test/.../ui/events/EventEditLogicTest.kt`, `app/src/test/.../data/UserDataEditsTest.kt`, erweiterte `UserDataRepositoryTest.kt` und `TodayLogicTest.kt`

## Oberfläche (Schritt 8)

- `ui/todos/TodoEditLogic.kt` – Formularlogik für Aufgaben: Titel, Art (To-Do, Abgabe, Klausur), Datum, optionales Fach; Prüfung und Bau des To-Dos
- `ui/todos/TodoEditScreen.kt` – Formular für neue oder bestehende Aufgabe; Löschen verschiebt in den Papierkorb
- `ui/trash/TrashLogic.kt` – Papierkorb-Anzeige: Art, Titel und Löschdatum, Sortierung nach Löschzeitpunkt
- `ui/trash/TrashScreen.kt` – Papierkorb mit „Wiederherstellen“ und „Endgültig löschen“ inklusive Rückfrage
- `data/UserDataEdits.kt` – zusätzlich `upsertTodo`, `deleteEvent`, `deleteTodo`, `restoreTrash`, `deleteTrashItem`; Papierkorb-Einträge mit `id`, `type`, `data`, `deletedAt` wie in der Web-App
- `ui/SettingsScreen.kt` – „Papierkorb“ über die Einstellungen erreichbar
- `ui/StudienplanerApp.kt` – globaler Upload-Hinweis mit „Erneut senden“ über allen Reitern, Aufgabe-Editor und Papierkorb-Route
- `ui/today/TodayScreen.kt` – „Neue Aufgabe“, Antippen einer Aufgabe öffnet das Formular; Abhaken bleibt wie bisher
- Tests: `app/src/test/.../ui/todos/TodoEditLogicTest.kt`, `app/src/test/.../ui/trash/TrashLogicTest.kt`, erweiterte `UserDataEditsTest.kt` und `UserDataRepositoryTest.kt`

## Oberfläche (Schritt 9)

- `ui/calendar/CalendarLogic.kt` – reine Monatslogik: Monatsraster mit Montag zuerst, Einträge je Tag aus Terminen und Aufgaben (To-Do, Abgabe, Klausur), Markierungen und Sortierung
- `ui/calendar/CalendarScreen.kt` – Monatsansicht im Material-You-Stil mit Wochentagen, Monatswechsel per Pfeil und Wischen, heute markiert, Markierungspunkten je Art, Tagesliste unter dem Kalender und „Heute“-Knopf
- `ui/today/TodayScreen.kt` – Kalender über das Kalender-Symbol in der Kopfzeile von „Heute“ erreichbar
- `ui/StudienplanerApp.kt` – Kalender-Route innerhalb von „Heute“; Einträge öffnen den vorhandenen Termin- oder Aufgaben-Editor, die untere Leiste bleibt bei vier Reitern
- `ui/components/AppIcons.kt` – Kalender-Symbol
- Tests: `app/src/test/.../ui/calendar/CalendarLogicTest.kt`

## Oberfläche (Schritt 10)

- `data/UserDataModels.kt`, `data/UserDataJson.kt` – Modul-Feld `luecken` (Wissenslücken auf Modulebene) lesen/schreiben; `moduleTrashData` für den Papierkorb-Inhalt `{ color, topics, notes }`
- `data/UserDataEdits.kt` – `upsertModule`, `deleteModule`, `addTopic`, `toggleTopicDone`, `deleteTopic`, `addModuleNote`, `updateModuleNote`, `addModuleGap`, `toggleGap`, `deleteGap`, `upsertModuleLink`, `deleteModuleLink`; Umbenennen verknüpft Termine, Aufgaben und Untermodule um; `restoreTrash` stellt Module wieder her oder hängt Themen/Notizen an ein vorhandenes Modul an
- `ui/modules/ModuleEditLogic.kt` – Formularlogik: Name, Farbpalette der Web-App, ECTS, Note oder „Noch offen“, Archiv; Link-Prüfung (`http`/`https`) und Adressen zum Öffnen
- `ui/modules/ModuleEditScreen.kt` – Formular für neue oder bestehende Module; Löschen mit Rückfrage in den Papierkorb
- `ui/modules/ModuleLogic.kt` – Kennzahlen (Durchschnitt, erreichte ECTS), Modul-Lücken, Themen-Erledigt-Status, volle Link-Adressen
- `ui/modules/ModulesScreen.kt` – Kennzahlenkarte über der Modulliste, Plus-Knopf für neue Module
- `ui/modules/ModuleDetailScreen.kt` – Detailseite mit „Bearbeiten“, mehrzeiligen Notizen (neu/bearbeiten), Themen (hinzufügen, abhaken, löschen), Wissenslücken (hinzufügen, abhaken, löschen) und Links (antippen öffnet, Name/Adresse bearbeiten, löschen)
- `ui/trash/TrashLogic.kt`, `ui/trash/TrashScreen.kt` – Papierkorb-Typ „Modul“, Wiederherstellen
- `ui/StudienplanerViewModel.kt`, `ui/StudienplanerApp.kt` – Modul-Editor-Route und Änderungen über den vorhandenen Weg (sofort lokal, dann Upload mit Merge und `updated_at`, Fehlerhinweis mit „Erneut senden“)
- Tests: `app/src/test/.../ui/modules/ModuleEditLogicTest.kt`, erweiterte `ModuleLogicTest.kt`, `TrashLogicTest.kt`, `UserDataEditsTest.kt`, `UserDataJsonTest.kt`

## Oberfläche (Schritt 11)

- `data/UpdateLogic.kt` – `version.json` lesen, `versionCode` vergleichen, Tagesintervall, SHA-256 und Update-Phasen
- `data/UpdateRepository.kt` – `version.json` und APK laden, Fortschritt melden und SHA-256 vor dem Umbenennen in die Zieldatei prüfen
- `data/UpdatePreferences.kt`, `data/UpdateInstaller.kt` – letzte Prüfung merken (SharedPreferences), FileProvider-Installation und Einstellungen für unbekannte Apps
- `ui/SettingsScreen.kt` – Bereich „Updates“ mit laufender und gefundener Version, „Nach Update suchen“, Downloadfortschritt, Hinweis bei fehlender Erlaubnis und Fehlergründen
- `ui/StudienplanerViewModel.kt`, `ui/StudienplanerApp.kt` – Hintergrundprüfung beim Start (höchstens einmal pro Tag), manuelle Suche, Download, SHA-256-Prüfung vor jeder Installation
- `AndroidManifest.xml`, `res/xml/update_file_paths.xml` – `REQUEST_INSTALL_PACKAGES` und FileProvider
- Tests: `app/src/test/.../data/UpdateLogicTest.kt`

## Oberfläche (Schritt 12)

- `data/UserDataModels.kt`, `data/UserDataJson.kt` – Karte um `module` (Fach), `nextReview` und `wdhIv` erweitert; unbekannte Felder bleiben in `extras`
- `ui/coach/CoachLogic.kt` – fällige Karten nach Fach gruppiert, offene Wissenslücken je Modul, Stufen 3/7/21 Tage, „Nochmal“ 1 Tag, `reviewCard` setzt `nextReview` und `wdhIv`
- `ui/coach/LearningCoachScreen.kt` – Lerncoach mit Gruppen, Anzahl je Fach, Karten mit „Gewusst“/„Nochmal“, Wissenslücken und ruhiger Leermeldung
- `ui/today/TodayScreen.kt` – Lerncoach-Symbol oben in „Heute“
- `ui/components/AppIcons.kt` – Lerncoach-Symbol
- `ui/StudienplanerViewModel.kt`, `ui/StudienplanerApp.kt` – Route und Kartenbewertung über den vorhandenen Weg (sofort lokal, dann Upload mit Merge und `updated_at`)
- Tests: `app/src/test/.../ui/coach/CoachLogicTest.kt`, erweiterte `UserDataJsonTest.kt`

## Erinnerungen (Schritt 13)

- `reminders/ReminderModels.kt`, `reminders/ReminderLogic.kt` – reine Planung: Erinnerung am Tag davor und am Tag selbst zur festen Uhrzeit (Standard 08:00), Vorlaufzeit Aus/Am Vortag/1 Stunde vorher, Filter für erledigte Aufgaben sowie vergangene und abgesagte Termine, JSON-Ablage für den Alarmstand
- `reminders/ReminderPreferences.kt` – Einstellungen und geplanter Alarmstand in app-privaten SharedPreferences
- `reminders/ReminderScheduler.kt`, `reminders/ReminderReceiver.kt`, `reminders/ReminderNotifications.kt` – AlarmManager, Benachrichtigungskanal, Anzeige, Berechtigungsprüfung, Öffnen der Android-Einstellungen, Test-Erinnerung in etwa einer Minute
- `reminders/ReminderBootReceiver.kt` – setzt gespeicherte Erinnerungen nach Neustart oder App-Update wieder
- `ui/components/ReminderSettingsCard.kt`, `ui/SettingsScreen.kt` – Schalter, Uhrzeit, Vorlaufzeit, Berechtigungshinweis und Test-Erinnerung in den Einstellungen
- `ui/StudienplanerViewModel.kt`, `ui/StudienplanerApp.kt` – Einstellungen als Zustand, Neuplanung bei Daten- und Einstellungsänderungen, Abmelden beendet lokale Erinnerungen
- `AndroidManifest.xml`, `res/drawable/ic_notification.xml` – `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, exakte Alarme, Empfänger und kleines Benachrichtigungssymbol
- Tests: `app/src/test/.../reminders/ReminderLogicTest.kt`

## Oberfläche (Schritt 14)

- `ui/components/AppComponents.kt` – gemeinsame Abstände und Knopfhöhen (`AppSpacing`), einheitliche Karten (`AppCard`), Kopfzeilen für Haupt- und Unterseiten (`TopLevelHeader`, `SubScreenHeader`), Auswahlknöpfe (`SegmentedOptionRow`), Nicht-gefunden-Zustand (`NotFoundScreen`) sowie Aktions- und Löschen-Knöpfe für Formulare
- `ui/theme/AppColors.kt` – kontrastsichere Modul-, Aufgaben- und Kalenderfarben für helles und dunkles Theme, opake Kartenflächen
- `ui/components/ScreenParts.kt`, `ui/components/ErrorBanner.kt`, `ui/components/ThemeCard.kt`, `ui/components/ReminderSettingsCard.kt` – gemeinsame Banner, Abschnittstitel, Leerzustände und Einstellungskarten
- `ui/today/TodayScreen.kt`, `ui/week/WeekScreen.kt`, `ui/calendar/CalendarScreen.kt`, `ui/coach/LearningCoachScreen.kt`, `ui/modules/ModulesScreen.kt`, `ui/modules/ModuleDetailScreen.kt`, `ui/modules/ModuleEditScreen.kt`, `ui/events/EventEditScreen.kt`, `ui/todos/TodoEditScreen.kt`, `ui/trash/TrashScreen.kt`, `ui/SettingsScreen.kt`, `ui/AccountScreen.kt`, `ui/LoginScreen.kt`, `ui/StudienplanerApp.kt` – auf gemeinsame Bausteine, Abstände, Karten, Knopfhöhen und Textumbruch umgestellt
- `res/values/strings.xml` – fünf unbenutzte Strings entfernt

## Signierung und Veröffentlichung

- Der Signierschlüssel (PKCS12) liegt nur als GitHub-Secret im privaten App-Repo, nie im Repository.
- Secrets im App-Repo: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`, `UPDATE_REPO_SSH_KEY` (Deploy-Key mit Schreibrecht nur für das Update-Repo).
- Die CI prüft die Signatur mit `apksigner`, den `versionCode` mit `aapt2` und Größe sowie SHA-256 der APK gegen `version.json`, bevor sie ins Update-Repo pusht.
- Nach dem Veröffentlichen schreibt die CI den neuen `versionCode` mit `[skip ci]` in `version.properties` zurück.

## Build

Der Workflow `.github/workflows/build-apk.yml` läuft bei jedem Push auf `main`: Unit-Tests, signierte Release-APK, Prüfung und Veröffentlichung im Update-Repo. Das Update-Repo enthält nur `README.md`, `studienplaner.apk` und `version.json`. Der Build braucht kein lokales Android SDK.
