"""Convert the owner's supplied vomiting recording to Minecraft OGG, without changing the source.

Usage: python tools/generate_vomiting_sound.py D:/Download/5a8a2c2bb9e99c6.mp3
Requires ffmpeg on PATH or imageio-ffmpeg (conversion only, not a mod dependency).
"""
import argparse
from pathlib import Path
import shutil
import subprocess


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    source = parser.parse_args().source.resolve(strict=True)
    ffmpeg = shutil.which('ffmpeg')
    if not ffmpeg:
        import imageio_ffmpeg
        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    output = Path(__file__).resolve().parents[1]/'src/main/resources/assets/cbc_gc/sounds/symptom_vomiting.ogg'
    if source == output.resolve():
        parser.error('Source and output must differ')
    subprocess.run([ffmpeg, '-hide_banner', '-loglevel', 'error', '-y', '-i', str(source),
                    '-vn', '-map_metadata', '-1', '-ac', '1', '-ar', '44100',
                    '-c:a', 'libvorbis', '-q:a', '4', str(output)], check=True)
    print('Converted supplied recording to mono 44.1kHz OGG:', output)


if __name__ == '__main__':
    main()
