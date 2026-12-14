package com.iqoohack.kavachpay.domain

import kotlin.math.min

class RuleEngine(
    private val officialHandles: Set<String> = DEFAULT_HANDLES
) {
    companion object {
        val DEFAULT_HANDLES = setOf(
            "okaxis", "okhdfcbank", "okicici", "oksbi", "ybl", "ibl", "axl",
            "paytm", "ptyes", "ptaxis", "pthdfc", "ptsbi", "upi", "sbi",
            "icici", "hdfcbank", "axisbank", "kotak", "indus", "barodampay"
        )

        val KNOWN_BRANDS = listOf(
            "amazon", "flipkart", "phonepe", "paytm", "gpay", "google",
            "sbi", "hdfc", "icici", "axis", "big bazaar", "reliance", "jio", "airtel"
        )

        val SUSPICIOUS_KEYWORDS = listOf(
            "refund", "cashback", "prize", "receive", "lottery", "kyc", "claim", "reward", "winner"
        )

        fun damerauLevenshtein(a: String, b: String): Int {
            val la = a.length
            val lb = b.length
            val d = Array(la + 1) { IntArray(lb + 1) }
            for (i in 0..la) d[i][0] = i
            for (j in 0..lb) d[0][j] = j
            for (i in 1..la) {
                for (j in 1..lb) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    d[i][j] = min(
                        min(d[i - 1][j] + 1, d[i][j - 1] + 1),
                        d[i - 1][j - 1] + cost
                    )
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                        d[i][j] = min(d[i][j], d[i - 2][j - 2] + cost)
                    }
                }
            }
            return d[la][lb]
        }
    }

    fun evaluate(payload: UpiPayload): Pair<Int, List<RiskSignal>> {
        val signals = mutableListOf<RiskSignal>()

        if (!payload.isValid) {
            signals += RiskSignal(
                name = "invalid_upi",
                points = 90,
                reasonEn = "Invalid or malformed UPI QR payload",
                reasonMr = "हा UPI QR चुकीचा किंवा बनावट आहे",
                reasonHi = "यह UPI QR अमान्य या नकली है",
                reasonTa = "இது தவறான அல்லது போலியான UPI QR ஆகும்"
            )
            return 90 to signals
        }

        if (payload.hasDuplicateParams) {
            signals += RiskSignal(
                name = "duplicate_params",
                points = 35,
                reasonEn = "Duplicate parameters found in QR URI (tampering sign)",
                reasonMr = "QR मध्ये डुप्लिकेट माहिती आढळली (छेडछाड शक्य)",
                reasonHi = "QR में डुप्लिकेट पैरामीटर मिले (छेड़छाड़ का संकेत)",
                reasonTa = "QR-இல் நகல் தரவுகள் உள்ளன (மாற்றப்பட்டிருக்கலாம்)"
            )
        }

        val handle = payload.handle
        if (handle !in officialHandles) {
            val closest = officialHandles.minByOrNull { damerauLevenshtein(handle, it) }
            val minDist = closest?.let { damerauLevenshtein(handle, it) } ?: 99
            if (minDist in 1..2) {
                signals += RiskSignal(
                    name = "lookalike_handle",
                    points = 40,
                    reasonEn = "Look-alike VPA handle '@$handle' mimics '@$closest'",
                    reasonMr = "'@$handle' हा बनावट हँडल '@$closest' सारखा दिसतो",
                    reasonHi = "नकली हैंडल '@$handle' असली '@$closest' की नकल है",
                    reasonTa = "'@$handle' என்பது '@$closest' போல் தோன்றும் போலி முகவரி"
                )
            } else {
                signals += RiskSignal(
                    name = "unknown_handle",
                    points = 25,
                    reasonEn = "Unverified bank handle '@$handle'",
                    reasonMr = "अनोळखी बँक हँडल '@$handle'",
                    reasonHi = "अज्ञात बैंक हैंडल '@$handle'",
                    reasonTa = "சரிபார்க்கப்படாத வங்கி முகவரி '@$handle'"
                )
            }
        }

        val pnLower = payload.payeeName.lowercase()
        val matchedBrand = KNOWN_BRANDS.firstOrNull { pnLower.contains(it) }
        if (matchedBrand != null && !payload.user.contains(matchedBrand.replace(" ", ""))) {
            signals += RiskSignal(
                name = "name_mismatch",
                points = 30,
                reasonEn = "Payee name claims '$matchedBrand' but VPA does not match",
                reasonMr = "नाव '$matchedBrand' दाखवले आहे पण VPA जुळत नाही",
                reasonHi = "नाम '$matchedBrand' दिखाया गया है पर VPA मेल नहीं खाता",
                reasonTa = "பெயர் '$matchedBrand' என உள்ளது ஆனால் VPA பொருந்தவில்லை"
            )
        }

        if (payload.merchantCode == null && payload.payeeName.isNotBlank()) {
            signals += RiskSignal(
                name = "missing_mc",
                points = 10,
                reasonEn = "Missing merchant category code (mc)",
                reasonMr = "व्यापारी कोड (mc) उपलब्ध नाही",
                reasonHi = "मर्चेंट कोड (mc) मौजूद नहीं है",
                reasonTa = "வணிகர் குறியீடு (mc) இல்லை"
            )
        }

        val amt = payload.amount
        if (amt != null && (amt >= 10000.0 || (amt >= 999.0 && amt % 1000.0 == 999.0))) {
            signals += RiskSignal(
                name = "amount_anomaly",
                points = 15,
                reasonEn = "High or lure-style pre-filled amount (₹${amt.toInt()})",
                reasonMr = "मोठी किंवा संशयास्पद रक्कम (₹${amt.toInt()}) आधीच भरलेली आहे",
                reasonHi = "बड़ी या संदिग्ध राशि (₹${amt.toInt()}) पहले से भरी है",
                reasonTa = "அதிக அல்லது சந்தேகமான தொகை (₹${amt.toInt()}) நிரப்பப்பட்டுள்ளது"
            )
        }

        val noteLower = payload.note.lowercase()
        val hitKeyword = SUSPICIOUS_KEYWORDS.firstOrNull { noteLower.contains(it) }
        if (hitKeyword != null) {
            signals += RiskSignal(
                name = "suspicious_keywords",
                points = 25,
                reasonEn = "Suspicious lure keyword '$hitKeyword' in note — never enter PIN to receive money",
                reasonMr = "टीपमध्ये '$hitKeyword' शब्द आहे — पैसे येण्यासाठी PIN टाकू नका",
                reasonHi = "नोट में '$hitKeyword' शब्द है — पैसे पाने के लिए PIN न डालें",
                reasonTa = "'$hitKeyword' என்ற சொல் உள்ளது — பணம் பெற PIN போடாதீர்கள்"
            )
        }

        if (payload.mode.equals("02", ignoreCase = true) ||
            payload.mode.equals("collect", ignoreCase = true)
        ) {
            signals += RiskSignal(
                name = "collect_pattern",
                points = 30,
                reasonEn = "Collect/intent trap mode detected",
                reasonMr = "पैसे मागणारा (Collect) सापळा आढळला",
                reasonHi = "कलेक्ट रिक्वेस्ट जाल का संकेत मिला",
                reasonTa = "பணம் கோரும் (Collect) பொறி கண்டறியப்பட்டது"
            )
        }

        val score = min(100, signals.sumOf { it.points })
        return score to signals
    }
}
