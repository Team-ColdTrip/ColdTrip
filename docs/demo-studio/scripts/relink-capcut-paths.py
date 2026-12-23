"""Relinks hardcoded Windows asset paths inside a backed-up CapCut draft_info.json
so the project opens cleanly on any other machine after cloning this repository.

Usage:
    python relink-capcut-paths.py --draft draft_info.json --demo-root "C:\\path\\to\\docs\\demo-studio"
"""
import argparse, json, os

MAPPING = [
    (r"assets\keyframes", "keyframes"),
    (r"assets\storyboard", "storyboard"),
    (r"assets\xray", "xray"),
    (r"assets\subs_v6", "overlays_v6"),
    (r"assets\audio", "audio"),
    (r"narration\clips_v5", r"narration\clips_v5"),
    (r"clips_v6", "clips"),
    (r"clips_v7_patch", "clips"),
]

def relink(obj, demo_root):
    if isinstance(obj, dict):
        return {k: relink(v, demo_root) for k, v in obj.items()}
    if isinstance(obj, list):
        return [relink(x, demo_root) for x in obj]
    if isinstance(obj, str) and ".demo-studio" in obj:
        norm = obj.replace("/", "\\")
        idx = norm.lower().find(".demo-studio\\")
        if idx >= 0:
            rel = norm[idx + len(".demo-studio\\"):]
            for old_prefix, new_prefix in MAPPING:
                if rel.lower().startswith(old_prefix.lower()):
                    tail = rel[len(old_prefix):].lstrip("\\")
                    return os.path.join(demo_root, new_prefix, tail)
    return obj

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--draft", required=True)
    ap.add_argument("--demo-root", required=True)
    args = ap.parse_args()
    data = json.load(open(args.draft, "r", encoding="utf-8"))
    out = relink(data, os.path.abspath(args.demo_root))
    json.dump(out, open(args.draft, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    print("Relinked:", args.draft, "->", args.demo_root)

if __name__ == "__main__":
    main()
