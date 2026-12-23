# Stripes für Android

Die Streifen im Vollbild, bewegt von Musik und Geräuschen aus dem Mikrofon. Berechnung und Bewegung liegen im Modul
[`stripecore`](../stripecore), das auch das Desktop-Programm benutzt.

## Was sich bewegt

| Schall | Wirkung |
| --- | --- |
| Bass | einzelne Balken werden breiter, die anderen machen Platz. Welche das sind, ändert sich langsam. |
| Schläge | eine helle, breite Welle läuft von Balken zu Balken |
| Mitten | Farbwechsel gleiten am Balken entlang (nur bei Bildern mit Farbwechsel) |
| Höhen | Balken schimmern, etwa gleich viele heller wie dunkler |

Ohne Schall atmen die Balken leicht.

## Bedienung

| Geste | Aktion |
| --- | --- |
| Wischen links / rechts | nächstes / voriges Bild |
| Doppeltippen | alles würfeln |
| Lange drücken | Menü: nur neue Farben, Rand, Bild laden, Stärke der Reaktion, Mikrofon, Empfindlichkeit, Info |

**Bilder vom Desktop:** im Menü „Bild laden" eine JSON-Datei oder ein exportiertes PNG aus `Stripes/exports/` wählen.
Das Bild wird an die Form des Bildschirms angepasst, die kurze Seite behält ihr Maß.

**Mitgelieferte Bilder** liegen als JSON in `app/src/main/assets/presets/`, sortiert nach Dateiname. Weitere einfach dazulegen.

Der Ton wird nur auf dem Gerät ausgewertet und nicht gespeichert. Die App hat keinen Internetzugriff.

## Bauen

1. Android Studio öffnen, *Open* → den Ordner `android/` wählen (nicht das Repo-Hauptverzeichnis).
2. Gradle-Sync abwarten. `stripecore` erscheint als zweites Modul.
3. Handy mit aktiviertem USB-Debugging anschließen, *Run*.

Ohne Android Studio: `./gradlew assembleRelease` (braucht ein Android-SDK, Pfad in `local.properties`). Die APK liegt dann in
`app/build/outputs/apk/release/`. Sie ist mit dem Debug-Schlüssel des Rechners signiert und lässt sich direkt installieren.

Mindestversion Android 8 (API 26).
