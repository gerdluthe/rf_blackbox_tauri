# Rotorflight Log Analyzer

Offline-Auswertung von Rotorflight-Blackbox-Logs (`.bbl`) für RC-Helikopter. Die App liest das Log direkt ein, findet Auffälligkeiten bei Heck, Governor, Antrieb, Akku, Servos und Vibrationen und sagt, welchen Parameter du als Nächstes ändern kannst.

Alles läuft lokal auf dem Gerät: kein Server, keine Anmeldung, kein Internet nötig.

![Standard- und Experten-Ansicht, Desktop und Handy](docs/screenshot.png)

## Download

Fertige Versionen gibt es unter [Releases](../../releases):

| Datei | System |
|---|---|
| `RFLogAnalyzer-Setup.exe` | Windows, Installer |
| `RFLogAnalyzer-portable.exe` | Windows, ohne Installation |
| `RFLogAnalyzer-macOS.dmg` | macOS (Intel und Apple Silicon) |
| `RFLogAnalyzer.apk` | Android |

Die Web-Version `www/index.html` läuft auch ohne Installation in jedem aktuellen Browser.

**macOS:** Die App ist nicht von Apple notarisiert. Beim ersten Start per Rechtsklick → Öffnen starten, oder unter Systemeinstellungen → Datenschutz & Sicherheit „Trotzdem öffnen" wählen. Alternativ im Terminal:

```
xattr -cr "/Applications/Rotorflight Log Analyzer.app"
```

## Bedienung

1. „Log-Datei wählen" antippen und eine oder mehrere `.bbl`-Dateien auswählen.
2. Die **Standard-Ansicht** zeigt in einfachen Worten, was gut läuft und was nicht, und nennt genau einen nächsten Schritt: was am Heli zu prüfen ist, welche Einstellung du änderst und wo sie im Configurator steht.
3. Oben rechts auf **Experte** umschalten für Messwerte, Diagramme, alle Vorschläge und Hintergrundwissen zu jedem Befund. Die App merkt sich die Ansicht.
4. Immer nur einen Parameter pro Flug ändern und das nächste Log öffnen. Der Vergleich mit dem Flug davor zeigt, ob es geholfen hat.

Die Zellenzahl wird automatisch erkannt. Bei Bedarf in der Experten-Ansicht oben unter „Zellen" fest einstellen.

## Logs am Handy direkt vom Heli holen (Android)

In der Android-App gibt es oben den Knopf „Heli per USB". Regler per OTG-Kabel ans Handy anschließen, dann:

1. „Heli per USB" antippen. Die App zeigt den Regler und seinen Modus.
2. Im seriellen Modus „In Massenspeicher-Modus schalten" antippen. Der Regler startet als Laufwerk neu.
3. „Log vom Laufwerk öffnen" und im Dateidialog das USB-Laufwerk wählen.

Erscheint das Laufwerk nicht, meldet „USB neu verbinden" den Regler neu an, wie Abziehen und Wiederanstecken (ohne Root). Bei vielen Oppo- und OnePlus-Handys muss außerdem die OTG-Verbindung in den Einstellungen eingeschaltet sein.

## Was ausgewertet wird

- **Heck:** Pendeln im Schwebeflug, Einrasten nach Gier-Stopps, Servo am Anschlag, Ursache des Pendelns (Regelkreis oder äußere Anregung)
- **Regelung:** Sprungantwort und Frequenzgang je Achse, Resonanzen, Stör-Empfindlichkeit
- **Flugmodus:** Abschnitte im Winkel-, Horizont- oder Rettungsmodus werden erkannt und bei Roll/Nick nicht als Regelfehler gewertet
- **Governor:** Hochlauf, Drehzahl-Band, Überschwinger, Pendeln, Reaktion auf Kollektiv-Wechsel, Vorschläge für die Governor-PIDs
- **Antrieb und ESC:** Leistungsreserve, Temperatur
- **Akku:** Spannungseinbruch, Verbrauch, Innenwiderstand je Zelle
- **Vibration:** Spektrum vor und nach den Filtern, Rotor-Harmonische (1P, 2P …), Heckrotor-Erkennung, Filter-Karte mit aktuellen und vorgeschlagenen Filtern
- **PID & Filter:** aktuelle Werte und Vorschläge in der Darstellung des Rotorflight Configurators, dazu die fertigen CLI-Befehle
- **Verlauf:** Kennzahlen aller Flüge eines Helis mit Trenddiagrammen, Export und Import als JSON
- **Bericht:** Auswertung in der gewählten Ansicht als eigenständige HTML-Datei speichern

## Hinweise und Grenzen

- Die Vorschläge sind Hinweise aus den Messdaten, keine Garantie. Änderungen in kleinen Schritten testen.
- Die CLI-Parameternamen sind gegen den Rotorflight-Quellcode 4.5 und 4.6 geprüft.
- Getestet mit Logs von Rotorflight 4.5 und 4.6.
- Der Verlauf wird nur auf dem jeweiligen Gerät gespeichert. Zum Übertragen auf ein anderes Gerät „Verlauf exportieren" nutzen.

## Selbst bauen

Die Builds laufen über GitHub Actions (`.github/workflows/windows.yml`):

- Jeder Push auf `main` baut Windows, macOS und Android. Die Dateien liegen dann unter Actions als Artifacts.
- Ein Release entsteht durch einen Tag:

  ```
  git push
  git tag v3.0.0
  git push origin v3.0.0
  ```

  Erst pushen, dann den Tag setzen, sonst baut GitHub den alten Stand.

Lokal (Windows oder macOS): Node 18 oder neuer und Rust (rustup) installieren, dann

```
npm install
npx tauri icon icon.png
npx tauri build
```

Android: Der Ordner `android-app` enthält nur die Capacitor-Konfiguration. `www/index.html` wird im Workflow automatisch hineinkopiert, es gibt also eine einzige Quelle für alle Plattformen.

## Projektaufbau

| Pfad | Inhalt |
|---|---|
| `www/index.html` | die komplette App in einer Datei (Decoder, Analyse, Oberfläche) |
| `src-tauri/` | Desktop-Hülle für Windows und macOS (Tauri 2) |
| `android-app/` | Android-Hülle (Capacitor), in `native/` das USB-Modul für „Heli per USB" |
| `.github/workflows/` | Build- und Release-Workflow |
| `docs/` | Bilder für diese Seite |

## Versionen

Die Versionsnummer steht oben in der App. Jede Änderung zählt die mittlere Stelle hoch (2.6.0, 2.7.0 …). Was sich geändert hat, steht bei den [Releases](../../releases).
