package de.mustafa.qrwaechter

import java.net.IDN
import java.net.URI
import java.util.Locale

enum class RiskLevel {
    SAFE,
    CAUTION,
    DANGER
}

enum class ContentKind {
    URL,
    WIFI,
    ACTION_URI,
    DANGEROUS_URI,
    TEXT
}

data class SecurityFinding(
    val isWarning: Boolean,
    val isCritical: Boolean,
    val message: String
)

data class SecurityReport(
    val rawContent: String,
    val kind: ContentKind,
    val riskLevel: RiskLevel,
    val headline: String,
    val primaryTarget: String,
    val cleanedUrl: String?,
    val allowOpen: Boolean,
    val requireExtraConfirm: Boolean,
    val findings: List<SecurityFinding>
)

object LinkSecurityAnalyzer {

    private val hardBlockedSchemes = setOf(
        "javascript", "data", "vbscript", "file", "content", "intent"
    )

    private val actionSchemes = setOf(
        "tel", "sms", "smsto", "mms", "mailto", "geo", "market", "upi", "bitcoin"
    )

    private val urlShorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "buff.ly",
        "rb.gy", "cutt.ly", "shorturl.at", "rebrand.ly", "s.id", "tiny.cc",
        "qrco.de", "qr.codes", "me-qr.com", "u.to", "clck.ru", "v.gd", "x.co",
        "lnkd.in", "db.tt", "adf.ly", "bc.vc", "short.io", "t.ly"
    )

    private val suspiciousTlds = setOf(
        "xyz", "top", "click", "tk", "ml", "ga", "cf", "gq", "loan",
        "icu", "buzz", "work", "support", "zip", "mov", "kim", "men", "rest"
    )

    private val executableExtensions = listOf(
        ".apk", ".exe", ".bat", ".cmd", ".scr", ".msi", ".ps1", ".vbs", ".sh", ".jar"
    )

    private val impersonatedBrands = mapOf(
        "paypal" to setOf("paypal.com", "paypal.de"),
        "sparkasse" to setOf("sparkasse.de"),
        "volksbank" to setOf("vr.de", "volksbank.de"),
        "postbank" to setOf("postbank.de"),
        "commerzbank" to setOf("commerzbank.de"),
        "deutschebank" to setOf("db.com", "deutsche-bank.de"),
        "dhl" to setOf("dhl.de", "dhl.com"),
        "telekom" to setOf("telekom.de", "t-online.de"),
        "vodafone" to setOf("vodafone.de", "vodafone.com"),
        "amazon" to setOf("amazon.de", "amazon.com", "amzn.to"),
        "apple" to setOf("apple.com", "icloud.com"),
        "google" to setOf("google.com", "google.de", "accounts.google.com"),
        "microsoft" to setOf("microsoft.com", "live.com", "office.com"),
        "whatsapp" to setOf("whatsapp.com", "wa.me"),
        "instagram" to setOf("instagram.com"),
        "binance" to setOf("binance.com"),
        "metamask" to setOf("metamask.io")
    )

    private val trackingParamPrefixes = listOf(
        "utm_", "fbclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid",
        "yclid", "igshid", "ref_src", "spm"
    )

    fun analyze(rawInput: String): SecurityReport {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return SecurityReport(
                rawContent = trimmed,
                kind = ContentKind.TEXT,
                riskLevel = RiskLevel.SAFE,
                headline = "Leerer Inhalt",
                primaryTarget = "-",
                cleanedUrl = null,
                allowOpen = false,
                requireExtraConfirm = false,
                findings = emptyList()
            )
        }

        if (trimmed.startsWith("WIFI:", ignoreCase = true)) {
            return analyzeWifi(trimmed)
        }

        val schemeMatch = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):").find(trimmed)
        val scheme = schemeMatch?.groupValues?.get(1)?.lowercase(Locale.ROOT)

        if (scheme != null && scheme in hardBlockedSchemes) {
            return SecurityReport(
                rawContent = trimmed,
                kind = ContentKind.DANGEROUS_URI,
                riskLevel = RiskLevel.DANGER,
                headline = "Gefährliches Schema blockiert ($scheme:)",
                primaryTarget = "$scheme:// (Ausführung gesperrt)",
                cleanedUrl = null,
                allowOpen = false,
                requireExtraConfirm = true,
                findings = listOf(
                    SecurityFinding(
                        isWarning = true,
                        isCritical = true,
                        message = "Das Schema „$scheme:“ kann Skripte, lokale Dateien oder fremde App-Umleitungen auslösen und wird nicht geöffnet."
                    )
                )
            )
        }

        if (scheme != null && scheme in actionSchemes) {
            return SecurityReport(
                rawContent = trimmed,
                kind = ContentKind.ACTION_URI,
                riskLevel = RiskLevel.CAUTION,
                headline = "Direkt-Aktion erkannt ($scheme:)",
                primaryTarget = trimmed.removePrefix("$scheme:").trimStart('/'),
                cleanedUrl = null,
                allowOpen = true,
                requireExtraConfirm = true,
                findings = listOf(
                    SecurityFinding(
                        isWarning = true,
                        isCritical = false,
                        message = "Dieser QR-Code startet eine Aktion ($scheme) – z. B. Anruf, SMS, Zahlung oder App-Store. Prüfe das Ziel genau."
                    )
                )
            )
        }

        // Prüfe auf HTTP/HTTPS oder Domain ohne Schema (z. B. "example.com/pfad")
        val normalizedUrl = when {
            scheme == "http" || scheme == "https" -> trimmed
            scheme == null && looksLikeBareDomain(trimmed) -> "https://$trimmed"
            scheme != null -> {
                return SecurityReport(
                    rawContent = trimmed,
                    kind = ContentKind.DANGEROUS_URI,
                    riskLevel = RiskLevel.DANGER,
                    headline = "Unbekanntes App-Schema ($scheme:)",
                    primaryTarget = trimmed,
                    cleanedUrl = null,
                    allowOpen = false,
                    requireExtraConfirm = true,
                    findings = listOf(
                        SecurityFinding(
                            isWarning = true,
                            isCritical = true,
                            message = "Unbekannte App-Umleitung „$scheme:“ erkannt. Aus Sicherheitsgründen blockiert."
                        )
                    )
                )
            }
            else -> {
                return SecurityReport(
                    rawContent = trimmed,
                    kind = ContentKind.TEXT,
                    riskLevel = RiskLevel.SAFE,
                    headline = "Reiner Text (kein Link)",
                    primaryTarget = "Nur Textinhalt",
                    cleanedUrl = null,
                    allowOpen = false,
                    requireExtraConfirm = false,
                    findings = listOf(
                        SecurityFinding(
                            isWarning = false,
                            isCritical = false,
                            message = "Kein ausführbarer Link erkannt. Kann sicher gelesen oder kopiert werden."
                        )
                    )
                )
            }
        }

        return analyzeWebUrl(trimmed, normalizedUrl)
    }

    private fun analyzeWifi(raw: String): SecurityReport {
        val ssid = Regex("S:([^;]*)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1).orEmpty()
        val type = Regex("T:([^;]*)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1).orEmpty()
        val pass = Regex("P:([^;]*)", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.get(1).orEmpty()

        val target = if (ssid.isNotBlank()) "WLAN: $ssid" else "WLAN-Konfiguration"
        val findings = mutableListOf(
            SecurityFinding(false, false, "Netzwerkname (SSID): ${ssid.ifBlank { "(unbekannt)" }}"),
            SecurityFinding(false, false, "Verschlüsselung: ${type.ifBlank { "Offen / Keine" }}")
        )
        if (pass.isNotBlank()) {
            findings.add(SecurityFinding(false, false, "Passwort erkannt (wird nicht automatisch verbunden)."))
        }

        return SecurityReport(
            rawContent = raw,
            kind = ContentKind.WIFI,
            riskLevel = RiskLevel.SAFE,
            headline = "WLAN-Zugangsdaten",
            primaryTarget = target,
            cleanedUrl = null,
            allowOpen = false,
            requireExtraConfirm = false,
            findings = findings
        )
    }

    private fun analyzeWebUrl(raw: String, normalizedUrl: String): SecurityReport {
        val findings = mutableListOf<SecurityFinding>()
        var hasCritical = false
        var hasWarning = false

        val uri = try {
            URI(normalizedUrl)
        } catch (_: Exception) {
            return SecurityReport(
                rawContent = raw,
                kind = ContentKind.URL,
                riskLevel = RiskLevel.DANGER,
                headline = "Ungültige oder manipulierte URL",
                primaryTarget = raw,
                cleanedUrl = null,
                allowOpen = false,
                requireExtraConfirm = true,
                findings = listOf(
                    SecurityFinding(
                        isWarning = true,
                        isCritical = true,
                        message = "Die URL konnte nicht sauber geparst werden (möglicher Verschleierungsversuch)."
                    )
                )
            )
        }

        val scheme = (uri.scheme ?: "").lowercase(Locale.ROOT)
        val rawAuthority = uri.rawAuthority ?: ""
        val host = (uri.host ?: "").lowercase(Locale.ROOT)
        val path = (uri.rawPath ?: "").lowercase(Locale.ROOT)
        val port = uri.port

        if (host.isBlank()) {
            return SecurityReport(
                rawContent = raw,
                kind = ContentKind.URL,
                riskLevel = RiskLevel.DANGER,
                headline = "Fehlende Ziel-Domain",
                primaryTarget = raw,
                cleanedUrl = null,
                allowOpen = false,
                requireExtraConfirm = true,
                findings = listOf(
                    SecurityFinding(true, true, "Es konnte keine gültige Ziel-Domain ermittelt werden.")
                )
            )
        }

        // 1. Eingebettete Zugangsdaten / @-Phishing-Trick
        if (rawAuthority.contains("@") || uri.rawUserInfo != null) {
            hasCritical = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = true,
                    message = "Phishing-Trick mit „@“ erkannt: Alles vor dem „@“ ist Täuschung – echtes Ziel ist „$host“!"
                )
            )
        }

        // 2. HTTP statt HTTPS
        if (scheme == "http") {
            hasWarning = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = false,
                    message = "Unverschlüsseltes HTTP: Verbindung kann mitgelesen oder unterwegs verändert werden."
                )
            )
        } else {
            findings.add(
                SecurityFinding(
                    isWarning = false,
                    isCritical = false,
                    message = "Verschlüsseltes HTTPS-Protokoll."
                )
            )
        }

        // 3. IP-Adresse statt Domain
        if (isIpAddress(host)) {
            hasCritical = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = true,
                    message = "Direkte IP-Adresse ($host) statt Domainname – sehr untypisch für seriöse Dienste."
                )
            )
        }

        // 4. Homograph / Punycode / Gemischte Unicode-Schriften
        val asciiHost = try {
            IDN.toASCII(host).lowercase(Locale.ROOT)
        } catch (_: Exception) {
            host
        }
        if (asciiHost.contains("xn--") || hasMixedScripts(host)) {
            hasCritical = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = true,
                    message = "Homograph-/Punycode-Alarm: Die Domain nutzt versteckte Sonderzeichen ($asciiHost), um echte Marken zu imitieren!"
                )
            )
        }

        // 5. URL-Shortener / Versteckte Umleitung
        val matchedShortener = urlShorteners.firstOrNull { asciiHost == it || asciiHost.endsWith(".$it") }
        if (matchedShortener != null) {
            hasWarning = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = false,
                    message = "Kurzlink / Umleitungsdienst ($matchedShortener): Das echte Endziel ist hinter diesem Link versteckt."
                )
            )
        }

        // 6. Gefährliche Dateiendungen (APK, EXE, etc.)
        val matchedExt = executableExtensions.firstOrNull { path.endsWith(it) }
        if (matchedExt != null) {
            hasCritical = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = true,
                    message = "Direkter Download einer ausführbaren Datei ($matchedExt) erkannt – hohe Malware-Gefahr!"
                )
            )
        }

        // 7. Marken-Imitation prüfen
        val brandWarning = checkBrandImpersonation(asciiHost)
        if (brandWarning != null) {
            hasCritical = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = true,
                    message = brandWarning
                )
            )
        }

        // 8. Verdächtige Top-Level-Domain
        val tld = asciiHost.substringAfterLast('.', "")
        if (tld in suspiciousTlds) {
            hasWarning = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = false,
                    message = "Auffällige Endung „.$tld“ – wird überdurchschnittlich oft für Phishing/Spam genutzt."
                )
            )
        }

        // 9. Ungewöhnlicher Port
        if (port != -1 && port != 80 && port != 443) {
            hasCritical = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = true,
                    message = "Ungewöhnlicher Netzwerk-Port (:$port) angegeben."
                )
            )
        }

        // 10. Viele Subdomains oder extreme Länge
        val labels = asciiHost.split('.').filter { it.isNotBlank() }
        if (labels.size >= 4 && !isIpAddress(host)) {
            hasWarning = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = false,
                    message = "Viele Subdomains (${labels.size} Ebenen) – wird oft genutzt, um die echte Hauptdomain zu verschleiern."
                )
            )
        }
        if (normalizedUrl.length > 220) {
            hasWarning = true
            findings.add(
                SecurityFinding(
                    isWarning = true,
                    isCritical = false,
                    message = "Sehr lange URL (${normalizedUrl.length} Zeichen) – mögliche versteckte Weiterleitungs- oder Tracking-Parameter."
                )
            )
        }

        // 11. Tracking-Parameter bereinigen
        val (cleanedUrl, removedTrackers) = stripTrackingParams(uri)
        if (removedTrackers > 0) {
            findings.add(
                SecurityFinding(
                    isWarning = false,
                    isCritical = false,
                    message = "$removedTrackers Tracking-Parameter erkannt (kann sauber ohne Tracker geöffnet/kopiert werden)."
                )
            )
        }

        val riskLevel = when {
            hasCritical -> RiskLevel.DANGER
            hasWarning -> RiskLevel.CAUTION
            else -> RiskLevel.SAFE
        }

        val headline = when (riskLevel) {
            RiskLevel.SAFE -> "Unauffälliger Web-Link"
            RiskLevel.CAUTION -> "Vorsicht – bitte Ziel prüfen"
            RiskLevel.DANGER -> "Hohes Risiko / Phishing-Verdacht!"
        }

        return SecurityReport(
            rawContent = raw,
            kind = ContentKind.URL,
            riskLevel = riskLevel,
            headline = headline,
            primaryTarget = asciiHost,
            cleanedUrl = cleanedUrl,
            allowOpen = true,
            requireExtraConfirm = riskLevel == RiskLevel.DANGER,
            findings = findings
        )
    }

    private fun looksLikeBareDomain(text: String): Boolean {
        if (text.contains(' ') || text.contains('\n')) return false
        return Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(/.*)?$").matches(text)
    }

    private fun isIpAddress(host: String): Boolean {
        val ipv4 = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
        return ipv4.matches(host) || host.contains(':') || host.startsWith("0x", ignoreCase = true)
    }

    private fun hasMixedScripts(host: String): Boolean {
        var hasLatin = false
        var hasNonLatinLetter = false
        for (ch in host) {
            if (!ch.isLetter()) continue
            val block = Character.UnicodeBlock.of(ch)
            if (block == Character.UnicodeBlock.BASIC_LATIN ||
                block == Character.UnicodeBlock.LATIN_1_SUPPLEMENT ||
                block == Character.UnicodeBlock.LATIN_EXTENDED_A ||
                block == Character.UnicodeBlock.LATIN_EXTENDED_B
            ) {
                hasLatin = true
            } else {
                hasNonLatinLetter = true
            }
        }
        return hasLatin && hasNonLatinLetter
    }

    private fun checkBrandImpersonation(asciiHost: String): String? {
        for ((brand, officialDomains) in impersonatedBrands) {
            if (!asciiHost.contains(brand)) continue
            val isOfficial = officialDomains.any { official ->
                asciiHost == official || asciiHost.endsWith(".$official")
            }
            if (!isOfficial) {
                return "Mögliche Marken-Fälschung: Enthält „$brand“, gehört aber zur fremden Domain „$asciiHost“!"
            }
        }
        return null
    }

    private fun stripTrackingParams(uri: URI): Pair<String, Int> {
        val rawQuery = uri.rawQuery ?: return uri.toString() to 0
        val parts = rawQuery.split('&').filter { it.isNotBlank() }
        var removed = 0
        val kept = parts.filter { param ->
            val key = param.substringBefore('=').lowercase(Locale.ROOT)
            val isTracker = trackingParamPrefixes.any { prefix ->
                if (prefix.endsWith("_")) key.startsWith(prefix) else key == prefix
            }
            if (isTracker) {
                removed++
                false
            } else {
                true
            }
        }
        if (removed == 0) return uri.toString() to 0

        val newQuery = if (kept.isEmpty()) null else kept.joinToString("&")
        val rebuilt = URI(
            uri.scheme,
            uri.rawAuthority,
            uri.rawPath,
            newQuery,
            uri.rawFragment
        ).toString()
        return rebuilt to removed
    }
}
