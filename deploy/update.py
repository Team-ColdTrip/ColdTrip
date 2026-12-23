"""Run as the deployment user from ~/coldtrip-prod. No repository credentials."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import time
import urllib.request

REPO = 'Team-ColdTrip/ColdTrip'


def api(path):
    with urllib.request.urlopen(f'https://api.github.com/repos/{REPO}/{path}', timeout=20) as response:
        return json.load(response)


def compose(*args):
    return subprocess.check_output(['docker', 'compose', *args], timeout=100)


def restart():
    compose('up', '-d', '--force-recreate', '--no-deps', 'backend', 'frontend')
    for _ in range(30):
        time.sleep(3)
        try:
            health = compose('exec', '-T', 'frontend', 'wget', '-T', '3', '-qO-',
                             'http://backend:8080/actuator/health')
            if json.loads(health)['status'] == 'UP':
                for path in ('/', '/api/v1/news'):
                    urllib.request.urlopen('http://127.0.0.1:18081' + path, timeout=5).close()
                return
        except (OSError, subprocess.SubprocessError, ValueError, KeyError):
            continue
    raise RuntimeError('ColdTrip readiness failed')


def update():
    os.chdir(Path.home() / 'coldtrip-prod')
    current = Path('deployed.sha')
    sha = api('commits/main')['sha']
    if current.exists() and current.read_text().strip() == sha:
        print('Already deployed:', sha[:12])
        return
    runs = api(f'actions/runs?event=push&branch=main&head_sha={sha}&per_page=100')
    run = next((r for r in runs['workflow_runs'] if r['path'] == '.github/workflows/coldtrip-deploy.yml'
                and r['head_sha'] == sha and r['conclusion'] == 'success'), None)
    if not run:
        raise SystemExit('No successful production build for main ' + sha[:12] + '. Check GitHub Actions.')
    rid, attempt = run['id'], run['run_attempt']
    jobs = api(f'actions/runs/{rid}/attempts/{attempt}/jobs')['jobs']
    url = f'https://github.com/{REPO}/releases/download/coldtrip-{rid}-{attempt}/coldtrip.tar.gz'
    with tempfile.TemporaryDirectory(dir='.') as tmp:
        stage = Path(tmp)
        package = stage / 'bundle'
        with urllib.request.urlopen(url, timeout=90) as response, package.open('wb') as out:
            shutil.copyfileobj(response, out)
        with package.open('rb') as src:
            digest = hashlib.file_digest(src, 'sha256').hexdigest()
        if not any(j['name'] == 'Verified ' + digest and j['conclusion'] == 'success' for j in jobs):
            raise RuntimeError('Unexpected build digest')
        with tarfile.open(package) as archive:
            for item in archive:
                if not (item.isfile() or item.isdir()) or not (
                        item.name in ('app.jar', 'dist') or item.name.startswith('dist/')):
                    raise ValueError('Invalid archive')
                archive.extract(item, stage, filter='data')
        if not (stage / 'dist/index.html').is_file() or not (stage / 'app.jar').is_file():
            raise ValueError('Missing deployment files')
        if api('commits/main')['sha'] != sha:
            raise SystemExit('main changed. Run again after CI finishes.')
        backup = Path('previous')
        backup.mkdir(exist_ok=True)
        if (backup / 'dist').exists():
            shutil.rmtree(backup / 'dist')
        swapped = []
        try:
            for name in ('app.jar', 'dist'):
                os.replace(name, backup / name)
                swapped.append(name)
                os.replace(stage / name, name)
            restart()
            current.write_text(sha)
            print('ColdTrip healthy:', sha[:12])
        except Exception:
            for name in swapped:
                if Path(name).exists():
                    os.replace(name, stage / name)
                os.replace(backup / name, name)
            restart()
            raise


if __name__ == '__main__':
    import fcntl
    lock = (Path.home() / 'coldtrip-prod/.deploy.lock').open('a')
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    update()
