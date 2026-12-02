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

## Folgen für den Kalender (Beschluss 02.12.2026)

- Zeitpunkt, Dauer und fortlaufender Zeitraum sind getrennte Konzepte. Eine Dauer braucht keine genaue Start- und
  Enduhrzeit ("Drehschwindel, ungefähr eine Stunde"), sie bleibt optional und steht nur in passenden Bausteinen.
- Ein einzelnes Event wird seinem dokumentierten Kalendertag zugeordnet (`occurredAt`). Seine Dauer erzeugt **keine**
  zusätzlichen Kalendertage und keine zusätzlichen dokumentierten Trackable-Tage. Die frühere Regel "Events mit geschätzter
  Dauer erscheinen an allen berührten Tagen" ist überholt und aus `PROJECT_VISION.md` und `DATA_MODEL.md` entfernt.
- Fortlaufende Zustände (Menstruation) nutzen eine eigene Zeitraumlogik mit automatisch angenommenen und bewusst
  bestätigten Tages-Einträgen. Sie ist noch nicht spezifiziert und nicht zur Umsetzung freigegeben.
- Die Kalenderlogik selbst ist nicht implementiert.
- Schlaf wird aus Schlafbeginn und Aufwachzeit (`DateTime`) berechnet und im Kalender dem Aufwachdatum zugeordnet.

## Validierung im Repository

`EventRepository` prüft vor dem Speichern jedes Events `valuesJson` gegen `fieldsJson` seiner Definition
(`EventValuesValidator.requireValid`). Das gilt für `saveEventsFromQuickNote`, `saveDirectEvent` und `saveEventDrafts`.

- Blutdruck nur mit einem Wert, eine Dosierung als Zahl ohne Einheit, unbekannte Feld-IDs, falsche Wertarten und das alte
  nicht typisierte Format werden abgelehnt (`InvalidEventValuesException` mit den Feldern und Gründen).
- Ein Event ohne beantwortete Felder (`{}`) ist gültig. Pflichtfelder gelten erst, sobald der Baustein benutzt wird.
- Die Prüfung läuft innerhalb der Transaktion: Ein ungültiges Event in einer Liste verhindert das Speichern aller.
- `EventValuesValidator.validate` arbeitet mit den JSON-Texten und ist für das spätere **Bearbeiten** vorhandener Events gedacht.
