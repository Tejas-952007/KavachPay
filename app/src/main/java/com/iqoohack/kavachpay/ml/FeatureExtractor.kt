package com.iqoohack.kavachpay.ml

import com.iqoohack.kavachpay.domain.RuleEngine
import com.iqoohack.kavachpay.domain.UpiPayload
import kotlin.math.ln
import kotlin.math.min

object FeatureExtractor {

    fun extract(payload: UpiPayload): FloatArray {
        val vpa = payload.vpa
        val user = payload.user
        val handle = payload.handle

        val vpaLength = min(vpa.length / 50.0f, 1.0f)
        val digitRatio = if (user.isEmpty()) 0f else user.count { it.isDigit() }.toFloat() / user.length
        val specialChars = user.count { !it.isLetterOrDigit() }
        val specialCharNorm = min(specialChars / 5.0f, 1.0f)

        val minDist = RuleEngine.DEFAULT_HANDLES.minOfOrNull {
            RuleEngine.damerauLevenshtein(handle, it)
        } ?: 5
        val minDistNorm = min(minDist / 5.0f, 1.0f)
        val isKnownHandle = if (handle in RuleEngine.DEFAULT_HANDLES) 1.0f else 0.0f
        val similarity = nameVpaSimilarity(payload.payeeName, user)
        val amountLogNorm = min((ln(1.0 + (payload.amount ?: 0.0)) / 12.0).toFloat(), 1.0f)
        val hasMissingMc = if (payload.merchantCode.isNullOrBlank()) 1.0f else 0.0f
        val noteLower = payload.note.lowercase()
        val suspiciousFlag = if (RuleEngine.SUSPICIOUS_KEYWORDS.any { noteLower.contains(it) }) 1.0f else 0.0f
        val isCollect = if (payload.mode.equals("02", true) || payload.mode.equals("collect", true)) 1.0f else 0.0f

        return floatArrayOf(
            vpaLength,
            digitRatio,
            specialCharNorm,
            minDistNorm,
            isKnownHandle,
            similarity,
            amountLogNorm,
            hasMissingMc,
            suspiciousFlag,
            isCollect
        )
    }

    private fun nameVpaSimilarity(name: String, user: String): Float {
        val tokens = name.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.length >= 3 }
        if (tokens.isEmpty() || user.isEmpty()) return 0f
        val u = user.lowercase()
        val hits = tokens.count { u.contains(it) || it.contains(u) }
        return min(hits.toFloat() / tokens.size.toFloat(), 1.0f)
    }
}
