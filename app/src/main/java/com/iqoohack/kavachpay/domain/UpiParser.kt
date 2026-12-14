package com.iqoohack.kavachpay.domain

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object UpiParser {

    fun isUpiUri(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("upi://pay", ignoreCase = true)
    }

    fun parse(raw: String): UpiPayload {
        val trimmed = raw.trim()
        if (!isUpiUri(trimmed)) {
            return UpiPayload(rawUri = trimmed, isValid = false)
        }

        val query = try {
            val uri = URI(trimmed)
            uri.rawQuery ?: trimmed.substringAfter("?", missingDelimiterValue = "")
        } catch (_: Exception) {
            trimmed.substringAfter("?", missingDelimiterValue = "")
        }

        if (query.isBlank()) {
            return UpiPayload(rawUri = trimmed, isValid = false)
        }

        val params = mutableMapOf<String, MutableList<String>>()
        for (pair in query.split("&")) {
            if (pair.isBlank()) continue
            val idx = pair.indexOf('=')
            val key = if (idx > 0) decode(pair.substring(0, idx)).lowercase() else decode(pair).lowercase()
            val value = if (idx > 0) decode(pair.substring(idx + 1)) else ""
            params.getOrPut(key) { mutableListOf() }.add(value)
        }

        val hasDuplicates = params.values.any { it.size > 1 }
        val vpa = params["pa"]?.firstOrNull()?.trim().orEmpty()
        val payeeName = params["pn"]?.firstOrNull()?.trim().orEmpty()
        val mc = params["mc"]?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }
        val amount = params["am"]?.firstOrNull()?.trim()?.toDoubleOrNull()
        val note = params["tn"]?.firstOrNull()?.trim().orEmpty()
        val ref = params["tr"]?.firstOrNull()?.trim().orEmpty()
        val mode = params["mode"]?.firstOrNull()?.trim().orEmpty()

        val vpaParts = vpa.split("@")
        val hasValidVpa = vpaParts.size == 2 && vpaParts[0].isNotBlank() && vpaParts[1].isNotBlank()
        val user = if (hasValidVpa) vpaParts[0].lowercase() else vpa.lowercase()
        val handle = if (hasValidVpa) vpaParts[1].lowercase() else ""

        return UpiPayload(
            rawUri = trimmed,
            vpa = vpa,
            user = user,
            handle = handle,
            payeeName = payeeName,
            merchantCode = mc,
            amount = amount,
            note = note,
            ref = ref,
            mode = mode,
            hasDuplicateParams = hasDuplicates,
            isValid = hasValidVpa
        )
    }

    private fun decode(value: String): String = try {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    } catch (_: Exception) {
        value
    }
}
