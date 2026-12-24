#!/usr/bin/env bash
# Builds the guest root file system for one ABI from the pinned Debian image, installs the
# pinned tool packages from the Debian snapshot archive with a host PRoot (no root, apt
# verifies the archive signatures), adds the OpenCode executable from $OPENCODE_DIR and packs a normalized
# tarball: sorted, numeric owner 0, mtimes clamped to the image epoch, no hard links, no
# device nodes. Output: $WORK_DIR/rootfs-<abi>.tar.gz plus a package list.
# arm64-v8a runs the guest under a statically linked qemu-aarch64 (user mode, for example
# nixpkgs#pkgsStatic.qemu-user) and is much slower: the host PRoot loads QEMU with the guest
# root file system as its view, so a dynamically linked QEMU cannot find its libraries.
# Usage: build-rootfs.sh <x86_64|arm64-v8a>
set -euo pipefail
source "$(dirname "$0")/lib.sh"
require jq tar gzip sha256sum proot

abi=${1:?usage: build-rootfs.sh <x86_64|arm64-v8a>}
check_abi "$abi"

epoch=$(pin .rootfs.epoch)
mirror=$(pin .rootfs.mirror)
security=$(pin .rootfs.securityMirror)
packages=$(jq -r '.rootfs.packages | join(" ")' "$SOURCES")
base="$CACHE_DIR/debian/$(pin ".rootfs.artifacts[\"$abi\"].file")"
opencode="$OPENCODE_DIR/$abi/opencode"
[[ -f $base ]] || die "run fetch.sh $abi first"
[[ -f $opencode ]] || die "missing $opencode: run tools/runtime-bionic/build-bundle.sh and set RUNTIME_PROOT_OPENCODE to its guest/ directory"

qemu=()
if [[ $abi == arm64-v8a && $(uname -m) != aarch64 ]]; then
  require qemu-aarch64
  qemu=(-q qemu-aarch64)
fi

rootfs="$WORK_DIR/rootfs-$abi"
out="$WORK_DIR/rootfs-$abi.tar.gz"
mkdir -p "$WORK_DIR"
remove_owned "$rootfs" "$out" "$out.part" "$out.sha256"
mkdir "$rootfs"
tar -xzf "$base" -C "$rootfs" --no-same-owner --exclude='./dev/*' --exclude='dev/*'

orig_sources=$(cat "$rootfs/etc/apt/sources.list.d/debian.sources")
cat >"$rootfs/etc/apt/sources.list.d/debian.sources" <<EOF
Types: deb
URIs: $mirror
Suites: trixie trixie-updates
Components: main
Signed-By: /usr/share/keyrings/debian-archive-keyring.pgp

Types: deb
URIs: $security
Suites: trixie-security
Components: main
Signed-By: /usr/share/keyrings/debian-archive-keyring.pgp
EOF
cat >"$rootfs/etc/apt/apt.conf.d/90-runtime-build" <<'EOF'
Acquire::Check-Valid-Until "false";
Acquire::Retries "3";
EOF
# PRoot fakes root but cannot switch to the _apt user.
echo 'APT::Sandbox::User "root";' >"$rootfs/etc/apt/apt.conf.d/50-proot"

guest() {
  proot "${qemu[@]}" -0 -r "$rootfs" -b /dev -b /proc -b /sys -b /etc/resolv.conf -w / \
    /usr/bin/env -i PATH=/usr/sbin:/usr/bin:/sbin:/bin HOME=/root LANG=C.UTF-8 \
    DEBIAN_FRONTEND=noninteractive "$@"
}

if ! guest /bin/true; then
  [[ ${#qemu[@]} -eq 0 ]] || die "cannot run the arm64 guest; use a statically linked qemu-aarch64 (nix shell nixpkgs#pkgsStatic.qemu-user)"
  die "cannot run the guest root file system with proot"
fi
guest apt-get update -q
guest apt-get install -y -q --no-install-recommends $packages
guest dpkg-query -W -f '${Package}\t${Version}\t${Architecture}\n' >"$WORK_DIR/packages-$abi.txt"
guest apt-get clean

printf '%s\n' "$orig_sources" >"$rootfs/etc/apt/sources.list.d/debian.sources"
rm -f "$rootfs/etc/apt/apt.conf.d/90-runtime-build"
rm -rf -- "$rootfs"/var/lib/apt/lists/* "$rootfs"/var/cache/apt/* "$rootfs"/var/cache/debconf/*-old \
  "$rootfs"/var/log/* "$rootfs"/tmp/* "$rootfs"/root/.[!.]* "${rootfs:?}"/dev/* \
  "$rootfs"/var/cache/ldconfig/aux-cache

# Android has no resolver configuration a guest can read.
printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' >"$rootfs/etc/resolv.conf"
printf '127.0.0.1 localhost\n::1 localhost ip6-localhost ip6-loopback\n' >"$rootfs/etc/hosts"

# Commits work out of the box; the user's own identity (global or per repository) overrides it.
printf '[user]\n\tname = OpenCode\n\temail = opencode@localhost\n' >"$rootfs/etc/gitconfig"

install -D -m 0755 "$opencode" "$rootfs/opt/opencode/bin/opencode"
ln -sf /opt/opencode/bin/opencode "$rootfs/usr/local/bin/opencode"

# Leave everything owner-writable so the app can replace or delete the tree.
chmod -R u+rwX "$rootfs"

find "$rootfs" \( -type b -o -type c -o -type p -o -type s \) -print -delete

tar --sort=name --format=gnu --numeric-owner --owner=0 --group=0 \
  --mtime="@$epoch" --clamp-mtime --hard-dereference -C "$rootfs" -cf - . |
  gzip -9n >"$out.part"
mv "$out.part" "$out"
sha256sum "$out" | awk '{ print $1 }' >"$out.sha256"
du -sh "$rootfs" "$out"
echo "rootfs $abi: $(cat "$out.sha256")"
