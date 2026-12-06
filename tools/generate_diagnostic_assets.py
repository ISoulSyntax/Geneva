"""Reproducible placeholder item art and synthetic game auscultation audio.

These are stylized game sounds, not clinical recordings or a medical training model.
Requires Pillow and ffmpeg (or imageio-ffmpeg). Does not touch existing assets.
"""
import math
import random
import shutil
import struct
import subprocess
import tempfile
import wave
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/cbc_gc"


def icons():
    folder = ASSETS / "textures/item"
    folder.mkdir(parents=True, exist_ok=True)
    for kind in ("thermometer", "stethoscope", "reflex_hammer", "thermometer_shards"):
        im = Image.new("RGBA", (32, 32))
        d = ImageDraw.Draw(im)
        if kind == "thermometer":
            d.line((9, 25, 24, 6), fill="#26353d", width=7)
            d.line((9, 25, 24, 6), fill="#c6e4e6", width=5)
            d.line((9, 25, 21, 10), fill="#d84e55", width=2)
            d.ellipse((5, 23, 12, 30), fill="#e8575d", outline="#26353d")
            for x, y in ((16, 15), (19, 11), (22, 7)):
                d.line((x, y, x + 3, y + 2), fill="#45606b")
        elif kind == "stethoscope":
            d.arc((5, 5, 24, 27), 0, 180, fill="#26353d", width=4)
            d.line((5, 16, 5, 5, 9, 2), fill="#a9c2c7", width=3)
            d.line((24, 16, 24, 5, 21, 2), fill="#a9c2c7", width=3)
            d.line((15, 26, 22, 29, 28, 23, 28, 18), fill="#35464d", width=3)
            d.ellipse((23, 12, 31, 20), fill="#b1ccd1", outline="#33464f", width=2)
        elif kind == "reflex_hammer":
            d.line((8, 29, 22, 9), fill="#283942", width=5)
            d.line((8, 29, 22, 9), fill="#adbec1", width=3)
            d.polygon(((13, 3), (29, 12), (25, 17)), fill="#b44244", outline="#2c3439")
        else:
            for p in (((3, 22), (12, 10), (10, 26)), ((15, 23), (25, 15), (24, 26)), ((12, 5), (18, 3), (16, 11))):
                d.polygon(p, fill="#b7e0e1", outline="#3d5965")
            d.line((4, 25, 10, 17), fill="#d84e55", width=2)
        im.save(folder / (kind + ".png"))


def sounds():
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        import imageio_ffmpeg
        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    folder = ASSETS / "sounds"
    folder.mkdir(parents=True, exist_ok=True)
    rate = 22050
    with tempfile.TemporaryDirectory(prefix="cbc_diagnostic_") as tmp:
        for mode in range(8):
            rng = random.Random(305 + mode)
            values = []
            low = 0.0
            for i in range(rate * 6):
                t = i / rate
                phase = (t / 3.0) % 1
                if mode & 4:
                    phase = ((t + .24 * math.sin(t * 2.3)) / 2.6) % 1
                envelope = max(0, math.sin(phase * math.pi * 2)) ** 1.4
                envelope += .5 * max(0, -math.sin(phase * math.pi * 2)) ** 1.7
                low += .24 * (rng.uniform(-1, 1) - low)
                signal = low * .5 * envelope
                if mode & 1:
                    signal += .13 * math.sin(2 * math.pi * (390 * t + 9 * math.sin(t * 3))) * envelope
                    signal += .08 * rng.uniform(-1, 1) * envelope * (1 if math.sin(t * 29) > .85 else 0)
                if mode & 2:
                    signal *= .28
                # Smooth edges to avoid clicks between replays.
                signal *= min(1, t / .06, (6 - t) / .06)
                values.append(struct.pack("<h", int(max(-1, min(1, signal)) * 30000)))
            wav = Path(tmp) / "breathing.wav"
            with wave.open(str(wav), "wb") as stream:
                stream.setnchannels(1)
                stream.setsampwidth(2)
                stream.setframerate(rate)
                stream.writeframes(b"".join(values))
            subprocess.run([ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", str(wav),
                            "-map_metadata", "-1", "-c:a", "libvorbis", "-q:a", "4",
                            str(folder / f"diagnostic_breath_{mode}.ogg")], check=True)


if __name__ == "__main__":
    icons()
    sounds()
    print("Generated diagnostic item icons and eight synthetic breathing variants.")
