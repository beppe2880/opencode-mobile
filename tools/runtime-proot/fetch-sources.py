#!/usr/bin/env python3
"""Collects the source code of the copyleft components both engines distribute, to publish next to
the APKs: every Debian source package of the guest root file system (exact versions, from the pinned
snapshot), PRoot, talloc and libandroid-shmem, and the native engine's Git. Every file is checked
against its SHA-256. Run after build-rootfs.sh. Our patches and build scripts are in the
repository, whose archive GitHub attaches to each release.
Usage: fetch-sources.py <dpkg status file of the root file system> <output directory>
"""
import hashlib, json, lzma, re, sys, time, urllib.request
from pathlib import Path

here = Path(__file__).resolve().parent
status, output = Path(sys.argv[1]), Path(sys.argv[2])
pins = json.loads((here / "sources.json").read_text())


def get(url):
    for attempt in range(5):
        try:
            with urllib.request.urlopen(url, timeout=120) as response:
                return response.read()
        except OSError as error:
            if attempt == 4:
                raise SystemExit(f"cannot download {url}: {error}")
            time.sleep(2 * (attempt + 1))


def save(url, sha256, directory, name=None):
    target = output / directory / (name or url.rsplit("/", 1)[1])
    if target.exists() and hashlib.sha256(target.read_bytes()).hexdigest() == sha256:
        return
    data = get(url)
    if hashlib.sha256(data).hexdigest() != sha256:
        raise SystemExit(f"checksum mismatch for {url}")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(data)


def field(stanza, name):
    found = re.search(rf"^{name}: (.*)$", stanza, re.M)
    return found and found[1]


for name, package in pins["termux"]["packages"].items():
    save(package["source"], package["sourceSha256"], "engine", f"{name}-{package['source'].rsplit('/', 1)[1]}")
for line in (here.parent / "runtime-bionic/sources.lock").read_text().splitlines():
    if line.startswith("git-"):
        name, url, sha256 = line.split("\t")
        save(url, sha256, "engine", name)

wanted = set()
for stanza in status.read_text().split("\n\n"):
    if package := field(stanza, "Package"):
        source = re.fullmatch(r"(\S+)(?: \((.+)\))?", field(stanza, "Source") or package)
        wanted.add((source[1], source[2] or field(stanza, "Version")))

for mirror, suite in ((pins["rootfs"]["mirror"], "trixie"), (pins["rootfs"]["mirror"], "trixie-updates"), (pins["rootfs"]["securityMirror"], "trixie-security")):
    index = lzma.decompress(get(f"{mirror}/dists/{suite}/main/source/Sources.xz")).decode()
    for stanza in index.split("\n\n"):
        key = (field(stanza, "Package"), field(stanza, "Version"))
        if key not in wanted:
            continue
        wanted.discard(key)
        files = re.search(r"^Checksums-Sha256:\s*\n((?: .+\n?)+)", stanza, re.M)[1]
        for sha256, _, name in (line.split() for line in files.strip().splitlines()):
            save(f"{mirror}/{field(stanza, 'Directory')}/{name}", sha256, f"debian/{key[0]}")
if wanted:
    raise SystemExit(f"no source in the pinned snapshot for {sorted(wanted)}")
print(f"{sum(file.is_file() for file in output.rglob('*'))} files in {output}")
