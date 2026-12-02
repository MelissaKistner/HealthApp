# Umstellung der Dauer: von `Event.durationMinutes` auf `DurationField`

Stand: 02.12.2026. **Durchgeführt** (Datenbank-Version 8). Dieses Dokument hält die Beschlüsse und den Umfang fest.

## Beschlüsse

- Die Dauer einer **konkreten Beobachtung** steht ausschließlich als `DurationValue` (ganze Minuten) im `valuesJson`
  des Events. Die Spalte `EventEntity.durationMinutes` gibt es nicht mehr.
- Dauerfelder werden **sparsam** eingesetzt. Ein Baustein bekommt nur dann eines, wenn die Dauer für seinen
  Dokumentationszweck sinnvoll ist (Schwindel: ja, Blutdruck, Medikament, Notiz: nein). Zusätzliche Angaben gehören in die Anmerkung.
- Eingabe und Anzeige in der Oberfläche: **Stunden und Minuten**. Intern wird numerisch in Minuten gespeichert.
- **Kein Mechanismus**, der aus beliebigen Definitionen eine allgemeine "Eventdauer" ableitet. Das Kennzeichen
  `isEventDuration` aus dem ersten Entwurf wurde bewusst **nicht** eingeführt.
- **Keine Ableitung auf Trackable-Ebene:** Die Dauer eines Events wird nie automatisch zur Gesamtdauer eines Trackables
  oder eines Krankheitsbildes. Die Dauer von Kopfschmerzen ist nicht zwingend die Dauer einer Migräneattacke.
  Ein Trackable kann später festlegen, welcher Baustein für eine Auswertung relevant ist. Das ist eine eigene Entscheidung.
- **Menstruation** ist davon getrennt: Ein Blutungszeitraum umfasst mehrere Kalendertage (Tages-Events) und ist keine
  Eventdauer in Minuten.
- Das Dauerfeld für die Definition "Notiz" aus dem ersten Entwurf entfällt: Eine Notiz hat keine Dauer.

## Was geändert wurde

| Stelle | Änderung |
|---|---|
| `EventEntity` | Spalte `durationMinutes` entfernt |
| `HealthDatabase` | Version 7 auf 8 (`schemas/.../8.json`) |
| `EventDraft` | Feld `durationMinutes` entfernt |
| `EventRepository.createEvent` | schreibt keine Dauer mehr, **prüft `valuesJson` verbindlich** (siehe unten) |
| Tests | `durationMinutes` aus drei Testdateien entfernt, der Test mit 120 Minuten prüft jetzt den `DurationValue` |

**Keine Migration:** Es gibt keine echten Daten, die App ist unveröffentlicht. Nach `CLAUDE.md` gibt es bis zur ersten
Veröffentlichung keine Migrationen. Auf Testgeräten muss die App neu installiert werden (Datenbank-Version 7 auf 8).

## Folgen für den Kalender

- Der neue Kalender liest keine Spalte. Ein Event erscheint **am Starttag** (`occurredAt`).
- Das **Anzeigen an allen berührten Tagen** (bisher über `durationMinutes`) entfällt vorerst. Es gibt keinen allgemeinen
  Mechanismus mehr, der dafür die Dauer aus beliebigen Definitionen holt.
- **Zu klären:** `PROJECT_VISION.md` (Zeilen 450 und 486) und `DATA_MODEL.md` Abschnitt 6 beschreiben noch "Events mit
  geschätzter Dauer erscheinen im Kalender an allen berührten Tagen". Das ist jetzt nicht mehr so beschlossen. Die Vision ist
  maßgeblich bei Konflikten, deshalb wurde sie **nicht** eigenmächtig geändert.
- Schlaf wird aus Schlafbeginn und Aufwachzeit (`DateTime`) berechnet und im Kalender dem Aufwachdatum zugeordnet.

## Validierung im Repository

`EventRepository` prüft vor dem Speichern jedes Events `valuesJson` gegen `fieldsJson` seiner Definition
(`EventValuesValidator.requireValid`). Das gilt für `saveEventsFromQuickNote`, `saveDirectEvent` und `saveEventDrafts`.

- Blutdruck nur mit einem Wert, eine Dosierung als Zahl ohne Einheit, unbekannte Feld-IDs, falsche Wertarten und das alte
  nicht typisierte Format werden abgelehnt (`InvalidEventValuesException` mit den Feldern und Gründen).
- Ein Event ohne beantwortete Felder (`{}`) ist gültig. Pflichtfelder gelten erst, sobald der Baustein benutzt wird.
- Die Prüfung läuft innerhalb der Transaktion: Ein ungültiges Event in einer Liste verhindert das Speichern aller.
- `EventValuesValidator.validate` arbeitet mit den JSON-Texten und ist für das spätere **Bearbeiten** vorhandener Events gedacht.
