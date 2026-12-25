"""Check that every link into the docs still lands.

    python -I tools/docs/check_links.py

Covers relative links (and their #anchors) in every tracked or new Markdown file, and every docs/... path mentioned
in code comments and scripts. Exits 1 and lists the broken ones.
"""
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CODE = ('.java', '.py', '.sh', '.json', '.gradle', '.properties', '.yml')
MD_LINK = re.compile(r'\]\(([^)\s]+)\)')
CODE_PATH = re.compile(r'\bdocs/[\w./-]+?\.md(?:#[\w-]+)?')
FENCE = re.compile(r'^```.*?^```', re.M | re.S)


def files():
    out = subprocess.run(['git', 'ls-files', '-co', '--exclude-standard'], cwd=ROOT, capture_output=True, text=True, check=True)
    return [f for f in out.stdout.splitlines() if os.path.isfile(os.path.join(ROOT, f))]


def read(path):
    with open(os.path.join(ROOT, path), encoding='utf-8') as f:
        return f.read()


def anchors(path):
    """The anchors GitHub gives a page's headings."""
    seen, out = {}, set()
    for line in FENCE.sub('', read(path)).splitlines():
        m = re.match(r'#{1,6}\s+(.*)', line)
        if not m:
            continue
        text = re.sub(r'\[([^\]]*)\]\([^)]*\)', r'\1', m.group(1)).strip().lower()
        slug = re.sub(r'[^\w\- ]', '', text).replace(' ', '-')
        n = seen.get(slug, 0)
        seen[slug] = n + 1
        out.add(f'{slug}-{n}' if n else slug)
    return out


def problem(target, anchor):
    if not os.path.exists(os.path.join(ROOT, target)):
        return 'missing file'
    if anchor and target.endswith('.md') and anchor not in anchors(target):
        return 'missing heading'
    return None


def main():
    broken, checked = [], 0
    for f in files():
        if f.endswith('.md'):
            text = FENCE.sub('', read(f))
            found = [t for t in MD_LINK.findall(text) if not re.match(r'[a-z]+:', t)]
            links = [(t, os.path.normpath(os.path.join(os.path.dirname(f), t.split('#')[0])) if t.split('#')[0] else f) for t in found]
        elif f.endswith(CODE):
            links = [(t, t.split('#')[0]) for t in CODE_PATH.findall(read(f))]
        else:
            continue
        for link, target in links:
            checked += 1
            why = problem(target.replace('\\', '/'), link.partition('#')[2])
            if why:
                broken.append(f'{f}: {link} ({why})')
    print('\n'.join(broken))
    print(f'{checked} links checked, {len(broken)} broken')
    return 1 if broken else 0


if __name__ == '__main__':
    sys.exit(main())
