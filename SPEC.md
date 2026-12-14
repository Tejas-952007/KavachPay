# KavachPay — On-Device UPI Pre-Payment Firewall (iQOO Buildathon 2026)

## 1. Core Promise
- **100% Offline, Privacy-First:** Zero `INTERNET` permission in `AndroidManifest.xml`. All QR scanning, URI parsing, rule evaluation, TFLite inference, transaction anomaly detection, and regional voice alerts execute strictly on-device.
- **Pre-Payment Firewall:** The app does NOT execute payments. It inspects `upi://pay?...` QR codes *before* the user pays, displays a clear **Green / Yellow / Red** risk verdict with explainable reasons, and speaks an offline regional voice alert.

## 2. Data Models
- `UpiPayload(rawUri, vpa, user, handle, payeeName, merchantCode, amount, note, ref, mode, hasDuplicateParams, isValid)`
- `RiskSignal(name, points, reasonEn, reasonMr, reasonHi, reasonTa)`
- `RiskLevel`: `SAFE` (0–30, Green), `CAUTION` (31–60, Yellow), `HIGH` (61–100, Red)
- `RiskResult(finalScore, ruleScore, mlScorePercent, txnAnomalyScore, level, signals, latencyMs)`
- `TxnEntity(id, payeeVpa, payeeName, amount, timestampMs)` (Room DB, local only)

## 3. Feature Set (10 Features shared 1:1 between Python & Kotlin)
1. `vpa_length`: normalized length (`min(len / 50.0, 1.0)`)
2. `digit_ratio`: digits in VPA user / user length
3. `special_char_count`: non-alphanumeric chars in user (`min(count / 5.0, 1.0)`)
4. `min_handle_edit_dist`: min Damerau–Levenshtein distance to official handles (`min(dist / 5.0, 1.0)`)
5. `is_known_handle`: `1.0` if handle in official whitelist, else `0.0`
6. `name_vpa_similarity`: token/char overlap between `pn` and `vpa` user (`0.0..1.0`)
7. `amount_log_norm`: `min(ln(1 + amount) / 12.0, 1.0)`
8. `has_missing_mc`: `1.0` if `mc` is null/blank, else `0.0`
9. `suspicious_note_flag`: `1.0` if `tn` contains `refund|cashback|prize|receive|lottery|kyc|claim`, else `0.0`
10. `is_collect_mode`: `1.0` if `mode` or `am` pattern indicates collect/fixed-receive trap, else `0.0`

## 4. Tech Stack
- Kotlin + Jetpack Compose (Material 3), `minSdk = 26`, `targetSdk = 35`
- CameraX + ML Kit Barcode Scanning (bundled offline)
- TensorFlow Lite (`org.tensorflow:tensorflow-lite`)
- Room Database (local transaction history + anomaly detector)
- Offline Regional Voice Alerts (`res/raw/*.mp3` via `MediaPlayer` + Android `TextToSpeech` fallback + Vibration)
