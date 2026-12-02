# HealthApp – Datenmodell (Entwurf für Version 1)

Stand: 11.11.2026 (Datenbank-Version 6). Ergänzt `docs/PROJECT_VISION.md` (Abschnitt 17). Bei Widersprüchen gilt dieses Dokument für das Datenmodell.

## 1. Leitgedanken

- **Jede Person passt die App an die eigene Gesundheitssituation an.** Der Weg dahin: eigene *Eventdefinitionen* mit eigenen Feldern, gruppiert in eigenen *Trackables*. Vorgegebene Definitionen und Vorlagen sind nur ein Start-Set und immer änderbar.
- **Datengetrieben statt Unterklassen.** "Blutdruck" und "Kopfschmerzen" unterscheiden sich in ihren Feldern, nicht im Verhalten. Neue Messungen sind neue Daten, kein neuer Code.
- **Events und Trackables sind eigenständig.** Felder gehören zur Eventdefinition. Ein Trackable ist eine Gruppierung bzw. ein Tagebuch ohne eigene Felder. Es legt aber fest, welche Bausteine (Definitionen) seine Erfassungsmaske anbietet (Abschnitt 3a).
- **Definition und Wert sind getrennt.** Definitionen beschreiben, welche Felder es gibt. Werte stehen im Event.
- **Alles optional.** Fehlt ein Wert, ist das Feld nicht erfasst. Die Schnellerfassung braucht keine Felder.
- **Ausblenden statt löschen.** Trackables, Definitionen und Begriffe werden archiviert. Die Daten bleiben abrufbar.
- **KMP-taugliche Typen.** `String`, `Long`, `Double`, `kotlin.time.Instant`. Keine Plattformklassen in `commonMain`.

## 2. Eventtypen

Fester `enum` im Code, weil Auswertungen daran hängen (z. B. Medikamenten-Einnahmetage).
Die Namen werden in der Datenbank als Text gespeichert und dürfen später nicht umbenannt werden. Anzeigetexte stehen nicht im Enum, sondern in der Oberfläche (Mehrsprachigkeit).

| Enum-Wert | Bedeutung |
|---|---|
| `SYMPTOM` | Beschwerde/Symptom |
| `MEDICATION` | Medikamenteneinnahme |
| `OBSERVATION` | Beobachtung/Veränderung |
| `EXPOSURE` | Exposition (neutraler möglicher Einflussfaktor) |
| `MEASUREMENT` | Messwert |
| `BODILY_PROCESS` | Körperlicher Vorgang (z. B. Menstruation) |
| `ACTIVITY` | Aktivität/Belastung |
| `SLEEP_RECOVERY` | Schlaf/Erholung |
| `GENERAL` | Allgemeiner, nicht weiter spezifizierter Eintrag |

## 3. Tabellen

| Tabelle | Spalten | Hinweis |
|---|---|---|
| `QuickNote` (vorhanden) | `id`, `text`, `enteredAt`, `updatedAt` | Freie, schnelle Texteingabe, auch mit mehreren Beschwerden. Der Text wird nur mit `trim()` gekürzt. Wird erst nach bestätigter, erfolgreicher Umwandlung gelöscht. |
| `EventDefinition` | `id`, `name`, `eventType`, `fieldsJson`, `isPredefined`, `archivedAt?`, `updatedAt` | Der Katalog. Liefert Typ und Felder. |
| `TermAssignment` | `term` (normalisiert), `definitionId`, `useCount`, `lastUsedAt` | Primärschlüssel (`term`, `definitionId`). Lernt "Text → Definition". |
| `Event` | `id`, `definitionId`, `occurredAt`, `recordedAt`, `note?`, `valuesJson`, `updatedAt` | Ein erfasstes Ereignis. Eine Dauer gibt es nur als `Duration`-Feld im `valuesJson`, wo ein Baustein sie braucht. `note` ist ein freier Text. Beim Freitext-Event (Typ `GENERAL`) enthält es den Text der Nutzerin, bei einer QuickNote zunächst deren Originaltext, danach frei änderbar. Strukturierte Events (Schmerz, Medikament) lassen `note` normalerweise leer. |
| `Trackable` | `id`, `name`, `isSystem`, `archivedAt?`, `updatedAt` | "Sonstiges" hat `isSystem = true`, ist nicht archivierbar und nicht löschbar. |
| `EventTrackable` | `eventId`, `trackableId` | Verknüpfung (n:m). Primärschlüssel (`eventId`, `trackableId`). |

Regeln, die der Code prüft (nicht die Datenbank):
- Ein Event gehört immer zu mindestens einem Trackable (Fallback "Sonstiges").
- Die Umwandlung QuickNote → Event läuft in einer Transaktion: Definition bestimmen, Event anlegen, Trackables verknüpfen, Zuordnung lernen, QuickNote löschen.
- Eine QuickNote bleibt erhalten, bis die Nutzerin die Zuordnung ausdrücklich abschließt. Sie wird erst gelöscht, wenn die Umwandlung erfolgreich abgeschlossen ist. Bei Fehler oder Abbruch bleibt sie erhalten.
- Aus einer QuickNote können mehrere Events entstehen (z. B. "Komischer Schwindel, Ausschlag und Herzrasen"). Jedes Event bekommt eine eigene ID und eine eigene Definition. Der QuickNote-Text wird in der Erfassungsmaske im Freitextfeld vorbelegt. Maßgeblich ist der endgültige Text der Nutzerin (siehe Abschnitt 3a).
- `recordedAt` übernimmt `QuickNote.enteredAt`. Den Zeitpunkt der Umwandlung trägt `updatedAt`.
- **"Sonstiges"** ist ein eigenständiges System-Trackable mit fester, nie zu ändernder ID (`SystemTrackableIds.OTHER`, `00000000-0000-0000-0000-000000000001`). Es wird erst angelegt, wenn es gebraucht wird (per Suche nach der ID, nicht beim Anlegen der Datenbank). Eine leere Trackable-Liste bedeutet nur im bewusst abgeschlossenen Zuordnungsprozess "Sonstiges". Es darf auch zusammen mit anderen Trackables gewählt werden (z. B. "Migräne" und "Sonstiges"). Die Anlage muss sowohl bei leerer Liste als auch bei enthaltener `OTHER`-ID sichergestellt werden. Der Anzeigename "Sonstiges" ist ein Arbeitstitel und noch nicht endgültig.

## 3a. Erfassungsmaske eines Trackables (Beschluss 27.11.2026, noch nicht umgesetzt)

Ein Trackable ist zugleich eine individuell konfigurierbare Erfassungsoberfläche. Vorgefertigte Vorlagen (z. B. Migräne, Menstruation, Allergien, Schlaf) bringen sinnvolle Bausteine mit und sind sofort verwendbar. Die Nutzerin kann Bausteine hinzufügen, entfernen und in der Reihenfolge ändern.

**Beschlossen:**
- **Ein Baustein ist genau eine EventDefinition.** Keine zusätzliche Abstraktionsebene.
- **Tabelle `trackable_blocks`** (Entity `TrackableBlockEntity`, DB-Version 7, DAO vorhanden): `trackableId`, `definitionId`, `position`, `updatedAt`. Primärschlüssel (`trackableId`, `definitionId`). Fremdschlüssel: Trackable `CASCADE`, Definition `RESTRICT`. `position` ist bewusst nicht eindeutig. Baustein hinzufügen/entfernen heißt Zeile anlegen/löschen. Bereits gespeicherte Events bleiben dabei unverändert, weil sie nur an der Definition hängen. Bis zur Umsetzung gibt es keine Entity und keine Migration.
- **Vorlagen liegen im Code** und legen beim Anlegen eines Trackables die Bausteine an. Die Definitionen werden **je Trackable kopiert**, nicht geteilt. So bleibt jedes Trackable unabhängig anpassbar (z. B. andere Skala). Auswertungen über alle Schmerzwerte trackable-übergreifend sind nicht vorgesehen. Wichtig sind zeitliche Überschneidungen zwischen Trackables.
- **Medikamente:** Es gibt eine allgemeine Medikament-Definition (Typ `MEDICATION`). Der Medikamentenname ist ein Wert (Feldart `Terms`), nicht eine eigene Definition. Dosierung und Wirkung sind weitere Felder. Die Medikamenten-Statistik hängt am Typ `MEDICATION`, nicht an der einzelnen Definition.
- **Freitext/Notiz** ist kein konfigurierbarer Baustein, sondern ein fester Teil jeder Maske (unten, nicht entfernbar). Bei vorhandenem Text entsteht ein eigenes Freitext-Event (`GENERAL`, Text in `note`). Der Text wird nicht in andere Events kopiert. Die dafür nötige System-Definition (`SystemEventDefinitionIds.FREE_TEXT`) wird erst bei Bedarf angelegt (analog zu "Sonstiges"). Ihr Name und Anzeigename ist "Notiz" (Einzahl, Beschluss 30.11.2026).
- **Alles optional.** Die Konfiguration bestimmt, was erfasst werden kann, nicht was erfasst werden muss. Nicht ausgefüllte Bausteine erzeugen keine Events. Eine reine Notiz reicht zum Speichern.
- **Ein Speichern, mehrere Events, eine Transaktion.** Geplant: `saveEventDrafts(drafts, sourceQuickNoteId?)`. Eine QuickNote wird zuletzt gelöscht, erst nach erfolgreichem Speichern aller Events.
- **QuickNote → Maske:** Die Nutzerin wählt ein Trackable, dessen Maske öffnet sich, der QuickNote-Text ist im Freitextfeld vorbelegt. Sie darf ihn ändern, ergänzen oder entfernen und weitere Bausteine ausfüllen. Der endgültige Text ist maßgeblich. Die QuickNote gilt auch dann als verarbeitet, wenn der Originaltext entfernt wurde.
- **Zeitpunkt:** Ein Zeitpunkt für den ganzen Erfassungsvorgang, nicht je Baustein. `occurredAt` ist vorbelegt und einmal änderbar. Bei einer QuickNote ist `recordedAt` deren Eingabezeitpunkt, auch für in der Maske ergänzte Events. Den tatsächlichen Speicherzeitpunkt trägt `updatedAt`. Wird später ein eigener Zeitpunkt je Baustein nötig, wird neu entschieden.
- **Bausteine stammen nur vom geöffneten Trackable.** Weitere gewählte Trackables ergänzen nur die Zuordnung (`EventTrackable`), ohne deren Eingabefelder zu öffnen. Eingaben dürfen beim Ändern der Auswahl nicht verloren gehen.
- **Mehrfachzuordnung in der Oberfläche:** aufklappbarer Bereich mit Chevron, alle Trackables als auswählbare Pillen. Das geöffnete Trackable ist vorausgewählt, aber abwählbar. Die Auswahl bleibt beim Zuklappen erhalten.
- **Dokumentierte Trackable-Tage:** Ein Kalendertag mit mindestens einem bewusst einem Trackable zugeordneten Event gilt als dokumentierter Tag dieses Trackables (z. B. "Migränetag"). Pflichtangaben gibt es nicht. Ein dokumentierter Tag ist nicht dasselbe wie eine einzelne Attacke. Auswertungen betrachten zeitliche Überschneidungen. Zusammenhänge werden nie als Kausalität dargestellt.

**Noch offen:** Namen und Aufbau der Vorlagen, Umgang mit `sourceQuickNoteId` in `EventDraft`, Bereitstellung der Freitext-Definition, Verhalten beim Ändern einer Definition, die in mehreren Kopien existiert, Kennzeichnung von Schmerzmedikamenten (siehe Abschnitt 8).

## 4. Zuordnung von Begriffen (QuickNote → Definition)

**Originaltext und Suchtext sind getrennt.** Gespeichert wird der Text nur mit `trim()` (führende und abschließende Leerzeichen entfernt). Groß-/Kleinschreibung und Formulierung bleiben erhalten, leere Eingaben werden nicht gespeichert. Nur für die Suche wird der Text normalisiert (Kleinschreibung, Leerzeichen bereinigt). Die Normalisierung verändert den gespeicherten Text nie.

Der normalisierte Text wird in `TermAssignment` gesucht:

- **Eindeutig** (genau eine Definition): wird als Vorschlag angeboten, inklusive Typ und Feldern. Er wird nicht ungefragt übernommen.
- **Mehrdeutig** (mehrere): Auswahl anbieten, nichts erzwingen. Nie automatisch zuordnen.
- **Unbekannt** (keine): nicht klassifizieren. Nach Bestätigung durch die Nutzerin kann eine Definition vom Typ `GENERAL` ohne Felder entstehen, die später umklassifiziert werden kann.
- **Lernen:** Wählt die Nutzerin eine Definition, wird die Zuordnung gespeichert oder `useCount` erhöht. Änderungen der Zuordnung sind jederzeit möglich.

### Mehrere Begriffe in einer QuickNote (Ziel, Umsetzung offen)

Eine QuickNote darf mehrere Beschwerden oder Beobachtungen enthalten. Bekannte Begriffe sollen innerhalb des Textes erkannt und unabhängig voneinander angeboten werden. Mögliche Trefferarten: exakte Übereinstimmung, Präfix, vollständiges Wort innerhalb einer längeren Eingabe, später gegebenenfalls Synonyme oder persönlich erlernte Bezeichnungen.

**Stand der Umsetzung:** Bisher gibt es nur die Suche über den ganzen normalisierten Text (`TermAssignmentDao.findByTerm`, exakte Übereinstimmung) und das Lernen des ganzen Textes. Das reicht für das Erkennen einzelner Begriffe im Text nicht aus und muss noch überarbeitet werden.

### Live-Vorschläge (gewünschtes Verhalten, noch nicht umgesetzt)

- Bekannte Eventbegriffe werden während der Eingabe in Echtzeit vorgeschlagen. Auch bei leerem Eingabefeld können häufig verwendete Begriffe erscheinen.
- Vorschläge sind optional und dürfen die freie Eingabe nicht behindern.
- Neben einem erkannten Begriff gibt es eine Kapsel mit Plus, mit der er freiwillig übernommen bzw. verknüpft wird.
- Die Auswahl eines Vorschlags überschreibt den Freitext nie ungefragt.
- Mehrere erkannte Begriffe werden unabhängig voneinander angeboten. Dieselbe Definition darf nicht doppelt hinzugefügt werden.
- **Sortierung: offen.** Bisher ist vorgesehen, nach individueller Nutzungshäufigkeit (`useCount`) zu sortieren. Zusätzlich soll später die Trefferqualität berücksichtigt werden. Wie beides gewichtet wird, ist eine offene UX- und Implementierungsentscheidung. Ohne Eingabe sollen weiterhin häufig verwendete Begriffe zuerst erscheinen.

## 5. Felder

Felddefinitionen stehen als JSON in `EventDefinition.fieldsJson` (geordnete Liste). Werte stehen in `Event.valuesJson` als Zuordnung von **Feld-ID** zu Wert. Jedes Feld hat eine stabile ID. Umbenennen verändert alte Werte nicht.

Gemeinsame Eigenschaften einer Felddefinition: `id`, `label`, `required`, `collapsedByDefault`, Art mit Konfiguration. Felder sind standardmäßig optional. `required` gilt nur, sobald der Baustein benutzt wird (mindestens ein Feld beantwortet). Es gibt keine Vorgabewerte. Umgesetzt in `shared/.../data/event/field/`, Katalog und Regeln: `docs/EVENT_BLOCK_CATALOG.md`.

| Feldart | Deckt ab | Wert | Stufe |
|---|---|---|---|
| `Text` | Freitext | Text | 1 |
| `Terms` | Autocomplete-Chips mit eigenen Begriffen | Liste von Begriffen | 1 |
| `Number` (Nachkommastellen, min?, max?, Zähler?, zulässige Einheiten?) | Ganzzahl, Dezimalzahl, Zahl mit Einheit, Zählwert | Zahl (`Double`), bei Feldern mit Einheiten zusammen mit der gewählten Einheit | 1 |
| `Scale` (min, max, Beschriftungen) | Skala mit Definition | ganze Zahl | 1 |
| `Choice` (Optionen, mehrfach ja/nein) | Einfach-/Mehrfachauswahl | Menge von Options-IDs | 1 |
| `TriState` | Ja/Nein/Unbekannt | `YES`, `NO`, `UNKNOWN` | 1 |
| `Group` (Unterfelder) | zusammengesetzter Messwert (Blutdruck) | Werte der Unterfelder | 2 |
| `DateTime` | Datum/Uhrzeit | Zeitpunkt (Millisekunden, UTC) | 1 (vorgezogen 30.11.2026) |
| `Duration` | Dauer einer Beobachtung | ganze Minuten | 1 (neu) |
| `Confirmation` | bewusste Ereignisbestätigung | bestätigt | 1 (neu 30.11.2026) |
| `BodyRegion` | Körperregion | Menge von Regionen | 3 |
| `Attachment` | Foto/Datei-Referenz | Referenz | 3 |
| `EventRef` | Referenz auf verknüpftes Event | Event-ID | 3 |

Hinweise:
- **Dauer:** `Event.durationMinutes` gibt es nicht mehr (Datenbank-Version 8). Die Dauer einer Beobachtung steht als `Duration`-Feld im `valuesJson`, nur wo sie für den Zweck des Bausteins sinnvoll ist. Intern Minuten, in der Oberfläche Stunden und Minuten. Sie wird nie automatisch als Dauer eines Trackables gedeutet. Siehe `docs/PLAN_DURATION_FIELD.md`.
- **Wiederverwendung** in Version 1 über Vorlagen im Code (z. B. "Schmerzintensität 0–10"), die beim Anlegen einer Definition *kopiert* werden. Gemeinsam geteilte Felddefinitionen kommen später.
- JSON wird im Repository mit `kotlinx-serialization` (sealed interface) umgewandelt. In der Datenbank bleibt es einfacher Text.

## 6. Zeit und Kalender

- `occurredAt` ist der Ereigniszeitpunkt (Beginn). `recordedAt` ist der Erfassungszeitpunkt. Bei Umwandlung einer QuickNote übernimmt `recordedAt` den Eingabezeitpunkt der QuickNote (`enteredAt`). `occurredAt` wird im Bearbeitungsprozess zunächst mit demselben Wert vorbelegt und kann korrigiert werden.
- **Drei getrennte Konzepte:** *Zeitpunkt* (`occurredAt`), *Dauer* (optionales `Duration`-Feld des Bausteins, ungefähr, ohne Start- und Enduhrzeit, nur in passenden Bausteinen) und *fortlaufender Zeitraum* (mehrere Kalendertage, eigene Zeitraumlogik, z. B. Menstruation).
- Ein einzelnes Event gehört zu seinem dokumentierten Kalendertag (Tag von `occurredAt`, Zeitzone des Geräts). Seine Dauer erzeugt **keine** zusätzlichen Kalendertage und keine zusätzlichen dokumentierten Trackable-Tage (Beschluss 02.12.2026, die frühere Regel "alle berührten Tage" entfällt). Ein Event bleibt ein Datensatz.
- Fortlaufende Zustände wie Menstruation: Tages-Einträge in zwei unterscheidbaren Zuständen (bewusst bestätigt, automatisch angenommen). Noch nicht spezifiziert, siehe `docs/EVENT_BLOCK_CATALOG.md`, Offene Punkte.
- Der Kalendertag ist eine berechnete Zusammenfassung (offene QuickNotes, Events, Medikamente genommen). Es gibt keine Tag-Tabelle.

## 7. Umsetzung in Stufen

**Stufe 1 (Version 1):** `EventType`, Feldarten Text, Terms, Number, Scale, Choice, TriState, Tabellen aus Abschnitt 3, deutsches Start-Set, Repository für QuickNote → Event, neuer Kalender mit Schnelleingabe, Eingabe-Komponenten je Feldart.

**Stand der Umsetzung (11.11.2026):**
- Vorhanden: alle Tabellen aus Abschnitt 3 mit Entity und DAO (Datenbank-Version 6, inklusive `Event.note`), `EventType` mit Converter, `SystemTrackableIds.OTHER`.
- `QuickNoteRepository`: umgesetzt sind `addQuickNote` (nur `trim()`, leere Eingabe wird verworfen), `normalizeTerm`, `ensureOtherTrackable` und `resolveTrackableIds`.
- Noch offen: die Umwandlung QuickNote → Event(s) in einer Room-Transaktion, die Suche von Definitionen (Abschnitt 8), die Erkennung mehrerer Begriffe, die JSON-Felder, das Start-Set und die Oberfläche.

**Bewusst später:**
- Feldarten `Group`, `BodyRegion`, `Attachment`, `EventRef` (`DateTime` wurde vorgezogen).
- Gemeinsam geteilte Felddefinitionen mit Versionierung (Bedeutung alter Werte bei geänderter Skala).
- Indextabelle für Werte, falls Auswertungen über JSON zu langsam werden.
- CGM und große Mengen von Messwerten über Health Connect/HealthKit statt als einzelne Events.
- Umrechnung zwischen Einheiten und Messkontext als eigene Auswahl. (Wählbare Einheiten mit stabilen Kennungen sind umgesetzt, siehe `docs/EVENT_BLOCK_CATALOG.md`. Es wird nie automatisch umgerechnet.)
- Gewichtetes Lernen und Verwaltung der gelernten Zuordnungen in den Einstellungen.
- Medikamenten-Statistik, Musteranalyse, Erinnerungen, Export, Synchronisierung.
- Löschmarkierungen für Geräteabgleich.

## 8. Offene Punkte

- ~~Wie ein Trackable in der gezielten Erfassung seine Events anbietet~~ → entschieden, siehe Abschnitt 3a (Bausteine über `TrackableBlock`).
- **Schmerzmedikation:** Langfristig muss trackable-übergreifend gezählt werden, wie oft Schmerzmedikamente genommen werden (Hinweis ohne Druck, z. B. "in den letzten 20 Tagen 15 Mal", nach den dann gängigen Empfehlungen). Offen: Wie wird ein Medikamentenname als Schmerzmittel gekennzeichnet (Kennzeichen am Begriff, Kategorie)? Siehe auch Medikamenten-Einnahmetage (Vision, Abschnitt 17).
- Verhalten beim Archivieren eines Trackables, dessen Events nur dort liegen (Vorschlag: Events bleiben abrufbar, das Trackable wird nur ausgeblendet).
- Herkunft des deutschen Start-Sets.
- **Sortierung der Vorschläge:** Wie werden Trefferqualität (exakt, Präfix, Wort im Text) und Nutzungshäufigkeit gewichtet? Ohne Eingabe gilt weiterhin die Häufigkeit. Noch kein Algorithmus beschlossen.
- **Verknüpfung QuickNote ↔ ausgewählte Definitionen:** Das Modell kennt sie nicht (`QuickNote` hat nur `id`, `text`, `enteredAt`, `updatedAt`). Varianten: nur im Speicher der Oberfläche, eigene Kreuztabelle `quick_note_definitions` (Primärschlüssel verhindert Doppelte, beim Löschen der QuickNote `CASCADE`) oder JSON-Spalte. Offen ist auch, ob die Auswahl schon beim Erfassen oder erst in der Bearbeitung dauerhaft gespeichert wird. Neigung: zunächst nur im Speicher.
- **Eine QuickNote, mehrere Events:** Wie `convertToEvent` mehrere Events aus einer QuickNote erzeugt (z. B. Liste von Paaren aus Definition und Trackables), ist offen.
- **Gemeinsame Herkunft:** Events aus einem Erfassungsvorgang sind nur indirekt über gleiche `recordedAt` erkennbar. Eine Verknüpfung wäre später nachrüstbar. (Die frühere Regel, den QuickNote-Text in jedes Event zu kopieren, gilt nicht mehr, siehe Abschnitt 3a.)
- **`EventDefinitionDao`:** braucht eine Suche nach ID und nach Name. Ob `deleteById` dort bleibt, ist offen (Leitlinie: ausblenden statt löschen).
- **Endgültiger Anzeigename** des Rest-Trackables ("Sonstiges" ist ein Arbeitstitel). Er wird in der Datenbank gespeichert und sollte vor einer Veröffentlichung feststehen.
- **Mehrsprachigkeit der Namen (Produktziel, Beschluss 30.11.2026):** Die App soll später mit geringem Aufwand in weiteren Sprachen nutzbar sein. Namen von System-Einträgen ("Notiz", "Sonstiges") stehen derzeit als deutscher Text in der Datenbank. Offen: Anzeigenamen von System-Einträgen zur Laufzeit aus String-Ressourcen anhand der festen System-ID bestimmen (Datenbankname dann nur Fallback). Gleiches gilt für das deutsche Start-Set der EventDefinitions. Vor einer Veröffentlichung klären.
- **Verwaiste Definitionen:** Wird ein Baustein aus einer Maske entfernt, bleibt die kopierte Definition bestehen. Hängen keine Events mehr daran, bleibt sie als Überbleibsel zurück. Ob sie aufgeräumt oder ausgeblendet wird, ist offen.
- **Katalog der Eventbausteine (Stand 02.12.2026):** 88 Vorlagen und Felddatenmodell sind umgesetzt, siehe `docs/EVENT_BLOCK_CATALOG.md`. Entschieden: `repeatable` bleibt nur in der Vorlage (keine Spalte), Einheiten sind wählbar und werden mit dem Wert gespeichert, die Dosierung ist ein eingeklapptes Feld mit Menge und Einheit. `Event.durationMinutes` ist entfernt, `valuesJson` wird beim Speichern verbindlich validiert. Offen u. a.: Menstruations-Zeitraumlogik, Reduzierung der Dauerfelder, Speicherung der gemerkten Einheiten.
