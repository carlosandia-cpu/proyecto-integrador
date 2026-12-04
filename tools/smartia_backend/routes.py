"""Find route declarations in Java and Django (heuristic, no source writes)."""
import re
from common import root, tracked, read

PATTERN = re.compile(r'@(?:Request|Get|Post|Put|Patch|Delete)Mapping\b|\b(?:path|re_path)\s*\(')


def declarations(text):
    return [(n, line.strip()) for n, line in enumerate(text.splitlines(), 1)
            if PATTERN.search(line) and not line.lstrip().startswith(('#', '//', '*'))]


def main():
    base = root()
    for path in tracked(base, ('.java', '.py')):
        if path.suffix == '.py' and path.name != 'urls.py':
            continue
        for n, line in declarations(read(path)):
            print(f'{path.relative_to(base)}:{n}: {line}')
    print('Review class prefixes and included Django routes manually; this is a declaration inventory.')


if __name__ == '__main__':
    main()
