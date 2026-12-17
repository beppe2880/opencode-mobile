#!/usr/bin/env bash
# Cross-checks the pins in sources.json against signed upstream metadata:
# - Debian: the pinned layer digest matches the OCI manifest at the pinned builder commit.
#   Packages added later are verified by apt against the Debian archive keyring.
# - Termux: InRelease signed by the Termux automatic builds key -> Packages -> .deb SHA-256.
# - OpenCode: the release SHA256SUMS (GitHub release, not signed).
# Termux keeps only the latest version of each package; once a pinned version rotates out,
# this script reports it and the pin must be refreshed (see README.md).
# Usage: verify-upstream.sh [x86_64] [arm64-v8a]
set -euo pipefail
source "$(dirname "$0")/lib.sh"
require curl jq gpg sha256sum awk

abis=("$@")
[[ ${#abis[@]} -gt 0 ]] || abis=(x86_64)

tmp=$(mktemp -d "${TMPDIR:-/tmp}/457-verify.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
export GNUPGHOME="$tmp/gnupg"
mkdir -m 700 "$GNUPGHOME"
status=0

expect_fingerprint() {
  gpg --status-fd 1 --verify "$@" 2>/dev/null | awk '/VALIDSIG/ { print $3 }'
}

# Debian root file system: the pinned blob must be the layer of the OCI manifest committed
# next to it by the official image builder.
for abi in "${abis[@]}"; do
  check_abi "$abi"
  url=$(pin ".rootfs.artifacts[\"$abi\"].url")
  sha=$(pin ".rootfs.artifacts[\"$abi\"].sha256")
  layer=$(curl -fsSL "${url%/rootfs.tar.gz}/image-manifest.json" | jq -r '.layers[0].digest')
  [[ $layer == "sha256:$sha" ]] || die "Debian pin for $abi is not the committed OCI layer ($layer)"
  echo "ok   debian rootfs $abi"
done

# Termux
termux_key=$(pin .termux.signingKey)
curl -fsSL "$(pin .termux.keyring)" | gpg -q --import
repo=$(pin .termux.repository)
curl -fsSL -o "$tmp/InRelease" "$repo/dists/stable/InRelease"
[[ $(expect_fingerprint "$tmp/InRelease") == "$termux_key" ]] ||
  die "Termux InRelease signature is not from $termux_key"
gpg -q --output "$tmp/Release" --decrypt "$tmp/InRelease" 2>/dev/null
for abi in "${abis[@]}"; do
  arch=$([[ $abi == arm64-v8a ]] && echo aarch64 || echo x86_64)
  curl -fsSL -o "$tmp/Packages-$arch" "$repo/dists/stable/main/binary-$arch/Packages"
  index_sha=$(awk -v f="main/binary-$arch/Packages" '/^SHA256:/ { s = 1; next } /^[A-Z]/ { s = 0 } s && $3 == f { print $1 }' "$tmp/Release")
  echo "$index_sha  $tmp/Packages-$arch" | sha256sum -c --status || die "Termux Packages index for $arch does not match InRelease"
  for pkg in $(jq -r '.termux.packages | keys[]' "$SOURCES"); do
    sha=$(pin ".termux.packages[\"$pkg\"].artifacts[\"$abi\"].sha256")
    if grep -q "^SHA256: $sha\$" "$tmp/Packages-$arch"; then
      echo "ok   termux $pkg $abi"
    else
      current=$(awk -v p="$pkg" '$0 == "Package: " p { f = 1 } f && /^Version:/ { print $2; exit }' "$tmp/Packages-$arch")
      echo "warn termux $pkg $abi: pinned build no longer in the signed index (current: $current)"
      status=2
    fi
  done
done

# OpenCode
curl -fsSL -o "$tmp/opencode.SHA256SUMS" "$(pin .opencode.checksums)"
for abi in "${abis[@]}"; do
  name=$(basename "$(pin ".opencode.artifacts[\"$abi\"].url")")
  sha=$(pin ".opencode.artifacts[\"$abi\"].sha256")
  grep -q "^$sha  $name\$" "$tmp/opencode.SHA256SUMS" || die "OpenCode pin for $abi not in release SHA256SUMS"
  echo "ok   opencode $abi"
done

exit $status
