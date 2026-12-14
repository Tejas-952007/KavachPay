package com.iqoohack.kavachpay.domain

enum class AppLanguage(val code: String, val label: String) {
    MARATHI("mr", "मराठी"),
    HINDI("hi", "हिंदी"),
    TAMIL("ta", "தமிழ்"),
    ENGLISH("en", "English")
}

enum class RiskLevel {
    SAFE,
    CAUTION,
    HIGH
}

data class UpiPayload(
    val rawUri: String,
    val vpa: String = "",
    val user: String = "",
    val handle: String = "",
    val payeeName: String = "",
    val merchantCode: String? = null,
    val amount: Double? = null,
    val note: String = "",
    val ref: String = "",
    val mode: String = "",
    val hasDuplicateParams: Boolean = false,
    val isValid: Boolean = false
)

data class RiskSignal(
    val name: String,
    val points: Int,
    val reasonEn: String,
    val reasonMr: String,
    val reasonHi: String,
    val reasonTa: String
) {
    fun reasonFor(lang: AppLanguage): String = when (lang) {
        AppLanguage.MARATHI -> reasonMr
        AppLanguage.HINDI -> reasonHi
        AppLanguage.TAMIL -> reasonTa
        AppLanguage.ENGLISH -> reasonEn
    }
}

data class RiskResult(
    val payload: UpiPayload,
    val finalScore: Int,
    val ruleScore: Int,
    val mlScorePercent: Int,
    val txnAnomalyScore: Int,
    val level: RiskLevel,
    val signals: List<RiskSignal>,
    val latencyMs: Long,
    val isHighNewPayeeTxn: Boolean = false
)
