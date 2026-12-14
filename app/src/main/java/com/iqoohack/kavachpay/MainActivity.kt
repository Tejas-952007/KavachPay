package com.iqoohack.kavachpay

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iqoohack.kavachpay.data.TxnEntity
import com.iqoohack.kavachpay.domain.AppLanguage
import com.iqoohack.kavachpay.domain.RiskLevel
import com.iqoohack.kavachpay.domain.RiskResult
import com.iqoohack.kavachpay.ui.MainViewModel
import com.iqoohack.kavachpay.ui.QrScannerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BgCanvas = Color(0xFF07060D)
private val CardDark = Color(0xFF12101C)
private val CardElevated = Color(0xFF1B172B)
private val BorderSubtle = Color(0xFF2B2442)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextMuted = Color(0xFF9CA3AF)
private val VioletPrimary = Color(0xFF8B5CF6)
private val VioletBright = Color(0xFFA855F7)
private val VioletSoft = Color(0xFFC4B5FD)
private val EmeraldOk = Color(0xFF10B981)
private val AmberWarn = Color(0xFFF59E0B)
private val CrimsonDanger = Color(0xFFEF4444)

private enum class NavTab { SCAN, HISTORY, SHIELD }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme {
                KavachPayApp()
            }
        }
    }
}

@Composable
fun KavachPayApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val language by vm.language.collectAsState()
    val chimeOnly by vm.chimeOnly.collectAsState()
    val isScanning by vm.isScanning.collectAsState()
    val riskResult by vm.riskResult.collectAsState()
    val nonUpiBanner by vm.nonUpiBanner.collectAsState()
    val recentTxns by vm.recentTxns.collectAsState()
    var activeTab by remember { mutableStateOf(NavTab.SCAN) }

    Scaffold(
        containerColor = BgCanvas,
        bottomBar = {
            KavachBottomBar(
                activeTab = activeTab,
                txnCount = recentTxns.size,
                onSelectTab = { activeTab = it }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF140D29), BgCanvas, Color(0xFF0C0818))
                    )
                )
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // Clean Single Brand Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "KavachPay Logo",
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = TextPrimary, fontWeight = FontWeight.ExtraBold)) {
                                    append("Kavach")
                                }
                                withStyle(SpanStyle(color = VioletBright, fontWeight = FontWeight.ExtraBold)) {
                                    append("Pay")
                                }
                            },
                            fontSize = 19.sp
                        )
                        Text(
                            text = "On-Device UPI Firewall",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // 1-Tap Audio Mode Toggle (Voice vs Chime)
                    Surface(
                        onClick = vm::toggleAudioMode,
                        color = CardDark,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (chimeOnly) Icons.Default.MusicNote else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = VioletSoft,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (chimeOnly) "Chime" else language.label,
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Offline Proof Pill
                    Surface(
                        color = Color(0xFF07281B),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldOk)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("0 Net", color = Color(0xFF6EE7B7), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            when (activeTab) {
                NavTab.SCAN -> {
                    if (riskResult == null) {
                        ScannerHomeContent(
                            hasCameraPermission = hasCameraPermission,
                            isScanning = isScanning,
                            nonUpiBanner = nonUpiBanner,
                            onGrantCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            onQrDetected = vm::onQrScanned,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        RiskResultScreen(
                            result = riskResult!!,
                            language = language,
                            onReplayVoice = vm::replayAlert,
                            onMarkPaid = vm::logSimulatedPayment,
                            onOpenUpiApp = { rawUri ->
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rawUri)))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "No UPI app installed on this device", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onScanNext = vm::resetScan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                NavTab.HISTORY -> HistoryTabContent(recentTxns, Modifier.weight(1f))
                NavTab.SHIELD -> ShieldAndSettingsContent(language, chimeOnly, vm::setLanguage, vm::toggleAudioMode, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ScannerHomeContent(
    hasCameraPermission: Boolean,
    isScanning: Boolean,
    nonUpiBanner: String?,
    onGrantCamera: () -> Unit,
    onQrDetected: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .border(1.5.dp, VioletPrimary.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                QrScannerView(
                    isScanningActive = isScanning,
                    onQrDetected = onQrDetected,
                    modifier = Modifier.fillMaxSize()
                )
                ScannerReticleOverlay()

                // Real-time live pipeline ticker inside viewfinder
                Surface(
                    color = Color(0xCC090712),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EmeraldOk)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "LIVE • ML Kit + TFLite + Sticker Guard",
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.3.sp
                        )
                    }
                }
            } else {
                Button(
                    onClick = onGrantCamera,
                    colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary)
                ) {
                    Text("Allow Camera Access", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (nonUpiBanner != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                color = Color(0xFF2D0A0A),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CrimsonDanger),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = nonUpiBanner,
                    color = Color(0xFFFCA5A5),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoPill("Safe Shop", EmeraldOk, Modifier.weight(1f)) {
                onQrDetected("upi://pay?pa=ganeshkirana@okaxis&pn=Shri%20Ganesh%20Kirana&mc=5411&am=150&cu=INR", false)
            }
            DemoPill("High ₹18k", AmberWarn, Modifier.weight(1f)) {
                onQrDetected("upi://pay?pa=rahul.verma92@okicici&pn=Rahul%20Verma&am=18000&cu=INR", false)
            }
            DemoPill("Scam QR", CrimsonDanger, Modifier.weight(1f)) {
                onQrDetected("upi://pay?pa=reward.claim99@paytrn&pn=Amazon%20Cashback&am=4999&tn=Claim%20refund%20receive%20money&mode=02", true)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun DemoPill(label: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = CardDark,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.height(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RiskResultScreen(
    result: RiskResult,
    language: AppLanguage,
    onReplayVoice: () -> Unit,
    onMarkPaid: () -> Unit,
    onOpenUpiApp: (String) -> Unit,
    onScanNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (result.level) {
        RiskLevel.SAFE -> EmeraldOk
        RiskLevel.CAUTION -> AmberWarn
        RiskLevel.HIGH -> CrimsonDanger
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Luminous Violet Hero Risk Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF3B1D7A), Color(0xFF1D133B), Color(0xFF281359))
                    )
                )
                .border(1.5.dp, VioletPrimary.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2A1B54))
                                .border(1.dp, VioletSoft.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = result.payload.payeeName.ifBlank { "Unknown Payee" },
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = result.payload.vpa.ifBlank { "Invalid VPA" },
                                color = VioletSoft,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (result.level == RiskLevel.SAFE) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when (result.level) {
                                    RiskLevel.SAFE -> "Verified"
                                    RiskLevel.CAUTION -> "Caution"
                                    RiskLevel.HIGH -> "High Risk"
                                },
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Transaction Amount", color = VioletSoft, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = result.payload.amount?.let { "₹${"%.2f".format(it)}" } ?: "Any Amount",
                            color = TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    GradientRiskGauge(score = result.finalScore, level = result.level, accent = accent)
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    color = Color(0x55090712),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TelemetryItem(Icons.Default.Gavel, "Rule", "${result.ruleScore}")
                        TelemetryItem(Icons.Default.Memory, "TFLite AI", "${result.mlScorePercent}%")
                        TelemetryItem(Icons.Default.History, "Txn Hist", "${result.txnAnomalyScore}")
                        TelemetryItem(Icons.Default.Bolt, "Latency", "${result.latencyMs}ms")
                    }
                }
            }
        }

        if (result.level != RiskLevel.SAFE) {
            Surface(
                color = Color(0xFF2E1905),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("पैसे घेण्यासाठी PIN टाकू नका", color = Color(0xFFFDE68A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Never enter UPI PIN to receive money.", color = Color(0xFFFCD34D), fontSize = 11.sp)
                    }
                }
            }
        }

        // Why this is risky?
        Surface(
            color = CardDark,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (result.level == RiskLevel.SAFE) "Security Check Passed" else "Why this is risky?",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                if (result.signals.isEmpty()) {
                    Text(
                        text = "• Verified bank handle & clean NPCI UPI parameters.",
                        color = Color(0xFF6EE7B7),
                        fontSize = 13.sp
                    )
                } else {
                    result.signals.forEach { sig ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF281C4D)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = VioletBright, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sig.reasonFor(language), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                if (language != AppLanguage.ENGLISH) {
                                    Text(sig.reasonEn, color = TextMuted, fontSize = 11.sp)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = accent.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                            ) {
                                Text("+${sig.points}", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        }

        Spacer(Modifier.height(8.dp))

        // Pinned Action Row (Zero-scroll required)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = onReplayVoice,
                color = CardDark,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.weight(1f).height(44.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Replay", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (result.payload.isValid) {
                Surface(
                    onClick = onMarkPaid,
                    color = CardDark,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = VioletSoft, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Log Paid", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (result.level != RiskLevel.HIGH) {
                    Surface(
                        onClick = { onOpenUpiApp(result.payload.rawUri) },
                        color = Color(0xFF07281B),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Pay UPI", color = Color(0xFF6EE7B7), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Scan Another QR CTA (Always pinned at bottom)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFC4B5FD), Color(0xFF9333EA))))
                .clickable(onClick = onScanNext),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color(0xFF090712))
                Spacer(Modifier.width(8.dp))
                Text("Scan Another QR", color = Color(0xFF090712), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color(0xFF090712))
            }
        }

        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun GradientRiskGauge(score: Int, level: RiskLevel, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 8.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                drawArc(
                    color = Color(0x33FFFFFF),
                    startAngle = 140f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(EmeraldOk, AmberWarn, CrimsonDanger)),
                    startAngle = 140f,
                    sweepAngle = (score.coerceIn(0, 100) / 100f) * 260f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$score", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Black)
                Text("/100", color = TextMuted, fontSize = 10.sp)
            }
        }
        Surface(
            color = accent.copy(alpha = 0.22f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
        ) {
            Text(
                text = when (level) {
                    RiskLevel.SAFE -> "Safe"
                    RiskLevel.CAUTION -> "Risk"
                    RiskLevel.HIGH -> "Blocked"
                },
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun TelemetryItem(icon: ImageVector, label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = VioletSoft, modifier = Modifier.size(16.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = TextMuted, fontSize = 10.sp)
        Text(value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScannerReticleOverlay() {
    val infiniteTransition = rememberInfiniteTransition(label = "scan")
    val sweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "sweep"
    )
    Canvas(modifier = Modifier.size(220.dp)) {
        val stroke = 4.dp.toPx()
        val corner = 28.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(VioletBright, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(0f, 0f), Offset(0f, corner), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
        drawLine(VioletBright, Offset(w, h - corner), Offset(w, h), stroke, StrokeCap.Round)

        val yPos = 14.dp.toPx() + sweep * (h - 28.dp.toPx())
        drawLine(EmeraldOk.copy(alpha = 0.85f), Offset(12.dp.toPx(), yPos), Offset(w - 12.dp.toPx(), yPos), 2.5.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun HistoryTabContent(txns: List<TxnEntity>, modifier: Modifier = Modifier) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    LazyColumn(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(txns) { txn ->
            Surface(
                color = CardDark,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(txn.payeeName, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(txn.payeeVpa, color = VioletSoft, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text(fmt.format(Date(txn.timestampMs)), color = TextMuted, fontSize = 11.sp)
                    }
                    Text("₹${txn.amount.toInt()}", color = EmeraldOk, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ShieldAndSettingsContent(
    currentLang: AppLanguage,
    chimeOnly: Boolean,
    onSelectLang: (AppLanguage) -> Unit,
    onToggleChime: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("ON-DEVICE FIREWALL ENGINE", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        SecurityStatusRow("Zero Internet Permission", "100% air-gapped on-device execution", EmeraldOk)
        SecurityStatusRow("TFLite Fraud Model", "upi_fraud_model.tflite (4.30 KB) • <15ms", VioletBright)
        SecurityStatusRow("Physical Sticker Guard", "Real-time Y-plane quiet-zone edge check", VioletBright)
        SecurityStatusRow("Room Local Anomaly", "5x amount spike & 10-min velocity check", EmeraldOk)

        Spacer(Modifier.height(6.dp))
        Text("AUDIO & VOICE PREFERENCES", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        Surface(
            onClick = onToggleChime,
            color = CardDark,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(if (chimeOnly) "Acoustic Chime Only" else "Chime + Regional Voice", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Tap to switch between subtle SFX or spoken alert", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = !chimeOnly, onCheckedChange = { onToggleChime() })
            }
        }

        AppLanguage.entries.forEach { lang ->
            val selected = lang == currentLang
            Surface(
                onClick = { onSelectLang(lang) },
                color = if (selected) CardElevated else CardDark,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (selected) VioletPrimary else BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(lang.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (selected) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VioletBright)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SecurityStatusRow(title: String, subtitle: String, accent: Color) {
    Surface(
        color = CardDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = TextMuted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun KavachBottomBar(activeTab: NavTab, txnCount: Int, onSelectTab: (NavTab) -> Unit) {
    Surface(
        color = Color(0xFF0D0B16),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelectTab(NavTab.HISTORY) }
            ) {
                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = if (activeTab == NavTab.HISTORY) VioletBright else TextMuted, modifier = Modifier.size(20.dp))
                Text("History ($txnCount)", color = if (activeTab == NavTab.HISTORY) VioletBright else TextMuted, fontSize = 10.sp)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelectTab(NavTab.SCAN) }
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = if (activeTab == NavTab.SCAN) VioletBright else TextMuted, modifier = Modifier.size(22.dp))
                Text("Scan", color = if (activeTab == NavTab.SCAN) VioletBright else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelectTab(NavTab.SHIELD) }
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = if (activeTab == NavTab.SHIELD) VioletBright else TextMuted, modifier = Modifier.size(20.dp))
                Text("Shield", color = if (activeTab == NavTab.SHIELD) VioletBright else TextMuted, fontSize = 10.sp)
            }
        }
    }
}
