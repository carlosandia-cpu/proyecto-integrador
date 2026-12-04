"""List Spring and Django configuration locations without printing secrets."""
import re
from common import root, tracked, read


def extract_ports(text):
    spring = re.findall(r'^\s*server\.port\s*=\s*(\d{1,5})\s*$', text, re.M)
    django = re.findall(r'\brunserver\s+(?:(?:localhost|[\d.]+):)?(\d{1,5})\b', text)
    return [(kind, int(port)) for kind, values in [('Spring Boot', spring), ('Django', django)]
            for port in values if 1 <= int(port) <= 65535]


def main():
    base = root()
    for path in tracked(base, ('.properties', '.yml', '.yaml', '.ps1', '.py', '.sh', '.bat')):
        if 'tools/smartia_backend/' in path.relative_to(base).as_posix():
            continue
        text = read(path)
        ports = extract_ports(text)
        db = bool(re.search(r'(?i)jdbc:(?:mariadb|mysql):|pymysql\.connect\s*\(|django\.db\.backends\.mysql', text))
        if ports or db or path.name in {'settings.py', 'application.yml', 'application.yaml', 'application.properties'}:
            print(path.relative_to(base), '|', ports or 'no literal port', '| database reference:', db)
    print('Only literal ports are listed; environment overrides and YAML nesting need manual review.')


if __name__ == '__main__':
    main()
