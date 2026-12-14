package com.iqoohack.kavachpay.domain

import com.iqoohack.kavachpay.data.TxnAnomalyDetector
import com.iqoohack.kavachpay.data.TxnAnomalyReport
import com.iqoohack.kavachpay.ml.TfliteFraudDetector
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class RiskAnalyzer(
    private val ruleEngine: RuleEngine,
    private val mlDetector: TfliteFraudDetector,
    private val txnAnomalyDetector: TxnAnomalyDetector
) {
    suspend fun analyze(rawQr: String, stickerTampered: Boolean = false): RiskResult {
        val startNs = System.nanoTime()

        val payload = UpiParser.parse(rawQr)
        val (baseRuleScore, baseRuleSignals) = ruleEngine.evaluate(payload)

        val mlProb = if (payload.isValid) mlDetector.predictFraudProbability(payload) else 1.0f
        val mlScorePercent = (mlProb * 100f).roundToInt().coerceIn(0, 100)

        val txnReport = if (payload.isValid) {
            txnAnomalyDetector.evaluate(payload.vpa, payload.amount)
        } else {
            TxnAnomalyReport(0, false, emptyList())
        }

        val allSignals = (baseRuleSignals + txnReport.signals).toMutableList()
        var ruleScore = baseRuleScore

        if (stickerTampered) {
            ruleScore = min(100, ruleScore + 35)
            allSignals += RiskSignal(
                name = "sticker_tamper",
                points = 35,
                reasonEn = "Physical QR sticker border detected around quiet zone",
                reasonMr = "QR वर चिकटवलेल्या बनावट स्टिकरची कडा आढळली",
                reasonHi = "QR के ऊपर चिपके नकली स्टिकर का किनारा मिला",
                reasonTa = "QR மீது ஒட்டப்பட்ட போலி ஸ்டிக்கர் விளிம்பு கண்டறியப்பட்டது"
            )
        }

        val blended = (0.5 * ruleScore + 0.5 * mlScorePercent).roundToInt()
        val combined = min(100, max(blended, max(ruleScore, txnReport.score)))

        val level = when {
            combined >= 61 || ruleScore >= 61 || mlScorePercent >= 75 -> RiskLevel.HIGH
            combined >= 31 -> RiskLevel.CAUTION
            else -> RiskLevel.SAFE
        }

        if (mlScorePercent >= 70 && allSignals.none { it.name == "ml_pattern" }) {
            allSignals += RiskSignal(
                name = "ml_pattern",
                points = mlScorePercent / 2,
                reasonEn = "On-device AI model flagged suspicious VPA/amount pattern ($mlScorePercent%)",
                reasonMr = "ऑन-डिव्हाइस AI मॉडेलला संशयास्पद पॅटर्न आढळला ($mlScorePercent%)",
                reasonHi = "ऑन-डिवाइस AI मॉडल ने संदिग्ध पैटर्न पकड़ा ($mlScorePercent%)",
                reasonTa = "ஆன்-டிவைஸ் AI மாதிரி சந்தேகமான வடிவத்தைக் கண்டறிந்தது ($mlScorePercent%)"
            )
        }

        val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

        return RiskResult(
            payload = payload,
            finalScore = combined,
            ruleScore = ruleScore,
            mlScorePercent = mlScorePercent,
            txnAnomalyScore = txnReport.score,
            level = level,
            signals = allSignals,
            latencyMs = latencyMs,
            isHighNewPayeeTxn = txnReport.isHighNewPayee
        )
    }
}
