import asyncio, json, os, re, subprocess
import edge_tts

STUDIO = r"C:\SSAFY\workspace\1stprj\.demo-studio"
PHONETIC = os.path.join(STUDIO, "narration", "coldtrip-tts-v5-phonetic.txt")
OUT_DIR = os.path.join(STUDIO, "narration", "clips_v5")
FFPROBE = os.path.join(STUDIO, "node_modules", "ffprobe-static", "bin", "win32", "x64", "ffprobe.exe")
VOICE = "ko-KR-SunHiNeural"
RATE = "+3%"  # Slightly calmer documentary pacing for a rich ~4m50s film!

os.makedirs(OUT_DIR, exist_ok=True)

def get_dur(path):
    out = subprocess.check_output([
        FFPROBE, "-v", "error", "-show_entries", "format=duration",
        "-of", "default=nw=1:nk=1", path
    ], text=True).strip()
    return float(out)

async def main():
    raw = open(PHONETIC, "r", encoding="utf-8").read()
    blocks = re.findall(r"\[([^\]]+)\]\s*\n([^\n#]+)", raw)
    result = {}
    for i, (key, text) in enumerate(blocks, 1):
        text = text.strip()
        mp3 = os.path.join(OUT_DIR, f"{i:02d}_{key}.mp3")
        await edge_tts.Communicate(text, VOICE, rate=RATE).save(mp3)
        dur = round(get_dur(mp3), 3)
        result[key] = {"mp3": mp3, "dur": dur, "text": text}
        print(f"{i:02d} {key}: {dur:.2f}s")
    with open(os.path.join(OUT_DIR, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(result, f, indent=2, ensure_ascii=False)
    total = sum(v["dur"] for v in result.values())
    print(f"=== V5 TTS DONE ({len(result)} clips, total audio {total:.2f}s) ===")

asyncio.run(main())
