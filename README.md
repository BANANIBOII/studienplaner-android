# Studienplaner (Android)

Native Android-App für den Studienplaner. Sie teilt die Daten mit der Web-App und unterstützt helles und dunkles Design.

## Was die App kann

- **Dashboard**: 12-Spalten-Raster wie die Web-App mit Karten in Spaltenbreite (1–12, Standard 12) in gespeicherter Reihenfolge: „Jetzt“ (nächster Termin), „Termine heute“, „Aufgaben der nächsten Tage“ und über „+ Karte“ weitere Web-Abschnitte („Heute im Stundenplan“ mit Terminen, Aufgaben mit Uhrzeit und Erinnerungen, „Countdown“, „Nächste Frist“, „Lerncoach“, „Klausur-Bereitschaft & Wochenlast“, „Mensa“, „Diese Woche“, „Links“ mit den eigenen Karten als Linkfläche, „Mehr“ mit Klappen für Mensa, Diese Woche und Links) sowie eigene Karten (Titel, Link, Notiz, Farbe; bearbeiten und in den Papierkorb verschieben); alte Reihenfolgen ohne Breiten laufen mit Breite 12 weiter
- **Stundenplan**: Wochen- und Tagesansicht mit Wischen; Tipp auf einen Wochentag öffnet den Tag, Tipp auf den Tageskopf führt zurück zur Woche; „Termine verschieben oder kopieren“ im Stundenplan-Menü: Termin gedrückt halten und auf einen Tag/eine Zeit ziehen, danach wählen zwischen nur diesem Termin, diesem und allen späteren Terminen der Reihe oder Kopieren; Zwei-Finger-Zoom (1,0–2,0, im Gerätestand `geraetStand.zoomY` wie die Web-App) mit Uhrzeiten an der Zeitachse, roter Jetzt-Linie, Räumen und Farben der Termine wie in der Web-App; Einstellungen-Knopf oben mit den Web-Optionen (Samstag und Sonntag, Zeitachse automatisch an Vorlesungen, Abstand der Zeitachse, waagerechte Linien, Modulgrenzen, Höhe, Beginn/Ende, Hintergrund- und Jetzt-Linien-Farbe in `geraetStand` sowie Leisten & Pausen in `settings.planMarks`); To-Dos, Abgaben, Klausuren und Erinnerungen mit Uhrzeit als Blöcke sowie Aufgaben ohne Uhrzeit als Balken über der Woche, Chips in der Tagesansicht und Tageskopf-Tönung mit den Web-Farben und Kennzeichnungen
- **Kalender**: Monats- und Wochenansicht mit den Einträgen je Tag; Termine in der rohen Modulfarbe (ohne Modul `#64748b` in der Tagesliste bzw. Akzentfarbe als Monatspunkt), Aufgaben in den Kategorie-Farben, erledigt in Grün, „entfällt“ wie im Web; Ein-/Ausklappen auf eine Woche mit Pfeilen/Wischen (`geraetStand.cal.fold`, geteilt mit der Web-App)
- **Lerncoach**: wie die Web-App mit den Tabs Üben/Themen/Statistik – Coach-Karte („Was mache ich heute?“, Ø-Bereitschaft, Lernbalken, Fokus/Lernplan, freie Lücke/Einplanen, „Heute geplant“/Gelernt, „Heute üben“ nach Fach mit Sicher/Wackelig/Üben/Später, Details mit Lern-Prompt und Wissenslücken), Modulraster nach Art mit Untermodulen und „Alle Protokolle & Suche ›“, Lernbalken-Statistik; darunter unverändert fällige Karten abfragen („Gewusst“ 3/7/21 Tage, „Nochmal“ 1 Tag); Modul-Detail mit Coach-Karte, „Lernstand der Themen“, NotebookLM (Link, Prompt, Lernstand-Übergabe, Themen einfügen, Markdown in die Zwischenablage, Lernplan); Tagesziel-Regler in den Einstellungen und Datei-Export fehlen noch
- **Module**: Noten, ECTS, Themen, Notizen, Wissenslücken und Links; Suche (Name, Dozent, Kürzel, Thema, Notiz), Filter nach Art und Status („Offene Leistungen“, „Benotet“) mit „Zurücksetzen“ und Notenziel (`settings.gradeGoal`) mit Anzeige, was noch nötig ist
- **Kopf und Reiter**: obere Leiste mit Titel, Untertitel, Suche, Rückgängig/Wiederholen und Profilknopf wie in der Web-App (Menü: Einstellungen, Layout bearbeiten/beenden, Leiste wechseln, Schnellmenü, Abmelden); untere Leiste mit den Reitern Dashboard, Stundenplan, Kalender und Lerncoach; „Leiste wechseln“ zeigt auf Wunsch die linke Seitenleiste statt Kopf- und unterer Leiste (`geraetStand.navSide`), „Layout bearbeiten“ öffnet die Leiste mit „Reihenfolge“ (alle Dashboard-Karten sortieren), „+ Karte“, „Zurücksetzen“ und „Fertig“; Tipp auf eine Karte im Bearbeiten-Modus öffnet „Karte anpassen“ (Breite in Spalten), gespeichert in `geraetStand.dashOrder` und `geraetStand.layouts.dash` wie im Web, seitliches Wischen auf der Kopfzeile wechselt den Reiter, auf der unteren Leiste wird der Reiter unter dem Finger hervorgehoben und beim Loslassen geöffnet, Tipp auf den aktiven Reiter scrollt bzw. schaltet wie im Web (Stundenplan: Tag → heute → Woche), langer Tipp auf einen Reiter öffnet das Schnellmenü (Neuer Termin, Neuer Eintrag, Schnell-Erinnerung, Suchen); globale Suche über Module, Mitschriften, Themen, To-Dos, Termine, Karten und Einstellungen, Rückgängig/Wiederholen für Daten- und Layout-Änderungen (20 Schritte); Zurück-Geste und Zurück-Taste gehen schrittweise zurück
- **KI-Chat**: Chat mit dem Assistenten über die Supabase-Funktion `ki-chat`; der Verlauf liegt in `ki_chat` und wird mit der Web-App geteilt
- **Mensa**: Speiseplan der Woche über die Supabase-Funktion `mensa`, mit Preisen, Kennzeichnungen und Allergenen; die zuletzt geladene Woche bleibt offline lesbar; auf dem Dashboard als eigene Karte mit Tagesnavigation, Filter „Nur ohne Fleisch“, Website-Link und Neu laden
- **Aufgaben und Termine**: anlegen, bearbeiten, als entfallen markieren, Ausfall-Zeitraum je Vorlesung (Von/Bis, optional Ersatztermin) eintragen und zurücknehmen, abhaken und löschen
- **Papierkorb**: Gelöschtes wiederherstellen oder endgültig löschen
- **Erinnerungen**: lokale Benachrichtigungen für Termine und Aufgaben, Modul-Erinnerungen und Fristen am Morgen mit den Einstellungen der Web-App
- **Entfällt**: Termine als ausgefallen markieren; sie erscheinen wie im Web durchgestrichen und werden mit der Web-App geteilt
- **Einstellungen** (über den Profilknopf oben rechts): Suche über alle Bereiche; Hell/Dunkel/System; Design-Auswahl der Web-App („Glas“, „Material 3“, „Papier“, „Expressiv“) mit den 15 Vorlagen, eigenen Vorlagen und Farbwahl je Modus (Akzent, Hintergrund, Karte, Text, rote Linie) wie im Web (`look`, `colors`, nur auf diesem Gerät)
- **Sicherung**: Backup als JSON über den Android-Dateidialog speichern und mit Rückfrage wiederherstellen (Teile: Stundenplan/Module/Aufgaben/Karten, Design, Einstellungen), dazu eine vollständige Kopie; Format `studienplaner-backup` der Web-App, danach Abgleich über `user_data`
- **Updates**: Die App sucht und installiert neue Versionen.

## Daten mit der Web-App

Die App nutzt dasselbe Konto wie die Web-App. Änderungen werden mit den Daten der Web-App zusammengeführt und über die gemeinsame Cloud gespeichert. Ohne Verbindung bleiben die zuletzt geladenen Daten und lokale Änderungen auf dem Gerät erhalten und werden später abgeglichen.

## Download

Die aktuelle APK liegt im öffentlichen Update-Repo:

https://github.com/BANANIBOII/studienplaner-updates/raw/main/studienplaner.apk

## Updates

Beim Start und höchstens einmal pro Tag prüft die App `version.json` im Update-Repo. Ist eine höhere Version verfügbar, lädt sie die neue APK, prüft ihre Prüfsumme und öffnet die Android-Installation. In den Einstellungen lässt sich die Suche auch von Hand starten.
