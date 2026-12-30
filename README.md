# 🛡️ QR-Wächter (`de.mustafa.qrwaechter`)

**100 % Offline Android QR-Scanner & Phishing-/Tracking-Wächter – ohne Werbung, ohne Google Play Services und technisch ohne `INTERNET`-Berechtigung.**

[![License: MIT](https://img.shields.io/badge/License-MIT-10b981.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-38bdf8.svg)](app/build.gradle.kts)
[![Internet Permission: NONE](https://img.shields.io/badge/INTERNET%20Permission-NONE%20(100%25%20Offline)-059669.svg)](app/src/main/AndroidManifest.xml)
[![FOSS: F-Droid Ready](https://img.shields.io/badge/FOSS-100%25%20F--Droid%20Ready-fbbf24.svg)](fdroid/de.mustafa.qrwaechter.yml)

- 🌐 **Download- & Projekt-Seite:** https://musantsdr.github.io/qr-waechter/
- 📦 **Direkt-Download (Signierte Release-APK `v1.0.0`):** https://github.com/MusAntsdR/qr-waechter/releases/latest

---

## Warum QR-Wächter?

Viele kostenlose QR-Scanner öffnen gescannte Links sofort ungeprüft im Browser, blenden Werbung ein oder funken im Hintergrund Standort- und Scan-Daten an Tracking-Server. Angreifer nutzen QR-Codes im Alltag (*„Quishing“* auf Parkautomaten, Ladesäulen, Paketen oder Aushängen), um gefälschte Bezahlseiten oder `.apk`-Schadsoftware unterzuschieben.

**QR-Wächter schaltet ein lokales Sicherheits-Schild davor:**
1. **Technisch null Datenabfluss:** Im [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) existiert **keine `android.permission.INTERNET`-Berechtigung**. Das Betriebssystem garantiert damit, dass kein einziges Byte dein Gerät über die App verlassen kann.
2. **Lokale Sicherheits- & Phishing-Analyse vor dem Öffnen ([`LinkSecurityAnalyzer.kt`](app/src/main/java/de/mustafa/qrwaechter/LinkSecurityAnalyzer.kt)):**
   - **Marken- & Banken-Imitation:** Warnt bei täuschend ähnlichen Phishing-Domains (Banken, PayPal, Paketdienste, Krypto, Cloud-Konten).
   - **Homograph- / Punycode-Erkennung (`xn--`):** Entlarvt gefälschte Sonderzeichen-Domains.
   - **URL-Tricks & Roh-IPs:** Erkennt `@`-Benutzernamen-Täuschungen in URLs, ungewöhnliche Ports und unverschlüsseltes `http://`.
   - **Harte Blockade gefährlicher Schemata:** Blockiert `javascript:`, `data:`, `vbscript:`, `file://`, `content://` und `intent://` sowie direkte ausführbare Downloads (`.apk`, `.exe`, `.msi`, `.scr`, `.ps1` u. a.).
   - **Kurzlink-Warnung:** Warnt vor verschleierten Weiterleitungen (`bit.ly`, `t.co`, `tinyurl.com`, `qrco.de` u. v. m.).
3. **Automatischer Tracking-Cleaner:** Entfernt bekannte Werbe- und Tracking-Parameter (`utm_*`, `fbclid`, `gclid`, `msclkid`, `igshid` usw.) auf Wunsch mit 1 Tippen vor dem Öffnen.
4. **WLAN- & Aktions-Transparenz:** Zeigt bei `WIFI:`-Codes SSID und Verschlüsselungstyp offen an, ohne sich ungefragt mit fremden Netzen zu verbinden.
5. **Manuelle Link-Prüfung & Taschenlampe:** Verdächtige Links aus SMS/Messengern können auch manuell eingefügt und offline geprüft werden.

---

## 🔐 Signatur & Verifikation (Offizielles Release)

Jede offizielle Release-APK ist mit dem dedizierten `4096`-Bit RSA Release-Schlüssel signiert:

- **Application ID:** `de.mustafa.qrwaechter`
- **Signing Certificate SHA-256 Fingerprint:**
  ```text
  09:42:5A:28:E0:E8:48:A9:3E:47:1C:DA:C1:95:11:01:47:93:42:E9:04:4E:DF:2C:F5:19:54:4B:40:A6:C5:12
  ```
- **Release-APK (`v1.0.0`, `1,96 MB`) SHA-256 Datei-Prüfsumme:**
  ```text
  11cabd6d24c460aaeb3ba11e5a961b2552b0867819119bbc64b39e908a8f4841  QR-Waechter-v1.0.0-release.apk
  ```

Prüfung per Android SDK `apksigner`:
```bash
apksigner verify --print-certs QR-Waechter-v1.0.0-release.apk
```

---

## 🛠️ Selbst bauen (100 % FOSS & Reproduzierbar / F-Droid-kompatibel)

QR-Wächter verwendet ausschließlich freie Open-Source-Bibliotheken (**Kotlin**, **Jetpack Compose**, **AndroidX CameraX**, **ZXing Core**) – ohne Google Play Services und mit deaktiviertem `dependenciesInfo`-Block.

```bash
# Unit-Tests ausführen
./gradlew testDebugUnitTest

# Unsignierte / eigene Release-APK bauen
./gradlew assembleRelease
```
*(Optional: Wenn lokal eine nicht eingecheckte `keystore.properties` vorhanden ist, signiert Gradle den `release`-Build automatisch.)*

---

## 🌍 English Summary (for F-Droid & International Users)

**QR-Wächter (QR Guardian)** is a native, 100% offline Android QR scanner and anti-phishing / anti-tracking link inspector built with **Kotlin, Jetpack Compose, CameraX, and ZXing Core**.

- **Zero `INTERNET` permission** in `AndroidManifest.xml` — mathematically zero telemetry or data leaks.
- Inspects URLs locally for **brand impersonation, IDN/Punycode (`xn--`), `@`-credential tricks, raw IPs, URL shorteners, executable payloads (`.apk`/`.exe`), and dangerous schemes (`javascript:`, `intent:`, `file:`)** before you open anything.
- **Built-in Tracker Cleaner** strips `utm_*`, `fbclid`, `gclid`, `msclkid`, `igshid`, and more.
- **100% FOSS**, MIT-licensed, `dependenciesInfo` disabled, Fastlane metadata included in [`fastlane/metadata/android/`](fastlane/metadata/android/).
