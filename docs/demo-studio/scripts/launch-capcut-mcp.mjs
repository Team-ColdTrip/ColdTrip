// Wrapper launcher for capcut-mcp that adds local ffmpeg-static & ffprobe-static
// to PATH for this child process only (no global system PATH modification).
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studioRoot = path.resolve(__dirname, '..');
const ffmpegDir = path.join(studioRoot, 'node_modules', 'ffmpeg-static');
const ffprobeDir = path.join(studioRoot, 'node_modules', 'ffprobe-static', 'bin', 'win32', 'x64');

process.env.PATH = [ffprobeDir, ffmpegDir, process.env.PATH || ''].join(path.delimiter);

await import(pathToFileURL(path.join(studioRoot, 'capcut-mcp', 'src', 'server.js')).href);
