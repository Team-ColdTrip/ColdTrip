"""Generates a clean, non-intrusive, copyright-free warm ambient stereo BGM (320s)
specifically voiced to sit gently under Korean voiceover narration (soft Rhodes-like
harmonic progression + airy low-pass pad, subtle pulse, smooth fade-in/out)."""
import math, os, struct, wave

OUT = r"C:\SSAFY\workspace\1stprj\.demo-studio\assets\audio\coldtrip_bgm_ambient.wav"
os.makedirs(os.path.dirname(OUT), exist_ok=True)

SR = 44100
DUR = 320.0
BAR = 4.0  # 4s per chord (60 BPM calm breathing feel)

# Uplifting yet ultra-calm medical-travel chord cycle: Fmaj7 -> Cmaj7 -> Am7 -> G6 -> Dm7 -> Em7 -> Fmaj7 -> Gsus4
CHORDS = [
    [174.61, 220.00, 261.63, 329.63],  # Fmaj7
    [130.81, 196.00, 246.94, 329.63],  # Cmaj7
    [110.00, 164.81, 196.00, 261.63],  # Am7
    [98.00,  164.81, 196.00, 246.94],  # G6
    [146.83, 220.00, 261.63, 329.63],  # Dm9
    [164.81, 196.00, 246.94, 293.66],  # Em7
    [174.61, 220.00, 261.63, 329.63],  # Fmaj7
    [196.00, 261.63, 293.66, 392.00],  # Gsus4
]

n_samples = int(SR * DUR)
buf = bytearray(n_samples * 4)  # 16-bit stereo

# Precompute subtle gentle arpeggio offsets
arp_times = [0.0, 1.0, 2.0, 3.0]

# Render bar by bar using fast pure-math loop with smooth chord envelopes
for i in range(n_samples):
    t = i / SR
    bar_idx = int(t / BAR)
    local_t = t - bar_idx * BAR
    chord = CHORDS[bar_idx % len(CHORDS)]

    # Smooth cross-fading pad envelope
    env_pad = math.sin(math.pi * min(1.0, local_t / BAR)) ** 0.55
    pad_l = 0.0
    pad_r = 0.0
    for k, freq in enumerate(chord):
        # Soft gentle detune for warm stereo width
        det = 0.9985 if k % 2 == 0 else 1.0015
        s_base = math.sin(2.0 * math.pi * freq * t)
        s_warm = 0.25 * math.sin(2.0 * math.pi * freq * 2.0 * t)
        val = (s_base + s_warm) * (0.34 if k == 0 else 0.21)
        if k % 2 == 0:
            pad_l += val * 0.72 + math.sin(2.0 * math.pi * freq * det * t) * 0.14
            pad_r += val * 0.42 + math.sin(2.0 * math.pi * freq * det * t) * 0.28
        else:
            pad_r += val * 0.72 + math.sin(2.0 * math.pi * freq * det * t) * 0.14
            pad_l += val * 0.42 + math.sin(2.0 * math.pi * freq * det * t) * 0.28

    # Gentle electric-piano shimmer pluck (very subtle, avoids distracting TTS)
    arp_idx = int(local_t)
    arp_lt = local_t - arp_idx
    arp_note = chord[(arp_idx + (bar_idx % 2)) % len(chord)] * 2.0
    env_arp = math.exp(-arp_lt * 2.9) * min(1.0, arp_lt * 55.0)
    arp = (math.sin(2.0 * math.pi * arp_note * t) * 0.8 + 0.2 * math.sin(2.0 * math.pi * arp_note * 2.0 * t)) * env_arp * 0.085

    # Gentle slow breath LFO
    breath = 0.92 + 0.08 * math.sin(2.0 * math.pi * t / 12.0)

    # Master fade-in (2.5s) and fade-out (4.5s)
    fade = 1.0
    if t < 2.5:
        fade = t / 2.5
    elif t > DUR - 4.5:
        fade = max(0.0, (DUR - t) / 4.5)

    gain = 0.42 * breath * fade
    l = max(-0.98, min(0.98, (pad_l * env_pad + arp * 0.9) * gain))
    r = max(-0.98, min(0.98, (pad_r * env_pad + arp * 1.1) * gain))
    struct.pack_into("<hh", buf, i * 4, int(l * 32767), int(r * 32767))

with wave.open(OUT, "wb") as wf:
    wf.setnchannels(2)
    wf.setsampwidth(2)
    wf.setframerate(SR)
    wf.writeframes(buf)

print("Generated ambient BGM:", OUT, f"{os.path.getsize(OUT)/1024/1024:.2f} MB", f"({DUR:.0f}s)")
