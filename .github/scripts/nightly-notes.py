#!/usr/bin/env python3
"""Release notes of a nightly build, from the Conventional Commit subjects since the previous one.

Usage: nightly-notes.py <version> <commit> <since>

<since> is the commit of the previous nightly, or the last release tag when there is none. The
sections and bullets follow release-please's CHANGELOG.md, so the app's update sheet reads them
like a release's notes (ReleaseNotes.parse).
"""

import os
import re
import subprocess
import sys
from datetime import datetime, timezone

SECTIONS = [
    ("feat", "Features"),
    ("fix", "Bug fixes"),
    ("perf", "Performance"),
    ("revert", "Reverts"),
    ("docs", "Documentation"),
]
SUBJECT = re.compile(r"^(?P<type>[a-z]+)(?:\((?P<scope>[^)]+)\))?(?P<breaking>!)?:\s*(?P<text>.+)$")
PULL = re.compile(r"\s*\(#(\d+)\)$")


def main() -> None:
    version, commit, since = sys.argv[1:4]
    repo = "https://github.com/" + os.environ.get("GITHUB_REPOSITORY", "beppe2880/opencode-mobile")
    log = subprocess.run(
        ["git", "log", "--no-merges", "--format=%H%x09%s", f"{since}..{commit}"],
        check=True,
        capture_output=True,
        text=True,
    ).stdout
    groups: dict[str, list[str]] = {}
    for line in log.splitlines():
        sha, _, subject = line.partition("\t")
        match = SUBJECT.match(subject)
        if not match:
            continue
        kind = "breaking" if match["breaking"] else match["type"]
        text = match["text"]
        links = []
        pull = PULL.search(text)
        if pull:
            text = text[: pull.start()]
            links.append(f"([#{pull[1]}]({repo}/issues/{pull[1]}))")
        links.append(f"([{sha[:7]}]({repo}/commit/{sha}))")
        scope = f"**{match['scope']}:** " if match["scope"] else ""
        groups.setdefault(kind, []).append(f"* {scope}{text} {' '.join(links)}")

    today = datetime.now(timezone.utc).strftime("%Y-%m-%d")
    out = [
        f"## Nightly {version} ({today})",
        "",
        f"Built from [`{commit[:7]}`]({repo}/commit/{commit}) on `main` after CI passed. Nightly builds are not "
        "releases: they may break. **OpenCode Mobile Nightly** installs beside the stable app, with its own data, "
        "and updates itself to each new nightly from Settings → Updates.",
        "",
        f"Changes since [`{since[:7]}`]({repo}/compare/{since}...{commit}):",
    ]
    sections = [("breaking", "⚠ Breaking changes")] + SECTIONS
    if not any(groups.get(kind) for kind, _ in sections):
        out += ["", "No user-facing changes."]
    for kind, title in sections:
        items = groups.get(kind)
        if items:
            out += ["", "", f"### {title}", ""] + items
    print("\n".join(out))


if __name__ == "__main__":
    main()
