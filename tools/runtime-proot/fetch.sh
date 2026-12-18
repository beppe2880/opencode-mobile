#!/usr/bin/env bash
# Downloads the pinned upstream artifacts for the given ABIs into $CACHE_DIR and checks
# each SHA-256 from sources.json. Usage: fetch.sh [x86_64] [arm64-v8a]
set -euo pipefail
source "$(dirname "$0")/lib.sh"
require curl jq sha256sum

abis=("$@")
[[ ${#abis[@]} -gt 0 ]] || abis=(x86_64)

oc_version=$(pin .opencode.version)
termux_repo=$(pin .termux.repository)
fetch_pinned "$(pin .opencode.licenseFile.url)" "$CACHE_DIR/opencode-$oc_version/LICENSE" \
  "$(pin .opencode.licenseFile.sha256)"

for abi in "${abis[@]}"; do
  check_abi "$abi"

  url=$(pin ".opencode.artifacts[\"$abi\"].url")
  fetch_pinned "$url" "$CACHE_DIR/opencode-$oc_version/$(basename "$url")" \
    "$(pin ".opencode.artifacts[\"$abi\"].sha256")"

  fetch_pinned "$(pin ".rootfs.artifacts[\"$abi\"].url")" \
    "$CACHE_DIR/debian/$(pin ".rootfs.artifacts[\"$abi\"].file")" \
    "$(pin ".rootfs.artifacts[\"$abi\"].sha256")"

  for pkg in $(jq -r '.termux.packages | keys[]' "$SOURCES"); do
    path=$(pin ".termux.packages[\"$pkg\"].artifacts[\"$abi\"].path")
    fetch_pinned "$termux_repo/$path" "$CACHE_DIR/termux/$(basename "$path")" \
      "$(pin ".termux.packages[\"$pkg\"].artifacts[\"$abi\"].sha256")"
  done
  echo "fetched $abi"
done
