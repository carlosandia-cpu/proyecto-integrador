"""Read-only database diagnostics: TCP availability and SQL file inventory."""
import argparse
import hashlib
import socket
from common import root, tracked


def sql_digest(data):
    return hashlib.sha256(data).hexdigest()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--host', default='127.0.0.1')
    p.add_argument('--port', type=int, default=3306)
    p.add_argument('--inventory-only', action='store_true')
    a = p.parse_args()
    base = root()
    for file in tracked(base, ('.sql',)):
        print(sql_digest(file.read_bytes())[:12], file.relative_to(base))
    if a.inventory_only:
        return 0
    try:
        with socket.create_connection((a.host, a.port), timeout=3):
            print('Database TCP port reachable; credentials/schema NOT verified.')
            return 0
    except OSError:
        print('Database TCP port unavailable. Check service and configured host/port.')
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
