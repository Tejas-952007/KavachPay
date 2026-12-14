"""Generate offline regional voice alert MP3 clips for Android res/raw/."""
from pathlib import Path
from gtts import gTTS

OUT_DIR = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"
OUT_DIR.mkdir(parents=True, exist_ok=True)

CLIPS = {
    # Marathi (mr)
    "alert_safe_mr": ("mr", "हा क्यूआर सुरक्षित दिसतो. तुम्ही पुढे जाऊ शकता."),
    "alert_caution_mr": ("mr", "सावधान! या व्यवहारात थोडी शंका आहे. नाव आणि रक्कम तपासा."),
    "alert_danger_mr": ("mr", "सावधान! हा क्यूआर संशयास्पद आहे. पैसे येण्यासाठी पिन टाकू नका."),
    "alert_high_txn_mr": ("mr", "नवीन व्यक्तीला मोठी रक्कम पाठवत आहात. कृपया नीट तपासा."),
    # Hindi (hi)
    "alert_safe_hi": ("hi", "यह क्यूआर सुरक्षित दिखता है। आप आगे बढ़ सकते हैं।"),
    "alert_caution_hi": ("hi", "सावधान! इस भुगतान में कुछ संदेह है। नाम और राशि जांचें।"),
    "alert_danger_hi": ("hi", "सावधान! यह क्यूआर संदिग्ध है। पैसे पाने के लिए पिन न डालें।"),
    "alert_high_txn_hi": ("hi", "आप नए व्यक्ति को बड़ी राशि भेज रहे हैं। कृपया ध्यान से जांचें।"),
    # Tamil (ta)
    "alert_safe_ta": ("ta", "இந்த கியூஆர் பாதுகாப்பாக உள்ளது. நீங்கள் தொடரலாம்."),
    "alert_caution_ta": ("ta", "எச்சரிக்கை! இந்த பரிவர்த்தனையில் சந்தேகம் உள்ளது. பெயர் மற்றும் தொகையை சரிபார்க்கவும்."),
    "alert_danger_ta": ("ta", "எச்சரிக்கை! இது சந்தேகத்திற்கிடமான கியூஆர். பணம் பெற பின் நம்பர் போடாதீர்கள்."),
    "alert_high_txn_ta": ("ta", "புதிய நபருக்கு பெரிய தொகை அனுப்புகிறீர்கள். கவனமாக சரிபார்க்கவும்."),
    # English (en)
    "alert_safe_en": ("en", "This QR code looks safe. You may proceed."),
    "alert_caution_en": ("en", "Caution! Unverified details detected. Please verify payee name and amount."),
    "alert_danger_en": ("en", "Warning! Suspicious UPI QR detected. Never enter your PIN to receive money."),
    "alert_high_txn_en": ("en", "Alert! Large transfer to a new payee detected. Please double check."),
}


def main() -> None:
    for name, (lang, text) in CLIPS.items():
        out_path = OUT_DIR / f"{name}.mp3"
        tts = gTTS(text=text, lang=lang, slow=False)
        tts.save(str(out_path))
        print(f"Generated {out_path.name} ({out_path.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
