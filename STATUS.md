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

## Schritt 3 – Signierte APK (aktuell)
- [x] Signierschlüssel (PKCS12, RSA 4096, 30 Jahre) erzeugt, nur als Secrets im privaten App-Repo hinterlegt
- [x] Öffentliches Update-Repo `BANANIBOII/studienplaner-updates` mit `README.md`, `studienplaner.apk`, `version.json`
- [x] Deploy-Key mit Schreibrecht nur für das Update-Repo
- [x] CI: Unit-Tests, signierte Release-APK, Signatur-, versionCode- und SHA-256-Prüfung, Veröffentlichung im Update-Repo, versionCode-Rückschreiben mit `[skip ci]`
- [ ] Update-Prüfung in der App (eigener späterer Schritt)

## Später
- Stundenplan-Bildschirme, Fächer, Daten und Synchronisation
- Update-Prüfung in der App
