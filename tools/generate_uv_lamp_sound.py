"""Original seamless fluorescent ballast hum; no sampled/copyrighted Backrooms audio."""
import math
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile
import wave


def main():
    ffmpeg = shutil.which('ffmpeg')
    if not ffmpeg:
        import imageio_ffmpeg
        ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    rate, seconds = 44100, 8
    frames = bytearray()
    # Integer cycles over eight seconds: no envelope restart or click at the loop boundary.
    for i in range(rate*seconds):
        t = i/rate
        wobble = 1+.055*math.sin(math.tau*.5*t)+.025*math.sin(math.tau*1.125*t)
        hum = sum(amp*math.sin(math.tau*freq*t) for freq, amp in
                  [(100, .32), (200, .18), (300, .10), (400, .06), (600, .035), (1200, .018), (2400, .008)])
        buzz = .035*math.sin(math.tau*1600*t+1.3*math.sin(math.tau*100*t))
        frames.extend(struct.pack('<h', round(32767*(hum*wobble+buzz)*.72)))
    output = Path(__file__).resolve().parents[1]/'src/main/resources/assets/cbc_gc/sounds/uv_lamp_hum.ogg'
    with tempfile.TemporaryDirectory(prefix='uv-hum-') as folder:
        source = Path(folder)/'hum.wav'
        with wave.open(str(source), 'wb') as audio:
            audio.setparams((1, 2, rate, 0, 'NONE', 'not compressed'))
            audio.writeframes(frames)
        subprocess.run([ffmpeg, '-hide_banner', '-loglevel', 'error', '-y', '-i', str(source),
                        '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '4', str(output)], check=True)
    print(output)


if __name__ == '__main__':
    main()
