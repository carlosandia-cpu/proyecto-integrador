"""Read tracked project files without modifying application sources."""
from pathlib import Path
import subprocess


def root():
    return Path(subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip())


def tracked(base, suffixes=()):
    raw = subprocess.check_output(['git', '-C', str(base), 'ls-files', '-z'])
    for item in raw.decode('utf-8', errors='replace').split('\0'):
        if not item:
            continue
        path = base / item
        if path.is_file() and (not suffixes or path.suffix.lower() in suffixes):
            if not set(path.relative_to(base).parts) & {'node_modules', 'target', 'build', '.gradle', '.venv', 'venv'}:
                yield path


def read(path):
    return path.read_text(encoding='utf-8-sig', errors='replace')
