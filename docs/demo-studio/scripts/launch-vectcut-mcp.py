"""Wrapper launcher for VectCutAPI MCP server that prepends local ffmpeg/ffprobe."""
import os
import runpy
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
STUDIO_ROOT = os.path.abspath(os.path.join(SCRIPT_DIR, ".."))
VECTCUT_ROOT = os.path.join(STUDIO_ROOT, "VectCutAPI")
FFMPEG_DIR = os.path.join(STUDIO_ROOT, "node_modules", "ffmpeg-static")
FFPROBE_DIR = os.path.join(STUDIO_ROOT, "node_modules", "ffprobe-static", "bin", "win32", "x64")

os.environ["PATH"] = os.pathsep.join([FFPROBE_DIR, FFMPEG_DIR, os.environ.get("PATH", "")])
os.environ["PYTHONPATH"] = VECTCUT_ROOT
os.environ["PYTHONIOENCODING"] = "utf-8"

os.chdir(VECTCUT_ROOT)
sys.path.insert(0, VECTCUT_ROOT)
runpy.run_path(os.path.join(VECTCUT_ROOT, "mcp_server.py"), run_name="__main__")
