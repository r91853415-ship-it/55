#!/usr/bin/env python3
"""Конвертирует voice_clips/<группа>/* в OGG (моно) и подключает их к моду. Нужны Python 3 и ffmpeg."""
import json, os, shutil, subprocess, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CLIPS = ROOT / "voice_clips"
RES = ROOT / "src/main/resources/assets/sonicexe"
OUT = RES / "sounds/voice"
GROUPS = ["spot", "taunt", "laugh", "search", "rage", "hurt", "lowhp", "kill", "spawn", "glitch", "rage_intro"]
EXT = {".mp3", ".wav", ".ogg", ".m4a", ".flac", ".aac", ".opus"}

if not shutil.which("ffmpeg"):
    sys.exit("ffmpeg не найден в PATH. Установи ffmpeg (https://ffmpeg.org) и повтори.")

sounds_path = RES / "sounds.json"
sounds = json.loads(sounds_path.read_text(encoding="utf8")) if sounds_path.exists() else {}
for g in GROUPS:
    sounds.pop("voice_" + g, None)
if OUT.exists():
    shutil.rmtree(OUT)

available = []
for g in GROUPS:
    files = sorted(p for p in (CLIPS / g).glob("*") if p.suffix.lower() in EXT) if (CLIPS / g).is_dir() else []
    if not files:
        continue
    (OUT / g).mkdir(parents=True, exist_ok=True)
    entries = []
    for i, f in enumerate(files, 1):
        dst = OUT / g / f"{g}_{i}.ogg"
        cmd = ["ffmpeg", "-y", "-v", "error", "-i", str(f), "-vn", "-map_metadata", "-1", "-ac", "1", "-ar", "44100",
               "-af", "silenceremove=start_periods=1:start_threshold=-50dB,loudnorm=I=-16:TP=-1.5:LRA=11",
               "-c:a", "libvorbis", "-q:a", "5", str(dst)]
        r = subprocess.run(cmd)
        if r.returncode != 0:
            print("  пропущен (ошибка ffmpeg):", f.name)
            continue
        entries.append({"name": f"sonicexe:voice/{g}/{g}_{i}", "volume": 1.0})
    if entries:
        sounds["voice_" + g] = {"sounds": entries}
        available.append(g)
        print(f"{g}: {len(entries)} клип(ов)")

sounds_path.write_text(json.dumps(sounds, indent=2, ensure_ascii=False), encoding="utf8")
(RES / "voice_manifest.json").write_text(json.dumps({"groups": available}, indent=2), encoding="utf8")
print("Готово. Группы с озвучкой:", ", ".join(available) if available else "нет (папки voice_clips пусты)")
print("Теперь пересобери мод (gradlew build).")
