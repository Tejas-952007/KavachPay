"""Train a lightweight on-device MLP on synthetic UPI payloads and export TFLite."""
import json
import math
import random
from pathlib import Path
import numpy as np
from sklearn.model_selection import train_test_split
from sklearn.metrics import classification_report, precision_recall_fscore_support
import tensorflow as tf

SEED = 42
random.seed(SEED)
np.random.seed(SEED)
tf.random.set_seed(SEED)

OFFICIAL_HANDLES = [
    "okaxis", "okhdfcbank", "okicici", "oksbi", "ybl", "ibl", "axl",
    "paytm", "ptyes", "ptaxis", "pthdfc", "ptsbi", "upi", "sbi",
    "icici", "hdfcbank", "axisbank", "kotak", "indus", "barodampay",
]
LOOKALIKE_HANDLES = [
    "yb1", "ybl1", "paytrn", "paytm1", "okaxls", "okax1s", "oksbl",
    "okicic1", "okhdfc", "ax1", "ib1", "up1", "paytmm", "ybi",
]
SUSPICIOUS_WORDS = ["refund", "cashback", "prize", "receive", "lottery", "kyc", "claim"]
GENUINE_SHOPS = [
    ("Shri Ganesh Kirana", "ganeshkirana"),
    ("Patel Medical Store", "patelmedical"),
    ("Annapurna Dairy", "annapurnadairy"),
    ("Om Sai Bakery", "omsaibakery"),
    ("Metro Book Depot", "metrobooks"),
    ("Sagar Tea Stall", "sagartea"),
    ("Mahalaxmi Hardware", "mahalaxmihw"),
    ("City Fruit Mart", "cityfruits"),
]
BRAND_NAMES = ["Amazon Support", "Flipkart Refund", "PhonePe Cashback", "Big Bazaar", "Paytm KYC", "SBI Reward"]


def damerau_levenshtein(a: str, b: str) -> int:
    la, lb = len(a), len(b)
    d = [[0] * (lb + 1) for _ in range(la + 1)]
    for i in range(la + 1):
        d[i][0] = i
    for j in range(lb + 1):
        d[0][j] = j
    for i in range(1, la + 1):
        for j in range(1, lb + 1):
            cost = 0 if a[i - 1] == b[j - 1] else 1
            d[i][j] = min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if i > 1 and j > 1 and a[i - 1] == b[j - 2] and a[i - 2] == b[j - 1]:
                d[i][j] = min(d[i][j], d[i - 2][j - 2] + cost)
    return d[la][lb]


def name_vpa_similarity(name: str, user: str) -> float:
    name_tokens = [t for t in "".join(c if c.isalnum() else " " for c in name.lower()).split() if len(t) >= 3]
    if not name_tokens or not user:
        return 0.0
    u = user.lower()
    hits = sum(1 for t in name_tokens if t in u or u in t)
    return min(hits / max(len(name_tokens), 1), 1.0)


def extract_features(vpa: str, pn: str, mc: str | None, am: float, tn: str, mode: str) -> list[float]:
    parts = vpa.lower().split("@")
    user = parts[0] if len(parts) == 2 else vpa.lower()
    handle = parts[1] if len(parts) == 2 else ""

    vpa_length = min(len(vpa) / 50.0, 1.0)
    digit_ratio = sum(c.isdigit() for c in user) / max(len(user), 1)
    special_chars = sum(not c.isalnum() for c in user)
    special_char_norm = min(special_chars / 5.0, 1.0)
    min_dist = min((damerau_levenshtein(handle, h) for h in OFFICIAL_HANDLES), default=5)
    min_dist_norm = min(min_dist / 5.0, 1.0)
    is_known = 1.0 if handle in OFFICIAL_HANDLES else 0.0
    sim = name_vpa_similarity(pn, user)
    amount_log_norm = min(math.log1p(max(am, 0.0)) / 12.0, 1.0)
    has_missing_mc = 1.0 if not mc else 0.0
    tn_l = tn.lower()
    suspicious_flag = 1.0 if any(w in tn_l for w in SUSPICIOUS_WORDS) else 0.0
    is_collect = 1.0 if mode in ("02", "collect") else 0.0

    return [
        vpa_length, digit_ratio, special_char_norm, min_dist_norm, is_known,
        sim, amount_log_norm, has_missing_mc, suspicious_flag, is_collect,
    ]


def generate_dataset(n_per_class: int = 5000):
    X, y = [], []
    # Genuine samples
    for _ in range(n_per_class):
        if random.random() < 0.7:
            pn, user = random.choice(GENUINE_SHOPS)
            if random.random() < 0.4:
                user = f"{user}{random.randint(1, 99)}"
            mc = random.choice(["5411", "5812", "5912", "5999", "5499"])
            am = round(random.uniform(20, 2500), 2)
        else:
            first = random.choice(["amit", "priya", "rohit", "sneha", "vikas", "neha", "tejas"])
            last = random.choice(["patil", "sharma", "kulkarni", "deshmukh", "verma", "joshi"])
            pn = f"{first.title()} {last.title()}"
            user = f"{first}.{last}{random.choice(['', str(random.randint(10, 99))])}"
            mc = None if random.random() < 0.5 else "0000"
            am = round(random.uniform(50, 5000), 2)
        handle = random.choice(OFFICIAL_HANDLES)
        tn = random.choice(["", "Payment", "Bill", "Lunch", "Grocery", "Tea"])
        X.append(extract_features(f"{user}@{handle}", pn, mc, am, tn, "01"))
        y.append(0)

    # Fraud samples
    for _ in range(n_per_class):
        attack = random.choice(["lookalike", "refund_lure", "brand_mismatch", "mule_high"])
        if attack == "lookalike":
            _, base = random.choice(GENUINE_SHOPS)
            pn = random.choice(GENUINE_SHOPS)[0]
            user = f"{base}{random.choice(['', '_', str(random.randint(100, 999))])}"
            handle = random.choice(LOOKALIKE_HANDLES)
            mc = None if random.random() < 0.8 else "5411"
            am = round(random.uniform(500, 15000), 2)
            tn = random.choice(["", "Pay now", "Urgent"])
            mode = "01"
        elif attack == "refund_lure":
            pn = random.choice(BRAND_NAMES)
            user = f"claim.{random.randint(1000, 99999)}"
            handle = random.choice(LOOKALIKE_HANDLES + ["unknownbank", "fastpay"])
            mc = None
            am = float(random.choice([999, 1999, 2999, 4999, 9999]))
            tn = f"Claim {random.choice(SUSPICIOUS_WORDS)} receive money"
            mode = random.choice(["02", "collect"])
        elif attack == "brand_mismatch":
            pn = random.choice(BRAND_NAMES)
            user = f"user{random.randint(100000, 999999)}"
            handle = random.choice(OFFICIAL_HANDLES + LOOKALIKE_HANDLES)
            mc = None
            am = round(random.uniform(1500, 25000), 2)
            tn = random.choice(["Verification", "KYC update", "Refund"])
            mode = random.choice(["01", "02"])
        else:  # mule_high
            pn = "Merchant Pay"
            user = f"m_{random.randint(10000000, 99999999)}"
            handle = random.choice(LOOKALIKE_HANDLES + ["paytm", "ybl"])
            mc = None
            am = round(random.uniform(10000, 50000), 2)
            tn = random.choice(["", "Order", "Cashback"])
            mode = random.choice(["01", "02"])

        X.append(extract_features(f"{user}@{handle}", pn, mc, am, tn, mode))
        y.append(1)

    return np.array(X, dtype=np.float32), np.array(y, dtype=np.float32)


def main() -> None:
    X, y = generate_dataset(5000)
    X_train, X_test, y_train, y_test = train_test_split(X, y, test_size=0.2, random_state=SEED, stratify=y)

    model = tf.keras.Sequential([
        tf.keras.layers.Input(shape=(10,)),
        tf.keras.layers.Dense(24, activation="relu"),
        tf.keras.layers.Dropout(0.1),
        tf.keras.layers.Dense(12, activation="relu"),
        tf.keras.layers.Dense(1, activation="sigmoid"),
    ])
    model.compile(optimizer="adam", loss="binary_crossentropy", metrics=["accuracy"])
    model.fit(X_train, y_train, epochs=12, batch_size=64, validation_split=0.1, verbose=0)

    probs = model.predict(X_test, verbose=0).ravel()
    preds = (probs >= 0.5).astype(int)
    p, r, f1, _ = precision_recall_fscore_support(y_test, preds, average="binary")
    acc = float(np.mean(preds == y_test))
    print(f"Test Accuracy: {acc:.4f} | Precision: {p:.4f} | Recall: {r:.4f} | F1: {f1:.4f}")
    print(classification_report(y_test, preds, target_names=["Genuine", "Fraud"]))

    # Export to TFLite
    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    tflite_bytes = converter.convert()

    assets_dir = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets"
    assets_dir.mkdir(parents=True, exist_ok=True)
    tflite_path = assets_dir / "upi_fraud_model.tflite"
    tflite_path.write_bytes(tflite_bytes)
    print(f"Exported TFLite model: {tflite_path} ({len(tflite_bytes) / 1024:.2f} KB)")

    metrics = {
        "samples_total": int(len(y)),
        "accuracy": round(acc, 4),
        "precision": round(float(p), 4),
        "recall": round(float(r), 4),
        "f1": round(float(f1), 4),
        "model_size_kb": round(len(tflite_bytes) / 1024, 2),
        "note": "Trained on synthetic UPI payload dataset for iQOO Buildathon 2026 MVP.",
    }
    (Path(__file__).resolve().parent / "metrics.json").write_text(json.dumps(metrics, indent=2))


if __name__ == "__main__":
    main()
