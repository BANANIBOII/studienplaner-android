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
- [x] Update-Prüfung in der App (eigener späterer Schritt)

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

## Schritt 7 – Bearbeiten, erster Teil (aktuell)
- [x] To-Do in „Heute“ abhaken und wieder öffnen; Änderung steht sofort lokal und wird dann hochgeladen
- [x] Neuen Termin anlegen: Fachtag, Uhrzeit von/bis, Raum, Fach aus der Modulliste, kurze Notiz; erscheint im Wochenraster und in „Heute“
- [x] Bestehenden Termin antippen und dieselben Felder ändern; übrige Felder bleiben erhalten, kein Löschen
- [x] Kein Modul-Editor, keine Noten, keine Dateien
- [x] Upload mit bestehendem Merge und `updated_at`; lokale Änderungen gehen bei gleichzeitigem Abgleich nicht verloren
- [x] Bei Upload-Fehler bleibt die Änderung lokal mit Hinweis „Nicht hochgeladen, wird erneut versucht“ und Knopf „Erneut senden“
- [x] Unit-Tests für Bearbeiten, Terminformular und Abgleich (`EventEditLogicTest`, `UserDataEditsTest`, `UserDataRepositoryTest`, `TodayLogicTest`)
- [x] `versionCode` auf 8 erhöht (CI)
- [ ] Gerätetest: To-Do abhaken und wieder öffnen, Termin anlegen und in Woche/Heute sehen, Termin antippen und ändern, Flugmodus (Hinweis + „Erneut senden“), danach in der Web-App prüfen, ob Änderungen ankommen

## Später
- Weitere Bildschirme (z. B. Karten), Bearbeiten von Terminen und Modulen, KI-Chat, Mensa, Konflikt-Auflösung in der Oberfläche
- Update-Prüfung in der App
