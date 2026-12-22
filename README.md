# Studienplaner (Android)

Native Android-App für den Studienplaner. Sie teilt die Daten mit der Web-App und unterstützt helles und dunkles Design.

## Was die App kann

- **Heute**: Termine und Aufgaben des Tages, nächster Termin, fällige Aufgaben
- **Woche**: Wochen- und Tagesansicht („Woche“/„Tag“) mit Wischen, Höhe der Stunden einstellbar („Kompakt“/„Normal“/„Groß“, geräteweise gespeichert), Raster mit Terminen, Uhrzeiten an der Zeitachse, roter Jetzt-Linie, Räumen und Farben
- **Kalender**: Monatsansicht mit den Einträgen je Tag
- **Module**: Noten, ECTS, Themen, Notizen, Wissenslücken und Links; Suche (Name, Dozent, Kürzel, Thema, Notiz), Filter nach Art und Status („Offene Leistungen“, „Benotet“) mit „Zurücksetzen“ und Notenziel (`settings.gradeGoal`) mit Anzeige, was noch nötig ist
- **Lerncoach**: fällige Karten abfragen und wiederholen (Frage, Antwort, „Gewusst“/„Nochmal“ mit Warteschlange), Themen je Modul mit Fortschritt, offene Wissenslücken sowie Statistik mit Wiederholungen, Trefferquote und 14-Tage-Verlauf
- **KI-Chat**: Chat mit dem Assistenten über die Supabase-Funktion `ki-chat`; der Verlauf liegt in `ki_chat` und wird mit der Web-App geteilt
- **Mensa**: Speiseplan der Woche über die Supabase-Funktion `mensa`, mit Preisen, Kennzeichnungen und Allergenen; die zuletzt geladene Woche bleibt offline lesbar
- **Aufgaben und Termine**: anlegen, bearbeiten, als entfallen markieren, Ausfall-Zeitraum je Vorlesung (Von/Bis, optional Ersatztermin) eintragen und zurücknehmen, abhaken und löschen
- **Papierkorb**: Gelöschtes wiederherstellen oder endgültig löschen
- **Erinnerungen**: lokale Benachrichtigungen für Termine und Aufgaben, Modul-Erinnerungen und Fristen am Morgen mit den Einstellungen der Web-App
- **Entfällt**: Termine als ausgefallen markieren; sie erscheinen wie im Web durchgestrichen und werden mit der Web-App geteilt
- **Einstellungen**: Suche über alle Bereiche; Hell/Dunkel/System; Design-Auswahl der Web-App („Glas“, „Material 3“, „Papier“, „Expressiv“) mit den 15 Vorlagen, eigenen Vorlagen und Farbwahl je Modus (Akzent, Hintergrund, Karte, Text, rote Linie) wie im Web (`look`, `colors`, nur auf diesem Gerät)
- **Sicherung**: Backup als JSON über den Android-Dateidialog speichern und mit Rückfrage wiederherstellen (Teile: Stundenplan/Module/Aufgaben/Karten, Design, Einstellungen), dazu eine vollständige Kopie; Format `studienplaner-backup` der Web-App, danach Abgleich über `user_data`
- **Updates**: Die App sucht und installiert neue Versionen.

## Daten mit der Web-App

Die App nutzt dasselbe Konto wie die Web-App. Änderungen werden mit den Daten der Web-App zusammengeführt und über die gemeinsame Cloud gespeichert. Ohne Verbindung bleiben die zuletzt geladenen Daten und lokale Änderungen auf dem Gerät erhalten und werden später abgeglichen.

## Download

Die aktuelle APK liegt im öffentlichen Update-Repo:

https://github.com/BANANIBOII/studienplaner-updates/raw/main/studienplaner.apk

## Updates

Beim Start und höchstens einmal pro Tag prüft die App `version.json` im Update-Repo. Ist eine höhere Version verfügbar, lädt sie die neue APK, prüft ihre Prüfsumme und öffnet die Android-Installation. In den Einstellungen lässt sich die Suche auch von Hand starten.
