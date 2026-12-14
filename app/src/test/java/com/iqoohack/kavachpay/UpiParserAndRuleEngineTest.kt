package com.iqoohack.kavachpay

import com.iqoohack.kavachpay.domain.RuleEngine
import com.iqoohack.kavachpay.domain.UpiParser
import com.iqoohack.kavachpay.ml.FeatureExtractor
import org.junit.Assert.*
import org.junit.Test

class UpiParserAndRuleEngineTest {

    private val engine = RuleEngine()

    @Test
    fun `genuine shop QR parses cleanly with zero risk`() {
        val raw = "upi://pay?pa=ganeshkirana@okaxis&pn=Shri%20Ganesh%20Kirana&mc=5411&am=150.00&cu=INR"
        val payload = UpiParser.parse(raw)
        assertTrue(payload.isValid)
        assertEquals("ganeshkirana", payload.user)
        assertEquals("okaxis", payload.handle)
        assertEquals("5411", payload.merchantCode)
        assertEquals(150.0, payload.amount!!, 0.01)

        val (score, signals) = engine.evaluate(payload)
        assertEquals(0, score)
        assertTrue(signals.isEmpty())
    }

    @Test
    fun `lookalike handle yb1 triggers high lookalike penalty`() {
        val raw = "upi://pay?pa=sharmastore@yb1&pn=Sharma%20Electronics&am=2500&cu=INR"
        val payload = UpiParser.parse(raw)
        val (score, signals) = engine.evaluate(payload)
        assertTrue(signals.any { it.name == "lookalike_handle" })
        assertTrue(score >= 40)
    }

    @Test
    fun `fake refund scam QR triggers high score`() {
        val raw = "upi://pay?pa=reward.claim99@paytrn&pn=Amazon%20Cashback&am=4999&tn=Claim%20refund%20receive%20money&mode=02"
        val payload = UpiParser.parse(raw)
        val (score, signals) = engine.evaluate(payload)
        assertTrue(score >= 80)
        assertTrue(signals.any { it.name == "lookalike_handle" })
        assertTrue(signals.any { it.name == "name_mismatch" })
        assertTrue(signals.any { it.name == "suspicious_keywords" })
        assertTrue(signals.any { it.name == "collect_pattern" })
    }

    @Test
    fun `duplicate pa parameter is flagged as tampering`() {
        val raw = "upi://pay?pa=good@okaxis&pa=bad@yb1&pn=Shop"
        val payload = UpiParser.parse(raw)
        assertTrue(payload.hasDuplicateParams)
        val (_, signals) = engine.evaluate(payload)
        assertTrue(signals.any { it.name == "duplicate_params" })
    }

    @Test
    fun `non-upi uri is rejected`() {
        assertFalse(UpiParser.isUpiUri("https://evil.example.com/pay"))
        val payload = UpiParser.parse("https://evil.example.com/pay")
        assertFalse(payload.isValid)
        val (score, _) = engine.evaluate(payload)
        assertEquals(90, score)
    }

    @Test
    fun `feature extractor produces 10 bounded floats`() {
        val payload = UpiParser.parse("upi://pay?pa=ganeshkirana@okaxis&pn=Shri%20Ganesh%20Kirana&mc=5411&am=150")
        val features = FeatureExtractor.extract(payload)
        assertEquals(10, features.size)
        assertTrue(features.all { it in 0f..1f })
        assertEquals(1.0f, features[4], 0.001f) // known handle
        assertEquals(0.0f, features[7], 0.001f) // mc present
    }
}
