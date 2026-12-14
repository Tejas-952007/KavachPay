"""Synthesize crisp fintech acoustic earcons (SFX) and master ElevenLabs-grade neural voice alerts via edge-tts."""
import asyncio
import subprocess
from pathlib import Path
import numpy as np
from scipy.io import wavfile
import edge_tts

RAW_DIR = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"
TMP_DIR = Path(__file__).resolve().parent / "tmp_audio"
RAW_DIR.mkdir(parents=True, exist_ok=True)
TMP_DIR.mkdir(parents=True, exist_ok=True)

SR = 44100

NEURAL_VOICES = {
    "mr": "mr-IN-AarohiNeural",
    "hi": "hi-IN-SwaraNeural",
    "ta": "ta-IN-PallaviNeural",
    "en": "en-IN-NeerjaNeural",
}


def tone(freq: float, dur: float, amp: float = 0.35, attack: float = 0.008) -> np.ndarray:
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    wave = np.sin(2 * np.pi * freq * t) + 0.18 * np.sin(2 * np.pi * freq * 2 * t)
    env = np.exp(-t * (4.5 / dur))
    att_samples = max(1, int(SR * attack))
    env[:att_samples] *= np.linspace(0, 1, att_samples)
    return (wave * env * amp).astype(np.float32)


def save_wav(path: Path, data: np.ndarray) -> None:
    peak = np.max(np.abs(data))
    if peak > 0.95:
        data = data * (0.95 / peak)
    pcm = (data * 32767).astype(np.int16)
    wavfile.write(str(path), SR, pcm)


def build_sfx() -> dict[str, Path]:
    n1 = tone(1046.50, 0.22, 0.40)
    n2 = tone(1567.98, 0.38, 0.42)
    safe = np.zeros(int(SR * 0.50), dtype=np.float32)
    safe[:len(n1)] += n1
    offset = int(SR * 0.10)
    safe[offset:offset + len(n2)] += n2[:len(safe) - offset]
    safe_path = RAW_DIR / "sfx_safe.wav"
    save_wav(safe_path, safe)

    p1 = tone(880.0, 0.18, 0.38)
    caution = np.zeros(int(SR * 0.42), dtype=np.float32)
    caution[:len(p1)] += p1
    off2 = int(SR * 0.18)
    caution[off2:off2 + len(p1)] += p1[:len(caution) - off2]
    caution_path = RAW_DIR / "sfx_caution.wav"
    save_wav(caution_path, caution)

    d1 = tone(587.33, 0.20, 0.45)
    d2 = tone(392.00, 0.32, 0.48)
    danger = np.zeros(int(SR * 0.56), dtype=np.float32)
    danger[:len(d1)] += d1
    off_d = int(SR * 0.16)
    danger[off_d:off_d + len(d2)] += d2[:len(danger) - off_d]
    danger_path = RAW_DIR / "sfx_danger.wav"
    save_wav(danger_path, danger)

    return {"safe": safe_path, "caution": caution_path, "danger": danger_path}


PHRASES = {
    "alert_safe_mr": ("mr", "safe", "व्हेरिफाईड क्यूआर. सुरक्षित आहे."),
    "alert_caution_mr": ("mr", "caution", "सावधान. नाव आणि रक्कम तपासा."),
    "alert_danger_mr": ("mr", "danger", "धोका! हा बनावट क्यूआर असू शकतो. पिन टाकू नका."),
    "alert_high_txn_mr": ("mr", "caution", "नवीन व्यक्तीला मोठी रक्कम. नीट तपासा."),

    "alert_safe_hi": ("hi", "safe", "वेरिफाइड क्यूआर। बिल्कुल सुरक्षित है।"),
    "alert_caution_hi": ("hi", "caution", "सावधान। नाम और राशि जांचें।"),
    "alert_danger_hi": ("hi", "danger", "खतरा! संदिग्ध क्यूआर। पिन न डालें।"),
    "alert_high_txn_hi": ("hi", "caution", "नए व्यक्ति को बड़ी राशि। ध्यान से जांचें।"),

    "alert_safe_ta": ("ta", "safe", "சரிபார்க்கப்பட்டது. பாதுகாப்பானது."),
    "alert_caution_ta": ("ta", "caution", "எச்சரிக்கை. பெயர் மற்றும் தொகையை சரிபார்க்கவும்."),
    "alert_danger_ta": ("ta", "danger", "ஆபத்து! சந்தேகமான கியூஆர். பின் போடாதீர்கள்."),
    "alert_high_txn_ta": ("ta", "caution", "புதிய நபருக்கு பெரிய தொகை. சரிபார்க்கவும்."),

    "alert_safe_en": ("en", "safe", "Verified QR. Safe to pay."),
    "alert_caution_en": ("en", "caution", "Caution. Verify payee and amount."),
    "alert_danger_en": ("en", "danger", "Danger! Suspicious QR. Never enter your PIN."),
    "alert_high_txn_en": ("en", "caution", "High amount to a new payee. Double check."),
}


async def generate_all() -> None:
    sfx_map = build_sfx()
    print("Built crisp fintech SFX:", [p.name for p in sfx_map.values()])

    for name, (lang, sfx_key, text) in PHRASES.items():
        raw_tts = TMP_DIR / f"{name}_neural.mp3"
        out_mp3 = RAW_DIR / f"{name}.mp3"
        voice = NEURAL_VOICES[lang]
        communicate = edge_tts.Communicate(text=text, voice=voice, rate="+8%")
        await communicate.save(str(raw_tts))

        sfx_wav = sfx_map[sfx_key]
        cmd = [
            "ffmpeg", "-y", "-loglevel", "error",
            "-i", str(sfx_wav),
            "-i", str(raw_tts),
            "-filter_complex",
            "[1:a]aresample=44100,loudnorm=I=-14:TP=-1.5[v];"
            "[0:a][v]concat=n=2:v=0:a=1[out]",
            "-map", "[out]", "-b:a", "128k", str(out_mp3)
        ]
        subprocess.run(cmd, check=True)
        print(f"Mastered neural {out_mp3.name} ({voice}, {out_mp3.stat().st_size} bytes)")


if __name__ == "__main__":
    asyncio.run(generate_all())
