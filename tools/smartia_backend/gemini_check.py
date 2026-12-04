"""Verify whether Gemini is configured without exposing the key or making requests."""
import os
from common import root, tracked, read


def configured(value):
    return bool(value and value.strip() and value.strip().lower() not in {'tu_clave', 'your_key', 'your_api_key', 'changeme'})


def main():
    base = root()
    found = []
    for path in tracked(base, ('.java', '.py', '.properties', '.yml', '.yaml', '.ps1')):
        if 'tools/smartia_backend/' in path.relative_to(base).as_posix():
            continue
        if 'GEMINI_API_KEY' in read(path):
            found.append(path.relative_to(base))
    for path in found:
        print('Gemini environment reference:', path)
    print('GEMINI_API_KEY:', 'present' if configured(os.environ.get('GEMINI_API_KEY')) else 'missing or placeholder')
    print('No API request was made; this does not prove that the key is valid.')
    return 0 if found and configured(os.environ.get('GEMINI_API_KEY')) else 1


if __name__ == '__main__':
    raise SystemExit(main())
