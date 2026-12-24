# Stripes

Generator für Grafiken, die nur aus Farbbalken bestehen, frei nach Gene Davis. Geschrieben in Processing (Java).
Balken gleich oder ungleich breit, gerade oder wie von Hand gezogen, auf Wunsch mit Farbwechsel im Balken.
Statt der Balken gehen auch konzentrische [Ringe](#ringe), frei nach Robert Delaunay.
Alle Parameter sind im laufenden Programm einstellbar. PNG-Export für Drucke bis A2 bei 360 dpi.
Dazu gibt es eine [Android-App](android/README.md), in der sich die Balken zu Musik bewegen.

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
| 1 / 2 / 3 / 4 | Aufteilung / Linie / Farbe / Farbwechsel mit allen Reglern neu würfeln, der Rest bleibt |
| Umschalt + 1 / 2 / 3 / 4 | nur eine neue Zufallsvariante, die Regler bleiben (geht auch mit Klick auf *Würfeln*) |
| G | neue Harmonie: Grundfarbe, Regel und Abstufung |
| I | Bild laden und seine Farben übernehmen |
| X | alles würfeln |
| H | senkrecht / waagerecht |
| R | Form: Balken / Ringe |
| E | PNG + JSON exportieren |
| T | Farbtestseite für den Drucker |
| S / L | JSON speichern / JSON oder PNG laden |
| Z / Y | Rückgängig / Wiederholen |

**Sperren:** Ein Klick auf das Schloss neben einem Regler hält seinen Wert beim Würfeln fest. Das Schloss neben einer
Überschrift sperrt die ganze Gruppe samt ihrem Zufallsbild. Von Hand lässt sich alles weiter ändern.

**Einzelne Balken umfärben:** Malfarbe wählen, dann in der Vorschau auf den Balken klicken. Bei Balken mit
Farbwechsel wird nur der angeklickte Abschnitt gefärbt. Rechtsklick stellt die automatische Farbe wieder her.
Wer die Farben neu würfelt (3 oder X), entfernt auch die gemalten.

### Parameter

Graue Regler ändern beim aktuellen Bild nichts. Wer sie bewegt, sieht unten im Fenster den Grund.

- **Aufteilung:** Anzahl, *Ungleichheit* (0 = alle gleich breit), Lücke. *Breiten* legt fest, wie ungleiche Balken
  verteilt sind: zufällig, von schmal nach breit oder in wiederkehrenden Gruppen.
- **Linie:** *Handanteil* 0 ergibt exakt gerade Balken. Darüber wirken Welligkeit und Zittern.
  Unruhige und runde Enden gehen auch bei geraden Balken, sind aber nur mit Passepartout sichtbar.
- **Farbe:** *Folge* (zufällig, der Reihe nach, Verlauf, Davis), *Mindestkontrast* zum Nachbarn, *Farbstreuung* um die Palettenfarben.
  *Davis* wählt jeden Balken mit Blick auf die letzten zwei bis fünf und meidet schnelle Wiederholungen.
  *Leitfarbe alle n Balken* lässt die erste Farbe im Takt wiederkehren, *Takt lockern* macht die Abstände unregelmäßig.
  *Anteil freie Farben* streut einzelne Farben ein, die nicht zur Palette gehören.
- **Farbwechsel:** wie viele Balken ihre Farbe wechseln, wie oft und wie unregelmäßig. *Übergang weich* gibt die Länge
  des Übergangs an, 0 ist eine harte Kante. *Anteil harte Wechsel* mischt harte und weiche Übergänge im selben Bild.
- **Format:** A6 bis A2 und freie Maße, *Passepartout* und *Beschnitt* getrennt schaltbar.
  Der Beschnitt kommt außen dazu und verschiebt das Bild nicht. Die rote Linie in der Vorschau ist die Schnittkante.

### Ringe

*Form* (R) schaltet zwischen Balken und einer Scheibe aus Ringen um. Der Start ist eine Scheibe in vier Vierteln.

![Ringe](docs/oberflaeche-ringe.png)

Die Regler der Balken gelten weiter: Anzahl, Ungleichheit und Lücke bestimmen die Ringe von innen nach außen, *Linie* macht
ihre Kanten unruhig, Farben und Harmonien wirken wie gewohnt. Anders ist nur:

- **Farbwechsel:** *Felder je Ring* teilt den Ring. Bei *Unregelmäßigkeit* 0 liegen die Grenzen aller Ringe übereinander.
  *Unruhige Enden* verschiebt sie einzeln, *Übergang weich* lässt die Farben ineinander laufen.
- **Scheibe:** *Durchmesser* (100 % füllt die kurze Seite), Lage der Mitte, *Größe innerer Kreis* im Vergleich zu den Ringen,
  *Drehung*, *Versatz je Ring* und *Felder verbinden* (benachbarte Felder bekommen dieselbe Farbe).
- Größere Scheiben schneidet das Passepartout ab.

Jede Form merkt sich ihre eigene Aufteilung, ihren Farbwechsel und die gemalten Felder. Die Android-App zeigt nur Balken.

### Harmonie

Die Farben werden aus einer Grundfarbe berechnet. Sie lässt sich im Farbrad, als Hex-Wert oder mit Reglern wählen
und kommt selbst immer im Farbvorrat vor. Acht Regeln stehen zur Wahl, hier jeweils mit derselben Grundfarbe `#C8452F`:

![Harmonien](docs/harmonien.png)

*Farbton-Fächer* fächert die Haupttöne auf, *Helligkeits-* und *Sättigungs-Spanne* stufen sie ab.
*Neutrale Farben* ergänzt ein getöntes Weiß, Schwarz und Grau. Gerechnet wird in OKLCH, die Regeln können deshalb
andere Farbpaare ergeben als ein klassischer Malkasten-Farbkreis. Statt der Harmonie geht auch eine der festen Paletten.

### Palette aus einem Bild

*Bild laden* (I) liest die Farben aus einem Foto oder Gemälde (JPG, PNG, GIF oder BMP). HEIC und WebP vorher als JPG speichern.
*Farben aus Bild* legt fest, wie viele Farben in die Palette kommen. Die größte Fläche gibt die erste Farbe, sie ist
auch die Leitfarbe. *Akzente* 0 geht nach der Fläche, höhere Werte holen auch kleine, auffällige Farbflecken herein.
Ein Klick ins Vorschaubild nimmt die Farbe an dieser Stelle als Malfarbe. Der Knopf *Quelle* wechselt zwischen fester
Palette, Harmonie und Bild. Gespeichert werden der Dateiname und höchstens 64 Farben, nicht das Bild selbst.

## Export

Dateien landen in `Stripes/exports/`. Alle Maße sind Millimeter, deshalb zeigen Vorschau und Druck dasselbe Bild.
Das PNG enthält die Auflösung, die sRGB-Kennung und alle Einstellungen, es lässt sich also selbst wieder laden.

| Format | Pixel bei 360 dpi | mit 3 mm Beschnitt |
| --- | --- | --- |
| A4 | 2976 × 4209 | 3061 × 4294 |
| A3 | 4209 × 5953 | 4294 × 6038 |
| A2 | 5953 × 8419 | 6038 × 8504 |

### Farbtestseite

*Farbtestseite* (T) schreibt eine A4-Seite mit allen Farben des Bilds, jeweils auch dunkler, heller, matter und kräftiger,
mit Hex-Werten. Auf dem Papier des späteren Bilds drucken und mit dem Bildschirm vergleichen. Trifft ein Nachbarfeld
die gewünschte Farbe besser, lässt sich dessen Hex-Wert als Grundfarbe oder Malfarbe eingeben. Die Linie unten ist
genau 100 mm lang, wenn der Drucker nicht skaliert.

### Serie

*Serie starten* erzeugt 2 bis 200 Bilder in einem eigenen Ordner, dazu `uebersicht.png` mit allen Bildern und ihren Nummern.

- *Neu: alles würfeln* oder *nur Varianten* mit unveränderten Reglern. Die Schlösser gelten in beiden Fällen, bei
  *nur Varianten* zählen die Gruppenschlösser.
- *PNG + JSON + Übersicht* schreibt jedes Bild in Druckgröße. *Nur Übersicht + JSON* geht viel schneller: Favoriten
  in der Übersicht aussuchen, ihre JSON-Datei mit L laden und mit E exportieren.
- *Serie abbrechen* hört nach dem laufenden Bild auf, die fertigen bleiben erhalten.

### Ohne Fenster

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
| ![](docs/beispiele/7-davis-leitfarbe.png) | ![](docs/beispiele/8-analog-stoerer.png) | |
| ![](docs/beispiele/9-ringe-viertel.png) | ![](docs/beispiele/10-ringe-versatz.png) | ![](docs/beispiele/11-ringe-weich.png) |

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `Stripes/` | Processing-Sketch: Fenster, Regler, Java2D-Zeichner, Export |
| `Stripes/data/palettes/` | Paletten als JSON. Eine weitere Datei hier erscheint beim nächsten Start (Platz ist für etwa zehn). |
| `stripecore/` | Java-Modul ohne Processing und AWT: Modell, Aufteilung, Farben, Kanten, PNG. Auch für die Android-App. |
| `android/` | [App](android/README.md), in der sich die Balken zu Musik bewegen |
| `stripecore/libs/wavecore.jar` | Paletten, Oklab, Noise und Schallanalyse aus [WaveGenerator](https://github.com/H3153nb3rg/WaveGenerator) |

Nach Änderungen an `stripecore`:

```
cd stripecore
./gradlew test installToSketch
```
