<p align="center">
  <img src="app_photos/kavachpay_logo_only.png" alt="KavachPay Logo" width="210" />
</p>

<h1 align="center">KavachPay — On-Device UPI Pre-Payment Firewall</h1>

<p align="center">
  <strong>Scan. Verify. Then Pay.</strong><br/>
  A <strong>100% Offline, Privacy-First</strong> Android pre-payment security firewall built for <strong>iQOO Buildathon 2026</strong>.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" />
  <img src="https://img.shields.io/badge/TensorFlow%20Lite-4.30%20KB-FF6F00?style=for-the-badge&logo=tensorflow&logoColor=white" />
  <img src="https://img.shields.io/badge/Network-0%20INTERNET%20Permission-10B981?style=for-the-badge" />
</p>

---

## 🚨 The Problem
UPI QR fraud ("Quishing", look-alike handles like `@yb1` instead of `@ybl`, fake *"claim refund/cashback"* collect traps, and physical QR stickers pasted over shop standees) happens **before** a transaction even hits the bank. Once the user enters their UPI PIN, money leaves instantly.

Most users—especially senior citizens and regional-language speakers—cannot spot a 1-character VPA spoof (`@paytrn` vs `@paytm`) or understand English-only warnings.

---

## 💡 The Solution: KavachPay
KavachPay sits **in front of** your payment app as an air-gapped **Pre-Payment Firewall**:

1. **Zero `INTERNET` Permission:** Provably offline (`AndroidManifest.xml` requests only `CAMERA` and `VIBRATE`). Works in **Airplane Mode**.
2. **Real-Time QR + Physical Sticker Guard:** CameraX + bundled ML Kit scans `upi://pay?...` while `QrTamperDetector` inspects the Y-plane quiet zone for pasted sticker borders.
3. **Explainable NPCI Rule Engine:** Uses **Damerau–Levenshtein** edit distance against 20 official bank handles, detects brand-name vs VPA mismatches, duplicate URI parameters, missing `mc`, lure keywords (`refund`, `cashback`, `prize`, `receive`), and collect-mode traps.
4. **On-Device TFLite Fraud Classifier (`4.30 KB`):** Trained on 10,000 synthetic UPI payloads (5,000 genuine / 5,000 fraud) over 10 structural & behavioral features.
5. **Local Transaction Anomaly Detector (Room DB):** Flags first-time payees requesting `> 5x` your local average, 10-minute rapid transfer bursts, and z-score spikes.
6. **Studio Chime + Regional Neural Voice Alerts:** Acoustic fintech earcons (`sfx_safe`, `sfx_caution`, `sfx_danger`) paired with offline **Azure Neural Voices** (`mr-IN-AarohiNeural`, `hi-IN-SwaraNeural`, `ta-IN-PallaviNeural`, `en-IN-NeerjaNeural`) + haptic vibration patterns.
7. **Safe UPI Handoff:** Allows 1-tap `Pay UPI` handoff for verified QRs and blocks direct handoff on High-Risk QRs.

---

## 🧠 5-Layer On-Device Architecture

| Stage | Module | What It Actually Does (100% Offline) |
| :--- | :--- | :--- |
| **1. Capture & Tamper Guard** | `QrScannerView.kt` + `QrTamperDetector.kt` | CameraX 720p + bundled ML Kit decodes `upi://pay?...`; Y-plane edge check flags pasted sticker borders (`< 3 ms`) |
| **2. NPCI Deep-Link Parser** | `UpiParser.kt` | Extracts `pa`, `pn`, `mc`, `am`, `tn`, `tr`, `mode` and catches duplicate URI parameters |
| **3. Explainable Rule Engine** | `RuleEngine.kt` | Damerau–Levenshtein distance vs 20 official handles (`@yb1`, `@paytrn`), brand mismatch, lure keywords, collect trap |
| **4. On-Device AI Classifier** | `FeatureExtractor.kt` + `TfliteFraudDetector.kt` | 10-feature quantized TFLite MLP (`4.30 KB`) trained on 10,000 synthetic UPI payloads |
| **5. Local Behavior & Voice** | `TxnAnomalyDetector.kt` + `VoiceAlertManager.kt` | Room DB checks `> 5x` avg spike & 10-min bursts; plays studio fintech chime + neural regional voice (`mr`, `hi`, `ta`, `en`) |

---

## 📱 App Screenshots (`app_photos/`)

| Scanner & Live Pipeline | Risk Verdict & Gauge | Safe & Caution Alerts | Shield & Audio Settings |
| :---: | :---: | :---: | :---: |
| <img src="app_photos/screen_1.png" width="190" /> | <img src="app_photos/screen_2.png" width="190" /> | <img src="app_photos/screen_3.png" width="190" /> | <img src="app_photos/screen_4.png" width="190" /> |

---

## 📊 Model & System Specs

| Component | Details |
| :--- | :--- |
| **Network Footprint** | `0` bytes — no `INTERNET` permission in `AndroidManifest.xml` |
| **TFLite Model Size** | `4.30 KB` ([upi_fraud_model.tflite](app/src/main/assets/upi_fraud_model.tflite)) |
| **Training Dataset** | 10,000 synthetic UPI strings (50/50 Genuine vs Fraud, [metrics.json](ml/metrics.json)) |
| **Supported Languages** | Marathi (`mr`), Hindi (`hi`), Tamil (`ta`), English (`en`) |
| **Demo QR Pack** | Ready-to-scan PNGs in [demo_qrs/](demo_qrs/) |

> **Honest Note on Data:** Public real-world UPI fraud datasets are restricted; our TFLite model is trained on a synthetic dataset of realistic Indian merchant/P2P VPAs and adversarial mutations.

---

## 🚀 Quick Start

### 1. Install Pre-Built Debug APK
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 2. Build & Test from Source
```bash
./gradlew testDebugUnitTest assembleDebug
```

### 3. Re-train TFLite Model or Regenerate Voice Clips (Optional)
```bash
python3 ml/train_upi_fraud_model.py
python3 ml/generate_pro_audio.py
python3 ml/generate_demo_qrs.py
```

---

## 🏆 Built for iQOO Buildathon 2026
**Team KavachPay** — *Pay Smart. Stay Secure.*
