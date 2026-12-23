#!/usr/bin/env bash
# Builds the OpenCode service JavaScript bundle for Android (x64 and arm64) from the pinned source
# tarball, with the official Bun release as the host toolchain. Run fetch.sh first.
# Peak scratch use is about 5.5 GB, mostly node_modules with every platform's optional packages.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=common.sh
source "$here/common.sh"
version=2.5.1
src="$build/opencode-$version"
patch="$here/patches/opencode-$version-android.patch"
stamp="$(sha256sum "$cache/opencode-$version.tar.gz" "$patch" | sha256sum | cut -c1-16)"

mkdir -p "$build/host-bun"
unzip -oq "$cache/bun-linux-x64.zip" -d "$build/host-bun"
bun="$build/host-bun/bun-linux-x64/bun"
[[ "$("$bun" --version)" == 1.4.5 ]]

if [[ "$(cat "$src/.runtime-bionic-stamp" 2>/dev/null)" != "$stamp" ]]; then
  remove_owned "$src"
  mkdir -p "$src"
  tar xf "$cache/opencode-$version.tar.gz" -C "$src" --strip-components=1
  patch -d "$src" -p1 --quiet <"$patch"
  # --os/--cpu "*" keeps @parcel/watcher-android-arm64; the frozen lockfile pins every package by integrity hash.
  (cd "$src" && BUN_INSTALL_CACHE_DIR="$build/bun-install-cache" "$bun" install --frozen-lockfile \
    --filter '@opencode/cli' --os='*' --cpu='*' --libc='*' --ignore-scripts)
  remove_owned "$build/bun-install-cache"
  echo "$stamp" >"$src/.runtime-bionic-stamp"
fi

for arch in x64 arm64; do
  (cd "$src/packages/cli" && PATH="$(dirname "$bun"):$PATH" OPENCODE_VERSION="$version" OPENCODE_CHANNEL=latest \
    OPENCODE_TARGET="linux-$arch-android" \
    "$bun" run script/build.ts --skip-install --skip-ripgrep --skip-web-ui --outdir="$build/dist-$arch")
done
# The file watcher addon is the one native module the bundle loads; npm only ships it for arm64 Android.
cp "$src/node_modules/.bun/@parcel+watcher-android-arm64@2.5.1/node_modules/@parcel/watcher-android-arm64/"{watcher.node,LICENSE} \
  "$build/dist-arm64/"
"$bun" "$here/third-party-notices.ts" "$src" "$build/THIRD_PARTY_NOTICES.txt"

# The Debian engine (tools/runtime-proot) runs the same sources as a glibc executable. The upstream
# release binary embeds the proprietary Claude Agent SDK, which this repository may not redistribute.
for pair in x86_64:linux-x64-baseline arm64-v8a:linux-arm64; do
  IFS=: read -r abi target <<<"$pair"
  (cd "$src/packages/cli" && PATH="$(dirname "$bun"):$PATH" OPENCODE_VERSION="$version" OPENCODE_CHANNEL=latest \
    OPENCODE_TARGET="$target" BUN_COMPILE_RELEASE=bun-v1.4.5 \
    "$bun" run script/build.ts --skip-install --skip-web-ui --outdir="$build/dist-$target")
  install -D -m 755 "$build/dist-$target/cli-$target/bin/opencode" "$build/guest/$abi/opencode"
done
install -m 644 "$build/THIRD_PARTY_NOTICES.txt" "$build/guest/THIRD_PARTY_NOTICES.txt"
echo "bundles in $build/dist-x64 and $build/dist-arm64; $src/node_modules (~4.7 GB) may be deleted now" >&2
