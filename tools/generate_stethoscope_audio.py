"""Original stylized listening audio, not clinical recordings.

Create's steam is a stylistic analogue only: no external sound samples are read.
Writes only the eight diagnostic OGGs; no item textures or other audio are touched.
"""
import math
import random
import shutil
import struct
import subprocess
import tempfile
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RATE = 22050
SECONDS = 12


def samples(mode):
    if not 0 <= mode < 8:
        raise ValueError("observation")
    # Weakening must remain an amplitude change, not a separately normalized clip.
    rng = random.Random(631911)
    body = rumble = 0.0
    result = []
    for i in range(RATE * SECONDS):
        t = i / RATE
        phase = t / 3.0
        if mode & 4:
            phase += .19 * math.sin(math.tau * t / SECONDS)
            phase += .065 * math.sin(3 * math.tau * t / SECONDS)
        phase %= 1
        inhale = math.sin(math.pi * phase / .42) ** 1.4 if phase < .42 else 0
        exhale = .60 * math.sin(math.pi * (phase - .50) / .40) ** 1.6 if .50 < phase < .90 else 0
        envelope = inhale + exhale
        noise = rng.uniform(-1, 1)
        body += .22 * (noise - body)
        rumble += .025 * (noise - rumble)
        signal = (body - rumble) * .85
        if mode & 1:
            # Subdued tonal component and short textured noise, not an alarm.
            signal += .035 * math.sin(math.tau * (315*t + 1.3*math.sin(math.tau*t/3)))
            signal += .22 * noise * max(0, math.sin(t*41 + 2*math.sin(t*3))) ** 18
        signal *= envelope * (.35 if mode & 2 else 1)
        # All cycle endpoints are quiet, including the irregular periodic warp.
        signal *= min(1, t/.025, (SECONDS-t)/.025)
        result.append(max(-32767, min(32767, round(signal * 30000))))
    return result


def generate():
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        import imageio_ffmpeg
        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    destination = ROOT / "src/main/resources/assets/cbc_gc/sounds"
    destination.mkdir(parents=True, exist_ok=True)
    temp = Path.home() / "AppData/Local/Temp/opencode"
    with tempfile.TemporaryDirectory(prefix="stethoscope_", dir=temp if temp.is_dir() else None) as directory:
        for mode in range(8):
            wav = Path(directory) / "breathing.wav"
            with wave.open(str(wav), "wb") as stream:
                stream.setnchannels(1)
                stream.setsampwidth(2)
                stream.setframerate(RATE)
                pcm = samples(mode)
                stream.writeframes(struct.pack(f"<{len(pcm)}h", *pcm))
            subprocess.run([ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", str(wav),
                            "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "4",
                            str(destination / f"diagnostic_breath_{mode}.ogg")], check=True)
    print("Generated eight original 12-second private listening loops.")


if __name__ == "__main__":
    generate()
