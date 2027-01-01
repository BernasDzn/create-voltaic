#!/usr/bin/env python3
"""What the workflow needs to publish a version. See docs/RELEASING.md.

    release.py check TAG       the tag, mod_version and CHANGELOG.md agree
    release.py notes TAG JAR   the release's text: that version's changes, and what it needs
    release.py playtest SHA JAR
    release.py metadata TAG    the JSON that CurseForge wants beside the jar
"""
import json
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')


def read(name):
    with open(os.path.join(ROOT, name), encoding='utf-8') as f:
        return f.read()


PROPS = dict(l.split('=', 1) for l in read('gradle.properties').splitlines() if '=' in l and not l.startswith('#'))


def changes(version):
    """The section of CHANGELOG.md on this version, without its heading."""
    m = re.search(r'^## ' + re.escape(version) + r'[ \t]*\n(.*?)(?=^## |\Z)', read('CHANGELOG.md'), re.M | re.S)
    if not m or not m.group(1).strip():
        sys.exit(f'CHANGELOG.md has no section "## {version}"')
    return m.group(1).strip()


def version_of(tag):
    version = tag.removeprefix('v')
    if tag != 'v' + PROPS['mod_version']:
        sys.exit(f"the tag is {tag}, but gradle.properties says mod_version={PROPS['mod_version']}")
    return version


def needs(jar):
    low, high = PROPS['create_version_range'].strip('[)').split(',')
    neo = '.'.join(PROPS['neo_version'].split('.')[:2])
    return f"""### What you need

| | Version |
|---|---|
| Minecraft | {PROPS['minecraft_version']} |
| NeoForge | {PROPS['neo_version']} or a newer {neo} |
| Create | {low} or newer, below {high} |
| Java | 21 |

Put `{os.path.basename(jar)}` in your `mods` folder next to Create, on both the client and the server.
Flywheel, Ponder and Registrate come inside Create."""


def metadata(version):
    kind = next((k for k in ('alpha', 'beta') if '-' + k in version), 'release')
    return {
        'changelog': changes(version),
        'changelogType': 'markdown',
        'displayName': f"{PROPS['mod_name']} {version}",
        'gameVersionNames': [PROPS['minecraft_version'], 'NeoForge', 'Java 21', 'Client', 'Server'],
        'releaseType': kind,
        'relations': {'projects': [
            {'slug': 'create', 'type': 'requiredDependency'},
            {'slug': 'simple-voice-chat', 'type': 'optionalDependency'},
        ]},
    }


what, *args = sys.argv[1:]
if what == 'check':
    changes(version_of(args[0]))
    print(f'{args[0]} is ready to publish')
elif what == 'notes':
    print(changes(version_of(args[0])) + '\n\n' + needs(args[1]))
elif what == 'playtest':
    print(f'Automatic build of `main` at {args[0]}, replaced after every change. Not a numbered version.\n\n' + needs(args[1]))
elif what == 'metadata':
    print(json.dumps(metadata(version_of(args[0])), ensure_ascii=False))
else:
    sys.exit(__doc__)
