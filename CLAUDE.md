# HealthApp

Android-App (Kotlin, Jetpack Compose), perspektivisch Kotlin Multiplatform.
Produktvision und Entscheidungen: `docs/PROJECT_VISION.md` (maßgeblich bei Konflikten, insbesondere Abschnitt 17).

## Module
- `:app` – Android-App: Oberfläche (Compose), Navigation, `MainActivity`. Bleibt `com.android.application`.
- `:shared` – Kotlin Multiplatform: Room-Datenbank, Datenmodelle, später Repositories und Fachlogik.
  Ziele: Android, `iosArm64`, `iosSimulatorArm64`. Keine Oberfläche.
  - `commonMain` muss plattformneutral bleiben (Datum/Zeit: `kotlin.time.Instant` und `kotlinx-datetime`).
  - Plattformspezifisch ist nur der Datenbank-Builder (`androidMain`, `iosMain`).
- Alter Code in `:app` (`data/model`, `data/enums`, Kalender) ist noch nicht migriert und wird
  im Zug des neuen Datenmodells abgelöst.
- iOS-Build auf diesem Mac: `export DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer`,
  solange `xcode-select` auf die Command Line Tools zeigt.
- Room bleibt bei 2.8.x (stabil). Room 3 ist noch Alpha und wird später geprüft.
- DataStore Preferences (UI-Einstellungen, z. B. zuletzt gewählte Einheit) steht auf 1.2.1. 1.3.x braucht einen neueren Kotlin-Compiler als 2.2.10 und ist nicht lesbar. Beim Kotlin-Update neu prüfen.

## Fachliche Leitplanken
- Kein Diagnosewerkzeug. Keine Kausalbehauptungen, medizinisch vorsichtige Sprache.
- "Trackable" nicht als "Krankheit" bezeichnen oder modellieren (UI-Begriff noch offen).
- Erfassen vor Einordnen: Die Schnellerfassung darf nie an fehlenden Angaben scheitern.
  Der Originaltext einer QuickNote bleibt bei der Bearbeitung erhalten (im Freitextfeld vorbelegt), bis die
  Nutzerin ihn aktiv ändert oder löscht.
- Erinnerungen und Hinweise ohne Druck und ohne Schuldzuweisung.
- Barrierefreiheit ist Produktziel: große Touchflächen, eindeutige Beschriftung,
  `contentDescription` für jedes Symbol.

## Domänenmodell (Kurzfassung)
- QuickNote: Freitext (nur `trim()`, Originalformulierung bleibt) + Eingabezeitpunkt. Nur ein Zustand (offen).
  Darf mehrere Beschwerden enthalten. Bleibt, bis die Zuordnung ausdrücklich abgeschlossen ist, und wird
  erst nach erfolgreicher Umwandlung in ein oder mehrere Events gelöscht (eine Transaktion).
- EventDefinition: Katalogeintrag mit Name, Eventtyp (Enum, 9 Werte) und Felddefinitionen (JSON).
  Felder gehören zur Definition, nicht zum Trackable. TermAssignment lernt "Text → Definition".
- Event: Instanz einer Definition; Werte als JSON (Feld-ID → Wert); gehört immer zu mindestens
  einem Trackable (Fallback: "Sonstiges", Systemeintrag mit fester ID, nicht löschbar, wird erst bei
  Bedarf angelegt, auch zusammen mit anderen Trackables wählbar); Ereigniszeitpunkt getrennt
  vom Erfassungszeitpunkt (`recordedAt` = Eingabezeitpunkt der QuickNote); eine Dauer gibt es nur als `Duration`-Feld im `valuesJson` eines Bausteins, der sie braucht (nie als Spalte, nie automatisch auf Trackables übertragen, siehe `docs/PLAN_DURATION_FIELD.md`); `note` = Freitext des Freitext-Events (Typ `GENERAL`); bei QuickNotes zunächst deren Text, frei änderbar.
- Zeit: Zeitpunkt (`occurredAt`), Dauer (optionales `Duration`-Feld, ungefähr, ohne Start/Ende) und fortlaufender Zeitraum (z. B. Menstruation, eigene Zeitraumlogik) sind getrennte Konzepte.
  Ein Event gehört zu seinem Kalendertag, eine Dauer erzeugt keine zusätzlichen Tage oder dokumentierten Trackable-Tage.
- Trackable: gruppiert Events (Tagebuch), hat keine Felder. Archivieren statt löschen.
  Es besitzt zusätzlich eine konfigurierbare Erfassungsmaske aus Bausteinen (Baustein = EventDefinition,
  Reihenfolge einstellbar). Die Konfiguration bestimmt, was erfasst werden kann, nicht was erfasst werden muss.
  Ein Speichern kann mehrere Events erzeugen (eine Transaktion); nicht ausgefüllte Bausteine erzeugen keine Events.
  Details: `docs/DATA_MODEL.md`, Abschnitt 3a.
- Vollständiges Datenmodell und Umsetzungsstufen: `docs/DATA_MODEL.md`. Feldarten, Einheiten und Katalog der Eventbausteine: `docs/EVENT_BLOCK_CATALOG.md`.
- Day: berechnete Zusammenfassung für den Kalender, keine eigene Tabelle
  (außer bewusst anders entschieden).
- Vorschlagskatalog = die EventDefinitions: deutsche Begriffe, vom Nutzer pflegbar und ausblendbar.

## Technische Regeln
- Lokal-first (Room). Keine Netzwerk-Bibliotheken ohne vorherige Absprache.
- Neuer Code für Daten und Fachlogik soll KMP-tauglich sein
  (kein `java.time`, keine Android-Klassen im Datenmodell).
- Keine Lambdas oder UI-Typen in serialisierbaren Modellen.
- Stabile IDs (UUID) und Änderungszeitstempel für späteren Sync.
- `valuesJson` wird beim Speichern gegen die Eventdefinition validiert (`EventValuesValidator`).
- Datenbank-Migrationen: Bis zur ersten Veröffentlichung bzw. zum ersten echten Datenbestand gibt es keine
  (bei Schemaänderung App auf dem Testgerät neu installieren). Ab dann braucht jede Schemaänderung eine Migration mit Test.
- Texte nicht fest im Code, sondern vorbereitet für Mehrsprachigkeit.

## Arbeitsweise
- Vor jeder Implementierung: Vorschlag erklären, Nutzerin prüft und versteht, dann umsetzen.
- Nichts löschen, committen oder pushen ohne ausdrückliche Freigabe.
  Freigabe liegt vor: Der alte Kalender-Code darf gelöscht werden, sobald der neue steht.
- Dependency-, Gradle- und Architekturänderungen vorher besprechen.

## Vorgemerkt
- Medikamenten-Einnahmetage-Statistik pro Trackable (siehe Vision, Abschnitt 17).
- Offene Entscheidungen zu QuickNote und Vorschlägen (Sortierung, Verknüpfung QuickNote ↔ Definitionen,
  mehrere Events aus einer QuickNote, endgültiger Name von "Sonstiges"): `docs/DATA_MODEL.md`, Abschnitt 8.
