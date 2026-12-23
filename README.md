# Stripes

Generator für Grafiken, die nur aus Farbbalken bestehen, frei nach Gene Davis. Geschrieben in Processing (Java).
Balken gleich oder ungleich breit, gerade oder wie von Hand gezogen, auf Wunsch mit Farbwechsel im Balken.
Alle Parameter sind im laufenden Programm einstellbar. PNG-Export für Drucke bis A2 bei 360 dpi.

![Oberfläche](docs/oberflaeche.png)

## Einrichtung

1. [Processing 4](https://processing.org/download) installieren (getestet mit 4.5.3).
2. In Processing über *Sketch → Library importieren → Libraries verwalten…* **ControlP5** installieren (getestet mit 2.2.6).
3. `Stripes/Stripes.pde` öffnen und starten.

Der Export schreibt das Bild in Streifen. Der Speicher in den Processing-Einstellungen muss dafür nicht erhöht werden.

## Bedienung

Links die Steuerung, rechts die Vorschau. Beide zeigen jede Änderung sofort.

| Taste | Aktion |
| --- | --- |
| 1 / 2 / 3 / 4 | Aufteilung / Linie / Farbe / Farbwechsel neu würfeln, der Rest bleibt |
| X | alles würfeln |
| H | senkrecht / waagerecht |
| E | PNG + JSON exportieren |
| S / L | JSON speichern / JSON oder PNG laden |
| Z / Y | Rückgängig / Wiederholen |

**Einzelne Balken umfärben:** Malfarbe wählen, dann in der Vorschau auf den Balken klicken. Bei Balken mit
Farbwechsel wird nur der angeklickte Abschnitt gefärbt. Rechtsklick stellt die automatische Farbe wieder her.
Wer die Farben neu würfelt (3 oder X), entfernt auch die gemalten.

### Parameter

Graue Regler ändern beim aktuellen Bild nichts. Wer sie bewegt, sieht unten im Fenster den Grund.

- **Aufteilung:** Anzahl, *Ungleichheit* (0 = alle gleich breit), Lücke. *Breiten* legt fest, wie ungleiche Balken
  verteilt sind: zufällig, von schmal nach breit oder in wiederkehrenden Gruppen.
- **Linie:** *Handanteil* 0 ergibt exakt gerade Balken. Darüber wirken Welligkeit und Zittern.
  Unruhige und runde Enden gehen auch bei geraden Balken, sind aber nur mit Passepartout sichtbar.
- **Farbe:** *Folge* (zufällig, der Reihe nach, Verlauf), *Mindestkontrast* zum Nachbarn, *Farbstreuung* um die Palettenfarben.
- **Farbwechsel:** wie viele Balken ihre Farbe wechseln, wie oft und wie unregelmäßig. *Übergang weich* gibt die Länge
  des Übergangs an, 0 ist eine harte Kante. *Anteil harte Wechsel* mischt harte und weiche Übergänge im selben Bild.
- **Format:** A6 bis A2 und freie Maße, *Passepartout* und *Beschnitt* getrennt schaltbar.
  Der Beschnitt kommt außen dazu und verschiebt das Bild nicht. Die rote Linie in der Vorschau ist die Schnittkante.

## Export

Dateien landen in `Stripes/exports/`. Alle Maße sind Millimeter, deshalb zeigen Vorschau und Druck dasselbe Bild.
Das PNG enthält die Auflösung, die sRGB-Kennung und alle Einstellungen, es lässt sich also selbst wieder laden.

| Format | Pixel bei 360 dpi | mit 3 mm Beschnitt |
| --- | --- | --- |
| A4 | 2976 × 4209 | 3061 × 4294 |
| A3 | 4209 × 5953 | 4294 × 6038 |
| A2 | 5953 × 8419 | 6038 × 8504 |

Ein gespeichertes Bild ohne Fenster neu ausgeben:

```
Processing cli --sketch=<Pfad>/Stripes --run --batch bild.json [Ausgabeordner]
```

## Beispiele

Die JSON-Dateien in [docs/beispiele](docs/beispiele) lassen sich mit L laden.

| | | |
| --- | --- | --- |
| ![](docs/beispiele/1-gleich-gerade.png) | ![](docs/beispiele/2-ungleich-gerade.png) | ![](docs/beispiele/3-hand-weich.png) |
| ![](docs/beispiele/4-gerade-hart.png) | ![](docs/beispiele/5-hand-gemischt.png) | ![](docs/beispiele/6-waagerecht.png) |

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `Stripes/` | Processing-Sketch: Fenster, Regler, Java2D-Zeichner, Export |
| `Stripes/data/palettes/` | Paletten als JSON. Eine weitere Datei hier erscheint beim nächsten Start (Platz ist für etwa zehn). |
| `stripecore/` | Java-Modul ohne Processing und AWT: Modell, Aufteilung, Farben, Kanten, PNG. Später auch für Android. |
| `stripecore/libs/wavecore.jar` | Paletten, Oklab und Noise aus [WaveGenerator](https://github.com/H3153nb3rg/WaveGenerator) |

Nach Änderungen an `stripecore`:

```
cd stripecore
./gradlew test installToSketch
```
