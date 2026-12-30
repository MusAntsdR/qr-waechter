# Datenschutzerklärung / Privacy Policy – QR-Wächter (`de.mustafa.qrwaechter`)

## Deutsch

**Kurzfassung:** QR-Wächter sammelt, speichert oder überträgt **null personenbezogene Daten**.

1. **Technisch unmöglicher Netzwerkzugriff:** Die App fordert im `AndroidManifest.xml` **keine `android.permission.INTERNET`-Berechtigung** an. Das Android-Betriebssystem unterbindet damit auf Systemebene jegliche Datenübertragung ins Internet.
2. **Berechtigungen:**
   - `CAMERA`: Wird ausschließlich lokal im Arbeitsspeicher verwendet, um QR-Codes über CameraX & ZXing zu erkennen. Es werden keine Fotos oder Videos gespeichert.
   - `VIBRATE`: Kurzes haptisches Feedback bei erfolgreichem Scan.
3. **Keine Tracker, keine Werbung, keine Cloud:** Es sind keinerlei Analyse-, Werbe- oder proprietäre Drittanbieter-SDKs (auch keine Google Play Services) enthalten.

---

## English

**Summary:** QR-Wächter collects, stores, or transmits **zero personal data**.

1. **Zero network access by design:** The application does **not** request `android.permission.INTERNET` in `AndroidManifest.xml`. The Android OS strictly prevents the app from making any network connection.
2. **Permissions:**
   - `CAMERA`: Used strictly locally in RAM via CameraX & ZXing Core to decode QR codes. No images or videos are saved.
   - `VIBRATE`: Short haptic feedback upon QR detection.
3. **No trackers, no ads, no proprietary blobs:** Built 100% with Free and Open Source Software (Jetpack Compose, CameraX, ZXing Core) without Google Play Services.
