package de.mustafa.qrwaechter

import org.junit.Assert.*
import org.junit.Test

class LinkSecurityAnalyzerTest {

    @Test
    fun blocksJavascriptAndIntentSchemes() {
        val js = LinkSecurityAnalyzer.analyze("javascript:alert(1)")
        assertEquals(RiskLevel.DANGER, js.riskLevel)
        assertFalse(js.allowOpen)

        val intent = LinkSecurityAnalyzer.analyze("intent://scan/#Intent;scheme=zxing;end")
        assertEquals(RiskLevel.DANGER, intent.riskLevel)
        assertFalse(intent.allowOpen)
    }

    @Test
    fun detectsAtSignPhishingAndIpUrls() {
        val atPhish = LinkSecurityAnalyzer.analyze("https://www.paypal.com@evil-login.xyz/auth")
        assertEquals(RiskLevel.DANGER, atPhish.riskLevel)
        assertTrue(atPhish.requireExtraConfirm)

        val ipUrl = LinkSecurityAnalyzer.analyze("http://185.220.101.4/update.apk")
        assertEquals(RiskLevel.DANGER, ipUrl.riskLevel)
        assertTrue(ipUrl.findings.any { it.isCritical })
    }

    @Test
    fun detectsHomographAndBrandImpersonation() {
        // Kyrillisches 'а' in аpple.com
        val homograph = LinkSecurityAnalyzer.analyze("https://xn--pple-43d.com/login")
        assertEquals(RiskLevel.DANGER, homograph.riskLevel)

        val fakeSparkasse = LinkSecurityAnalyzer.analyze("https://sparkasse-sicherheit.top/tan")
        assertEquals(RiskLevel.DANGER, fakeSparkasse.riskLevel)
    }

    @Test
    fun warnsOnShortenersAndStripsTrackers() {
        val shortLink = LinkSecurityAnalyzer.analyze("https://bit.ly/3xTest")
        assertEquals(RiskLevel.CAUTION, shortLink.riskLevel)
        assertTrue(shortLink.allowOpen)

        val tracked = LinkSecurityAnalyzer.analyze("https://example.org/artikel?id=42&utm_source=qr&fbclid=123")
        assertEquals(RiskLevel.SAFE, tracked.riskLevel)
        assertEquals("https://example.org/artikel?id=42", tracked.cleanedUrl)
    }

    @Test
    fun parsesWifiSafely() {
        val wifi = LinkSecurityAnalyzer.analyze("WIFI:T:WPA;S:MeinNetz;P:geheim;;")
        assertEquals(ContentKind.WIFI, wifi.kind)
        assertEquals(RiskLevel.SAFE, wifi.riskLevel)
        assertFalse(wifi.allowOpen)
    }
}
