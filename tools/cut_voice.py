#!/usr/bin/env python3
"""Вырезает кусок из длинной записи в папку группы:
   python tools/cut_voice.py voice_clips/_source/voice_sample.mp3 12.4 15.1 rage_intro
   (файл, начало в секундах, конец в секундах, группа: spot taunt laugh search rage hurt lowhp kill spawn glitch rage_intro)
Потом запусти python tools/add_voice.py."""
import subprocess, sys
from pathlib import Path

if len(sys.argv) != 5:
    sys.exit(__doc__)
src, start, end, group = sys.argv[1], float(sys.argv[2]), float(sys.argv[3]), sys.argv[4]
dst_dir = Path(__file__).resolve().parent.parent / "voice_clips" / group
dst_dir.mkdir(parents=True, exist_ok=True)
n = len(list(dst_dir.glob("cut_*.wav"))) + 1
dst = dst_dir / f"cut_{n}.wav"
subprocess.run(["ffmpeg", "-y", "-v", "error", "-ss", str(start), "-to", str(end), "-i", src, str(dst)], check=True)
print("готово:", dst)
