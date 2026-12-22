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

## Schritt 4 – Daten lesen, zusammenführen, schreiben (aktuell)
- [x] `user_data` vollständig in ein Kotlin-Datenmodell abbilden: `events`, `modules` (Farbe, Archiv, Note, ECTS, Themen, Notizen, Wissenslücken, Links), `todos` (To-Do, Abgabe, Klausur), `cards`, `trash`, `settings`; unbekannte Felder bleiben erhalten
- [x] Zusammenführen wie die Web-App: gemeinsamer Stand, Vergleich je Element, Konflikte erkennen und anzeigen statt still überschreiben
- [x] Schreiben mit `updated_at`-Prüfung; bei Konflikt neu lesen und neu zusammenführen
- [x] Lokaler Zwischenspeicher mit eigenem Schlüssel und Format (offline lesbar, reicht Änderungen nach)
- [x] Platzhalterseite: Dokument laden, Änderung an einem Test-To-Do lokal setzen, hochladen, wieder laden
- [x] Unit-Tests für JSON-Abbildung, Merge und Ablauf (inkl. offline, Konflikt, unbekannte Felder)
- [x] `versionCode` auf 4 erhöht
- [ ] Gerätetest mit eigenem Konto: nacheinander laden, lokal ändern, hochladen, wieder laden; danach in der Web-App prüfen, ob das Test-To-Do „Android-Test“ sichtbar ist

## Später
- Stundenplan-Bildschirme, Fächer, echte Datenansichten und Konflikt-Auflösung in der Oberfläche
- Update-Prüfung in der App
