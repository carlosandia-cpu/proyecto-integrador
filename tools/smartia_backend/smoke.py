"""Run explicitly selected read-only HTTP checks against a running local backend."""
import argparse
from urllib.parse import urlsplit
from urllib.request import Request, build_opener, HTTPRedirectHandler
from urllib.error import HTTPError, URLError


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def parse_case(value):
    path, sep, status = value.rpartition('=')
    parts = urlsplit(path)
    if not sep or not path.startswith('/') or path.startswith('//') or parts.netloc or parts.scheme or parts.fragment or not status.isdigit() or not 100 <= int(status) <= 599:
        raise argparse.ArgumentTypeError('Use /route=HTTP_STATUS, e.g. /api/areas=200')
    return path, int(status)


def check(base, path, expected):
    try:
        with build_opener(NoRedirect()).open(Request(base.rstrip('/') + path, method='GET'), timeout=5) as response:
            actual = response.status
    except HTTPError as error:
        actual = error.code
        error.close()
    except (URLError, OSError):
        actual = None
    print(f'{path}: expected {expected}, received {actual}; ' + ('PASS' if actual == expected else 'FAIL'))
    return actual == expected


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--base', required=True)
    p.add_argument('--case', action='append', required=True, type=parse_case)
    a = p.parse_args()
    parts = urlsplit(a.base)
    if parts.scheme not in ('http', 'https') or parts.hostname not in ('localhost', '127.0.0.1', '::1') or parts.username or parts.password or parts.path not in ('', '/') or parts.query or parts.fragment:
        p.error('Use a local HTTP(S) origin, without credentials or paths.')
    outcomes = [check(a.base, path, status) for path, status in a.case]
    return 0 if all(outcomes) else 1


if __name__ == '__main__':
    raise SystemExit(main())
