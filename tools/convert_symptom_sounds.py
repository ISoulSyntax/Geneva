"""Convert supplied MP3 recordings to Minecraft mono OGG assets.

Usage: python tools/convert_symptom_sounds.py D:/Download
Requires ffmpeg on PATH or the imageio-ffmpeg Python package.
The original recordings are never modified.
"""
import argparse
from pathlib import Path
import shutil
import subprocess


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    args = parser.parse_args()
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        import imageio_ffmpeg
        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    output = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/sounds"
    jobs = [
        ("cough-1.mp3", "symptom_cough.ogg", []),
        ("ca3b19c92a036ef.mp3", "symptom_headache.ogg",
         ["-t", "1.5", "-af", "volume=23dB,afade=t=out:st=1.25:d=0.25"]),
        ("man-sick-cold-shiver-01.mp3", "symptom_chills.ogg", []),
        ("419748_224745.mp3", "symptom_tinnitus.ogg", []),
        ("a369a31d6811d1f.mp3", "symptom_breathing.ogg", []),
    ]
    for source, target, filters in jobs:
        subprocess.run([ffmpeg, "-hide_banner", "-loglevel", "error", "-y",
                        "-i", str(args.source / source), "-vn", "-map_metadata", "-1",
                        "-ac", "1", "-ar", "44100", *filters,
                        "-c:a", "libvorbis", "-q:a", "4", str(output / target)], check=True)
        print(target)


if __name__ == "__main__":
    main()
