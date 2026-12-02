# Katalog der fertigen Eventbausteine

Stand: 02.12.2026 (aktualisiert nach den Beschlüssen zu `repeatable`, Dauer, Einheiten, Dosierung und Validierung). Umgesetzt in `shared/.../catalog/` (Vorlagen) und `shared/.../data/event/field/` (Felddatenmodell).
Ergänzt `docs/DATA_MODEL.md` (Abschnitte 3a und 5). Bei Widersprüchen gilt `docs/PROJECT_VISION.md`.

## Drei Ebenen

1. **Feldarten** (Grundbaukasten, `FieldDefinition`): Text, Terms, Number, Scale, Choice, TriState, DateTime, Duration, Confirmation.
2. **Fertige Eventbausteine** (`EventBlockTemplate`): feste Kombination aus Feldern mit Beschriftungen, Einheiten und Antwortlisten. Eine Vorlage ist fachlich eine zusammengehörige Beobachtung.
3. **Trackable-Vorlagen** (Migräne, Menstruation, ...): Vorauswahl von Bausteinen. **Noch nicht festgelegt.**

Vorlagen liegen im Code. Beim Anlegen eines Trackables wird eine Vorlage als eigene Definition **kopiert** (`EventBlockTemplate.toEventDefinition`). Eine globale Definitionenverwaltung gibt es nicht.

## Feldarten

| Feldart | Wert (`valuesJson`) | Hinweise |
|---|---|---|
| `Text` | Text | kurz oder mehrzeilig |
| `Terms` | Liste von Begriffen | `maxTerms` (Medikamentenname: genau 1) |
| `Number` | Zahl, bei Feldern mit Einheiten **zusammen mit der gewählten Einheit** | ohne Einheit: `decimals`, `min`/`max`, `isCounter`. Mit Einheiten: Liste `units`, Grenzen und Nachkommastellen je Einheit (siehe "Einheiten") |
| `Scale` | ganze Zahl | `min`, `max`, `step`, optionale Endbeschriftungen, nie vorausgewählt |
| `Choice` | Liste von Options-IDs, optional Text bei "Anders" | `allowMultiple`, `allowOther` |
| `TriState` | `YES`, `NO`, `UNKNOWN` | nie vorausgewählt |
| `DateTime` | Millisekunden seit 1970 (UTC) | neu gegenüber Stufe 1 (Beschluss 30.11.2026) |
| `Duration` | ganze Minuten, mindestens 1 | die Dauer einer Beobachtung, sparsam eingesetzt. Die Oberfläche erfasst und zeigt Stunden und Minuten. `Event.durationMinutes` gibt es nicht mehr, siehe `docs/PLAN_DURATION_FIELD.md` |
| `Confirmation` | bestätigt | neu: "Stuhlgang hat stattgefunden". Eine Antwort ohne weitere Angaben, ohne Sonderregel für leere Events |

Jedes Feld hat `id` (stabil), `label` (deutscher Rückfalltext), `required` und `collapsedByDefault`. Es gibt **keine Vorgabewerte**.
Bewusst nicht gebaut: `Group` (flache Felder in einer Definition reichen, z. B. Blutdruck), `BodyRegion` (Körperregion ist vorerst eine Auswahlliste), `Attachment`, `EventRef`.

## Regeln für Werte

- Ein fehlender Eintrag, leerer Text, leere Begriffe oder leere Auswahl heißen **nicht beantwortet**. Eine bewusste `0` und ein bewusstes `Nein` sind Antworten.
- Ein Baustein ist **benutzt**, sobald mindestens ein Feld beantwortet ist. Nur ein benutzter Baustein erzeugt ein Event.
- Ist der Baustein benutzt, müssen alle **Pflichtfelder** beantwortet sein (Blutdruck: systolisch und diastolisch, Medikamenteneinnahme: Name) und alle Werte zum Feld passen (`FieldValueValidator`).
- Pflichtfelder gibt es nur dort, wo ein Event ohne sie keinen Sinn hätte. Alles andere ist freiwillig.
- **Anmerkung:** Jede Vorlage endet mit einem eingeklappten, mehrzeiligen Textfeld `remark`. Sie gehört zum Event des Bausteins. Das Freitext-Event "Notiz" (Typ `GENERAL`, Text in `Event.note`) bleibt davon getrennt.
- **Wiederholbar** (`repeatable`): Jede Definition darf grundsätzlich mehrfach für verschiedene Events verwendet werden. `repeatable` sagt nur, ob die Maske die komfortable Mehrfacheingabe mit Liste anbietet (Medikamente, Lebensmittel). Es gibt dafür **keine** Datenbankspalte, das Kennzeichen lebt nur in der Vorlage. Jeder bestätigte Eintrag wird beim Speichern ein eigenes Event. Eine neue Beobachtung (z. B. Schmerzintensität) entsteht durch einen neuen Erfassungsvorgang, das Bearbeiten eines Events ändert nur dieses Event. **Zusammengesetzt** (z. B. Blutdruck, Medikament mit Dosis): alle Werte stehen in einem Event.
- **Validierung:** Das Repository prüft `valuesJson` vor dem Speichern verbindlich gegen die Definition (`EventValuesValidator`). Dieselbe Prüfung ist für das Bearbeiten vorhandener Events gedacht.
- **Dauer:** Nur dort, wo sie für den Dokumentationszweck sinnvoll ist, nie als Eventdauer verallgemeinert und nie automatisch zur Dauer eines Trackables oder Krankheitsbildes (siehe `PLAN_DURATION_FIELD.md` und "Dauerfelder" unten).
- **Schlaf:** Die geschätzte Dauer ergibt sich aus Gesamtzeit abzüglich der Wachphasen (`SleepDuration`). Im Kalender zählt das **Aufwachdatum**.
- **Eventtyp:** Nur `medication_intake` hat `MEDICATION`, denn die Einnahmetage-Statistik hängt an diesem Typ. Ausgelassene Einnahme und Medikationsänderung sind `OBSERVATION`.
- Lebensmittel, Mahlzeit, vermutete Exposition und Umweltkontakt sind `EXPOSURE`: Sie halten fest, was vorkam, und behaupten keine Ursache.

## Einheiten (Beschluss 02.12.2026)

- Eine **Einheit** (`MeasurementUnit`) hat eine stabile Kennung im JSON (z. B. `celsius`, `mmol_per_l`, `dose_tablets`) und gehört zu einer **Einheitengruppe** (`UnitGroup`: Temperatur, Körpergewicht, Länge, Blutzucker, Volumen, Blutdruck, Herzfrequenz, Prozent, Durchfluss, Atemfrequenz, Dosierung). Kennungen werden nie geändert.
- Die **zulässigen Einheiten gehören zur Felddefinition** (`NumberFieldDefinition.units`), alle aus derselben Gruppe. Grenzen und Nachkommastellen gelten je Einheit (98,6 °F und 37 °C sind dieselbe Temperatur, aber verschiedene Zahlen).
- Gespeichert werden **Zahlenwert und tatsächliche Einheit gemeinsam** (`NumberValue(number, unit)`). Die App rechnet nie stillschweigend um. Ein Wert ohne Einheit in einem Feld mit Einheiten ist ungültig.
- **Umgesetzte Alternativen:** °C/°F (Körpertemperatur, Basaltemperatur), kg/lb, cm/ft/in (Körpergröße, ft und in sind getrennte Einheiten, "5 ft 10 in" in einem Wert gibt es nicht), mg/dL und mmol/L, ml/L/fl oz (Flüssigkeit, Urin), cm/in (Körperumfang).
- **Vorauswahl der Einheit** (`UnitSelection.initialUnit`): nur die Einheit, nie der Zahlenwert. Reihenfolge: einzige Einheit des Feldes, zuletzt gewählte Einheit der Gruppe, regionale Voreinstellung (`RegionalUnitDefaults`), erste zulässige Einheit. Die Nutzerin kann jederzeit innerhalb der zulässigen Einheiten wechseln.
- **Merken der zuletzt gewählten Einheit je Gruppe:** Sie wird dauerhaft als **UI-Präferenz** gespeichert, nicht als Gesundheits-Event. Die Funktion bekommt sie als Parameter. Die Speicherung ist als Vorschlag beschrieben (Abschnitt "Einheitenpräferenzen"), noch nicht umgesetzt. Die Reihenfolge der Einheiten in der Felddefinition legt den Standard fest (die erste Einheit).
- **Dosierung** (Gruppe `DOSE`): mg, µg, g, ml, Tropfen, Hübe, Tabletten, Kapseln, Pflaster, Zäpfchen, Beutel, Einheiten. Dosierungseinheiten sind eigene Einträge (z. B. `dose_milliliter` neben `milliliter`). Keine Umrechnung zwischen Wirkstoffmenge und Darreichungsmenge (mg zu Tabletten), keine medizinische Interpretation.

## Medikamenteneinnahme und Dosierung (Beschluss 02.12.2026)

- Erforderlich ist nur der **Medikamentenname**. Wirkung, Einnahmezeitpunkt und Anmerkung sind freiwillig.
- Die **Dosierung ist ein einziges Zahlenfeld mit Einheit** und standardmäßig **eingeklappt** (`collapsedByDefault`). Die Oberfläche zeigt dafür die Funktion "Dosierung angeben". Wird eine Dosierung angegeben, sind Menge und Einheit erforderlich (`1000 mg`, `2 Tabletten`, `3 Hübe`). Eine alleinstehende Zahl ist nicht gültig. Ohne Dosierung ist die Einnahme ein gültiges Event.
- Die App speichert **keine bevorzugten oder zuletzt verwendeten Dosierungen** pro Medikament und füllt nie automatisch vor. Auch die zuletzt gewählte Dosierungseinheit wird nicht gemerkt (`UnitGroup.DOSE.remembersLastChoice = false`, `UnitSelection` gibt dafür `null` zurück). Die allgemeinen Einheitenpräferenzen für Messwerte bleiben davon unberührt.
- Häufig verwendete Medikamentennamen dürfen später als Eingabevorschläge erscheinen. Das übernimmt nie eine Dosierung.
- Dieselbe Dosierungsregel gilt in "Ausgelassene Einnahme" und "Medikationsänderung" (bisherige und neue Dosierung).
- Das Einklappen ist eine Vorgabe für die spätere Oberfläche. Eine Medikamenten-Eingabemaske gibt es noch nicht.

## Vorlagen (88)

`needsReview`: In `EventBlockTemplate.needsReview` sind alle Vorlagen markiert, deren Felder oder Antwortlisten Vorschläge von mir sind. Fachlich vollständig vorgegeben sind nur Schmerzintensität, Aura und Blutdruck. Alle übrigen Antwortlisten, Wertebereiche und Eventtypen bitte prüfen. Die Gruppe G ist insgesamt ein Vorschlag.

### A. Beschwerden, Schmerzen, Neurologie

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Allgemeine Beschwerde | `general_complaint` | `SYMPTOM` |
| Schmerzintensität | `pain_intensity` | `SYMPTOM` |
| Schmerz | `pain` | `SYMPTOM` |
| Körperliche Einschränkung | `physical_limitation` | `SYMPTOM` |
| Erschöpfung/Fatigue | `fatigue` | `SYMPTOM` |
| Schwindel | `dizziness` | `SYMPTOM` |
| Sehstörung | `visual_disturbance` | `SYMPTOM` |
| Sensibilitätsstörung | `sensory_disturbance` | `SYMPTOM` |
| Aura | `aura` | `SYMPTOM` |
| Reizempfindlichkeit | `sensitivity` | `SYMPTOM` |
| Übelkeit | `nausea` | `SYMPTOM` |
| Gleichgewichtsprobleme | `balance_problems` | `SYMPTOM` |
| Konzentrationsprobleme | `concentration_problems` | `SYMPTOM` |

### B. Medikamente und Behandlung

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Medikamenteneinnahme | `medication_intake` | `MEDICATION` |
| Vermutete Nebenwirkung | `suspected_side_effect` | `OBSERVATION` |
| Ausgelassene Einnahme | `missed_intake` | `OBSERVATION` |
| Medikationsänderung | `medication_change` | `OBSERVATION` |
| Behandlung/Therapie | `treatment` | `ACTIVITY` |
| Hilfsmittel/Anwendung | `aid_application` | `ACTIVITY` |

### C. Körperliche Messwerte

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Blutdruck | `blood_pressure` | `MEASUREMENT` |
| Herzfrequenz | `heart_rate` | `MEASUREMENT` |
| Sauerstoffsättigung | `oxygen_saturation` | `MEASUREMENT` |
| Körpertemperatur | `body_temperature` | `MEASUREMENT` |
| Blutzucker | `blood_glucose` | `MEASUREMENT` |
| Körpergewicht | `body_weight` | `MEASUREMENT` |
| Körpergröße | `body_height` | `MEASUREMENT` |
| Peak-Flow | `peak_flow` | `MEASUREMENT` |
| Atemfrequenz | `respiratory_rate` | `MEASUREMENT` |
| Flüssigkeitsmenge | `fluid_intake` | `MEASUREMENT` |
| Urinmenge | `urine_amount` | `MEASUREMENT` |
| Körperumfang | `body_circumference` | `MEASUREMENT` |
| Individueller Messwert | `custom_measurement` | `MEASUREMENT` |

### D. Verdauung, Lebensmittel, Ausscheidung

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Allgemeine Verdauungsbeschwerden | `general_digestive` | `SYMPTOM` |
| Bauchschmerzen/Krämpfe | `abdominal_pain` | `SYMPTOM` |
| Stuhlgang | `bowel_movement` | `BODILY_PROCESS` |
| Erbrechen | `vomiting` | `SYMPTOM` |
| Blähungen/Völlegefühl | `bloating` | `SYMPTOM` |
| Sodbrennen/Reflux | `heartburn` | `SYMPTOM` |
| Mahlzeit | `meal` | `EXPOSURE` |
| Einzelnes Lebensmittel | `food_item` | `EXPOSURE` |
| Vermutete Exposition | `suspected_exposure` | `EXPOSURE` |
| Appetit | `appetite` | `OBSERVATION` |
| Stuhlunregelmäßigkeit | `stool_irregularity` | `OBSERVATION` |
| Wasserlassen | `urination` | `BODILY_PROCESS` |
| Harndrang | `urinary_urgency` | `SYMPTOM` |
| Blasenbeschwerden | `bladder_complaints` | `SYMPTOM` |
| Urinverlust | `urinary_leakage` | `SYMPTOM` |

### E. Schlaf, Energie, Stimmung, Alltag

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Schlaf | `sleep` | `SLEEP_RECOVERY` |
| Schlafqualität | `sleep_quality` | `SLEEP_RECOVERY` |
| Einschlafprobleme | `falling_asleep_problems` | `SLEEP_RECOVERY` |
| Nächtliches Erwachen | `night_waking` | `SLEEP_RECOVERY` |
| Tagesmüdigkeit | `daytime_sleepiness` | `SLEEP_RECOVERY` |
| Schlafbezogene Auffälligkeit | `sleep_irregularity` | `SLEEP_RECOVERY` |
| Energielevel | `energy_level` | `OBSERVATION` |
| Belastbarkeit | `exertion_tolerance` | `OBSERVATION` |
| Erholung nach Belastung | `recovery_after_exertion` | `SLEEP_RECOVERY` |
| Stimmung | `mood` | `OBSERVATION` |
| Stress/Anspannung | `stress` | `OBSERVATION` |
| Angstgefühl | `anxiety` | `OBSERVATION` |
| Innere Unruhe | `inner_restlessness` | `OBSERVATION` |
| Motivation/Antrieb | `motivation` | `OBSERVATION` |
| Einfluss auf den Alltag | `daily_impact` | `OBSERVATION` |
| Arbeits-/Schul-/Alltagsfähigkeit | `daily_capacity` | `OBSERVATION` |
| Aktivität/Bewegung | `physical_activity` | `ACTIVITY` |
| Ruhe-/Erholungsphase | `rest_phase` | `SLEEP_RECOVERY` |

### F. Zyklus, Hormone, körperliche Veränderungen

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Menstruationsblutung | `menstrual_bleeding` | `BODILY_PROCESS` |
| Blutungsstärke | `bleeding_intensity` | `BODILY_PROCESS` |
| Zwischenblutung | `intermenstrual_bleeding` | `BODILY_PROCESS` |
| Unterleibskrämpfe | `pelvic_cramps` | `SYMPTOM` |
| Zervixschleim | `cervical_mucus` | `BODILY_PROCESS` |
| Basaltemperatur | `basal_temperature` | `MEASUREMENT` |
| Hitzewallung | `hot_flash` | `SYMPTOM` |
| Nächtliches Schwitzen | `night_sweats` | `SYMPTOM` |
| Körperliche Veränderungen | `body_changes` | `OBSERVATION` |

### G. Atemwege, Allergien und Haut

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Husten | `cough` | `SYMPTOM` |
| Atemnot | `shortness_of_breath` | `SYMPTOM` |
| Atemwegsbeschwerden | `respiratory_complaints` | `SYMPTOM` |
| Asthmasymptome | `asthma_symptoms` | `SYMPTOM` |
| Allergische Beschwerden | `allergic_complaints` | `SYMPTOM` |
| Hautreaktion | `skin_reaction` | `SYMPTOM` |
| Juckreiz | `itch` | `SYMPTOM` |
| Hautzustand | `skin_condition` | `OBSERVATION` |
| Wund-/Heilungsverlauf | `wound_healing` | `OBSERVATION` |
| Fiebergefühl/Schüttelfrost | `fever_chills` | `SYMPTOM` |
| Infektsymptome | `infection_symptoms` | `SYMPTOM` |
| Kontakt mit möglichen Umweltfaktoren | `environmental_exposure` | `EXPOSURE` |

### H. Weitere Themen

| Vorlage | Kennung | Eventtyp |
|---|---|---|
| Beweglichkeit | `mobility` | `OBSERVATION` |
| Schwellung | `swelling` | `SYMPTOM` |

## Dauerfelder: Vorschlag zur Reduzierung

Heute haben **35 von 88 Vorlagen** ein Dauerfeld. Das ist mehr als nötig. Die meisten Events brauchen keine Dauer, und
Begleiterscheinungen können die Anmerkung nutzen. **Nichts wurde geändert**, dies ist ein Vorschlag zur Entscheidung.

Maßstab: Eine Dauer in Minuten passt zu einer **Episode** mit erkennbarem Beginn und Ende (Minuten bis Stunden), und dann,
wenn sie für den Zweck des Bausteins selbst wichtig ist. Sie passt nicht zu **Zuständen**, die über Stunden oder Tage
bestehen, zu **Verläufen** oder zu **Begleiterscheinungen** eines anderen Geschehens.

**A. Behalten (16): Die Dauer ist Teil des Dokumentationszwecks.**

| Vorlage | Begründung |
|---|---|
| Schwindel, Schmerz, Sehstörung, Sensibilitätsstörung | Episoden mit Beginn und Ende (Schwindel und Schmerz fachlich vorgegeben) |
| Bauchschmerzen/Krämpfe, Atemnot, Asthmasymptome | Anfallsartige Episoden |
| Angstgefühl | Episode, die Dauer ist für die Einordnung der Episode wichtig |
| Behandlung/Therapie, Hilfsmittel/Anwendung | Dauer der Anwendung ist der Inhalt |
| Aktivität/Bewegung | Dauer der Belastung ist der Inhalt |
| Ruhe-/Erholungsphase | Die Dauer ist der Zweck (Pflichtfeld) |
| Einschlafprobleme | "Dauer bis zum Einschlafen" ist der Zweck |
| Nächtliches Erwachen | Gesamtdauer ist der Zweck |
| Erholung nach Belastung | Dauer der Erholung ist der Zweck |
| Schlaf (Wachphasen) | Wird für die Schlafdauer-Berechnung gebraucht |

**B. Entfernen vorgeschlagen (15): Zustand, Verlauf oder Begleiterscheinung, die Anmerkung genügt.**

| Vorlage | Begründung |
|---|---|
| Allgemeine Beschwerde | Zu unbestimmt, ob Episode oder Zustand. Anmerkung genügt |
| Körperliche Einschränkung, Erschöpfung/Fatigue, Konzentrationsprobleme | Zustände über Stunden bis Tage |
| Gleichgewichtsprobleme | Begleiterscheinung (z. B. von Schwindel), dort ist die Dauer bereits möglich |
| Hitzewallung | Kurzes Einzelereignis, Dauer in Minuten bringt keinen Nutzen |
| Atemwegsbeschwerden, Allergische Beschwerden, Hautreaktion, Juckreiz, Fiebergefühl/Schüttelfrost, Schwellung | Zustände oder Verläufe über Stunden und Tage |
| Blasenbeschwerden, Blähungen/Völlegefühl, Sodbrennen/Reflux | Begleiterscheinungen, die oft nur grob zu datieren sind |

**C. Prüfen (4): Hängt davon ab, ob die Nutzerin es als Episode oder als Begleitung erlebt.**

| Vorlage | Frage |
|---|---|
| Übelkeit | Eigene Episode oder Begleiterscheinung z. B. einer Migräne (dann Anmerkung)? |
| Husten | Hustenanfall oder anhaltender Zustand? |
| Unterleibskrämpfe | Episode oder Zyklusbegleitung über Tage? |
| Zwischenblutung | Verläuft über Tage. Passt eher zu Tages-Events als zu Minuten |

Folge bei Umsetzung: Die 15 Vorlagen aus B verlieren das Feld, bei C entscheidest du einzeln. Das ist eine reine Änderung am
Katalog im Code, es gibt keine Daten und keine Migration. Tests prüfen die Liste der Vorlagen mit Dauerfeld, damit sie bewusst bleibt.

## Einheitenpräferenzen (Vorschlag, nicht umgesetzt)

Die zuletzt gewählte Einheit je Einheitengruppe (z. B. Temperatur: °F) soll **dauerhaft als UI-Präferenz** gespeichert werden,
nicht als Gesundheits-Event und nach Möglichkeit ohne neue Room-Tabelle. Reihenfolge der Vorauswahl:
1. zuletzt bewusst gewählte, zulässige Einheit der Gruppe,
2. Voreinstellung nach **Geräteregion** (nicht allein Gerätesprache),
3. Standard der Felddefinition (erste Einheit).

Dosierungen sind ausgenommen: weder zuletzt verwendete Dosierungen noch Dosierungseinheiten werden gemerkt (`UnitGroup.DOSE`).

**Prüfung gegen die offizielle Dokumentation (02.12.2026, `developer.android.com/kotlin/multiplatform/datastore` und die Release-Seite von DataStore):**

- DataStore unterstützt Kotlin Multiplatform ab Version 1.1.0. In KMP-Projekten wird **nur DataStore Preferences** unterstützt (wörtlich: "Only DataStore Preferences is supported in KMP projects"). Das reicht für diesen Zweck.
- Aktuelle **stabile** Version laut Release-Seite: **1.3.0** (21.10.2026). Dazu gibt es 1.3.0-rc01 und Alphas, die wir nicht brauchen.
- Die Seite zeigt Beispiele für **Android und iOS** (`iosMain`), Web und JVM. Eine ausdrückliche Liste der Ziele `iosArm64` und `iosSimulatorArm64` steht dort nicht, das müsste ein Probe-Build zeigen.
- Abhängigkeiten für `commonMain` laut Seite: `androidx.datastore:datastore-core:1.3.0` und `androidx.datastore:datastore-preferences-core:1.3.0`.
- Erzeugung: gemeinsame Funktion `createDataStore(storage)`, je Plattform ein anderer `Storage`: Android mit `FileStorage` (Datei im `filesDir`, braucht einen `Context`), iOS mit `OkioStorage` (Datei im Dokumentenverzeichnis über `NSFileManager`, mit `@OptIn(ExperimentalForeignApi::class)`). Das ist dieselbe Aufteilung wie beim Datenbank-Builder.
- **Nicht geklärt:** Das iOS-Beispiel der Seite benutzt Okio-Klassen (`OkioStorage`, `FileSystem.SYSTEM`). Ob dafür eine zusätzliche Okio-Abhängigkeit in unser Projekt muss, ist auf der Seite nicht aufgelistet und müsste ein Probe-Build zeigen. Die Release-Seite empfiehlt außerdem ab 1.3.0-alpha07 die neuere `DataStore.Builder`-API statt `DataStoreFactory`. Das KMP-Beispiel nutzt noch `DataStoreFactory`. Der Abschnitt der Release-Seite ab etwa Zeichen 39.900 war für die Prüfung nur als Zusammenfassung verfügbar und wurde nicht verwertet.
- **Einordnung:** DataStore Preferences ist im bestehenden KMP-Projekt mit iOS offiziell nutzbar und passt zur Architektur. Es bleibt eine neue Abhängigkeit (zwei Artefakte) und braucht je Plattform einen kleinen Aufbau. Die Entscheidung dafür liegt bei dir.

**Geräteregion (Prüfung 02.12.2026):**

- **Android:** Die offizielle Dokumentation sagt **nicht**, ob `Locale.getDefault().country` die in den Systemeinstellungen gewählte Region liefert. Ab Android 14 gibt es *regionale Einstellungen* (Temperatureinheit, erster Wochentag, Zahlensystem), lesbar über `androidx.core.text.util.LocalePreferences` (Artefakt `androidx.core:core`, ab 1.12.0), z. B. `getTemperatureUnit()`. Diese API hat **keinen Länder-Getter**. Sie wäre für die Temperatureinheit nützlich, nicht für kg/lb, Blutzucker oder Volumen.
- **iOS:** Die Apple-Seite war nicht abrufbar, die Region-API ist **nicht anhand der Dokumentation geprüft**. Vor der Umsetzung in der Xcode-Dokumentation nachsehen.
- **Folge:** Die Funktion für die Geräteregion ist eine kleine `expect/actual`-Funktion. Ihr Verhalten muss je Plattform geprüft werden, bevor wir uns darauf verlassen. Bis dahin gilt ohne Regionsangabe die metrische Voreinstellung.

Die Alternativen, falls ihr DataStore nicht wollt:

| Variante | Vorteil | Nachteil |
|---|---|---|
| B. multiplatform-settings (Drittanbieter) | sehr einfache Schlüssel-Wert-Schnittstelle | Drittanbieter-Abhängigkeit, kein Flow von Haus aus |
| C. Eigene kleine `expect/actual`-Klasse (SharedPreferences, NSUserDefaults) | keine Abhängigkeit, wenig Code | Android braucht einen Context, mehr eigener Code zu pflegen |
| D. Room-Tabelle `ui_preferences` | keine neue Abhängigkeit | mischt UI-Einstellungen in die Gesundheitsdatenbank |

**Empfehlung bleibt A (DataStore Preferences).**

Unabhängig davon in der Schicht davor:
- Eine kleine Schnittstelle `UnitPreferenceStore` (lesen und schreiben je `UnitGroup`) in `commonMain`, damit die Fachlogik
  nicht von der Speicherung abhängt und sich testen lässt.
- Die **Geräteregion** liefert eine kleine plattformspezifische Funktion (`expect/actual`): iOS aus den `NSLocale`-Daten, Android aus
  `Locale`. Ob der Android-Aufruf die in den Systemeinstellungen gewählte **Region** (nicht nur Sprache) zuverlässig liefert, ist
  noch nicht geprüft.
- `UnitSelection.initialUnit` ist bereits so gebaut und bekommt die gemerkte Einheit und den Regionscode als Parameter.

## Zusammengeführt, um Doppelungen zu vermeiden

- **Erschöpfung/Fatigue** (Gruppen A und E): eine Vorlage in Gruppe A.
- **Übelkeit** (Gruppen A und D): eine Vorlage in Gruppe A.
- **Konzentrationsprobleme** (A) und **Konzentrationsfähigkeit** (E): sachlich dieselbe Beobachtung, eine Vorlage in Gruppe A.
- **Zyklusbeschwerden:** keine eigene Vorlage, sondern "Allgemeine Beschwerde" in einem Zyklus-Trackable.
- Bewusst getrennt bleiben: Schmerzintensität und Schmerz, Schlaf und Schlafqualität, Mahlzeit und Einzelnes Lebensmittel, Allgemeine Verdauungsbeschwerden und die Einzelbeobachtungen.

## Offene Punkte

- **Menstruation:** Die fortlaufende Zeitraumlogik ist fachlich beschlossen, aber **nicht spezifiziert und nicht zur Umsetzung freigegeben**. Vorgaben für später:
  - Beginn und bewusstes Ende, dazwischen entstehen im Kalender automatisch Tageseinträge, die beim Antippen die Menstruations-Maske des Tages öffnen.
  - Zwei Zustände müssen unterscheidbar sein: **bewusst dokumentierter oder bestätigter Tageswert** und **automatisch aus dem laufenden Zeitraum angenommener Tag**.
  - Angenommene Tage erscheinen z. B. blasser, der Status muss **auch ohne Farbwahrnehmung** erkennbar sein (z. B. Beschriftung, Symbol mit `contentDescription`, andere Form).
  - Angaben ergänzen oder bestätigen ist freiwillig und keine unerledigte Pflichtaufgabe.
  - "Keine Blutung" ist ein bewusst dokumentierbarer Tageswert und beendet den übergeordneten Zeitraum nicht. Nicht beantwortete Stärke ist etwas anderes als "Keine Blutung".
  - Eine Korrektur des Zeitraums löscht nie andere, manuell erfasste Events.
  - Ein Blutungszeitraum umfasst mehrere Kalendertage und ist **keine** Eventdauer in Minuten.
  - Vorbereitet sind nur die Bausteine `menstrual_bleeding` (Beginn/Ende) und `bleeding_intensity`, beide vorläufig.
- **Dauerfelder:** Vorschlag zur Reduzierung siehe oben. Zwischenstand 02.12.2026: Übelkeit, Husten und Unterleibskrämpfe tendieren zur Entfernung, Zwischenblutung wird zusammen mit der Zeitraumlogik entschieden, das Dauerfeld bei Schwindel bleibt ausdrücklich erhalten. Die konkrete Liste wartet auf Freigabe, im Katalog ist noch nichts geändert.
- **Einheitenpräferenzen:** DataStore Preferences ist laut Dokumentation nutzbar (stabil 1.3.0, iOS-Beispiel vorhanden). Offen: Entscheidung für die neue Abhängigkeit, ein Probe-Build für iOS (Okio) und die geprüfte Regions-Funktion je Plattform.
- **Regionale Voreinstellungen** (`RegionalUnitDefaults`): Maßgeblich ist die **Geräteregion**. Die Zuordnung Region zu Einheit ist ein Vorschlag zur Prüfung.
- **Einheiten im Auswertungsteil:** Werte in verschiedenen Einheiten werden nicht umgerechnet. Falls Auswertungen sie vergleichen sollen, braucht es dafür eine eigene, ausdrücklich beschlossene Umrechnung.
- **Körperregion** als Auswahlliste ohne Gruppierung. Eine eigene Feldart `BodyRegion` kommt in Stufe 3.
- **Mehrsprachigkeit:** Namen, Beschriftungen, Optionen und Einheiten-Bezeichnungen stehen als deutscher Rückfalltext im Code. Die stabilen IDs (Vorlage, Feld, Option, Einheit) sind der Schlüssel für spätere String-Ressourcen.
- **Eingabegrenzen** (`min`/`max`) sind technische Grenzen gegen Tippfehler und keine medizinische Bewertung. Die Zahlen sind Vorschläge.
- **Weitere Kandidaten, nicht umgesetzt:** Verletzung/Sturz, Zahn/Mund.
- **Krisenunterstützung** ist eine eigene Produktidee und nicht Teil des Katalogs.
- **Trackable-Vorlagen** (Vorauswahl je Trackable) und das Masken-Repository stehen noch aus.
