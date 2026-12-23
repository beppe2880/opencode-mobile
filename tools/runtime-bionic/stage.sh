#!/usr/bin/env bash
# Assembles the payload the companion APK packages: jniLibs/<abi>/lib*.so and assets/runtime/.
# Run fetch.sh and build-bundle.sh first (build-natives.sh adds the optional tools).
# The payload goes to RUNTIME_BIONIC_OUT (see common.sh). An existing output is replaced only if it is
# empty or was created by this script; anything else is left alone and the script stops.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=common.sh
source "$here/common.sh"
src="$build/opencode-2.5.1"
bun="$build/host-bun/bun-linux-x64/bun"
bundle_x64="$build/dist-x64/cli-linux-x64-android/lib"
bundle_arm64="$build/dist-arm64/cli-linux-arm64-android/lib"
natives="$build/natives"
marker=".runtime-bionic-payload"

if [[ -L "$out" ]]; then
  echo "refusing to replace symlink $out" >&2
  exit 1
elif [[ -e "$out" ]]; then
  [[ -d "$out" ]] || { echo "refusing to replace non-directory $out" >&2; exit 1; }
  if [[ -n "$(ls -A "$out")" && ! -f "$out/$marker" ]]; then
    echo "refusing to replace $out: not empty and not created by stage.sh; set RUNTIME_BIONIC_OUT to a new path" >&2
    exit 1
  fi
fi

# Both targets produce the same JavaScript, so one ABI-independent copy goes into the assets.
diff -rq "$bundle_x64" "$bundle_arm64" >/dev/null || { echo "x64 and arm64 bundles differ" >&2; exit 1; }

# Only directories this run creates with mktemp are ever deleted by the cleanup.
parent="$(dirname "$out")"
mkdir -p "$parent" "$build"
staging="$(mktemp -d "$parent/.$(basename "$out").staging.XXXXXX")"
work="$(mktemp -d "$build/stage.XXXXXX")"
previous=""
cleanup() {
  local dir
  for dir in "$staging" "$work" "$previous"; do
    [[ -z "$dir" ]] || rm -rf -- "$dir"
  done
}
trap cleanup EXIT

chmod 755 "$staging"
mkdir -p "$staging/jniLibs/x86_64" "$staging/jniLibs/arm64-v8a" "$staging/assets/runtime/licenses"
for pair in x86_64:x64 arm64-v8a:aarch64; do
  IFS=: read -r abi bun_arch <<<"$pair"
  unzip -oq "$cache/bun-linux-$bun_arch-android.zip" -d "$work"
  install -m 755 "$work/bun-linux-$bun_arch-android/bun" "$staging/jniLibs/$abi/libbun.so"
  # Optional Bionic tools from build-natives.sh: libgit.so, librg.so, librust_pty.so.
  for lib in "$natives/$abi"/lib*.so; do
    [[ -f "$lib" ]] && install -m 755 "$lib" "$staging/jniLibs/$abi/"
  done
done
install -m 755 "$build/dist-arm64/watcher.node" "$staging/jniLibs/arm64-v8a/libparcel_watcher.so"

# The terminal UI and its native libraries are not part of the service.
rsync -a --exclude 'libopentui-*' --exclude 'opentui-*.dll' "$bundle_x64/" "$staging/assets/runtime/opencode/"
"$bun" "$here/relocate.ts" "$staging/assets/runtime/opencode"
install -m 644 "$here/runtime/start.sh" "$staging/assets/runtime/start.sh"
: >"$staging/assets/runtime/bunfig.toml"

licenses="$staging/assets/runtime/licenses"
install -m 644 "$src/LICENSE" "$licenses/opencode-LICENSE"
install -m 644 "$build/THIRD_PARTY_NOTICES.txt" "$licenses/THIRD_PARTY_NOTICES.txt"
install -m 644 "$cache/bun-LICENSE.md" "$licenses/bun-LICENSE.md"
install -m 644 "$build/dist-arm64/LICENSE" "$licenses/parcel-watcher-LICENSE"
cat >"$licenses/NOTICE.md" <<'EOF'
# Native engine notices

| Component | License | Corresponding source |
|---|---|---|
| Git 2.56.1, patched for Android | GPL-2.0 (git-COPYING) | https://www.kernel.org/pub/software/scm/git/git-2.56.1.tar.xz |
| Bun 1.4.5, with JavaScriptCore (LGPL-2) and other libraries | MIT and others (bun-LICENSE.md, with how to relink it) | https://github.com/oven-sh/bun/tree/bun-v1.4.5 |
| OpenCode 2.5.1, patched, without the Claude Agent SDK | MIT (opencode-LICENSE), npm packages in THIRD_PARTY_NOTICES.txt | https://github.com/anomalyco/opencode/tree/v2.5.1 |
| ripgrep 16.0.0 | MIT or Unlicense | https://github.com/BurntSushi/ripgrep/tree/16.0.0 |
| bun-pty 0.4.11, patched | MIT (bun-pty-LICENSE) | https://github.com/sursaone/bun-pty/tree/v0.4.11 |
| @parcel/watcher 2.5.1 | MIT (parcel-watcher-LICENSE) | https://github.com/parcel-bundler/watcher |

Patches and build scripts: https://github.com/beppe2880/opencode-mobile/tree/main/tools/runtime-bionic
The sources of Git are also published next to the APKs, in
https://github.com/beppe2880/opencode-mobile/releases/tag/runtime-beta
OpenCode Runtime is unofficial: it is not made by or affiliated with the OpenCode team.
EOF
if [[ -d "$natives/licenses" ]]; then install -m 644 "$natives/licenses/"* "$licenses/"; fi

(cd "$staging" && find jniLibs assets -type f ! -name MANIFEST.sha256 -print0 | sort -z | xargs -0 sha256sum) \
  >"$staging/assets/runtime/MANIFEST.sha256"
: >"$staging/$marker"

# Swap in the new payload; the previous one (empty or ours, checked above) is removed afterwards.
if [[ -e "$out" ]]; then
  previous="$(mktemp -d "$parent/.$(basename "$out").previous.XXXXXX")"
  mv -- "$out" "$previous/payload"
fi
mv -- "$staging" "$out"
staging=""
du -sh "$out/jniLibs/"* "$out/assets/runtime" >&2
