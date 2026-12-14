package com.iqoohack.kavachpay.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iqoohack.kavachpay.audio.VoiceAlertManager
import com.iqoohack.kavachpay.data.AppDatabase
import com.iqoohack.kavachpay.data.TxnAnomalyDetector
import com.iqoohack.kavachpay.data.TxnEntity
import com.iqoohack.kavachpay.domain.AppLanguage
import com.iqoohack.kavachpay.domain.RiskAnalyzer
import com.iqoohack.kavachpay.domain.RiskResult
import com.iqoohack.kavachpay.domain.RuleEngine
import com.iqoohack.kavachpay.domain.UpiParser
import com.iqoohack.kavachpay.ml.TfliteFraudDetector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val dao = db.txnDao()
    private val txnAnomalyDetector = TxnAnomalyDetector(dao)
    private val mlDetector = TfliteFraudDetector(application)
    private val ruleEngine = RuleEngine(loadHandlesFromAssets(application))
    private val riskAnalyzer = RiskAnalyzer(ruleEngine, mlDetector, txnAnomalyDetector)
    private val voiceManager = VoiceAlertManager(application)

    private val _language = MutableStateFlow(AppLanguage.MARATHI)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _chimeOnly = MutableStateFlow(false)
    val chimeOnly: StateFlow<Boolean> = _chimeOnly.asStateFlow()

    private val _isScanning = MutableStateFlow(true)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _riskResult = MutableStateFlow<RiskResult?>(null)
    val riskResult: StateFlow<RiskResult?> = _riskResult.asStateFlow()

    private val _nonUpiBanner = MutableStateFlow<String?>(null)
    val nonUpiBanner: StateFlow<String?> = _nonUpiBanner.asStateFlow()

    val recentTxns: StateFlow<List<TxnEntity>> = dao.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var lastScannedRaw: String? = null
    private var lastScanTimeMs: Long = 0L

    init {
        viewModelScope.launch {
            txnAnomalyDetector.seedDemoHistoryIfEmpty()
        }
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        _riskResult.value?.let { voiceManager.playAlert(it, lang, _chimeOnly.value) }
    }

    fun toggleAudioMode() {
        _chimeOnly.value = !_chimeOnly.value
        _riskResult.value?.let { voiceManager.playAlert(it, _language.value, _chimeOnly.value) }
    }

    fun onQrScanned(raw: String, stickerTampered: Boolean = false) {
        val now = System.currentTimeMillis()
        if (raw == lastScannedRaw && (now - lastScanTimeMs) < 2500L) return
        lastScannedRaw = raw
        lastScanTimeMs = now

        if (!UpiParser.isUpiUri(raw)) {
            _nonUpiBanner.value = when (_language.value) {
                AppLanguage.MARATHI -> "हा UPI पेमेंट QR नाही. अज्ञात लिंक ब्लॉक केली."
                AppLanguage.HINDI -> "यह UPI पेमेंट QR नहीं है। अज्ञात लिंक ब्लॉक किया गया।"
                AppLanguage.TAMIL -> "இது UPI QR அல்ல. தெரியாத இணைப்பு தடுக்கப்பட்டது."
                AppLanguage.ENGLISH -> "Not a UPI payment QR. External link blocked."
            }
            return
        }

        _nonUpiBanner.value = null
        _isScanning.value = false

        viewModelScope.launch {
            val result = riskAnalyzer.analyze(raw, stickerTampered)
            _riskResult.value = result
            voiceManager.playAlert(result, _language.value, _chimeOnly.value)
        }
    }

    fun resetScan() {
        voiceManager.stopCurrentAudio()
        _riskResult.value = null
        _nonUpiBanner.value = null
        lastScannedRaw = null
        _isScanning.value = true
    }

    fun replayAlert() {
        _riskResult.value?.let { voiceManager.playAlert(it, _language.value, _chimeOnly.value) }
    }

    fun logSimulatedPayment() {
        val res = _riskResult.value ?: return
        if (!res.payload.isValid) return
        viewModelScope.launch {
            dao.insert(
                TxnEntity(
                    payeeVpa = res.payload.vpa,
                    payeeName = res.payload.payeeName.ifBlank { res.payload.user },
                    amount = res.payload.amount ?: 100.0,
                    timestampMs = System.currentTimeMillis()
                )
            )
            val updated = riskAnalyzer.analyze(res.payload.rawUri)
            _riskResult.value = updated
        }
    }

    override fun onCleared() {
        super.onCleared()
        mlDetector.close()
        voiceManager.release()
    }

    private fun loadHandlesFromAssets(app: Application): Set<String> = try {
        val text = app.assets.open("handles.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(text).getJSONArray("official_handles")
        buildSet {
            for (i in 0 until arr.length()) add(arr.getString(i).lowercase())
        }
    } catch (_: Exception) {
        RuleEngine.DEFAULT_HANDLES
    }
}
