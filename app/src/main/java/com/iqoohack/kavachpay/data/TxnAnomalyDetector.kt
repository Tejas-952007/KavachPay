package com.iqoohack.kavachpay.data

import com.iqoohack.kavachpay.domain.RiskSignal
import java.util.Calendar
import kotlin.math.min
import kotlin.math.sqrt

data class TxnAnomalyReport(
    val score: Int,
    val isHighNewPayee: Boolean,
    val signals: List<RiskSignal>
)

class TxnAnomalyDetector(private val dao: TxnDao) {

    suspend fun evaluate(
        payeeVpa: String,
        amount: Double?,
        nowMs: Long = System.currentTimeMillis()
    ): TxnAnomalyReport {
        val signals = mutableListOf<RiskSignal>()
        var isHighNewPayee = false

        val recent = dao.getRecentSnapshot()
        val isNewPayee = dao.countForPayee(payeeVpa) == 0
        val txnsLast10Min = dao.countSince(nowMs - 10 * 60 * 1000L)

        if (txnsLast10Min >= 3) {
            signals += RiskSignal(
                name = "high_velocity",
                points = 25,
                reasonEn = "Rapid transfer burst: $txnsLast10Min transactions in last 10 mins",
                reasonMr = "अवघ्या १० मिनिटांत $txnsLast10Min व्यवहार — वेगवान व्यवहार धोका",
                reasonHi = "पिछले 10 मिनट में $txnsLast10Min लेनदेन — तेज़ ट्रांसफर जोखिम",
                reasonTa = "கடந்த 10 நிமிடங்களில் $txnsLast10Min பரிவர்த்தனைகள் — வேக எச்சரிக்கை"
            )
        }

        if (amount != null && amount > 0.0 && recent.size >= 3) {
            val amounts = recent.map { it.amount }
            val mean = amounts.average()
            val variance = amounts.map { (it - mean) * (it - mean) }.average()
            val stdDev = sqrt(variance)

            if (isNewPayee && mean > 0 && amount > mean * 5.0) {
                isHighNewPayee = true
                signals += RiskSignal(
                    name = "new_payee_5x",
                    points = 35,
                    reasonEn = "New payee + ₹${amount.toInt()} is >5x your ₹${mean.toInt()} average",
                    reasonMr = "नवीन व्यक्तीला तुमच्या सरासरी (₹${mean.toInt()}) पेक्षा ५ पटीहून अधिक रक्कम",
                    reasonHi = "नए व्यक्ति को आपके औसत (₹${mean.toInt()}) से 5 गुना अधिक राशि",
                    reasonTa = "புதிய நபருக்கு உங்கள் சராசரியை விட 5 மடங்கு அதிக தொகை"
                )
            } else if (stdDev > 1.0 && (amount - mean) / stdDev > 2.5) {
                signals += RiskSignal(
                    name = "amount_zscore",
                    points = 20,
                    reasonEn = "Unusual amount spike compared to your local history",
                    reasonMr = "तुमच्या नेहमीच्या व्यवहारापेक्षा असामान्य मोठी रक्कम",
                    reasonHi = "आपके सामान्य इतिहास की तुलना में असामान्य बड़ी राशि",
                    reasonTa = "உங்கள் வழக்கத்தை விட அசாதாரணமான பெரிய தொகை"
                )
            }
        } else if (isNewPayee && amount != null && amount >= 10000.0) {
            isHighNewPayee = true
            signals += RiskSignal(
                name = "new_payee_high",
                points = 30,
                reasonEn = "High amount (₹${amount.toInt()}) to a first-time payee",
                reasonMr = "पहिल्यांदाच पैसे पाठवताना मोठी रक्कम (₹${amount.toInt()})",
                reasonHi = "पहली बार भुगतान में बड़ी राशि (₹${amount.toInt()})",
                reasonTa = "முதல் முறையாக பெரிய தொகை (₹${amount.toInt()}) அனுப்புகிறீர்கள்"
            )
        }

        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        if (hour in 0..4 && amount != null && amount >= 2000.0) {
            signals += RiskSignal(
                name = "late_night_high",
                points = 15,
                reasonEn = "Late-night high-value transfer (${hour}:00 hrs)",
                reasonMr = "रात्री उशिरा मोठा व्यवहार — कृपया काळजी घ्या",
                reasonHi = "देर रात बड़ा लेनदेन — कृपया सावधान रहें",
                reasonTa = "நள்ளிரவு பெரிய பரிவர்த்தனை — கவனமாக இருக்கவும்"
            )
        }

        return TxnAnomalyReport(
            score = min(100, signals.sumOf { it.points }),
            isHighNewPayee = isHighNewPayee,
            signals = signals
        )
    }

    suspend fun seedDemoHistoryIfEmpty() {
        if (dao.getRecentSnapshot().isNotEmpty()) return
        val now = System.currentTimeMillis()
        val samples = listOf(
            TxnEntity(payeeVpa = "ganeshkirana@okaxis", payeeName = "Shri Ganesh Kirana", amount = 180.0, timestampMs = now - 86_400_000L * 3),
            TxnEntity(payeeVpa = "sagartea@ybl", payeeName = "Sagar Tea Stall", amount = 40.0, timestampMs = now - 86_400_000L * 2),
            TxnEntity(payeeVpa = "annapurnadairy@oksbi", payeeName = "Annapurna Dairy", amount = 120.0, timestampMs = now - 86_400_000L),
            TxnEntity(payeeVpa = "patelmedical@okhdfcbank", payeeName = "Patel Medical", amount = 350.0, timestampMs = now - 3_600_000L * 5)
        )
        samples.forEach { dao.insert(it) }
    }
}
