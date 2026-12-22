# Status

## Schritt 1 – Grundgerüst (erledigt)
- [x] Privates Repo `BANANIBOII/studienplaner-android`
- [x] Gradle 9.8.2, AGP 9.5.1, Kotlin 2.4.21 (Built-in Kotlin), Compose BOM 2026.09.00, Material 3
- [x] App-ID `de.bananiboii.studienplaner`, App-Name "Studienplaner", `version.properties`
- [x] Startseite, Theme hell/dunkel/System mit Speicherung, dynamische Farben ab Android 12
- [x] Eigenes adaptives App-Icon plus Legacy-Icons
- [x] CI-Workflow: Unit-Tests, Debug-APK, Artefakt; baut ohne Secrets
- [x] Grüner CI-Lauf auf `main`

## Schritt 2 – Anmeldung (erledigt)
- [x] Supabase-Anbindung mit öffentlicher URL und Anon-Key aus `config.js` (keine geheimen Schlüssel)
- [x] Anmeldebildschirm mit E-Mail, Passwort, Ladezustand und klaren Fehlermeldungen (falsche Daten, kein Netz, Server)
- [x] Sitzung verschlüsselt gespeichert (Android Keystore, AES-GCM), automatische Auffrischung, direkt angemeldet nach Neustart
- [x] Einstellungen mit Theme-Auswahl und Abmelden
- [x] Platzhalterseite mit E-Mail, Abmelden und Lesetest für `user_data` (nur lesen, mit `updated_at`)
- [x] `versionCode` auf 2 erhöht
- [x] Unit-Tests für Anmeldung, Sitzung, Auffrischen und Abmelden
- [ ] Gerätetest: Anmeldung mit eigenem Konto, falsche Daten, Flugmodus, Neustart, Abmelden, Dokument prüfen

## Schritt 3 – Signierte APK (erledigt)
- [x] Signierschlüssel (PKCS12, RSA 4096, 30 Jahre) erzeugt, nur als Secrets im privaten App-Repo hinterlegt
- [x] Öffentliches Update-Repo `BANANIBOII/studienplaner-updates` mit `README.md`, `studienplaner.apk`, `version.json`
- [x] Deploy-Key mit Schreibrecht nur für das Update-Repo
- [x] CI: Unit-Tests, signierte Release-APK, Signatur-, versionCode- und SHA-256-Prüfung, Veröffentlichung im Update-Repo, versionCode-Rückschreiben mit `[skip ci]`
- [x] Update-Prüfung in der App (Schritt 11)

## Schritt 4 – Daten lesen, zusammenführen, schreiben (erledigt)
- [x] `user_data` vollständig in ein Kotlin-Datenmodell abbilden: `events`, `modules` (Farbe, Archiv, Note, ECTS, Themen, Notizen, Wissenslücken, Links), `todos` (To-Do, Abgabe, Klausur), `cards`, `trash`, `settings`; unbekannte Felder bleiben erhalten
- [x] Zusammenführen wie die Web-App: gemeinsamer Stand, Vergleich je Element, Konflikte erkennen und anzeigen statt still überschreiben
- [x] Schreiben mit `updated_at`-Prüfung; bei Konflikt neu lesen und neu zusammenführen
- [x] Lokaler Zwischenspeicher mit eigenem Schlüssel und Format (offline lesbar, reicht Änderungen nach)
- [x] Platzhalterseite: Dokument laden, Änderung an einem Test-To-Do lokal setzen, hochladen, wieder laden
- [x] Unit-Tests für JSON-Abbildung, Merge und Ablauf (inkl. offline, Konflikt, unbekannte Felder)
- [x] `versionCode` auf 5 erhöht
- [ ] Gerätetest mit eigenem Konto: nacheinander laden, lokal ändern, hochladen, wieder laden; danach in der Web-App prüfen, ob das Test-To-Do „Android-Test“ sichtbar ist

## Schritt 5 – Oberfläche und Wochenansicht (erledigt)
- [x] Untere Leiste mit vier Reitern: Heute, Woche, Module, Einstellungen; Material You mit Systemfarben, hell und dunkel, deutsche Beschriftungen
- [x] Test-Knöpfe von der Platzhalterseite entfernt; Konto über Einstellungen erreichbar (E-Mail, Datenstand, Abmelden)
- [x] Wochenansicht: Wochenraster mit Fachname, Uhrzeit, Raum und Modulfarbe aus `events` und `modules`; leere Wochen sauber angezeigt
- [x] Wochenwechsel per Pfeil und Wischen, heutiger Tag hervorgehoben, Kopfzeile mit Wochendatum und Aktualisieren-Knopf
- [x] Offline mit Zwischenspeicher: Hinweis mit „Erneut versuchen“; offline ohne Zwischenspeicher: Meldung „Keine Verbindung“ mit „Erneut versuchen“
- [x] Nur Lesen: keine Bearbeiten-Dialoge, keine neuen Termine, kein Schreiben, kein KI-Chat, kein Mensa
- [x] Unit-Tests für die Wochenlogik (`WeekLogicTest`)
- [x] `versionCode` auf 6 erhöht (CI)
- [ ] Gerätetest: Reiter, Wischen und Pfeile, Heute-Hervorhebung, leere Woche, Aktualisieren, Flugmodus mit und ohne Zwischenspeicher, Konto über Einstellungen, keine Test-Knöpfe

## Schritt 6 – Heute und Module (erledigt)
- [x] „Heute“: Datum, Termine des Tages in zeitlicher Reihenfolge mit Uhrzeit, Fach, Raum und Farbe; nächster Termin oben hervorgehoben; freundlicher Hinweis bei leerem Tag
- [x] Fällige offene Aufgaben der nächsten 14 Tage aus `todos`, getrennt nach To-Do, Abgabe und Klausur
- [x] „Module“: Liste aller Module mit Farbe, Note, ECTS und Zahl der Themen; archivierte Module am Ende über „Archiv anzeigen“
- [x] Modul-Detailseite mit Notizen, Themen, Wissenslücken und Links, nur lesend
- [x] Kein Bearbeiten, Anlegen oder Löschen; Ladezustand, Offline-Hinweis und „Erneut versuchen“ wie in der Wochenansicht
- [x] Unit-Tests für Heute- und Modullogik (`TodayLogicTest`, `ModuleLogicTest`)
- [x] `versionCode` auf 7 erhöht (CI)
- [ ] Gerätetest: Heute mit Terminen/Aufgaben und leerem Tag, Archiv-Schalter, Moduldetails (Notizen, Themen, Wissenslücken, Links), Flugmodus mit/ohne Zwischenspeicher, keine Bearbeiten-Knöpfe

## Schritt 7 – Bearbeiten, erster Teil (erledigt)
- [x] To-Do in „Heute“ abhaken und wieder öffnen; Änderung steht sofort lokal und wird dann hochgeladen
- [x] Neuen Termin anlegen: Fachtag, Uhrzeit von/bis, Raum, Fach aus der Modulliste, kurze Notiz; erscheint im Wochenraster und in „Heute“
- [x] Bestehenden Termin antippen und dieselben Felder ändern; übrige Felder bleiben erhalten, kein Löschen
- [x] Kein Modul-Editor, keine Noten, keine Dateien
- [x] Upload mit bestehendem Merge und `updated_at`; lokale Änderungen gehen bei gleichzeitigem Abgleich nicht verloren
- [x] Bei Upload-Fehler bleibt die Änderung lokal mit Hinweis „Nicht hochgeladen, wird erneut versucht“ und Knopf „Erneut senden“
- [x] Unit-Tests für Bearbeiten, Terminformular und Abgleich (`EventEditLogicTest`, `UserDataEditsTest`, `UserDataRepositoryTest`, `TodayLogicTest`)
- [x] `versionCode` auf 8 erhöht (CI)
- [ ] Gerätetest: To-Do abhaken und wieder öffnen, Termin anlegen und in Woche/Heute sehen, Termin antippen und ändern, Flugmodus (Hinweis + „Erneut senden“), danach in der Web-App prüfen, ob Änderungen ankommen

## Schritt 8 – Aufräumen und Aufgaben anlegen (erledigt)
- [x] To-Do anlegen und ändern: Titel, Art (To-Do, Abgabe, Klausur), Datum, optional Fach; Abhaken wie bisher
- [x] Termin und To-Do löschen und wie in der Web-App in `trash` ablegen (`id`, `type` = `event`/`todo`, `data`, `deletedAt`)
- [x] Papierkorb über Einstellungen erreichbar, mit Löschdatum sowie „Wiederherstellen“ und „Endgültig löschen“ (Rückfrage beim endgültigen Löschen)
- [x] Kein Modul-Editor, keine Noten, keine Einstellungen für Erinnerungen
- [x] Schreiben über den vorhandenen Weg: sofort lokal, dann Upload mit Merge und `updated_at`; bei Fehler sichtbarer Hinweis „Nicht hochgeladen, wird erneut versucht“ und „Erneut senden“ (global über allen Reitern)
- [x] Unit-Tests für Aufgabenformular, Papierkorb und Dokumentänderungen (`TodoEditLogicTest`, `TrashLogicTest`, `UserDataEditsTest`, `UserDataRepositoryTest`)
- [x] `versionCode` auf 9 erhöht (CI)
- [ ] Gerätetest: Aufgabe anlegen/ändern (Titel, Art, Datum, optional Fach), Termin und Aufgabe löschen, Papierkorb öffnen, wiederherstellen, endgültig löschen mit Rückfrage, Flugmodus (Hinweis + „Erneut senden“), danach in der Web-App prüfen

## Schritt 9 – Kalender (erledigt)
- [x] Monatsansicht im Material-You-Stil: Wochentage, Tage des Monats, Monatswechsel per Pfeil und Wischen, heute markiert
- [x] Tage mit Einträgen zeigen Markierungspunkte je Art (Termin, To-Do, Abgabe, Klausur) mit eigener Farbe
- [x] Tag antippen: Liste der Einträge unter dem Kalender, mit Uhrzeit falls vorhanden; Antippen öffnet den vorhandenen Termin- oder Aufgaben-Editor
- [x] „Heute“-Knopf springt zum aktuellen Tag; Kalender über das Kalender-Symbol in „Heute“ erreichbar, untere Leiste bleibt bei vier Reitern
- [x] Nur Monatsansicht, keine Wochen- oder Jahresansicht, keine Gestaltung der Web-Looks
- [x] Unit-Tests für die Monats- und Eintragslogik (`CalendarLogicTest`)
- [x] `versionCode` auf 10 erhöht (CI)
- [ ] Gerätetest: Monatswechsel per Pfeil und Wischen, heute markiert, Markierungspunkte, Tag antippen und Einträge öffnen (Termin und Aufgabe), „Heute“-Knopf, Flugmodus-Hinweis, danach in der Web-App prüfen

## Schritt 10 – Module bearbeiten (erledigt)
- [x] Modul anlegen und ändern: Name, Farbe aus der Palette der Web-App, ECTS, Note oder „Noch offen“, Archiv-Schalter
- [x] Modul-Detailseite bearbeitbar: Notizen als mehrzeiliger Text (neu anlegen und ändern), Themen (hinzufügen, abhaken, löschen), Wissenslücken als Liste (hinzufügen, abhaken, löschen), Links mit Name und Adresse (anlegen, ändern, löschen, antippen zum Öffnen)
- [x] Durchschnitt und erreichte ECTS über der Modulliste, nur aus vorhandenen Noten berechnet (ECTS-gewichtet, keine Prognosen, kein Notenziel-Rechner)
- [x] Schreiben sofort lokal, dann Upload mit Merge und `updated_at`; Fehler sichtbar mit „Erneut senden“
- [x] Modul-Löschen wie in der Web-App in den Papierkorb (`type = "module"`, `data = { color, topics, notes }`, `extra = { name }`), Wiederherstellen im Papierkorb
- [x] Unit-Tests für Modulformular, Kennzahlen, Moduländerungen, Wissenslücken, Links und Papierkorb (`ModuleEditLogicTest`, `ModuleLogicTest`, `UserDataEditsTest`, `UserDataJsonTest`, `TrashLogicTest`)
- [x] `versionCode` auf 11 erhöht (CI)
- [ ] Gerätetest: Modul anlegen/ändern (Name, Farbe, ECTS, Note/„Noch offen“, Archiv), Umbenennen prüfen, Kennzahlen über der Liste, Notizen mehrzeilig bearbeiten und anlegen, Themen und Wissenslücken hinzufügen/abhaken/löschen, Link anlegen/ändern/öffnen/löschen, Modul löschen und im Papierkorb wiederherstellen, Flugmodus (Hinweis + „Erneut senden“), danach in der Web-App prüfen

## Schritt 11 – Updates (erledigt)
- [x] `version.json` aus `BANANIBOII/studienplaner-updates` laden, `versionCode` mit der laufenden App vergleichen; beim Start und höchstens einmal pro Tag im Hintergrund
- [x] Bereich „Updates“ in den Einstellungen: laufende Version, gefundene Version, „Nach Update suchen“, Fortschritt beim Herunterladen
- [x] Heruntergeladene APK gegen `sha256` aus `version.json` prüfen; erst nach passender Prüfung installieren (auch beim erneuten Öffnen der Installation)
- [x] Installation über FileProvider; bei fehlender Erlaubnis Hinweis mit Knopf „Unbekannte Apps installieren“ und „Installieren“
- [x] Fehlerfälle ruhig mit Grund: kein Netz, 404, Serverfehler, ungültige Antwort, Downloadfehler, falsche Prüfsumme (nichts wird installiert)
- [x] Unit-Tests für Update-Logik (`UpdateLogicTest`)
- [x] `versionCode` auf 12 erhöht (CI)
- [ ] Gerätetest: Bereich „Updates“ öffnen (laufende/gefundene Version), „Nach Update suchen“ mit aktueller Version, Update herunterladen mit Fortschritt, Installation mit und ohne Erlaubnis für unbekannte Apps (Hinweis + Knopf), Flugmodus und 404/falsche Prüfsumme (Grund sichtbar, keine Installation), danach App neu starten und versionCode prüfen

## Schritt 12 – Lerncoach, schlichte Fassung (erledigt)
- [x] Zugang zum Lerncoach über ein Symbol oben in „Heute“ (wie beim Kalender)
- [x] Fällige Karten aus `cards` nach Fach gruppiert mit Anzahl je Fach; offene Wissenslücken aus den Modulen
- [x] „Gewusst“/„Nochmal“ setzt `nextReview` und `wdhIv` wie in der Web-App: Stufen 3, 7, 21 Tage, „Nochmal“ 1 Tag
- [x] Ruhige Meldung, wenn nichts fällig ist; kein KI-Chat, keine Prognose, keine Statistiken
- [x] Kartenmodell um `module`, `nextReview`, `wdhIv` erweitert; unbekannte Felder bleiben erhalten
- [x] Unit-Tests für Lerncoach-Logik (`CoachLogicTest`) und Karten-JSON (`UserDataJsonTest`)
- [x] `versionCode` auf 13 erhöht (CI)
- [ ] Gerätetest: Lerncoach über „Heute“ öffnen, Gruppen und Anzahl je Fach prüfen, „Gewusst“ (3/7/21 Tage) und „Nochmal“ (1 Tag) testen, Wissenslücken sehen, leere Meldung prüfen, danach in der Web-App denselben Stand prüfen

## Schritt 13 – Erinnerungen auf dem Gerät (erledigt)
- [x] Lokale Benachrichtigungen für Termine und Aufgaben: Standard am Tag davor und am Tag selbst zur festen Uhrzeit (08:00)
- [x] Uhrzeit einstellbar; Vorlaufzeit wählbar: Aus, Am Vortag, 1 Stunde vorher
- [x] Einstellungen: Schalter für Erinnerungen, Uhrzeit und Vorlaufzeit; verständlicher Hinweis bei fehlender Berechtigung mit Knopf; ab Android 13 wird die Berechtigung abgefragt
- [x] Test-Erinnerung in etwa einer Minute über die Einstellungen
- [x] Neustart: Boot-Empfänger setzt die gespeicherten Erinnerungen wieder
- [x] Abgehakte Aufgaben sowie vergangene und abgesagte Termine lösen keine Erinnerung mehr aus
- [x] Nur lokal am Gerät; kein Web-Push, keine Supabase-Funktion
- [x] Unit-Tests für Erinnerungsplanung und Ablage (`ReminderLogicTest`)
- [x] `versionCode` auf 14 erhöht (CI)
- [ ] Gerätetest: Einstellungen öffnen (Schalter, Uhrzeit, Vorlaufzeit), Test-Erinnerung in ein paar Minuten, Berechtigung erlauben und ablehnen (Hinweis + Knopf), Termin/Aufgabe für morgen und heute prüfen, Aufgabe abhaken und Termin in die Vergangenheit legen (keine Erinnerung), Handy neu starten und Erinnerungen prüfen

## Schritt 14 – Feinschliff vor 1.0.0 (erledigt)
- [x] Gemeinsamer Stil: Abstände, Kartenform, Kopfzeilen, Abschnittsüberschriften, Knopfhöhen und Leerzustände über gemeinsame Bausteine vereinheitlicht
- [x] Hell und dunkel: Modul-, Aufgaben- und Kalenderfarben kontrastsicher angepasst, opake Kartenflächen, keine rohen Farben als Text
- [x] Schmale Ansichten: umbruchfähige Auswahlfelder, Umbruch oder Kürzung für lange Namen, Titel und Listenzeilen
- [x] Aufgeräumt: doppelte Editor-Kopfzeilen und Auswahlknöpfe zusammengeführt, fünf unbenutzte Strings und unbenutzte Importe entfernt
- [x] Keine neuen Funktionen, keine neuen Bildschirme
- [x] `versionCode` auf 15 erhöht (CI)
- [ ] Gerätetest: alle Bildschirme hell und dunkel auf einem schmalen Handy ansehen (Karten, Abstände, Knöpfe, Kopfzeilen), Modulfarben auf Karten prüfen, lange Fachnamen in Listen, Detailseite und Formularen prüfen, Leerzustände prüfen; UI wurde nicht visuell geprüft

## Schritt 16 – KI-Chat (erledigt)
- [x] KI-Chat als eigener Bildschirm, erreichbar über ein Symbol oben in „Heute“ (wie Kalender und Lerncoach)
- [x] Chatverlauf aus `ki_chat` mit denselben Spalten wie in der Web-App (`id`, `rolle`, `text`, `optionen`, `vorschlag`, `erstellt`): Nutzer- und Antwortblasen, letzte 15 Nachrichten, ältere Nachrichten seitenweise nachladen, Antwortmöglichkeiten der letzten KI-Antwort als Knöpfe
- [x] Senden über die vorhandene Supabase-Funktion `ki-chat` mit der Sitzung des angemeldeten Kontos, Anzeige „Antwort kommt …“, danach Verlauf neu laden; kein Streaming, keine Spracheingabe, keine Bilder
- [x] Gemini-Schlüssel bleibt in `user_secrets` auf dem Server; die App lädt, zeigt und loggt ihn nie; verständliche Fehlermeldungen (nicht angemeldet, kein Schlüssel hinterlegt, Funktion nicht erreichbar, keine Verbindung, Sitzung abgelaufen)
- [x] Verlauf leeren mit Rückfrage (löscht nur die eigenen Zeilen in `ki_chat` wie in der Web-App); Tabelle und Funktion nicht geändert
- [x] `versionCode` auf 16 erhöht (CI)
- [ ] Gerätetest: KI-Chat über „Heute“ öffnen, Verlauf laden, Nachricht senden und Antwortblase sehen, „Antwort kommt …“ während der Wartezeit prüfen, Antwortmöglichkeiten antippen, ältere Nachrichten nachladen, Verlauf leeren mit Rückfrage (Abbrechen und Bestätigen), Fehlerfälle prüfen (kein Schlüssel, Flugmodus, abgelaufene Sitzung), langen Text und schmales Handy; danach in der Web-App prüfen, ob derselbe Verlauf erscheint; UI wurde nicht visuell geprüft

## Schritt 17 – Mensa (erledigt)
- [x] Eigener Mensa-Bildschirm, erreichbar über ein Symbol oben in „Heute“ (wie Kalender, Lerncoach und KI-Chat)
- [x] Woche (Montag bis Freitag) als Liste von Tagen mit Wochentag und Datum, heute hervorgehoben; Woche vor/zurück blättern und Sprung zu „Heute“
- [x] Gerichte mit Preis (Studierende, dazu Bedienstete und Gäste), Kennzeichnungen (vegetarisch/vegan, Fleisch/Fisch, glutenfrei) und Allergenen, wie die Supabase-Funktion `mensa` sie liefert
- [x] Datenweg wie in der Web-App: vorhandene Funktion `mensa` mit `?tag=<Datum>` und dem öffentlichen Anon-Key; kein Login, keine Bestellungen, keine Bewertungen, keine Änderung an Funktion oder Tabellen, keine neuen Schlüssel
- [x] Antwort je Tag lokal zwischenspeichern (app-private SharedPreferences, letzte sechs Wochen); zuletzt geladene Woche bleibt offline lesbar
- [x] Klare Meldung mit „Erneut versuchen“ bei Fehler oder offline ohne Cache; mit Cache bleiben die gespeicherten Tage sichtbar und ein Hinweisbanner nennt den Grund
- [x] Unit-Tests für Wochenlogik, Antwort-Abbildung und Cache-Format (`MensaLogicTest`, `MensaJsonTest`)
- [x] `versionCode` auf 17 erhöht (CI)
- [ ] Gerätetest: Mensa über „Heute“ öffnen, aktuelle Woche mit Hervorhebung von heute, Woche vor/zurück und „Heute“, Gerichte mit Preisen, Kennzeichnungen und Allergenen, Feiertag/leerer Tag mit Hinweis, Flugmodus mit und ohne Zwischenspeicher (Hinweis + „Erneut versuchen“), schmales Handy und dunkles Design; UI wurde nicht visuell geprüft

## Schritt 18 – Web-Abgleich, erste Korrekturen (erledigt)
- [x] App-Symbol wie das Web-Icon: adaptives Icon (blauer Hintergrund, weißer Kalender mit farbigen Kacheln), rundes und eckiges Legacy-Icon in allen Dichten, monochrome Ebene
- [x] Stundenplan: Zeitachse mit Uhrzeiten alle 30 Minuten, Raster 7–20 Uhr wie im Web, feine Halbstundenlinien; rote Jetzt-Linie in der Heute-Spalte, die minutengenau weiterläuft; Terminblöcke zeigen Start–Ende
- [x] Entfällt: Häkchen „Diese Stunde fällt aus“ im Termin-Editor; ausgefallene Termine erscheinen im Stundenplan und in der Tagesliste abgeschwächt, rot umrandet und durchgestrichen (wie im Web); sie zählen nicht als Kalender-Markierung und lösen keine Erinnerung aus; Feld `cancelled` wird mit der Web-App geteilt
- [x] Modul-Erinnerungen und Fristen am Morgen wie im Web: Einstellungen in `settings.notify` (globale Vorwarnzeit, Schalter und eigene Vorwarnzeit je Modul, Vorlesungen standardmäßig an, Übungen/Tutorien aus; Fristen an/aus und Uhrzeit); übrige Web-Felder bleiben erhalten; lokale Planung zusätzlich zu den bisherigen Erinnerungen
- [x] Lückenliste Web-App gegen APK erstellt (Lerncoach, Stundenplan/Heute/Kalender, Module, Erinnerungen, Einstellungen, Daten, Synchronisierung); nur aufgelistet, nicht umgesetzt
- [x] Unit-Tests angepasst und ergänzt (`WeekLogicTest`, `EventEditLogicTest`, `CalendarLogicTest`, `ReminderLogicTest`, `NotifySettingsTest`)
- [x] `versionCode` auf 18 erhöht (CI)
- [ ] Gerätetest: neues App-Symbol (rund, eckig, adaptiv), Zeitachse und mitlaufende rote Jetzt-Linie im Stundenplan, Termin als entfallen markieren und in Stundenplan, Heute und Kalender prüfen, in der Web-App Gegenprobe für „entfällt“ und die neuen Erinnerungseinstellungen, Test-Erinnerungen und echte Modul-/Fristen-Erinnerungen prüfen; UI wurde nicht visuell geprüft

## Schritt 19 – Lerncoach (erledigt)
- [x] Lerncoach mit drei Bereichen: Üben, Themen und Statistik (oben umschaltbar)
- [x] Üben: Abfrage der heute fälligen Karten mit Frage, „Antwort zeigen“, Antwort und „Gewusst“/„Nochmal“; Warteschlange mit Fortschritt, „Nochmal“ hängt die Karte hinten an, „Gewusst“ nimmt sie heraus, danach „Fertig für heute“
- [x] Kartenlogik unverändert: Felder `module`, `nextReview`, `wdhIv`; „Gewusst“ 3/7/21 Tage, „Nochmal“ 1 Tag; keine Formatänderung; jede bewertete Wiederholung zählt zusätzlich als Einheit im vorhandenen `lernLog` des Kartenfachs (wie die Lernbalken der Web-App, 60 Tage)
- [x] Themen: je nicht archiviertem Modul die Liste der Themen mit Fortschrittsbalken, „x von y Themen fertig“, Stand, Sicherheit, nächster Wiederholung, Trefferquote und offenen Lücken; offene Wissenslücken bleiben erreichbar
- [x] Statistik: heute fällige Karten, Wiederholungen der letzten 14 Tage, Trefferquote aus den Themen, Tagesziel aus `settings.coachGoal`, „heute“, 7 Tage, Serie und 14-Tage-Verlauf (Balken) aus `lernLog`, `wiederholt` und abgehakten Notizen wie in der Web-App
- [x] Ruhige Darstellung mit gemeinsamen Bausteinen, große Knöpfe (48 dp), helle und dunkle Farben
- [x] Nur Lerncoach geändert (`CoachLogic.kt`, `LearningCoachScreen.kt`, `strings.xml`, `CoachLogicTest.kt`); Module, Stundenplan und Einstellungen unangetastet
- [x] Unit-Tests für Üben-Warteschlange, Themenfortschritt, Statistik/Verlauf/Serie/Trefferquote und `lernLog` (`CoachLogicTest`)
- [x] `versionCode` auf 19 erhöht (CI)
- [ ] Gerätetest: Lerncoach öffnen, Üben mit „Antwort zeigen“, „Gewusst“ und „Nochmal“ (Karte kommt ans Ende der Warteschlange, Fortschritt stimmt), Themen je Modul mit Fortschritt und Metadaten, Statistik mit fälligen Karten, Wiederholungen, Trefferquote, Verlauf und Serie, Gegenprobe in der Web-App (`nextReview`, `wdhIv`, `lernLog`); UI wurde nicht visuell geprüft

## Schritt 20 – Module: Suche, Filter, Notenziel (erledigt)
- [x] Suche in der Modulliste: Modulname, Dozenten aus den Terminen (`dozent`, sonst `Dozent:` aus der ICS-Beschreibung), Kürzel (`short`, als „Nummer“), dazu Art, Thema, Link und Notizen; Treffer in Notizen mit Datum, Modul und „Noch zu lernen“ nach Datum sortiert, Tippen öffnet das Modul
- [x] Filter: Art (aus `settings.kinds` bzw. erkannt wie `modKindOf`), Status (Alle, Offene Leistungen, Benotet), dazu weiter „Archiv anzeigen“; aktive Filter (Suche, Art, Status) stehen als Zeile „Filter aktiv: …“ da, „Zurücksetzen“ leert sie; Suche und Filter lassen sich kombinieren
- [x] Notenziel wie die Web-App im Format `settings.gradeGoal` (`avg`, `ects`, `scenario`; unbekannte Felder bleiben): Ziel-Schnitt und Ziel-ECTS ändern, Fortschritt, „x von y ECTS (z %) · bisher Ø … · n Module ohne Note“ und der Hinweis, was noch nötig ist (nicht erreichbar, gut im Plan, nötiger Schnitt, Ziel erreicht, noch keine Note); liest ersatzweise `geraetStand.gradeGoal` aus dem Web-Gerätestand, schreibt `geraetStand` nicht
- [x] Je Modul eine Notenziel-Zeile in der Liste und eine Karte im Moduldetail („Dieses Modul: …“ mit Note/ECTS oder nötigem Schnitt); Noten, ECTS, Themen, Notizen, Wissenslücken und Links bleiben unverändert an ihrem Platz
- [x] Web-Abgleich: die Web-App hat weder Semester-, Status- noch „offene Leistungen“-Filter und keine Modulfelder Dozent/Nummer/Semester; übernommen sind Suche (Name, Mitschriften) und Art-/Archiv-Filter sowie das Notenziel; Abweichungen stehen unter „Später“
- [x] Unit-Tests für Arten/Dozent, Suche, Filter, Notenziel-Kennzahlen, Modul-Hinweise, Ziel-Prüfung und Speichern im Web-Format (`ModuleLogicTest`, `ModuleEditLogicTest`, `UserDataEditsTest`)
- [x] `versionCode` auf 20 erhöht (CI)
- [ ] Gerätetest: Suche (Name, Dozent, Kürzel, Notiz) mit Notiz-Treffern, Filter Art/Status/Offene Leistungen/Archiv, Zeile „Filter aktiv“ und „Zurücksetzen“, Notenziel ändern, Anzeige in Liste und Moduldetail, Gegenprobe in der Web-App (`settings.gradeGoal` übernehmen und in „Noten & ECTS“/„Notenziel“ lesen), Prüfung, dass Noten, ECTS, Themen, Notizen, Wissenslücken und Links unverändert sind; UI wurde nicht visuell geprüft

## Schritt 21 – Stundenplan: Ansichten, Dichte, Ausfall-Zeitraum (erledigt)
- [x] Ansichten wie im Web: Umschalter „Woche“/„Tag“ (die Web-App hat Woche und Tag, keine Liste); Wischen wechselt Woche bzw. Tag, „Heute“ springt zurück, der Wechsel von Tag zu Woche öffnet die Woche des Tages; rote Jetzt-Linie, Uhrzeiten an der Zeitachse (alle 30 Minuten) und Raster 7–20 Uhr bleiben in beiden Ansichten
- [x] Höhe der Stunden einstellbar: „Kompakt“ (48 dp), „Normal“ (60 dp) und „Groß“ (84 dp) pro Stunde, wie der Web-Zoom (`zoomY`) nur geräteweise gespeichert (SharedPreferences, nicht in der Cloud); Raster, Jetzt-Linie, Zeitachse und Termine skalieren mit, Titel, Zeit und Raum werden je nach Höhe lesbar ausgeblendet; kurze Termine behalten ihre Mindesthöhe wie bisher (52 „Minuten“ Anteil, mit der Dichte skaliert)
- [x] Ausfall-Zeitraum wie die Web-App („Ausfall eintragen“): im Termin öffnet „Ausfall-Zeitraum eintragen“ einen Dialog mit Aktion („Fällt aus“/„Findet wieder statt“), Von/Bis (Standard: Tag des Termins, vertauschte Daten werden getauscht) und optionalem Ersatztermin (Datum/Uhrzeit, nur bei „Fällt aus“); alle Termine derselben Vorlesung (`name`) im Zeitraum bekommen `cancelled: true` bzw. `false` (gleiches Datenformat wie die Web-App), Termine werden nicht gelöscht; der Ersatztermin ist eine Kopie mit neuer `id` und gleicher Dauer wie im Web; ausgefallene Termine erscheinen durchgestrichen, blass und mit roter Diagonale, „Entfällt“ je Termin bleibt
- [x] Web-Abgleich: die Web-App markiert einen Zeitraum je Vorlesung (gleicher Name, alle Termine im Zeitraum); einen Urlaub für alle Module auf einmal gibt es dort nur als „Vorlesungsfreie Zeit“ (`settings.breaks`) in den Einstellungen und nur als Kalender-Markierung; der Zoom ist im Web ein Regler 100–200 % (`settings.zoomY`), hier drei Stufen; weitere Abweichungen stehen unter „Später“
- [x] Unit-Tests für Tagesansicht, Tages-Termine, Raster-Höhe je Dichte, Ausfall-Prüfung und Ausfall-Zeitraum (anwenden, zurücknehmen, Ersatztermin, keine Änderung) (`WeekLogicTest`, `EventEditLogicTest`, `UserDataEditsTest`)
- [x] `versionCode` auf 21 erhöht (CI)
- [ ] Gerätetest: Umschalter Woche/Tag mit Wischen und „Heute“, Dichte Kompakt/Normal/Groß (auch nach Neustart gemerkt), Lesbarkeit der Termine in allen Stufen, rote Jetzt-Linie in beiden Ansichten, „Ausfall-Zeitraum eintragen“ (nur dieser Tag, Zeitraum, Ersatztermin, „Findet wieder statt“), durchgestrichene Termine, unveränderte „Entfällt“-Checkbox, Modul-Erinnerungen und Fristen, Gegenprobe in der Web-App (`cancelled`), Prüfung, dass keine Termine gelöscht wurden; UI wurde nicht visuell geprüft

## Schritt 22 – Einstellungen: Design, Farben, Sicherung, Suche (erledigt)
- [x] Design-Auswahl der Web-App in den Einstellungen: „Glas“, „Material 3“, „Papier“ und „Expressiv“ (`look`), dazu alle 15 eingebauten Design-Vorlagen der Web-App (gleiche Namen, Farben und Reihenfolge) mit heller/dunkler Vorschau und „Anwenden“; eigene Vorlagen „Aktuelles Design speichern“ und „Löschen“ in `settings.presets` (wie im Web)
- [x] Farbwahl je Modus wie im Web (`THEME_LABELS`): Akzentfarbe, Hintergrund, Kartenfarbe, Textfarbe und „Rote Linie (Uhrzeit)“, „Standardfarben wiederherstellen“; gespeichert nur auf diesem Gerät mit denselben Namen wie im localStorage der Web-App (`studienplaner-device-v1`: `look`, `colors`, `themeMode`), Hell/Dunkel/System bleibt
- [x] Design wirkt auf die ganze App: eigene Farben (inkl. roter Jetzt-Linie und „entfällt“-Markierung) für alle Designs, „Papier“ mit eigener warmer Palette und eckigeren Formen, „Expressiv“ mit Systemfarben (Material You) bzw. eigener Palette, größeren Formen und kräftigerer Schrift, „Material 3“ mit Standardschema
- [x] Sicherung wie die Web-App: „Backup speichern (JSON)“ mit Teilauswahl (`plan`, `design`, `einstellungen`), „Vollständige Kopie“ (`app`, `exported`, `data`) und „Backup wiederherstellen“ über den Android-Dateidialog; Format `studienplaner-backup` Version 2 wie im Web, alte Stände und vollständige Kopien werden gelesen; Rückfrage vor dem Überschreiben (Teilauswahl und „Daten überschreiben?“), nicht Gewähltes bleibt unverändert; danach Abgleich über den vorhandenen Weg (`user_data`, `updated_at`, Merge)
- [x] Web-Abgleich: Die Web-App nutzt für Sicherungen kein Supabase (nur `user_data` für den Abgleich, Sicherungen sind JSON-Dateien); Tabellen und Struktur unverändert; „Letzte lokale Stände“ (automatische Sicherheitskopien im Browser) bleiben offen
- [x] Suche und Gruppen in den Einstellungen wie im Web: Suchfeld „Einstellungen suchen“ filtert die Gruppen nach Titeln und Stichwörtern („Nichts gefunden.“); Gruppen sind Konto (mit Papierkorb und Abmelden), Darstellung (Hell/Dunkel/System, Design, Farben), Erinnerungen, Sicherung und Updates; nichts Bestehendes entfernt
- [x] Unit-Tests für Designs, Farben, Vorlagen, Backup-Format und Einspielen sowie die Einstellungs-Suche (`DesignTest`, `BackupJsonTest`, `SettingsLogicTest`)
- [x] `versionCode` auf 22 erhöht (CI)
- [ ] Gerätetest: Hell/Dunkel/System und alle vier Design-Arten (Glas, Material 3, Papier, Expressiv) ansehen, Vorlage anwenden, Farbe ändern und „Standardfarben wiederherstellen“, eigene Vorlage speichern und löschen, Suche (z. B. „farbe“, „backup“, „erinnerung“), Backup speichern und über „Backup wiederherstellen“ mit Rückfrage einspielen (in der Web-App gegenprüfen), vollständige Kopie speichern, Flugmodus beim Einspielen (Hinweis „Nicht hochgeladen“ + „Erneut senden“); UI wurde nicht visuell geprüft

## Schritt 23 – Stundenplan, Kopfzeile, Reiter und Navigation wie die Web-App (erledigt)
- [x] „Kompakt / Normal / Groß“ entfernt; Zwei-Finger-Zoom im Raster wie `zoomY` der Web-App (1,0–2,0, Schritt 0,01): Stundenhöhe = Grundhöhe aus der sichtbaren Rasterhöhe (mind. 20 dp) mal Zoom, live beim Zoomen, gespeichert beim Loslassen (SharedPreferences `studienplaner_plan`, Schlüssel `zoom_y`); Uhrzeiten, Halbstunden-Takt und rote Jetzt-Linie rechnen mit derselben Stundenhöhe (Jetzt-Linie zusätzlich ohne doppelten Abzug des Rasterbeginns)
- [x] Tipp auf einen Wochentag im Kopf öffnet die Tagesansicht dieses Tages, Tipp auf den Tageskopf führt zur Woche dieses Tages zurück (wie `dayopen`/`toweek` im Web); Wischen zwischen Tagen und Wochen bleibt; Zurück-Geste in der Tagesansicht führt zur Woche
- [x] Untere Leiste wie die Web-App: Reiter Dashboard, Stundenplan, Kalender, Lerncoach (gleiche Wörter, gleiche Reihenfolge, Symbole der Web-App), schwebende Pille mit gleitender Markierung, 22-dp-Symbole, 11-sp-Beschriftung; Einstellungen jetzt über den Profilknopf, Module über „Module & Protokolle“ im Lerncoach-Reiter (Liste mit Zurück-Pfeil)
- [x] Kopfzeile wie die Web-App: Titel und Untertitel links (Dashboard mit Datum, Stundenplan mit `KW 52 · 21.12. – 27.12.` bzw. `KW 52 · 22.12.`, Kalender mit Monat und Jahr), Profilknopf rechts (36-dp-Kreis, Akzentfläche, Initiale, Sync-Punkt), Profil-Fenster mit Avatar, E-Mail, Sync-Status und denselben Einträgen („Einstellungen“, „Layout bearbeiten“, „Leiste wechseln“, „Abmelden“ mit Rückfrage); „Layout bearbeiten“ und „Leiste wechseln“ melden „Auf Android noch nicht verfügbar.“
- [x] Zurück-Geste und Zurück-Taste: Detailseiten (Editoren, Modul, Module & Protokolle, Einstellungen, Konto, Papierkorb, KI-Chat, Mensa, Tagesansicht) gehen einen Schritt zurück und zeigen den Zurück-Pfeil im Kopf; an der Wurzel wie im Web erst „Zum Beenden nochmal zurück tippen“, zweites Zurück beendet die App
- [x] Stundenplan-Optik wie die Web-App: 54-dp-Tagesköpfe (Radius 10 dp, 2 dp Abstand, Karte, heute in Akzentfarbe mit Text in Hintergrundfarbe), Zeitachse 40 dp (volle Stunden 10 sp, halbe 9 sp), nur waagerechte Stundenlinien, keine senkrechten Tageslinien, Termine vollflächig in Modulfarbe mit `textOn`-Schriftfarbe, 2-dp-Rand (`color-mix(ec 55%, #000)`), Radius 9 dp, Padding 4/6, Titel 11 sp fett, Dozent (sonst Zeit) und Raum 10 sp, ausgefallen 45 % Deckkraft mit rotem Rand und Diagonale, Jetzt-Linie 2 dp mit Schein und Punkt mit Ring, 2 dp Abstand rundum; Tagesansicht mit breitem Tageskopf (Wochentag ausgeschrieben, 18 sp)
- [x] Web-Abgleich: Zoom bleibt wie bisher nur auf dem Gerät (`zoom_y`; alter Schlüssel `grid_density` wird ignoriert; Web speichert `zoomY` in der Cloud); Termin-Dozent kommt wie im Web aus `dozent` oder aus der ICS-Beschreibung (`Dozent: …`)
- [x] Unit-Tests für Zoom-Begrenzung/Rundung, Grund- und Stundenhöhe, Terminhöhe, Jetzt-Linien-Position, Kopfzeilen-Untertitel, Wochentag-Tipp ↔ Woche und Dozent (`WeekLogicTest`)
- [x] `versionCode` auf 23 erhöht (CI)
- [ ] Gerätetest: Zwei-Finger-Zoom im Raster (live, nach Neustart gemerkt, Uhrzeiten und rote Jetzt-Linie stimmen), Tipp auf Wochentag → Tag und Tipp auf den Tageskopf → Woche, Wischen zwischen Tagen/Wochen, Zurück-Geste in Tag, Editoren, Modul, Einstellungen und an der Wurzel (Hinweis, zweites Zurück beendet), Reiter Dashboard/Stundenplan/Kalender/Lerncoach mit gleitender Markierung, Profilknopf oben rechts mit Menü und Abmelden-Rückfrage, Terminfarben und Abstände im Vergleich zur Web-App; UI wurde nicht visuell geprüft

## Schritt 24 – Kopfzeile, Reiter, Menüs und Zoom-Ablage wie die Web-App (erledigt)
- [x] Kopfzeile wie `.topbar` der Web-App: Titel/Untertitel links, dann Suche, Rückgängig und Wiederholen (runde 36-dp-Knöpfe in 44-dp-Tippfläche mit 18-dp-Symbolen der Web-App; Rückgängig/Wiederholen ausgegraut, wenn der Stapel leer ist) und Profilknopf rechts; die zusätzlichen Knöpfe Aktualisieren und Plus sind aus der Stundenplan-Kopfzeile entfernt
- [x] Suche wie `openSearch`/`searchResultsHTML` der Web-App: Fenster „Suchen“ mit Platzhalter „Module, Mitschriften, To-Dos, Termine …“, Treffergruppen (Module, Mitschriften, Themen, To-Dos, Termine, Karten, Einstellungen) mit Anzahl, höchstens 12 je Gruppe, hervorgehobenem Begriff, „Nichts gefunden für …“; Tipp öffnet Modul, To-Do, Termin, Lerncoach (Karten) oder Einstellungen
- [x] Rückgängig/Wiederholen wie `histStack`/`futStack` der Web-App: Momentaufnahmen des Dokuments ohne Gerätestand (`HistoryLogic`), höchstens 20 Schritte, Hinweis „Rückgängig: <Art der Änderung> · Zu: <Reiter>“ (wie `diffLabel`), Reiterwechsel zurück zum Ort der Änderung, bei neuer Änderung wird Wiederholen geleert; Layout-Änderungen (`layHist`: „Karten sortiert“, „Layout zurückgesetzt“) werden wie im Web zuerst zurückgenommen; Verlauf nur im Arbeitsspeicher
- [x] „Leiste wechseln“ wie `toggleNavSide` der Web-App: schreibt `geraetStand.navSide` (`left`/`bottom`, Ausgangspunkt auf dem Handy „unten“); bei „links“ erscheint die linke Seitenleiste (232 dp, Marke, dieselben vier Reiter, Suche, Rückgängig/Wiederholen, KI-Chat, Profil mit E-Mail und Sync-Status), Kopfzeile und untere Leiste sind ausgeblendet; bei „unten“ wie bisher
- [x] „Layout bearbeiten“ wie `layBarUI`/`layOrderUI` der Web-App: Eintrag im Profil wechselt zwischen „Layout bearbeiten“ und „Layout beenden“; Leiste oben im Inhalt mit Erklärtext, „Reihenfolge“ (nur Dashboard: Abschnitte „Jetzt“, „Termine heute“, „Aufgaben der nächsten Tage“ mit ↑/↓ sortieren, „Abbrechen“/„Übernehmen“ → `geraetStand.dashOrder`), „Zurücksetzen“ (`dashOrder` leeren) und „Fertig“; Dashboard zeigt die Abschnitte in gespeicherter Reihenfolge; „+ Karte“ und 12-Spalten-Raster gibt es auf Android nicht und bleiben offen
- [x] Tipp auf den aktiven Reiter wie `activeTabTap` der Web-App: Dashboard scrollt zur nächsten Karte bzw. nach oben, Stundenplan (anderer Tag → heute, heute → Woche, andere Woche → aktuelle Woche, sonst → Tagesansicht heute), Kalender (anderer Monat/Tag → heute, sonst nach oben), Lerncoach nach oben
- [x] Schnellmenü wie `quickSheetUI` der Web-App: langer Tipp auf einen Reiter oder Eintrag „Schnellmenü“ im Profil öffnet „Schnell“ mit „+ Neuer Termin“, „+ Neuer Eintrag (To-Do, Abgabe, Klausur)“, „⏰ Schnell-Erinnerung“ (Formular wie `quickReminderUI`: Was, Einmal/Jede Woche, Datum oder Wochentage mit Mo–Fr/Jeden Tag/Keine, Uhrzeit; plant lokalen Alarm) und „🔍 Suchen“
- [x] Zoom-Ablage wie die Web-App: Zoom wird beim Loslassen des Zwei-Finger-Zooms in `geraetStand.zoomY` des Dokuments geschrieben (dasselbe Feld wie die Web-App, auf 0,01 gerundet, 1,0–2,0) und von dort gelesen; lokaler Zwischenspeicher unter demselben Feldnamen (`studienplaner-device-v1`/`zoomY`, alter Schlüssel `zoom_y` wird einmalig übernommen)
- [x] Unit-Tests für Gerätestand/Zoom-Normalisierung (`DeviceStandTest`), Verlauf/Snapshot/Hinweis (`HistoryLogicTest`), Suche (`SearchLogicTest`), Schnell-Erinnerung (`QuickReminderLogicTest`) und Dashboard-Reihenfolge (`DashOrderTest`)
- [x] `versionCode` auf 24 erhöht (CI)
- [ ] Gerätetest: Kopfzeile mit Suche, Rückgängig/Wiederholen und Profil (Symbole und Abstände im Vergleich zur Web-App, kein Aktualisieren/Plus mehr im Stundenplan), Suche mit Treffern und Öffnen, Änderung rückgängig/wiederholen inkl. Reiterwechsel und Hinweis, „Leiste wechseln“ (Seitenleiste links, zurück zur unteren Leiste), „Layout bearbeiten“ (Reihenfolge, Zurücksetzen, Fertig, Dashboard-Reihenfolge), Tipp auf aktiven Reiter in allen vier Reitern, langer Tipp auf Reiter → Schnellmenü, Schnell-Erinnerung als Benachrichtigung, Zoom setzen und in der Web-App bzw. nach Web-Zoom in der App denselben Wert sehen (inkl. `geraetStand.zoomY` im Cloud-Dokument); UI wurde nicht visuell geprüft

## Schritt 25 – Dashboard-Raster mit „+ Karte“ wie die Web-App (erledigt)
- [x] Dashboard als 12-Spalten-Raster wie `.lay` der Web-App: Karten haben eine Breite in Spalten (1–12, Standard 12; alte gespeicherte Reihenfolgen ohne Breiten laufen weiter mit Breite 12), stehen in gespeicherter Reihenfolge und beginnen eine neue Zeile, wenn sie nicht mehr in die 12 Spalten passen; Karten, die es im Web-Raster gibt, aber auf Android noch nicht (z. B. „Klausur-Bereitschaft“, „Mensa“, „Diese Woche“), werden ignoriert, bleiben aber in der Ablage erhalten
- [x] Bestehende Abschnitte bleiben und liegen im Raster: „Jetzt“ (nur wenn ein nächster Termin läuft), „Termine heute“, „Aufgaben der nächsten Tage“; „+ Karte“ ergänzt die weiteren Web-Abschnitte „Heute im Stundenplan“ (`plan`), „Countdown“ (`count`, drei Spalten To-Dos/Abgaben/Klausuren mit je den nächsten drei offenen Einträgen), „Nächste Frist“ (`next`, nächste offene Klausur oder Abgabe) und „Lerncoach“ (`coach`, „X von Y heute“, Fortschritt, „Zum Lerncoach“) sowie eigene Karten (`card-<id>` aus `cards`: Titel, Link, Notiz, Farbe, öffnen im Browser, Stift öffnet „Karte bearbeiten“)
- [x] „Bearbeiten“-Modus wie `layBarUI` der Web-App: Leiste mit „Reihenfolge“, „+ Karte“ (nur Dashboard), „Zurücksetzen“, „Fertig“; Karten gestrichelt umrandet, Tipp auf eine Karte öffnet „Karte anpassen“ mit „Breite (Spalten)“ (1–12, Fehlertext der Web-App), „Reihenfolge“ sortiert alle Karten per ↑/↓ („Karten sortiert“), „+ Karte“ öffnet „Neue Karte“ mit den verfügbaren Web-Abschnitten und dem Web-Formular „Neue Karte“ (Titel, Link, Notiz, Farbe); im Bearbeiten-Modus sind Karteninhalte nicht antippbar
- [x] Entfernen nur wie im Web: Abschnitte lassen sich nicht entfernen, nur eigene Karten über „Karte bearbeiten“ → „Löschen“ mit Rückfrage „Karte in den Papierkorb verschieben?“ (Papierkorb-Eintrag `type: "card"`, nicht wiederherstellbar wie im Web)
- [x] Ablage wie „Layout bearbeiten“ in den vorhandenen Einstellungen: `geraetStand.dashOrder` (Liste der Karten-ids, Web-kompatibel, alte Werte bleiben gültig) und `geraetStand.layouts.dash` (Map id → `{c,r,w,h}` im Web-Format, Breite in Spalten; andere Layout-Bereiche wie `plan` und Felder wie `zoomY`/`navSide` bleiben erhalten); „Zurücksetzen“ leert beide wie `layreset`; Layout-Änderungen laufen über Rückgängig/Wiederholen („Layout verschoben“, „Karten sortiert“, „Layout zurückgesetzt“); eigene Karten nutzen Verlauf und Papierkorb wie im Web
- [x] Unit-Tests für Raster-Platzierung, Breitenbegrenzung, alte Reihenfolgen ohne Breiten, Web-Layouts ohne Reihenfolge, optionale Abschnitte, eigene Karten, nächste Fristen, Countdown und Geräte-Ablage (`DashOrderTest`, `DeviceStandTest`), Karten hinzufügen/ändern/löschen (`UserDataEditsTest`)
- [x] `versionCode` auf 25 erhöht (CI)
- [ ] Gerätetest: Dashboard-Raster mit Standardbreite 12 und Breiten 7+5 nebeneinander, „Layout bearbeiten“ → Karte antippen → „Karte anpassen“ (Breite ändern, Fehlertext bei ungültiger Eingabe), „+ Karte“ (Abschnitt hinzufügen, eigene Karte anlegen/bearbeiten/löschen mit Papierkorb-Rückfrage), „Reihenfolge“ mit allen Karten, „Zurücksetzen“, Web-Abgleich (in der Web-App gesetzte Reihenfolge/Breiten erscheinen in der App und umgekehrt, `geraetStand.dashOrder` und `geraetStand.layouts.dash` im Cloud-Dokument), alte Reihenfolge ohne Breiten, „Jetzt“-Karte nur mit nächstem Termin, Karteninhalte im Bearbeiten-Modus nicht antippbar; UI wurde nicht visuell geprüft

## Schritt 27 – Dashboard wie die Web-App: Quick Links, Countdown, Klausur-Bereitschaft, Mensa, Diese Woche, Mehr (erledigt)
- [x] „Links“ (`links`) wie `linksFlowUI`/`linkItemHTML` der Web-App: alle eigenen Karten aus `cards` (Titel, Notiz, Link-Ziel 1:1 mit ↗ und ohne `https://`, Farbe) als Linkfläche im Raster, über „+ Karte“ wählbar; die einzelnen Karten-Kacheln (`card-<id>`) bleiben unverändert; ohne Karten wird der Abschnitt wie im Web ausgeblendet
- [x] „Countdown“ (`count`) und „Nächste Frist“ (`next`) bleiben die Web-Karten aus Schritt 25 (drei Spalten To-Dos/Abgaben/Klausuren mit „heute“/„morgen“/„noch N Tage“; nächste offene Klausur oder Abgabe mit großer Zahl); beide sind über „+ Karte“ wählbar; im Web-Code gibt es keine weitere feste Quick-Link-Liste und keinen eigenen Abschnitt „Klausur-Countdown“ (einzige feste URL: `https://werkswelt.de/?id=mohm` für die Mensa, NotebookLM nur als Modul-Link-Platzhalter)
- [x] „Klausur-Bereitschaft“ (`ready`) wie `cockpitUI`/`pruefungsreife`/`weekLast`: je Modul mit offener Klausur ab heute Score aus Themenstand (55 %), Notizenabdeckung (20 %), Grundwert 17 % minus offene Wissenslücken (Notizliste/altes Textfeld + Themenlücken) und fällige Auffrischungen (`wiederholt`/`wdhIv`, Intervalle 3/7/21, max. 120 Tage), Status „bereit“/„auf Kurs“/„kritisch“/„im Aufbau“ mit Web-Farben, „heute“/„in N T.“, Fortschrittsbalken, „Score % · nächster Schritt“, Ø bereit, höchstens 4 Zeilen plus „… und N weitere“, Leertext ohne Klausur; Wochenlast der nächsten 7 Tage (Termine + offene Aufgaben mit Zeit, Standard 60 Min) mit Balken, „Keine Überlast erkennbar.“ oder Warnung ab > 7 h, ab 4 offenen Aufgaben oder mit Klausur; ohne Module wie im Web ausgeblendet; die Web-Knöpfe „Woche planen“ und „Lernplan <Modul>“ entfallen, weil es beides in der App nicht gibt
- [x] „Mensa“ (`mensa`) wie `mensaCardUI`/`mensaBodyUI`: „Mensa heute“/„Mensa · Wochentag“, Datum, Tagesnavigation (Tag zurück, Heute bzw. Montag am Wochenende, Tag vor), Website-Link `https://werkswelt.de/?id=mohm`, Neu laden, Gerichte mit Label, Name, Allergenen, Studierendenpreis und Farbbalken (Fleisch/Fisch/vegetarisch/vegan/Dessert), Symbole-Hinweis, „Preise für Studierende“, Filter „Nur ohne Fleisch“/„Alle anzeigen“; Zustände „Speiseplan wird geladen …“, „Keine Daten verfügbar.“, „Speiseplan gerade nicht erreichbar. Mit ⟳ erneut versuchen.“, Tageshinweis; lädt die aktuelle Woche beim ersten Anzeigen über `loadMensa`
- [x] „Diese Woche“ (`rueck`) wie `rueckblickCardUI`/`rueckblickCardDaten`: erledigte Aufgaben seit Montag (nach `doneAt`, sonst Fälligkeit), Zähler „N erledigt · N Protokoll-Einträge · N Termine“, bis 4 erledigte Aufgaben mit Farbpunkt und Tipp zum Öffnen, sonst „Diese Woche noch nichts erledigt.“; „Ganzer Rückblick“ entfällt, weil die App kein Rückblick-Fenster hat
- [x] „Mehr“ (`more`) wie `moreHTML`/`dashFoldHTML`: Klappen „Mensa“, „Diese Woche“ und „Links N“ (nur mit Karten), anfangs zu, Zustand nur im Arbeitsspeicher; „+ Karte“ bietet jetzt „Stundenplan“, „Countdown“, „Nächste Frist“, „Lerncoach“, „Klausur-Bereitschaft & Wochenlast“, „Mensa“, „Diese Woche“, „Links“ und „Mehr · Mensa, Woche, Links“ (Web-Kartenamen aus `LAY_NAMES`)
- [x] Ablage unverändert kompatibel: neue Abschnitte nutzen die Web-ids (`ready`, `mensa`, `rueck`, `links`, `more`) in `geraetStand.dashOrder` und `layouts.dash`; alte Reihenfolgen ohne Breiten, bestehende Abschnitte (`now`, `events`, `tasks`, `plan`, `count`, `next`, `coach`) und eigene Karten (`card-<id>`) funktionieren weiter; Standardhöhen wie im Web (ready 12, mensa 8, rueck 8, coach 10, next 4), Zurücksetzen und Rückgängig unverändert
- [x] Unit-Tests für neue Abschnitte/Höhen, Cockpit (Score, Status, nächster Schritt, Wochenlast, Warnung, Leerfall) und „Diese Woche“ (`DashOrderTest`); alle 249 Unit-Tests grün
- [x] `versionCode` auf 26 erhöht (CI)
- [ ] Gerätetest: „+ Karte“ mit allen neuen Abschnitten, „Links“ mit mehreren Karten (Link öffnen, Stift bearbeiten, 2 Spalten), „Klausur-Bereitschaft“ mit und ohne Klausur, „Mensa“ (Tageswechsel, Heute/Montag, Website-Link, Neu laden, Filter, Fehler-/Ladezustand), „Diese Woche“ (Zähler, Tippen öffnet Aufgabe), „Mehr“ (Klappen), Wechsel Web ↔ App für `dashOrder`/`layouts.dash`; UI wurde nicht visuell geprüft

## Schritt 28 – Stundenplan wie die Web-App: Einstellungen-Knopf, Optionen und Aufgaben im Plan (erledigt)
- [x] Einstellungen-Knopf oben im Stundenplan wie `.plan-fab` (`title="Einstellungen"`, runder Akzent-Knopf mit drei senkrechten Punkten) öffnet das Menü „Stundenplan“ mit allen Optionen aus `planMenuUI` der Web-App und denselben Namen: „Ansicht“ mit „Samstag und Sonntag“ (`geraetStand.weekend`), „Zeitachse an Vorlesungen anpassen“ (`autoRange`), „Abstand der Zeitachse“ (`planStep`: 5–120 Min, 60 = „1 Std“), „Waagerechte Linien in gleichem Abstand“ (`planLines`), „Grenzen der Module an der Zeitachse“ (`planBounds`), „Höhe: N %“ (Regler, „Zoomen geht auch mit zwei Fingern.“, speichert `geraetStand.zoomY`), „Zeitraum“ mit „Beginn“/„Ende“ (6–11,5 bzw. 14–23,5 Uhr, bei `autoRange` deaktiviert und Titel „Zeitraum (automatisch)“; „Das Ende muss nach dem Beginn liegen.“), „Farben“ mit „Hintergrund“/„Jetzt-Linie“ (Hex-Feld und Farbfelder, `geraetStand.planLook.grid/now`), „Leisten & Pausen“ mit Hinweis, Liste (Beginn, Ende, Name, Löschen), „+ Leiste hinzufügen“ (`settings.planMarks` wie im Web) sowie „Standard“ (`planreset`: nur Hintergrund und Jetzt-Linie leeren) und „Fertig“; alle übrigen Gerätestand- und Einstellungsfelder bleiben erhalten
- [x] Raster-Optionen wirken wie im Web: 5 Wochentage bzw. 7 mit Wochenende, Zeitraum aus `dayStart`/`dayEnd` oder automatisch aus Terminen und Aufgaben mit Uhrzeit der sichtbaren Tage (früheste −30 Min, späteste +30 Min, 0–24 Uhr), Linien alle `planStep` Minuten statt nur stündlich, Zeitachsen-Beschriftung im Abstand (ca. 14 dp) mit Modulgrenzen (Farbe bei genau einem Modul, sonst neutral, Modulname für die Achse), Modulgrenzen-Linien im Raster, eigene Leisten (gestrichelte Akzentlinie) und Bänder (10 % Akzentfläche) mit Beschriftung, Hintergrundfarbe und Farbe der Jetzt-Linie; bestehende Woche/Tag-Ansicht, Wischen, Zwei-Finger-Zoom, rote Jetzt-Linie, Uhrzeiten und „entfällt“ bleiben erhalten
- [x] Aufgaben im Plan wie `dayColumnDaten`/`dayTodoChipsDaten`/`alldayStripDaten`/`dayTintDaten` der Web-App: To-Dos, Abgaben und Klausuren mit Uhrzeit als Blöcke (Kategorie-Farben `settings.plan.todo/abgabe/klausur`, 2 dp gestrichelter Rahmen, 10 % Füllung, „HH:MM · To-Do/Abgabe/Klausur“), erledigt grün gestrichelt mit 6 % Füllung und „HH:MM · erledigt“, Zeiträume am Start- und Endtag, Dauer `duration` bzw. 60 Min, Kappung am Rasterende; Klausuren sind damit sichtbar; Erinnerungen aus `settings.notify.custom` (an, Uhrzeit, einmalig `date` oder `days`/`kw` gerade/ungerade wie im Web) als gepunkteter Akzentblock „Name“ + „HH:MM · Erinnerung“ (30 Min); Aufgaben ohne Uhrzeit und Zeiträume als Balken über den Tagen (Titel, Datum bzw. Datumsbereich, Farbe nach Kategorie bzw. grün erledigt, Klausur/Abgabe mit rotem/gelbem Rand), in der Tagesansicht als Chips mit Haken (Klausur erst am Prüfungstag abhakbar), Tageskopf-Tönung mit 12 % Aufgabenfarbe und 4-dp-Unterstrich (grün bei allen erledigt); Tippen öffnet Termin bzw. To-Do, Haken schaltet `done` um
- [x] Unit-Tests für Gerätestand-Optionen (`weekend`, `autoRange`, `dayStart`, `dayEnd`, `planStep`, `planLines`, `planBounds`, `planLook`, Erhalt anderer Felder), `settings.planMarks` samt Extras, Zeitblöcke für Aufgaben und Erinnerungen, Balken/Chips/Tönung, automatischen Zeitraum und Wochenende, Achsen-Ticks, Modulgrenzen und Leisten/Bänder (`DeviceStandTest`, `WeekLogicTest`); alle 256 Unit-Tests grün
- [x] `versionCode` auf 27 erhöht (CI)
- [ ] Gerätetest: Einstellungen-Knopf im Stundenplan, alle Optionen (Samstag/Sonntag, Zeitachse automatisch, Abstand, Linien, Modulgrenzen, Höhe-Regler, Beginn/Ende, Farben, Leisten/Bänder hinzufügen/ändern/löschen, Standard, Fertig), gleiche Werte Web ↔ App (`geraetStand`, `planMarks`), Aufgaben/Abgaben/Klausuren/Erinnerungen an ihren Tagen mit Farben und Kennzeichnungen, Balken/Chips/Tönung, Haken und Öffnen, Wischen/Zoom/Jetzt-Linie/„entfällt“; UI wurde nicht visuell geprüft
- [ ] Offen: „Termine verschieben oder kopieren“ (`planEdit`, Ziehen im Raster) gibt es in der App weiterhin nicht; der Höhen-Regler beginnt wie der bestehende Zoom bei 100 % (Web-Regler 50–200 %, Werte unter 100 % wirken im Web ebenfalls nicht)

## Schritt 29 – Kalender wie die Web-App: Modulfarben und Ein-/Ausklappen (erledigt)
- [x] Modulfarben im Kalender wie die Web-App: Termine nutzen die rohe Modulfarbe aus `modules[name].color` (gleiche Zuordnung wie `colorOf`/`.mdots`); ohne Modul zeigt die Tagesliste `#64748b` (`colorOf`) und der Monatspunkt die Akzentfarbe (`var(--accent)`, wie im Web); ausgefallene Termine zählen nicht als Markierung/Punkt, bleiben aber mit Modulfarbe in der Tagesliste; To-Dos/Abgaben/Klausuren nutzen die rohen Kategorie-Farben aus `settings.plan` (erledigt die `done`-Farbe für Monatsmarkierungen), Modul-Tags die Modulfarbe bzw. `#64748b`; keine Kontrast-Verschiebung wie `AppColors.accent`
- [x] Ein- und Ausklappen wie `calfold` der Web-App: Chevron-Knopf oben (dreht wie `.calfold.is-open`), Namen „Einklappen“/„Ausklappen“ bzw. „Nur diese Woche zeigen“/„Monat anzeigen“; gespeichert in `geraetStand.cal.fold` (wie `deviceFromSettings` im Web), andere Felder (`style`, `w`, `h`, Extras) und der übrige Gerätestand bleiben erhalten; eingeklappt eine Woche Montag–Sonntag um den gewählten Tag mit Beschriftung wie `21. Dez – 27. Dez 2026`, Pfeile und Wischen wechseln die Woche und verschieben den gewählten Tag um 7 Tage, aufgeklappt der Monat des gewählten Tages; Monatsansicht, Tagesauswahl, Tippen auf Einträge, Farben sowie Hell/Dunkel bleiben erhalten
- [x] Unit-Tests für Modul-/Fallback-Farben, entfallene Termine, Kategorie- und Erledigt-Farben, Wochenraster/-beschriftung, Datumshelfer und `geraetStand.cal.fold` samt Erhalt anderer Felder (`CalendarLogicTest`, `DeviceStandTest`); alle 260 Unit-Tests grün
- [x] `versionCode` auf 28 erhöht (CI)
- [ ] Gerätetest: Termine mit Modulfarbe, ohne Modul und „entfällt“ in Monatsansicht und Tagesliste prüfen (Web-Gegenprobe), Kategorie- und Erledigt-Farben, Ein-/Ausklappen (Knopf, Namen, drehendes Symbol, Wochenansicht mit Pfeilen/Wischen, zurück zum Monat), gleicher Zustand Web ↔ App (`geraetStand.cal.fold`), Monatsansicht, Tagesauswahl, Tippen auf Einträge und Hell/Dunkel; UI wurde nicht visuell geprüft
- [ ] Offen: „Kalender-Darstellung“ der Web-App (Namen/Symbole/Ring, Breite, Höhe), Suche/Filter/„Alle Einträge“ und Ziehen von To-Dos auf Tage fehlen weiterhin

## Schritt 30 – Lerncoach wie die Web-App (erledigt)
- [x] Lerncoach-Reiter an `07-lerncoach.js` angeglichen (Tabs Üben/Themen/Statistik bleiben): „Üben“ zeigt oben die Web-Coach-Karte (`coachCardUI`) mit „Was mache ich heute?“, „Lerncoach“ + Ø-Bereitschaft, Lernbalken (`coachBarsUI`: „X von Y heute“, „W in 7 Tagen · N Tage Serie“, Fortschritt, Neustart-Hinweis, 14 Balken mit Track, Anfangsbuchstabe und 45-%-Färbung unter Ziel), Fokus („Lernplan“), freier Lücke („Einplanen“), „Heute geplant“ (Titel, Fach · Zeit, „gelernt ✓“, „Gelernt“ → Dialog „Wie sicher bist du?“ mit Sicher/Wackelig/Üben/Heute nicht), „Heute üben“ nach Fach (erstes Fach offen, „N offen“, erste 3 Zeilen, „… N weitere“, „Lücke“-Pill, „heute fällig“/„in N Tagen“, Sicher/Wackelig/Üben, „Später“) und „Details“ („Fokus heute“ + „Lern-Prompt“, „Freie Lernzeit heute“ + „Einplanen“, „Offene Wissenslücken“ + „Öffnen“/„Abhaken“); darunter unverändert „Karten abfragen“ mit Warteschlange, „Antwort zeigen“, „Gewusst“ (3/7/21 Tage) und „Nochmal“ (1 Tag)
- [x] „Themen“ zeigt das Web-Modulraster (`lcModulGridHTML`: nach Art gruppiert, „X von Y Themen fertig“, Fortschritt, „N zum Üben“/„Nichts fällig“, „Keine Klausur“/„Klausur in N Tag(en)“, Untermodule, Tipp öffnet Modul) und „Alle Protokolle & Suche ›“ → Modulliste; „Statistik“ zeigt nur noch die Web-Lernbalken statt der erfundenen Kacheln
- [x] Daten genutzt: Klausur-Bereitschaft (`TodayLogic.cockpit`/`pruefungsreife`), Fokus (`lernScores`), freie Lücken ab 45 Min, heutige Lernblöcke, Tagesziel (`settings.coachGoal`, min. 1, Default 3), „Später“ (`nichtHeute`, `aufschub`), Gelernt/Ampel (`sicher`, `stand`, `wdhIv`, `nextReview`, `zuletzt`, `lernLog`), Wissenslücken, Trefferquote, Verlauf; Modul-Detail ergänzt um Web-Coach-Karte, „Lernstand der Themen“ (`modStandHTML`), NotebookLM-Karte („Notebook öffnen“/„Link eintragen“, „Stand kopieren & Notebook öffnen“, „Ergebnis einfügen“), ⋮-Menü (Grundprompt, Notizen als Markdown, „Lernplan anlegen“, „Themen einfügen“) und Dialoge „Lernplan anlegen“ (`lernplanSlots`/`placeLernBlock`), „Ergebnis aus NotebookLM“ (Parsen, Vorschau, Fehler, Übernehmen), „Themen einfügen“
- [x] Unit-Tests für Üben-Sortierung/Später/Gelernt, Fokus/freie Lücken, Lernplan/Lücke, Lernstand-Parsen/-Übernehmen, Modulkarten/Untermodule/Themenliste (`CoachLogicTest`); alle 265 Unit-Tests grün
- [x] `versionCode` auf 29 erhöht (CI)
- [ ] Gerätetest: Üben-Karte mit „Was mache ich heute?“, Fokus/Lücke, „Heute geplant“ (Gelernt/Heute nicht), „Heute üben“ (Sicher/Wackelig/Üben/Später, Gruppen auf-/zuklappen), Details (Lern-Prompt, Einplanen, Öffnen/Abhaken), Kartenabfrage (Gewusst/Nochmal), Themen-Modulkarten + Untermodule, Statistik-Balken, Modul-Detail (Coach, Lernstand, NotebookLM, Lernplan, Lernstand-Übergabe, Themen einfügen), Hell/Dunkel; UI wurde nicht visuell geprüft
- [ ] Offen: Tagesziel-Regler in den Android-Einstellungen fehlt weiterhin (Wert `settings.coachGoal` wird gelesen und angezeigt); „Notizen als Markdown“ legt die Markdown-Datei nicht als Datei ab, sondern kopiert sie in die Zwischenablage; „Woche planen“ (Dashboard) und „Jetzt dran“-Schnelleinfügen (Dashboard) fehlen weiter; Themen-Detailansicht mit Lücke am Thema/Abschluss-Prompt bleibt vereinfacht

## Schritt 31 – Bedienung wie die Web-App (erledigt)
- [x] Wischen über Kopfzeile und Reiterleiste wie im Web: seitliches Wischen auf der Kopfzeile (mindestens 48 dp, `|dx| ≥ 1,2 · |dy|`, nicht bei offenen Dialogen oder „Layout bearbeiten“) wechselt zum vorigen/nächsten Reiter; auf der unteren Leiste wird der Reiter unter dem Finger hervorgehoben und erst beim Loslassen geöffnet, langer Tipp öffnet weiter das Schnellmenü; die Gesten liegen nur auf Kopf-/Reiterleiste und kollidieren nicht mit dem Wischen im Stundenplan oder Kalender
- [x] „Termine verschieben oder kopieren“ (`planEdit`): Eintrag im Stundenplan-Menü öffnet die Leiste „Termine bearbeiten“ mit Hinweis und „Fertig“; Termin 500 ms gedrückt halten und im Raster auf einen anderen Tag/eine andere Zeit (15-Minuten-Raster, geklemmt auf den sichtbaren Zeitraum) ziehen mit Zielvorschau und Titel am Finger; beim Loslassen Rückfrage wie `eventDropUI` mit „Nur diesen Termin verschieben“, „Diesen und alle N späteren Termine verschieben“ (nur spätere Termine gleicher Reihe: Name, Beginn, Ende, Wochentag, späteres Datum) und „Kopieren“ (neue `id`, gleiche Dauer), gespeichert über `UserDataEdits.applyEventDrop`; bestehender Termin-Editor, Zoom, Wischen und alle bisherigen Stundenplan-Optionen bleiben
- [x] Dashboard „Heute im Stundenplan“ (über „+ Karte“ wählbar) zeigt wie die Web-App Termine, Aufgaben mit Uhrzeit und Erinnerungen aus `settings.notify.custom`; der feste Abschnitt „Aufgaben der nächsten Tage“ bleibt im Raster, eine eigene Web-Karte „Erinnerungen“ gibt es nicht
- [x] Wochenende-Umschalter „Samstag und Sonntag“ (aus Schritt 28, geprüft): Checkbox im Stundenplan-Menü unter „Ansicht“ blendet Samstag/Sonntag in der Wochenansicht aus/ein (5 bzw. 7 Spalten), gespeichert in `geraetStand.weekend` wie die Web-App
- [x] Unit-Tests für Ziehen/Ablegen (Runden, Reihe, Verschieben/Kopieren, Text, `UserDataEdits`) und Wischen (Kopfzeile, Reiterleiste) (`EventDropLogicTest`, `TabSwipeLogicTest`); alle 278 Unit-Tests grün
- [x] `versionCode` auf 30 erhöht (CI)
- [ ] Gerätetest: Wischen auf Kopfzeile und Reiterleiste in allen Reitern (inkl. Rand, senkrechter Wisch, langer Tipp, Seitenleiste, Layout-Modus), „Termine bearbeiten“ (Menü, Leiste, 500-ms-Halten, Ziehen auf Tag/Zeit mit Vorschau, alle drei Rückfrage-Knöpfe, kein Editor-Öffnen nach dem Ziehen, Termin-Editor weiter per Tipp), Dashboard „Heute im Stundenplan“ mit Termin/Aufgabe/Erinnerung, „+ Karte“ → „Stundenplan“, Wochenende-Schalter (5/7 Tage, Web-Gegenprobe `geraetStand.weekend`); UI wurde nicht visuell geprüft
- [ ] Offen: Rand-Weiterschalten beim Ziehen (600 ms am linken/rechten Rand) und automatisches Scrollen des Rasters während des Ziehens fehlen; Ziehen von Aufgaben mit Uhrzeit (im Web ohne Rückfrage) nicht umgesetzt; eigene Dashboard-Karte „Erinnerungen“ existiert im Web nicht (Erinnerungen erscheinen in „Heute im Stundenplan“ und im Stundenplan)

## Schritt 32 – Erinnerungen und Benachrichtigungen wie in der Web-App (erledigt)
- [x] Erinnerungen am Termin wie im Web (`ev.reminders` mit `before`, `title`, `body`, `repeat`, `on`): Liste mit eigenem/geerbtem Hinweis, Schalter, „Bearbeiten“, „Löschen“ und „＋ Erinnerung“ im Termin-Editor (Minuten vorher 0–1440, Titel, Text, Wiederholung „nur dieser Termin“/„jede Woche“/„gerade KW“/„ungerade KW“); Regeln wie `ruleApplies`/`effectiveRules` (gleicher Name, gleiche Startzeit, gleicher Wochentag, späteres Datum, ISO-KW-Parität); Termin-Editor, Entfällt und Ausfall-Zeitraum bleiben
- [x] Echte lokale Benachrichtigungen ohne Server über AlarmManager (exakt, sonst ungefähr) und `ReminderReceiver`, auch bei geschlossener App; gespeicherter Plan wird nach Neustart/App-Update wieder gesetzt (`ReminderBootReceiver`); Berechtigung: ab Android 13 Laufzeitabfrage über `POST_NOTIFICATIONS`, auf Android 12 und älter Hinweis mit Knopf zu den System-Benachrichtigungseinstellungen (bestehende Karte erweitert genutzt)
- [x] Aufgaben/Abgaben/Klausuren mit denselben Regeln wie im Web: bestehende Erinnerungen (Tag davor, Tag selbst zur Uhrzeit, optional 1 Stunde vorher, `endDate`/`time`) bleiben; Fristen am Morgen (offene Aufgaben der Woche) und neues Tagesbriefing (offene Aufgaben heute, überfällige, nächste Klausur mit heute/morgen/in N Tagen) nutzen dieselben Fristdaten
- [x] Feste Erinnerungen aus `settings.notify.custom` (einmalig `date` oder wöchentlich `days` mit 0 = Sonntag, optional `kw` even/odd): planen lokale Alarme, an/aus, bearbeiten, löschen, „＋ Neue Erinnerung“ in den Einstellungen; von der Web-App verwaltete Briefing-Einträge (`briefing: true`) werden nicht doppelt geplant
- [x] Ruhezeit aus `settings.notify.quiet` (`on`, `from`, `to`, Vorgabe 22:00–07:00): Erinnerungen in dieser Zeit werden an das Ende der Ruhezeit verschoben (auch über Mitternacht), Einstellungen mit Schalter und Von/Bis-Uhrzeit
- [x] Tägliches Briefing aus `settings.notify.briefing` (`on`, `time`, Vorgabe aus): eine Benachrichtigung pro Tag zur gewählten Zeit mit Wochentag/Datum, Terminen des Tages (Anzahl, erste Zeit, erstes Fach), offenen Aufgaben, Überfälligem und nächster Klausur wie `briefingBody`; Text auf 300 Zeichen begrenzt; in den Einstellungen abschaltbar
- [x] Web-Datenformat unverändert: alle neuen Werte liegen in vorhandenen Web-Feldern (`ev.reminders`, `settings.notify.quiet`, `settings.notify.briefing`, `settings.notify.custom`), übrige Felder (u. a. `mensa`, `vorschau`, `nfDev`, unbekannte Felder) bleiben erhalten; keine Felder umbenannt; Cloud-Sync und Web-Gegenprobe über dieselben Felder
- [x] Neu geplant wird bei App-Start, Login, jeder lokalen Änderung, jedem Cloud-Abgleich und nach Neustart; höchstens 80 Alarme gleichzeitig (früheste zuerst)
- [x] Unit-Tests für Erinnerungsregeln (`EventReminderLogicTest`), Web-Felder (`NotifySettingsTest`), Termin-Erinnerungen/feste Erinnerungen/Briefing/Ruhezeit (`ReminderWebRulesTest`); alle 295 Unit-Tests grün
- [x] `versionCode` auf 31 erhöht (CI)
- [ ] Gerätetest: Benachrichtigung auf Android 13+ erlauben und ablehnen (Hinweis + Knopf) sowie auf Android 12 und älter bei ausgeschalteten Benachrichtigungen (Hinweis + Systemeinstellungen), Termin-Erinnerung anlegen (25 Min vorher) und bei geschlossener App erhalten, alle Wiederholungen (einmalig, wöchentlich, gerade/ungerade KW) und an/aus/löschen prüfen, feste Erinnerung einmalig und wöchentlich, Ruhezeit über Mitternacht (Verschieben ans Ende), Tagesbriefing zur gewählten Zeit mit heutigen Terminen/Aufgaben/Überfälligem/Klausur, Aufgabe abhaken (keine Erinnerung mehr), Neustart (Plan wieder gesetzt), Web-Gegenprobe in den Einstellungen; UI wurde nicht visuell geprüft
- [ ] Offen: Web-Push-Dienste (Mensa, Vorschau nächste Woche) haben keine lokale Entsprechung; wiederkehrende feste Erinnerungen werden 30 Tage und das Briefing 8 Tage im Voraus geplant und bei App-Öffnen/Abgleich/Neustart verlängert (ohne Öffnen über längere Zeit laufen sie aus); Knöpfe „Erledigt“/„Notiz schreiben“ auf der Benachrichtigung fehlen; Schnell-Erinnerung bleibt lokal statt in `settings.notify.custom`; keine eigene Abfrage der exakten Wecker-Erlaubnis (ohne sie ungefährer Alarm)

## Später
- Weitere Bildschirme (z. B. Kartenverwaltung), Konflikt-Auflösung in der Oberfläche
- Navigation wie die Web-App: Kurzbefehle/Ziehen der Termine, echtes Ziehen der Rasterkarten per Geste (am Rand Breite, in der Mitte verschieben wie im Web) statt der Dialoge „Karte anpassen“/„Reihenfolge“, Web-Karten-id `todo` in gespeicherten Reihenfolgen (Android führt sie als `tasks`), Rückblick-Fenster, „Woche planen“
- Weitere Lücken aus dem Web-Abgleich (Stundenplan: Rand-Weiterschalten beim Ziehen, Vorlesungsfreie Zeit/Urlaub für alle Module (`settings.breaks` nur in den Einstellungen), Listenansicht (gibt es im Web nicht); Module: Semester-Filter, eigenes Feld für Modulnummer, Dozent/Semester/Status als eigene Modulfelder, eigenes Notenziel je Modul, „Was wäre, wenn …“-Szenario mit erwarteter Note; Lerncoach: Tagesziel in den Einstellungen, „Jetzt dran“-Schnelleinfügen, Datei-Export „Notizen als Markdown“, Themen-Detailansicht; Einstellungen: Schriftgröße/Schriftart, Kategorie-Farben (To-Do/Abgabe/Klausur/Erledigt), „Automatisch nach Tageszeit“, Vorlesungsfreie Zeit/Feiertage, Semesterwechsel, Modul-Arten, Tagesziel, KI-Key, angemeldete Geräte, Diagnose, „Letzte lokale Stände“, „Alle Daten zurücksetzen“, ICS-Import/-Export, Zoom-Regler; Sync-Push und Konfliktanzeige)
