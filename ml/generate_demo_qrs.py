"""Generate demo UPI QR PNGs for Airplane-Mode hackathon presentation."""
from pathlib import Path
import qrcode

OUT_DIR = Path(__file__).resolve().parent.parent / "demo_qrs"
OUT_DIR.mkdir(parents=True, exist_ok=True)

DEMO_QRS = {
    "1_genuine_shop_green": (
        "upi://pay?pa=ganeshkirana@okaxis&pn=Shri%20Ganesh%20Kirana&mc=5411&am=150.00&cu=INR&tn=Grocery"
    ),
    "2_lookalike_vpa_red": (
        "upi://pay?pa=sharmastore@yb1&pn=Sharma%20Electronics&am=2500.00&cu=INR"
    ),
    "3_fake_refund_scam_red": (
        "upi://pay?pa=reward.claim99@paytrn&pn=Amazon%20Cashback&am=4999.00&cu=INR&tn=Claim%20refund%20prize%20receive%20money&mode=02"
    ),
    "4_new_payee_high_amount_caution": (
        "upi://pay?pa=rahul.verma92@okicici&pn=Rahul%20Verma&am=18000.00&cu=INR"
    ),
}


def main() -> None:
    for name, payload in DEMO_QRS.items():
        img = qrcode.make(payload)
        out_path = OUT_DIR / f"{name}.png"
        img.save(out_path)
        print(f"Saved {out_path.name}: {payload}")


if __name__ == "__main__":
    main()
