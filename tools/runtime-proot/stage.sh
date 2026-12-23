#!/usr/bin/env bash
# Stages the experimental runtime payload for the companion APK in $PAYLOAD_DIR:
#   jniLibs/<abi>/libproot.so, libproot-loader.so, libtalloc.so, libandroid-shmem.so
#   assets/runtime/start.sh, rootfs-<abi>.bin, rootfs-<abi>.sha256, packages-<abi>.txt,
#   manifest.json, licenses/
#   SHA256SUMS (every staged file)
# rootfs-<abi>.bin is the gzip tarball from build-rootfs.sh, byte for byte; the .bin name keeps
# the APK build from decompressing *.gz assets.
# An existing $PAYLOAD_DIR is only replaced when it is empty or carries the marker written by
# this script; the new payload is assembled in a temporary sibling and swapped in.
# The Termux binaries are only renamed and patched so the Android linker finds the libraries
# in nativeLibraryDir: DT_NEEDED libtalloc.so.2 -> libtalloc.so and no Termux RUNPATH.
# Usage: stage.sh [x86_64] [arm64-v8a]
set -euo pipefail
source "$(dirname "$0")/lib.sh"
require jq patchelf dpkg-deb sha256sum

abis=("$@")
[[ ${#abis[@]} -gt 0 ]] || abis=(x86_64)

oc_version=$(pin .opencode.version)

if [[ -L $PAYLOAD_DIR ]]; then
  die "refusing to replace symlink $PAYLOAD_DIR"
elif [[ -e $PAYLOAD_DIR ]]; then
  [[ -d $PAYLOAD_DIR ]] || die "refusing to replace non-directory $PAYLOAD_DIR"
  if [[ -n $(ls -A "$PAYLOAD_DIR") && ! -f $PAYLOAD_DIR/$PAYLOAD_MARKER ]]; then
    die "refusing to replace $PAYLOAD_DIR: not empty and not created by stage.sh; set RUNTIME_PROOT_OUT to a new path"
  fi
fi

# Only directories created here with mktemp are deleted by the cleanup.
parent=$(dirname "$PAYLOAD_DIR")
mkdir -p "$parent" "$WORK_DIR"
staging=$(mktemp -d "$parent/.$(basename "$PAYLOAD_DIR").staging.XXXXXX")
work=$(mktemp -d "$WORK_DIR/stage.XXXXXX")
previous=""
cleanup() {
  local dir
  for dir in "$staging" "$work" "$previous"; do
    [[ -z $dir ]] || rm -rf -- "$dir"
  done
}
trap cleanup EXIT

chmod 0755 "$staging"
assets="$staging/assets/runtime"
mkdir -p "$assets/licenses"
install -m 0755 "$RUNTIME_PROOT_DIR/runtime/start.sh" "$assets/start.sh"

for abi in "${abis[@]}"; do
  check_abi "$abi"
  rootfs="$WORK_DIR/rootfs-$abi.tar.gz"
  [[ -f $rootfs && -f $rootfs.sha256 ]] || die "run build-rootfs.sh $abi first"
  echo "$(cat "$rootfs.sha256")  $rootfs" | sha256sum -c --status || die "$rootfs changed after build"

  deb_root="$work/termux-$abi"
  mkdir -p "$deb_root"
  for pkg in $(jq -r '.termux.packages | keys[]' "$SOURCES"); do
    deb="$CACHE_DIR/termux/$(basename "$(pin ".termux.packages[\"$pkg\"].artifacts[\"$abi\"].path")")"
    echo "$(pin ".termux.packages[\"$pkg\"].artifacts[\"$abi\"].sha256")  $deb" | sha256sum -c --status ||
      die "run fetch.sh $abi first ($deb)"
    dpkg-deb -x "$deb" "$deb_root"
  done
  prefix="$deb_root/data/data/com.termux/files/usr"

  libs="$staging/jniLibs/$abi"
  mkdir -p "$libs"
  install -m 0755 "$prefix/bin/proot" "$libs/libproot.so"
  install -m 0755 "$prefix/libexec/proot/loader" "$libs/libproot-loader.so"
  install -m 0755 "$prefix/lib/libtalloc.so.$(pin .termux.packages.libtalloc.version)" "$libs/libtalloc.so"
  install -m 0755 "$prefix/lib/libandroid-shmem.so" "$libs/libandroid-shmem.so"
  patchelf --page-size 16384 --replace-needed libtalloc.so.2 libtalloc.so --remove-rpath "$libs/libproot.so"
  patchelf --page-size 16384 --set-soname libtalloc.so --remove-rpath "$libs/libtalloc.so"
  patchelf --page-size 16384 --remove-rpath "$libs/libandroid-shmem.so"

  ln -f "$rootfs" "$assets/rootfs-$abi.bin" 2>/dev/null || cp "$rootfs" "$assets/rootfs-$abi.bin"
  cp "$rootfs.sha256" "$assets/rootfs-$abi.sha256"
  cp "$WORK_DIR/packages-$abi.txt" "$assets/packages-$abi.txt"
  if [[ ! -f $assets/licenses/GPL-2 ]]; then
    for license in GPL-2 GPL-3 LGPL-2.1 LGPL-3; do
      cp "$WORK_DIR/rootfs-$abi/usr/share/common-licenses/$license" "$assets/licenses/$license"
    done
    cp "$prefix/share/doc/libandroid-shmem/copyright" "$assets/licenses/libandroid-shmem.BSD-3-Clause"
  fi
done

cp "$CACHE_DIR/opencode-$oc_version/LICENSE" "$assets/licenses/opencode.MIT"
cp "$OPENCODE_DIR/THIRD_PARTY_NOTICES.txt" "$assets/licenses/opencode-THIRD_PARTY_NOTICES.txt"

jq --argjson abis "$(printf '%s\n' "${abis[@]}" | jq -R . | jq -s .)" \
  '{
    payload: "runtime-proot",
    abis: $abis,
    entrypoint: "start.sh",
    command: "opencode serve --stdio --hostname 127.0.0.1 --port 0",
    opencode: (.opencode | {version, license, source}),
    rootfs: (.rootfs | {distribution, snapshot, packages, license}),
    termux: (.termux.packages | map_values({version, license, source, sourceSha256, recipe}))
  }' "$SOURCES" >"$assets/manifest.json"

cat >"$assets/licenses/NOTICE.md" <<EOF
# Runtime payload notices

This experimental payload redistributes upstream binaries, renamed for Android packaging. The PRoot executable and its two libraries were edited with patchelf (16 KB pages
kept): the libtalloc dependency and soname are renamed to libtalloc.so and the Termux library
search path is removed. The PRoot loader is unmodified.

| Component | Version | License | Corresponding source |
|---|---|---|---|
| PRoot (Termux fork) | $(pin .termux.packages.proot.version) | GPL-2.0-or-later (GPL-2) | $(pin .termux.packages.proot.source) (sha256 $(pin .termux.packages.proot.sourceSha256)), build recipe $(pin .termux.packages.proot.recipe) |
| talloc | $(pin .termux.packages.libtalloc.version) | LGPL-3.0-or-later (LGPL-3, GPL-3) | $(pin .termux.packages.libtalloc.source) (sha256 $(pin .termux.packages.libtalloc.sourceSha256)), build recipe $(pin .termux.packages.libtalloc.recipe) |
| libandroid-shmem | $(pin '.termux.packages["libandroid-shmem"].version') | BSD-3-Clause (libandroid-shmem.BSD-3-Clause) | $(pin '.termux.packages["libandroid-shmem"].source') |
| OpenCode, built from source without the Claude Agent SDK | $oc_version | MIT (opencode.MIT), npm packages in opencode-THIRD_PARTY_NOTICES.txt | $(pin .opencode.source), patch and build script in https://github.com/beppe2880/opencode-mobile/tree/main/tools/runtime-bionic |
| Debian root file system | $(pin .rootfs.snapshot) | Per package: /usr/share/doc/*/copyright inside the root file system | Debian snapshot archive $(pin .rootfs.mirror), image builder $(pin .rootfs.builder) |

Package versions in the root file system are listed in packages-<abi>.txt. Debian source
packages for those versions are available from the snapshot archive above and, with the sources of
PRoot, talloc and libandroid-shmem, next to the APKs in
https://github.com/beppe2880/opencode-mobile/releases/tag/runtime-beta
The OpenCode executable contains Bun (MIT, with JavaScriptCore under LGPL-2; how to relink it:
https://github.com/oven-sh/bun/blob/bun-v1.4.5/LICENSE.md) and OpenTUI (MIT and LGPL-2.1).
OpenCode Runtime is unofficial: it is not made by or affiliated with the OpenCode team.
EOF

(cd "$staging" && find . -type f ! -name SHA256SUMS -printf '%P\n' | LC_ALL=C sort |
  xargs sha256sum >SHA256SUMS)
: >"$staging/$PAYLOAD_MARKER"

if [[ -e $PAYLOAD_DIR ]]; then
  previous=$(mktemp -d "$parent/.$(basename "$PAYLOAD_DIR").previous.XXXXXX")
  mv -- "$PAYLOAD_DIR" "$previous/payload"
fi
mv -- "$staging" "$PAYLOAD_DIR"
staging=""
du -sh "$PAYLOAD_DIR"/jniLibs/* "$PAYLOAD_DIR/assets/runtime"
echo "staged $PAYLOAD_DIR"
