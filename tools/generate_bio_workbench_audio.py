#!/usr/bin/env python3
"""Convert the user-supplied workbench recording, matching Create's cogs loudness.

Usage: python tools/generate_bio_workbench_audio.py path/to/recording.mp3
Requires ffmpeg or imageio-ffmpeg. Keeps the full recording, outputs mono Vorbis,
and does not replace the existing completion bell. Never regenerates the old synth.
"""
import argparse
import array
import json
import os
import re
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    root = Path(__file__).resolve().parents[1]
    parser.add_argument('--create-jar', type=Path, default=root/'run/client/mods/create-1.21.1-6.0.10.jar')
    args = parser.parse_args()
    ffmpeg = shutil.which('ffmpeg')
    if not ffmpeg:
        import imageio_ffmpeg
        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()

    def measure(path, mono=False):
        filters = ('aformat=channel_layouts=mono,' if mono else '') + 'loudnorm=I=-23:TP=-1:LRA=11:print_format=json'
        result = subprocess.run([ffmpeg, '-hide_banner', '-i', str(path), '-vn', '-map', '0:a:0',
                                 '-af', filters, '-f', 'null', '-'], capture_output=True, check=True)
        return json.loads(re.findall(r'\{[^{}]+\}', result.stderr.decode('utf-8', errors='replace'))[-1])

    pcm = subprocess.run([ffmpeg, '-v', 'error', '-i', str(args.source), '-vn', '-map', '0:a:0',
                          '-ac', '1', '-ar', '44100', '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    samples = array.array('f'); samples.frombytes(pcm)
    duration = len(samples)/44100
    if duration < .1:
        raise ValueError('Source recording is too short')
    temp_root = Path(os.environ.get('LOCALAPPDATA', str(root)))/'Temp/opencode'
    temp_root.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='workbench-audio-', dir=temp_root) as directory:
        reference = Path(directory)/'create-cogs.ogg'
        with zipfile.ZipFile(args.create_jar) as jar:
            reference.write_bytes(jar.read('assets/create/sounds/cogs.ogg'))
        target_i = float(measure(reference)['input_i'])
        source_i = float(measure(args.source, mono=True)['input_i'])
        gain = target_i-source_i
        filters = f'aformat=channel_layouts=mono,volume={gain:.4f}dB,afade=t=in:d=0.02,afade=t=out:st={duration-.02:.6f}:d=0.02'
        converted = Path(directory)/'mechanism.ogg'
        subprocess.run([ffmpeg, '-v', 'error', '-y', '-i', str(args.source), '-vn', '-map', '0:a:0',
                        '-map_metadata', '-1', '-af', filters, '-ac', '1', '-ar', '44100',
                        '-c:a', 'libvorbis', '-q:a', '5', str(converted)], check=True)
        result = measure(converted)
        if abs(float(result['input_i'])-target_i) > .5 or float(result['input_tp']) > -1:
            raise ValueError(f'Audio loudness/peak validation failed: {result}')
        target = root/'src/main/resources/assets/cbc_gc/sounds/bioworkbench_mechanism.ogg'
        target.write_bytes(converted.read_bytes())
        print(f'{duration:.3f}s, mono 44100Hz; Create reference {target_i:.2f} LUFS; '
              f'converted {result["input_i"]} LUFS, true peak {result["input_tp"]} dBTP; gain {gain:.2f}dB')


if __name__ == '__main__':
    main()
